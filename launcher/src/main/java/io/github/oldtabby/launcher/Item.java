package io.github.oldtabby.launcher;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** One thing on the home screen: an app shortcut or a widget, with its place on the grid. */
final class Item {
    static final String APP = "app";

    String id = UUID.randomUUID().toString();
    String type;
    String component = "";
    int page, x, y, w = 1, h = 1;
    JSONObject cfg = new JSONObject();

    Item(String type) { this.type = type; }

    static Item widget(String type, int page, int x, int y, int w, int h) {
        Item i = new Item(type);
        i.page = page; i.x = x; i.y = y; i.w = w; i.h = h;
        return i;
    }

    boolean isApp() { return APP.equals(type); }

    int get(String key, int fallback) { return cfg.optInt(key, fallback); }
    boolean get(String key, boolean fallback) { return cfg.optBoolean(key, fallback); }
    String get(String key, String fallback) { return cfg.optString(key, fallback); }

    void set(String key, Object value) {
        try { cfg.put(key, value); } catch (JSONException e) { throw new IllegalArgumentException(e); }
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("type", type).put("component", component)
                .put("page", page).put("x", x).put("y", y).put("w", w).put("h", h).put("cfg", cfg);
    }

    static Item fromJson(JSONObject o) throws JSONException {
        Item i = new Item(o.getString("type"));
        i.id = o.optString("id", i.id);
        i.component = o.optString("component");
        i.page = o.getInt("page"); i.x = o.getInt("x"); i.y = o.getInt("y");
        i.w = o.getInt("w"); i.h = o.getInt("h");
        JSONObject cfg = o.optJSONObject("cfg");
        if (cfg != null) i.cfg = cfg;
        return i;
    }
}
