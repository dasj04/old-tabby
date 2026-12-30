package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.List;

/** The nearest date large, the others listed under it. */
@SuppressLint("ViewConstructor")
final class CountdownWidget extends WidgetView {
    private final IconButton add;
    private final Paint big = Ui.digits(Ui.display), side = Ui.digits(Ui.strong);
    private final TextPaint text = new TextPaint(Ui.paint(Ui.strong));
    private List<Countdowns.Entry> list = Countdowns.all();

    CountdownWidget(HomeActivity home, Item item) {
        super(home, item);
        add = new IconButton(home, R.drawable.ic_plus, "Add a countdown", IconButton.CHIP, () -> edit(null));
        addView(add);
    }

    @Override void bind() { list = Countdowns.all(); add.setInk(ink, ink); invalidate(); }
    @Override void tick() { list = Countdowns.all(); invalidate(); }

    @Override void arrange(int w, int h) {
        float b = Ui.dpf(38);
        place(add, w - b - Ui.dpf(12), Ui.dpf(12), b, b);
    }

    private static String words(long d) {
        return d == 0 ? "Today" : d == 1 ? "day left" : d > 1 ? "days left" : d == -1 ? "day ago" : "days ago";
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), p = Ui.dpf(20);
        text.setTextAlign(Paint.Align.LEFT);
        if (list.isEmpty()) {
            text.setTextSize(Ui.dpf(17));
            text.setColor(ink);
            c.drawText("Countdown", p, Ui.dpf(37), text);
            text.setTextSize(Ui.dpf(14));
            text.setColor(inkA(.75f));
            c.drawText(clip("Tap + to add a date", w - 2 * p), p, h / 2 + Ui.dpf(14), text);
            return;
        }
        float row = Ui.dpf(30);
        int others = Math.max(0, Math.min(list.size() - 1, (int) ((h - Ui.dpf(150)) / row)));
        float heroH = h - others * row - (others > 0 ? Ui.dpf(14) : 0);
        Countdowns.Entry e = list.get(0);
        long d = e.days();
        text.setTextSize(Ui.dpf(17));
        text.setColor(ink);
        c.drawText(clip(e.name, w - 2 * p - Ui.dpf(40)), p, Ui.dpf(37), text);

        String n = d == 0 ? "Today" : Long.toString(Math.abs(d));
        float top = Ui.dpf(52), room = heroH - top - Ui.dpf(34);
        big.setTextAlign(Paint.Align.LEFT);
        big.setTextSize(Ui.fit(big, n, w - 2 * p, Math.min(Ui.dpf(150), room * .9f / .73f)));
        big.setColor(d < 0 ? inkA(.6f) : ink);
        float cap = big.getTextSize() * .73f, base = top + (room - cap) / 2 + cap;
        c.drawText(n, p - big.getTextSize() * .04f, base, big);
        text.setTextSize(Ui.dpf(14));
        text.setColor(accent());
        String under = d == 0 ? pretty(e.date) : words(d) + "  ·  " + pretty(e.date);
        c.drawText(clip(under, w - 2 * p), p, base + Ui.dpf(22), text);

        for (int i = 1; i <= others; i++) {
            Countdowns.Entry o = list.get(i);
            float y = heroH + row * (i - 1);
            text.setTextSize(Ui.dpf(15));
            text.setColor(inkA(.14f));
            c.drawRect(p, y, w - p, y + Math.max(1, Ui.dpf(1)), text);
            long od = o.days();
            String count = od == 0 ? "Today" : od > 0 ? od + "d" : "\u2212" + -od + "d";
            side.setTextAlign(Paint.Align.RIGHT);
            side.setTextSize(Ui.dpf(15));
            side.setColor(inkA(od < 0 ? .6f : 1));
            c.drawText(count, w - p, y + Ui.dpf(21), side);
            text.setColor(inkA(od < 0 ? .6f : .9f));
            c.drawText(clip(o.name, w - 2 * p - side.measureText(count) - Ui.dpf(10)), p, y + Ui.dpf(21), text);
        }
    }

    private String clip(String s, float width) {
        return TextUtils.ellipsize(s, text, Math.max(0, width), TextUtils.TruncateAt.END).toString();
    }

    private static Calendar parse(String date) {
        String[] p = date.split("-");
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
        return c;
    }

    private static String pretty(String date) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(parse(date).getTime());
    }

    @Override void tapped(float x, float y) {
        if (list.isEmpty()) edit(null); else manage();
    }

    @Override void options(Sheet s) {
        s.caption("Dates");
        s.row(R.drawable.ic_hourglass, "Manage countdowns", list.size() == 1 ? "1 date" : list.size() + " dates", this::manage);
    }

    private boolean sheetSide() { return item.x + item.w / 2f < PageView.COLS / 2f; }

    private void manage() {
        Sheet s = new Sheet(home, "Countdowns");
        for (Countdowns.Entry e : list) {
            long d = e.days();
            s.row(0, e.name, (d == 0 ? "Today" : Math.abs(d) + " " + words(d)) + "  ·  " + pretty(e.date), () -> edit(e));
        }
        s.button("Add a countdown", true, () -> edit(null));
        s.show(sheetSide());
    }

    private void edit(Countdowns.Entry old) {
        Sheet s = new Sheet(home, old == null ? "New countdown" : "Edit countdown");
        EditText name = s.field("What are you counting down to?", old == null ? "" : old.name, () -> Sheet.hideKeyboard(s));
        final String[] date = {old == null ? "" : old.date};

        LinearLayout head = new LinearLayout(home);
        head.setGravity(Gravity.CENTER_VERTICAL);
        MonthGrid grid = new MonthGrid(home);
        TextView month = Ui.label(home, "", 17, Ui.strong, Ui.WHITE);
        month.setGravity(Gravity.CENTER);
        int[] icons = {R.drawable.ic_chevrons_left, R.drawable.ic_chevron_left, R.drawable.ic_chevron_right, R.drawable.ic_chevrons_right};
        String[] names = {"Previous year", "Previous month", "Next month", "Next year"};
        int[] steps = {-12, -1, 1, 12};
        for (int i = 0; i < 4; i++) {
            final int step = steps[i];
            if (i == 2) head.addView(month, new LinearLayout.LayoutParams(0, -2, 1));
            head.addView(new IconButton(home, icons[i], names[i], IconButton.PLAIN, () -> {
                grid.move(step);
                month.setText(grid.title());
            }), Sheet.square(44));
        }
        if (old != null) { grid.show(parse(old.date)); grid.setChosen(old.date); }
        month.setText(grid.title());
        grid.onPick = (y, m, d) -> date[0] = MonthGrid.key(y, m, d);
        s.add(head, -2, 10);
        s.add(grid, Ui.dp(250), 2);
        s.button("Save", true, () -> {
            if (date[0].isEmpty()) { home.toast("Pick a date first"); return; }
            List<Countdowns.Entry> all = Countdowns.all();
            if (old != null) remove(all, old);
            String n = name.getText().toString().trim();
            all.add(new Countdowns.Entry(n.isEmpty() ? pretty(date[0]) : n, date[0]));
            Countdowns.save(all);
            home.dataChanged();
            home.closeOverlay();
        });
        if (old != null) s.button("Delete", false, () -> {
            List<Countdowns.Entry> all = Countdowns.all();
            remove(all, old);
            Countdowns.save(all);
            home.dataChanged();
            home.closeOverlay();
        });
        s.show(sheetSide());
    }

    private static void remove(List<Countdowns.Entry> all, Countdowns.Entry e) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).name.equals(e.name) && all.get(i).date.equals(e.date)) { all.remove(i); return; }
        }
    }
}
