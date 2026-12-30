package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;

import org.json.JSONArray;

@SuppressLint("ViewConstructor")
final class StopwatchWidget extends WidgetView {
    private final IconButton main, second;
    private final Paint digits = Ui.digits(Ui.display), lap = Ui.digits(Ui.strong), tag = Ui.paint(Ui.text);
    /** Lap marks as total elapsed time, oldest first. */
    private JSONArray laps = new JSONArray();

    StopwatchWidget(HomeActivity home, Item item) {
        super(home, item);
        main = new IconButton(home, R.drawable.ic_play, "Start", IconButton.SOLID, this::toggle);
        second = new IconButton(home, R.drawable.ic_reset, "Reset", IconButton.CHIP, this::lapOrReset);
        addView(main);
        addView(second);
    }

    private static boolean running() {
        // The base counts from boot, so after a restart it no longer means anything.
        return Store.get("sw.base", 0L) > 0 && Store.get("sw.base", 0L) <= SystemClock.elapsedRealtime();
    }

    private static long elapsed() {
        return Store.get("sw.acc", 0L) + (running() ? SystemClock.elapsedRealtime() - Store.get("sw.base", 0L) : 0);
    }

    private void toggle() {
        if (running()) {
            Store.put("sw.acc", elapsed());
            Store.put("sw.base", 0L);
        } else {
            Store.put("sw.base", SystemClock.elapsedRealtime());
        }
        home.dataChanged();
        home.retick();
    }

    private void lapOrReset() {
        if (running()) {
            JSONArray a = Store.array("sw.laps");
            a.put(elapsed());
            Store.put("sw.laps", a.toString());
        } else {
            Store.put("sw.acc", 0L);
            Store.put("sw.base", 0L);
            Store.put("sw.laps", "[]");
        }
        home.dataChanged();
    }

    @Override void bind() {
        laps = Store.array("sw.laps");
        boolean on = running();
        main.setInk(ink, on ? Ui.ROSE : Ui.AMBER);
        second.setInk(ink, ink);
        main.setIcon(on ? R.drawable.ic_pause : R.drawable.ic_play, on ? "Stop" : "Start");
        second.setIcon(on ? R.drawable.ic_flag : R.drawable.ic_reset, on ? "Lap" : "Reset");
        invalidate();
    }

    @Override long tickEvery() { return running() ? 50 : 0; }
    @Override void tick() { if (running()) invalidate(); }

    @Override void arrange(int w, int h) {
        float b = Math.min(Ui.dpf(52), h * .26f), p = Ui.dpf(16), gap = Ui.dpf(18);
        place(second, w / 2f - gap / 2 - b, h - p - b, b, b);
        place(main, w / 2f + gap / 2, h - p - b, b, b);
    }

    static String format(long ms) {
        return TimerState.format(ms, false) + "." + Controls.two((int) (ms / 10 % 100));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), bottom = main.getTop() - Ui.dpf(10), p = Ui.dpf(20);
        String s = format(elapsed());
        // Measure a fixed-width sample so the size stays still while the numbers run.
        String sample = s.replaceAll("\\d", "0");
        float size = Ui.fit(digits, sample, w - 2 * p, h * .26f);
        digits.setTextSize(size);
        digits.setColor(ink);
        float row = Ui.dpf(25);
        int fit = (int) ((bottom - size * .73f - Ui.dpf(38)) / row), show = Math.max(0, Math.min(fit, laps.length()));
        float block = size * .73f + (show > 0 ? show * row + Ui.dpf(10) : 0), y = Ui.dpf(12) + (bottom - Ui.dpf(12) - block) / 2 + size * .73f;
        c.drawText(s, w / 2, y, digits);
        y += Ui.dpf(10);
        lap.setTextSize(Ui.dpf(15));
        tag.setTextSize(Ui.dpf(14));
        for (int i = 0; i < show; i++) {
            int n = laps.length() - 1 - i;
            long split = laps.optLong(n) - (n > 0 ? laps.optLong(n - 1) : 0);
            float ty = y + row * (i + 1) - Ui.dpf(6);
            tag.setTextAlign(Paint.Align.LEFT);
            tag.setColor(inkA(.7f));
            c.drawText("Lap " + (n + 1), p, ty, tag);
            lap.setTextAlign(Paint.Align.RIGHT);
            lap.setColor(inkA(.95f));
            c.drawText(format(split), w - p, ty, lap);
        }
    }
}
