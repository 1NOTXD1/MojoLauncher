package git.artdeell.mojo.flame;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tiny polling chat client (no extra libraries). Talks to flame-chat-server over plain HTTP(S).
 * Polls every ~2s, and only while a chat/friends screen is open.
 */
public final class FlameChatClient {
    public interface Listener { void onUpdate(); }

    public static final class Msg {
        public long id;
        public String from = "", to = "", text = "";
    }

    public static final int ST_IDLE = 0, ST_CONNECTING = 1, ST_CONNECTED = 2, ST_ERROR = 3;

    private static final FlameChatClient INSTANCE = new FlameChatClient();
    public static FlameChatClient get() { return INSTANCE; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private final ArrayList<Msg> history = new ArrayList<>();
    private final HashSet<String> online = new HashSet<>();
    private final Object lock = new Object();
    private volatile long lastId;
    private volatile int state = ST_IDLE;
    private volatile boolean running;
    private Thread thread;
    private String server = "", user = "";

    private FlameChatClient() {}

    public List<Msg> history() { return history; }
    public Set<String> online() { return online; }
    public int state() { return state; }

    public void attach(Context c, Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
        ensureRunning(c.getApplicationContext());
    }

    public void detach(Listener l) {
        listeners.remove(l);
        if (listeners.isEmpty()) stop();
    }

    /** Call after the server/name changed. */
    public void restart(Context c) {
        stop();
        history.clear();
        online.clear();
        lastId = 0;
        server = ""; user = "";
        ensureRunning(c.getApplicationContext());
        fire();
    }

    private void ensureRunning(Context c) {
        String s = FlameSocial.getServer(c), u = FlameSocial.getUser(c);
        if (s.isEmpty() || !FlameSocial.validName(u)) { state = ST_IDLE; return; }
        if (running && s.equals(server) && u.equals(user)) return;
        stop();
        server = s; user = u;
        state = ST_CONNECTING;
        running = true;
        final String srv = s, usr = u;
        thread = new Thread(() -> loop(srv, usr), "flame-chat");
        thread.setDaemon(true);
        thread.start();
    }

    private void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) t.interrupt();
    }

    private void fire() {
        for (Listener l : new ArrayList<>(listeners)) l.onUpdate();
    }

    private void loop(String srv, String usr) {
        while (running) {
            try {
                String body = http("GET", srv + "/poll?user=" + URLEncoder.encode(usr, "UTF-8") + "&since=" + lastId, null);
                JSONObject o = new JSONObject(body);
                final ArrayList<Msg> got = new ArrayList<>();
                JSONArray arr = o.optJSONArray("msgs");
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.getJSONObject(i);
                    Msg msg = new Msg();
                    msg.id = m.optLong("id");
                    msg.from = m.optString("from");
                    msg.to = m.optString("to");
                    msg.text = m.optString("text");
                    got.add(msg);
                }
                final ArrayList<String> on = new ArrayList<>();
                JSONArray oa = o.optJSONArray("online");
                if (oa != null) for (int i = 0; i < oa.length(); i++) on.add(oa.getString(i));
                state = ST_CONNECTED;
                main.post(() -> {
                    for (Msg m : got) if (m.id > lastId) { history.add(m); lastId = m.id; }
                    online.clear();
                    online.addAll(on);
                    fire();
                });
            } catch (Exception e) {
                if (!running) return;
                state = ST_ERROR;
                main.post(this::fire);
            }
            try {
                synchronized (lock) { lock.wait(2000); }
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    public void send(Context c, String to, String text) {
        final String srv = FlameSocial.getServer(c), usr = FlameSocial.getUser(c);
        final String t = to == null ? "" : to;
        new Thread(() -> {
            try {
                JSONObject j = new JSONObject();
                j.put("from", usr);
                j.put("to", t);
                j.put("text", text);
                http("POST", srv + "/send", j.toString());
                synchronized (lock) { lock.notifyAll(); }
            } catch (Exception ignored) { }
        }, "flame-chat-send").start();
    }

    private static String http(String method, String url, String json) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestMethod(method);
            if (json != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = c.getOutputStream()) { os.write(json.getBytes("UTF-8")); }
            }
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }
}
