package io.github.oldtabby.companion;

import android.annotation.TargetApi;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.companion.AssociationRequest;
import android.companion.BluetoothDeviceFilter;
import android.companion.CompanionDeviceManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentSender;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** The phone app's only screen: a short checklist and whether the tablet is connected. */
public final class SetupActivity extends Activity {
    private static final int AMBER = 0xFFFFB454, INK = 0xFF14161C;

    private final Handler handler = new Handler();
    private LinearLayout list;
    private String shown = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF2A2F5B, 0xFF6B3F7A, 0xFFB4604F}));
        scroll.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        scroll.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(list);
        setContentView(scroll);
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() { refresh(); handler.postDelayed(this, 1500); }
    };

    @Override protected void onResume() { super.onResume(); poll.run(); }
    @Override protected void onPause() { handler.removeCallbacks(poll); super.onPause(); }

    private boolean hasAccess() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(this, LinkService.class).flattenToString());
    }

    private void refresh() {
        BluetoothAdapter a = LinkService.adapter(this);
        boolean radio = LinkService.allowed(this), on = radio && a != null && a.isEnabled(), access = hasAccess(), free = LinkService.trusted(this), known = !LinkService.tablet(this).isEmpty();
        String client = LinkService.client, now = radio + "," + on + "," + access + "," + free + "," + known + "," + client;
        if (LinkService.live != null) LinkService.live.listen();
        if (now.equals(shown)) return;
        shown = now;
        if (LinkService.live != null) LinkService.live.push();
        list.removeAllViews();
        text("Old Tabby Link", 30, true, 0);
        text(!client.isEmpty() ? "Connected to " + client + "." + (free ? "" : " Finish step 4 so music resumes with sound.") : radio && on && access
                ? "Ready. Now choose this phone in the tablet’s music widget." : "Shows this phone’s music on your tablet. Finish these steps once.", 16, false, 8);
        step("1  Bluetooth", !radio ? "Allow Bluetooth so the tablet can connect." : on ? "On and allowed." : "Turn Bluetooth on.", radio && on, () -> {
            if (!LinkService.allowed(this) && Build.VERSION.SDK_INT >= 31) requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 1);
            else startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        });
        step("2  Pair with the tablet", "Pair the two in Bluetooth settings if you haven’t yet.", false,
                () -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        step("3  Notification access", access ? "Allowed."
                : "Android needs this to show what is playing. Old Tabby Link doesn’t read your notifications.", access,
                () -> startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        if (Build.VERSION.SDK_INT >= 31) {
            step("4  Resume with sound", free ? "Allowed." : (known ? "" : "Choose this phone in the tablet’s music widget first, then come back. ")
                    + "This lets the tablet resume paused music. Without it, the phone may play with no sound until you open the music app.",
                    free || !known, this::addTablet);
        }
        if (!access && Build.VERSION.SDK_INT >= 33) {
            text("If the switch is greyed out: open this app’s App info, tap the menu at the top right, choose “Allow restricted settings”, then try again.", 14, false, 16);
        }
    }

    /** Registers the tablet as this app's companion device. Android asks in its own window. */
    @TargetApi(31)
    private void addTablet() {
        AssociationRequest r = new AssociationRequest.Builder().setSingleDevice(true)
                .addDeviceFilter(new BluetoothDeviceFilter.Builder().setAddress(LinkService.tablet(this)).build()).build();
        getSystemService(CompanionDeviceManager.class).associate(r, new CompanionDeviceManager.Callback() {
            @Override public void onDeviceFound(IntentSender ask) {
                try { startIntentSenderForResult(ask, 2, null, 0, 0, 0); } catch (IntentSender.SendIntentException e) { onFailure(e.getMessage()); }
            }
            @Override public void onFailure(CharSequence why) {
                Toast.makeText(SetupActivity.this, "Couldn’t find the tablet. Check that its Bluetooth is on, then try again.", Toast.LENGTH_LONG).show();
            }
        }, handler);
    }

    private void step(String name, String detail, boolean done, Runnable open) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0x33FFFFFF);
        d.setStroke(dp(1), 0x55FFFFFF);
        d.setCornerRadius(dp(24));
        card.setBackground(d);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16);
        list.addView(card, lp);
        LinearLayout into = list;
        list = card;
        text(name, 18, true, 0);
        text(detail, 15, false, 4);
        list = into;
        if (!done) {
            TextView b = new TextView(this);
            b.setText("Open");
            b.setTextColor(INK);
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            b.setTextSize(15);
            b.setGravity(Gravity.CENTER);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(AMBER);
            pill.setCornerRadius(dp(22));
            b.setBackground(pill);
            b.setMinimumHeight(dp(48));
            b.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
            p.topMargin = dp(14);
            card.addView(b, p);
            b.setOnClickListener(v -> { shown = ""; open.run(); });
        }
    }

    private void text(String s, int sp, boolean strong, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(strong ? Color.WHITE : 0xE6FFFFFF);
        t.setTypeface(strong ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(top), 0, 0);
        list.addView(t);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
