package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** The pane fills with water as you drink. */
@SuppressLint("ViewConstructor")
final class WaterWidget extends WidgetView {
    private final IconButton plus, minus;
    private final Paint big = Ui.digits(Ui.display), small = Ui.paint(Ui.strong), water = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path(), pane = new Path();
    private float level = -1;
    private android.animation.ValueAnimator rise;

    WaterWidget(HomeActivity home, Item item) {
        super(home, item);
        minus = new IconButton(home, R.drawable.ic_minus, "Remove a glass", IconButton.CHIP, () -> change(-1));
        plus = new IconButton(home, R.drawable.ic_plus, "Add a glass", IconButton.SOLID, () -> change(1));
        addView(minus);
        addView(plus);
    }

    private void change(int sign) {
        Water.add(sign * Water.step());
        if (Water.today() >= Water.expectedNow()) Notices.cancel(home, Notices.WATER);
        home.dataChanged();
    }

    @Override void bind() {
        plus.setInk(ink, Ui.AQUA);
        minus.setInk(ink, ink);
        plus.setContentDescription("Add " + Water.step() + " ml");
        minus.setContentDescription("Remove " + Water.step() + " ml");
        float to = Math.min(1, Water.today() / (float) Water.goal());
        if (rise != null) rise.cancel();
        if (level < 0) { level = to; invalidate(); return; }
        if (level == to) { invalidate(); return; }
        rise = android.animation.ValueAnimator.ofFloat(level, to).setDuration(600);
        rise.setInterpolator(Ui.EASE);
        rise.addUpdateListener(a -> { level = (float) a.getAnimatedValue(); invalidate(); });
        rise.start();
    }

    @Override void tick() { bind(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        pane.reset();
        pane.addRoundRect(new RectF(0, 0, w, h), Ui.dpf(Ui.PANEL_RADIUS), Ui.dpf(Ui.PANEL_RADIUS), Path.Direction.CW);
        water.setShader(new LinearGradient(0, 0, 0, h, 0xB35CC8FF, 0xB32B7FE0, Shader.TileMode.CLAMP));
    }

    @Override void arrange(int w, int h) {
        float b = Math.min(Ui.dpf(52), h * .27f), p = Ui.dpf(14);
        if (w > h * 1.5f) {
            place(plus, w - p - b, (h - b) / 2, b, b);
            place(minus, w - p * 1.7f - 2 * b, (h - b) / 2, b, b);
        } else {
            float gap = Math.min(Ui.dpf(26), w * .12f);
            place(minus, (w - gap) / 2 - b, h - p - b, b, b);
            place(plus, (w + gap) / 2, h - p - b, b, b);
        }
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (level > 0) {
            // Clipping to a curve is slow on this GPU, so the path itself is the overlap of both shapes.
            float y = h * (1 - level * .94f), a = Math.min(Ui.dpf(5), h * level * .2f);
            wave.reset();
            wave.moveTo(0, y);
            wave.cubicTo(w * .18f, y - 2 * a, w * .32f, y - 2 * a, w * .5f, y);
            wave.cubicTo(w * .68f, y + 2 * a, w * .82f, y + 2 * a, w, y);
            wave.lineTo(w, h);
            wave.lineTo(0, h);
            wave.close();
            wave.op(pane, Path.Op.INTERSECT);
            c.drawPath(wave, water);
        }
        boolean wide = w > h * 1.5f;
        float textW = wide ? minus.getLeft() - Ui.dpf(26) : w - Ui.dpf(28);
        float cx = wide ? Ui.dpf(20) + textW / 2 : w / 2, room = wide ? h : minus.getTop();
        String n = Water.amount(Water.today());
        String of = "of " + Water.amount(Water.goal()) + " ml";
        big.setTextSize(Ui.fit(big, n, textW * .86f, Math.min(Ui.dpf(64), room * .36f)));
        big.setColor(ink);
        small.setTextSize(Ui.fit(small, of, textW, Ui.dpf(15)));
        small.setColor(inkA(.88f));
        float cap = big.getTextSize() * .73f, block = cap + Ui.dpf(26), y = (room - block) / 2 + cap;
        c.drawText(n, cx, y, big);
        c.drawText(of, cx, y + Ui.dpf(24), small);
    }

    @Override void tapped(float x, float y) { history(); }

    @Override void options(Sheet s) {
        s.slider("Daily goal", 500, 5000, 100, Water.goal(), v -> Water.amount(v) + " ml", v -> put("water.goal", v));
        s.slider("Each tap", 50, 1000, 50, Water.step(), v -> v + " ml", v -> put("water.step", v));
        s.toggle("Remind me", "Only when you're behind for the time of day", Water.remind(), v -> {
            Store.put("water.remind", v);
            Alarms.scheduleWater(home);
            if (v) home.askToNotify();
        });
        int[] gaps = {30, 60, 90, 120};
        int sel = 1;
        for (int i = 0; i < gaps.length; i++) if (gaps[i] == Water.every()) sel = i;
        s.segmented("Check every", new String[]{"30 min", "1 hour", "1½ h", "2 hours"}, sel, v -> put("water.every", gaps[v]));
        s.slider("Day starts", 4, 12, 1, Water.from(), WaterWidget::hour, v -> put("water.from", v));
        s.slider("Day ends", 16, 24, 1, Water.until(), WaterWidget::hour, v -> put("water.until", v));
        s.row(R.drawable.ic_droplet, "See your log", null, this::history);
    }

    private void put(String key, int v) {
        Store.put(key, v);
        Alarms.scheduleWater(home);
        home.dataChanged();
    }

    private static String hour(int h) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, h % 24);
        c.set(Calendar.MINUTE, 0);
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(c.getTime());
    }

    private void history() {
        Sheet s = new Sheet(home, "Water log");
        s.add(new Week(), Ui.dp(210), 12);
        s.caption("Last 30 days");
        Calendar d = Calendar.getInstance();
        int shown = 0;
        for (int i = 0; i < 30; i++, d.add(Calendar.DAY_OF_MONTH, -1)) {
            int ml = Water.on(d);
            if (ml == 0) continue;
            shown++;
            s.row(0, i == 0 ? "Today" : DateFormat.getDateInstance(DateFormat.MEDIUM).format(d.getTime()),
                    Water.amount(ml) + " ml" + (ml >= Water.goal() ? "  ·  goal reached" : ""), null);
        }
        if (shown == 0) s.note("Nothing logged yet. Use + on the widget after each glass.");
        s.show(item.x + item.w / 2f < PageView.COLS / 2f);
    }

    /** Seven bars against the goal line. */
    private final class Week extends View {
        private final Paint p = Ui.paint(Ui.strong);
        private final RectF r = new RectF();

        Week() { super(home); }

        @Override protected void onDraw(Canvas c) {
            Calendar d = Calendar.getInstance();
            d.add(Calendar.DAY_OF_MONTH, -6);
            int goal = Water.goal(), max = goal;
            int[] ml = new int[7];
            String[] name = new String[7];
            for (int i = 0; i < 7; i++, d.add(Calendar.DAY_OF_MONTH, 1)) {
                ml[i] = Water.on(d);
                max = Math.max(max, ml[i]);
                name[i] = new SimpleDateFormat("EEE", Locale.getDefault()).format(d.getTime());
            }
            float w = getWidth(), base = getHeight() - Ui.dpf(24), top = Ui.dpf(26), cell = w / 7, bar = Math.min(cell * .56f, Ui.dpf(30));
            for (int i = 0; i < 7; i++) {
                float x = cell * (i + .5f), y = base - (base - top) * ml[i] / max;
                r.set(x - bar / 2, top, x + bar / 2, base);
                p.setColor(Ui.alpha(Ui.WHITE, .09f));
                c.drawRoundRect(r, Ui.dpf(8), Ui.dpf(8), p);
                if (ml[i] > 0) {
                    r.top = Math.min(y, base - Ui.dpf(8));
                    p.setColor(Ui.AQUA);
                    c.drawRoundRect(r, Ui.dpf(8), Ui.dpf(8), p);
                }
                p.setTextSize(Ui.dpf(13));
                p.setColor(Ui.alpha(Ui.WHITE, i == 6 ? 1 : .7f));
                c.drawText(name[i], x, getHeight() - Ui.dpf(5), p);
            }
            float g = base - (base - top) * goal / max;
            p.setColor(Ui.alpha(Ui.WHITE, .55f));
            c.drawRect(0, g, w, g + Math.max(1, Ui.dpf(1)), p);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(Ui.alpha(Ui.WHITE, .85f));
            c.drawText("Goal " + Water.amount(goal) + " ml", w, Ui.dpf(14), p);
            p.setTextAlign(Paint.Align.CENTER);
        }
    }
}
