"""Vercel entry point: every /api/... request is rewritten here (see vercel.json)."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import server  # noqa: E402

if server.DATABASE_URL:
    server.init_db()  # creates the tables the first time; later runs change nothing


class handler(server.Handler):
    pass
