package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@SuppressLint("ViewConstructor")
final class CalendarWidget extends WidgetView {
    private final MonthGrid grid;
    private final IconButton prev, next;
    private final Paint title = Ui.paint(Ui.display), day = Ui.digits(Ui.display), small = Ui.paint(Ui.strong);
    private String today = "";
    private boolean compact;

    CalendarWidget(HomeActivity home, Item item) {
        super(home, item);
        grid = new MonthGrid(home);
        prev = new IconButton(home, R.drawable.ic_chevron_left, "Previous month", IconButton.PLAIN, () -> move(-1));
        next = new IconButton(home, R.drawable.ic_chevron_right, "Next month", IconButton.PLAIN, () -> move(1));
        addView(grid);
        addView(prev);
        addView(next);
        title.setTextAlign(Paint.Align.LEFT);
    }

    private void move(int months) { grid.move(months); invalidate(); }

    @Override void bind() {
        grid.setInk(ink);
        prev.setInk(ink, ink);
        next.setInk(ink, ink);
        Set<String> marks = new HashSet<>();
        for (Countdowns.Entry e : Countdowns.all()) marks.add(e.date);
        grid.setMarks(marks);
    }

    @Override void tick() {
        String now = MonthGrid.key(Calendar.getInstance());
        if (!now.equals(today)) {
            today = now;
            grid.show(Calendar.getInstance());
            invalidate();
        }
    }

    @Override void arrange(int w, int h) {
        compact = w < Ui.dp(250) || h < Ui.dp(230);
        int v = compact ? GONE : VISIBLE;
        grid.setVisibility(v);
        prev.setVisibility(v);
        next.setVisibility(v);
        if (compact) return;
        float p = Ui.dpf(14), b = Ui.dpf(40);
        place(next, w - p - b + Ui.dpf(4), Ui.dpf(10), b, b);
        place(prev, w - p - 2 * b, Ui.dpf(10), b, b);
        place(grid, p, Ui.dpf(50), w - 2 * p, h - Ui.dpf(50) - Ui.dpf(12));
    }

    /** Tapping the month name goes back to today. */
    @Override void tapped(float x, float y) {
        if (compact || y > Ui.dp(50)) return;
        grid.show(Calendar.getInstance());
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (!compact) {
            title.setColor(ink);
            String s = grid.title();
            title.setTextSize(Ui.fit(title, s, w - Ui.dpf(130), Ui.dpf(20)));
            c.drawText(s, Ui.dpf(24), Ui.dpf(37), title);
            return;
        }
        Calendar now = Calendar.getInstance();
        String week = new SimpleDateFormat("EEEE", Locale.getDefault()).format(now.getTime());
        String month = new SimpleDateFormat("MMMM", Locale.getDefault()).format(now.getTime());
        float big = Math.min(h * .56f, w * .6f), line = Math.min(Ui.dpf(19), h * .12f);
        float block = big * .73f + 2 * line + Ui.dpf(20), y = (h - block) / 2 + line * .8f;
        small.setTextSize(Ui.fit(small, week, w - Ui.dpf(24), line));
        small.setColor(accent());
        c.drawText(week, w / 2f, y, small);
        day.setTextSize(big);
        day.setColor(ink);
        y += Ui.dpf(11) + big * .73f;
        c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)), w / 2f, y, day);
        small.setTextSize(Ui.fit(small, month, w - Ui.dpf(24), line));
        small.setColor(inkA(.85f));
        c.drawText(month, w / 2f, y + Ui.dpf(9) + line, small);
    }
}
