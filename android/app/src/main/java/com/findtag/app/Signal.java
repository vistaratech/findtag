package com.findtag.app;

import java.util.ArrayDeque;
import java.util.Arrays;

/** Steadies the jumpy Bluetooth signal strength and says whether it is rising or falling. Plain Java. */
final class Signal {
    private static final long KEEP_MS = 8_000, NOW_MS = 2_500;
    private static final float CHANGE_DB = 4; // less than this is just flicker

    private final ArrayDeque<long[]> readings = new ArrayDeque<>(); // time, dBm

    void add(int rssi, long now) {
        readings.add(new long[]{now, rssi});
        while (now - readings.peek()[0] > KEEP_MS) readings.remove();
    }

    /** The middle of the latest readings, which one wild reading cannot move; NaN if there are none. */
    float level(long now) {
        return median(now - NOW_MS, now);
    }

    /** 1: getting stronger, -1: getting weaker, 0: about the same. */
    int trend(long now) {
        float recent = median(now - NOW_MS, now), before = median(now - KEEP_MS, now - NOW_MS - 1);
        if (Float.isNaN(recent) || Float.isNaN(before)) return 0;
        return recent - before >= CHANGE_DB ? 1 : before - recent >= CHANGE_DB ? -1 : 0;
    }

    /** 0 (barely heard) to 1 (right next to it). */
    static float strength(float level) {
        return Math.max(0, Math.min(1, (level + 95) / 45));
    }

    private float median(long from, long to) {
        float[] values = new float[readings.size()];
        int count = 0;
        for (long[] reading : readings) if (reading[0] >= from && reading[0] <= to) values[count++] = reading[1];
        if (count == 0) return Float.NaN;
        Arrays.sort(values, 0, count);
        return (values[(count - 1) / 2] + values[count / 2]) / 2;
    }
}
