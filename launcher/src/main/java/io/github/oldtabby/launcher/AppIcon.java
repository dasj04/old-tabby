package io.github.oldtabby.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** An app's tile, with an optional name underneath. */
final class AppIcon extends View {
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final boolean named;
    private String component = "", label = "", shown = "";
    private Bitmap icon;

    AppIcon(Context c, boolean named) {
        super(c);
        this.named = named;
        text.setTypeface(Ui.text);
        text.setTextSize(Ui.dpf(13));
        text.setColor(Ui.WHITE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setShadowLayer(Ui.dpf(3), 0, Ui.dpf(1), 0x66000000);
        Ui.springy(this);
    }

    void bind(String comp) {
        Apps.App app = Apps.find(comp);
        label = app == null ? "" : app.label;
        setContentDescription(label);
        if (!comp.equals(component)) icon = null;
        component = comp;
        shorten();
        Apps.icon(getContext(), comp, b -> { if (comp.equals(component)) { icon = b; invalidate(); } });
        invalidate();
    }

    private void shorten() {
        shown = TextUtils.ellipsize(label, text, Math.max(0, getWidth() - Ui.dp(8)), TextUtils.TruncateAt.END).toString();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shorten(); }

    @Override protected void onDraw(Canvas c) {
        float s = Ui.dpf(Apps.TILE), total = named ? s + Ui.dpf(22) : s;
        float x = (getWidth() - s) / 2, y = (getHeight() - total) / 2;
        if (icon != null) c.drawBitmap(icon, Math.round(x), Math.round(y), image);
        if (named) c.drawText(shown, getWidth() / 2f, y + s + Ui.dpf(17), text);
    }
}
