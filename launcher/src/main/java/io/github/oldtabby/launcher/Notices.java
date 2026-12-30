package io.github.oldtabby.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/** The two notifications this app can post. Sounds are whatever the tablet already uses. */
final class Notices {
    static final int TIMER = 1, WATER = 2;
    static final int IMMUTABLE = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;

    private Notices() {}

    static void timer(Context c) {
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes audio = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        Notification.Builder b = builder(c, "timer", "Timer", NotificationManager.IMPORTANCE_HIGH, sound, audio)
                .setSmallIcon(R.drawable.ic_timer).setContentTitle("Time’s up")
                .setContentText(TimerState.format(TimerState.total(), true) + " timer finished")
                .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true)
                .setContentIntent(broadcast(c, Alarms.TIMER_STOP, 3)).setDeleteIntent(broadcast(c, Alarms.TIMER_STOP, 3))
                .addAction(R.drawable.ic_x, "Stop", broadcast(c, Alarms.TIMER_STOP, 3));
        Notification n = b.build();
        n.flags |= Notification.FLAG_INSISTENT;
        manager(c).notify(TIMER, n);
    }

    static void water(Context c, int had, int expected) {
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes audio = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build();
        Notification.Builder b = builder(c, "water", "Water reminders", NotificationManager.IMPORTANCE_HIGH, sound, audio)
                .setSmallIcon(R.drawable.ic_droplet).setContentTitle("Time for some water")
                .setContentText(Water.amount(had) + " ml so far. Aim for " + Water.amount(Math.max(50, expected / 50 * 50)) + " by now.")
                .setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 4, new Intent(c, HomeActivity.class), IMMUTABLE))
                .addAction(R.drawable.ic_plus, "Add " + Water.step() + " ml", broadcast(c, Alarms.WATER_ADD, 5));
        manager(c).notify(WATER, b.build());
    }

    static void cancel(Context c, int id) { manager(c).cancel(id); }

    @SuppressWarnings("deprecation")
    private static Notification.Builder builder(Context c, String id, String name, int importance, Uri sound, AudioAttributes audio) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(id, name, importance);
            ch.setSound(sound, audio);
            ch.enableVibration(true);
            manager(c).createNotificationChannel(ch);
            b = new Notification.Builder(c, id);
        } else {
            b = new Notification.Builder(c).setSound(sound, audio).setPriority(Notification.PRIORITY_HIGH)
                    .setDefaults(Notification.DEFAULT_VIBRATE);
        }
        return b.setColor(Ui.AMBER).setVisibility(Notification.VISIBILITY_PUBLIC);
    }

    private static PendingIntent broadcast(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, Alarms.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE);
    }

    private static NotificationManager manager(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }
}
