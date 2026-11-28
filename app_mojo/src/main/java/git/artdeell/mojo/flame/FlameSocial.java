package git.artdeell.mojo.flame;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Local storage for chat server, chat name and the friends list. */
public final class FlameSocial {
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private FlameSocial() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("flame_social", Context.MODE_PRIVATE);
    }

    public static boolean validName(String n) { return n != null && NAME.matcher(n).matches(); }

    public static String getServer(Context c) { return sp(c).getString("server", ""); }

    public static void setServer(Context c, String s) {
        s = s == null ? "" : s.trim();
        if (!s.isEmpty() && !s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        sp(c).edit().putString("server", s).apply();
    }

    public static String getUser(Context c) { return sp(c).getString("user", ""); }
    public static void setUser(Context c, String u) { sp(c).edit().putString("user", u == null ? "" : u.trim()).apply(); }

    public static boolean isConfigured(Context c) { return !getServer(c).isEmpty() && validName(getUser(c)); }

    public static List<String> getFriends(Context c) {
        List<String> out = new ArrayList<>();
        String raw = sp(c).getString("friends", "");
        if (!raw.isEmpty()) for (String s : raw.split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    private static void save(Context c, List<String> l) {
        sp(c).edit().putString("friends", android.text.TextUtils.join("\n", l)).apply();
    }

    /** @return false if it already exists */
    public static boolean addFriend(Context c, String name) {
        List<String> l = getFriends(c);
        for (String s : l) if (s.equalsIgnoreCase(name)) return false;
        l.add(name);
        save(c, l);
        return true;
    }

    public static void removeFriend(Context c, String name) {
        List<String> l = getFriends(c);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).equalsIgnoreCase(name)) l.remove(i);
        save(c, l);
    }
}
