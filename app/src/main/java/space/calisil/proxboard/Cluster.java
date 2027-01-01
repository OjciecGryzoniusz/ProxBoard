package space.calisil.proxboard;

import java.util.*;

/** One atomic snapshot. Node membership comes exclusively from PVE node records. */
final class Cluster {
    static final class Item {
        final String type, node, name, status, tags;
        final int vmid;
        final double cpu;
        final long cpus, ram, ramMax, disk, diskMax, uptime;
        final boolean shared;

        Item(String type, String node, String name, int vmid, String status, boolean shared,
             double cpu, long cpus, long ram, long ramMax, long disk, long diskMax, long uptime) {
            this(type,node,name,vmid,status,shared,cpu,cpus,ram,ramMax,disk,diskMax,uptime,"");
        }
        Item(String type, String node, String name, int vmid, String status, boolean shared,
             double cpu, long cpus, long ram, long ramMax, long disk, long diskMax, long uptime, String tags) {
            this.tags = tags;
            this.type = type;
            this.node = node;
            this.vmid = vmid;
            this.name = name;
            this.status = status;
            this.shared = shared;
            this.cpu = cpu;
            this.cpus = cpus;
            this.ram = ram;
            this.ramMax = ramMax;
            this.disk = disk;
            this.diskMax = diskMax;
            this.uptime = uptime;
        }
        boolean host() { return "node".equals(type); }
        boolean vm() { return "qemu".equals(type); }
        boolean live() { return "online".equals(status) || "running".equals(status); }
        String id() { return type + "/" + (host() ? node : vmid); }
        String label() { return host() ? Lang.s(R.string.node) : (vm() ? "VM " : "CT ") + vmid; }
        String path() { return "/nodes/" + node + (host() ? "" : "/" + type + "/" + vmid); }
    }

    final List<Item> nodes = new ArrayList<>();
    final List<Item> guests = new ArrayList<>();
    final Map<String,List<Item>> storage = new HashMap<>();

    Cluster(List<Item> items) {
        for (Item item : items) {
            if (!item.node.matches("[a-zA-Z0-9][a-zA-Z0-9._-]*")) continue;
            switch (item.type) {
                case "node":
                    if (!hasNode(item.node)) nodes.add(item);
                    break;
                case "lxc":
                case "qemu":
                    if (item.vmid > 0) guests.add(item);
                    break;
                case "storage":
                    storage.computeIfAbsent(item.node, k -> new ArrayList<>()).add(item);
                    break;
            }
        }
        Comparator<Item> byName = (a,b) -> a.name.compareToIgnoreCase(b.name);
        nodes.sort(byName);
        guests.sort(Comparator.comparingInt(g -> g.vmid));
        for (List<Item> mounts : storage.values()) mounts.sort(byName);
    }

    boolean hasNode(String name) {
        for (Item item : nodes) if (item.node.equals(name)) return true;
        return false;
    }

    List<Item> volumes(String node) { return storage.getOrDefault(node, Collections.emptyList()); }

    final class Selection {
        final List<Item> hosts = new ArrayList<>(), machines = new ArrayList<>();
        int online, running, vms;
        double cpu = -1;
        long ram, ramMax, disk, diskMax;

        Selection(String selected, boolean hideStopped) {
            // Discard a selection if the corresponding node disappeared from the latest snapshot.
            if (!hasNode(selected)) selected = null;
            long threads = 0;
            double occupied = 0;
            Set<String> counted = new HashSet<>();
            for (Item n : nodes) {
                if (selected != null && !selected.equals(n.node)) continue;
                hosts.add(n);
                if (!n.live()) continue;
                online++;
                if (n.cpu >= 0 && n.cpus > 0) {
                    occupied += n.cpu * n.cpus;
                    threads += n.cpus;
                }
                if (n.ram >= 0 && n.ramMax > 0) {
                    ram += n.ram;
                    ramMax += n.ramMax;
                }
                for (Item s : volumes(n.node)) {
                    if (!"available".equals(s.status) || s.disk < 0 || s.diskMax <= 0) continue;
                    String key = (s.shared ? "*" : s.node) + "/" + s.name;
                    if (counted.add(key)) {
                        disk += s.disk;
                        diskMax += s.diskMax;
                    }
                }
            }
            if (threads > 0) cpu = occupied / threads;
            for (Item g : guests) {
                if (selected != null && !selected.equals(g.node)) continue;
                if (hideStopped && "stopped".equals(g.status)) continue;
                machines.add(g);
                if (g.live()) running++;
                if (g.vm()) vms++;
            }
        }
    }
}
