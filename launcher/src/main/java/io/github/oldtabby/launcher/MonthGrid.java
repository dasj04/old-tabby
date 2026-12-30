package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A month of days. The calendar widget shows it and the countdown date picker reuses it. */
@SuppressLint("ViewConstructor")
final class MonthGrid extends View {
    interface OnPick { void picked(int year, int month, int day); }

    private final Paint num = Ui.digits(Ui.text), head = Ui.paint(Ui.strong), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Calendar shown = Calendar.getInstance();
    private int ink = Ui.WHITE;
    private String chosen = "";
    private Set<String> marks = new HashSet<>();
    OnPick onPick;

    MonthGrid(Context c) { super(c); shown.set(Calendar.DAY_OF_MONTH, 1); }

    static String key(int y, int m, int d) { return y + "-" + Controls.two(m + 1) + "-" + Controls.two(d); }
    static String key(Calendar c) { return key(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)); }

    void setInk(int ink) { this.ink = ink; invalidate(); }
    void setChosen(String key) { chosen = key; invalidate(); }
    void setMarks(Set<String> m) { marks = m; invalidate(); }

    void move(int months) { shown.add(Calendar.MONTH, months); invalidate(); }

    void show(Calendar c) {
        shown.set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), 1);
        invalidate();
    }

    String title() {
        return new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMyyyy"),
                Locale.getDefault()).format(shown.getTime());
    }

    private int offset() { return Ui.mod(shown.get(Calendar.DAY_OF_WEEK) - shown.getFirstDayOfWeek(), 7); }
    private int days() { return shown.getActualMaximum(Calendar.DAY_OF_MONTH); }
    private float headH() { return getHeight() / 7.4f * 1.0f; }

    @Override protected void onDraw(Canvas c) {
        int first = shown.getFirstDayOfWeek(), off = offset(), days = days();
        int rows = (off + days + 6) / 7;
        float cw = getWidth() / 7f, hh = headH(), ch = (getHeight() - hh) / rows;
        float size = Math.min(Ui.dpf(17), Math.min(cw, ch) * .56f);
        head.setTextSize(size * .82f);
        head.setColor(Ui.alpha(ink, .62f));
        String[] names = new DateFormatSymbols().getShortWeekdays();
        for (int i = 0; i < 7; i++) {
            String n = names[(first - 1 + i) % 7 + 1];
            c.drawText(n.isEmpty() ? "" : n.substring(0, 1).toUpperCase(Locale.getDefault()), cw * (i + .5f), hh * .6f, head);
        }
        String today = key(Calendar.getInstance());
        int y = shown.get(Calendar.YEAR), m = shown.get(Calendar.MONTH);
        num.setTextSize(size);
        for (int d = 1; d <= days; d++) {
            int cell = off + d - 1;
            float cx = cw * (cell % 7 + .5f), cy = hh + ch * (cell / 7 + .5f), rad = Math.min(cw, ch) * .47f;
            String k = key(y, m, d);
            boolean isToday = k.equals(today), isChosen = k.equals(chosen);
            // In the date picker only the picked day is filled, so today never looks already chosen.
            boolean lit = isChosen || isToday && onPick == null;
            if (lit) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(Ui.AMBER);
                c.drawCircle(cx, cy, rad, fill);
            } else if (isToday) {
                fill.setStyle(Paint.Style.STROKE);
                fill.setStrokeWidth(Ui.dpf(1.5f));
                fill.setColor(Ui.AMBER);
                c.drawCircle(cx, cy, rad - 1, fill);
            }

            boolean weekend = (first - 1 + cell % 7) % 7 == 0 || (first - 1 + cell % 7) % 7 == 6;
            num.setTypeface(lit ? Ui.strong : Ui.text);
            num.setColor(lit ? Ui.DARK_INK : Ui.alpha(ink, weekend ? .66f : 1));
            c.drawText(Integer.toString(d), cx, cy + size * .36f, num);
            if (marks.contains(k)) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(lit ? Ui.DARK_INK : Ui.AMBER);
                c.drawCircle(cx, cy + Math.min(rad * .8f, size * .78f), Ui.dpf(2), fill);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (onPick == null) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int off = offset(), rows = (off + days() + 6) / 7;
            float hh = headH();
            int row = (int) ((e.getY() - hh) / ((getHeight() - hh) / rows)), col = (int) (e.getX() / (getWidth() / 7f));
            int d = row * 7 + col - off + 1;
            if (e.getY() > hh && d >= 1 && d <= days()) {
                chosen = key(shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), d);
                invalidate();
                onPick.picked(shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), d);
            }
        }
        return true;
    }
}
