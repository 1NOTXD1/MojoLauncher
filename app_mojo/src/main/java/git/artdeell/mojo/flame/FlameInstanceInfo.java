package git.artdeell.mojo.flame;

import git.artdeell.mojo.instances.Instance;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the Minecraft version and mod loader out of an instance's version id. */
public final class FlameInstanceInfo {
    private static final Pattern TOKEN = Pattern.compile("(?<![\\d.])(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?![\\d.])");

    private FlameInstanceInfo() {}

    public static String gameVersion(Instance inst) {
        if (inst == null || inst.versionId == null) return "";
        Matcher m = TOKEN.matcher(inst.versionId);
        while (m.find()) {
            int major = Integer.parseInt(m.group(1));
            int minor = Integer.parseInt(m.group(2));
            boolean classic = major == 1 && minor >= 7 && minor <= 40;   // 1.7 .. 1.40
            boolean yearly = major >= 25 && major <= 99;                  // 26.3 style versions
            if (classic || yearly) return m.group(0);
        }
        return "";
    }

    public static String loader(Instance inst) {
        if (inst == null || inst.versionId == null) return "";
        String l = inst.versionId.toLowerCase(Locale.ROOT);
        if (l.contains("neoforge")) return "neoforge";
        if (l.contains("forge")) return "forge";
        if (l.contains("quilt")) return "quilt";
        if (l.contains("fabric")) return "fabric";
        return "";
    }
}
