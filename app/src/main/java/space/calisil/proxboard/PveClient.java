package space.calisil.proxboard;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.*;

final class PveClient implements PveOps.Transport {
    static final class HttpError extends IOException {
        final int code;
        final String fields;
        HttpError(int code) { this(code,""); }
        HttpError(int code,String fields) { super("HTTP " + code); this.code=code; this.fields=fields; }
    }

    final String origin;
    final String pin;
    // Renew the cookie and its matching CSRF token as one unit.
    private static final class Session {
        final String ticket, csrf;
        Session(String ticket, String csrf) { this.ticket=ticket; this.csrf=csrf; }
    }
    private volatile Session session;
    private String challenge;
    private String account;
    String account() { return account; }
    private long issuedAt;
    private volatile long issuedWall;
    volatile boolean readOnly;

    // Called only after local authentication. Keep the TLS pin inside the sealed record.
    synchronized JSONObject snapshot() throws JSONException {
        Session current=session;
        if(closed || current==null) throw new IllegalStateException();
        return new JSONObject().put("origin",origin).put("pin",pin).put("user",account)
                .put("ticket",current.ticket).put("csrf",current.csrf).put("time",issuedWall);
    }

    long issued() { return issuedWall; }

    static PveClient resume(JSONObject record) throws Exception {
        PveClient c=new PveClient(record.getString("origin"),record.optString("pin",null));
        c.account=record.getString("user");
        c.issuedWall=record.getLong("time");
        long age=System.currentTimeMillis()-c.issuedWall;
        if(!AccessRules.fresh(age)) throw new HttpError(401);
        c.issuedAt=System.nanoTime()-age*1000000L;
        c.session=new Session(record.getString("ticket"),record.getString("csrf"));
        return c;
    }
    private volatile boolean closed;

    PveClient(String origin, String pin) {
        this.origin = Address.normalize(origin);
        this.pin = pin;
    }

    JSONArray realms() throws Exception {
        try {
            return (JSONArray) request("GET","/access/domains", null, false);
        } catch (SSLException error) {
            if (pin == null) throw Tls.inspect(origin);
            throw new IOException(Lang.s(R.string.the_certificate_changed_or_expired_verify));
        }
    }

    boolean login(String user, String password) throws Exception {
        account = user;
        return issue(password, null);
    }

    boolean secondFactor(String digits) throws Exception {
        if (challenge == null || !digits.matches("[0-9]{6,8}")) {
            throw new IOException(Lang.s(R.string.enter_the_one_time_totp_code));
        }
        return issue("totp:" + digits, challenge);
    }

    private boolean issue(String secret, String responseTo) throws Exception {
        String body = "username=" + encode(account) + "&password=" + encode(secret);
        if (responseTo != null) body += "&tfa-challenge=" + encode(responseTo);
        JSONObject data = (JSONObject) request("POST","/access/ticket", body, false);
        String value = data.getString("ticket");
        if (closed) throw new InterruptedIOException();
        if (value.startsWith("PVE:!tfa!")) {
            challenge = value;
            return false;
        }
        if (!value.startsWith("PVE:") || value.contains("\n") || value.contains("\r") || value.contains(";")
                || data.optInt("NeedTFA", 0) == 1) {
            throw new IOException(Lang.s(R.string.the_server_requires_a_different_authentication));
        }
        account = data.optString("username", account);
        challenge = null;
        String csrf=data.isNull("CSRFPreventionToken")?"":data.optString("CSRFPreventionToken");
        if (csrf.contains("\n") || csrf.contains("\r")) throw new IOException(Lang.s(R.string.invalid_csrf_token));
        synchronized(this) {
            if(closed) throw new InterruptedIOException();
            session = new Session(value,csrf);
            issuedAt = System.nanoTime();
            issuedWall = System.currentTimeMillis();
        }
        return true;
    }

    JSONArray resources() throws Exception {
        Session current=session;
        if (current == null || closed) throw new HttpError(401);
        if (System.nanoTime() - issuedAt >= 70L * 60 * 1_000_000_000 && !issue(current.ticket, null)) {
            throw new HttpError(401);
        }
        return (JSONArray) get("/cluster/resources");
    }

    public Object get(String path) throws Exception { return request("GET",path, null, true); }

    public Object write(String method,String path,java.util.Map<String,String> values) throws Exception {
        if(readOnly) throw new HttpError(403);
        if ("DELETE".equals(method)) {
            if(!values.isEmpty() || !path.matches("/nodes/[a-zA-Z0-9][a-zA-Z0-9_.-]*/(?:qemu|lxc)/[1-9][0-9]{2,8}"))
                throw new IllegalArgumentException(Lang.s(R.string.invalid_deletion_target));
        } else if (!"PUT".equals(method) && !"POST".equals(method)) throw new IllegalArgumentException();
        StringBuilder form=new StringBuilder();
        for (java.util.Map.Entry<String,String> entry:values.entrySet()) {
            if (form.length()>0) form.append('&');
            form.append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
        }
        return request(method,path,form.toString(),true);
    }

    synchronized void close() {
        closed = true;
        session = null;
        challenge = null;
    }

    private static String encode(String text) throws UnsupportedEncodingException {
        return URLEncoder.encode(text, "UTF-8");
    }

    private Object request(String method,String path, String form, boolean authenticated) throws Exception {
        if (closed || Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        HttpsURLConnection c = (HttpsURLConnection) new URL(origin + "/api2/json" + path).openConnection(Proxy.NO_PROXY);
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(6000);
            c.setReadTimeout(authenticated && form!=null ? 60000 : 10000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept", "application/json");
            Tls.apply(c, pin);
            if (authenticated) {
                Session current = session;
                if (current == null) throw new HttpError(401);
                c.setRequestProperty("Cookie", "PVEAuthCookie=" + current.ticket);
                if (form!=null) {
                    if (current.csrf.isEmpty()) throw new IOException(Lang.s(R.string.missing_csrf_token_sign_in_again));
                    c.setRequestProperty("CSRFPreventionToken", current.csrf);
                }
            }
            if ("DELETE".equals(method)) {
                c.setRequestMethod(method);
                c.setRequestProperty("Connection","close");
            } else if (form != null) {
                byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod(method);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
                finally { java.util.Arrays.fill(bytes, (byte) 0); }
            }
            int code = c.getResponseCode();
            if (code != 200) {
                // Expose field names only. A server may echo credentials in validation messages.
                String fields="";
                // On Android 8 disconnect() alone can leave a rejected login's error stream open.
                try (InputStream input=code>=400?c.getErrorStream():c.getInputStream()) {
                    if (code==400 && authenticated && input!=null) {
                        JSONObject errors=new JSONObject(new String(read(input,65536),StandardCharsets.UTF_8)).optJSONObject("errors");
                        if(errors!=null) for(java.util.Iterator<String> it=errors.keys();it.hasNext();) {
                            String key=it.next();
                            if(key.matches("[a-zA-Z0-9_-]{1,32}")) fields+=(fields.isEmpty()?"":", ")+key;
                        }
                    }
                } catch(Exception ignored) {}
                throw new HttpError(code, fields);
            }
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
            if (n > limit - out.size()) throw new IOException(Lang.s(R.string.the_server_response_is_too_large));
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static String message(Exception ex, boolean signingIn) {
        if (ex instanceof HttpError) {
            int code = ((HttpError) ex).code;
            if (code == 401) return signingIn ? Lang.s(R.string.check_your_username_password_login_realm) : Lang.s(R.string.session_expired_sign_in_again);
            if (code == 403) return Lang.s(R.string.this_account_does_not_have_permission);
            if (code == 400) {
                String fields=((HttpError) ex).fields;
                return fields.isEmpty()?Lang.s(R.string.proxmox_rejected_the_parameters_check_the):Lang.s(R.string.check_these_fields)+fields+".";
            }
            if (code == 409) return Lang.s(R.string.the_configuration_or_resource_state_changed);
            if (code == 501) return Lang.s(R.string.this_proxmox_version_does_not_support);
            if (code == 500) return Lang.s(R.string.proxmox_returned_http_500_check_the);
            if (code >= 300 && code < 400) return Lang.s(R.string.the_server_redirected_the_connection_enter);
            if (code == 404) return Lang.s(R.string.proxmox_resource_or_api_function_not);
            return Lang.s(R.string.the_server_returned_http) + code + ".";
        }
        if (ex instanceof UnknownHostException) return Lang.s(R.string.server_not_found_check_the_address);
        if (ex instanceof SSLException) return Lang.s(R.string.could_not_verify_the_tls_connection);
        if (ex instanceof SocketTimeoutException) return Lang.s(R.string.the_server_timed_out);
        if (ex instanceof SocketException) return Lang.s(R.string.cannot_connect_to_the_server_check);
        if (ex.getClass() == IOException.class || ex.getClass() == IllegalArgumentException.class) return ex.getMessage();
        return Lang.s(R.string.invalid_api_response_check_the_proxmox);
    }
}
