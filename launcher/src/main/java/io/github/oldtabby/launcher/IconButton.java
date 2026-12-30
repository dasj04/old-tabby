package io.github.oldtabby.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.ImageView;

/** A round button with an outline icon. */
final class IconButton extends ImageView {
    static final int PLAIN = 0, CHIP = 1, SOLID = 2;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int style, ink, accent;
    private int icon;

    IconButton(Context c, int icon, String description, int style, Runnable onClick) {
        super(c);
        this.style = style;
        setScaleType(ScaleType.CENTER_INSIDE);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1, Ui.dpf(1)));
        setIcon(icon, description);
        setInk(Ui.WHITE, Ui.WHITE);
        setOnClickListener(v -> onClick.run());
        Ui.springy(this);
    }

    void setIcon(int res, String description) {
        setContentDescription(description);
        if (icon == res) return;
        icon = res;
        setImageResource(res);
    }

    /** ink is the panel's text colour; accent fills SOLID buttons. */
    void setInk(int ink, int accent) {
        this.ink = ink;
        this.accent = accent;
        int tint = style == SOLID ? (lum(accent) > .55f ? Ui.DARK_INK : Ui.WHITE) : ink;
        setImageTintList(ColorStateList.valueOf(tint));
        invalidate();
    }

    void setStyle(int style) { this.style = style; setInk(ink, accent); }

    static float lum(int c) {
        return (.3f * (c >> 16 & 255) + .59f * (c >> 8 & 255) + .11f * (c & 255)) / 255f;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        int p = Math.round(Math.min(w, h) * (style == PLAIN ? .24f : .29f));
        setPadding(p, p, p, p);
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - Ui.dpf(1);
        if (style == CHIP) {
            fill.setColor(Ui.alpha(ink, isPressed() ? .28f : .15f));
            rim.setColor(Ui.alpha(ink, .20f));
            c.drawCircle(cx, cy, r, fill);
            c.drawCircle(cx, cy, r, rim);
        } else if (style == SOLID) {
            fill.setColor(accent);
            c.drawCircle(cx, cy, r, fill);
        }
        super.onDraw(c);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }
}
