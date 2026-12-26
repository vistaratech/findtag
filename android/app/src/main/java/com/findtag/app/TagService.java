package com.findtag.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Listens for FindTag tags, also with the screen off. Sends the phone's location for every tag
 * it hears, and warns when one of the user's own tags goes out of range.
 * Permissions are checked by NearbyActivity before this service is started.
 */
@SuppressLint("MissingPermission")
public class TagService extends Service {
    static final class Seen {
        volatile String address; // the tag's Bluetooth address, to connect to it
        volatile double rssi;
        volatile long at;        // elapsed-time clock, ms
        volatile long sentAt;
        boolean alerted;
    }

    /** Gets every single reading, on the main thread. Used by the camera screen. */
    interface Listener {
        void heard(String id, int rssi);
    }

    static volatile Listener listener;
    static final Map<String, Seen> SEEN = new ConcurrentHashMap<>();
    static final long OUT_OF_RANGE_MS = 30_000;
    static final long SEND_EVERY_MS = 5_000; // live tracking while a tag is in range
    static volatile boolean running;
    static volatile String note = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private BluetoothLeScanner scanner;
    private LocationManager locations;
    private volatile Location location;
    private long scanStarted, tagsFetched;
    private Boolean preciseLocation; // null until first asked

    private final ScanCallback scan = new ScanCallback() {
        @Override
        public void onScanResult(int type, ScanResult result) {
            ScanRecord record = result.getScanRecord();
            byte[] data = record == null ? null : record.getManufacturerSpecificData(0xFFFF);
            if (data == null || data.length < 15) return;
            String id = new String(data, 3, 12, StandardCharsets.US_ASCII);
            Seen seen = SEEN.computeIfAbsent(id, key -> new Seen());
            long now = SystemClock.elapsedRealtime();
            seen.address = result.getDevice().getAddress();
            seen.rssi = now - seen.at > 10_000 ? result.getRssi() : seen.rssi * 0.6 + result.getRssi() * 0.4;
            seen.at = now;
            if (BuildConfig.DEBUG) Log.d("FindTagSignal", String.valueOf(result.getRssi())); // for tuning
            Listener watching = listener;
            if (watching != null) watching.heard(id, result.getRssi());
            send(id, seen);
        }

        @Override
        public void onScanFailed(int error) {
            note = "Bluetooth scan failed (code " + error + "). Turn Bluetooth off and on.";
        }
    };

    private final LocationListener where = new LocationListener() {
        @Override
        public void onLocationChanged(Location fresh) {
            Location old = location;
            // a rough fix never replaces a good one that is still recent
            if (old == null || fresh.getAccuracy() <= old.getAccuracy() * 1.5f
                    || fresh.getTime() - old.getTime() > 30_000) location = fresh;
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }

        @Override
        public void onProviderEnabled(String provider) {
        }

        @Override
        public void onProviderDisabled(String provider) {
        }
    };

    private final BroadcastReceiver bluetoothState = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_TURNING_OFF) {
                alert(2, "FindTag stopped watching", "Bluetooth was turned off.");
                stopSelf();
            }
        }
    };

    /** Remembers the choice, so watching carries on by itself the next time the app is opened. */
    static void setWanted(Context context, boolean wanted) {
        context.getSharedPreferences("findtag", 0).edit().putBoolean("watch", wanted).apply();
    }

    /** Call while the app is on screen: Android only allows this service to start from there. */
    static void resume(Context context) {
        if (running || !context.getSharedPreferences("findtag", 0).getBoolean("watch", false)) return;
        boolean allowed = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                && (Build.VERSION.SDK_INT < 31 || context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                == PackageManager.PERMISSION_GRANTED);
        BluetoothAdapter adapter = ((BluetoothManager) context.getSystemService(BLUETOOTH_SERVICE)).getAdapter();
        if (allowed && adapter != null && adapter.isEnabled()) {
            context.startForegroundService(new Intent(context, TagService.class));
        }
    }

    private void send(String id, Seen seen) {
        Location spot = location;
        long now = SystemClock.elapsedRealtime();
        boolean fresh = spot != null && System.currentTimeMillis() - spot.getTime() < 180_000;
        if (!fresh || now - seen.sentAt < SEND_EVERY_MS) return;
        seen.sentAt = now;
        network.execute(() -> {
            try {
                JSONObject body = new JSONObject().put("id", id).put("lat", spot.getLatitude())
                        .put("lon", spot.getLongitude()).put("accuracy", spot.getAccuracy());
                Api.call("POST", "/api/sighting", body);
                note = "Live · sent at " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date())
                        + " · accurate to " + Math.round(spot.getAccuracy()) + " m"
                        + (spot.getAccuracy() > 50 ? "\nTurn Wi-Fi on, or go outdoors, for a closer fix" : "");
            } catch (Api.Status status) {
                note = status.code == 401 ? "Log in to send locations" : "Location not accepted (" + status.code + ")";
            } catch (Exception e) {
                note = "Server not reachable, will try again";
            }
        });
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.elapsedRealtime();
            for (Tags.Tag tag : Tags.mine(TagService.this)) {
                Seen seen = SEEN.get(tag.id);
                if (seen == null) continue; // never heard since watching started
                boolean gone = now - seen.at > OUT_OF_RANGE_MS;
                if (gone && !seen.alerted) alert(tag.id.hashCode(), tag.name + " is out of range",
                        "Last heard half a minute ago.");
                if (!gone && seen.alerted) manager().cancel(tag.id.hashCode());
                seen.alerted = gone;
            }
            // GPS every 2 s costs battery, so only while a tag is actually nearby
            boolean nearby = SEEN.values().stream().anyMatch(s -> now - s.at < OUT_OF_RANGE_MS);
            if (preciseLocation == null || preciseLocation != nearby) listenForLocation(nearby);
            if (now - tagsFetched > 60_000) {
                tagsFetched = now;
                network.execute(() -> {
                    try {
                        Tags.refresh(TagService.this);
                    } catch (IOException ignored) {
                        // keep the tags we already know
                    }
                });
            }
            if (now - scanStarted > 25 * 60_000) { // Android slows down very long scans
                stopScan();
                startScan();
            }
            handler.postDelayed(this, 5000);
        }
    };

    private void listenForLocation(boolean precise) {
        preciseLocation = precise;
        locations.removeUpdates(where);
        long every = precise ? 1_000 : 20_000;
        // "fused" mixes GPS, Wi-Fi and mobile towers, which is what gets close to the real spot
        for (String provider : new String[]{"fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            if (!locations.getAllProviders().contains(provider)) continue;
            Location last = locations.getLastKnownLocation(provider);
            if (last != null) where.onLocationChanged(last);
            if (Build.VERSION.SDK_INT >= 31) {
                LocationRequest request = new LocationRequest.Builder(every)
                        .setQuality(precise ? LocationRequest.QUALITY_HIGH_ACCURACY
                                : LocationRequest.QUALITY_BALANCED_POWER_ACCURACY)
                        .build();
                locations.requestLocationUpdates(provider, request, getMainExecutor(), where);
            } else {
                locations.requestLocationUpdates(provider, every, 0, where, Looper.getMainLooper());
            }
        }
    }

    private NotificationManager manager() {
        return (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    }

    private Notification.Builder notification(String channel, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, NearbyActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title).setContentText(text).setContentIntent(open);
    }

    private void alert(int id, String title, String text) {
        manager().notify(id, notification("alert", title, text).setAutoCancel(true).build());
    }

    private void startScan() {
        BluetoothAdapter adapter = ((BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
        scanner = adapter == null ? null : adapter.getBluetoothLeScanner();
        if (scanner == null) {
            note = "Turn Bluetooth on, then start again";
            stopSelf();
            return;
        }
        ScanFilter ours = new ScanFilter.Builder().setManufacturerData(0xFFFF, new byte[]{'F', 'T', 1}).build();
        ScanSettings fast = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
        scanner.startScan(Collections.singletonList(ours), fast, scan);
        scanStarted = SystemClock.elapsedRealtime();
    }

    private void stopScan() {
        BluetoothAdapter adapter = ((BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
        if (scanner != null && adapter != null && adapter.isEnabled()) scanner.stopScan(scan);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;

        NotificationChannel quiet = new NotificationChannel("watch", "Watching", NotificationManager.IMPORTANCE_LOW);
        NotificationChannel loud = new NotificationChannel("alert", "Out of range alerts", NotificationManager.IMPORTANCE_HIGH);
        loud.enableVibration(true);
        loud.setVibrationPattern(new long[]{0, 400, 200, 400, 200, 800});
        manager().createNotificationChannel(quiet);
        manager().createNotificationChannel(loud);

        Notification ongoing = notification("watch", "FindTag is watching", "Listening for your tags").setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, ongoing, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    | ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(1, ongoing);
        }

        SEEN.clear();
        note = "";
        running = true;
        registerReceiver(bluetoothState, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
        locations = (LocationManager) getSystemService(LOCATION_SERVICE);
        preciseLocation = null; // the first tick starts location updates
        startScan();
        handler.post(tick);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (running) {
            running = false;
            handler.removeCallbacks(tick);
            stopScan();
            locations.removeUpdates(where);
            unregisterReceiver(bluetoothState);
        }
        network.shutdown();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
