package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

@SuppressLint("ViewConstructor")
final class TimerWidget extends WidgetView {
    private final IconButton main, reset;
    private final Paint digits = Ui.digits(Ui.display), hint = Ui.paint(Ui.strong), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float cx, cy, rad;

    TimerWidget(HomeActivity home, Item item) {
        super(home, item);
        main = new IconButton(home, R.drawable.ic_play, "Start timer", IconButton.SOLID, this::toggle);
        reset = new IconButton(home, R.drawable.ic_reset, "Reset timer", IconButton.CHIP, () -> { TimerState.reset(home); bind(); home.retick(); });
        addView(main);
        addView(reset);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
    }

    private void toggle() {
        if (TimerState.ringing()) TimerState.reset(home);
        else if (TimerState.running()) TimerState.pause(home);
        else TimerState.start(home);
        bind();
        home.retick();
    }

    @Override void bind() {
        boolean ringing = TimerState.ringing();
        main.setInk(ink, Ui.AMBER);
        reset.setInk(ink, ink);
        main.setIcon(ringing ? R.drawable.ic_x : TimerState.running() ? R.drawable.ic_pause : R.drawable.ic_play,
                ringing ? "Stop alarm" : TimerState.running() ? "Pause timer" : "Start timer");
        invalidate();
    }

    @Override long tickEvery() { return TimerState.running() ? 250 : 0; }

    @Override void tick() {
        if (TimerState.running()) invalidate();
    }

    @Override void arrange(int w, int h) {
        float b = Math.min(Ui.dpf(52), h * .24f), p = Ui.dpf(14);
        // Buttons sit in the lower corners, tucked beside the ring.
        place(reset, p, h - p - b, b, b);
        place(main, w - p - b, h - p - b, b, b);
        rad = Math.min(w / 2f - Ui.dpf(20), h / 2f - Ui.dpf(18));
        cx = w / 2f;
        cy = h / 2f;
        double corner = Math.hypot(cx - p - b / 2, cy - p - b / 2);
        rad = (float) Math.min(rad, (corner - b / 2 - Ui.dpf(6)) / 1.045f);
        if (rad < h * .3f) { rad = h * .3f; cy = rad + Ui.dpf(14); }
    }

    @Override protected void onDraw(Canvas c) {
        boolean ringing = TimerState.ringing(), running = TimerState.running();
        long left = TimerState.left(), total = Math.max(1, TimerState.total());
        float stroke = Math.max(Ui.dpf(6), rad * .085f);
        ring.setStrokeWidth(stroke);
        ring.setColor(inkA(.16f));
        c.drawCircle(cx, cy, rad, ring);
        float part = ringing ? 1 : Math.min(1, left / (float) total);
        if (part > 0) {
            ring.setColor(ringing ? Ui.ROSE : Ui.AMBER);
            r.set(cx - rad, cy - rad, cx + rad, cy + rad);
            if (part >= .999f) c.drawCircle(cx, cy, rad, ring); else c.drawArc(r, -90, 360 * part, false, ring);
        }
        String s = ringing ? "Time’s up" : TimerState.format(left, true);
        digits.setTextSize(Ui.fit(digits, s, rad * 1.42f, rad * .62f));
        digits.setColor(ink);
        c.drawText(s, cx, cy + digits.getTextSize() * .3f, digits);
        if (rad > Ui.dp(60)) {
            hint.setTextSize(Ui.dpf(13));
            hint.setColor(inkA(.7f));
            c.drawText(ringing ? "Tap to stop" : running ? "Running" : left < total ? "Paused" : "Tap to set", cx, cy + digits.getTextSize() * .3f + Ui.dpf(24), hint);
        }
    }

    @Override void tapped(float x, float y) {
        if (TimerState.ringing()) toggle(); else if (!TimerState.running()) choose();
    }

    @Override void options(Sheet s) {
        s.caption("Length");
        s.row(R.drawable.ic_timer, TimerState.format(TimerState.total(), true), "Tap to change", this::choose);
    }

    private void choose() {
        Sheet s = new Sheet(home, "Set timer");
        int t = (int) (TimerState.total() / 1000);
        LinearLayout wheels = new LinearLayout(home);
        Controls.Wheel h = new Controls.Wheel(home, 24, t / 3600, "hours"), m = new Controls.Wheel(home, 60, t / 60 % 60, "min"),
                sec = new Controls.Wheel(home, 60, t % 60, "sec");
        for (Controls.Wheel w : new Controls.Wheel[]{h, m, sec}) wheels.addView(w, new LinearLayout.LayoutParams(0, -1, 1));
        s.add(wheels, Ui.dp(200), 12);
        LinearLayout quick = new LinearLayout(home);
        int[] minutes = {1, 5, 10, 15, 30};
        for (int min : minutes) {
            TextView b = Ui.label(home, min + " min", 14, Ui.strong, Ui.WHITE);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Controls.chip(20, .13f));
            b.setOnClickListener(v -> { h.setValue(0); m.setValue(min); sec.setValue(0); });
            Ui.springy(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(40), 1);
            lp.leftMargin = lp.rightMargin = Ui.dp(3);
            quick.addView(b, lp);
        }
        s.add(quick, -2, 14);
        Bg.Result<Boolean> save = start -> {
            long ms = (h.value() * 3600L + m.value() * 60L + sec.value()) * 1000;
            if (ms == 0) { home.toast("Choose a length first"); return; }
            TimerState.set(home, ms);
            if (start) TimerState.start(home);
            home.dataChanged();
            home.closeOverlay();
        };
        s.button("Start", true, () -> save.got(true));
        s.button("Save for later", false, () -> save.got(false));
        s.show(item.x + item.w / 2f < PageView.COLS / 2f);
    }
}
