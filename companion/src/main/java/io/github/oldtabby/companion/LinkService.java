package io.github.oldtabby.companion;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;

import io.github.oldtabby.shared.Link;
import io.github.oldtabby.shared.SessionReader;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs on the phone. Waits for the tablet over Bluetooth, tells it what is playing, and passes
 * its play, next and previous taps to the music app.
 *
 * It is a notification listener because that is the only way Android lets one app see another's
 * playback. It never reads notifications, and nothing leaves the phone except over this link.
 * Only devices you have paired can connect.
 */
@SuppressLint("MissingPermission") // allowed() is checked before any Bluetooth call
public final class LinkService extends NotificationListenerService {
    static volatile LinkService live;
    static volatile String client = "";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private SessionReader reader;
    private volatile Server server;
    private volatile BluetoothSocket socket;
    private volatile DataOutputStream out;
    private Bitmap sentArt;
    private boolean connected;

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31
                || c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED;
    }

    static BluetoothAdapter adapter(Context c) {
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        return m == null ? null : m.getAdapter();
    }

    @Override public void onListenerConnected() {
        if (connected) return;
        connected = true;
        live = this;
        reader = new SessionReader(this, new ComponentName(this, LinkService.class), this::push);
        reader.start();
        registerReceiver(radio, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
        listen();
    }

    @Override public void onListenerDisconnected() { shutDown(); }

    @Override public void onDestroy() {
        shutDown();
        writer.shutdown();
        super.onDestroy();
    }

    private void shutDown() {
        if (!connected) return;
        connected = false;
        live = null;
        reader.stop();
        unregisterReceiver(radio);
        if (server != null) server.quit();
        server = null;
        hangUp();
    }

    private final BroadcastReceiver radio = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
            if (s == BluetoothAdapter.STATE_ON) listen();
            if (s == BluetoothAdapter.STATE_OFF && server != null) { server.quit(); server = null; }
        }
    };

    /** Starts waiting for the tablet, if Bluetooth is on and allowed. */
    void listen() {
        BluetoothAdapter a = adapter(this);
        if (!connected || server != null || a == null || !allowed(this) || !a.isEnabled()) return;
        server = new Server(a);
        server.start();
    }

    private final class Server extends Thread {
        private final BluetoothAdapter adapter;
        private volatile boolean stopped;
        private volatile BluetoothServerSocket door;

        Server(BluetoothAdapter adapter) { super("tabby-server"); this.adapter = adapter; }

        @Override public void run() {
            while (!stopped) {
                try {
                    // The secure variant: only paired devices, always encrypted.
                    door = adapter.listenUsingRfcommWithServiceRecord(Link.SERVICE_NAME, Link.SERVICE);
                    BluetoothSocket s = door.accept();
                    closeDoor();
                    serve(s);
                } catch (IOException | RuntimeException e) {
                    closeDoor();
                    if (!stopped) try { sleep(2000); } catch (InterruptedException x) { return; }
                }
            }
        }

        private void serve(BluetoothSocket s) {
            try {
                socket = s;
                out = new DataOutputStream(s.getOutputStream());
                client = s.getRemoteDevice().getName() == null ? "your tablet" : s.getRemoteDevice().getName();
                main.post(() -> { sentArt = null; push(); });
                DataInputStream in = new DataInputStream(s.getInputStream());
                while (!stopped) {
                    Link.Frame f = Link.read(in);
                    if (f.type == Link.COMMAND && f.payload.length == 1) {
                        byte command = f.payload[0];
                        main.post(() -> { if (connected) reader.command(command); });
                    }
                }
            } catch (IOException | RuntimeException gone) {
                // The tablet left; go back to waiting.
            } finally {
                hangUp();
            }
        }

        private void closeDoor() {
            BluetoothServerSocket d = door;
            if (d != null) try { d.close(); } catch (IOException ignored) { }
        }

        void quit() { stopped = true; closeDoor(); hangUp(); interrupt(); }
    }

    private void hangUp() {
        client = "";
        out = null;
        BluetoothSocket s = socket;
        socket = null;
        if (s != null) try { s.close(); } catch (IOException ignored) { }
    }

    /** Sends the current track, and its art only when the art has changed. Main thread. */
    private void push() {
        DataOutputStream o = out;
        if (o == null || reader == null) return;
        Link.Track t = reader.track();
        Bitmap art = reader.art();
        boolean newArt = art != sentArt;
        sentArt = art;
        writer.execute(() -> {
            try {
                if (t == null) { Link.write(o, Link.NOTHING, new byte[0]); return; }
                Link.write(o, Link.TRACK, Link.encode(t));
                if (newArt) Link.write(o, Link.ART, jpeg(art));
            } catch (IOException e) {
                hangUp();
            }
        });
        if (t == null) sentArt = null;
    }

    private static byte[] jpeg(Bitmap b) {
        if (b == null || b.isRecycled()) return new byte[0];
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 82, bytes);
        return bytes.toByteArray();
    }
}
