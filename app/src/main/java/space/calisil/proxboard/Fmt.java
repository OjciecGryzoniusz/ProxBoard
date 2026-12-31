package space.calisil.proxboard;

final class Fmt {
    private static final String[] UNITS = {"B", "KiB", "MiB", "GiB", "TiB", "PiB"};
    static String number(double value) {
        return String.format(Lang.locale(), "%.1f", value).replaceFirst("[,.]0$", "");
    }
    static String percent(double fraction) { return fraction < 0 ? "—" : number(fraction * 100) + "%"; }
    static double ratio(long used, long total) { return used < 0 || total <= 0 ? -1 : (double) used / total; }
    private static int unit(long bytes) {
        int i = 0;
        while (bytes >= 1024 && i < UNITS.length - 1) { bytes /= 1024; i++; }
        return i;
    }
    static String bytes(long value) {
        if (value < 0) return "—";
        int i = unit(value);
        return number(value / (double)(1L << (10 * i))) + " " + UNITS[i];
    }
    static String usage(long used, long max) {
        if (max <= 0) return "—";
        if (used < 0) return "— / " + bytes(max);
        int i = unit(max);
        double value = used / (double)(1L << (10 * i));
        String first = used > 0 && value < 0.1 ? bytes(used) : number(value);
        return first + " / " + bytes(max);
    }
    static String uptime(long seconds) {
        if (seconds < 0) return "—";
        if (seconds >= 86400) return seconds / 86400 + " d " + (seconds / 3600) % 24 + Lang.s(R.string.h);
        if (seconds > 3599) return seconds / 3600 + Lang.s(R.string.h_2) + (seconds / 60) % 60 + " min";
        return seconds / 60 + " min";
    }
    static String state(String raw) {
        switch (raw) {
            case "running": return Lang.s(R.string.running);
            case "online": return Lang.s(R.string.online);
            case "stopped": return Lang.s(R.string.off);
            case "offline": return Lang.s(R.string.offline);
            case "paused": return Lang.s(R.string.paused);
            case "available": return Lang.s(R.string.available);
            default: return Lang.s(R.string.no_data_3);
        }
    }
}
