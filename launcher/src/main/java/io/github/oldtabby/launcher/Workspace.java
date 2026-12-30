package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.List;

/** The sideways pager: sliding between pages, press-and-hold, and dragging things around. */
@SuppressLint("ViewConstructor")
final class Workspace extends ViewGroup {
    static final int MAX_PAGES = 6;

    private final HomeActivity home;
    private final List<PageView> pages = new ArrayList<>();
    private final OverScroller scroller;
    private final int slop;
    private VelocityTracker velocity;
    private int current;

    Workspace(HomeActivity home) {
        super(home);
        this.home = home;
        scroller = new OverScroller(home, t -> { t -= 1; return t * t * t + 1; });
        slop = ViewConfiguration.get(home).getScaledTouchSlop();
    }

    // ---- contents -------------------------------------------------------------------------

    void rebuild(List<Item> items) {
        removeAllViews();
        pages.clear();
        int count = 1;
        for (Item i : items) count = Math.max(count, Math.min(MAX_PAGES, i.page + 1));
        while (pages.size() < count) addPage();
        for (Item i : items) {
            i.page = Math.max(0, Math.min(count - 1, i.page));
            pages.get(i.page).addView(viewFor(i));
        }
        current = Math.min(current, count - 1);
    }

    private void addPage() {
        PageView p = new PageView(home);
        pages.add(p);
        addView(p);
    }

    private View viewFor(Item i) {
        View v;
        if (i.isApp()) {
            AppIcon a = new AppIcon(home, true);
            a.bind(i.component);
            a.setOnClickListener(x -> Apps.launch(home, i.component, a));
            v = a;
        } else {
            v = new WidgetHost(home, i);
        }
        v.setTag(i);
        return v;
    }

    int page() { return current; }
    int pageCount() { return pages.size(); }
    PageView pageView(int i) { return pages.get(i); }

    List<WidgetHost> hosts(boolean onlyVisiblePage) {
        List<WidgetHost> out = new ArrayList<>();
        for (int p = 0; p < pages.size(); p++) {
            if (onlyVisiblePage && p != current) continue;
            for (int i = 0; i < pages.get(p).getChildCount(); i++) {
                View v = pages.get(p).getChildAt(i);
                if (v instanceof WidgetHost) out.add((WidgetHost) v);
            }
        }
        return out;
    }

    void rebindIcons() {
        for (PageView p : pages) {
            for (int i = 0; i < p.getChildCount(); i++) {
                View v = p.getChildAt(i);
                if (v instanceof AppIcon) ((AppIcon) v).bind(PageView.item(v).component);
            }
        }
    }

    /** Puts a new item in the first gap, looking at the page you are on first. */
    boolean addItem(Item item) {
        for (int n = 0; n <= pages.size(); n++) {
            int p = (current + n) % (pages.size() + 1);
            if (p == pages.size()) continue;
            if (tryPlace(item, p)) return true;
        }
        if (pages.size() >= MAX_PAGES) return false;
        addPage();
        return tryPlace(item, pages.size() - 1);
    }

    private boolean tryPlace(Item item, int p) {
        // Before the first layout there is no pixel size yet, but cells are all this needs.
        Rect at = pages.get(p).nearest(0, 0, item.w, item.h, null);
        if (at == null) return false;
        item.page = p; item.x = at.left; item.y = at.top;
        View v = viewFor(item);
        pages.get(p).addView(v);
        v.setAlpha(0);
        v.setScaleX(.85f);
        v.setScaleY(.85f);
        v.animate().alpha(1).scaleX(1).scaleY(1).setDuration(260).setInterpolator(Ui.EASE).start();
        goTo(p, true);
        return true;
    }

    void removeItem(Item item) {
        PageView p = pages.get(item.page);
        for (int i = 0; i < p.getChildCount(); i++) {
            View v = p.getChildAt(i);
            if (PageView.item(v) == item) {
                v.animate().alpha(0).scaleX(.85f).scaleY(.85f).setDuration(150)
                        .withEndAction(() -> { p.removeView(v); dropEmptyPages(); home.saveItems(); }).start();
                return;
            }
        }
    }

    private void dropEmptyPages() {
        for (int i = pages.size() - 1; i >= 0 && pages.size() > 1; i--) {
            if (pages.get(i).getChildCount() == 0) {
                removeView(pages.remove(i));
                if (current > i || current >= pages.size()) current--;
            }
        }
        for (int i = 0; i < pages.size(); i++) {
            for (int c = 0; c < pages.get(i).getChildCount(); c++) PageView.item(pages.get(i).getChildAt(c)).page = i;
        }
        current = Math.max(0, current);
        requestLayout();
        home.dots.update();
    }

    List<Item> items() {
        List<Item> out = new ArrayList<>();
        for (PageView p : pages) for (int i = 0; i < p.getChildCount(); i++) out.add(PageView.item(p.getChildAt(i)));
        if (drag != null) out.add(PageView.item(drag));
        return out;
    }

    // ---- layout and sliding ---------------------------------------------------------------

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        for (PageView p : pages) p.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        for (int i = 0; i < pages.size(); i++) pages.get(i).layout(i * w, 0, (i + 1) * w, b - t);
        if (scroller.isFinished() && !paging) super.scrollTo(current * w, 0);
    }

    float position() { return getWidth() == 0 ? current : getScrollX() / (float) getWidth(); }

    void goTo(int page, boolean smooth) {
        page = Math.max(0, Math.min(pages.size() - 1, page));
        boolean changed = page != current;
        current = page;
        int target = page * getWidth();
        if (smooth && getWidth() > 0) {
            scroller.startScroll(getScrollX(), 0, target - getScrollX(), 0, 380);
            postInvalidateOnAnimation();
        } else {
            scroller.abortAnimation();
            scrollTo(target, 0);
        }
        if (changed) home.pageChanged();
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    @Override protected void onScrollChanged(int l, int t, int ol, int ot) {
        super.onScrollChanged(l, t, ol, ot);
        refreshGlass();
        home.dots.invalidate();
    }

    /** Glass shows what is behind it, so it has to be redrawn whenever it moves. */
    void refreshGlass() {
        int w = getWidth();
        for (int p = 0; p < pages.size(); p++) {
            if (Math.abs(p * w - getScrollX()) >= w) continue;
            PageView page = pages.get(p);
            for (int i = 0; i < page.getChildCount(); i++) {
                View v = page.getChildAt(i);
                if (v instanceof WidgetHost) ((WidgetHost) v).glass.invalidateSelf();
            }
        }
    }

    // ---- touch ----------------------------------------------------------------------------

    private float downX, downY, lastX;
    private boolean paging, held, swiped;
    private View heldView;
    private final Runnable hold = this::onHold;

    private View childAt(float x, float y) {
        PageView p = pages.get(current);
        for (int i = p.getChildCount() - 1; i >= 0; i--) {
            View v = p.getChildAt(i);
            if (x >= v.getLeft() && x < v.getRight() && y >= v.getTop() && y < v.getBottom()) return v;
        }
        return null;
    }

    private void begin(MotionEvent e) {
        downX = lastX = e.getX();
        downY = e.getY();
        held = swiped = false;
        paging = !scroller.isFinished();
        scroller.abortAnimation();
        if (velocity == null) velocity = VelocityTracker.obtain(); else velocity.clear();
        heldView = childAt(downX, downY);
        removeCallbacks(hold);
        if (!paging) postDelayed(hold, 430);
    }

    /** Returns true once this gesture belongs to the workspace and not to a widget. */
    private boolean follow(MotionEvent e) {
        if (velocity != null) velocity.addMovement(e);
        float dx = e.getX() - downX, dy = e.getY() - downY;
        if (held || paging || swiped) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            if (Math.hypot(dx, dy) > slop) removeCallbacks(hold);
            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                paging = true;
                lastX = e.getX();
            } else if (dy < -slop * 3 && -dy > Math.abs(dx) * 1.5f) {
                swiped = true;
                home.openDrawer();
            }
        }
        return held || paging || swiped;
    }

    @Override public void requestDisallowInterceptTouchEvent(boolean disallow) {
        if (disallow) removeCallbacks(hold);
        super.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            home.dock.conceal();
            begin(e);
            return paging;
        }
        boolean mine = follow(e);
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) removeCallbacks(hold);
        return mine;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) return true;
        follow(e);
        if (a == MotionEvent.ACTION_MOVE) {
            if (drag != null) {
                moveDrag(e.getX(), e.getY());
            } else if (held) {
                if (heldView != null && Math.hypot(e.getX() - downX, e.getY() - downY) > slop * 1.5f) startDrag(e.getX(), e.getY());
            } else if (paging) {
                float dx = lastX - e.getX();
                lastX = e.getX();
                int max = (pages.size() - 1) * getWidth();
                if (getScrollX() + dx < 0 || getScrollX() + dx > max) dx *= .3f;
                scrollBy(Math.round(dx), 0);
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(hold);
            if (drag != null) {
                endDrag();
            } else if (paging) {
                velocity.computeCurrentVelocity(1000);
                float v = velocity.getXVelocity();
                int target = Math.round(position());
                if (v < -Ui.dp(320)) target = (int) Math.floor(position()) + 1;
                else if (v > Ui.dp(320)) target = (int) Math.ceil(position()) - 1;
                paging = false;
                goTo(target, true);
            }
            paging = held = swiped = false;
        }
        return true;
    }

    private void onHold() {
        held = true;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (heldView == null) {
            home.emptyMenu(Math.round(downX) + left(), Math.round(downY) + top());
            return;
        }
        int[] at = new int[2];
        heldView.getLocationInWindow(at);
        home.itemMenu(heldView, new Rect(at[0], at[1], at[0] + heldView.getWidth(), at[1] + heldView.getHeight()));
    }

    private int left() { int[] a = new int[2]; getLocationInWindow(a); return a[0]; }
    private int top() { int[] a = new int[2]; getLocationInWindow(a); return a[1]; }

    // ---- dragging -------------------------------------------------------------------------

    private View drag;
    private int homePage, homeX, homeY;
    private float grabX, grabY;
    private Rect landing;
    private int hover;
    private final Runnable flip = () -> {
        if (drag == null || hover == 0) return;
        int next = current + hover;
        if (next == pages.size() && next < MAX_PAGES && pages.get(current).getChildCount() > 0) addPage();
        if (next >= 0 && next < pages.size()) {
            pages.get(current).setGhost(null);
            // A page that was just added has no layout until the next pass.
            post(() -> goTo(next, true));
        }
        hover = 0;
    };

    private void startDrag(float x, float y) {
        home.closeOverlay();
        View v = heldView;
        Item it = PageView.item(v);
        homePage = it.page; homeX = it.x; homeY = it.y;
        grabX = downX - v.getLeft();
        grabY = downY - v.getTop();
        int w = v.getWidth(), h = v.getHeight();
        v.animate().cancel();
        pages.get(current).removeView(v);
        home.dragLayer.addView(v, new FrameLayout.LayoutParams(w, h));
        drag = v;
        v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120).start();
        moveDrag(x, y);
    }

    private void moveDrag(float x, float y) {
        PageView p = pages.get(current);
        Item it = PageView.item(drag);
        float px = x - grabX, py = y - grabY;
        drag.setTranslationX(px + left());
        drag.setTranslationY(py + top());
        if (drag instanceof WidgetHost) ((WidgetHost) drag).glass.invalidateSelf();
        float wx = x + left(), wy = y + top();
        if (it.isApp()) home.dock.approach(wx, wy);
        boolean overDock = it.isApp() && home.dock.covers(wx, wy);
        home.dock.highlight(overDock);
        landing = overDock ? null : p.nearest(px / p.cellW(), py / p.cellH(), it.w, it.h, it);
        p.setGhost(landing);
        int side = overDock ? 0 : x < home.dock.overlap(Dock.LEFT) + Ui.dp(26) ? -1
                : x > getWidth() - home.dock.overlap(Dock.RIGHT) - Ui.dp(30) ? 1 : 0;
        if (side != hover) {
            hover = side;
            removeCallbacks(flip);
            if (side != 0) postDelayed(flip, 520);
        }
    }

    private void endDrag() {
        removeCallbacks(flip);
        hover = 0;
        View v = drag;
        Item it = PageView.item(v);
        PageView p = pages.get(current);
        p.setGhost(null);
        drag = null;
        boolean toDock = it.isApp() && home.dock.isHighlighted();
        home.dock.highlight(false);
        home.dragLayer.removeView(v);
        v.animate().cancel();
        float fromX = v.getTranslationX() - left(), fromY = v.getTranslationY() - top();
        v.setScaleX(1); v.setScaleY(1);
        if (toDock && home.dock.add(it.component)) {
            dropEmptyPages();
            home.saveItems();
            return;
        }
        if (landing != null) {
            it.page = current; it.x = landing.left; it.y = landing.top;
        } else {
            it.page = homePage; it.x = homeX; it.y = homeY;
            goTo(homePage, true);
        }
        PageView dest = pages.get(it.page);
        dest.addView(v);
        v.setTranslationX(fromX - it.x * dest.cellW());
        v.setTranslationY(fromY - it.y * dest.cellH());
        v.animate().translationX(0).translationY(0).setDuration(220).setInterpolator(Ui.EASE)
                .setUpdateListener(a -> { if (v instanceof WidgetHost) ((WidgetHost) v).glass.invalidateSelf(); })
                .withEndAction(() -> { v.animate().setUpdateListener(null); dropEmptyPages(); home.saveItems(); }).start();
    }

    /** The little dots that say which page you are on. */
    static final class Dots extends View {
        private final HomeActivity home;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Dots(HomeActivity home) { super(home); this.home = home; }

        void update() { setVisibility(home.workspace.pageCount() > 1 ? VISIBLE : INVISIBLE); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            int n = home.workspace.pageCount();
            float gap = Ui.dpf(16), pos = home.workspace.position(), rad = Ui.dpf(3);
            float x = getWidth() / 2f - gap * (n - 1) / 2, y = getHeight() / 2f;
            for (int i = 0; i < n; i++) {
                float near = Math.max(0, 1 - Math.abs(i - pos));
                p.setColor(Ui.alpha(Ui.WHITE, .42f + .56f * near));
                float half = rad + Ui.dpf(4) * near;
                r.set(x + i * gap - half, y - rad, x + i * gap + half, y + rad);
                c.drawRoundRect(r, rad, rad, p);
            }
        }
    }
}
