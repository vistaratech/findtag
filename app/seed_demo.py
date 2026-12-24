"""Make a demo account with sample tags (made-up locations around Erode) for showing the app."""
import secrets
import time
from contextlib import closing

import server

# Test credentials for the local demo only. Do not run this on a real server.
EMAIL = "demo@findtag.test"
PASSWORD = "demo-pass-123"

TAGS = [
    # name, kind, battery, zone (lat, lon, radius), points (minutes ago, lat, lon, accuracy)
    ("Bruno", "dog", 82, (11.3410, 77.7172, 300),
     [(3, 11.34150, 77.71760, 18), (25, 11.34080, 77.71690, 25), (70, 11.34010, 77.71600, 40)]),
    ("School bag", "bag", 64, None,
     [(14, 11.34620, 77.72410, 22), (55, 11.34400, 77.72100, 30)]),
    ("Red cycle", "bike", 37, (11.3380, 77.7120, 200),
     [(8, 11.34390, 77.70780, 35), (90, 11.33810, 77.71190, 20)]),
]


def main():
    if server.DATABASE_URL:
        raise SystemExit("The demo password is public, so this never runs against a real database.")
    server.init_db()
    with closing(server.connect()) as con, con:
        if con.execute("SELECT 1 FROM users WHERE email = ?", (EMAIL,)).fetchone():
            print("Demo account already exists.")
        else:
            salt = secrets.token_bytes(16)
            user = con.execute(
                "INSERT INTO users (name, email, salt, password, created) VALUES (?, ?, ?, ?, ?) RETURNING id",
                ("Demo", EMAIL, salt, server.hash_password(PASSWORD, salt), int(time.time()))).fetchone()["id"]
            for name, kind, battery, zone, points in TAGS:
                code, _, _ = server.create_tag(con)
                lat, lon, radius = zone or (None, None, None)
                tag_id = con.execute("SELECT id FROM tags WHERE code = ?", (code,)).fetchone()["id"]
                con.execute("UPDATE tags SET owner_id = ?, name = ?, kind = ?, battery = ?, zone_lat = ?, zone_lon = ?, "
                            "zone_radius = ? WHERE id = ?", (user, name, kind, battery, lat, lon, radius, tag_id))
                for minutes, p_lat, p_lon, accuracy in points:
                    server.add_report(con, tag_id, p_lat, p_lon, accuracy, "tag", time.time() - minutes * 60)
            print("Demo account created. The login is at the top of seed_demo.py.")
        code, _, _ = server.create_tag(con)
        print(f"A spare unregistered tag code to try 'Add a new tag': {code}")


if __name__ == "__main__":
    main()
