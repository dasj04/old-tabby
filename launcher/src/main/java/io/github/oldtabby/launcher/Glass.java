package io.github.oldtabby.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Prepares the three wallpaper copies that all glass is made from.
 *
 * Android 5 has no live blur, and this class of GPU could not afford one. Instead the wallpaper
 * is blurred once, at a quarter of its size, and every panel simply draws its own window onto
 * that copy. It costs about as much as drawing a picture, so panels can move freely.
 */
final class Glass {
    static final String[] BUILT_IN = {"dusk", "lagoon", "ember", "aurora", "orchid", "graphite"};

    /** Full size, softly blurred and strongly blurred. */
    static Bitmap wall, lens, frost;
    /** Average brightness of the frosted copy, 0 to 1, for choosing readable text. */
    static float brightness = .4f;
    private static String loaded = "";

    private Glass() {}

    static String current() { return Store.get("wallpaper", BUILT_IN[0]); }
    static File photo(Context c) { return new File(c.getFilesDir(), "wallpaper.jpg"); }

    /** Loads the chosen wallpaper. Safe to call often; does nothing when it is already loaded. */
    static void load(Context c, int w, int h) {
        String key = current() + w + "x" + h + (current().equals("photo") ? photo(c).lastModified() : 0);
        if (wall != null && key.equals(loaded)) return;
        Bitmap src = null;
        try {
            if (current().equals("photo")) {
                src = BitmapFactory.decodeFile(photo(c).getPath());
            } else {
                try (InputStream in = c.getAssets().open("wallpapers/" + current() + ".jpg")) {
                    src = BitmapFactory.decodeStream(in);
                }
            }
        } catch (IOException missing) { /* handled just below */ }
        if (src == null) {
            src = Bitmap.createBitmap(16, 10, Bitmap.Config.ARGB_8888);
            src.eraseColor(0xFF2B3350);
        }
        wall = cover(src, w, h);
        lens = blur(scaled(wall, w / 3, h / 3), 2, 1.12f, 6);
        frost = blur(scaled(wall, w / 4, h / 4), 9, 1.35f, 10);
        Bitmap dot = Bitmap.createScaledBitmap(frost, 1, 1, true);
        brightness = IconButton.lum(dot.getPixel(0, 0));
        loaded = key;
    }

    static Bitmap thumbnail(Context c, String name, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;
        try {
            Bitmap b;
            if (name.equals("photo")) {
                b = BitmapFactory.decodeFile(photo(c).getPath(), o);
            } else {
                try (InputStream in = c.getAssets().open("wallpapers/" + name + ".jpg")) {
                    b = BitmapFactory.decodeStream(in, null, o);
                }
            }
            return b == null ? null : cover(b, w, h);
        } catch (IOException e) {
            return null;
        }
    }

    /** Copies a picked photo into the app, already cropped to the screen, so loading stays cheap. */
    static void importPhoto(Context c, Uri uri, int w, int h) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        if (o.outWidth <= 0) throw new IOException("Not a picture");
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap b;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            b = BitmapFactory.decodeStream(in, null, o);
        }
        if (b == null) throw new IOException("Not a picture");
        try (FileOutputStream out = new FileOutputStream(photo(c))) {
            cover(b, w, h).compress(Bitmap.CompressFormat.JPEG, 92, out);
        }
    }

    private static Bitmap cover(Bitmap src, int w, int h) {
        if (src.getWidth() == w && src.getHeight() == h) return src;
        float k = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate((w - src.getWidth() * k) / 2, (h - src.getHeight() * k) / 2);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private static Bitmap scaled(Bitmap b, int w, int h) {
        // Halving first avoids the sparkle that one big bilinear step leaves behind.
        Bitmap half = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
        Bitmap out = Bitmap.createScaledBitmap(half, Math.max(1, w), Math.max(1, h), true);
        return out.isMutable() && out != b ? out : out.copy(Bitmap.Config.ARGB_8888, true);
    }

    /** Three box blurs are close to a Gaussian. Saturation and lift stop glass looking grey. */
    static Bitmap blur(Bitmap b, int radius, float saturation, int lift) {
        int w = b.getWidth(), h = b.getHeight();
        int[] a = new int[w * h], t = new int[w * h];
        b.getPixels(a, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) {
            box(a, t, w, h, radius);
            box(t, a, h, w, radius);
        }
        for (int i = 0; i < a.length; i++) {
            int r = a[i] >> 16 & 255, g = a[i] >> 8 & 255, bl = a[i] & 255;
            float l = .3f * r + .59f * g + .11f * bl;
            a[i] = 0xFF000000 | clamp(l + (r - l) * saturation + lift) << 16
                    | clamp(l + (g - l) * saturation + lift) << 8 | clamp(l + (bl - l) * saturation + lift);
        }
        b.setPixels(a, 0, w, 0, 0, w, h);
        return b;
    }

    private static int clamp(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    /** Blurs along rows and writes the result turned on its side, so two passes cover both axes. */
    private static void box(int[] in, int[] out, int w, int h, int r) {
        int n = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int p = in[row + Math.max(0, Math.min(w - 1, i))];
                sr += p >> 16 & 255; sg += p >> 8 & 255; sb += p & 255;
            }
            for (int x = 0; x < w; x++) {
                out[x * h + y] = 0xFF000000 | sr / n << 16 | sg / n << 8 | sb / n;
                int add = in[row + Math.min(w - 1, x + r + 1)], sub = in[row + Math.max(0, x - r)];
                sr += (add >> 16 & 255) - (sub >> 16 & 255);
                sg += (add >> 8 & 255) - (sub >> 8 & 255);
                sb += (add & 255) - (sub & 255);
            }
        }
    }
}
