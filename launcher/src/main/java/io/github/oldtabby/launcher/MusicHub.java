package io.github.oldtabby.launcher;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.SystemClock;

import io.github.oldtabby.shared.Link;
import io.github.oldtabby.shared.SessionReader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Decides what the music widget shows: the phone's track if there is one, else this tablet's. */
@SuppressLint("MissingPermission") // every use is behind allowed()
final class MusicHub implements PhoneLink.Events {
    static final int OFF = 10, NO_PHONE = 11, NO_PERMISSION = 12, NO_BLUETOOTH = 13;
    /** How long to trust a seek before the music app confirms it. */
    private static final long SETTLE = 1500;

    private final Context context;
    private final Runnable changed;
    private final SessionReader local;
    private final BluetoothAdapter adapter;
    private PhoneLink link;
    private Link.Track remote;
    private Bitmap remoteArt;
    private long remoteAt, sought, soughtAt;
    private int state = PhoneLink.WAITING;
    private boolean running;
    boolean warned;

    MusicHub(Context c, Runnable changed) {
        context = c;
        this.changed = changed;
        local = new SessionReader(c, new ComponentName(c, MediaAccess.class), changed::run);
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        adapter = m == null ? null : m.getAdapter();
    }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31
                || c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED;
    }

    void start() {
        if (running) return;
        running = true;
        local.start();
        IntentFilter f = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        context.registerReceiver(radio, f);
        connect();
    }

    void stop() {
        if (!running) return;
        running = false;
        local.stop();
        context.unregisterReceiver(radio);
        drop();
    }

    private void drop() {
        if (link != null) link.quit();
        link = null;
        remote = null;
        remoteArt = null;
    }

    /** Also called after the chosen phone or a permission changes. */
    void connect() {
        drop();
        String address = phone();
        if (adapter == null) state = NO_BLUETOOTH;
        else if (!allowed(context)) state = NO_PERMISSION;
        else if (!adapter.isEnabled()) state = OFF;
        else if (address.isEmpty()) state = NO_PHONE;
        else if (running) {
            state = PhoneLink.CONNECTING;
            link = new PhoneLink(adapter, address, this);
            link.start();
        }
        changed.run();
    }

    private final BroadcastReceiver radio = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction())) {
                int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
                if (s == BluetoothAdapter.STATE_ON || s == BluetoothAdapter.STATE_OFF) connect();
            } else if (link != null && state == PhoneLink.UNREACHABLE) {
                link.retry();
            }
        }
    };

    static String phone() { return Store.get("phone", ""); }
    static String phoneName() { return Store.get("phone.name", "your phone"); }

    void choose(BluetoothDevice d) {
        Store.put("phone", d.getAddress());
        Store.put("phone.name", d.getName() == null ? "Phone" : d.getName());
        connect();
    }

    void forget() { Store.put("phone", ""); connect(); }

    /** Paired devices, phones first. */
    List<BluetoothDevice> paired() {
        List<BluetoothDevice> out = new ArrayList<>();
        if (adapter == null || !allowed(context) || !adapter.isEnabled()) return out;
        out.addAll(adapter.getBondedDevices());
        Collections.sort(out, (a, b) -> Boolean.compare(isPhone(b), isPhone(a)));
        return out;
    }

    static boolean isPhone(BluetoothDevice d) {
        BluetoothClass c = d.getBluetoothClass();
        return c != null && c.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE;
    }

    @Override public void state(int s) {
        state = s;
        if (s != PhoneLink.CONNECTED) { remote = null; remoteArt = null; }
        changed.run();
    }

    @Override public void track(Link.Track t) { remote = t; remoteAt = SystemClock.elapsedRealtime(); changed.run(); }
    @Override public void art(Bitmap b) { remoteArt = b; changed.run(); }

    int state() { return state; }
    boolean fromPhone() { return remote != null; }
    Link.Track track() { return remote != null ? remote : local.track(); }
    Bitmap art() { return remote != null ? remoteArt : local.art(); }

    long position() {
        long since = SystemClock.elapsedRealtime() - soughtAt;
        if (soughtAt > 0 && since < SETTLE) {
            Link.Track t = track();
            return t == null ? 0 : Math.min(t.duration, sought + (t.playing ? since : 0));
        }
        if (remote == null) {
            Link.Track t = local.track();
            return t == null ? 0 : t.position;
        }
        long p = remote.position + (remote.playing ? SystemClock.elapsedRealtime() - remoteAt : 0);
        return remote.duration > 0 ? Math.min(p, remote.duration) : p;
    }

    /** Moves to a point in the track. The bar goes there at once; the music app follows a moment later. */
    void seek(long position) {
        sought = position;
        soughtAt = SystemClock.elapsedRealtime();
        if (remote != null && link != null) {
            link.send(Link.seek(position));
            remote.position = position;
            remoteAt = soughtAt;
        } else {
            local.seek(position);
        }
    }

    void command(byte c) {
        soughtAt = 0;
        if (remote != null && link != null) link.send(c); else local.command(c);
    }
}
