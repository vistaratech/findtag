# FindTag

A small Bluetooth tag (ESP32-C3) for dogs, bags and keys, with a web app and an Android app.

| Folder | What is in it |
|---|---|
| `app/` | Web app and API (Python). Runs on a laptop or on Vercel |
| `android/` | Android app: the web app plus Bluetooth radar, alerts and live location |
| `firmware/` | ESP32-C3 firmware (ESP-IDF 5.5) |
| `hardware/` | 3D printable collar case (STL) |

## What it can and cannot do

The tag has no GPS. It is found when a phone running the FindTag app (with "Start watching" on)
comes within Bluetooth range, about 10 to 30 m. That phone's location is what you see on the map.
With no phone nearby, you see the last place it was heard. It is not a safety device for children.

## Deploy the web app on Vercel

1. Import this repository in Vercel and set **Root Directory** to `app`. Framework preset: Other.
2. Add a Postgres database (for example Neon, from Vercel's Storage tab) so that `DATABASE_URL` is set.
3. Add the environment variable `GOOGLE_MAPS_API_KEY` (optional; without it the map is OpenStreetMap).
   Restrict the key to your site's address and to the Maps JavaScript API.
4. Deploy. The tables are created on the first request.
5. Create tag codes against the same database, from your laptop:

   ```powershell
   cd app
   pip install "psycopg[binary]"
   $env:DATABASE_URL = "<the connection string from Vercel>"
   python make_codes.py 5
   ```

6. Put your contact email in `app/public/privacy.html`.

## Run on a laptop

```powershell
cd app
python seed_demo.py   # optional demo data
python server.py      # http://127.0.0.1:8800
```

## Android app

```powershell
cd android
gradle assembleDebug "-PfindtagServer=https://your-app.vercel.app"
```

The APK appears in `android/app/build/outputs/apk/debug/`. Without `-PfindtagServer` it talks to
`http://localhost:8800` over USB (`adb reverse tcp:8800 tcp:8800`).

## Firmware

```powershell
copy firmware\main\tag_id.example.h firmware\main\tag_id.h   # then put the tag's id in it
idf.py -C firmware -p COM3 flash
```

ESP-IDF does not build from a path that contains spaces.

## Before selling

Password reset and email verification are not built. Battery life of the current firmware is short.
Check radio (WPC) and battery (BIS) approvals, and the DPDP Act for location data, before selling.
A LiPo cell on a pet needs a sealed, bite-resistant case, and should be checked by someone qualified.
