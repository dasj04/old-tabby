package io.github.oldtabby.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

/** One home screen page: a grid of {@value #COLS} by {@value #ROWS} cells. */
final class PageView extends ViewGroup {
    static final int COLS = 9, ROWS = 5;

    /** Where a dragged item would land, in cells. */
    private Rect ghost;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    PageView(Context c) { super(c); }

    static Item item(View v) { return (Item) v.getTag(); }

    float cellW() { return getWidth() / (float) COLS; }
    float cellH() { return getHeight() / (float) ROWS; }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        for (int i = 0; i < getChildCount(); i++) {
            Item it = item(getChildAt(i));
            int cw = Math.round((it.x + it.w) * w / (float) COLS) - Math.round(it.x * w / (float) COLS);
            int ch = Math.round((it.y + it.h) * h / (float) ROWS) - Math.round(it.y * h / (float) ROWS);
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int right, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Item it = item(v);
            int x = Math.round(it.x * cellW()), y = Math.round(it.y * cellH());
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }

    boolean isFree(int x, int y, int w, int h, Item ignore) {
        if (x < 0 || y < 0 || x + w > COLS || y + h > ROWS) return false;
        for (int i = 0; i < getChildCount(); i++) {
            Item o = item(getChildAt(i));
            if (o != ignore && x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h) return false;
        }
        return true;
    }

    /** The free spot closest to (x, y), given in cells, or null when the page is full. */
    Rect nearest(float x, float y, int w, int h, Item ignore) {
        Rect best = null;
        double bestD = Double.MAX_VALUE;
        for (int cy = 0; cy + h <= ROWS; cy++) {
            for (int cx = 0; cx + w <= COLS; cx++) {
                double d = Math.hypot(cx - x, cy - y);
                if (d < bestD && isFree(cx, cy, w, h, ignore)) {
                    bestD = d;
                    best = new Rect(cx, cy, cx + w, cy + h);
                }
            }
        }
        return best;
    }

    void setGhost(Rect g) {
        if (g == null ? ghost == null : g.equals(ghost)) return;
        ghost = g;
        invalidate();
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (ghost != null) {
            float in = Ui.dpf(Ui.PANEL_INSET), rad = Ui.dpf(Ui.PANEL_RADIUS);
            r.set(ghost.left * cellW() + in, ghost.top * cellH() + in, ghost.right * cellW() - in, ghost.bottom * cellH() - in);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x24FFFFFF);
            c.drawRoundRect(r, rad, rad, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dpf(1.5f));
            paint.setColor(0x80FFFFFF);
            c.drawRoundRect(r, rad, rad, paint);
        }
        super.dispatchDraw(c);
    }
}
