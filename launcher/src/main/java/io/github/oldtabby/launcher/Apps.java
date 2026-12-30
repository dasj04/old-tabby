package io.github.oldtabby.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.LruCache;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The installed apps and their icons. Icons are drawn once onto matching glass tiles. */
final class Apps {
    static final class App {
        final ComponentName component;
        final String label;
        App(ComponentName component, String label) { this.component = component; this.label = label; }
    }

    static final int TILE = 56;

    static volatile List<App> all = Collections.emptyList();
    private static volatile Map<String, App> byName = new HashMap<>();
    /** 72 tiles is about 900 KB on a 160 dpi screen. */
    private static final LruCache<String, Bitmap> ICONS = new LruCache<>(72);

    private Apps() {}

    static App find(String component) { return byName.get(component); }

    static void load(Context c, Runnable done) {
        PackageManager pm = c.getPackageManager();
        String self = c.getPackageName();
        Bg.run(() -> {
            List<App> list = new ArrayList<>();
            Map<String, App> map = new HashMap<>();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                if (r.activityInfo.packageName.equals(self)) continue;
                App a = new App(new ComponentName(r.activityInfo.packageName, r.activityInfo.name),
                        r.loadLabel(pm).toString().trim());
                list.add(a);
                map.put(a.component.flattenToShortString(), a);
            }
            Collator order = Collator.getInstance();
            Collections.sort(list, (a, b) -> order.compare(a.label, b.label));
            Bg.ui(() -> { all = list; byName = map; done.run(); });
        });
    }

    static void forget(String pkg) {
        for (String k : ICONS.snapshot().keySet()) if (k.startsWith(pkg + "/")) ICONS.remove(k);
    }

    static void trim() { ICONS.evictAll(); }

    static Bitmap cached(String component) { return ICONS.get(component); }

    static void icon(Context c, String component, Bg.Result<Bitmap> result) {
        Bitmap hit = ICONS.get(component);
        if (hit != null) { result.got(hit); return; }
        PackageManager pm = c.getPackageManager();
        Bg.run(() -> {
            Bitmap b;
            try {
                b = tile(pm.getActivityIcon(ComponentName.unflattenFromString(component)));
            } catch (PackageManager.NameNotFoundException | RuntimeException gone) {
                return;
            }
            Bg.ui(() -> { ICONS.put(component, b); result.got(b); });
        });
    }

    private static Bitmap tile(Drawable d) {
        int s = Ui.dp(TILE), in = Math.round(s * .14f);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF(1, 1, s - 1, s - 1);
        float rad = Ui.dpf(Ui.INNER_RADIUS);
        p.setShader(new LinearGradient(0, 0, 0, s, 0x66FFFFFF, 0x2EFFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, Ui.dpf(1)));
        p.setShader(new LinearGradient(0, 0, s, s, new int[]{0xCCFFFFFF, 0x33FFFFFF, 0x80FFFFFF},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        d.setBounds(in, in, s - in, s - in);
        d.draw(c);
        return b;
    }

    static void launch(HomeActivity home, String component, android.view.View from) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName.unflattenFromString(component))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        android.app.ActivityOptions o = android.app.ActivityOptions.makeScaleUpAnimation(
                from, 0, 0, from.getWidth(), from.getHeight());
        try { home.startActivity(i, o.toBundle()); }
        catch (RuntimeException e) { home.toast("This app can't be opened"); }
    }

    static void info(HomeActivity home, String component) {
        home.open(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(component)));
    }

    static void uninstall(HomeActivity home, String component) {
        home.open(new Intent(Intent.ACTION_DELETE, pkg(component)));
    }

    private static Uri pkg(String component) {
        return Uri.fromParts("package", ComponentName.unflattenFromString(component).getPackageName(), null);
    }

    static boolean removable(Context c, String component) {
        try {
            int f = c.getPackageManager().getApplicationInfo(
                    ComponentName.unflattenFromString(component).getPackageName(), 0).flags;
            return (f & ApplicationInfo.FLAG_SYSTEM) == 0;
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    /** A sensible dock for a first run, from whatever this tablet has. */
    static List<String> suggestDock(Context c) {
        List<String> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        String[] wanted = {Intent.CATEGORY_APP_BROWSER, Intent.CATEGORY_APP_MUSIC, Intent.CATEGORY_APP_GALLERY,
                Intent.CATEGORY_APP_EMAIL, Intent.CATEGORY_APP_MARKET};
        for (String cat : wanted) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                addIfListed(out, r.activityInfo.packageName);
                break;
            }
        }
        ResolveInfo settings = pm.resolveActivity(new Intent(android.provider.Settings.ACTION_SETTINGS), 0);
        if (settings != null) addIfListed(out, settings.activityInfo.packageName);
        return out;
    }

    private static void addIfListed(List<String> out, String pkg) {
        for (App a : all) {
            String n = a.component.flattenToShortString();
            if (a.component.getPackageName().equals(pkg) && !out.contains(n) && out.size() < Dock.MAX) {
                out.add(n);
                return;
            }
        }
    }
}
