package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.TextView;

/** Shared measurements, colours, type and touch feedback, so every screen matches. */
final class Ui {
    /** One radius for every panel; things nested inside step down so the curves stay concentric. */
    static final float PANEL_RADIUS = 28, INNER_RADIUS = 16;
    /** Breathing room around each panel; its shadow is drawn in here. */
    static final float PANEL_INSET = 6;

    static final int WHITE = 0xFFFFFFFF;
    static final int DARK_INK = 0xFF14161C;
    static final int AMBER = 0xFFFFB454;
    static final int AQUA = 0xFF5CC8FF;
    static final int ROSE = 0xFFFF7A85;

    static final Interpolator EASE = new DecelerateInterpolator(1.8f);

    static Typeface text, strong, display, light;
    private static float density = 1;

    private Ui() {}

    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        if (text != null) return;
        text = Typeface.createFromAsset(c.getAssets(), "fonts/OldTabby-Text.ttf");
        strong = Typeface.createFromAsset(c.getAssets(), "fonts/OldTabby-TextStrong.ttf");
        display = Typeface.createFromAsset(c.getAssets(), "fonts/OldTabby-Display.ttf");
        light = Typeface.createFromAsset(c.getAssets(), "fonts/OldTabby-DisplayLight.ttf");
    }

    static int dp(float v) { return Math.round(v * density); }
    static float dpf(float v) { return v * density; }

    static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | (Math.round(255 * Math.max(0, Math.min(1, a))) << 24);
    }

    /** Remainder that is never negative (Math.floorMod needs Android 7). */
    static int mod(int a, int n) { return ((a % n) + n) % n; }

    static Paint paint(Typeface t) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(t);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    /** Digits that all share one width, so a running clock does not jitter. */
    static Paint digits(Typeface t) {
        Paint p = paint(t);
        p.setFontFeatureSettings("tnum");
        return p;
    }

    /** Largest text size, up to max, at which s fits the width. */
    static float fit(Paint p, String s, float width, float max) {
        p.setTextSize(100);
        float w = p.measureText(s);
        return w <= 0 ? max : Math.min(max, 100 * width / w);
    }

    static TextView label(Context c, CharSequence s, float size, Typeface t, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dpf(size));
        v.setTypeface(t);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        return v;
    }

    /** Presses give slightly, the way a soft material would. */
    @SuppressLint("ClickableViewAccessibility")
    static void springy(View v) {
        v.setOnTouchListener((view, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(.92f).scaleY(.92f).setDuration(70).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1).scaleY(1).setDuration(180).setInterpolator(EASE).start();
            }
            return false;
        });
    }
}
