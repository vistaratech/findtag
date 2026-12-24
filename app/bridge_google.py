"""Show YOUR OWN ESP32 prototype (Google Find Hub) inside the app.

    python bridge_google.py XXXX-XXXX-XXXX            copy its locations once
    python bridge_google.py XXXX-XXXX-XXXX --watch    keep copying every 5 minutes

The code is the one you registered in the app. This uses your own saved Google
login, so it is for your prototype only, never for customers.
"""
import json
import subprocess
import sys
import time
from contextlib import closing
from pathlib import Path

import server

ROOT = Path(__file__).resolve().parent.parent
PYTHON = ROOT / "GoogleFindMyTools" / "venv" / "Scripts" / "python.exe"
LOCATE = ROOT / "dogfinder" / "locate.py"


def fetch():
    done = subprocess.run([str(PYTHON), "-u", str(LOCATE)], stdin=subprocess.DEVNULL, capture_output=True,
                          encoding="utf-8", errors="replace", timeout=90)
    for line in done.stdout.splitlines():
        if line.startswith("@@RESULT@@"):
            return json.loads(line[len("@@RESULT@@"):])["locations"]
    raise RuntimeError((done.stderr.strip().splitlines() or ["The check failed."])[-1])


def registered_tag(code):
    with closing(server.connect()) as con, con:
        return con.execute("SELECT id FROM tags WHERE code = ? AND owner_id IS NOT NULL", (code,)).fetchone()


def copy_once(code):
    found = [x for x in fetch() if "lat" in x]
    with closing(server.connect()) as con, con:
        tag = con.execute("SELECT id FROM tags WHERE code = ? AND owner_id IS NOT NULL", (code,)).fetchone()
        if not tag:
            return  # removed from the account while we were asking Google
        for x in found:
            server.add_report(con, tag["id"], x["lat"], x["lon"], x["accuracy"], "tag", x["time"])
    print(f"{time.strftime('%H:%M')}  {len(found)} location(s) from Google")


def main():
    code = server.normalize_code(sys.argv[1] if len(sys.argv) > 1 else "")
    if not code:
        sys.exit(__doc__)
    server.init_db()
    if not registered_tag(code):
        if "--watch" not in sys.argv:
            sys.exit("Register that code in the app first.")
        print(f"Waiting for {code} to be registered in the app...", flush=True)
        while not registered_tag(code):
            time.sleep(10)
    while True:
        try:
            copy_once(code)
        except (RuntimeError, subprocess.TimeoutExpired) as ex:
            print(f"Could not get a location: {ex}")
        if "--watch" not in sys.argv:
            return
        time.sleep(300)


if __name__ == "__main__":
    main()
