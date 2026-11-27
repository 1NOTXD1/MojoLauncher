package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Stores the player's own skin and cape picked from the device. Nothing is bundled. */
public final class SkinStore {
    private SkinStore() {}

    public static File skinFile(Context c) { return new File(c.getFilesDir(), "flame_skin.png"); }
    public static File capeFile(Context c) { return new File(c.getFilesDir(), "flame_cape.png"); }

    public static Bitmap load(File f) {
        if (!f.isFile()) return null;
        try { return BitmapFactory.decodeFile(f.getAbsolutePath()); } catch (Throwable t) { return null; }
    }

    /** @return true when the image was valid and stored. */
    public static boolean save(Context c, Uri uri, boolean cape) {
        Bitmap bmp = null;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            bmp = BitmapFactory.decodeStream(in);
            if (bmp == null) return false;
            int w = bmp.getWidth(), h = bmp.getHeight();
            boolean ok = cape
                    ? (w == 64 && h == 32) || (w == 22 && h == 17)
                    : (w == 64 && (h == 64 || h == 32));
            if (!ok) return false;
            File out = cape ? capeFile(c) : skinFile(c);
            try (FileOutputStream fo = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
            }
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }

    public static void reset(Context c) {
        //noinspection ResultOfMethodCallIgnored
        skinFile(c).delete();
        //noinspection ResultOfMethodCallIgnored
        capeFile(c).delete();
    }
}
