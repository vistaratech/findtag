package com.findtag.app;

import java.util.Arrays;

/**
 * Finds the tag's blinking light in the camera pictures. Unlike signal strength this is exact: it
 * says where the light really is, but only while the camera can see it.
 *
 * The room is divided into small fixed directions. For each one it follows how blue-bright that
 * spot is over the last couple of seconds, and looks for a spot that changes in the tag's rhythm
 * and in no other. Because the directions are fixed in the room, the phone may move meanwhile.
 * Plain Java, so that it can be tested without a phone.
 */
final class Blink {
    static final double PERIOD_S = 0.3;            // on and off again: see HALF_BLINK_MS in the firmware
    private static final double STEP = Math.toRadians(0.75);
    private static final int AROUND = 480, UP = 201; // directions: a full turn, and 75 degrees up and down
    private static final float MEMORY_S = 1.6f;
    private static final float ENOUGH_S = 0.85f;   // watched this long (weighted) before judging
    private static final float SWING = 9;          // least change in brightness, of 255
    private static final float PURE = 0.52f;       // share of the change that keeps the rhythm; ideal 0.81

    private final int width, height, block, cols, rows;
    private final float focal;                     // in picture pixels
    private final boolean flipped;                 // the chip is mounted the other way round
    private final int[] blocks;                    // brightest blue in each small block of the picture

    private final int cells = AROUND * UP;
    private final float[] east = new float[cells], north = new float[cells], above = new float[cells];
    private final float[] weight = new float[cells], sum = new float[cells], squares = new float[cells];
    private final float[] cosine = new float[cells], sine = new float[cells];
    private final float[] sumCos = new float[cells], sumSin = new float[cells];
    private final double[] last = new double[cells];

    private double previous = -1;
    private int candidate = -1, agreed;
    private float[] spot;                          // the light's direction in the room
    private double spotAt = -1;

    /** width and height of the pictures as the chip delivers them (lying down); degrees it is turned by. */
    Blink(int width, int height, float focal, int chipDegrees) {
        this.width = width;
        this.height = height;
        this.focal = focal;
        flipped = chipDegrees == 270;
        block = Math.max(2, width / 160);
        cols = width / block;
        rows = height / block;
        blocks = new int[cols * rows];
        for (int u = 0; u < UP; u++) {
            double tilt = (u - UP / 2) * STEP;
            for (int a = 0; a < AROUND; a++) {
                int i = u * AROUND + a;
                east[i] = (float) (Math.cos(tilt) * Math.sin(a * STEP));
                north[i] = (float) (Math.cos(tilt) * Math.cos(a * STEP));
                above[i] = (float) Math.sin(tilt);
            }
        }
    }

    void clear() {
        Arrays.fill(weight, 0);
        Arrays.fill(last, 0);
        previous = -1;
        candidate = -1;
        agreed = 0;
        spot = null;
    }

    /** The light's direction (east, north, up; length 1), or null if it was not seen lately. */
    float[] spot(double now) {
        return spot != null && now - spotAt < 2.5 ? spot : null;
    }

    /**
     * One picture. y is brightness, u the blue part at half size, as cameras deliver them.
     *
     * @param r    the phone's rotation when the picture was taken (phone to room)
     * @param time in seconds
     */
    void picture(byte[] y, int yRow, byte[] u, int uRow, int uStep, float[] r, double time) {
        float step = previous < 0 ? 0.033f : (float) Math.min(0.1, time - previous);
        previous = time;
        if (step <= 0) return;
        brightest(y, yRow, u, uRow, uStep);

        double turn = 2 * Math.PI * time / PERIOD_S;
        float c = (float) Math.cos(turn), s = (float) Math.sin(turn);
        float usual = (float) Math.exp(-step / MEMORY_S);
        int best = -1;
        float bestSwing = 0;
        for (int i = 0; i < cells; i++) {
            float depth = -(r[2] * east[i] + r[5] * north[i] + r[8] * above[i]);
            if (depth < 0.4f) continue;
            float px = column(r, i, depth), py = line(r, i, depth);
            int col = (int) (px / block), row = (int) (py / block);
            if (col < 1 || row < 1 || col >= cols - 1 || row >= rows - 1) continue;

            int at = row * cols + col, value = 0; // the 3 x 3 blocks around it
            for (int k = at - cols; k <= at + cols; k += cols) {
                value = Math.max(value, Math.max(blocks[k - 1], Math.max(blocks[k], blocks[k + 1])));
            }
            double gap = time - last[i];
            float keep = gap > 0.5 ? 0 : gap < step * 1.5 ? usual : (float) Math.exp(-gap / MEMORY_S);
            last[i] = time;
            weight[i] = weight[i] * keep + step;
            sum[i] = sum[i] * keep + step * value;
            squares[i] = squares[i] * keep + step * value * value;
            cosine[i] = cosine[i] * keep + step * value * c;
            sine[i] = sine[i] * keep + step * value * s;
            sumCos[i] = sumCos[i] * keep + step * c;
            sumSin[i] = sumSin[i] * keep + step * s;
            if (weight[i] < ENOUGH_S) continue;
            float swing = swing(i);
            if (swing > SWING && swing > bestSwing && pure(i, swing)) {
                bestSwing = swing;
                best = i;
            }
        }
        judge(best, r, y, yRow, u, uRow, uStep, c, s, time);
    }

    private float swing(int i) {
        float mean = sum[i] / weight[i];
        return 2 * (float) Math.hypot(cosine[i] - mean * sumCos[i], sine[i] - mean * sumSin[i]) / weight[i];
    }

    /** Shaking hands and other lights change a spot too, but not only in the tag's rhythm. */
    private boolean pure(int i, float swing) {
        float mean = sum[i] / weight[i], spread = squares[i] / weight[i] - mean * mean;
        return swing * swing / 2 > PURE * spread;
    }

    /** Believes a light only when it is a single small spot, and stays where it is. */
    private void judge(int best, float[] r, byte[] y, int yRow, byte[] u, int uRow, int uStep,
                       float c, float s, double time) {
        if (best < 0) {
            agreed = Math.max(0, agreed - 1);
            return;
        }
        int elsewhere = 0;
        for (int i = 0; i < cells; i++) {
            if (last[i] != time || weight[i] < ENOUGH_S || apart(i, best) < 0.06) continue;
            float swing = swing(i);
            if (swing > SWING && pure(i, swing)) elsewhere++;
        }
        if (elsewhere > 6) { // the whole picture pulses: not a tag
            agreed = 0;
            return;
        }
        agreed = candidate >= 0 && apart(best, candidate) < 0.04 ? agreed + 1 : 1;
        candidate = best;
        if (agreed < 6) return;

        // while it is lit, the brightest pixel near there is the light itself
        float mean = sum[best] / weight[best];
        float x = cosine[best] - mean * sumCos[best], z = sine[best] - mean * sumSin[best];
        boolean lit = (x * c + z * s) > 0.5f * Math.hypot(x, z);
        if (!lit) {
            if (spot != null) spotAt = time;
            return;
        }
        float[] exact = pinpoint(best, r, y, yRow, u, uRow, uStep);
        if (exact == null) return;
        if (spot == null || time - spotAt > 1 || dot(spot, exact) < Math.cos(0.05)) {
            spot = exact;
        } else {
            float[] calm = new float[3];
            for (int k = 0; k < 3; k++) calm[k] = spot[k] * 0.75f + exact[k] * 0.25f;
            float length = (float) Math.sqrt(dot(calm, calm));
            for (int k = 0; k < 3; k++) calm[k] /= length;
            spot = calm;
        }
        spotAt = time;
    }

    private float[] pinpoint(int cell, float[] r, byte[] y, int yRow, byte[] u, int uRow, int uStep) {
        float depth = -(r[2] * east[cell] + r[5] * north[cell] + r[8] * above[cell]);
        if (depth < 0.4f) return null;
        int cx = Math.round(column(r, cell, depth)), cy = Math.round(line(r, cell, depth)), reach = 2 * block;
        int left = Math.max(0, cx - reach), right = Math.min(width - 1, cx + reach);
        int top = Math.max(0, cy - reach), bottom = Math.min(height - 1, cy + reach);
        int most = 0;
        for (int py = top; py <= bottom; py++) {
            for (int px = left; px <= right; px++) most = Math.max(most, blue(y, yRow, u, uRow, uStep, px, py));
        }
        double sx = 0, sy = 0;
        int count = 0;
        for (int py = top; py <= bottom; py++) {
            for (int px = left; px <= right; px++) {
                if (blue(y, yRow, u, uRow, uStep, px, py) < most - 12) continue;
                sx += px;
                sy += py;
                count++;
            }
        }
        if (count == 0) return null;
        // back from the picture to a direction in the room
        float a = (float) (sx / count + 0.5 - width / 2.0) / focal, b = (float) (sy / count + 0.5 - height / 2.0) / focal;
        float side = flipped ? b : -b, up = flipped ? a : -a;
        float[] way = {r[0] * side + r[1] * up - r[2], r[3] * side + r[4] * up - r[5], r[6] * side + r[7] * up - r[8]};
        float length = (float) Math.sqrt(dot(way, way));
        for (int k = 0; k < 3; k++) way[k] /= length;
        return way;
    }

    /** Where a direction falls in the picture. The chip lies on its side in an upright phone. */
    private float column(float[] r, int i, float depth) {
        float up = (r[1] * east[i] + r[4] * north[i] + r[7] * above[i]) / depth;
        return width / 2f + (flipped ? up : -up) * focal;
    }

    private float line(float[] r, int i, float depth) {
        float side = (r[0] * east[i] + r[3] * north[i] + r[6] * above[i]) / depth;
        return height / 2f + (flipped ? side : -side) * focal;
    }

    private void brightest(byte[] y, int yRow, byte[] u, int uRow, int uStep) {
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int most = 0;
                for (int py = row * block; py < (row + 1) * block; py++) {
                    int line = py * yRow, half = (py >> 1) * uRow;
                    for (int px = col * block; px < (col + 1) * block; px++) {
                        int value = (y[line + px] & 255) + (((u[half + (px >> 1) * uStep] & 255) - 128) * 227 >> 7);
                        if (value > most) most = value;
                    }
                }
                blocks[row * cols + col] = Math.min(255, most);
            }
        }
    }

    private static int blue(byte[] y, int yRow, byte[] u, int uRow, int uStep, int px, int py) {
        int value = (y[py * yRow + px] & 255)
                + (((u[(py >> 1) * uRow + (px >> 1) * uStep] & 255) - 128) * 227 >> 7);
        return Math.max(0, Math.min(255, value));
    }

    /** Angle between two directions in radians, for small angles. */
    private double apart(int i, int k) {
        double x = east[i] - east[k], y = north[i] - north[k], z = above[i] - above[k];
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
