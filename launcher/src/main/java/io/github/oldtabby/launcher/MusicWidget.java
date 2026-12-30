package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;

import io.github.oldtabby.shared.Link;

import java.util.List;

@SuppressLint("ViewConstructor")
final class MusicWidget extends WidgetView {
    private final IconButton prev, play, next;
    private final TextPaint title = new TextPaint(Ui.paint(Ui.display)), text = new TextPaint(Ui.paint(Ui.text));
    private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF artBox = new RectF(), r = new RectF();
    private final Drawable disc;
    private Bitmap shown;
    private Link.Track track;
    /** Where the finger is along the progress bar, 0 to 1, or -1 when it is not held. */
    private float scrub = -1;

    MusicWidget(HomeActivity home, Item item) {
        super(home, item);
        prev = new IconButton(home, R.drawable.ic_skip_back, "Previous", IconButton.PLAIN, () -> send(Link.PREVIOUS));
        play = new IconButton(home, R.drawable.ic_play, "Play", IconButton.SOLID, () -> send(Link.PLAY_PAUSE));
        next = new IconButton(home, R.drawable.ic_skip_forward, "Next", IconButton.PLAIN, () -> send(Link.NEXT));
        addView(prev);
        addView(play);
        addView(next);
        title.setTextAlign(Paint.Align.LEFT);
        text.setTextAlign(Paint.Align.LEFT);
        disc = home.getDrawable(R.drawable.ic_music).mutate();
    }

    private void send(byte command) {
        if (command == Link.PLAY_PAUSE && track != null && !track.playing && track.mayBeSilent && !home.music.warned) {
            home.music.warned = true; // once is a hint, every time would be nagging
            home.toast("No sound? Finish step 4 in Old Tabby Link on your phone");
        }
        home.music.command(command);
    }

    @Override void bind() {
        track = home.music.track();
        shown = home.music.art();
        if (!canSeek()) scrub = -1;
        int v = track == null ? GONE : VISIBLE;
        if (play.getVisibility() != v) {
            prev.setVisibility(v);
            play.setVisibility(v);
            next.setVisibility(v);
            if (getWidth() > 0) arrange(getWidth(), getHeight());
        }
        prev.setInk(ink, ink);
        next.setInk(ink, ink);
        play.setInk(ink, ink);
        boolean on = track != null && track.playing;
        play.setIcon(on ? R.drawable.ic_pause : R.drawable.ic_play, on ? "Pause" : "Play");
        shade();
        invalidate();
    }

    @Override long tickEvery() { return track != null && track.playing && track.duration > 0 ? 1000 : 0; }
    @Override void tick() { invalidate(); }

    @Override void arrange(int w, int h) {
        float p = Ui.dpf(14);
        boolean wide = w > h * 1.35f;
        if (wide) {
            float a = Math.min(h - 2 * p, w * .42f);
            artBox.set(p, (h - a) / 2, p + a, (h + a) / 2);
            float b = Math.min(Ui.dpf(50), h * .28f), cx = (artBox.right + w) / 2, y = h - p - b;
            controls(cx, y, b, Math.min(Ui.dpf(16), (w - artBox.right - 2 * p - 3 * b) / 2));
        } else {
            float b = Math.min(Ui.dpf(46), h * .23f), a = Math.min(h - b - Ui.dpf(74), w - 2 * p);
            artBox.set((w - a) / 2, p, (w + a) / 2, p + a);
            controls(w / 2f, h - Ui.dpf(10) - b, b, Math.min(Ui.dpf(12), (w - 2 * p - 3 * b) / 2));
        }
        shade();
    }

    private void controls(float cx, float y, float b, float gap) {
        place(play, cx - b / 2, y, b, b);
        place(prev, cx - b * 1.5f - gap, y, b, b);
        place(next, cx + b / 2 + gap, y, b, b);
    }

    /** Fills the art square from the middle of the picture, whatever its shape. */
    private void shade() {
        if (shown == null || artBox.width() <= 0) { art.setShader(null); return; }
        BitmapShader s = new BitmapShader(shown, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float k = artBox.width() / Math.min(shown.getWidth(), shown.getHeight());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate(artBox.centerX() - shown.getWidth() * k / 2, artBox.centerY() - shown.getHeight() * k / 2);
        s.setLocalMatrix(m);
        art.setShader(s);
    }

    private String clip(String s, TextPaint p, float w) {
        return TextUtils.ellipsize(s, p, Math.max(0, w), TextUtils.TruncateAt.END).toString();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), p = Ui.dpf(14);
        boolean wide = w > h * 1.35f;
        float rad = Ui.dpf(Ui.INNER_RADIUS);
        if (art.getShader() != null && track != null) {
            c.drawRoundRect(artBox, rad, rad, art);
        } else {
            bar.setColor(inkA(.12f));
            c.drawRoundRect(artBox, rad, rad, bar);
            int s = Math.round(artBox.width() * .2f);
            disc.setColorFilter(inkA(.75f) | 0xFF000000, PorterDuff.Mode.SRC_IN);
            disc.setBounds(Math.round(artBox.centerX()) - s, Math.round(artBox.centerY()) - s,
                    Math.round(artBox.centerX()) + s, Math.round(artBox.centerY()) + s);
            disc.draw(c);
        }
        String a, b, small;
        if (track != null) {
            a = track.title.isEmpty() ? "Unknown track" : track.title;
            b = track.artist.isEmpty() ? track.album : track.artist;
            small = home.music.fromPhone() ? MusicHub.phoneName() : "This tablet";
        } else {
            String[] s = message();
            a = s[0]; b = s[1]; small = "";
        }
        title.setColor(ink);
        text.setColor(inkA(.8f));
        if (wide) {
            float x = barX(), room = barW();
            title.setTextAlign(Paint.Align.LEFT);
            text.setTextAlign(Paint.Align.LEFT);
            title.setTextSize(Math.min(Ui.dpf(21), h * .12f));
            text.setTextSize(Math.min(Ui.dpf(16), h * .09f));
            if (scrub >= 0) b = time(scrub * track.duration) + " of " + time(track.duration);
            if (track == null) {
                float y = h / 2 - Ui.dpf(12);
                c.drawText(clip(a, title, room), x, y, title);
                wrap(c, b, x, y + Ui.dpf(26), room);
                return;
            }
            float y = artBox.top + title.getTextSize() * 1.05f;
            c.drawText(clip(a, title, room), x, y, title);
            c.drawText(clip(b, text, room), x, y + text.getTextSize() * 1.5f, text);
            float line = barY();
            if (track.duration > 0) progress(c, x, line, room);
            if (line - y > Ui.dpf(62)) {
                text.setTextSize(Ui.dpf(13));
                text.setColor(accent());
                c.drawText(clip(small, text, room), x, y + Ui.dpf(48), text);
            }
        } else {
            float room = w - 2 * p, y = artBox.bottom + Ui.dpf(23);
            title.setTextAlign(Paint.Align.CENTER);
            text.setTextAlign(Paint.Align.CENTER);
            title.setTextSize(Ui.dpf(16));
            text.setTextSize(Ui.dpf(14));
            c.drawText(clip(a, title, room), w / 2, y, title);
            if (track == null) wrap(c, b, w / 2, y + Ui.dpf(20), room);
            else c.drawText(clip(b, text, room), w / 2, y + Ui.dpf(19), text);
        }
    }

    private void wrap(Canvas c, String s, float x, float y, float room) {
        for (int line = 0; line < 3 && !s.isEmpty(); line++, y += text.getTextSize() * 1.35f) {
            int n = text.breakText(s, true, room, null), cut = n;
            if (n < s.length()) { int sp = s.lastIndexOf(' ', n); if (sp > 0) cut = sp; }
            c.drawText(s.substring(0, cut).trim(), x, y, text);
            s = s.substring(cut).trim();
        }
    }

    private static String time(float ms) { return TimerState.format((long) ms, false); }

    private boolean canSeek() { return track != null && track.canSeek && track.duration > 0; }

    // The bar as drawn in the wide layout. Touch uses the same numbers.
    private float barY() { return play.getTop() - Ui.dpf(13); }
    private float barX() { return artBox.right + Ui.dpf(18); }
    private float barW() { return getWidth() - barX() - Ui.dpf(18); }

    private boolean onBar(float x, float y) {
        return canSeek() && getWidth() > getHeight() * 1.35f && Math.abs(y - barY()) < Ui.dpf(20)
                && x > barX() - Ui.dpf(12) && x < barX() + barW() + Ui.dpf(12);
    }

    /** Tap the bar to jump there, or hold and slide to choose the spot. */
    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN && onBar(e.getX(), e.getY())) {
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (scrub < 0) {
            return super.onTouchEvent(e);
        }
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            scrub = Math.max(0, Math.min(1, (e.getX() - barX()) / barW()));
        } else if (a == MotionEvent.ACTION_UP) {
            home.music.seek((long) (scrub * track.duration));
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            scrub = -1;
        } else if (a == MotionEvent.ACTION_CANCEL) {
            scrub = -1;
        }
        invalidate();
        return true;
    }

    private void progress(Canvas c, float x, float y, float w) {
        float t = Ui.dpf(scrub >= 0 ? 7 : 4);
        r.set(x, y - t / 2, x + w, y + t / 2);
        bar.setColor(inkA(.2f));
        c.drawRoundRect(r, t / 2, t / 2, bar);
        float at = scrub >= 0 ? scrub : home.music.position() / (float) track.duration;
        r.right = x + Math.max(t, w * at);
        bar.setColor(inkA(.92f));
        c.drawRoundRect(r, t / 2, t / 2, bar);
        if (canSeek()) {
            bar.setColor(ink);
            c.drawCircle(x + w * at, y, Ui.dpf(scrub >= 0 ? 9 : 5.5f), bar);
        }
    }

    private String[] message() {
        switch (home.music.state()) {
            case MusicHub.OFF: return new String[]{"Bluetooth is off", "Tap to turn it on"};
            case MusicHub.NO_PERMISSION: return new String[]{"Permission needed", "Tap to allow Bluetooth"};
            case MusicHub.NO_BLUETOOTH: return new String[]{"No Bluetooth", "Music on this tablet still shows here"};
            case PhoneLink.CONNECTED: return new String[]{"Connected", "Play something on " + MusicHub.phoneName()};
            case PhoneLink.CONNECTING: return new String[]{"Connecting…", MusicHub.phoneName()};
            case PhoneLink.UNREACHABLE: return new String[]{"Can’t reach " + MusicHub.phoneName(), "Is Old Tabby Link set up on it? Tap for help"};
            default: return new String[]{"Connect a phone", "Tap to choose one"};
        }
    }

    @Override void tapped(float x, float y) {
        if (track != null) return;
        if (home.music.state() == MusicHub.OFF) home.open(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        else if (home.music.state() == MusicHub.NO_PERMISSION) home.askForBluetooth();
        else source(home, item.x + item.w / 2f < PageView.COLS / 2f);
    }

    @Override void options(Sheet s) {
        s.caption("Source");
        s.row(R.drawable.ic_smartphone, MusicHub.phone().isEmpty() ? "Connect a phone" : MusicHub.phoneName(),
                "Choose which phone to follow", () -> source(home, item.x + item.w / 2f < PageView.COLS / 2f));
    }

    static void source(HomeActivity home, boolean right) {
        Sheet s = new Sheet(home, "Music source");
        s.note("Pair the phone with this tablet over Bluetooth, install Old Tabby Link on the phone, then pick it here.");
        List<BluetoothDevice> all = home.music.paired();
        for (BluetoothDevice d : all) {
            @SuppressLint("MissingPermission") String name = d.getName() == null ? d.getAddress() : d.getName();
            boolean chosen = d.getAddress().equals(MusicHub.phone());
            s.row(MusicHub.isPhone(d) ? R.drawable.ic_smartphone : R.drawable.ic_bluetooth, name, chosen ? "Following this one" : null, () -> {
                home.music.choose(d);
                home.closeOverlay();
            });
        }
        if (all.isEmpty()) s.note("No paired devices found.");
        s.row(R.drawable.ic_bluetooth, "Bluetooth settings", "Pair a new phone", () ->
                home.open(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
        if (!MusicHub.phone().isEmpty()) s.button("Stop following " + MusicHub.phoneName(), false, () -> { home.music.forget(); home.closeOverlay(); });
        s.caption("Music on this tablet");
        s.row(R.drawable.ic_bell, "Allow notification access", "Android requires this to show what is playing", () ->
                home.open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        s.show(right);
    }
}
