package io.github.oldtabby.launcher;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Iterator;

/** The water log and the rule for when a reminder is fair. Amounts are in millilitres. */
final class Water {
    private Water() {}

    static int goal() { return Store.get("water.goal", 2000); }
    static int step() { return Store.get("water.step", 250); }
    static boolean remind() { return Store.get("water.remind", true); }
    static int every() { return Store.get("water.every", 60); }
    static int from() { return Store.get("water.from", 8); }
    static int until() { return Store.get("water.until", 22); }

    /** Each day has its own entry, so a new day simply starts at zero. */
    static int on(Calendar day) { return Store.object("water.log").optInt(MonthGrid.key(day)); }
    static int today() { return on(Calendar.getInstance()); }

    static void add(int ml) {
        try {
            JSONObject log = Store.object("water.log");
            String key = MonthGrid.key(Calendar.getInstance());
            log.put(key, Math.max(0, Math.min(20_000, log.optInt(key) + ml)));
            Calendar old = Calendar.getInstance();
            old.add(Calendar.YEAR, -2);
            String cut = MonthGrid.key(old);
            for (Iterator<String> i = log.keys(); i.hasNext(); ) if (i.next().compareTo(cut) < 0) i.remove();
            Store.put("water.log", log.toString());
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** How much you would have had by now if you spread the goal evenly over your day. */
    static int expected(int goal, int minuteOfDay, int fromHour, int untilHour) {
        int a = fromHour * 60, b = untilHour * 60;
        if (b <= a || minuteOfDay <= a) return 0;
        return (int) ((long) goal * (Math.min(minuteOfDay, b) - a) / (b - a));
    }

    static int expectedNow() {
        Calendar c = Calendar.getInstance();
        return expected(goal(), c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), from(), until());
    }

    static boolean awake() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= from() && h < until();
    }

    static String amount(int ml) { return String.format("%,d", ml); }
}
