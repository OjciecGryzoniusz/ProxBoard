"""Run local TCP/HTTPS availability checks with JDK, OpenSSL and an ephemeral test certificate."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import ssl
import subprocess
import tempfile
import threading

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main/java/space/calisil/proxboard"
seen = []


class Status(BaseHTTPRequestHandler):
    def do_GET(self):
        seen.append((self.path, self.headers.get("Cookie"), self.headers.get("Authorization"),
                     self.headers.get("CSRFPreventionToken")))
        code = int(self.path[1:])
        self.send_response(code)
        if code == 302:
            self.send_header("Location", "/204")
        self.end_headers()

    def log_message(self, fmt, *args):
        pass


def run(*args):
    subprocess.run(args, cwd=work, check=True)


with tempfile.TemporaryDirectory() as tmp:
    work = Path(tmp)
    subprocess.run(["python3", "-B", "tools/test_strings.py", str(work)], cwd=root, check=True)
    (work / "HealthCheck.java").write_text("""
package space.calisil.proxboard;
public class HealthCheck {
    public static void main(String[] args) {
        String address = "127.0.0.1:" + args[0];
        if(new Watch.Target("tcp", "tcp://" + address).check().bad) throw new AssertionError("TCP");
        if(args.length == 1) {
            Watch.Sample invalid = new Watch.Target("invalid", "https://" + address + "/200").check();
            if(!invalid.bad || invalid.value != -2) throw new AssertionError("Certificate check");
            return;
        }
        for(int code : new int[]{200,204,302,401,404,503}) {
            Watch.Sample s = new Watch.Target("status", "https://" + address + "/" + code).check();
            if(s.value != code || s.bad != (code >= 400) || s.ms < 0) throw new AssertionError(code);
        }
    }
}
""")
    run("java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8", "-d", ".",
        str(src / "Lang.java"), str(src / "Cluster.java"), str(src / "Watch.java"), "R.java", "HealthCheck.java")
    run("openssl", "req", "-new", "-x509", "-nodes", "-newkey", "ec",
        "-pkeyopt", "ec_paramgen_curve:prime256v1", "-days", "1",
        "-subj", "/CN=localhost", "-addext", "subjectAltName=IP:127.0.0.1",
        "-keyout", "ephemeral.key", "-out", "ephemeral.crt")
    run("keytool", "-importcert", "-noprompt", "-file", "ephemeral.crt",
        "-keystore", "fixture.jks", "-storepass", "fixture")
    with ThreadingHTTPServer(("127.0.0.1", 0), Status) as httpd:
        tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        tls.load_cert_chain(work / "ephemeral.crt", work / "ephemeral.key")
        httpd.socket = tls.wrap_socket(httpd.socket, server_side=True)
        thread = threading.Thread(target=httpd.serve_forever, daemon=True)
        thread.start()
        port = str(httpd.server_port)
        try:
            run("java", "-cp", ".", "space.calisil.proxboard.HealthCheck", port)
            run("java", "-Djavax.net.ssl.trustStore=fixture.jks", "-Djavax.net.ssl.trustStorePassword=fixture",
                "-cp", ".", "space.calisil.proxboard.HealthCheck", port, "trusted")
        finally:
            httpd.shutdown()
            thread.join()
    assert seen == [("/" + str(code), None, None, None) for code in (200, 204, 302, 401, 404, 503)], seen
    print("OK: TCP, certificate rejection, HTTPS codes, no redirects or PVE credentials")
