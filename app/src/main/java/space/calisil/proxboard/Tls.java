package space.calisil.proxboard;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.security.*;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Locale;
import javax.net.ssl.*;

/** Local certificate exception scoped to a confirmed origin and leaf fingerprint. */
final class Tls {
    private Tls() {}

    static final class Untrusted extends IOException {
        final String fingerprint;
        Untrusted(String value) {
            super("Certyfikat nie jest zaufany.");
            fingerprint = value;
        }
    }

    private static String fingerprint(X509Certificate certificate) throws CertificateException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
            StringBuilder result = new StringBuilder();
            for (byte b : digest) {
                if (result.length() > 0) result.append(':');
                result.append(String.format(Locale.ROOT, "%02X", b & 255));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) { throw new CertificateException(e); }
    }

    private static final class LeafTrust implements X509TrustManager {
        final String expected;
        String presented;
        LeafTrust(String expected) { this.expected = expected; }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("Client certificate rejected");
        }
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            if (chain == null || chain.length == 0) throw new CertificateException("Missing certificate");
            chain[0].checkValidity();
            presented = fingerprint(chain[0]);
            if (expected == null || !expected.equals(presented)) throw new CertificateException("Unverified certificate");
        }
    }

    private static SSLSocketFactory factory(LeafTrust trust) throws IOException {
        try {
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new TrustManager[] { trust }, null);
            return ctx.getSocketFactory();
        } catch (GeneralSecurityException ex) { throw new IOException(ex); }
    }

    // Only during setup. Abort during TLS certificate validation, before any HTTP request.
    static Untrusted inspect(String origin) throws IOException {
        URL url = new URL(origin);
        int port = url.getPort() < 0 ? 443 : url.getPort();
        LeafTrust capture = new LeafTrust(null);
        try (Socket tcp = new Socket()) {
            tcp.connect(new InetSocketAddress(url.getHost(), port), 6000);
            try (SSLSocket ssl = (SSLSocket) factory(capture).createSocket(tcp, url.getHost(), port, true)) {
                ssl.setSoTimeout(6000);
                ssl.startHandshake();
            }
        } catch (IOException ignored) {
            if (capture.presented != null) return new Untrusted(capture.presented);
        }
        throw new IOException("Nie udało się potwierdzić ważności certyfikatu. Sprawdź datę tabletu i serwera.");
    }

    static void apply(HttpsURLConnection connection, String pin) throws IOException {
        if (pin == null) return; // Normal system chain and hostname validation.
        String host = connection.getURL().getHost();
        connection.setSSLSocketFactory(factory(new LeafTrust(pin)));
        connection.setHostnameVerifier((name, session) -> {
            try {
                X509Certificate leaf = (X509Certificate) session.getPeerCertificates()[0];
                leaf.checkValidity();
                return host.equalsIgnoreCase(name) && pin.equals(fingerprint(leaf));
            } catch (CertificateException | SSLException ex) { return false; }
        });
    }
}
