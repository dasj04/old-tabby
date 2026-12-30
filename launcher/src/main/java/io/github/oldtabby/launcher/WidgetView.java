package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.view.View;
import android.view.ViewGroup;

/**
 * Base for the widgets. A widget draws most of itself on one canvas and only uses child views for
 * things you can touch, which keeps memory and layout work low. The glass behind it belongs to
 * {@link WidgetHost}, so sliding between pages never makes a widget redraw its contents.
 */
@SuppressLint("ViewConstructor")
abstract class WidgetView extends ViewGroup {
    final HomeActivity home;
    final Item item;
    int ink = Ui.WHITE;

    WidgetView(HomeActivity home, Item item) {
        super(home);
        this.home = home;
        this.item = item;
        setWillNotDraw(false);
    }

    /** Settings or stored data changed: read them again. */
    abstract void bind();

    /** Place children for this size. The canvas is redrawn right after. */
    abstract void arrange(int w, int h);

    /** Milliseconds between ticks while on screen; 0 means once a minute is enough. */
    long tickEvery() { return 0; }

    void tick() {}

    /** Adds this widget's own rows to the Edit sheet. */
    void options(Sheet s) {}

    /** A tap that no child button took. */
    void tapped(float x, float y) {}

    int inkA(float a) { return Ui.alpha(ink, a); }

    /** Amber for small text, darkened on light panels where the bright one would wash out. */
    int accent() { return ink == Ui.WHITE ? Ui.AMBER : 0xFF9A4B00; }

    void saved() { home.saveItems(); }

    static void place(View v, float l, float t, float w, float h) {
        int iw = Math.max(0, Math.round(w)), ih = Math.max(0, Math.round(h)), il = Math.round(l), it = Math.round(t);
        v.measure(MeasureSpec.makeMeasureSpec(iw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ih, MeasureSpec.EXACTLY));
        v.layout(il, it, il + iw, it + ih);
    }

    @Override protected void onMeasure(int ws, int hs) {
        setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        arrange(r - l, b - t);
        invalidate();
    }

    private float downX, downY;

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            downX = e.getX(); downY = e.getY();
        } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP
                && Math.hypot(e.getX() - downX, e.getY() - downY) < Ui.dp(10)) {
            tapped(e.getX(), e.getY());
        }
        return true;
    }
}
