package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

@SuppressLint("ViewConstructor")
final class TodoWidget extends WidgetView {
    private final IconButton add;
    private final ScrollView scroll;
    private final Rows rows;
    private final Paint title = Ui.paint(Ui.display), count = Ui.paint(Ui.strong);
    private JSONArray tasks = Store.array("todos");

    TodoWidget(HomeActivity home, Item item) {
        super(home, item);
        add = new IconButton(home, R.drawable.ic_plus, "Add a task", IconButton.CHIP, this::addSheet);
        scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(Ui.dp(18));
        rows = new Rows(home);
        scroll.addView(rows);
        addView(scroll);
        addView(add);
        title.setTextAlign(Paint.Align.LEFT);
        count.setTextAlign(Paint.Align.LEFT);
    }

    @Override void bind() {
        tasks = Store.array("todos");
        add.setInk(ink, ink);
        rows.requestLayout();
        rows.invalidate();
        // Children of a hand-placed view only get measured from here.
        if (getWidth() > 0) arrange(getWidth(), getHeight());
        invalidate();
    }

    @Override void arrange(int w, int h) {
        float b = Ui.dpf(38);
        place(add, w - b - Ui.dpf(12), Ui.dpf(12), b, b);
        scroll.forceLayout();
        place(scroll, 0, Ui.dpf(56), w, h - Ui.dpf(56) - Ui.dpf(8));
    }

    private int open() {
        int n = 0;
        for (int i = 0; i < tasks.length(); i++) if (!tasks.optJSONObject(i).optBoolean("done")) n++;
        return n;
    }

    @Override protected void onDraw(Canvas c) {
        title.setTextSize(Ui.dpf(20));
        title.setColor(ink);
        c.drawText("To-do", Ui.dpf(20), Ui.dpf(38), title);
        count.setTextSize(Ui.dpf(14));
        if (tasks.length() == 0) {
            count.setColor(inkA(.75f));
            c.drawText("Nothing yet. Tap +", Ui.dpf(20), Ui.dpf(82), count);
        } else {
            count.setColor(accent());
            c.drawText(open() == 0 ? "All done" : Integer.toString(open()), Ui.dpf(29) + title.measureText("To-do"), Ui.dpf(37), count);
        }
    }

    private void save() { Store.put("todos", tasks.toString()); home.dataChanged(); }

    private void toggle(int i) {
        try {
            JSONObject t = tasks.getJSONObject(i);
            t.put("done", !t.optBoolean("done"));
            save();
        } catch (JSONException e) { /* the list changed under the finger; nothing to do */ }
    }

    private boolean sheetSide() { return item.x + item.w / 2f < PageView.COLS / 2f; }

    @Override void tapped(float x, float y) { if (tasks.length() == 0) addSheet(); }

    /** Stays open, so you can type several tasks in a row. */
    private void addSheet() {
        Sheet s = new Sheet(home, "Add tasks");
        EditText[] box = new EditText[1];
        Runnable go = () -> {
            String text = box[0].getText().toString().trim();
            if (text.isEmpty()) { home.closeOverlay(); return; }
            append(text);
            box[0].setText("");
            home.toast("Added");
        };
        box[0] = s.field("What needs doing?", "", go);
        s.button("Add", true, go);
        s.show(sheetSide());
        s.focus(box[0]);
    }

    private void append(String text) {
        try {
            // New tasks go above finished ones.
            JSONArray next = new JSONArray();
            JSONObject fresh = new JSONObject().put("text", text).put("done", false);
            boolean placed = false;
            for (int i = 0; i < tasks.length(); i++) {
                if (!placed && tasks.getJSONObject(i).optBoolean("done")) { next.put(fresh); placed = true; }
                next.put(tasks.getJSONObject(i));
            }
            if (!placed) next.put(fresh);
            tasks = next;
            save();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private void editSheet(int i) {
        JSONObject t = tasks.optJSONObject(i);
        if (t == null) return;
        Sheet s = new Sheet(home, "Edit task");
        EditText[] box = new EditText[1];
        Runnable go = () -> {
            String text = box[0].getText().toString().trim();
            if (!text.isEmpty()) try { t.put("text", text); } catch (JSONException e) { throw new IllegalStateException(e); }
            save();
            home.closeOverlay();
        };
        box[0] = s.field("Task", t.optString("text"), go);
        s.button("Save", true, go);
        s.button("Delete", false, () -> { tasks.remove(i); save(); home.closeOverlay(); });
        s.show(sheetSide());
    }

    @Override void options(Sheet s) {
        s.caption("Tasks");
        s.row(R.drawable.ic_trash, "Clear finished tasks", (tasks.length() - open()) + " finished", () -> {
            for (int i = tasks.length() - 1; i >= 0; i--) if (tasks.optJSONObject(i).optBoolean("done")) tasks.remove(i);
            save();
            home.closeOverlay();
        });
    }

    /** All rows on one canvas: tap the circle to finish a task, or its text to edit it. */
    private final class Rows extends View {
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tick = new Path();
        private float downY;

        Rows(Context c) {
            super(c);
            text.setTypeface(Ui.text);
            text.setTextSize(Ui.dpf(16));
        }

        private float row() { return Ui.dpf(42); }

        @Override protected void onMeasure(int ws, int hs) {
            setMeasuredDimension(MeasureSpec.getSize(ws), Math.round(row() * tasks.length()));
        }

        @Override protected void onDraw(Canvas c) {
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.optJSONObject(i);
                boolean done = t.optBoolean("done");
                float y = row() * (i + .5f), x = Ui.dpf(32), r = Ui.dpf(11);
                circle.setStyle(done ? Paint.Style.FILL : Paint.Style.STROKE);
                circle.setStrokeWidth(Ui.dpf(1.8f));
                circle.setColor(done ? Ui.AMBER : inkA(.65f));
                c.drawCircle(x, y, r, circle);
                if (done) {
                    circle.setStyle(Paint.Style.STROKE);
                    circle.setStrokeCap(Paint.Cap.ROUND);
                    circle.setStrokeJoin(Paint.Join.ROUND);
                    circle.setStrokeWidth(Ui.dpf(2.2f));
                    circle.setColor(Ui.DARK_INK);
                    tick.reset();
                    tick.moveTo(x - r * .42f, y + r * .04f);
                    tick.lineTo(x - r * .1f, y + r * .36f);
                    tick.lineTo(x + r * .45f, y - r * .32f);
                    c.drawPath(tick, circle);
                }
                text.setColor(inkA(done ? .55f : 1));
                text.setStrikeThruText(done);
                float left = Ui.dpf(54);
                c.drawText(TextUtils.ellipsize(t.optString("text"), text, getWidth() - left - Ui.dpf(16), TextUtils.TruncateAt.END).toString(),
                        left, y + Ui.dpf(5.6f), text);
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) downY = e.getY();
            if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getY() - downY) < Ui.dp(10)) {
                int i = (int) (e.getY() / row());
                if (i >= 0 && i < tasks.length()) { if (e.getX() < Ui.dp(52)) toggle(i); else editSheet(i); }
            }
            return true;
        }
    }
}
