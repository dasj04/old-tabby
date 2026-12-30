package io.github.oldtabby.launcher;

import android.graphics.BitmapShader;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * A pane of glass. From the back: a soft shadow, the frosted wallpaper, a band around the edge
 * that bends the wallpaper like a thick rim would, a sheen from above, and a bright hairline.
 */
final class GlassDrawable extends Drawable {
    /** How far each edge band pulls in its surroundings; the outermost bends the most. */
    private static final float[] BEND = {.58f, .70f, .81f, .91f};
    private static final int[] STRENGTH = {255, 205, 135, 60};
    private static final float BAND = 3.4f;

    private final View host;
    private final float inset, radius;
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF(), r = new RectF();
    private final int[] at = new int[2];
    private Bitmap madeFrom;
    private BitmapShader frostShader;
    private final BitmapShader[] lensShaders = new BitmapShader[BEND.length];
    private boolean visible = true;

    GlassDrawable(View host, float insetDp, float radiusDp) {
        this.host = host;
        inset = Ui.dpf(insetDp);
        radius = Ui.dpf(radiusDp);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Ui.dpf(BAND) + .7f);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1, Ui.dpf(1.1f)));
        shadow.setStyle(Paint.Style.STROKE);
        setTint(0x000000, 22);
    }

    void setTint(int color, int opacityPercent) {
        ColorFilter f = new PorterDuffColorFilter(Ui.alpha(color, opacityPercent / 100f), PorterDuff.Mode.SRC_ATOP);
        body.setColorFilter(f);
        edge.setColorFilter(f);
        invalidateSelf();
    }

    void setPanelVisible(boolean v) { visible = v; invalidateSelf(); }

    @Override protected void onBoundsChange(Rect b) {
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
        float h = rect.height();
        sheen.setShader(new LinearGradient(0, rect.top, 0, rect.top + Math.min(h, Ui.dpf(150)),
                0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(rect.left, rect.top, rect.left + rect.width() * .55f, rect.bottom,
                new int[]{0xD9FFFFFF, 0x3DFFFFFF, 0x24FFFFFF, 0x99FFFFFF},
                new float[]{0, .32f, .68f, 1}, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        if (!visible || rect.width() <= 0) return;
        if (inset > 2) {
            for (int i = 3; i >= 1; i--) {
                float grow = inset * i / 4f;
                shadow.setColor(0x0B000000);
                shadow.setStrokeWidth(grow * 2);
                r.set(rect);
                r.offset(0, inset * .22f);
                c.drawRoundRect(r, radius, radius, shadow);
            }
        }
        if (Glass.frost != null) {
            if (madeFrom != Glass.frost) {
                madeFrom = Glass.frost;
                frostShader = new BitmapShader(Glass.frost, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                for (int i = 0; i < BEND.length; i++) {
                    lensShaders[i] = new BitmapShader(Glass.lens, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                }
            }
            host.getLocationInWindow(at);
            place(frostShader, Glass.frost, 1);
            body.setShader(frostShader);
            c.drawRoundRect(rect, radius, radius, body);
            float band = Ui.dpf(BAND);
            for (int i = BEND.length - 1; i >= 0; i--) {
                place(lensShaders[i], Glass.lens, BEND[i]);
                edge.setShader(lensShaders[i]);
                edge.setAlpha(STRENGTH[i]);
                r.set(rect);
                float in = band * (i + .5f);
                r.inset(in, in);
                float rr = Math.max(1, radius - in);
                c.drawRoundRect(r, rr, rr, edge);
            }
        }
        c.drawRoundRect(rect, radius, radius, sheen);
        r.set(rect);
        r.inset(rim.getStrokeWidth() / 2, rim.getStrokeWidth() / 2);
        c.drawRoundRect(r, radius, radius, rim);
    }

    /** Lines the wallpaper copy up with the screen, then squeezes it towards the pane's centre. */
    private void place(BitmapShader s, Bitmap b, float bend) {
        View root = host.getRootView();
        matrix.setScale(root.getWidth() / (float) b.getWidth(), root.getHeight() / (float) b.getHeight());
        matrix.postTranslate(-at[0], -at[1]);
        if (bend != 1) matrix.postScale(bend, bend, rect.centerX(), rect.centerY());
        s.setLocalMatrix(matrix);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
