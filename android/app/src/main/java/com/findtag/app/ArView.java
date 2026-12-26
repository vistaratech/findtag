package com.findtag.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.List;

/** Drawn over the camera picture, every frame: the 3D pin or arrow, and the words. */
final class ArView extends View {
    private static final int BACKING = 0xB3141414; // behind the words
    private static final double ABOUT_FOCAL = 2 * Math.tan(Math.toRadians(34)); // if the camera does not say

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] rotation; // the activity's live rotation matrix
    private String name = "";
    private String title = "", hint = "";
    private boolean heard;
    private float near = -1; // signal strength 0..1 when right next to the tag, otherwise -1
    private String reading = "";
    private float heading, bearing = Float.NaN, distance = 3, covered = -1;
    private float shown = 3; // the pin glides to its new distance instead of jumping
    private float[] levels = new float[0];
    private double focalPerHeight, focalPerWidth;
    private boolean looking;  // the tag is blinking its light and the camera is looking for it
    private float[] spot;     // the light's direction in the room, or null

    ArView(Context context, float[] rotation) {
        super(context);
        this.rotation = rotation;
    }

    /** tanHalfLong and tanHalfShort describe the camera picture, held upright. */
    void lens(double tanHalfLong, double tanHalfShort) {
        focalPerHeight = 1 / (2 * tanHalfLong);
        focalPerWidth = 1 / (2 * tanHalfShort);
    }

    /**
     * @param tagBearing degrees, or NaN while the direction is unknown
     * @param turned     part of a full turn listened to, or -1 to show no percentage
     */
    void show(String tagName, String bigWords, String smallWords, boolean tagHeard, float phoneHeading,
              float tagBearing, float tagDistance, float[] listened, float turned) {
        name = tagName;
        title = bigWords;
        hint = smallWords;
        heard = tagHeard;
        heading = Float.isNaN(phoneHeading) ? 0 : phoneHeading;
        bearing = tagBearing;
        distance = tagDistance;
        levels = listened;
        covered = turned;
    }

    /** signal: the raw figure shown in a corner; strength: 0..1 when very close, otherwise -1. */
    void closeness(String signal, float strength) {
        reading = signal;
        near = strength;
    }

    void light(boolean blinking, float[] seenAt) {
        looking = blinking;
        spot = seenAt;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), cx = w / 2;
        long time = SystemClock.uptimeMillis();
        // the picture is cropped to the screen, so whichever side is cut off does not count
        float focal = focalPerHeight > 0 ? (float) Math.max(h * focalPerHeight, w * focalPerWidth)
                : (float) (h / ABOUT_FOCAL);

        boolean green = near >= 0 && !looking; // no tint over a picture in which a small light matters
        if (green) {
            // the whole picture turns greenish, breathing with the signal
            double beat = 1600 - 1100 * near;
            int tint = 60 + (int) (40 * Math.sin(time * 2 * Math.PI / beat));
            canvas.drawColor((Scene.GREEN & 0x00FFFFFF) | tint << 24);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(12));
            paint.setColor(Scene.GREEN);
            canvas.drawRect(0, 0, w, h, paint);
        }

        Scene.Lens lens = new Scene.Lens(rotation, focal, w, h);
        if (looking) {
            exact(canvas, lens, time);
        } else if (green) {
            paint(canvas, Scene.near(lens, near, time));
            label(canvas, name, cx, h * 0.22f, 26);
        } else if (!heard) {
            paint(canvas, Scene.searching(lens, time));
        } else if (!Float.isNaN(bearing)) {
            shown += (distance - shown) * 0.04f;
            paint(canvas, Scene.found(lens, bearing, shown, time));
            float turn = ((bearing - heading) % 360 + 540) % 360 - 180;
            float inView = (float) Math.toDegrees(Math.atan(cx / focal)) + 8;
            if (Math.abs(turn) <= inView) {
                float[] above = Scene.aboveThePin(lens, bearing, shown);
                if (above != null) {
                    label(canvas, name, Math.max(dp(60), Math.min(w - dp(60), above[0])),
                            Math.max(dp(150), above[1]), 24);
                }
            } else {
                paint(canvas, Scene.arrow(turn, time, w, h));
                label(canvas, Math.abs(turn) > 135 ? "Turn around" : turn > 0 ? "Turn right" : "Turn left",
                        cx, h * 0.3f, 30);
            }
        } else {
            paint(canvas, Scene.scanning(lens, levels, time));
            if (covered >= 0) label(canvas, Math.round(covered * 100) + "%", cx, h * 0.22f, 26);
        }

        label(canvas, reading, cx, dp(170), 13);
        label(canvas, title, cx, h - dp(150), 34, green || spot != null ? 0xF214803D : BACKING);
        label(canvas, hint, cx, h - dp(116), 16);
        postInvalidateOnAnimation();
    }

    /** The light itself, or the way to it when it has moved out of the picture. */
    private void exact(Canvas canvas, Scene.Lens lens, long time) {
        float w = getWidth(), h = getHeight();
        if (spot == null) return;
        float[] at = Scene.onScreen(lens, spot);
        if (at != null && at[0] > 0 && at[0] < w && at[1] > 0 && at[1] < h) {
            paint(canvas, Scene.target(lens, spot, time));
            return;
        }
        float way = (float) Math.toDegrees(Math.atan2(spot[0], spot[1]));
        float turn = ((way - heading) % 360 + 540) % 360 - 180;
        paint(canvas, Scene.arrow(turn, time, w, h));
        label(canvas, turn > 0 ? "Turn right" : "Turn left", w / 2, h * 0.3f, 30);
    }

    private void paint(Canvas canvas, List<Scene.Shape> shapes) {
        for (Scene.Shape shape : shapes) {
            path.reset();
            path.moveTo(shape.xy[0], shape.xy[1]);
            for (int i = 2; i < shape.xy.length; i += 2) path.lineTo(shape.xy[i], shape.xy[i + 1]);
            path.close();
            paint.setColor(shape.color);
            // solid faces get a hairline too, so that no gaps show between neighbours;
            // on see-through ones the hairline would show up as a darker edge
            paint.setStyle(shape.color >>> 24 == 255 ? Paint.Style.FILL_AND_STROKE : Paint.Style.FILL);
            paint.setStrokeWidth(1);
            canvas.drawPath(path, paint);
        }
    }

    /** Text on a dark strip, readable over any picture. */
    private void label(Canvas canvas, String words, float x, float y, float size) {
        label(canvas, words, x, y, size, BACKING);
    }

    private void label(Canvas canvas, String words, float x, float y, float size, int backing) {
        if (words.isEmpty()) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        float height = dp(size);
        paint.setTextSize(height);
        float room = getWidth() - dp(32);
        float width = paint.measureText(words);
        if (width > room) {
            height *= room / width;
            paint.setTextSize(height);
            width = room;
        }
        paint.setColor(backing);
        canvas.drawRoundRect(x - width / 2 - dp(10), y - height, x + width / 2 + dp(10), y + height * 0.35f,
                dp(10), dp(10), paint);
        paint.setColor(Ui.CREAM);
        canvas.drawText(words, x, y, paint);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
