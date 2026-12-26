package com.findtag.app;

import java.util.Arrays;

/**
 * Guesses which way a tag is from how strong its signal is while the user turns round:
 * the holder's body weakens the signal when the tag is behind them. Rough by nature.
 * Plain Java, so that it can be tested without a phone.
 */
final class Direction {
    private static final int SECTORS = 24;         // 15 degrees each
    private static final long KEEP_MS = 20_000;    // older readings were taken somewhere else
    private static final float ENOUGH_TURNED = 0.7f;
    private static final double CLEAR_DB = 2.5;    // smaller swings are just noise

    private final double[] level = new double[SECTORS];
    private final long[] at = new long[SECTORS];
    private final boolean[] used = new boolean[SECTORS];

    /** heading: where the camera points, in degrees. */
    void add(float heading, int rssi, long now) {
        int i = (int) (((heading % 360 + 360) % 360) / (360f / SECTORS)) % SECTORS;
        level[i] = fresh(i, now) ? level[i] * 0.8 + rssi * 0.2 : rssi;
        at[i] = now;
        used[i] = true;
    }

    void clear() {
        Arrays.fill(used, false);
    }

    /** The recent signal in each piece of the circle, NaN where there is none. */
    float[] levels(long now) {
        float[] pieces = new float[SECTORS];
        for (int i = 0; i < SECTORS; i++) pieces[i] = fresh(i, now) ? (float) level[i] : Float.NaN;
        return pieces;
    }

    /** How much of the circle has recent readings, 0 to 1. */
    float covered(long now) {
        int count = 0;
        for (int i = 0; i < SECTORS; i++) if (fresh(i, now)) count++;
        return count / (float) SECTORS;
    }

    /** Degrees 0..360 towards the tag, or -1 while there is no clear answer. */
    float estimate(long now) {
        int count = 0;
        double mean = 0;
        for (int i = 0; i < SECTORS; i++) {
            if (!fresh(i, now)) continue;
            mean += level[i];
            count++;
        }
        if (count < SECTORS * ENOUGH_TURNED) return -1;
        mean /= count;
        double x = 0, y = 0;
        for (int i = 0; i < SECTORS; i++) {
            if (!fresh(i, now)) continue;
            double angle = 2 * Math.PI * (i + 0.5) / SECTORS;
            x += (level[i] - mean) * Math.cos(angle);
            y += (level[i] - mean) * Math.sin(angle);
        }
        if (2 * Math.hypot(x, y) / count < CLEAR_DB) return -1;
        return (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
    }

    private boolean fresh(int i, long now) {
        return used[i] && now - at[i] <= KEEP_MS;
    }
}
