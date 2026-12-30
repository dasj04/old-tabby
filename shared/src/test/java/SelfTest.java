import io.github.oldtabby.shared.Link;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Checks the parts that do not need a device. Run with tools/test.sh. */
public final class SelfTest {
    private static int passed;

    static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("ok  " + name);
    }

    static byte[] frame(int type, int length, byte[] body) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(b);
        o.writeByte(type); o.writeInt(length); o.write(body);
        return b.toByteArray();
    }

    static boolean rejects(byte[] bytes) {
        try { Link.read(new DataInputStream(new ByteArrayInputStream(bytes))); return false; }
        catch (IOException expected) { return true; }
    }

    static Object call(String cls, String method, Object... args) throws Exception {
        for (Method m : Class.forName("io.github.oldtabby.launcher." + cls).getDeclaredMethods()) {
            if (m.getName().equals(method) && m.getParameterTypes().length == args.length) { m.setAccessible(true); return m.invoke(null, args); }
        }
        throw new NoSuchMethodException(method);
    }

    public static void main(String[] a) throws Exception {
        // ---- phone link
        Link.Track t = new Link.Track();
        t.title = "Señorita 春"; t.artist = "Someone"; t.album = "Album"; t.app = "Player";
        t.playing = true; t.position = 1234; t.duration = 200_000;
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(wire);
        byte[] art = new byte[70_000];
        Arrays.fill(art, (byte) 7);
        Link.write(out, Link.TRACK, Link.encode(t));
        Link.write(out, Link.ART, art);
        Link.write(out, Link.COMMAND, new byte[]{Link.NEXT});
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(wire.toByteArray()));
        Link.Track r = Link.decode(Link.read(in).payload);
        check("track survives the trip", r.title.equals(t.title) && r.artist.equals("Someone") && r.playing && r.position == 1234 && r.duration == 200_000);
        check("art survives the trip", Arrays.equals(Link.read(in).payload, art));
        Link.Frame c = Link.read(in);
        check("command survives the trip", c.type == Link.COMMAND && c.payload[0] == Link.NEXT);
        check("negative length is refused", rejects(frame(1, -1, new byte[0])));
        check("huge length is refused", rejects(frame(2, Integer.MAX_VALUE, new byte[0])));
        check("cut-off frame is refused", rejects(frame(2, 100, new byte[10])));
        char[] longName = new char[5000];
        Arrays.fill(longName, 'x');
        t.title = new String(longName);
        t.artist = null;
        r = Link.decode(Link.encode(t));
        check("very long and missing names are safe", r.title.length() == 300 && r.artist.isEmpty());

        t.title = "x"; t.canSeek = true; t.mayBeSilent = false;
        byte[] now = Link.encode(t);
        r = Link.decode(now);
        check("seek support survives the trip", r.canSeek && !r.mayBeSilent);
        r = Link.decode(Arrays.copyOf(now, now.length - 1));
        check("a 1.0.0 phone still works", r.title.equals("x") && r.duration == 200_000 && !r.canSeek && !r.mayBeSilent);
        check("seek position survives the trip", Link.seekPosition(Link.seek(187_654)) == 187_654);
        check("negative seek becomes the start", Link.seekPosition(Link.seek(-5)) == 0);
        check("other commands are not seeks", Link.seekPosition(new byte[]{Link.NEXT}) == -1 && Link.seekPosition(new byte[]{Link.SEEK}) == -1);

        // ---- water: 2,000 ml between 8:00 and 22:00
        check("nothing expected before the day starts", (int) call("Water", "expected", 2000, 7 * 60, 8, 22) == 0);
        check("half expected halfway", (int) call("Water", "expected", 2000, 15 * 60, 8, 22) == 1000);
        check("all expected at the end", (int) call("Water", "expected", 2000, 23 * 60, 8, 22) == 2000);
        check("odd hours do not crash", (int) call("Water", "expected", 2000, 600, 12, 12) == 0);

        // ---- countdown
        check("same day is zero", (long) call("Countdowns", "daysBetween", "2026-12-30", "2026-12-30") == 0);
        check("across a new year", (long) call("Countdowns", "daysBetween", "2026-12-30", "2027-01-22") == 23);
        check("across a leap day", (long) call("Countdowns", "daysBetween", "2028-02-28", "2028-03-01") == 2);
        check("past dates are negative", (long) call("Countdowns", "daysBetween", "2027-01-01", "2026-12-30") == -2);

        // ---- time formatting
        check("timer rounds up", call("TimerState", "format", 59_001L, true).equals("01:00"));
        check("hours appear when needed", call("TimerState", "format", 3_661_000L, false).equals("1:01:01"));
        System.out.println(passed + " checks passed");
    }
}
