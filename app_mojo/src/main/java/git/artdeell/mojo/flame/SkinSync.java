package git.artdeell.mojo.flame;

import android.app.Activity;
import android.widget.Toast;

import git.artdeell.mojo.R;
import git.artdeell.mojo.instances.Instance;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Makes the skin/cape picked in the launcher show up in the game (only for the local player).
 * It installs the CustomSkinLoader mod from Modrinth and drops the PNGs into its LocalSkin folder.
 */
public final class SkinSync {
    private SkinSync() {}

    public static boolean needed(Activity a) {
        return SkinStore.skinFile(a).isFile() || SkinStore.capeFile(a).isFile();
    }

    /** Always calls {@code launch} exactly once, on the UI thread. */
    public static void prepare(final Activity act, final Instance inst, final String username, final Runnable launch) {
        if (inst == null || username == null || username.isEmpty() || !needed(act)) { launch.run(); return; }
        final String loader = FlameInstanceInfo.loader(inst);
        if (loader.isEmpty()) {
            Toast.makeText(act, R.string.flame_skin_needs_loader, Toast.LENGTH_LONG).show();
            launch.run();
            return;
        }
        final File gameDir = inst.getGameDirectory();
        final String gv = FlameInstanceInfo.gameVersion(inst);
        final String safe = username.replaceAll("[^A-Za-z0-9_]", "_");
        new Thread(() -> {
            String error = null;
            try {
                File base = new File(gameDir, "CustomSkinLoader/LocalSkin");
                File skins = new File(base, "skins"), capes = new File(base, "capes");
                //noinspection ResultOfMethodCallIgnored
                skins.mkdirs();
                //noinspection ResultOfMethodCallIgnored
                capes.mkdirs();
                File skin = SkinStore.skinFile(act), cape = SkinStore.capeFile(act);
                if (skin.isFile()) copy(skin, new File(skins, safe + ".png"));
                if (cape.isFile()) copy(cape, new File(capes, safe + ".png"));
                if (!hasMod(gameDir)) {
                    act.runOnUiThread(() -> Toast.makeText(act, R.string.flame_skin_prep, Toast.LENGTH_SHORT).show());
                    ModrinthClient.install(gameDir, "customskinloader", "mod", gv, loader, 0);
                }
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final String err = error;
            act.runOnUiThread(() -> {
                if (err != null) Toast.makeText(act, act.getString(R.string.flame_skin_mod_failed, err), Toast.LENGTH_LONG).show();
                launch.run();
            });
        }, "flame-skin-sync").start();
    }

    private static boolean hasMod(File gameDir) {
        File[] files = new File(gameDir, "mods").listFiles();
        if (files == null) return false;
        for (File f : files) if (f.getName().toLowerCase(Locale.ROOT).contains("customskinloader")) return true;
        return false;
    }

    private static void copy(File from, File to) throws IOException {
        try (FileInputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
