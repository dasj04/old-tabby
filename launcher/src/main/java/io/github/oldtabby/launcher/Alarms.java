package io.github.oldtabby.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes up for the timer, for water checks, and after a restart to set both again. */
public final class Alarms extends BroadcastReceiver {
    static final String TIMER_DONE = "io.github.oldtabby.TIMER_DONE", TIMER_STOP = "io.github.oldtabby.TIMER_STOP",
            WATER_CHECK = "io.github.oldtabby.WATER_CHECK", WATER_ADD = "io.github.oldtabby.WATER_ADD";

    @Override public void onReceive(Context c, Intent i) {
        Store.init(c);
        String action = i.getAction() == null ? "" : i.getAction();
        switch (action) {
            case TIMER_DONE:
                if (!TimerState.running()) break;
                TimerState.finished();
                Notices.timer(c);
                break;
            case TIMER_STOP:
                TimerState.reset(c);
                break;
            case WATER_CHECK:
                int had = Water.today(), expected = Water.expectedNow();
                if (Water.remind() && Water.awake() && had < Water.goal() && had < expected) Notices.water(c, had, expected);
                scheduleWater(c);
                break;
            case WATER_ADD:
                Water.add(Water.step());
                Notices.cancel(c, Notices.WATER);
                break;
            default: // restarted, updated, or the clock was changed
                TimerState.schedule(c);
                scheduleWater(c);
        }
        HomeActivity.notifyData();
    }

    /** Sets the next check only. Inexact on purpose, so Android can group it with other wake-ups. */
    static void scheduleWater(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 2, new Intent(c, Alarms.class).setAction(WATER_CHECK),
                PendingIntent.FLAG_UPDATE_CURRENT | Notices.IMMUTABLE);
        am.cancel(p);
        if (Water.remind() && Store.get("water.placed", false)) {
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + Water.every() * 60_000L, p);
        }
    }
}
