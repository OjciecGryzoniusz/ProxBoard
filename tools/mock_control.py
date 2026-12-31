"""Stateful write fixture, in memory only. Never forwards anything to a PVE host."""
import re
import threading
from urllib.parse import parse_qs, unquote, urlsplit

G = 1024**3


class Problem(Exception):
    pass


class GuestFixture:
    def __init__(self, base):
        self.lock = threading.RLock()
        self.guests = {}
        self.tasks = {}
        self.nodes = {node: {"config": {"digest": "a"*40, "startall-onboot-delay": 10},
                            "dns": {"dns1": "192.0.2.1", "search": "example.org"},
                            "time": {"timezone": "UTC"}} for node in ("atlas","orion","vega")}
        for row in base:
            if "vmid" not in row:
                continue
            vmid = row["vmid"]
            cfg = dict(memory=4096, cores=4, digest=f"{vmid:040x}", ostype="debian")
            if row["type"] == "qemu":
                cfg.update(name=row["name"], sockets=1, scsi0=f"fast:vm-{vmid}-disk-0,size=128G",
                           ide2="local:iso/test.iso,media=cdrom", agent="enabled=1")
            else:
                cfg.update(hostname=row["name"], swap=512, rootfs=f"fast:subvol-{vmid}-disk-0,size=128G",
                           mp0="/srv/test,mp=/mnt/host",
                           net0="name=eth0,bridge=vmbr7,hwaddr=02:00:00:00:00:01,ip=dhcp,ip6=auto,type=veth")
            self.guests[vmid] = (dict(row), cfg)

    def resources(self, rows):
        with self.lock:
            rows = [r for r in rows if "vmid" not in r or r["vmid"] in self.guests]
            seen = set()
            for row in rows:
                if "vmid" in row:
                    seen.add(row["vmid"])
                    guest, cfg = self.guests[row["vmid"]]
                    row.update(status=guest["status"], name=guest["name"], maxmem=int(cfg["memory"])*1024**2,
                               maxcpu=int(cfg.get("cores", 8)), maxdisk=guest["maxdisk"])
            for i, (row, cfg) in self.guests.items():
                if i not in seen:
                    rows.append(dict(row))
        return rows

    def next_id(self):
        return next(i for i in range(100, 100000) if i not in self.guests)

    def task(self, node, action, vmid, fail=False):
        upid = f"UPID:{node}:00000001:00000002:{len(self.tasks):08X}:{action}:{vmid}:viewer@lab:"
        self.tasks[upid] = ["ERROR" if fail else "OK", 0]
        return upid

    def get(self, url, mode):
        path = unquote(urlsplit(url).path)
        with self.lock:
            if path == "/cluster/nextid":
                n = int(parse_qs(urlsplit(url).query).get("vmid", [self.next_id()])[0])
                if n in self.guests:
                    raise Problem(400)
                return n
            parts = path.split("/")
            if len(parts) < 4 or parts[1] != "nodes":
                raise Problem(404)
            node = parts[2]
            if len(parts)==4 and parts[3] in ("config","dns","time"):
                result=dict(self.nodes[node][parts[3]])
                if mode=="stale":
                    key={"config":"digest","time":"timezone","dns":"search"}[parts[3]]
                    result[key]="changed"
                return result
            if parts[3] == "tasks":
                if parts[-1] != "status" or parts[4] not in self.tasks:
                    raise Problem(404)
                task = self.tasks[parts[4]]
                task[1] += 1
                if task[1] == 1:
                    return dict(status="running")
                return dict(status="stopped", exitstatus=task[0])
            if parts[3] == "storage":
                if len(parts) == 4:
                    return [dict(storage="local", active=1, enabled=1, content="iso,vztmpl", avail=42*G),
                            dict(storage="fast", active=1, enabled=1, content="images,rootdir", avail=281*G),
                            dict(storage="offline", active=0, enabled=1, content="images,rootdir", avail=10*G)]
                if parts[4] != "local" or parts[-1] != "content":
                    raise Problem(404)
                if mode == "empty":
                    return []
                kind = parse_qs(urlsplit(url).query)["content"][0]
                vol = "local:iso/debian.iso" if kind == "iso" else "local:vztmpl/debian.tar.zst"
                return [dict(volid=vol, content=kind)]
            if parts[3] == "network":
                return [dict(iface="vmbr7", type="bridge", active=1), dict(iface="eno1", type="eth", active=1)]
            if len(parts) < 6 or not parts[4].isdigit():
                raise Problem(404)
            vmid = int(parts[4])
            if vmid not in self.guests:
                raise Problem(404)
            row, cfg = self.guests[vmid]
            if parts[3] != row["type"]:
                raise Problem(404)
            if path.endswith("/config"):
                if mode == "protected":
                    return dict(cfg, protection=1)
                if mode == "locked":
                    return dict(cfg, lock="backup")
                if mode == "stale":
                    return dict(cfg, digest="f"*40)
                return dict(cfg)
            if path.endswith("/status/current"):
                return dict(status="running" if mode=="running" else row["status"], qmpstatus=row.get("qmpstatus", row["status"]),
                            netin=4*G, netout=2*G, diskread=G, diskwrite=G//4,
                            ha=dict(managed=1 if mode == "ha" else 0))
            raise Problem(404)

    def write(self, method, path, data, mode):
        if mode == "denied":
            raise Problem(403)
        if "?" in path or "skiplock" in data or "force" in data:
            raise Problem(400)
        parts = path.split("/")
        if len(parts) < 4 or parts[1] != "nodes" or parts[2] not in ("atlas","orion","vega"):
            raise Problem(404)
        node, kind = parts[2:4]
        if kind in ("config","dns","time") and method=="PUT" and len(parts)==4:
            with self.lock:
                cfg=self.nodes[node][kind]
                if kind=="config":
                    if data.pop("digest",None)!=cfg["digest"] or mode=="changed":
                        raise Problem(409)
                    for key in data.pop("delete","").split(","):
                        cfg.pop(key,None)
                    if set(data)-{"description","wakeonlan","startall-onboot-delay","ballooning-target"}:
                        raise Problem(400)
                    cfg["digest"]=f"{int(cfg['digest'],16)+1:040x}"
                    cfg.update(data)
                elif kind=="time" and set(data)=={"timezone"}:
                    cfg.update(data)
                elif kind=="dns" and "search" in data and "dns1" in data and not set(data)-{"search","dns1","dns2","dns3"}:
                    self.nodes[node][kind]=dict(data)
                else:
                    raise Problem(400)
                return None
        if kind not in ("lxc", "qemu"):
            raise Problem(404)
        with self.lock:
            if len(parts) == 4 and method == "POST":
                if data.get("start") or data.get("force") or data.get("onboot"):
                    raise Problem(400)
                vmid = int(data["vmid"])
                vm = kind == "qemu"
                if vmid in self.guests or vmid < 100:
                    raise Problem(409)
                if vm:
                    if data.get("ide2") not in (None, "local:iso/debian.iso,media=cdrom"):
                        raise Problem(400)
                    if data.get("boot") != ("order=scsi0;ide2" if "ide2" in data else "order=scsi0"):
                        raise Problem(400)
                else:
                    if (len(data.pop("password","")) < 8 or data.get("unprivileged") != "1" or
                            data.get("ostemplate") != "local:vztmpl/debian.tar.zst"):
                        raise Problem(400)
                if "net0" in data and "bridge=vmbr7" not in data["net0"]:
                    raise Problem(400)
                disk = "scsi0" if vm else "rootfs"
                size = self.allocate(data, disk, vmid)
                cfg = dict(data, digest=f"{vmid:040x}")
                row = dict(type=kind, node=node, vmid=vmid, name=data["name" if vm else "hostname"],
                           status="stopped", cpu=0, maxcpu=int(data["cores"]), mem=0,
                           maxmem=int(data["memory"])*1024**2, maxdisk=size*G, disk=0, uptime=0)
                self.guests[vmid] = row, cfg
                return self.task(node, "create", vmid)
            vmid = int(parts[4])
            if vmid not in self.guests:
                raise Problem(404)
            row, cfg = self.guests[vmid]
            if row["node"] != node or row["type"] != kind:
                raise Problem(404)
            if method == "DELETE":
                if len(parts)!=5 or data or row["status"]!="stopped" or int(cfg.get("protection",0)) or mode in ("locked","ha","protected","running"):
                    raise Problem(400)
                if mode=="faildelete":
                    return self.task(node,"destroy",vmid,fail=True)
                del self.guests[vmid]
                return self.task(node,"destroy",vmid)
            if method == "POST" and len(parts) == 7 and parts[5] == "status":
                action = parts[6]
                if data or action not in ("start","shutdown","stop","reboot","reset","suspend","resume"):
                    raise Problem(400)
                if action == "reset" and kind != "qemu":
                    raise Problem(404)
                if mode == "failstop" and action == "stop":
                    return self.task(node, action, vmid, fail=True)
                if action == "suspend" and kind == "qemu":
                    row["qmpstatus"] = "paused"
                else:
                    row["status"] = "stopped" if action in ("stop","shutdown","suspend") else "running"
                    row.pop("qmpstatus", None)
                return self.task(node, action, vmid)
            if method != "PUT" or len(parts) != 6:
                raise Problem(404)
            if data.pop("digest", None) != cfg["digest"] or mode == "changed":
                raise Problem(409)
            if parts[5] == "config":
                for key in list(data):
                    if key in ("cores","memory","swap"):
                        int(data[key])
                    elif key == "cpulimit":
                        float(data[key])
                    elif re.fullmatch(r"(mp|scsi)\d+",key) and key not in cfg:
                        self.allocate(data, key, vmid)
                    elif key == "delete":
                        for item in data[key].split(","):
                            if item not in ("cores","tags","description","startup","nameserver","searchdomain"):
                                raise Problem(400)
                            cfg.pop(item,None)
                        data.pop(key)
                    elif key in ("description","tags","onboot","protection","startup","hostname","name","nameserver","searchdomain","net0"):
                        if key in ("name","hostname"):
                            row["name"]=data[key]
                        if key=="net0" and ("ip6=auto" not in data[key] or "hwaddr=02:00:00:00:00:01" not in data[key]):
                            raise Problem(400)
                    else:
                        raise Problem(400)
                cfg.update(data)
                result = None
            elif parts[5] == "resize":
                key, value = data["disk"], data["size"]
                if not re.fullmatch(r"\d+G", value) or key not in cfg:
                    raise Problem(400)
                old = re.search(r"size=(\d+)G",cfg[key])
                if not old or int(value[:-1]) <= int(old[1]):
                    raise Problem(400)
                cfg[key] = re.sub(r"size=\d+G", "size="+value, cfg[key])
                if key in ("rootfs","scsi0"):
                    row["maxdisk"] = int(value[:-1])*G
                result = self.task(node, "resize", vmid)
            else:
                raise Problem(404)
            cfg["digest"] = f"{int(cfg['digest'],16)+10000:040x}"
            return result

    @staticmethod
    def allocate(data, key, vmid):
        m = re.fullmatch(r"fast:(\d+)(,mp=/mnt/[\w.-]+)?", data[key])
        if not m or key.startswith("mp") != bool(m[2]):
            raise Problem(400)
        data[key] = f"fast:vm-{vmid}-{key},size={m[1]}G" + (m[2] or "")
        return int(m[1])
