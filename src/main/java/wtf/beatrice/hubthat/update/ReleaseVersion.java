package wtf.beatrice.hubthat.update;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compares numeric release tags without mistaking older builds for updates. */
final class ReleaseVersion {
    private static final Pattern VERSION = Pattern.compile(
            "[vV]?([0-9]+(?:\\.[0-9]+)*)(?:-([0-9A-Za-z][0-9A-Za-z.-]*))?(?:\\+[0-9A-Za-z][0-9A-Za-z.-]*)?");

    private final int[] components;
    private final boolean prerelease;

    private ReleaseVersion(int[] components, boolean prerelease) {
        this.components = components;
        this.prerelease = prerelease;
    }

    static boolean isNewerStable(String tag, String installed) {
        ReleaseVersion remote = parse(tag);
        ReleaseVersion local = parse(installed);
        if (remote == null || remote.prerelease || local == null) return false;

        for (int i = 0; i < Math.max(remote.components.length, local.components.length); i++) {
            int difference = Integer.compare(remote.component(i), local.component(i));
            if (difference != 0) return difference > 0;
        }
        return local.prerelease;
    }

    private int component(int index) {
        return index < components.length ? components[index] : 0;
    }

    private static ReleaseVersion parse(String value) {
        if (value == null || value.length() > 128) return null;
        Matcher matcher = VERSION.matcher(value);
        if (!matcher.matches()) return null;
        String[] parts = matcher.group(1).split("\\.");
        int[] components = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) components[i] = Integer.parseInt(parts[i]);
        } catch (NumberFormatException ignored) {
            return null;
        }
        return new ReleaseVersion(components, matcher.group(2) != null);
    }
}
