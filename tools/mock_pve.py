"""Loopback-only PVE fixture. Use adb reverse tcp:8006 tcp:8006 on a test device."""
import argparse
import json
import math
import ssl
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs
from mock_control import GuestFixture, Problem

G = 1024**3


def resources(mode):
    rows = []
    hosts = ["atlas", "orion"]
    if mode == "add":
        hosts.append("vega")
    if mode == "remove":
        hosts.pop()
    for i, node in enumerate(hosts):
        rows.append(dict(type="node", node=node, status="online", cpu=0.16 + i * 0.1,
                         maxcpu=8 * (i + 1), mem=(6 + i * 4)*G, maxmem=16*G, uptime=482100))
        for store, size, used, shared in (("local", 64, 18, 0), ("fast", 512, 231, 0), ("shared-nas", 2048, 663, 1)):
            rows.append(dict(type="storage", node=node, storage=store, shared=shared, status="available",
                             maxdisk=size*G, disk=used*G))
    for i, name in enumerate(["immich", "vaultwarden", "minecraft", "grafana", "debian", "jellyfin", "nextcloud", "alpine"]):
        node = hosts[i % len(hosts)]
        rows.append(dict(type="qemu" if i in (2,4,7) else "lxc", name=name, node=node, vmid=101+i,
                         status="running" if i!=4 else "stopped", cpu=0.12 + i*.04 + .1*math.sin(time.time()/3+i),
                         maxcpu=4, mem=G*(i+1)//2, maxmem=4*G, disk=G*(i+1)*8, maxdisk=128*G, uptime=73400))
    return rows


class Handler(BaseHTTPRequestHandler):
    def mode(self):
        return args.state.read_text().strip() if args.state.exists() else ""

    def reply(self, obj, code=200):
        body = json.dumps({"data": obj}).encode()
        self.send_response(code)
        self.send_header("Content-Type","application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_PUT(self):
        return self.change("PUT")

    def do_DELETE(self):
        return self.change("DELETE")

    def change(self, method):
        if self.headers.get("Cookie") != "PVEAuthCookie=PVE:viewer:fixture" or self.mode()=="expired":
            return self.reply(None,401)
        if self.headers.get("CSRFPreventionToken") != "dummy":
            return self.reply(None,403)
        form = parse_qs(self.rfile.read(int(self.headers.get("Content-Length",0))).decode(),keep_blank_values=True)
        try:
            data = fixture.write(method,self.path.removeprefix("/api2/json"),{k:v[0] for k,v in form.items()},self.mode())
        except Problem as ex:
            return self.reply(None,ex.args[0])
        except (ValueError, KeyError, IndexError):
            return self.reply(None,400)
        self.reply(data)

    def do_POST(self):
        if self.path != "/api2/json/access/ticket":
            return self.change("POST")
        form = parse_qs(self.rfile.read(int(self.headers["Content-Length"])).decode())
        user = form.get("username", [""])[0]
        password = form.get("password", [""])[0]
        if user not in ("viewer@pam", "viewer@pve", "viewer@lab"):
            return self.reply(None,401)
        if password == "demo" and self.mode() == "totp":
            return self.reply({"ticket":"PVE:!tfa!fixture","username":user})
        if password == "totp:123456" and form.get("tfa-challenge") == ["PVE:!tfa!fixture"]:
            password = "demo"
        if password not in ("demo", "PVE:viewer:fixture", "a& +#=?!"):
            return self.reply(None,401)
        self.reply({"username":user, "ticket":"PVE:viewer:fixture", "CSRFPreventionToken":"" if self.mode()=="nocsrf" else "dummy"})

    def do_GET(self):
        path = self.path.split("?",1)[0].removeprefix("/api2/json")
        mode = self.mode()
        if path == "/access/domains":
            return self.reply([dict(realm="pam",type="pam",default=1), dict(realm="pve",type="pve"),dict(realm="lab",type="ldap")])
        if self.headers.get("Cookie") != "PVEAuthCookie=PVE:viewer:fixture" or mode == "expired":
            return self.reply(None,401)
        if mode == "down":
            return self.reply(None,503)
        if path == "/cluster/resources":
            return self.reply(fixture.resources(resources(mode)))
        if path.startswith("/cluster/nextid") or path.endswith(("/config","/status/current","/network","/time","/dns")) or "/storage" in path or "/tasks/" in path:
            try:
                return self.reply(fixture.get(self.path.removeprefix("/api2/json"),mode))
            except Problem as ex:
                return self.reply(None,ex.args[0])
        if path.endswith("/status"):
            return self.reply(dict(cpuinfo=dict(model="AMD Ryzen 5 5600G",cores=6,sockets=1,mhz=3650),
                                   loadavg=["1.15","0.85","0.76"],swap=dict(total=4*G,used=G//4),pveversion="PVE test"))
        if path.endswith("/rrddata"):
            return self.reply([dict(cpu=.25+.11*math.sin(i/2)+.08*math.sin(i*2),mem=G*(12+math.cos(i/3))/7,maxmem=4*G)
                               for i in range(60)])
        if path.endswith("/disks/list"):
            return self.reply([dict(devpath="/dev/sda",size=512*G,health="PASSED",model="SSD",wearout=4)])
        if path.endswith("/agent/get-fsinfo"):
            return self.reply(dict(result=[{"mountpoint":"/","used-bytes":23*G,"total-bytes":126*G}]))
        if path.endswith("/agent/network-get-interfaces"):
            return self.reply(dict(result=[{"name":"ens18","ip-addresses":[{"ip-address":"192.0.2.41"}]}]))
        if path.endswith(("/network","/interfaces")):
            return self.reply([dict(name="eth0",inet="192.0.2.17/24")])
        self.reply(None,404)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--cert", required=True)
    parser.add_argument("--key", required=True)
    parser.add_argument("--state", type=Path, default=Path("build/fixture-mode"))
    args = parser.parse_args()
    fixture = GuestFixture(resources(""))
    httpd = ThreadingHTTPServer(("127.0.0.1",8006),Handler)
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    tls.load_cert_chain(args.cert,args.key)
    httpd.socket = tls.wrap_socket(httpd.socket,server_side=True)
    httpd.serve_forever()
