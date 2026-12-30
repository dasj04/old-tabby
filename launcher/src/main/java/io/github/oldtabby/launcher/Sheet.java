package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A glass panel that slides in from one side, leaving the other half of the screen visible. */
@SuppressLint("ViewConstructor")
final class Sheet extends FrameLayout {
    final HomeActivity home;
    final LinearLayout body;
    private final TextView title;
    private final FrameLayout panel;
    private final GlassDrawable glass;
    private boolean onRight = true;
    Runnable onClosed;

    Sheet(HomeActivity home, String name) {
        super(home);
        this.home = home;
        setOnClickListener(v -> home.closeOverlay());

        panel = new FrameLayout(home);
        panel.setClickable(true);
        glass = new GlassDrawable(panel, Ui.PANEL_INSET, Ui.PANEL_RADIUS);
        glass.setTint(0x0B0E18, 46);
        panel.setBackground(glass);

        LinearLayout column = new LinearLayout(home);
        column.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(26);
        column.setPadding(p, Ui.dp(18), Ui.dp(20), Ui.dp(8));

        LinearLayout head = new LinearLayout(home);
        head.setGravity(Gravity.CENTER_VERTICAL);
        title = Ui.label(home, name, 22, Ui.display, Ui.WHITE);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(new IconButton(home, R.drawable.ic_x, "Close", IconButton.CHIP, home::closeOverlay),
                new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
        column.addView(head);

        ScrollView scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        body = new LinearLayout(home);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, Ui.dp(6), Ui.dp(6), Ui.dp(20));
        scroll.addView(body);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        panel.addView(column);
    }

    void title(String s) { title.setText(s); }

    /** side: true for the right half. */
    Sheet show(boolean right) {
        onRight = right;
        LayoutParams lp = new LayoutParams(Ui.dp(424), -1, right ? Gravity.END : Gravity.START);
        int m = Ui.dp(4);
        lp.setMargins(m, m, m, m);
        addView(panel, lp);
        home.showOverlay(this);
        panel.setAlpha(0);
        panel.setTranslationX(Ui.dp(right ? 70 : -70));
        panel.animate().alpha(1).translationX(0).setDuration(240).setInterpolator(Ui.EASE)
                .setUpdateListener(a -> glass.invalidateSelf()).start();
        return this;
    }

    void hide(Runnable gone) {
        hideKeyboard(this);
        panel.animate().alpha(0).translationX(Ui.dp(onRight ? 50 : -50)).setDuration(150)
                .setUpdateListener(a -> glass.invalidateSelf()).withEndAction(gone).start();
        if (onClosed != null) onClosed.run();
    }

    static void hideKeyboard(View v) {
        InputMethodManager m = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        m.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    // ---- building blocks ------------------------------------------------------------------

    private LinearLayout.LayoutParams space(int w, int h, float top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.topMargin = Ui.dp(top);
        return lp;
    }

    void add(View v, int height, float top) { body.addView(v, space(-1, height, top)); }

    void note(String s) {
        TextView t = Ui.label(getContext(), s, 13.5f, Ui.text, Ui.alpha(Ui.WHITE, .74f));
        t.setLineSpacing(0, 1.25f);
        add(t, -2, 8);
    }

    TextView caption(String s) {
        TextView t = Ui.label(getContext(), s, 14, Ui.strong, Ui.alpha(Ui.WHITE, .86f));
        add(t, -2, 20);
        return t;
    }

    void toggle(String label, String hint, boolean on, Controls.OnBool change) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.label(getContext(), label, 16, Ui.strong, Ui.WHITE));
        if (hint != null) {
            TextView h = Ui.label(getContext(), hint, 13, Ui.text, Ui.alpha(Ui.WHITE, .7f));
            h.setPadding(0, Ui.dp(3), 0, 0);
            words.addView(h);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        Controls.Switch s = new Controls.Switch(getContext(), on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(54), Ui.dp(30));
        lp.leftMargin = Ui.dp(12);
        row.addView(s, lp);
        row.setMinimumHeight(Ui.dp(48));
        row.setOnClickListener(v -> { s.set(!s.isOn()); change.set(s.isOn()); });
        add(row, -2, 14);
    }

    void segmented(String label, String[] options, int selected, Controls.OnInt change) {
        caption(label);
        add(Controls.segmented(getContext(), options, selected, change), -2, 9);
    }

    interface Format { String of(int v); }

    void slider(String label, int min, int max, int step, int value, Format f, Controls.OnInt change) {
        TextView t = caption(label + "  " + f.of(value));
        add(new Controls.Slider(getContext(), min, max, step, value, v -> {
            t.setText(label + "  " + f.of(v));
            change.set(v);
        }), Ui.dp(44), 2);
    }

    void swatches(String label, int[] colors, int color, Controls.OnInt change) {
        caption(label);
        add(new Controls.Swatches(getContext(), colors, color, change), Ui.dp(42), 5);
    }

    EditText field(String hint, String value, Runnable done) {
        EditText e = new EditText(getContext());
        e.setBackground(Controls.chip(Ui.INNER_RADIUS, .13f));
        e.setTypeface(Ui.text);
        e.setTextColor(Ui.WHITE);
        e.setHintTextColor(Ui.alpha(Ui.WHITE, .55f));
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.dpf(17));
        e.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        // Without these, the landscape keyboard would cover the screen with its own text box.
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        e.setHint(hint);
        e.setText(value);
        e.setSelection(e.length());
        e.setOnEditorActionListener((v, action, key) -> {
            if (key == null || key.getAction() == KeyEvent.ACTION_DOWN) done.run();
            return true;
        });
        add(e, Ui.dp(50), 14);
        return e;
    }

    void focus(EditText e) {
        e.requestFocus();
        e.postDelayed(() -> ((InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE))
                .showSoftInput(e, 0), 260);
    }

    TextView button(String label, boolean primary, Runnable click) {
        TextView t = Ui.label(getContext(), label, 16, Ui.strong, primary ? Ui.DARK_INK : Ui.WHITE);
        t.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable d = Controls.chip(24, .15f);
        if (primary) { d.setColor(Ui.AMBER); d.setStroke(0, 0); }
        t.setBackground(d);
        t.setOnClickListener(v -> click.run());
        Ui.springy(t);
        add(t, Ui.dp(48), 14);
        return t;
    }

    /** A tappable row with an icon. Returns it so callers can add trailing buttons. */
    LinearLayout row(int icon, String name, String detail, Runnable click) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Controls.chip(Ui.INNER_RADIUS, .10f));
        row.setPadding(Ui.dp(14), Ui.dp(8), Ui.dp(8), Ui.dp(8));
        row.setMinimumHeight(Ui.dp(56));
        if (icon != 0) {
            ImageView i = new ImageView(getContext());
            i.setImageResource(icon);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
            lp.rightMargin = Ui.dp(14);
            row.addView(i, lp);
        }
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView n = Ui.label(getContext(), name, 16, Ui.strong, Ui.WHITE);
        n.setMaxLines(2);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(n);
        if (detail != null) {
            TextView d = Ui.label(getContext(), detail, 13, Ui.text, Ui.alpha(Ui.WHITE, .7f));
            d.setPadding(0, Ui.dp(3), 0, 0);
            d.setLineSpacing(0, 1.15f);
            words.addView(d);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (click != null) {
            row.setOnClickListener(v -> click.run());
            Ui.springy(row);
        }
        add(row, -2, 10);
        return row;
    }

    void clear() { body.removeAllViews(); }

    static ViewGroup.LayoutParams square(float dp) { return new LinearLayout.LayoutParams(Ui.dp(dp), Ui.dp(dp)); }
}
