package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.graphics.Rect;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Every installed app on one large pane, with search. */
@SuppressLint("ViewConstructor")
final class Drawer extends FrameLayout {
    private final HomeActivity home;
    private final LinearLayout panel;
    private final GlassDrawable glass;
    private final EditText search;
    private List<Apps.App> shown = Apps.all;

    Drawer(HomeActivity home) {
        super(home);
        this.home = home;
        setClickable(true);
        panel = new LinearLayout(home);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(Ui.dp(24), Ui.dp(20), Ui.dp(24), Ui.dp(6));
        glass = new GlassDrawable(panel, Ui.PANEL_INSET, Ui.PANEL_RADIUS);
        glass.setTint(0x0B0E18, 34);
        panel.setBackground(glass);

        LinearLayout top = new LinearLayout(home);
        top.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(home);
        search.setBackground(Controls.chip(23, .14f));
        search.setHint("Search apps");
        search.setContentDescription("Search apps");
        search.setHintTextColor(Ui.alpha(Ui.WHITE, .6f));
        search.setTextColor(Ui.WHITE);
        search.setTypeface(Ui.text);
        search.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.dpf(16));
        search.setSingleLine();
        search.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        search.setOnEditorActionListener((v, a, k) -> {
            if (shown.size() > 0 && search.length() > 0) open(shown.get(0), search);
            return true;
        });
        top.addView(search, new LinearLayout.LayoutParams(0, Ui.dp(46), 1));
        // Also here because a page full of widgets has no empty spot to press and hold.
        button(top, R.drawable.ic_plus, "Add a widget", home::widgetSheet);
        button(top, R.drawable.ic_settings, "Settings", home::settingsSheet);
        button(top, R.drawable.ic_x, "Close", home::closeOverlay);
        panel.addView(top);

        GridView grid = new GridView(home);
        grid.setNumColumns(8);
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        grid.setOverScrollMode(OVER_SCROLL_NEVER);
        grid.setClipToPadding(false);
        grid.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
        Adapter adapter = new Adapter();
        grid.setAdapter(adapter);
        LinearLayout.LayoutParams g = new LinearLayout.LayoutParams(-1, 0, 1);
        panel.addView(grid, g);
        addView(panel, new LayoutParams(-1, -1));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { shown = match(s.toString()); adapter.notifyDataSetChanged(); }
        });
    }

    private void button(LinearLayout row, int icon, String name, Runnable click) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
        lp.leftMargin = Ui.dp(10);
        row.addView(new IconButton(home, icon, name, IconButton.CHIP, click), lp);
    }

    private static List<Apps.App> match(String query) {
        String q = query.trim().toLowerCase(Locale.getDefault());
        if (q.isEmpty()) return Apps.all;
        List<Apps.App> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (Apps.App a : Apps.all) {
            String l = a.label.toLowerCase(Locale.getDefault());
            if (l.startsWith(q)) starts.add(a); else if (l.contains(q)) contains.add(a);
        }
        starts.addAll(contains);
        return starts;
    }

    void show() {
        home.showOverlay(this);
        panel.setAlpha(0);
        panel.setTranslationY(Ui.dp(60));
        panel.animate().alpha(1).translationY(0).setDuration(240).setInterpolator(Ui.EASE)
                .setUpdateListener(a -> glass.invalidateSelf()).start();
    }

    void hide(Runnable gone) {
        Sheet.hideKeyboard(this);
        panel.animate().alpha(0).translationY(Ui.dp(40)).setDuration(150)
                .setUpdateListener(a -> glass.invalidateSelf()).withEndAction(gone).start();
    }

    private void open(Apps.App a, View from) {
        Apps.launch(home, a.component.flattenToShortString(), from);
        home.closeOverlay();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View old, ViewGroup parent) {
            AppIcon v = old instanceof AppIcon ? (AppIcon) old : new AppIcon(home, true);
            if (old == null) v.setLayoutParams(new GridView.LayoutParams(-1, Ui.dp(104)));
            Apps.App a = shown.get(i);
            String comp = a.component.flattenToShortString();
            v.bind(comp);
            v.setOnClickListener(x -> open(a, x));
            v.setOnLongClickListener(x -> {
                int[] at = new int[2];
                x.getLocationInWindow(at);
                Rect r = new Rect(at[0], at[1], at[0] + x.getWidth(), at[1] + x.getHeight());
                Sheet.hideKeyboard(x);
                GlassMenu m = new GlassMenu(home)
                        .add(R.drawable.ic_home, "Add to home", () -> home.addApp(comp))
                        .add(R.drawable.ic_dock, "Add to dock", () -> home.dock.add(comp))
                        .add(R.drawable.ic_info, "App info", () -> Apps.info(home, comp));
                if (Apps.removable(home, comp)) m.add(R.drawable.ic_trash, "Uninstall", () -> Apps.uninstall(home, comp));
                m.show(r);
                return true;
            });
            return v;
        }
    }
}
