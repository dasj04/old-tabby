package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Rect;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The small menu that appears next to something you press and hold. */
@SuppressLint("ViewConstructor")
final class GlassMenu extends FrameLayout {
    private static final int WIDTH = 218, ROW = 48;

    private final HomeActivity home;
    private final LinearLayout list;
    private final GlassDrawable glass;

    GlassMenu(HomeActivity home) {
        super(home);
        this.home = home;
        setOnClickListener(v -> home.closeOverlay());
        setBackgroundColor(0x33000000);
        list = new LinearLayout(home);
        list.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(Ui.PANEL_INSET + 6);
        list.setPadding(p, p, p, p);
        glass = new GlassDrawable(list, Ui.PANEL_INSET, Ui.PANEL_RADIUS - 6);
        glass.setTint(0x0B0E18, 42);
        list.setBackground(glass);
    }

    GlassMenu add(int icon, String label, Runnable action) {
        LinearLayout row = new LinearLayout(home);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
        ImageView i = new ImageView(home);
        i.setImageResource(icon);
        row.addView(i, new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
        TextView t = Ui.label(home, label, 16, Ui.strong, Ui.WHITE);
        t.setPadding(Ui.dp(14), 0, 0, 0);
        row.addView(t);
        Ui.springy(row);
        row.setOnClickListener(v -> {
            home.closeOverlay();
            action.run();
        });
        list.addView(row, new LinearLayout.LayoutParams(Ui.dp(WIDTH), Ui.dp(ROW)));
        return this;
    }

    /** Opens beside the anchor (in window coordinates), wherever there is room. */
    void show(Rect anchor) {
        int w = Ui.dp(WIDTH) + list.getPaddingLeft() * 2;
        int h = Ui.dp(ROW) * list.getChildCount() + list.getPaddingTop() * 2;
        Rect area = home.usableArea();
        int x = anchor.right - Ui.dp(4);
        if (x + w > area.right) x = anchor.left - w + Ui.dp(4);
        if (x < area.left) x = Math.max(area.left, Math.min(area.right - w, anchor.centerX() - w / 2));
        int y = Math.max(area.top, Math.min(area.bottom - h, anchor.top));
        LayoutParams lp = new LayoutParams(w, h);
        lp.leftMargin = x;
        lp.topMargin = y;
        addView(list, lp);
        home.showOverlay(this);
        list.setPivotX(x > anchor.centerX() ? 0 : w);
        list.setPivotY(Math.min(h, Math.max(0, anchor.centerY() - y)));
        list.setScaleX(.8f);
        list.setScaleY(.8f);
        setAlpha(0);
        animate().alpha(1).setDuration(130).start();
        list.animate().scaleX(1).scaleY(1).setDuration(170).setInterpolator(Ui.EASE).start();
    }

    void hide(Runnable gone) { animate().alpha(0).setDuration(110).withEndAction(gone).start(); }
}
