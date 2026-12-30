package space.calisil.proxboard;

import java.util.regex.Pattern;

/** Only stable numeric tags and APKs published by this repository can be opened. */
final class Release {
    static final String REPO = "OjciecGryzoniusz/ProxBoard";
    static final String PAGE = "https://github.com/" + REPO + "/releases";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final Pattern TAG = Pattern.compile("v?[0-9]{1,9}\\.[0-9]{1,9}(?:\\.[0-9]{1,9})?");
    final String tag;
    final String version;
    final String notes;
    final String apk;

    Release(String tag, String notes, String candidate) {
        this.tag = tag;
        this.version = versionOf(tag);
        this.notes = notes;
        String expected = PAGE + "/download/" + tag + "/ProxBoard-" + version + ".apk";
        this.apk = expected.equals(candidate) ? expected : null;
    }

    static String versionOf(String tag) {
        if (tag == null || !TAG.matcher(tag).matches()) throw new IllegalArgumentException("Invalid tag");
        return tag.startsWith("v") ? tag.substring(1) : tag;
    }

    int compareToInstalled(String installed) {
        String[] remote = version.split("\\.");
        String[] local = versionOf(installed).split("\\.");
        for (int i=0;i<3;i++) {
            int a = i<remote.length ? Integer.parseInt(remote[i]) : 0;
            int b = i<local.length ? Integer.parseInt(local[i]) : 0;
            if (a!=b) return Integer.compare(a,b);
        }
        return 0;
    }

    static boolean due(long now, long last, long interval) {
        return last<=0 || now<last || now-last>=interval;
    }
}
