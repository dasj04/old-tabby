package io.github.oldtabby.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Two low-priority worker threads for the whole app, plus a way back to the main thread. */
final class Bg {
    interface Result<T> { void got(T value); }

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> new Thread(() -> {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, "tabby-bg"));

    private Bg() {}

    static void run(Runnable r) { POOL.execute(r); }
    static void ui(Runnable r) { MAIN.post(r); }
}
