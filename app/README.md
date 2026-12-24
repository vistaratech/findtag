# FindTag (working name)

Web app for tags: sign up, register a tag with the code from its box, see it on a map,
set a safe zone, turn on lost mode, share with family. A finder who scans the tag's
QR code can call the owner or send their location.

## Run

```powershell
cd app
python seed_demo.py      # optional: demo account and sample tags
python server.py         # http://127.0.0.1:8800
```

The demo login is at the top of `seed_demo.py`. All data is in `data.db`; delete it to start again.

| Script | What it does |
|---|---|
| `make_codes.py 10` | Create 10 new tags: box code, device key, QR link |
| `bridge_google.py CODE --watch` | Show your own ESP32 prototype in the app |

## Tag hardware sends locations here

    POST /api/device/report
    X-Device-Key: <device key from make_codes.py>
    {"code": "XXXX-XXXX-XXXX", "lat": 11.341, "lon": 77.717, "accuracy": 15, "battery": 80}

## Before selling

- **Do not use the Google route for customers.** GoogleFindMyTools is unofficial, needs each
  person's Google login (near-full account access), and is GPL-3.0. Sold tags need their own
  GPS + 4G hardware that reports to this server, or Google's official Find Hub partner
  programme (those tags show in Google's app, not in this one).
- Host on a real server with HTTPS (set `FINDTAG_HTTPS=1` behind the proxy). Phones only
  share location over HTTPS.
- Add password reset, email verification, backups and a privacy policy. Self-host the
  Leaflet and QR libraries, and use a paid map tile provider once traffic grows.
- India: check WPC approval for the radio, BIS for the battery, and the DPDP Act rules for
  children's data with a consultant.
- Safety: a LiPo cell on a child or a dog needs a sealed, bite-proof enclosure.
