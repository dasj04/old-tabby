package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Rect;
import android.view.Gravity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** Favourite apps down the left edge, where a landscape screen has room to spare. */
@SuppressLint("ViewConstructor")
final class Dock extends LinearLayout {
    static final int MAX = 6;

    private final HomeActivity home;
    private final GlassDrawable glass;
    private final List<String> apps = new ArrayList<>();
    private boolean lit;

    Dock(HomeActivity home) {
        super(home);
        this.home = home;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(Ui.PANEL_INSET + 8);
        setPadding(p, p, p, p);
        glass = new GlassDrawable(this, Ui.PANEL_INSET, Ui.PANEL_RADIUS);
        setBackground(glass);
        glass.setTint(0, WidgetHost.DEFAULT_OPACITY);
    }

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
        lp.topMargin = lp.bottomMargin = Ui.dp(5);
        addView(all, lp);
    }

    private LayoutParams cell() {
        LayoutParams lp = new LayoutParams(Ui.dp(Apps.TILE + 4), Ui.dp(Apps.TILE + 4));
        lp.bottomMargin = Ui.dp(4);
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
}
