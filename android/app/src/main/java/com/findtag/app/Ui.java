package com.findtag.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The same colours and shapes as the web app. */
final class Ui {
    static final int CREAM = 0xFFFEF5E1, PAPER = 0xFFFFFAF0, CREAM2 = 0xFFF4E9D0, INK = 0xFF141414,
            MUTED = 0x99141414, RED = 0xFFED4027;

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** Keeps content clear of the status and navigation bars. */
    static void fit(View view) {
        view.setOnApplyWindowInsetsListener((v, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
    }

    static GradientDrawable box(Context context, int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(context, radiusDp));
        if (strokeDp > 0) shape.setStroke(dp(context, strokeDp), stroke);
        return shape;
    }

    static TextView text(Context context, String value, float size, int color, boolean heading) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (heading) view.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        return view;
    }

    static Button pill(Context context, String label, int fill, int textColor) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTextColor(textColor);
        button.setStateListAnimator(null);
        button.setBackground(box(context, fill, INK, fill == 0 ? 1.5f : 0, 28));
        return button;
    }

    static LinearLayout.LayoutParams row(Context context, int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, topDp);
        return params;
    }
}
