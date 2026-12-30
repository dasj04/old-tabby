package io.github.oldtabby.companion;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;

/**
 * An activity with nothing to see. Android lets music start with sound when the app asking for it has
 * an activity on screen, so this opens, sends the play command and closes, all within one frame.
 */
public final class ResumeActivity extends Activity {
    private static Runnable waiting;

    static void run(Context c, Handler main, Runnable command) {
        waiting = command;
        try {
            c.startActivity(new Intent(c, ResumeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
        } catch (RuntimeException refused) { /* sent just below instead */ }
        // If Android does not open it, playing is still better than ignoring the tap.
        main.postDelayed(() -> { if (waiting == command) send(); }, 1500);
    }

    private static void send() {
        Runnable r = waiting;
        waiting = null;
        if (r != null) r.run();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        send();
        finish();
    }
}
