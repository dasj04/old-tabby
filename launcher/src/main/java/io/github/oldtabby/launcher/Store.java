package io.github.oldtabby.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Everything the launcher remembers, kept in one small preferences file. */
final class Store {
    private static SharedPreferences prefs;

    private Store() {}

    static void init(Context c) {
        if (prefs == null) prefs = c.getApplicationContext().getSharedPreferences("tabby", Context.MODE_PRIVATE);
    }

    static boolean has(String key) { return prefs.contains(key); }
    static String get(String key, String d) { return prefs.getString(key, d); }
    static int get(String key, int d) { return prefs.getInt(key, d); }
    static long get(String key, long d) { return prefs.getLong(key, d); }
    static boolean get(String key, boolean d) { return prefs.getBoolean(key, d); }
    static void put(String key, String v) { prefs.edit().putString(key, v).apply(); }
    static void put(String key, int v) { prefs.edit().putInt(key, v).apply(); }
    static void put(String key, long v) { prefs.edit().putLong(key, v).apply(); }
    static void put(String key, boolean v) { prefs.edit().putBoolean(key, v).apply(); }

    static JSONArray array(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (JSONException broken) { return new JSONArray(); }
    }

    static JSONObject object(String key) {
        try { return new JSONObject(prefs.getString(key, "{}")); }
        catch (JSONException broken) { return new JSONObject(); }
    }

    // ---- home screen ----------------------------------------------------------------------

    static List<Item> items() {
        List<Item> out = new ArrayList<>();
        if (!has("items")) return defaults();
        JSONArray a = array("items");
        for (int i = 0; i < a.length(); i++) {
            try {
                Item item = Item.fromJson(a.getJSONObject(i));
                if (item.isApp() || Kind.of(item.type) != null) out.add(item);
            } catch (JSONException skip) { /* one bad entry should not lose the rest */ }
        }
        return out;
    }

    static void saveItems(List<Item> items) {
        JSONArray a = new JSONArray();
        for (Item i : items) {
            try { a.put(i.toJson()); } catch (JSONException e) { throw new IllegalStateException(e); }
        }
        put("items", a.toString());
    }

    /** The first-run arrangement, designed for the 9 by 5 landscape grid. */
    private static List<Item> defaults() {
        List<Item> l = new ArrayList<>();
        l.add(Item.widget("clock", 0, 0, 0, 5, 2));
        l.add(Item.widget("todo", 0, 0, 2, 3, 3));
        l.add(Item.widget("water", 0, 3, 2, 2, 3));
        l.add(Item.widget("calendar", 0, 5, 0, 4, 3));
        l.add(Item.widget("music", 0, 5, 3, 4, 2));
        l.add(Item.widget("timer", 1, 0, 0, 3, 3));
        l.add(Item.widget("stopwatch", 1, 3, 0, 3, 3));
        l.add(Item.widget("countdown", 1, 6, 0, 3, 3));
        return l;
    }

    static List<String> strings(String key) {
        List<String> out = new ArrayList<>();
        JSONArray a = array(key);
        for (int i = 0; i < a.length(); i++) out.add(a.optString(i));
        return out;
    }

    static void putStrings(String key, List<String> v) { put(key, new JSONArray(v).toString()); }
}
