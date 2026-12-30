package io.github.oldtabby.shared;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.InputStream;
import java.util.List;

/**
 * Follows whichever media app is playing on this device, using the notification access the user
 * granted. The phone companion uses it to send the track; the launcher uses it for local music.
 */
public final class SessionReader {
    public interface Listener { void onSessionChanged(); }

    private static final int ART_SIZE = 320;

    private final Context context;
    private final ComponentName listenerService;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaSessionManager manager;
    private MediaController controller;
    private Bitmap art;
    private Object artSource;
    private boolean started;

    public SessionReader(Context context, ComponentName listenerService, Listener listener) {
        this.context = context;
        this.listenerService = listenerService;
        this.listener = listener;
    }

    /** Returns false when notification access has not been granted. */
    public boolean start() {
        if (started) return true;
        try {
            manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
            manager.addOnActiveSessionsChangedListener(sessionsChanged, listenerService, main);
            started = true;
            choose(manager.getActiveSessions(listenerService));
            return true;
        } catch (SecurityException noAccess) {
            started = false;
            return false;
        }
    }

    public void stop() {
        if (!started) return;
        started = false;
        manager.removeOnActiveSessionsChangedListener(sessionsChanged);
        attach(null);
    }

    /** The current track, or null when nothing has a media session. */
    public Link.Track track() {
        if (controller == null) return null;
        MediaMetadata m = controller.getMetadata();
        if (m == null) return null;
        Link.Track t = new Link.Track();
        t.title = first(m, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
        t.artist = first(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
                MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        t.album = first(m, MediaMetadata.METADATA_KEY_ALBUM);
        t.duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        t.app = appLabel(controller.getPackageName());
        PlaybackState s = controller.getPlaybackState();
        if (s != null) {
            t.playing = isPlaying(s);
            t.canSeek = t.duration > 0 && (s.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
            t.position = Math.max(0, s.getPosition());
            if (t.playing && s.getLastPositionUpdateTime() > 0) {
                t.position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                        * s.getPlaybackSpeed());
            }
            if (t.duration > 0) t.position = Math.min(t.position, t.duration);
        }
        return t.title.isEmpty() && t.artist.isEmpty() ? null : t;
    }

    public Bitmap art() { return art; }

    public void command(byte command) {
        if (controller == null) return;
        MediaController.TransportControls c = controller.getTransportControls();
        if (command == Link.NEXT) c.skipToNext();
        else if (command == Link.PREVIOUS) c.skipToPrevious();
        else if (command == Link.PLAY_PAUSE) {
            PlaybackState s = controller.getPlaybackState();
            if (s != null && isPlaying(s)) c.pause(); else c.play();
        }
    }

    public void seek(long position) {
        if (controller != null) controller.getTransportControls().seekTo(position);
    }

    public boolean isPlaying() {
        PlaybackState s = controller == null ? null : controller.getPlaybackState();
        return s != null && isPlaying(s);
    }

    private static boolean isPlaying(PlaybackState s) {
        return s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING;
    }

    private static String first(MediaMetadata m, String... keys) {
        for (String k : keys) {
            CharSequence v = m.getText(k);
            if (v != null && v.length() > 0) return v.toString();
        }
        return "";
    }

    private String appLabel(String pkg) {
        try {
            return context.getPackageManager().getApplicationLabel(
                    context.getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return "";
        }
    }

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged = this::choose;

    /** Prefer an app that is playing; otherwise the one Android lists first (most recent). */
    private void choose(List<MediaController> all) {
        MediaController best = null;
        if (all != null) {
            for (MediaController c : all) {
                if (best == null) best = c;
                PlaybackState s = c.getPlaybackState();
                if (s != null && isPlaying(s)) { best = c; break; }
            }
        }
        attach(best);
    }

    private void attach(MediaController next) {
        if (controller != null) controller.unregisterCallback(callback);
        controller = next;
        if (next != null) next.registerCallback(callback, main);
        loadArt();
        listener.onSessionChanged();
    }

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { listener.onSessionChanged(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) {
            loadArt();
            listener.onSessionChanged();
        }
        @Override public void onSessionDestroyed() {
            if (!started) return;
            try { choose(manager.getActiveSessions(listenerService)); }
            catch (SecurityException e) { attach(null); }
        }
    };

    private void loadArt() {
        MediaMetadata m = controller == null ? null : controller.getMetadata();
        if (m == null) { art = null; artSource = null; return; }
        Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (b != null) {
            art = shrink(b);
            artSource = b;
            return;
        }
        String uri = first(m, MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
        if (uri.equals(artSource)) return;
        art = null;
        artSource = uri;
        // Only read art the other app shared with us; web addresses are never fetched.
        if (!uri.startsWith("content://")) return;
        new Thread(() -> {
            Bitmap loaded = null;
            try (InputStream in = context.getContentResolver().openInputStream(Uri.parse(uri))) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                Bitmap raw = BitmapFactory.decodeStream(in, null, o);
                if (raw != null) loaded = shrink(raw);
            } catch (Exception | OutOfMemoryError ignored) { }
            final Bitmap result = loaded;
            main.post(() -> {
                if (result != null && uri.equals(artSource)) {
                    art = result;
                    listener.onSessionChanged();
                }
            });
        }, "art").start();
    }

    private static Bitmap shrink(Bitmap b) {
        int side = Math.max(b.getWidth(), b.getHeight());
        if (side <= ART_SIZE) return b;
        float k = ART_SIZE / (float) side;
        return Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)),
                Math.max(1, Math.round(b.getHeight() * k)), true);
    }
}
