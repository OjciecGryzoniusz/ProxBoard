package space.calisil.proxboard;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.*;

final class PveClient {
    static final class HttpError extends IOException {
        final int code;
        HttpError(int code) { super("HTTP " + code); this.code = code; }
    }

    final String origin;
    final String pin;
    private volatile String ticket;
    private String challenge;
    private String account;
    private long issuedAt;
    private volatile boolean closed;

    PveClient(String origin, String pin) {
        this.origin = Address.normalize(origin);
        this.pin = pin;
    }

    JSONArray realms() throws Exception {
        try {
            return (JSONArray) request("/access/domains", null, false);
        } catch (SSLException error) {
            if (pin == null) throw Tls.inspect(origin);
            throw new IOException("Certyfikat uległ zmianie lub wygasł. Zweryfikuj serwer przed usunięciem zapamiętanego odcisku.");
        }
    }

    boolean login(String user, String password) throws Exception {
        account = user;
        return issue(password, null);
    }

    boolean secondFactor(String digits) throws Exception {
        if (challenge == null || !digits.matches("[0-9]{6,8}")) {
            throw new IOException("Wpisz kod jednorazowy TOTP.");
        }
        return issue("totp:" + digits, challenge);
    }

    private boolean issue(String secret, String responseTo) throws Exception {
        String body = "username=" + encode(account) + "&password=" + encode(secret);
        if (responseTo != null) body += "&tfa-challenge=" + encode(responseTo);
        JSONObject data = (JSONObject) request("/access/ticket", body, false);
        String value = data.getString("ticket");
        if (closed) throw new InterruptedIOException();
        if (value.startsWith("PVE:!tfa!")) {
            challenge = value;
            return false;
        }
        if (!value.startsWith("PVE:") || value.contains("\n") || value.contains("\r") || value.contains(";")
                || data.optInt("NeedTFA", 0) == 1) {
            throw new IOException("Serwer wymaga innej metody uwierzytelnienia.");
        }
        account = data.optString("username", account);
        challenge = null;
        ticket = value;
        issuedAt = System.nanoTime();
        return true;
    }

    JSONArray resources() throws Exception {
        if (ticket == null || closed) throw new HttpError(401);
        if (System.nanoTime() - issuedAt >= 70L * 60 * 1_000_000_000 && !issue(ticket, null)) {
            throw new HttpError(401);
        }
        return (JSONArray) get("/cluster/resources");
    }

    Object get(String path) throws Exception { return request(path, null, true); }

    void close() {
        closed = true;
        ticket = null;
        challenge = null;
    }

    private static String encode(String text) throws UnsupportedEncodingException {
        return URLEncoder.encode(text, "UTF-8");
    }

    private Object request(String path, String form, boolean authenticated) throws Exception {
        if (closed || Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        HttpsURLConnection c = (HttpsURLConnection) new URL(origin + "/api2/json" + path).openConnection(Proxy.NO_PROXY);
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(6000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept", "application/json");
            Tls.apply(c, pin);
            if (authenticated) {
                String current = ticket;
                if (current == null) throw new HttpError(401);
                c.setRequestProperty("Cookie", "PVEAuthCookie=" + current);
            }
            if (form != null) {
                byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
                finally { java.util.Arrays.fill(bytes, (byte) 0); }
            }
            int code = c.getResponseCode();
            if (code != 200) throw new HttpError(code);
            try (InputStream input = c.getInputStream()) {
                return new JSONObject(new String(read(input, 8 * 1024 * 1024), StandardCharsets.UTF_8)).get("data");
            }
        } finally { c.disconnect(); }
    }

    static byte[] read(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = input.read(buffer)) != -1) {
            if (n > limit - out.size()) throw new IOException("Zbyt duża odpowiedź serwera.");
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static String message(Exception ex, boolean signingIn) {
        if (ex instanceof HttpError) {
            int code = ((HttpError) ex).code;
            if (code == 401) return signingIn ? "Sprawdź login, hasło, domenę konta i kod 2FA." : "Sesja wygasła. Zaloguj się ponownie.";
            if (code == 403) return "Brak uprawnień do odczytu danych Proxmoxa.";
            if (code >= 300 && code < 400) return "Serwer przekierowuje połączenie. Podaj docelowy adres HTTPS.";
            if (code == 404) return "Nie znaleziono API Proxmoxa. Sprawdź adres i port.";
            return "Serwer odpowiedział kodem " + code + ".";
        }
        if (ex instanceof UnknownHostException) return "Nie odnaleziono serwera. Sprawdź adres i sieć Wi-Fi.";
        if (ex instanceof SSLException) return "Nie udało się zweryfikować połączenia TLS.";
        if (ex instanceof SocketTimeoutException) return "Serwer nie odpowiedział na czas.";
        if (ex instanceof SocketException) return "Nie można połączyć się z serwerem. Sprawdź sieć i port.";
        if (ex.getClass() == IOException.class || ex.getClass() == IllegalArgumentException.class) return ex.getMessage();
        return "Nieprawidłowa odpowiedź API. Sprawdź adres panelu Proxmoxa.";
    }
}
