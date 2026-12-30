package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.widget.EditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

@SuppressLint("ViewConstructor")
final class ClockWidget extends WidgetView {
    private final Paint time = Ui.digits(Ui.display), half = Ui.paint(Ui.strong), line = Ui.paint(Ui.strong);
    private String clock = "", suffix = "", date = "", shortDate = "", temp = "";
    private Drawable icon;
    private int iconRes;

    ClockWidget(HomeActivity home, Item item) {
        super(home, item);
        time.setLetterSpacing(-.025f);
        line.setTextAlign(Paint.Align.LEFT);
        half.setTextAlign(Paint.Align.LEFT);
    }

    private boolean is24() { return item.get("h24", android.text.format.DateFormat.is24HourFormat(getContext())); }
    private boolean hasPlace() { return item.cfg.has("lat"); }

    @Override void bind() {
        time.setTypeface(item.get("thin", false) ? Ui.light : Ui.display);
        iconRes = 0;
        tick();
    }

    @Override void arrange(int w, int h) {}

    @Override void tick() {
        Calendar now = Calendar.getInstance();
        Locale l = Locale.getDefault();
        int h = now.get(Calendar.HOUR_OF_DAY);
        if (is24()) {
            clock = Controls.two(h) + ":" + Controls.two(now.get(Calendar.MINUTE));
            suffix = "";
        } else {
            clock = Controls.two(h % 12 == 0 ? 12 : h % 12) + ":" + Controls.two(now.get(Calendar.MINUTE));
            suffix = new SimpleDateFormat("a", l).format(now.getTime()).toUpperCase(l);
        }
        date = new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(l, "EEEEdMMMM"), l).format(now.getTime());
        shortDate = new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(l, "EEEdMMM"), l).format(now.getTime());
        weather();
        setContentDescription(clock + " " + suffix + ", " + date + (temp.isEmpty() ? "" : ", " + temp));
        invalidate();
    }

    private void weather() {
        if (!hasPlace()) { temp = "Set location"; setIcon(R.drawable.ic_map_pin); return; }
        double lat = item.cfg.optDouble("lat"), lon = item.cfg.optDouble("lon");
        Weather.Now n = Weather.cached(lat, lon);
        boolean f = item.get("f", false);
        if (n == null) {
            temp = "–°";
            setIcon(R.drawable.ic_w_cloud);
        } else {
            temp = Math.round(f ? n.celsius * 9 / 5 + 32 : n.celsius) + "°" + (f ? "F" : "C");
            temp = temp.replace('-', '\u2212');
            setIcon(Weather.icon(n));
        }
        Weather.refresh(getContext(), lat, lon, this::tick);
    }

    private void setIcon(int res) {
        if (res == iconRes) return;
        iconRes = res;
        icon = getContext().getDrawable(res).mutate();
        icon.setColorFilter(ink, PorterDuff.Mode.SRC_IN);
    }

    private float lineTop = -1;

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), pad = Ui.dpf(18);
        float small = Math.max(Ui.dpf(13), Math.min(Ui.dpf(26), h * .125f));
        line.setTextSize(small);
        float icons = small * 1.25f, gap = small * .38f, sep = small * 1.1f, avail = w - 2 * pad;
        float tail = icons + gap + line.measureText(temp);
        String d = date;
        boolean stacked = false;
        if (line.measureText(d) + sep + tail > avail) {
            d = shortDate;
            if (line.measureText(d) + sep + tail > avail) stacked = h > Ui.dp(130);
        }
        if (stacked) d = line.measureText(date) <= avail ? date : shortDate;
        if (stacked) {
            // The smallest size: shrink both lines together until the longer one fits.
            float over = Math.max(line.measureText(d), tail) / avail;
            if (over > 1) { small /= over; icons /= over; gap /= over; tail /= over; line.setTextSize(small); }
        }
        float lines = stacked ? small * 2.7f : small * 1.2f;

        // The time takes whatever room is left. Digits are about 0.73 of the text size tall.
        float room = h - 2 * Math.max(Ui.dpf(14), h * .115f) - lines - small * .75f;
        float wide = avail * (suffix.isEmpty() ? .94f : .78f);
        float size = Ui.fit(time, clock, wide, room / .73f);
        time.setTextSize(size);
        time.setColor(ink);
        half.setTextSize(Math.max(Ui.dpf(11), size * .2f));
        half.setColor(inkA(.8f));
        float cap = size * .73f, block = cap + small * .75f + lines;
        float y = (h - block) / 2 + cap;
        float tw = time.measureText(clock), sw = suffix.isEmpty() ? 0 : half.measureText(suffix) + size * .06f;
        float left = (w - tw - sw) / 2;
        c.drawText(clock, left + tw / 2, y, time);
        if (sw > 0) c.drawText(suffix, left + tw + size * .06f, y, half);

        float ly = y + small * .75f + small * .95f;
        lineTop = ly - small * 1.6f;
        line.setColor(inkA(.92f));
        if (stacked) {
            c.drawText(d, (w - line.measureText(d)) / 2, ly, line);
            drawTail(c, (w - tail) / 2, ly + small * 1.5f, small, icons, gap);
        } else {
            float total = line.measureText(d) + sep + tail, x = Math.max(pad * .5f, (w - total) / 2);
            c.drawText(d, x, ly, line);
            drawTail(c, x + line.measureText(d) + sep, ly, small, icons, gap);
        }
    }

    private void drawTail(Canvas c, float x, float base, float small, float icons, float gap) {
        if (icon != null) {
            int t = Math.round(base - small * .36f - icons / 2), l = Math.round(x);
            icon.setBounds(l, t, l + Math.round(icons), t + Math.round(icons));
            icon.draw(c);
        }
        c.drawText(temp, x + icons + gap, base, line);
    }

    @Override void tapped(float x, float y) {
        if (!hasPlace() && y > lineTop) placeSheet();
    }

    @Override void options(Sheet s) {
        s.segmented("Time format", new String[]{"12-hour", "24-hour"}, is24() ? 1 : 0, v -> set("h24", v == 1));
        s.segmented("Digits", new String[]{"Bold", "Thin"}, item.get("thin", false) ? 1 : 0, v -> set("thin", v == 1));
        s.caption("Weather");
        s.row(R.drawable.ic_map_pin, hasPlace() ? item.get("city", "") : "Choose a location",
                hasPlace() ? "Tap to change" : "Needed to show the temperature", this::placeSheet);
        s.note("Weather data by Open-Meteo.com");
        s.segmented("Temperature", new String[]{"Celsius", "Fahrenheit"}, item.get("f", false) ? 1 : 0, v -> set("f", v == 1));
    }

    private void set(String key, Object v) { item.set(key, v); bind(); saved(); }

    private void placeSheet() {
        Sheet s = new Sheet(home, "Weather location");
        EditText[] box = new EditText[1];
        Runnable go = () -> {
            String q = box[0].getText().toString().trim();
            if (q.length() < 2) return;
            Sheet.hideKeyboard(s);
            while (s.body.getChildCount() > 2) s.body.removeViewAt(2);
            s.note("Searching…");
            Weather.search(home, q, found -> {
                while (s.body.getChildCount() > 2) s.body.removeViewAt(2);
                if (found == null) { s.note("Couldn't reach the weather service. Check Wi-Fi, and that the tablet's date is right."); return; }
                if (found.isEmpty()) { s.note("No place found with that name."); return; }
                for (Weather.Place p : found) {
                    s.row(R.drawable.ic_map_pin, p.name, p.region, () -> {
                        item.set("city", p.name); item.set("lat", p.lat); item.set("lon", p.lon);
                        bind();
                        saved();
                        home.closeOverlay();
                    });
                }
                s.note("Weather and places by Open-Meteo.com (CC BY 4.0).");
            });
        };
        box[0] = s.field("City or town", "", go);
        s.button("Search", true, go);
        s.show(getRootView() != null && item.x + item.w / 2f < PageView.COLS / 2f);
        s.focus(box[0]);
    }
}
