package git.artdeell.mojo.flame;

import android.app.Activity;
import android.widget.Toast;

import org.json.JSONArray;

import git.artdeell.mojo.R;
import git.artdeell.mojo.instances.Instance;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Makes the skin/cape picked in the launcher show up in the game (only on this device).
 *  1. Skin: a tiny resource pack that replaces the default Steve/Alex skins. Works on every version,
 *     no mod needed (applies to offline/local accounts, which use the default skins).
 *  2. Skin + cape: on Fabric/Forge/NeoForge/Quilt the CustomSkinLoader mod is installed from Modrinth
 *     and the PNGs go into its LocalSkin folder (works for any account, and enables the cape).
 */
public final class SkinSync {
    private static final String PACK = "FlameSkin.zip";
    private static final String[] NAMES = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};

    private SkinSync() {}

    public static boolean needed(Activity a) {
        return SkinStore.skinFile(a).isFile() || SkinStore.capeFile(a).isFile();
    }

    /** Always calls {@code launch} exactly once, on the UI thread. */
    public static void prepare(final Activity act, final Instance inst, final String username,
                               final boolean microsoft, final Runnable launch) {
        if (inst == null) { launch.run(); return; }
        final File gameDir = inst.getGameDirectory();
        final String gv = FlameInstanceInfo.gameVersion(inst);
        final String loader = FlameInstanceInfo.loader(inst);
        final boolean hasSkin = SkinStore.skinFile(act).isFile(), hasCape = SkinStore.capeFile(act).isFile();
        new Thread(() -> {
            final List<Integer> messages = new ArrayList<>();
            String error = null;
            try {
                if (hasSkin) {
                    writePack(act, gameDir, gv);
                    enablePack(gameDir, gv);
                } else {
                    File pack = new File(gameDir, "resourcepacks/" + PACK);
                    if (pack.isFile()) //noinspection ResultOfMethodCallIgnored
                        pack.delete();
                }
                if (!loader.isEmpty() && username != null && !username.isEmpty() && (hasSkin || hasCape)) {
                    String safe = username.replaceAll("[^A-Za-z0-9_]", "_");
                    File base = new File(gameDir, "CustomSkinLoader/LocalSkin");
                    File skins = new File(base, "skins"), capes = new File(base, "capes");
                    //noinspection ResultOfMethodCallIgnored
                    skins.mkdirs();
                    //noinspection ResultOfMethodCallIgnored
                    capes.mkdirs();
                    if (hasSkin) copy(SkinStore.skinFile(act), new File(skins, safe + ".png"));
                    if (hasCape) copy(SkinStore.capeFile(act), new File(capes, safe + ".png"));
                    if (!hasMod(gameDir)) {
                        act.runOnUiThread(() -> Toast.makeText(act, R.string.flame_skin_prep, Toast.LENGTH_SHORT).show());
                        ModrinthClient.install(gameDir, "customskinloader", "mod", gv, loader, 0);
                    }
                } else if (hasCape) {
                    messages.add(R.string.flame_skin_needs_loader);
                } else if (hasSkin && microsoft) {
                    messages.add(R.string.flame_skin_ms_note);
                }
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final String err = error;
            act.runOnUiThread(() -> {
                for (int m : messages) Toast.makeText(act, m, Toast.LENGTH_LONG).show();
                if (err != null) Toast.makeText(act, act.getString(R.string.flame_skin_mod_failed, err), Toast.LENGTH_LONG).show();
                launch.run();
            });
        }, "flame-skin-sync").start();
    }

    // ---------- resource pack ----------
    private static int minor(String gv) {
        try { return Integer.parseInt(gv.split("\\.")[1]); } catch (Exception e) { return 21; }
    }

    private static int patch(String gv) {
        try { return Integer.parseInt(gv.split("\\.")[2]); } catch (Exception e) { return 0; }
    }

    static int packFormat(String gv) {
        if (gv == null || gv.isEmpty()) return 34;
        if (!gv.startsWith("1.")) return 90;            // yearly versions: best guess, supported_formats covers it
        int m = minor(gv), p = patch(gv);
        if (m < 13) return 3;
        if (m <= 14) return 4;
        if (m == 15) return 5;
        if (m == 16) return p >= 2 ? 6 : 5;
        if (m == 17) return 7;
        if (m == 18) return 8;
        if (m == 19) return p >= 4 ? 13 : (p == 3 ? 12 : 9);
        if (m == 20) return p >= 5 ? 32 : (p >= 3 ? 22 : (p == 2 ? 18 : 15));
        if (m == 21) return p >= 11 ? 75 : (p >= 9 ? 69 : (p >= 7 ? 64 : (p >= 6 ? 63 : (p >= 5 ? 55 : (p >= 4 ? 46 : (p >= 2 ? 42 : 34))))));
        return 80;
    }

    private static void writePack(Activity act, File gameDir, String gv) throws IOException {
        File dir = new File(gameDir, "resourcepacks");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create resourcepacks");
        byte[] skin = readAll(SkinStore.skinFile(act));
        int fmt = packFormat(gv);
        String meta = "{\"pack\":{\"pack_format\":" + fmt + ",\"supported_formats\":[1,999],\"min_format\":1,\"max_format\":999,"
                + "\"description\":\"Flame skin (made by the launcher)\"}}";
        File out = new File(dir, PACK);
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            put(z, "pack.mcmeta", meta.getBytes(StandardCharsets.UTF_8));
            put(z, "assets/minecraft/textures/entity/steve.png", skin);
            put(z, "assets/minecraft/textures/entity/alex.png", skin);
            for (String kind : new String[]{"wide", "slim"})
                for (String n : NAMES) put(z, "assets/minecraft/textures/entity/player/" + kind + "/" + n + ".png", skin);
        }
    }

    private static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(data);
        z.closeEntry();
    }

    private static void enablePack(File gameDir, String gv) throws Exception {
        boolean legacy = gv != null && gv.startsWith("1.") && minor(gv) < 13;
        String entry = legacy ? PACK : "file/" + PACK;
        File opt = new File(gameDir, "options.txt");
        List<String> lines = opt.isFile() ? new ArrayList<>(Files.readAllLines(opt.toPath(), StandardCharsets.UTF_8)) : new ArrayList<String>();
        boolean done = false, doneIncompat = false;
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            if (l.startsWith("resourcePacks:")) {
                lines.set(i, "resourcePacks:" + withEntry(l.substring("resourcePacks:".length()), entry));
                done = true;
            } else if (!legacy && l.startsWith("incompatibleResourcePacks:")) {
                lines.set(i, "incompatibleResourcePacks:" + withEntry(l.substring("incompatibleResourcePacks:".length()), entry));
                doneIncompat = true;
            }
        }
        if (!done) lines.add("resourcePacks:" + (legacy ? "[\"" + entry + "\"]" : "[\"vanilla\",\"" + entry + "\"]"));
        if (!legacy && !doneIncompat) lines.add("incompatibleResourcePacks:[\"" + entry + "\"]");
        Files.write(opt.toPath(), lines, StandardCharsets.UTF_8);
    }

    private static String withEntry(String json, String entry) {
        try {
            JSONArray arr = new JSONArray(json.trim());
            for (int i = 0; i < arr.length(); i++) if (entry.equals(arr.optString(i))) return arr.toString();
            arr.put(entry);
            return arr.toString();
        } catch (Exception e) {
            return "[\"vanilla\",\"" + entry + "\"]";
        }
    }

    // ---------- helpers ----------
    private static boolean hasMod(File gameDir) {
        File[] files = new File(gameDir, "mods").listFiles();
        if (files == null) return false;
        for (File f : files) if (f.getName().toLowerCase(Locale.ROOT).contains("customskinloader")) return true;
        return false;
    }

    private static byte[] readAll(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    private static void copy(File from, File to) throws IOException {
        try (FileOutputStream out = new FileOutputStream(to)) { out.write(readAll(from)); }
    }
}
