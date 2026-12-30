package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.widget.FrameLayout;

/** A pane of glass on the home screen with one widget inside. */
@SuppressLint("ViewConstructor")
final class WidgetHost extends FrameLayout {
    static final int[] TINTS = {0x000000, 0x1B2A4A, 0x0E5A63, 0x2F6B3C, 0xC9791A, 0xB8405E, 0x6A45B8, 0xFFFFFF};
    static final int DEFAULT_TINT = 0x000000, DEFAULT_OPACITY = 22;

    final Item item;
    final WidgetView view;
    final GlassDrawable glass;

    WidgetHost(HomeActivity home, Item item) {
        super(home);
        this.item = item;
        glass = new GlassDrawable(this, Ui.PANEL_INSET, Ui.PANEL_RADIUS);
        setBackground(glass);
        int p = Ui.dp(Ui.PANEL_INSET);
        setPadding(p, p, p, p);
        view = Kind.of(item.type).maker.make(home, item);
        addView(view);
        applyLook();
    }

    void applyLook() {
        int tint = item.get("tint", DEFAULT_TINT), opacity = item.get("opacity", DEFAULT_OPACITY);
        boolean panel = item.get("panel", true);
        glass.setTint(tint, opacity);
        glass.setPanelVisible(panel);
        int choice = item.get("ink", 0);
        float mix = panel ? opacity / 100f : 0;
        float bright = Glass.brightness * (1 - mix) + IconButton.lum(tint) * mix;
        view.ink = choice == 1 ? Ui.WHITE : choice == 2 ? Ui.DARK_INK : bright > .62f ? Ui.DARK_INK : Ui.WHITE;
        view.bind();
        view.requestLayout();
        view.invalidate();
    }

    /** The Edit sheet: the widget's own options first, then the look shared by all widgets. */
    void edit(HomeActivity home) {
        Kind kind = Kind.of(item.type);
        Sheet s = new Sheet(home, kind.name);
        view.options(s);
        s.toggle("Glass panel", "Turn off to float on the wallpaper", item.get("panel", true), v -> change(home, "panel", v));
        s.swatches("Background colour", TINTS, item.get("tint", DEFAULT_TINT), v -> change(home, "tint", v));
        s.slider("Colour opacity", 0, 100, 2, item.get("opacity", DEFAULT_OPACITY), v -> v + "%", v -> change(home, "opacity", v));
        s.segmented("Text", new String[]{"Auto", "Light", "Dark"}, item.get("ink", 0), v -> change(home, "ink", v));
        s.button("Use this look on every widget", false, () -> {
            home.copyLook(item);
            home.toast("Applied to every widget");
        });
        int[] at = new int[2];
        getLocationInWindow(at);
        s.show(at[0] + getWidth() / 2 < home.root.getWidth() / 2);
    }

    private void change(HomeActivity home, String key, Object value) {
        item.set(key, value);
        applyLook();
        home.saveItems();
    }
}
