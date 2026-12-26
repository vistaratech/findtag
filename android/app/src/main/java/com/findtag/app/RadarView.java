package com.findtag.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** You are in the middle; the red dot moves inwards as the tag's signal gets stronger. */
final class RadarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float closeness = -1; // -1: no signal
    private boolean sweeping;

    RadarView(Context context) {
        super(context);
    }

    void show(float value, boolean listening) {
        closeness = value;
        sweeping = listening;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) - Ui.dp(getContext(), 14);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.PAPER);
        canvas.drawCircle(cx, cy, radius, paint);
        if (sweeping) { // a turning wedge shows that the phone is listening
            paint.setColor(0x26ED4027);
            float angle = (SystemClock.uptimeMillis() / 8) % 360;
            canvas.drawArc(cx - radius, cy - radius, cx + radius, cy + radius, angle, 70, true, paint);
            postInvalidateOnAnimation();
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 2.5f));
        paint.setColor(Ui.INK);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStrokeWidth(Ui.dp(getContext(), 1.5f));
        paint.setColor(0x33141414);
        canvas.drawCircle(cx, cy, radius * 0.66f, paint);
        canvas.drawCircle(cx, cy, radius * 0.33f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.INK);
        canvas.drawCircle(cx, cy, Ui.dp(getContext(), 8), paint);

        if (closeness < 0) return;
        float y = cy - (1 - closeness) * radius;
        boolean close = closeness >= Signal.strength(-62);
        paint.setColor(close ? 0x551FBF5B : 0x33ED4027);
        canvas.drawCircle(cx, y, Ui.dp(getContext(), 28), paint);
        paint.setColor(close ? Scene.GREEN : Ui.RED);
        canvas.drawCircle(cx, y, Ui.dp(getContext(), 15), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 2.5f));
        paint.setColor(Ui.INK);
        canvas.drawCircle(cx, y, Ui.dp(getContext(), 15), paint);
    }
}
