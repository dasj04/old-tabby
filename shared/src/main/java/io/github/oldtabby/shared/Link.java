package io.github.oldtabby.shared;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * The tiny wire format the tablet and the phone speak over a Bluetooth RFCOMM socket.
 *
 * Every frame is: one type byte, a four byte length, then the payload. This class has no
 * Android imports, so it can be tested on any computer (see shared/src/test).
 */
public final class Link {
    public static final UUID SERVICE = UUID.fromString("6f1d7ab2-0c5e-4b7e-9d1c-7a3f5e0b2c41");
    public static final String SERVICE_NAME = "OldTabbyNowPlaying";

    /** Phone to tablet. */
    public static final byte TRACK = 1, ART = 2, NOTHING = 3;
    /** Tablet to phone. */
    public static final byte COMMAND = 16;

    public static final byte PLAY_PAUSE = 1, NEXT = 2, PREVIOUS = 3;

    /** Anything larger is treated as a broken or hostile peer. */
    public static final int MAX_PAYLOAD = 512 * 1024;
    private static final int MAX_TEXT = 300;

    private Link() {}

    public static final class Frame {
        public final byte type;
        public final byte[] payload;
        Frame(byte type, byte[] payload) { this.type = type; this.payload = payload; }
    }

    public static final class Track {
        public String title = "", artist = "", album = "", app = "";
        public boolean playing;
        public long position, duration;
    }

    public static void write(DataOutputStream out, byte type, byte[] payload) throws IOException {
        if (payload.length > MAX_PAYLOAD) throw new IOException("Frame too large");
        out.writeByte(type);
        out.writeInt(payload.length);
        out.write(payload);
        out.flush();
    }

    public static Frame read(DataInputStream in) throws IOException {
        byte type = in.readByte();
        int length = in.readInt();
        if (length < 0 || length > MAX_PAYLOAD) throw new IOException("Bad frame length " + length);
        byte[] payload = new byte[length];
        in.readFully(payload);
        return new Frame(type, payload);
    }

    public static byte[] encode(Track t) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeBoolean(t.playing);
        out.writeLong(t.position);
        out.writeLong(t.duration);
        out.writeUTF(clip(t.title));
        out.writeUTF(clip(t.artist));
        out.writeUTF(clip(t.album));
        out.writeUTF(clip(t.app));
        return bytes.toByteArray();
    }

    public static Track decode(byte[] payload) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
        Track t = new Track();
        t.playing = in.readBoolean();
        t.position = Math.max(0, in.readLong());
        t.duration = Math.max(0, in.readLong());
        t.title = in.readUTF();
        t.artist = in.readUTF();
        t.album = in.readUTF();
        t.app = in.readUTF();
        return t;
    }

    private static String clip(String s) {
        if (s == null) return "";
        return s.length() > MAX_TEXT ? s.substring(0, MAX_TEXT) : s;
    }
}
