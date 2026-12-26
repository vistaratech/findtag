package com.findtag.app;

/**
 * Remembers how the phone was held during the last moments, so that each camera picture can be
 * matched with the position it was really taken in. Plain Java; safe to use from two threads.
 */
final class Motion {
    private static final int KEEP = 64;
    private final long[] times = new long[KEEP];
    private final float[][] poses = new float[KEEP][9];
    private int count; // how many were ever added

    synchronized void add(long nanos, float[] rotation) {
        int i = count++ % KEEP;
        times[i] = nanos;
        System.arraycopy(rotation, 0, poses[i], 0, 9);
    }

    /** Fills in the rotation at that moment. False if it is not known. */
    synchronized boolean at(long nanos, float[] rotation) {
        int after = -1;
        for (int k = count - 1; k >= Math.max(0, count - KEEP); k--) {
            int i = k % KEEP;
            if (times[i] > nanos) {
                after = i;
                continue;
            }
            if (after < 0) { // newer than the newest: fine if only just
                System.arraycopy(poses[i], 0, rotation, 0, 9);
                return nanos - times[i] < 100_000_000L;
            }
            // between two readings that are only a few milliseconds apart a straight blend is close enough
            float share = (nanos - times[i]) / (float) (times[after] - times[i]);
            for (int c = 0; c < 9; c++) rotation[c] = poses[i][c] + share * (poses[after][c] - poses[i][c]);
            return true;
        }
        return false;
    }
}
