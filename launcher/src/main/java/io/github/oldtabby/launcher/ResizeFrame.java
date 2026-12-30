package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Four corner handles around a widget. Drag one and the widget snaps to the grid as you go. */
@SuppressLint("ViewConstructor")
final class ResizeFrame extends View {
    private final HomeActivity home;
    private final WidgetHost host;
    private final PageView page;
    private final Item item;
    private final Kind kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final int[] a = new int[2], b = new int[2];
    /** -1 left or top, 1 right or bottom, 0 nothing held. */
    private int sideX, sideY;

    ResizeFrame(HomeActivity home, WidgetHost host) {
        super(home);
        this.home = home;
        this.host = host;
        page = (PageView) host.getParent();
        item = host.item;
        kind = Kind.of(item.type);
        setContentDescription("Drag a corner to resize. Tap outside to finish.");
    }

    private void frame() {
        page.getLocationInWindow(a);
        getLocationInWindow(b);
        float in = Ui.dpf(Ui.PANEL_INSET), ox = a[0] - b[0], oy = a[1] - b[1];
        r.set(ox + item.x * page.cellW() + in, oy + item.y * page.cellH() + in,
                ox + (item.x + item.w) * page.cellW() - in, oy + (item.y + item.h) * page.cellH() - in);
    }

    @Override protected void onDraw(Canvas c) {
        frame();
        float rad = Ui.dpf(Ui.PANEL_RADIUS);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dpf(2.5f));
        p.setColor(Ui.AMBER);
        c.drawRoundRect(r, rad, rad, p);
        for (int i = 0; i < 4; i++) {
            // Sit the handle on the curve, not on the invisible square corner.
            float k = rad * .29f, x = i % 2 == 0 ? r.left + k : r.right - k, y = i < 2 ? r.top + k : r.bottom - k;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.WHITE);
            c.drawCircle(x, y, Ui.dpf(10), p);
            p.setColor(Ui.AMBER);
            c.drawCircle(x, y, Ui.dpf(6), p);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                frame();
                float reach = Ui.dpf(38);
                boolean nearX = Math.min(Math.abs(x - r.left), Math.abs(x - r.right)) < reach;
                boolean nearY = Math.min(Math.abs(y - r.top), Math.abs(y - r.bottom)) < reach;
                boolean inX = x > r.left - reach && x < r.right + reach, inY = y > r.top - reach && y < r.bottom + reach;
                if (nearX && nearY) {
                    sideX = Math.abs(x - r.left) < Math.abs(x - r.right) ? -1 : 1;
                    sideY = Math.abs(y - r.top) < Math.abs(y - r.bottom) ? -1 : 1;
                } else if (!inX || !inY) {
                    home.closeOverlay();
                    home.saveItems();
                    return false;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (sideX != 0) drag(x, y);
                return true;
            default:
                sideX = sideY = 0;
                home.saveItems();
                return true;
        }
    }

    private void drag(float x, float y) {
        page.getLocationInWindow(a);
        getLocationInWindow(b);
        int cx = Math.round((x - a[0] + b[0]) / page.cellW()), cy = Math.round((y - a[1] + b[1]) / page.cellH());
        int l = item.x, t = item.y, rr = item.x + item.w, bb = item.y + item.h;
        if (sideX < 0) l = clamp(cx, rr - kind.maxW, rr - kind.minW); else rr = clamp(cx, l + kind.minW, l + kind.maxW);
        if (sideY < 0) t = clamp(cy, bb - kind.maxH, bb - kind.minH); else bb = clamp(cy, t + kind.minH, t + kind.maxH);
        // Try both directions, then each alone, so a neighbour on one side does not block the other.
        if (apply(l, t, rr, bb) || apply(l, item.y, rr, item.y + item.h) || apply(item.x, t, item.x + item.w, bb)) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            host.requestLayout();
            page.requestLayout();
            invalidate();
        }
    }

    private boolean apply(int l, int t, int rr, int bb) {
        if (l == item.x && t == item.y && rr == item.x + item.w && bb == item.y + item.h) return false;
        if (!page.isFree(l, t, rr - l, bb - t, item)) return false;
        item.x = l; item.y = t; item.w = rr - l; item.h = bb - t;
        return true;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
