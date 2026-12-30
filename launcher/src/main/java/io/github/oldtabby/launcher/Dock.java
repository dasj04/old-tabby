package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Favourite apps along one edge: the left or right, where a landscape screen has room to spare, or
 * the bottom. It can also hide past that edge and slide over the page when it is wanted.
 */
@SuppressLint("ViewConstructor")
final class Dock extends LinearLayout {
    static final int MAX = 6;
    static final int LEFT = 0, RIGHT = 1, BOTTOM = 2;
    /** How wide the dock is, or how tall along the bottom, with its shadow. */
    static final float THICKNESS = Apps.TILE + 4 + 2 * (Ui.PANEL_INSET + 8);
    /** How long a revealed dock waits to be used before it hides again. */
    private static final long LINGER = 4000;

    private final HomeActivity home;
    private final GlassDrawable glass;
    private final List<String> apps = new ArrayList<>();
    private boolean lit, out = true;
    /** The strip along the screen edge that brings a hidden dock back. */
    final Edge edge;
    private final Runnable leave = this::conceal;

    Dock(HomeActivity home) {
        super(home);
        this.home = home;
        int p = Ui.dp(Ui.PANEL_INSET + 8);
        setPadding(p, p, p, p);
        glass = new GlassDrawable(this, Ui.PANEL_INSET, Ui.PANEL_RADIUS);
        setBackground(glass);
        glass.setTint(0, WidgetHost.DEFAULT_OPACITY);
        edge = new Edge(home);
        settle();
    }

    static int side() { return Store.get("dock.side", LEFT); }
    static boolean autoHide() { return Store.get("dock.autoHide", false); }

    // ---- hiding ---------------------------------------------------------------------------

    /** Reads the settings again and goes straight to the resting place. */
    void settle() {
        setOrientation(side() == BOTTOM ? HORIZONTAL : VERTICAL);
        setGravity(Gravity.CENTER);
        rebuild();
        animate().cancel();
        removeCallbacks(leave);
        out = !autoHide();
        slide(out ? 0 : 1);
        setVisibility(out ? VISIBLE : INVISIBLE);
        edge.setVisibility(out ? GONE : VISIBLE);
        edge.setAlpha(1);
    }

    /** 0 is in place, 1 is fully past the edge. */
    private void slide(float away) {
        setTranslationX(targetX(away));
        setTranslationY(targetY(away));
    }

    private float targetX(float away) { return side() == LEFT ? -away * travel() : side() == RIGHT ? away * travel() : 0; }
    private float targetY(float away) { return side() == BOTTOM ? away * travel() : 0; }

    /** Far enough to clear the screen even with a navigation bar beyond the dock. */
    private static float travel() { return Ui.dpf(THICKNESS + 72); }

    void reveal() {
        if (!autoHide()) return;
        stay();
        if (out) return;
        out = true;
        setVisibility(VISIBLE);
        edge.animate().alpha(0).setDuration(120).start();
        move(0, 260, null);
    }

    void conceal() {
        removeCallbacks(leave);
        if (!autoHide() || !out) return;
        // Something is being dropped here, or a menu opened from here is still up.
        if (lit || home.busy()) { stay(); return; }
        out = false;
        edge.animate().alpha(1).setDuration(260).start();
        move(1, 220, () -> setVisibility(INVISIBLE));
    }

    /** Starts the wait before hiding over again. */
    void stay() {
        removeCallbacks(leave);
        if (autoHide()) postDelayed(leave, LINGER);
    }

    private void move(float away, long ms, Runnable then) {
        animate().translationX(targetX(away)).translationY(targetY(away)).setDuration(ms).setInterpolator(Ui.EASE)
                .setUpdateListener(a -> glass.invalidateSelf()).withEndAction(then).start();
    }

    /** True for a point (in window coordinates) on the dock, or between it and its edge. */
    boolean covers(float x, float y) {
        if (!out) return false;
        return side() == LEFT ? x < getRight() : side() == RIGHT ? x > getLeft() : y > getTop();
    }

    /** An app is being dragged: a hidden dock comes out to meet it. */
    void approach(float x, float y) {
        if (!autoHide()) return;
        float near = Ui.dpf(26);
        boolean close = side() == LEFT ? x < near : side() == RIGHT ? x > home.root.getWidth() - near : y > home.root.getHeight() - near;
        if (close) reveal(); else if (covers(x, y)) stay();
    }

    /** How much of the page a revealed dock covers on this side, in pixels. */
    int overlap(int onSide) { return autoHide() && out && side() == onSide ? getWidth() : 0; }

    private float downX, downY;

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        stay();
        return super.dispatchTouchEvent(e);
    }

    /** A push back towards the edge puts it away. */
    private boolean pushed(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        if (!autoHide() || e.getActionMasked() != MotionEvent.ACTION_MOVE) return false;
        float dx = e.getX() - downX, dy = e.getY() - downY;
        float to = side() == LEFT ? -dx : side() == RIGHT ? dx : dy;
        return to > Ui.dp(18) && to > Math.abs(side() == BOTTOM ? dx : dy);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (!pushed(e)) return false;
        conceal();
        return true;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (pushed(e)) conceal();
        return true;
    }

    // ---- apps -----------------------------------------------------------------------------

    void load() {
        if (!Store.has("dock") && !Apps.all.isEmpty()) Store.putStrings("dock", Apps.suggestDock(home));
        apps.clear();
        for (String s : Store.strings("dock")) if (Apps.all.isEmpty() || Apps.find(s) != null) apps.add(s);
        rebuild();
    }

    private void rebuild() {
        removeAllViews();
        for (String comp : apps) {
            AppIcon i = new AppIcon(home, false);
            i.bind(comp);
            i.setOnClickListener(v -> Apps.launch(home, comp, i));
            i.setOnLongClickListener(v -> {
                int[] at = new int[2];
                v.getLocationInWindow(at);
                GlassMenu m = new GlassMenu(home)
                        .add(R.drawable.ic_info, "App info", () -> Apps.info(home, comp))
                        .add(R.drawable.ic_trash, "Remove from dock", () -> { apps.remove(comp); save(); });
                m.show(new Rect(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight()));
                return true;
            });
            addView(i, cell());
        }
        IconButton all = new IconButton(home, R.drawable.ic_grid, "All apps", IconButton.CHIP, home::openDrawer);
        LayoutParams lp = new LayoutParams(Ui.dp(Apps.TILE - 4), Ui.dp(Apps.TILE - 4));
        lp.leftMargin = lp.topMargin = lp.rightMargin = lp.bottomMargin = Ui.dp(5);
        addView(all, lp);
    }

    private LayoutParams cell() {
        LayoutParams lp = new LayoutParams(Ui.dp(Apps.TILE + 4), Ui.dp(Apps.TILE + 4));
        if (side() == BOTTOM) lp.rightMargin = Ui.dp(4); else lp.bottomMargin = Ui.dp(4);
        return lp;
    }

    boolean add(String comp) {
        if (apps.contains(comp)) { home.toast("Already in the dock"); return false; }
        if (apps.size() >= MAX) { home.toast("The dock is full. Remove an app first."); return false; }
        apps.add(comp);
        save();
        return true;
    }

    private void save() { Store.putStrings("dock", apps); rebuild(); }

    void highlight(boolean on) {
        if (on == lit) return;
        lit = on;
        glass.setTint(on ? 0xFFFFFF : 0, on ? 30 : WidgetHost.DEFAULT_OPACITY);
    }

    boolean isHighlighted() { return lit; }
    void refreshGlass() { glass.invalidateSelf(); }

    /** A slim handle at the edge. Tap it or swipe in from it. */
    @SuppressLint("ViewConstructor")
    static final class Edge extends View {
        /** Fits in the empty margin around the widgets, so it takes no touches meant for them. */
        static final float REACH = 18;

        private final HomeActivity home;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float x, y;

        Edge(HomeActivity home) {
            super(home);
            this.home = home;
            setContentDescription("Show dock");
            setOnClickListener(v -> home.dock.reveal());
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), thick = Ui.dpf(4), half = Ui.dpf(30), off = Ui.dpf(4);
            int side = side();
            if (side == BOTTOM) r.set(w / 2 - half, h - off - thick, w / 2 + half, h - off);
            else if (side == LEFT) r.set(off, h / 2 - half, off + thick, h / 2 + half);
            else r.set(w - off - thick, h / 2 - half, w - off, h / 2 + half);
            r.inset(-Ui.dpf(1), -Ui.dpf(1));
            p.setColor(0x33000000);
            c.drawRoundRect(r, thick, thick, p);
            r.inset(Ui.dpf(1), Ui.dpf(1));
            p.setColor(0xB3FFFFFF);
            c.drawRoundRect(r, thick / 2, thick / 2, p);
        }

        /** Newer Android goes Back on a swipe from the side; keep the part around the handle for the dock. */
        @Override protected void onLayout(boolean changed, int l, int t, int right, int b) {
            if (Build.VERSION.SDK_INT < 29) return;
            int mid = (b - t) / 2, half = Math.min(mid, Ui.dp(96));
            setSystemGestureExclusionRects(side() == BOTTOM ? Collections.<Rect>emptyList()
                    : Collections.singletonList(new Rect(0, mid - half, right - l, mid + half)));
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x = e.getX();
                y = e.getY();
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float in = side() == LEFT ? e.getX() - x : side() == RIGHT ? x - e.getX() : y - e.getY();
                if (in > Ui.dp(8)) home.dock.reveal();
            }
            return super.onTouchEvent(e);
        }
    }
}
