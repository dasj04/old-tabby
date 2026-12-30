package io.github.oldtabby.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.lang.ref.WeakReference;

/** The home screen. Everything is one activity with lightweight panels on top. */
public final class HomeActivity extends Activity {
    private static final int PICK_PHOTO = 7;
    private static WeakReference<HomeActivity> live = new WeakReference<>(null);

    FrameLayout root, dragLayer;
    Workspace workspace;
    Workspace.Dots dots;
    Dock dock;
    MusicHub music;
    private FrameLayout overlays;
    private View overlay;
    private final Rect insets = new Rect();
    private boolean resumed;
    private TextView toast;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        live = new WeakReference<>(this);
        Store.init(this);
        Ui.init(this);

        Window w = getWindow();
        w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);

        root = new FrameLayout(this);
        music = new MusicHub(this, this::musicChanged);
        workspace = new Workspace(this);
        dots = new Workspace.Dots(this);
        dock = new Dock(this);
        dragLayer = new FrameLayout(this);
        overlays = new FrameLayout(this);
        root.addView(workspace);
        root.addView(dots);
        root.addView(dock.edge);
        root.addView(dock);
        root.addView(dragLayer);
        root.addView(overlays);
        root.setOnApplyWindowInsetsListener((v, i) -> {
            // Android 5.0 leaves the stable values empty, so take the live ones there. Those also
            // report the keyboard, which is far taller than any navigation bar.
            int bottom = i.getSystemWindowInsetBottom() > Ui.dp(100) ? insets.bottom : i.getSystemWindowInsetBottom();
            Rect now = new Rect(Math.max(i.getStableInsetLeft(), i.getSystemWindowInsetLeft()),
                    Math.max(i.getStableInsetTop(), i.getSystemWindowInsetTop()),
                    Math.max(i.getStableInsetRight(), i.getSystemWindowInsetRight()), Math.max(i.getStableInsetBottom(), bottom));
            if (now.top == 0) now.top = insets.top;
            if (!now.equals(insets)) { insets.set(now); layoutParts(); }
            return i.consumeSystemWindowInsets();
        });
        setContentView(root);
        layoutParts();
        applyBars();

        workspace.rebuild(Store.items());
        dots.update();
        dock.load();
        waterPlaced();
        TimerState.schedule(this);
        Alarms.scheduleWater(this);
        loadWallpaper();
        reloadApps();

        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packages);
        super.onDestroy();
    }

    // ---- layout ---------------------------------------------------------------------------

    private boolean hideBar() { return Store.get("hideBar", false); }

    /** The part of the screen not under system bars, in window coordinates. */
    Rect usableArea() {
        int m = Ui.dp(6);
        return new Rect(insets.left + m, (hideBar() ? 0 : insets.top) + m,
                Math.max(1, root.getWidth()) - insets.right - m, Math.max(1, root.getHeight()) - insets.bottom - m);
    }

    private void layoutParts() {
        int m = Ui.dp(6), dotsH = Ui.dp(14), dockW = Ui.dp(Dock.THICKNESS), side = Dock.side();
        int l = insets.left + m, t = (hideBar() ? 0 : insets.top) + m, r = insets.right + m, b = insets.bottom;
        boolean low = side == Dock.BOTTOM;
        int where = low ? Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
                : (side == Dock.LEFT ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL;
        FrameLayout.LayoutParams d = new FrameLayout.LayoutParams(low ? -2 : dockW, low ? dockW : -2, where);
        d.setMargins(l, t, r, low ? b : b + m);
        dock.setLayoutParams(d);
        int reach = Ui.dp(Dock.Edge.REACH);
        FrameLayout.LayoutParams e = new FrameLayout.LayoutParams(low ? -1 : reach, low ? reach : -1, where);
        e.setMargins(insets.left, t, insets.right, b);
        dock.edge.setLayoutParams(e);
        // A dock that hides takes no room from the pages; it slides over them.
        if (!Dock.autoHide()) {
            if (side == Dock.LEFT) l += dockW + Ui.dp(2);
            else if (side == Dock.RIGHT) r += dockW + Ui.dp(2);
            else b += dockW;
        } else if (low) {
            b += Ui.dp(10); // the handle goes below the page dots, not over them
        }
        FrameLayout.LayoutParams g = new FrameLayout.LayoutParams(-1, -1);
        g.setMargins(l, t, r, b + dotsH);
        workspace.setLayoutParams(g);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, dotsH, Gravity.BOTTOM);
        p.setMargins(l, 0, r, b);
        dots.setLayoutParams(p);
        overlays.setPadding(0, 0, 0, 0);
        if (overlay instanceof Sheet || overlay instanceof Drawer) padOverlay(overlay);
        root.post(this::refreshGlass);
    }

    private void dockChanged() {
        dock.settle();
        layoutParts();
    }

    /** True while a menu or panel is open. */
    boolean busy() { return overlay != null; }

    private void padOverlay(View v) {
        v.setPadding(insets.left, hideBar() ? 0 : insets.top, insets.right, insets.bottom);
    }

    /** Hidden bars come back with a swipe from the top edge, then leave again by themselves. */
    private void applyBars() {
        int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (hideBar()) f |= View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        root.setSystemUiVisibility(f);
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) applyBars();
    }

    private void loadWallpaper() {
        Point size = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        int w = Math.max(size.x, size.y), h = Math.min(size.x, size.y);
        Bg.run(() -> {
            Glass.load(getApplicationContext(), w, h);
            Bg.ui(() -> {
                BitmapDrawable d = new BitmapDrawable(getResources(), Glass.wall);
                d.setGravity(Gravity.FILL);
                root.setBackground(d);
                // The wallpaper covers everything, so the window behind it need not be drawn at all.
                getWindow().setBackgroundDrawable(null);
                for (WidgetHost x : workspace.hosts(false)) x.applyLook();
                refreshGlass();
            });
        });
    }

    void refreshGlass() {
        workspace.refreshGlass();
        dock.refreshGlass();
    }

    // ---- apps -----------------------------------------------------------------------------

    private void reloadApps() {
        Apps.load(this, () -> {
            dock.load();
            workspace.rebindIcons();
        });
    }

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String pkg = i.getData() == null ? "" : i.getData().getSchemeSpecificPart();
            Apps.forget(pkg);
            if (Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction()) && !i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                for (Item item : workspace.items()) if (item.component.startsWith(pkg + "/")) workspace.removeItem(item);
            }
            reloadApps();
        }
    };

    void addApp(String component) {
        Item i = new Item(Item.APP);
        i.component = component;
        add(i);
    }

    private void addWidget(Kind k) {
        add(Item.widget(k.type, 0, 0, 0, k.w, k.h));
        waterPlaced();
        Alarms.scheduleWater(this);
        if (k.type.equals("water") || k.type.equals("timer")) askToNotify();
    }

    private void add(Item i) {
        closeOverlay();
        if (workspace.addItem(i)) { dots.update(); saveItems(); }
        else toast("Every page is full. Remove something first.");
    }

    void saveItems() { Store.saveItems(workspace.items()); }

    /** Reminders only make sense while there is a water widget to log with. */
    private void waterPlaced() {
        boolean any = false;
        for (Item i : workspace.items()) any |= i.type.equals("water");
        Store.put("water.placed", any);
    }

    void copyLook(Item from) {
        for (WidgetHost h : workspace.hosts(false)) {
            for (String k : new String[]{"tint", "opacity", "panel", "ink"}) {
                if (from.cfg.has(k)) h.item.set(k, from.cfg.opt(k)); else h.item.cfg.remove(k);
            }
            h.applyLook();
        }
        saveItems();
    }

    // ---- menus and panels -----------------------------------------------------------------

    void itemMenu(View v, Rect at) {
        Item item = PageView.item(v);
        GlassMenu m = new GlassMenu(this);
        if (item.isApp()) {
            m.add(R.drawable.ic_info, "App info", () -> Apps.info(this, item.component));
            m.add(R.drawable.ic_x, "Remove from home", () -> workspace.removeItem(item));
            if (Apps.removable(this, item.component)) m.add(R.drawable.ic_trash, "Uninstall", () -> Apps.uninstall(this, item.component));
        } else {
            WidgetHost host = (WidgetHost) v;
            m.add(R.drawable.ic_resize, "Resize", () -> showOverlay(new ResizeFrame(this, host)));
            m.add(R.drawable.ic_edit, "Edit", () -> host.edit(this));
            m.add(R.drawable.ic_trash, "Remove", () -> {
                workspace.removeItem(item);
                Bg.MAIN.postDelayed(() -> { waterPlaced(); Alarms.scheduleWater(this); }, 400);
            });
        }
        m.show(at);
    }

    void emptyMenu(int x, int y) {
        new GlassMenu(this)
                .add(R.drawable.ic_plus, "Add a widget", this::widgetSheet)
                .add(R.drawable.ic_image, "Wallpaper", this::wallpaperSheet)
                .add(R.drawable.ic_settings, "Settings", this::settingsSheet)
                .show(new Rect(x, y, x, y));
    }

    void widgetSheet() {
        Sheet s = new Sheet(this, "Add a widget");
        for (Kind k : Kind.ALL) s.row(k.icon, k.name, k.blurb, () -> addWidget(k));
        s.show(true);
    }

    private void wallpaperSheet() {
        Sheet s = new Sheet(this, "Wallpaper");
        LinearLayout line = null;
        int n = Glass.BUILT_IN.length + (Glass.photo(this).exists() ? 1 : 0);
        for (int i = 0; i < n; i++) {
            String name = i < Glass.BUILT_IN.length ? Glass.BUILT_IN[i] : "photo";
            if (i % 2 == 0) { line = new LinearLayout(this); s.add(line, Ui.dp(104), 10); }
            WallpaperTile t = new WallpaperTile(this, name, name.equals(Glass.current()));
            t.setOnClickListener(v -> { Store.put("wallpaper", name); loadWallpaper(); closeOverlay(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.rightMargin = i % 2 == 0 ? Ui.dp(10) : 0;
            line.addView(t, lp);
        }
        if (n % 2 == 1) line.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1));
        s.button("Choose a photo", true, () -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(i, PICK_PHOTO); } catch (RuntimeException e) { toast("No app here can pick photos"); }
        });
        s.show(true);
    }

    void settingsSheet() {
        Sheet s = new Sheet(this, "Settings");
        s.toggle("Auto-hide notification bar", "Swipe down from the top edge to peek at it", hideBar(), v -> {
            Store.put("hideBar", v);
            applyBars();
            layoutParts();
        });
        s.toggle("Auto-hide dock", "Swipe in from its edge or tap its handle", Dock.autoHide(), v -> {
            Store.put("dock.autoHide", v);
            dockChanged();
        });
        s.segmented("Dock position", new String[]{"Left", "Right", "Bottom"}, Dock.side(), v -> {
            Store.put("dock.side", v);
            dockChanged();
        });
        s.row(R.drawable.ic_home, "Set as home screen", "Choose what the Home button opens", () -> open(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS)));
        s.row(R.drawable.ic_plus, "Add a widget", null, this::widgetSheet);
        s.row(R.drawable.ic_image, "Wallpaper", null, this::wallpaperSheet);
        s.row(R.drawable.ic_smartphone, "Music source", "The phone the music widget follows", () -> MusicWidget.source(this, true));
        s.row(R.drawable.ic_info, "About and licences", null, this::aboutSheet);
        s.show(true);
    }

    private void aboutSheet() {
        Sheet s = new Sheet(this, "Old Tabby");
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { /* it's us */ }
        s.note("Version " + version + ". A home screen that gives old tablets a second life. Free software under the MIT licence.");
        s.caption("Made with");
        s.note("Inter typeface, SIL Open Font Licence 1.1\n© The Inter Project Authors");
        s.note("Lucide icons, ISC licence\n© Lucide Icons and Contributors. Some come from Feather, MIT licence, © Cole Bemis");
        s.note("Weather and places by Open-Meteo.com, CC BY 4.0");
        s.note("The full licence texts are in the project’s licenses folder.");
        s.show(true);
    }

    void openDrawer() { new Drawer(this).show(); }

    void showOverlay(View v) {
        overlays.removeAllViews();
        overlay = v;
        if (v instanceof Sheet || v instanceof Drawer) padOverlay(v);
        overlays.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    void closeOverlay() {
        View v = overlay;
        if (v == null) return;
        overlay = null;
        Runnable gone = () -> overlays.removeView(v);
        if (v instanceof Sheet) ((Sheet) v).hide(gone);
        else if (v instanceof Drawer) ((Drawer) v).hide(gone);
        else if (v instanceof GlassMenu) ((GlassMenu) v).hide(gone);
        else gone.run();
    }

    void toast(String s) {
        if (toast != null) root.removeView(toast);
        TextView t = toast = Ui.label(this, s, 15, Ui.strong, Ui.WHITE);
        t.setPadding(Ui.dp(26), Ui.dp(18), Ui.dp(26), Ui.dp(18));
        GlassDrawable g = new GlassDrawable(t, Ui.PANEL_INSET, 22);
        g.setTint(0x0B0E18, 60);
        t.setBackground(g);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = usableArea().top;
        root.addView(t, lp);
        t.setAlpha(0);
        t.animate().alpha(1).setDuration(160).start();
        t.announceForAccessibility(s);
        t.postDelayed(() -> t.animate().alpha(0).setDuration(220).withEndAction(() -> root.removeView(t)).start(), 2200);
    }

    void open(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { toast("This tablet doesn’t have that screen"); }
    }

    // ---- permissions, only needed on newer Android ----------------------------------------

    void askToNotify() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    void askForBluetooth() {
        if (Build.VERSION.SDK_INT >= 31) requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 2);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (code == 2) music.connect(); }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK_PHOTO || result != RESULT_OK || data == null || data.getData() == null) return;
        int w = root.getWidth(), h = root.getHeight();
        Bg.run(() -> {
            try {
                Glass.importPhoto(getApplicationContext(), data.getData(), Math.max(w, h), Math.min(w, h));
                Bg.ui(() -> { Store.put("wallpaper", "photo"); loadWallpaper(); closeOverlay(); });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Bg.ui(() -> toast("That photo couldn’t be opened"));
            }
        });
    }

    // ---- keeping widgets current ----------------------------------------------------------

    /** One shared heartbeat. It runs only as often as the busiest widget on this page needs. */
    private final Runnable beat = new Runnable() {
        @Override public void run() {
            Bg.MAIN.removeCallbacks(this);
            if (!resumed) return;
            long now = System.currentTimeMillis(), next = 60_000 - now % 60_000 + 20;
            for (WidgetHost h : workspace.hosts(true)) {
                h.view.tick();
                long every = h.view.tickEvery();
                if (every > 0) next = Math.min(next, every);
            }
            Bg.MAIN.postDelayed(this, next);
        }
    };

    void retick() { beat.run(); }
    void pageChanged() { retick(); }

    /** Stored data changed (a task, a glass of water, a timer): every widget reads it again. */
    void dataChanged() {
        for (WidgetHost h : workspace.hosts(false)) h.view.bind();
        retick();
    }

    static void notifyData() {
        HomeActivity h = live.get();
        if (h != null && !h.isDestroyed()) h.dataChanged();
    }

    private void musicChanged() {
        for (WidgetHost h : workspace.hosts(false)) if (h.view instanceof MusicWidget) h.view.bind();
        retick();
    }

    @Override protected void onStart() { super.onStart(); music.start(); }
    @Override protected void onStop() { music.stop(); dock.conceal(); super.onStop(); }
    @Override protected void onResume() { super.onResume(); resumed = true; dataChanged(); }
    @Override protected void onPause() { resumed = false; Bg.MAIN.removeCallbacks(beat); super.onPause(); }

    /** The Home button while already home: tidy up, then go to the first page. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (overlay != null) closeOverlay(); else workspace.goTo(0, true);
    }

    @Override public void onBackPressed() { closeOverlay(); }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) Apps.trim();
    }

    /** A wallpaper preview. */
    private static final class WallpaperTile extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();
        private final String name;
        private final boolean chosen;

        WallpaperTile(Context c, String name, boolean chosen) {
            super(c);
            this.name = name;
            this.chosen = chosen;
            setContentDescription(name);
            Ui.springy(this);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            Bg.run(() -> {
                android.graphics.Bitmap b = Glass.thumbnail(getContext(), name, w, h);
                Bg.ui(() -> {
                    if (b == null) return;
                    p.setShader(new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
                    invalidate();
                });
            });
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float rad = Ui.dpf(Ui.INNER_RADIUS), s = Ui.dpf(chosen ? 3 : 1);
            r.set(0, 0, getWidth(), getHeight());
            if (p.getShader() != null) c.drawRoundRect(r, rad, rad, p);
            android.graphics.Paint line = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            line.setStyle(android.graphics.Paint.Style.STROKE);
            line.setStrokeWidth(s);
            line.setColor(chosen ? Ui.AMBER : 0x4DFFFFFF);
            r.inset(s / 2, s / 2);
            c.drawRoundRect(r, rad, rad, line);
        }
    }
}
