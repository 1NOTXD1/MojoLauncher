package git.artdeell.mojo.flame;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Minimal Modrinth v2 client: search + one-tap install (with required dependencies). */
public final class ModrinthClient {
    private static final String BASE = "https://api.modrinth.com/v2";
    private static final String UA = "FlameLauncher/1.0 (discord: @_f_l_a_m_e)";

    private ModrinthClient() {}

    public static final class Hit {
        public String id = "", slug = "", title = "", desc = "", icon = "", author = "";
        public long downloads;
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    public static String dirFor(String type) {
        switch (type) {
            case "resourcepack": return "resourcepacks";
            case "shader": return "shaderpacks";
            default: return "mods";
        }
    }

    public static List<Hit> search(String query, String type, String gameVersion, String loader, int offset) throws Exception {
        JSONArray facets = new JSONArray();
        facets.put(new JSONArray().put("project_type:" + type));
        if (!gameVersion.isEmpty()) facets.put(new JSONArray().put("versions:" + gameVersion));
        if (type.equals("mod") && !loader.isEmpty()) facets.put(new JSONArray().put("categories:" + loader));
        String url = BASE + "/search?query=" + enc(query) + "&limit=20&offset=" + offset
                + "&index=" + (query.isEmpty() ? "downloads" : "relevance")
                + "&facets=" + enc(facets.toString());
        JSONObject o = new JSONObject(get(url));
        JSONArray arr = o.optJSONArray("hits");
        List<Hit> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject h = arr.getJSONObject(i);
            Hit x = new Hit();
            x.id = h.optString("project_id");
            x.slug = h.optString("slug");
            x.title = h.optString("title");
            x.desc = h.optString("description");
            x.icon = h.optString("icon_url");
            x.author = h.optString("author");
            x.downloads = h.optLong("downloads");
            out.add(x);
        }
        return out;
    }

    /** @return the installed file name */
    public static String install(File gameDir, String project, String type, String gameVersion,
                                 String loader, int depth) throws Exception {
        StringBuilder u = new StringBuilder(BASE + "/project/" + enc(project) + "/version?");
        if (!gameVersion.isEmpty()) u.append("game_versions=").append(enc(new JSONArray().put(gameVersion).toString())).append("&");
        if (type.equals("mod") && !loader.isEmpty()) u.append("loaders=").append(enc(new JSONArray().put(loader).toString()));
        JSONArray versions = new JSONArray(get(u.toString()));
        if (versions.length() == 0) throw new IOException("no compatible version");
        JSONObject v = versions.getJSONObject(0);
        JSONArray files = v.getJSONArray("files");
        if (files.length() == 0) throw new IOException("no files");
        JSONObject f = files.getJSONObject(0);
        for (int i = 0; i < files.length(); i++) {
            if (files.getJSONObject(i).optBoolean("primary")) { f = files.getJSONObject(i); break; }
        }
        File dir = new File(gameDir, dirFor(type));
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir.getName());
        String name = f.getString("filename").replaceAll("[\\\\/]", "_");
        File target = new File(dir, name);
        if (!target.exists()) download(f.getString("url"), target);

        if (type.equals("mod") && depth < 2) {
            JSONArray deps = v.optJSONArray("dependencies");
            if (deps != null) for (int i = 0; i < deps.length(); i++) {
                JSONObject d = deps.getJSONObject(i);
                String pid = d.optString("project_id", "");
                if ("required".equals(d.optString("dependency_type")) && !pid.isEmpty() && !"null".equals(pid)) {
                    try { install(gameDir, pid, type, gameVersion, loader, depth + 1); } catch (Exception ignored) { }
                }
            }
        }
        return name;
    }

    // ---------- http ----------
    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", UA);
        return c;
    }

    public static String get(String url) throws IOException {
        return new String(getBytes(url), "UTF-8");
    }

    public static byte[] getBytes(String url) throws IOException {
        HttpURLConnection c = open(url);
        try {
            if (c.getResponseCode() >= 400) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toByteArray();
            }
        } finally { c.disconnect(); }
    }

    private static void download(String url, File target) throws IOException {
        File tmp = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection c = open(url);
        try {
            if (c.getResponseCode() >= 400) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            if (!tmp.renameTo(target)) throw new IOException("rename failed");
        } finally {
            c.disconnect();
            if (tmp.exists()) //noinspection ResultOfMethodCallIgnored
                tmp.delete();
        }
    }
}
