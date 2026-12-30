package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothSocket;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import io.github.oldtabby.shared.Link;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Keeps a Bluetooth connection to the phone companion while the home screen is showing. */
@SuppressLint("MissingPermission") // MusicHub checks before starting this
final class PhoneLink extends Thread {
    interface Events {
        void state(int state);
        void track(Link.Track t);
        void art(Bitmap b);
    }

    static final int WAITING = 0, CONNECTING = 1, CONNECTED = 2, UNREACHABLE = 3;
    private static final long[] BACKOFF = {3_000, 6_000, 15_000, 30_000, 60_000};

    private final BluetoothAdapter adapter;
    private final String address;
    private final Events events;
    private final Object lock = new Object();
    private volatile boolean stopped;
    private volatile BluetoothSocket socket;
    private volatile DataOutputStream out;
    private int failures;

    PhoneLink(BluetoothAdapter adapter, String address, Events events) {
        super("phone-link");
        this.adapter = adapter;
        this.address = address;
        this.events = events;
    }

    @Override public void run() {
        while (!stopped) {
            try {
                post(CONNECTING);
                socket = adapter.getRemoteDevice(address).createRfcommSocketToServiceRecord(Link.SERVICE);
                if (stopped) break;
                socket.connect();
                out = new DataOutputStream(socket.getOutputStream());
                failures = 0;
                post(CONNECTED);
                listen(new DataInputStream(new BufferedInputStream(socket.getInputStream(), 8192)));
            } catch (IOException | RuntimeException e) {
                android.util.Log.i("OldTabby", "Phone link: " + e.getMessage());
            } finally {
                close();
            }
            if (stopped) break;
            post(UNREACHABLE);
            synchronized (lock) {
                try { lock.wait(BACKOFF[Math.min(failures++, BACKOFF.length - 1)]); } catch (InterruptedException e) { break; }
            }
        }
        close();
    }

    private void listen(DataInputStream in) throws IOException {
        while (!stopped) {
            Link.Frame f = Link.read(in);
            if (f.type == Link.TRACK) {
                Link.Track t = Link.decode(f.payload);
                Bg.ui(() -> { if (!stopped) events.track(t); });
            } else if (f.type == Link.ART) {
                Bitmap b = picture(f.payload);
                Bg.ui(() -> { if (!stopped) events.art(b); });
            } else if (f.type == Link.NOTHING) {
                Bg.ui(() -> { if (!stopped) { events.track(null); events.art(null); } });
            }
        }
    }

    /** Checks the size before decoding: a small file can unpack into a huge picture. */
    private static Bitmap picture(byte[] data) {
        if (data.length == 0) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0 || o.outWidth > 1024 || o.outHeight > 1024) return null;
        return BitmapFactory.decodeByteArray(data, 0, data.length);
    }

    void send(byte command) {
        DataOutputStream o = out;
        if (o == null) return;
        Bg.run(() -> {
            try { Link.write(o, Link.COMMAND, new byte[]{command}); } catch (IOException e) { close(); }
        });
    }

    /** Something changed, such as Bluetooth coming on: try again now. */
    void retry() { synchronized (lock) { failures = 0; lock.notifyAll(); } }

    void quit() {
        stopped = true;
        retry();
        // Closing can block while a connection attempt is winding down.
        Bg.run(this::close);
    }

    private void post(int s) { Bg.ui(() -> { if (!stopped) events.state(s); }); }

    private void close() {
        BluetoothSocket s = socket;
        out = null;
        if (s != null) try { s.close(); } catch (IOException ignored) { }
    }
}
