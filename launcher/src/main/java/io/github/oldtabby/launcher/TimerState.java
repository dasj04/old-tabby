package io.github.oldtabby.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** One timer, kept as an end time so it survives the launcher being closed or the tablet restarting. */
final class TimerState {
    private TimerState() {}

    static long total() { return Store.get("timer.total", 5 * 60_000L); }
    static long end() { return Store.get("timer.end", 0L); }
    static boolean running() { return end() > 0; }
    static boolean ringing() { return Store.get("timer.ring", false); }

    static long left() {
        if (running()) return Math.max(0, end() - System.currentTimeMillis());
        return Store.get("timer.left", total());
    }

    static void set(Context c, long ms) {
        reset(c);
        Store.put("timer.total", ms);
        Store.put("timer.left", ms);
    }

    static void start(Context c) {
        long left = left();
        if (left <= 0) left = total();
        Store.put("timer.end", System.currentTimeMillis() + left);
        schedule(c);
    }

    static void pause(Context c) {
        Store.put("timer.left", left());
        Store.put("timer.end", 0L);
        alarms(c).cancel(intent(c));
    }

    static void reset(Context c) {
        alarms(c).cancel(intent(c));
        Store.put("timer.end", 0L);
        Store.put("timer.left", total());
        Store.put("timer.ring", false);
        Notices.cancel(c, Notices.TIMER);
    }

    static void finished() {
        Store.put("timer.end", 0L);
        Store.put("timer.left", total());
        Store.put("timer.ring", true);
    }

    static void schedule(Context c) {
        if (!running()) return;
        AlarmManager am = alarms(c);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.set(AlarmManager.RTC_WAKEUP, end(), intent(c));
        else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end(), intent(c));
        else am.setExact(AlarmManager.RTC_WAKEUP, end(), intent(c));
    }

    private static AlarmManager alarms(Context c) { return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE); }

    private static PendingIntent intent(Context c) {
        return PendingIntent.getBroadcast(c, 1, new Intent(c, Alarms.class).setAction(Alarms.TIMER_DONE),
                PendingIntent.FLAG_UPDATE_CURRENT | Notices.IMMUTABLE);
    }

    static String format(long ms, boolean roundUp) {
        long s = (ms + (roundUp ? 999 : 0)) / 1000;
        String tail = Controls.two((int) (s / 60 % 60)) + ":" + Controls.two((int) (s % 60));
        return s >= 3600 ? s / 3600 + ":" + tail : tail;
    }
}
