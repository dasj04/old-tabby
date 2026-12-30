package io.github.oldtabby.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;

/** Current temperature from Open-Meteo, which needs no account or key. */
final class Weather {
    static final class Now { double celsius; int code; boolean day; long at; }
    static final class Place { String name, region; double lat, lon; }

    private static final long FRESH = 30 * 60_000L, USABLE = 3 * 3600_000L, RETRY = 3 * 60_000L;
    private static final int MAX_REPLY = 256 * 1024;
    private static final Set<String> BUSY = new HashSet<>();
    private static final Map<String, Long> TRIED = new HashMap<>();

    private Weather() {}

    private static String key(double lat, double lon) { return String.format(Locale.US, "wx:%.2f,%.2f", lat, lon); }

    /** The last reading if it is recent enough to be honest about, otherwise null. */
    static Now cached(double lat, double lon) {
        JSONObject o = Store.object(key(lat, lon));
        if (!o.has("c")) return null;
        Now n = new Now();
        n.celsius = o.optDouble("c"); n.code = o.optInt("code"); n.day = o.optBoolean("day", true); n.at = o.optLong("at");
        long age = System.currentTimeMillis() - n.at;
        return age < 0 || age > USABLE ? null : n;
    }

    static void refresh(Context c, double lat, double lon, Runnable changed) {
        String key = key(lat, lon);
        long now = System.currentTimeMillis();
        Now have = cached(lat, lon);
        Long tried = TRIED.get(key);
        if (have != null && now - have.at < FRESH || BUSY.contains(key) || tried != null && Math.abs(now - tried) < RETRY) return;
        BUSY.add(key);
        TRIED.put(key, now);
        Context app = c.getApplicationContext();
        Bg.run(() -> {
            String save = null;
            try {
                JSONObject cur = new JSONObject(get(app, String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code,is_day",
                        lat, lon))).getJSONObject("current");
                save = new JSONObject().put("c", cur.getDouble("temperature_2m")).put("code", cur.getInt("weather_code"))
                        .put("day", cur.optInt("is_day", 1) == 1).put("at", System.currentTimeMillis()).toString();
            } catch (IOException | JSONException e) {
                android.util.Log.w("OldTabby", "Weather: " + e);
            }
            final String result = save;
            Bg.ui(() -> {
                BUSY.remove(key);
                if (result != null) { Store.put(key, result); changed.run(); }
            });
        });
    }

    /** Looks up places by name. Calls back with null when the search itself failed. */
    static void search(Context c, String name, Bg.Result<List<Place>> result) {
        Context app = c.getApplicationContext();
        Bg.run(() -> {
            List<Place> out = null;
            try {
                JSONArray a = new JSONObject(get(app, "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json&language="
                        + Locale.getDefault().getLanguage() + "&name=" + URLEncoder.encode(name, "UTF-8"))).optJSONArray("results");
                out = new ArrayList<>();
                for (int i = 0; a != null && i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    Place p = new Place();
                    p.name = o.getString("name");
                    String admin = o.optString("admin1"), country = o.optString("country");
                    p.region = admin.isEmpty() ? country : country.isEmpty() ? admin : admin + ", " + country;
                    p.lat = o.getDouble("latitude"); p.lon = o.getDouble("longitude");
                    out.add(p);
                }
            } catch (IOException | JSONException e) {
                android.util.Log.w("OldTabby", "Place search: " + e);
            }
            final List<Place> found = out;
            Bg.ui(() -> result.got(found));
        });
    }

    private static String get(Context c, String url) throws IOException {
        HttpsURLConnection h = (HttpsURLConnection) new URL(url).openConnection();
        h.setSSLSocketFactory(Tls.factory(c));
        h.setConnectTimeout(12_000);
        h.setReadTimeout(12_000);
        try {
            if (h.getResponseCode() != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + h.getResponseCode());
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_REPLY) throw new IOException("Reply too large");
                }
                return out.toString("UTF-8");
            }
        } finally {
            h.disconnect();
        }
    }

    /** WMO weather codes, as used by Open-Meteo. */
    static int icon(Now n) {
        int c = n.code;
        if (c == 0) return n.day ? R.drawable.ic_w_sun : R.drawable.ic_w_moon;
        if (c <= 2) return n.day ? R.drawable.ic_w_cloud_sun : R.drawable.ic_w_cloud_moon;
        if (c == 3) return R.drawable.ic_w_cloud;
        if (c <= 48) return R.drawable.ic_w_fog;
        if (c <= 57) return R.drawable.ic_w_drizzle;
        if (c <= 67 || c >= 80 && c <= 82) return R.drawable.ic_w_rain;
        if (c <= 77 || c == 85 || c == 86) return R.drawable.ic_w_snow;
        return R.drawable.ic_w_storm;
    }
}
