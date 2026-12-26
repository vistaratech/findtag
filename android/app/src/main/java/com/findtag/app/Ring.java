package com.findtag.app;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.UUID;
import java.util.function.Consumer;

/** Connects to a tag that is in range, asks it to ring or to blink its light, and lets go again. */
@SuppressLint("MissingPermission") // the caller checks BLUETOOTH_CONNECT first
final class Ring {
    // the same two ids as in the firmware
    private static final UUID SERVICE = UUID.fromString("6f1d0001-7a9e-4c3b-9f51-2d8c1e0a4b10");
    private static final UUID CONTROL = UUID.fromString("6f1d0002-7a9e-4c3b-9f51-2d8c1e0a4b10");
    private static final long GIVE_UP_MS = 12_000;
    static final byte SOUND = 1, LIGHT = 2; // what to ask for, as in the firmware
    static final String DONE = "";          // the answer when the tag has accepted it

    private static boolean busy;

    /** Call on the main thread. The answer comes back on it too, as a line to show the user. */
    static void send(Context context, String address, byte request, Consumer<String> answer) {
        if (busy) return;
        BluetoothAdapter adapter = ((BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE)).getAdapter();
        if (address == null || adapter == null || !adapter.isEnabled()) {
            answer.accept("Tag is not in range");
            return;
        }
        busy = true;
        Handler main = new Handler(Looper.getMainLooper());
        BluetoothGatt[] link = new BluetoothGatt[1];
        boolean[] done = {false};
        Consumer<String> finish = words -> main.post(() -> {
            if (done[0]) return;
            done[0] = true;
            busy = false;
            main.removeCallbacksAndMessages(done);
            if (link[0] != null) {
                link[0].disconnect();
                link[0].close();
            }
            answer.accept(words);
        });
        main.postAtTime(() -> finish.accept("Could not reach the tag. Go closer and try again."),
                done, android.os.SystemClock.uptimeMillis() + GIVE_UP_MS);

        BluetoothDevice tag = adapter.getRemoteDevice(address);
        link[0] = tag.connectGatt(context, false, new BluetoothGattCallback() {
            @Override
            public void onConnectionStateChange(BluetoothGatt gatt, int status, int state) {
                if (state == BluetoothProfile.STATE_CONNECTED) gatt.discoverServices();
                else finish.accept("Could not connect to the tag. Try again.");
            }

            @Override
            public void onServicesDiscovered(BluetoothGatt gatt, int status) {
                BluetoothGattService service = gatt.getService(SERVICE);
                BluetoothGattCharacteristic control = service == null ? null : service.getCharacteristic(CONTROL);
                if (control == null) {
                    finish.accept("This tag cannot ring yet: it needs the new firmware.");
                    return;
                }
                write(gatt, control, request);
            }

            @Override
            public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic control, int status) {
                finish.accept(status == BluetoothGatt.GATT_SUCCESS ? DONE
                        : "The tag did not accept that: it needs the newest firmware.");
            }
        }, BluetoothDevice.TRANSPORT_LE);
    }

    @SuppressWarnings("deprecation") // the newer call needs Android 13
    private static void write(BluetoothGatt gatt, BluetoothGattCharacteristic control, byte request) {
        byte[] value = {request};
        if (Build.VERSION.SDK_INT >= 33) {
            gatt.writeCharacteristic(control, value, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        } else {
            control.setValue(value);
            gatt.writeCharacteristic(control);
        }
    }
}
