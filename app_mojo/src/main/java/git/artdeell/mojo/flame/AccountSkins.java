package git.artdeell.mojo.flame;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;

/** Downloads the real skin/cape of a Microsoft account so the launcher player matches the game. */
public final class AccountSkins {
    private static final long MIN_INTERVAL = 100_000L; // session server is rate limited
    private static final Map<String, Long> LAST = new HashMap<>();
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private AccountSkins() {}

    public static File skinFile(Context c, String uuid) { return new File(c.getCacheDir(), "flame_acc_skin_" + uuid + ".png"); }
    public static File capeFile(Context c, String uuid) { return new File(c.getCacheDir(), "flame_acc_cape_" + uuid + ".png"); }

    public static void refresh(final Context ctx, final String uuid, final Runnable changed) {
        if (uuid == null || uuid.length() < 32 || uuid.startsWith("00000000")) return;
        final Context c = ctx.getApplicationContext();
        synchronized (LAST) {
            Long t = LAST.get(uuid);
            long now = System.currentTimeMillis();
            if (t != null && now - t < MIN_INTERVAL) return;
            LAST.put(uuid, now);
        }
        new Thread(() -> {
            try {
                String body = ModrinthClient.get("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid.replace("-", ""));
                JSONArray props = new JSONObject(body).getJSONArray("properties");
                for (int i = 0; i < props.length(); i++) {
                    JSONObject p = props.getJSONObject(i);
                    if (!"textures".equals(p.optString("name"))) continue;
                    String json = new String(Base64.decode(p.getString("value"), Base64.DEFAULT), "UTF-8");
                    JSONObject tex = new JSONObject(json).getJSONObject("textures");
                    boolean did = false;
                    did |= fetch(tex.optJSONObject("SKIN"), skinFile(c, uuid));
                    did |= fetch(tex.optJSONObject("CAPE"), capeFile(c, uuid));
                    if (did && changed != null) UI.post(changed);
                }
            } catch (Exception ignored) { }
        }, "flame-acc-skin").start();
    }

    private static boolean fetch(JSONObject o, File target) {
        try {
            if (o == null) { //noinspection ResultOfMethodCallIgnored
                target.delete(); return false; }
            String url = o.optString("url", "").replace("http://", "https://");
            if (url.isEmpty()) return false;
            byte[] data = ModrinthClient.getBytes(url);
            try (FileOutputStream out = new FileOutputStream(target)) { out.write(data); }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
