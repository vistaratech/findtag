"""FindTag server: accounts, tag registration, locations and the found-tag page.

On a laptop it needs only the standard library and keeps data in data.db:
    python server.py      then open http://127.0.0.1:8800
On Vercel (api/index.py) it uses the Postgres database named by DATABASE_URL.
"""
import hashlib
import hmac
import json
import math
import os
import re
import secrets
import sqlite3
import time
from contextlib import closing
from http.cookies import CookieError, SimpleCookie
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

HERE = Path(__file__).resolve().parent
STATIC = HERE / "public"
DB_FILE = Path(os.environ.get("FINDTAG_DB", HERE / "data.db"))
DATABASE_URL = os.environ.get("DATABASE_URL") or os.environ.get("POSTGRES_URL") or ""
ON_VERCEL = bool(os.environ.get("VERCEL"))
PORT = int(os.environ.get("FINDTAG_PORT", "8800"))
SECURE_COOKIE = ON_VERCEL or os.environ.get("FINDTAG_HTTPS") == "1"  # cookies only over HTTPS
if DATABASE_URL:
    import psycopg
    from psycopg.rows import dict_row
    DUPLICATE = psycopg.IntegrityError
else:
    DUPLICATE = sqlite3.IntegrityError
SESSION_SECONDS = 30 * 24 * 3600
KINDS = {"dog", "kid", "bag", "keys", "bike", "other"}
ROUGH_M = 50  # a location less certain than this is only approximate
CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"  # no 0/O or 1/I

def setting(name):
    """From the environment, or else from config.env next to this file."""
    value = os.environ.get(name, "")
    try:
        for line in (HERE / "config.env").read_text(encoding="utf-8").splitlines():
            key, _, found = line.partition("=")
            if not value and key.strip() == name:
                value = found.strip()
    except OSError:
        pass
    return value


MAPS_KEY = setting("GOOGLE_MAPS_API_KEY")  # without one the app shows OpenStreetMap

SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
  id INTEGER PRIMARY KEY, name TEXT NOT NULL, email TEXT NOT NULL UNIQUE,
  salt BLOB NOT NULL, password BLOB NOT NULL, created INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS sessions (
  token TEXT PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS tags (
  id INTEGER PRIMARY KEY, code TEXT NOT NULL UNIQUE, public_id TEXT NOT NULL UNIQUE,
  device_key TEXT NOT NULL, owner_id INTEGER REFERENCES users(id),
  name TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL DEFAULT 'other',
  lost INTEGER NOT NULL DEFAULT 0, phone TEXT NOT NULL DEFAULT '', message TEXT NOT NULL DEFAULT '',
  zone_lat REAL, zone_lon REAL, zone_radius REAL, battery INTEGER);
CREATE TABLE IF NOT EXISTS reports (
  id INTEGER PRIMARY KEY, tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
  time INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, accuracy REAL NOT NULL,
  source TEXT NOT NULL, UNIQUE (tag_id, time, lat, lon));
CREATE TABLE IF NOT EXISTS shares (
  tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  PRIMARY KEY (tag_id, user_id));
CREATE TABLE IF NOT EXISTS hits (key TEXT NOT NULL, at INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS hits_key ON hits (key);
"""


# ---------------------------------------------------------------- helpers

class Postgres:
    """Makes a Postgres connection behave like the sqlite3 one the code below is written for."""

    def __init__(self):
        self.raw = psycopg.connect(DATABASE_URL, row_factory=dict_row, prepare_threshold=None)

    def execute(self, sql, args=()):
        if sql.startswith("INSERT OR IGNORE"):
            sql = "INSERT" + sql[len("INSERT OR IGNORE"):] + " ON CONFLICT DO NOTHING"
        return self.raw.execute(sql.replace("?", "%s"), args)

    def __enter__(self):
        return self

    def __exit__(self, kind, *_):
        if kind:
            self.raw.rollback()
        else:
            self.raw.commit()

    def close(self):
        self.raw.close()


def connect():
    if DATABASE_URL:
        return Postgres()
    con = sqlite3.connect(DB_FILE, timeout=10)
    con.row_factory = sqlite3.Row
    con.execute("PRAGMA foreign_keys = ON")
    return con


def init_db():
    with closing(connect()) as con, con:
        if not DATABASE_URL:
            con.executescript(SCHEMA)
            return
        schema = SCHEMA.replace("INTEGER PRIMARY KEY", "SERIAL PRIMARY KEY")
        con.raw.execute(schema.replace(" REAL", " DOUBLE PRECISION").replace(" BLOB", " BYTEA"))


def digest(text):
    return hashlib.sha256(text.encode()).hexdigest()


def hash_password(password, salt):
    return hashlib.scrypt(password.encode(), salt=salt, n=2**14, r=8, p=1, dklen=32)


def normalize_code(text):
    raw = re.sub(r"[^A-Z0-9]", "", str(text).upper())
    return f"{raw[:4]}-{raw[4:8]}-{raw[8:]}" if len(raw) == 12 else ""


def create_tag(con):
    """Make one unclaimed tag. Returns what the factory needs: code, device key, public id."""
    code = normalize_code("".join(secrets.choice(CODE_ALPHABET) for _ in range(12)))
    device_key, public_id = secrets.token_urlsafe(24), secrets.token_urlsafe(9)
    con.execute("INSERT INTO tags (code, public_id, device_key) VALUES (?, ?, ?)",
                (code, public_id, digest(device_key)))
    return code, device_key, public_id


def add_report(con, tag_id, lat, lon, accuracy, source, at=None):
    con.execute("INSERT OR IGNORE INTO reports (tag_id, time, lat, lon, accuracy, source) VALUES (?, ?, ?, ?, ?, ?)",
                (tag_id, int(at or time.time()), lat, lon, accuracy, source))


def distance_m(lat1, lon1, lat2, lon2):
    p1, p2 = math.radians(lat1), math.radians(lat2)
    a = (math.sin((p2 - p1) / 2) ** 2
         + math.cos(p1) * math.cos(p2) * math.sin(math.radians(lon2 - lon1) / 2) ** 2)
    return 12742000 * math.asin(math.sqrt(a))


class ApiError(Exception):
    def __init__(self, status, message):
        super().__init__(message)
        self.status = status


def field(body, key, limit=80, required=True):
    value = str(body.get(key) or "").strip()[:limit]
    if required and not value:
        raise ApiError(400, f"Please fill in: {key}")
    return value


def number(body, key, low, high):
    try:
        value = float(body.get(key))
    except (TypeError, ValueError):
        raise ApiError(400, f"{key} must be a number")
    if not (math.isfinite(value) and low <= value <= high):
        raise ApiError(400, f"{key} is out of range")
    return value


def rate_limit(key, most, window=600):
    """Counted in the database on its own connection, so failed attempts count too."""
    now = int(time.time())
    with closing(connect()) as con, con:
        con.execute("DELETE FROM hits WHERE key = ? AND at < ?", (key, now - window))
        if con.execute("SELECT COUNT(*) AS n FROM hits WHERE key = ?", (key,)).fetchone()["n"] >= most:
            raise ApiError(429, "Too many attempts. Please try again in a few minutes.")
        con.execute("INSERT INTO hits VALUES (?, ?)", (key, now))


def report_view(row):
    return {"time": row["time"], "lat": row["lat"], "lon": row["lon"],
            "accuracy": row["accuracy"], "source": row["source"]}


def tag_view(con, tag, user_id):
    last = con.execute("SELECT * FROM reports WHERE tag_id = ? ORDER BY time DESC, id DESC LIMIT 1",
                       (tag["id"],)).fetchone()
    if last and last["accuracy"] > ROUGH_M:
        # a rough fix should not move the pin away from a good one seen in the last 10 minutes
        good = con.execute("SELECT * FROM reports WHERE tag_id = ? AND accuracy <= ? AND time >= ? "
                           "ORDER BY time DESC, id DESC LIMIT 1",
                           (tag["id"], ROUGH_M, last["time"] - 600)).fetchone()
        last = good or last
    zone = None
    if tag["zone_radius"]:
        zone = {"lat": tag["zone_lat"], "lon": tag["zone_lon"], "radius": tag["zone_radius"]}
    owner = tag["owner_id"] == user_id
    view = {
        "id": tag["id"], "name": tag["name"], "kind": tag["kind"], "owner": owner,
        "lost": bool(tag["lost"]), "battery": tag["battery"], "zone": zone,
        "public_id": tag["public_id"],  # the phone app listens for this id over Bluetooth
        "last": report_view(last) if last else None,
        "outside": bool(zone and last
                        and distance_m(zone["lat"], zone["lon"], last["lat"], last["lon"]) > zone["radius"]),
    }
    if owner:
        view.update(phone=tag["phone"], message=tag["message"])
        view["family"] = [dict(r) for r in con.execute(
            "SELECT users.id, users.name, users.email FROM shares JOIN users ON users.id = shares.user_id "
            "WHERE tag_id = ?", (tag["id"],))]
    return view


# ---------------------------------------------------------------- API

class Request:
    def __init__(self, handler, con, user, body, args):
        self.handler, self.con, self.user, self.body, self.args = handler, con, user, body, args
        self.cookie = None

    def tag(self, owner_only=False):
        tag = self.con.execute("SELECT * FROM tags WHERE id = ?", (int(self.args[0]),)).fetchone()
        if tag and tag["owner_id"] == self.user["id"]:
            return tag
        if tag and not owner_only and self.con.execute(
                "SELECT 1 FROM shares WHERE tag_id = ? AND user_id = ?", (tag["id"], self.user["id"])).fetchone():
            return tag
        raise ApiError(404, "Tag not found")

    def start_session(self, user_id):
        token = secrets.token_urlsafe(32)
        self.con.execute("DELETE FROM sessions WHERE expires < ?", (int(time.time()),))
        self.con.execute("INSERT INTO sessions VALUES (?, ?, ?)",
                         (digest(token), user_id, int(time.time()) + SESSION_SECONDS))
        self.cookie = f"session={token}; Path=/; HttpOnly; SameSite=Lax; Max-Age={SESSION_SECONDS}"


def me(req):
    u = req.user
    return {"user": {"name": u["name"], "email": u["email"]} if u else None}


def config(req):
    # The browser needs the key to draw the map, so restrict it in Google Cloud Console.
    return {"mapsKey": MAPS_KEY}


def signup(req):
    rate_limit(f"signup:{req.handler.client()}", 10)
    name = field(req.body, "name")
    email = field(req.body, "email", 120).lower()
    password = str(req.body.get("password") or "")
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", email):
        raise ApiError(400, "Please enter a valid email")
    if not 8 <= len(password) <= 128:
        raise ApiError(400, "Password needs at least 8 characters")
    salt = secrets.token_bytes(16)
    try:
        row = req.con.execute(
            "INSERT INTO users (name, email, salt, password, created) VALUES (?, ?, ?, ?, ?) RETURNING id",
            (name, email, salt, hash_password(password, salt), int(time.time()))).fetchone()
    except DUPLICATE:
        raise ApiError(409, "That email already has an account. Log in instead.")
    req.start_session(row["id"])
    return {"ok": True}


def login(req):
    rate_limit(f"login:{req.handler.client()}", 10)
    email = field(req.body, "email", 120).lower()
    password = str(req.body.get("password") or "")[:128]
    user = req.con.execute("SELECT * FROM users WHERE email = ?", (email,)).fetchone()
    salt = user["salt"] if user else b"0" * 16  # hash anyway, so timing does not reveal accounts
    hashed = hash_password(password, salt)
    if not user or not hmac.compare_digest(hashed, user["password"]):
        raise ApiError(401, "Wrong email or password")
    req.start_session(user["id"])
    return {"ok": True}


def logout(req):
    token = req.handler.session_token()
    if token:
        req.con.execute("DELETE FROM sessions WHERE token = ?", (digest(token),))
    req.cookie = "session=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0"
    return {"ok": True}


def delete_account(req):
    """Removes the user and everything recorded about their tags. Asks for the password again."""
    rate_limit(f"delete:{req.user['id']}", 5)
    password = str(req.body.get("password") or "")[:128]
    if not hmac.compare_digest(hash_password(password, bytes(req.user["salt"])), bytes(req.user["password"])):
        raise ApiError(403, "Wrong password")  # not 401: the person stays logged in
    uid = req.user["id"]
    for tag in req.con.execute("SELECT id FROM tags WHERE owner_id = ?", (uid,)).fetchall():
        release_tag(req.con, tag["id"])
    for table in ("shares", "sessions"):
        req.con.execute(f"DELETE FROM {table} WHERE user_id = ?", (uid,))
    req.con.execute("DELETE FROM users WHERE id = ?", (uid,))
    req.cookie = "session=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0"
    return {"ok": True}


def list_tags(req):
    rows = req.con.execute(
        "SELECT * FROM tags WHERE owner_id = ? OR id IN (SELECT tag_id FROM shares WHERE user_id = ?) "
        "ORDER BY name", (req.user["id"], req.user["id"])).fetchall()
    return {"tags": [tag_view(req.con, t, req.user["id"]) for t in rows]}


def claim(req):
    rate_limit(f"claim:{req.user['id']}", 10)
    code = normalize_code(req.body.get("code", ""))
    name = field(req.body, "name", 40)
    kind = req.body.get("kind") if req.body.get("kind") in KINDS else "other"
    tag = req.con.execute("SELECT * FROM tags WHERE code = ?", (code,)).fetchone()
    if not tag:
        raise ApiError(404, "That code is not valid. Check the card inside the box.")
    if tag["owner_id"] and tag["owner_id"] != req.user["id"]:
        raise ApiError(409, "This tag is already registered to another account.")
    req.con.execute("UPDATE tags SET owner_id = ?, name = ?, kind = ? WHERE id = ?",
                    (req.user["id"], name, kind, tag["id"]))
    return {"id": tag["id"]}


def get_tag(req):
    tag = req.tag()
    rows = req.con.execute("SELECT * FROM reports WHERE tag_id = ? ORDER BY time DESC, id DESC LIMIT 100",
                           (tag["id"],)).fetchall()
    return {"tag": tag_view(req.con, tag, req.user["id"]), "history": [report_view(r) for r in rows]}


def update_tag(req):
    tag, body, changes = req.tag(owner_only=True), req.body, {}
    if "name" in body:
        changes["name"] = field(body, "name", 40)
    if body.get("kind") in KINDS:
        changes["kind"] = body["kind"]
    if "lost" in body:
        changes["lost"] = 1 if body["lost"] else 0
    if "phone" in body:
        phone = field(body, "phone", 20, required=False)
        if phone and not re.fullmatch(r"\+?[0-9 ]{7,19}", phone):
            raise ApiError(400, "Phone number can have digits, spaces and a leading + only")
        changes["phone"] = phone
    if "message" in body:
        changes["message"] = field(body, "message", 200, required=False)
    if "zone" in body:
        zone = body["zone"]
        if zone is None:
            changes.update(zone_lat=None, zone_lon=None, zone_radius=None)
        else:
            changes.update(zone_lat=number(zone, "lat", -90, 90), zone_lon=number(zone, "lon", -180, 180),
                           zone_radius=number(zone, "radius", 50, 5000))
    if changes:  # column names come from the fixed keys above, never from the request
        columns = ", ".join(f"{c} = ?" for c in changes)
        req.con.execute(f"UPDATE tags SET {columns} WHERE id = ?", (*changes.values(), tag["id"]))
    return {"ok": True}


def release_tag(con, tag_id):
    """Back to unregistered, with its history gone, so someone else can use it."""
    con.execute("DELETE FROM reports WHERE tag_id = ?", (tag_id,))
    con.execute("DELETE FROM shares WHERE tag_id = ?", (tag_id,))
    con.execute("UPDATE tags SET owner_id = NULL, name = '', lost = 0, phone = '', message = '', "
                "zone_lat = NULL, zone_lon = NULL, zone_radius = NULL WHERE id = ?", (tag_id,))


def remove_tag(req):
    release_tag(req.con, req.tag(owner_only=True)["id"])
    return {"ok": True}


def share(req):
    tag = req.tag(owner_only=True)
    rate_limit(f"share:{req.user['id']}", 20)
    email = field(req.body, "email", 120).lower()
    other = req.con.execute("SELECT id FROM users WHERE email = ?", (email,)).fetchone()
    if not other or other["id"] == req.user["id"]:
        raise ApiError(404, "No other account uses that email. Ask them to sign up first.")
    req.con.execute("INSERT OR IGNORE INTO shares VALUES (?, ?)", (tag["id"], other["id"]))
    return {"ok": True}


def unshare(req):
    tag = req.tag(owner_only=True)
    req.con.execute("DELETE FROM shares WHERE tag_id = ? AND user_id = ?", (tag["id"], int(req.args[1])))
    return {"ok": True}


def device_report(req):
    """Called by tag hardware (for example a GPS + 4G unit). Proves itself with its device key."""
    code = normalize_code(req.body.get("code", ""))
    rate_limit(f"device:{code or req.handler.client()}", 120)
    tag = req.con.execute("SELECT * FROM tags WHERE code = ?", (code,)).fetchone()
    key = req.handler.headers.get("X-Device-Key", "")
    if not tag or not hmac.compare_digest(digest(key), tag["device_key"]):
        raise ApiError(403, "Unknown device")
    add_report(req.con, tag["id"], number(req.body, "lat", -90, 90), number(req.body, "lon", -180, 180),
               number(req.body, "accuracy", 0, 100000), "tag")
    if "battery" in req.body:
        req.con.execute("UPDATE tags SET battery = ? WHERE id = ?",
                        (int(number(req.body, "battery", 0, 100)), tag["id"]))
    return {"ok": True}


def sighting(req):
    """The phone app heard a tag over Bluetooth: store where the phone was.

    Any logged-in app user can report any registered tag, so lost tags can be
    picked up by other people's phones. Nothing about the tag is sent back.
    """
    rate_limit(f"sighting:{req.user['id']}", 1200)  # live tracking sends every 5 s per tag
    tag = req.con.execute("SELECT id, owner_id FROM tags WHERE public_id = ?",
                          (str(req.body.get("id", "")),)).fetchone()
    if not tag or not tag["owner_id"]:
        raise ApiError(404, "Tag is not registered")
    lat, lon = number(req.body, "lat", -90, 90), number(req.body, "lon", -180, 180)
    accuracy = number(req.body, "accuracy", 0, 100000)
    now = int(time.time())
    last = req.con.execute("SELECT * FROM reports WHERE tag_id = ? ORDER BY time DESC, id DESC LIMIT 1",
                           (tag["id"],)).fetchone()
    # standing still: move the last point forward in time instead of filling the history
    if last and last["source"] == "phone" and now - last["time"] < 60 and distance_m(lat, lon, last["lat"], last["lon"]) < 10:
        req.con.execute("UPDATE reports SET time = ?, accuracy = ? WHERE id = ? AND NOT EXISTS (SELECT 1 FROM "
                        "reports AS other WHERE other.tag_id = reports.tag_id AND other.time = ? "
                        "AND other.lat = reports.lat AND other.lon = reports.lon)",
                        (now, accuracy, last["id"], now))
    else:
        add_report(req.con, tag["id"], lat, lon, accuracy, "phone", now)
    return {"ok": True}


def public_tag(req):
    tag = req.con.execute("SELECT * FROM tags WHERE public_id = ?", (req.args[0],)).fetchone()
    if not tag:
        raise ApiError(404, "This tag does not exist")
    return tag


def found_info(req):
    tag = public_tag(req)
    if not tag["owner_id"]:
        return {"unclaimed": True}
    info = {"name": tag["name"], "kind": tag["kind"], "lost": bool(tag["lost"])}
    if tag["lost"]:  # the owner's number is shown only while they ask for help
        info.update(phone=tag["phone"], message=tag["message"])
    return info


def found_report(req):
    rate_limit(f"found:{req.handler.client()}", 6)
    tag = public_tag(req)
    if not tag["owner_id"]:
        raise ApiError(409, "This tag is not registered yet")
    add_report(req.con, tag["id"], number(req.body, "lat", -90, 90), number(req.body, "lon", -180, 180),
               number(req.body, "accuracy", 0, 100000), "finder")
    return {"ok": True}


# (method, path pattern, function, needs login)
ROUTES = [
    ("GET", r"/api/me", me, False),
    ("GET", r"/api/config", config, True),
    ("POST", r"/api/me/delete", delete_account, True),
    ("POST", r"/api/signup", signup, False),
    ("POST", r"/api/login", login, False),
    ("POST", r"/api/logout", logout, False),
    ("GET", r"/api/tags", list_tags, True),
    ("POST", r"/api/tags/claim", claim, True),
    ("GET", r"/api/tags/(\d{1,9})", get_tag, True),
    ("PATCH", r"/api/tags/(\d{1,9})", update_tag, True),
    ("DELETE", r"/api/tags/(\d{1,9})", remove_tag, True),
    ("POST", r"/api/tags/(\d{1,9})/family", share, True),
    ("DELETE", r"/api/tags/(\d{1,9})/family/(\d{1,9})", unshare, True),
    ("POST", r"/api/device/report", device_report, False),
    ("POST", r"/api/sighting", sighting, True),
    ("GET", r"/api/found/([\w-]{6,32})", found_info, False),
    ("POST", r"/api/found/([\w-]{6,32})", found_report, False),
]

FILES = {
    "/": ("index.html", "text/html; charset=utf-8"),
    "/app.js": ("app.js", "text/javascript; charset=utf-8"),
    "/app.css": ("app.css", "text/css; charset=utf-8"),
    "/icon.svg": ("icon.svg", "image/svg+xml"),
    "/manifest.webmanifest": ("manifest.webmanifest", "application/manifest+json"),
    "/privacy.html": ("privacy.html", "text/html; charset=utf-8"),
}

# Google Maps needs these extra sources (from Google's published list), only when a key is set.
GOOGLE = "https://*.googleapis.com https://*.gstatic.com https://*.google.com https://*.googleusercontent.com"
EXTRA = {"script": f" {GOOGLE} 'unsafe-eval' blob:", "img": f" {GOOGLE}", "connect": f" {GOOGLE} data: blob:"} if MAPS_KEY else {}

CSP = (
    f"default-src 'none'; script-src 'self' https://unpkg.com{EXTRA.get('script', '')}; "
    "style-src 'self' 'unsafe-inline' https://unpkg.com https://fonts.googleapis.com; "
    "font-src https://fonts.gstatic.com; "
    f"img-src 'self' data: https://tile.openstreetmap.org https://unpkg.com{EXTRA.get('img', '')}; "
    f"connect-src 'self'{EXTRA.get('connect', '')}; "
    "frame-src https://*.google.com; worker-src blob:; "
    "manifest-src 'self'; base-uri 'none'; frame-ancestors 'none'"
)


class Handler(BaseHTTPRequestHandler):
    def client(self):
        # behind Vercel's proxy the caller's address arrives in a header
        forwarded = self.headers.get("x-forwarded-for", "") if ON_VERCEL else ""
        return forwarded.split(",")[0].strip() or self.client_address[0]

    def session_token(self):
        try:
            morsel = SimpleCookie(self.headers.get("Cookie", "")).get("session")
        except CookieError:
            return None
        return morsel.value if morsel else None

    def current_user(self, con):
        token = self.session_token()
        if not token:
            return None
        return con.execute("SELECT users.* FROM sessions JOIN users ON users.id = sessions.user_id "
                           "WHERE token = ? AND expires > ?", (digest(token), int(time.time()))).fetchone()

    def reply(self, status, data, content_type="application/json", cookie=None):
        body = data if isinstance(data, bytes) else json.dumps(data).encode()
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy", CSP)
        if cookie:
            self.send_header("Set-Cookie", cookie + ("; Secure" if SECURE_COOKIE else ""))
        self.end_headers()
        self.wfile.write(body)

    def read_body(self):
        length = int(self.headers.get("Content-Length") or 0)
        if length > 10_000:
            raise ApiError(413, "Request too large")
        try:
            body = json.loads(self.rfile.read(length) or b"{}")
        except ValueError:
            raise ApiError(400, "Bad request")
        if not isinstance(body, dict):
            raise ApiError(400, "Bad request")
        return body

    def handle_request(self):
        parts = urlsplit(self.path)
        path = parts.path
        rewritten = parse_qs(parts.query).get("__path")  # set by the rewrite in vercel.json
        if rewritten:
            path = "/api/" + rewritten[0].strip("/")
        try:
            if ON_VERCEL and not DATABASE_URL:
                raise ApiError(503, "The database is not set up yet: add DATABASE_URL in Vercel.")
            if self.command == "GET" and not path.startswith("/api/"):
                name, content_type = FILES.get("/" if path.startswith("/t/") else path, (None, None))
                if not name:
                    raise ApiError(404, "Not found")
                return self.reply(200, (STATIC / name).read_bytes(), content_type)
            for method, pattern, function, needs_login in ROUTES:
                match = re.fullmatch(pattern, path)
                if method != self.command or not match:
                    continue
                body = {}
                if self.command != "GET":
                    # Other websites cannot add this header, so they cannot act as the logged-in user
                    if function is not device_report and self.headers.get("X-App") != "1":
                        raise ApiError(403, "Forbidden")
                    body = self.read_body()
                with closing(connect()) as con, con:
                    user = self.current_user(con)
                    if needs_login and not user:
                        raise ApiError(401, "Please log in")
                    req = Request(self, con, user, body, match.groups())
                    result = function(req)
                return self.reply(200, result, cookie=req.cookie)
            raise ApiError(404, "Not found")
        except ApiError as error:
            self.reply(error.status, {"error": str(error)})
        except Exception:
            self.log_error("Unhandled error on %s", path)
            import traceback
            traceback.print_exc()
            self.reply(500, {"error": "Something went wrong on our side"})

    do_GET = do_POST = do_PATCH = do_DELETE = handle_request

    def log_request(self, *args):
        pass


def main():
    init_db()
    print(f"FindTag is running at http://127.0.0.1:{PORT}")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()


if __name__ == "__main__":
    main()
