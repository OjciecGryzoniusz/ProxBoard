package space.calisil.proxboard;

import java.net.URI;
import java.util.Locale;

final class Address {
    private Address() {}

    // Pasted HTTPS URLs keep their port. Bare LAN addresses default to PVE's 8006.
    static String normalize(String input) {
        String raw = input.trim();
        boolean explicit = raw.contains("://");
        if (raw.isEmpty() || raw.contains("\\") || raw.startsWith("//")) throw invalid();
        if (!explicit && raw.indexOf(':') != raw.lastIndexOf(':') && !raw.startsWith("[")) {
            raw = "[" + raw + "]";
        }
        URI uri;
        try {
            uri = URI.create(explicit ? raw : "https://" + raw);
        } catch (IllegalArgumentException ex) { throw invalid(); }
        String host = uri.getHost();
        int port = uri.getPort();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null || uri.getRawAuthority().endsWith(":") || host.contains("%")
                || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))
                || port == 0 || port > 65535) throw invalid();
        if (!explicit && port == -1 && (host.matches("[0-9.]+") || host.contains(":") || !host.contains("."))) {
            port = 8006;
        }
        if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]";
        return "https://" + host.toLowerCase(Locale.ROOT) + (port == -1 || port == 443 ? "" : ":" + port);
    }

    static String account(String login, String realm) {
        String value = login.trim();
        if (value.isEmpty() || value.startsWith("@") || value.endsWith("@") || value.matches(".*[\\s:/].*")) {
            throw new IllegalArgumentException("Sprawdź nazwę użytkownika.");
        }
        return value.contains("@") ? value : value + "@" + realm;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Podaj samą domenę lub adres IP z portem. Obsługiwane jest tylko HTTPS.");
    }
}
