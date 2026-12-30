package io.github.oldtabby.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** The saved countdown dates. */
final class Countdowns {
    static final class Entry {
        String name, date;
        Entry(String name, String date) { this.name = name; this.date = date; }
        long days() { return daysBetween(MonthGrid.key(Calendar.getInstance()), date); }
    }

    private Countdowns() {}

    /** Counts calendar days, so daylight saving changes can't shift the answer. */
    static long daysBetween(String from, String to) { return (utc(to) - utc(from)) / 86_400_000L; }

    private static long utc(String key) {
        String[] p = key.split("-");
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
        return c.getTimeInMillis();
    }

    /** Upcoming dates first, soonest at the top; past dates after them, most recent first. */
    static List<Entry> all() {
        List<Entry> out = new ArrayList<>();
        JSONArray a = Store.array("countdowns");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optString("date").matches("\\d{4}-\\d{2}-\\d{2}")) out.add(new Entry(o.optString("name"), o.optString("date")));
        }
        Collections.sort(out, (x, y) -> {
            long dx = x.days(), dy = y.days();
            if (dx < 0 != dy < 0) return dx < 0 ? 1 : -1;
            return Long.compare(Math.abs(dx), Math.abs(dy));
        });
        return out;
    }

    static void save(List<Entry> list) {
        JSONArray a = new JSONArray();
        try {
            for (Entry e : list) a.put(new JSONObject().put("name", e.name).put("date", e.date));
        } catch (JSONException e) { throw new IllegalStateException(e); }
        Store.put("countdowns", a.toString());
    }
}
