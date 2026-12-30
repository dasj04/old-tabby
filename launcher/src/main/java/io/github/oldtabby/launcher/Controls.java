package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The small glass controls used inside sheets. */
final class Controls {
    interface OnInt { void set(int v); }
    interface OnBool { void set(boolean v); }

    private Controls() {}

    /** Lighter glass for things that sit on a panel. */
    static GradientDrawable chip(float radiusDp, float strength) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Ui.alpha(Ui.WHITE, strength));
        d.setCornerRadius(Ui.dpf(radiusDp));
        d.setStroke(Math.max(1, Ui.dp(1)), Ui.alpha(Ui.WHITE, .16f));
        return d;
    }

    static final class Switch extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private boolean on;
        private float pos;

        Switch(Context c, boolean on) { super(c); this.on = on; pos = on ? 1 : 0; }

        boolean isOn() { return on; }

        void set(boolean v) {
            on = v;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(pos, v ? 1 : 0).setDuration(170);
            a.setInterpolator(Ui.EASE);
            a.addUpdateListener(x -> { pos = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth(), g = Ui.dpf(3);
            r.set(0, 0, w, h);
            p.setColor(Ui.alpha(Ui.WHITE, .20f));
            c.drawRoundRect(r, h / 2, h / 2, p);
            p.setColor(Ui.alpha(Ui.AMBER, pos));
            c.drawRoundRect(r, h / 2, h / 2, p);
            p.setColor(Ui.WHITE);
            float knob = h - 2 * g, x = g + (w - knob * 1.35f - 2 * g) * pos;
            r.set(x, g, x + knob * 1.35f, h - g);
            c.drawRoundRect(r, knob / 2, knob / 2, p);
        }
    }

    @SuppressLint("ViewConstructor")
    static final class Slider extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final int min, max, step;
        private final OnInt change;
        private int value;

        Slider(Context c, int min, int max, int step, int value, OnInt change) {
            super(c);
            this.min = min; this.max = max; this.step = step; this.value = value; this.change = change;
        }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), track = Ui.dpf(6), knob = Ui.dpf(24), y = h / 2;
            float x = knob / 2 + Ui.dpf(5) + (getWidth() - knob - Ui.dpf(10)) * (value - min) / (max - min);
            r.set(0, y - track / 2, getWidth(), y + track / 2);
            p.setColor(Ui.alpha(Ui.WHITE, .22f));
            c.drawRoundRect(r, track / 2, track / 2, p);
            r.right = x;
            p.setColor(Ui.AMBER);
            c.drawRoundRect(r, track / 2, track / 2, p);
            r.set(x - knob / 2 - Ui.dpf(4), y - knob / 2 + Ui.dpf(2), x + knob / 2 + Ui.dpf(4), y + knob / 2 - Ui.dpf(2));
            p.setColor(Ui.WHITE);
            c.drawRoundRect(r, r.height() / 2, r.height() / 2, p);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            float knob = Ui.dpf(34), f = (e.getX() - knob / 2) / (getWidth() - knob);
            int v = min + Math.round(Math.max(0, Math.min(1, f)) * (max - min) / step) * step;
            if (v != value) { value = v; invalidate(); change.set(v); }
            return true;
        }
    }

    /** A row of choices with one lit. */
    static LinearLayout segmented(Context c, String[] options, int selected, OnInt change) {
        LinearLayout row = new LinearLayout(c);
        row.setBackground(chip(22, .10f));
        int g = Ui.dp(4);
        row.setPadding(g, g, g, g);
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            TextView t = Ui.label(c, options[i], 14, Ui.strong, Ui.WHITE);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                light(row, index);
                change.set(index);
            });
            row.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(36), 1));
        }
        light(row, selected);
        return row;
    }

    private static void light(LinearLayout row, int selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            TextView t = (TextView) row.getChildAt(i);
            boolean on = i == selected;
            t.setSelected(on);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(Ui.dpf(18));
            d.setColor(on ? 0xF2FFFFFF : 0);
            t.setBackground(d);
            t.setTextColor(on ? Ui.DARK_INK : Ui.WHITE);
        }
    }

    /** Colour dots; the chosen one gets a ring. */
    @SuppressLint("ViewConstructor")
    static final class Swatches extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private final OnInt change;
        private int selected;

        Swatches(Context c, int[] colors, int color, OnInt change) {
            super(c);
            this.colors = colors;
            this.change = change;
            selected = -1;
            for (int i = 0; i < colors.length; i++) if ((colors[i] & 0xFFFFFF) == (color & 0xFFFFFF)) selected = i;
            setContentDescription("Colours");
        }

        @Override protected void onDraw(Canvas c) {
            float cell = getWidth() / (float) colors.length, y = getHeight() / 2f, rad = Math.min(cell / 2 - Ui.dpf(4), Ui.dpf(15));
            for (int i = 0; i < colors.length; i++) {
                float x = cell * (i + .5f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF000000 | colors[i]);
                c.drawCircle(x, y, i == selected ? rad - Ui.dpf(3) : rad, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Ui.dpf(i == selected ? 2 : 1));
                p.setColor(Ui.alpha(Ui.WHITE, i == selected ? 1 : .35f));
                c.drawCircle(x, y, rad, p);
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                selected = Math.max(0, Math.min(colors.length - 1, (int) (e.getX() * colors.length / getWidth())));
                invalidate();
                change.set(colors[selected]);
            }
            return true;
        }
    }

    /** A number wheel: drag it, or tap above and below the middle. */
    @SuppressLint("ViewConstructor")
    static final class Wheel extends View {
        private final Paint p = Ui.digits(Ui.display), unit = Ui.paint(Ui.text);
        private final int count;
        private final String label;
        private float value, downValue, downY;
        private boolean moved;

        Wheel(Context c, int count, int value, String label) {
            super(c);
            this.count = count; this.value = value; this.label = label;
            unit.setTextSize(Ui.dpf(13));
            unit.setColor(Ui.alpha(Ui.WHITE, .7f));
        }

        int value() { return Ui.mod(Math.round(value), count); }

        void setValue(int v) { value = v; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float row = Ui.dpf(44), cy = getHeight() / 2f - Ui.dpf(8), cx = getWidth() / 2f;
            int mid = Math.round(value);
            for (int i = mid - 2; i <= mid + 2; i++) {
                float off = i - value, near = Math.max(0, 1 - Math.abs(off) / 1.9f);
                if (near <= 0) continue;
                p.setTextSize(Ui.dpf(20 + 16 * near));
                p.setColor(Ui.alpha(Ui.WHITE, near * near));
                c.drawText(two(Ui.mod(i, count)), cx, cy + off * row * (.82f + .18f * near) + p.getTextSize() * .36f, p);
            }
            c.drawText(label, cx, getHeight() - Ui.dpf(4), unit);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            float row = Ui.dpf(44);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    downY = e.getY(); downValue = value; moved = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(e.getY() - downY) > Ui.dp(6)) moved = true;
                    if (moved) { value = downValue - (e.getY() - downY) / row; invalidate(); }
                    break;
                case MotionEvent.ACTION_UP:
                    if (!moved) value = Math.round(downValue) + Math.round((e.getY() - getHeight() / 2f) / row);
                    // falls through to settle on a whole number
                case MotionEvent.ACTION_CANCEL:
                    value = Math.round(value);
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    invalidate();
            }
            return true;
        }
    }

    static String two(int n) { return n < 10 ? "0" + n : Integer.toString(n); }
}
