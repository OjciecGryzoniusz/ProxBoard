package space.calisil.proxboard;

import java.util.*;
import java.util.regex.*;

/** The text on the review screen and the PVE request are built together. No passwords in plans. */
final class GuestPlan extends Plan {
    enum Power {
        START(R.string.start, "start", R.string.start_the_guest_operating_system, false),
        SHUTDOWN(R.string.shut_down, "shutdown", R.string.request_a_graceful_shutdown_the_app, false),
        REBOOT(R.string.restart, "reboot", R.string.request_a_graceful_shutdown_and_restart, false),
        SUSPEND(R.string.suspend, "suspend", R.string.services_will_be_unavailable_until_you, false),
        RESUME(R.string.resume, "resume", R.string.resume_from_the_saved_state, false),
        STOP(R.string.force_stop, "stop", R.string.stop_the_guest_immediately_unsaved_data, true),
        RESET(R.string.hard_reset, "reset", R.string.interrupt_the_guest_without_shutting_down, true);

        final int label, detail;
        final String endpoint;
        final boolean force;
        Power(int label, String endpoint, int detail, boolean force) {
            this.label=label; this.endpoint=endpoint; this.detail=detail; this.force=force;
        }

        boolean allowed(boolean vm, String state) {
            switch(this) {
                case START: return "stopped".equals(state);
                // LXC checkpoints are reported as stopped on some versions of PVE.
                case RESUME: return "paused".equals(state) || (!vm && "stopped".equals(state));
                case STOP: return "running".equals(state) || "paused".equals(state);
                default: return "running".equals(state);
            }
        }
    }

    static final class Disk {
        final String key, mount, store;
        final long bytes;
        Disk(String key, String mount, String store, long bytes) {
            this.key=key; this.mount=mount; this.store=store; this.bytes=bytes;
        }
        String label() { return key + (mount.isEmpty()?"":"  ·  "+mount)+"  ·  "+store; }
    }

    final String node, name;
    final int id;
    final boolean vm, create;
    final Power power;
    final String expectedState;
    private static final long GIB=1L<<30;

    private GuestPlan(String node, boolean vm, int id, String name, Power power, String state,
                      String suffix, String title, String summary, boolean risk, Map<String,String> params) {
        super(suffix.isEmpty() || power!=null ? "POST" : "PUT",
            "/nodes/"+node+(vm?"/qemu":"/lxc")+(suffix.isEmpty()?"":"/"+id+suffix),title,summary,risk,params);
        check(identifier(node),Lang.s(R.string.invalid_node_name));
        check(id>=100 && id<=999999999,Lang.s(R.string.invalid_guest_id));
        this.node=node; this.id=id; this.name=name; this.vm=vm; this.power=power; expectedState=state;
        create=suffix.isEmpty();
    }

    private GuestPlan(Cluster.Item g) {
        super("DELETE",g.path(),g.vm()?Lang.s(R.string.delete_vm):Lang.s(R.string.delete_ct),
            Lang.s(R.string.proxmox_will_permanently_delete_the_guest)+
            "\n\n"+Lang.s(R.string.proxboard_will_not_purge_cluster_jobs),
            true,Collections.emptyMap());
        node=g.node; name=g.name; vm=g.vm(); id=g.vmid; create=false; power=null; expectedState="stopped";
    }

    static String deletionBlock(Cluster.Item g,Map<String,String> cfg,String state,boolean ha) {
        if(!("lxc".equals(g.type)||g.vm()) || !identifier(g.node) || g.vmid<100 || g.vmid>999999999
                || g.name==null || g.name.trim().isEmpty()
                || cfg.getOrDefault("digest","").isEmpty() || !"0".equals(cfg.getOrDefault("template","0")))
            return Lang.s(R.string.cannot_verify_the_guest_identity);
        if(ha) return Lang.s(R.string.ha_manages_this_guest_check_the);
        if(!"0".equals(cfg.getOrDefault("protection","0")))
            return Lang.s(R.string.deletion_protection_is_enabled);
        if(!cfg.getOrDefault("lock","").isEmpty() || !"stopped".equals(state))
            return Lang.s(R.string.shut_down_the_guest_before_deleting);
        return null;
    }

    static GuestPlan remove(Cluster.Item g,Map<String,String> cfg,String state,boolean ha) {
        String block=deletionBlock(g,cfg,state,ha);
        check(block==null,block);
        return new GuestPlan(g);
    }

    boolean confirms(String typedId,String typedName) {
        return removing() && Integer.toString(id).equals(typedId) && name.equals(typedName);
    }

    String target() { return (vm?"VM ":"CT ")+id+"  ·  "+name+"  ·  "+node; }
    boolean hardRestartCT() { return !vm && power==Power.RESET; }

    static GuestPlan edit(Cluster.Item g, Map<String,String> cfg, String suffix, String title,
                                  String summary, boolean risk, Map<String,String> params) {
        String digest=cfg.get("digest");
        check(digest!=null && !digest.isEmpty(),Lang.s(R.string.missing_configuration_version_refresh_before_saving));
        params.put("digest",digest);
        return new GuestPlan(g.node,g.vm(),g.vmid,g.name,null,null,suffix,title,summary,risk,params);
    }

    static GuestPlan power(Cluster.Item g, String state, Power action) {
        check(!g.host() && action.allowed(g.vm(),state),Lang.s(R.string.this_action_is_unavailable_in_the));
        String operation=action.endpoint;
        String note=Lang.s(action.detail);
        if(!g.vm()) {
            if (action==Power.RESET) {
                operation="stop";
                note+=Lang.s(R.string.proxboard_will_force_the_ct_to);
            }
            if (action==Power.SUSPEND) note+=Lang.s(R.string.lxc_suspension_is_experimental_this_os);
            if (action==Power.RESUME) note+=Lang.s(R.string.requires_a_saved_lxc_state);
        }
        return new GuestPlan(g.node,g.vm(),g.vmid,g.name,action,state,"/status/"+operation,
                Lang.s(action.label),note,action.force,Collections.emptyMap());
    }

    static boolean identifier(String value) {
        return value!=null && value.matches("[a-zA-Z0-9][a-zA-Z0-9_.-]*");
    }
    static void check(boolean ok,String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }
    static int number(String value,String label,int min,int max) {
        int n=(value!=null && value.matches("[0-9]{1,9}"))?Integer.parseInt(value):-1;
        check(n>=min && n<=max,label+Lang.s(R.string.enter_a_whole_number_from)+min+Lang.s(R.string.to)+max+".");
        return n;
    }

    static String memory(Map<String,String> cfg) {
        return cfg.getOrDefault("memory","512").split(",",-1)[0].replaceFirst("^current=","");
    }
    static String cores(boolean vm,Map<String,String> cfg) {
        return cfg.getOrDefault("cores",vm?"1":"");
    }
    private static String limit(String value) {
        String s=value.replace(',','.');
        check(s.matches("[0-9]{1,4}(?:\\.[0-9]{1,8})?") && Double.parseDouble(s)<=8192,
                Lang.s(R.string.enter_a_cpu_limit_between_0));
        return new java.math.BigDecimal(s).stripTrailingZeros().toPlainString();
    }

    static GuestPlan resources(Cluster.Item g, Map<String,String> cfg,String ram,String cpu,String swap,String cap) {
        int newMemory=number(ram,"RAM (MiB)",16,999999999);
        int old=number(memory(cfg),Lang.s(R.string.current_ram),1,999999999);
        String previous=cores(g.vm(),cfg);
        StringBuilder text=new StringBuilder();
        Map<String,String> data=new LinkedHashMap<>();
        boolean decrease=false;
        if(newMemory!=old) {
            int min=number(cfg.getOrDefault("balloon","0"),Lang.s(R.string.minimum_ram),0,999999999);
            check(newMemory>=min,Lang.s(R.string.set_at_least)+min+Lang.s(R.string.mib_or_adjust_the_minimum_ballooning));
            String raw=cfg.getOrDefault("memory","512");
            // Preserve any other VM memory properties.
            data.put("memory",(raw.startsWith("current=")?"current=":"")+newMemory+
                    (raw.contains(",")?raw.substring(raw.indexOf(',')):""));
            text.append("RAM  ·  ").append(old).append(" → ").append(newMemory).append(" MiB\n");
            decrease=newMemory<old;
        }
        if(!cpu.isEmpty()) cpu=Integer.toString(number(cpu,Lang.s(R.string.cores),1,8192));
        if(!cpu.equals(previous)) {
            if(cpu.isEmpty() && !g.vm()) data.put("delete","cores");
            else {
                check(!cpu.isEmpty(),Lang.s(R.string.enter_the_number_of_cores_per));
                int count=Integer.parseInt(cpu);
                if (g.vm()) {
                    int sockets=number(cfg.getOrDefault("sockets","1"),Lang.s(R.string.sockets),1,8192);
                    int online=number(cfg.getOrDefault("vcpus","0"),"vCPU",0,999999999);
                    check(count*sockets>=online,Lang.s(R.string.configured_vcpus_exceed_the_new_core));
                }
                data.put("cores",Integer.toString(count));
            }
            text.append(g.vm()?Lang.s(R.string.cores_per_socket):Lang.s(R.string.cpu_cores)).append("  ·  ")
                .append(previous.isEmpty()?Lang.s(R.string.unlimited):previous).append(" → ").append(cpu.isEmpty()?Lang.s(R.string.unlimited):cpu).append("\n");
        }
        String before=cfg.getOrDefault("cpulimit","0");
        if(!cap.equals(before) && !limit(cap).equals(limit(before))) {
            String next=limit(cap);
            data.put("cpulimit",next);
            text.append(Lang.s(R.string.cpu_limit)).append("0".equals(limit(before))?Lang.s(R.string.unlimited):Lang.decimal(before))
                .append(" → ").append("0".equals(next)?Lang.s(R.string.unlimited):Lang.decimal(next)).append("\n");
        }
        if(!g.vm() && !swap.equals(cfg.getOrDefault("swap","512"))) {
            int n=number(swap,"Swap (MiB)",0,999999999);
            data.put("swap",Integer.toString(n));
            text.append("Swap  ·  ").append(cfg.getOrDefault("swap","512")).append(" → ").append(n).append(" MiB\n");
        }
        check(!data.isEmpty(),Lang.s(R.string.the_values_have_not_changed));
        if(decrease) text.append(Lang.s(R.string.reducing_ram_may_interrupt_running_processes));
        text.append(Lang.s(R.string.some_changes_may_require_a_restart));
        return edit(g,cfg,"/config",Lang.s(R.string.save_resources),text.toString(),decrease,data);
    }

    static String property(String def,String key) {
        for(String p:def.split(",")) if(p.startsWith(key+"=")) return p.substring(key.length()+1);
        return "";
    }
    static long capacity(String value) {
        Matcher m=Pattern.compile("([0-9]+(?:\\.[0-9]+)?)([KMGT]?)").matcher(value);
        if(!m.matches()) return -1;
        int n=m.group(2).isEmpty()?0:"KMGT".indexOf(m.group(2))+1;
        return (long)(Double.parseDouble(m.group(1))*(1L<<(10*n)));
    }

    static List<Disk> disks(boolean vm, Map<String,String> cfg) {
        List<Disk> list=new ArrayList<>();
        for(String key:cfg.keySet()) {
            if(!key.matches(vm?"(scsi|virtio|sata|ide)[0-9]+":"rootfs|mp[0-9]+")) continue;
            String def=cfg.get(key);
            String volume=def.split(",",2)[0].replaceFirst("^(file|volume)=","");
            int sep=volume.indexOf(':');
            if(sep<1 || !identifier(volume.substring(0,sep)) || volume.contains("cloudinit")
                    || "cdrom".equals(property(def,"media"))) continue;
            long bytes=capacity(property(def,"size"));
            if(bytes>0) list.add(new Disk(key,key.equals("rootfs")?"/":property(def,"mp"),volume.substring(0,sep),bytes));
        }
        list.sort(Comparator.comparing(d->d.key.equals("rootfs")?"":d.key));
        return list;
    }

    static GuestPlan resize(Cluster.Item g,Map<String,String> cfg,String key,String size) {
        int gib=number(size,Lang.s(R.string.new_capacity_gib),1,8388607);
        for(Disk disk:disks(g.vm(),cfg)) if(disk.key.equals(key)) {
            check(gib*GIB>disk.bytes,Lang.s(R.string.the_new_capacity_must_exceed_the));
            Map<String,String> data=new LinkedHashMap<>();
            data.put("disk",key); data.put("size",gib+"G");
            return edit(g,cfg,"/resize",Lang.s(R.string.expand_disk),disk.label()+"\n"+Fmt.bytes(disk.bytes)+" → "+gib+
                    Lang.s(R.string.gib_this_cannot_be_undone_check)+
                    (g.vm()?Lang.s(R.string.you_may_need_to_extend_the):""),true,data);
        }
        throw new IllegalArgumentException(Lang.s(R.string.this_disk_cannot_be_resized));
    }

    static GuestPlan addDisk(Cluster.Item g,Map<String,String> cfg,String store,String size,String mount) {
        check(identifier(store),Lang.s(R.string.select_storage));
        int gib=number(size,Lang.s(R.string.capacity_gib),1,8388607);
        String label=g.vm()?"scsi":"mp";
        int slot=0;
        while(cfg.containsKey(label+slot)) slot++;
        check(slot<(g.vm()?31:256),Lang.s(R.string.no_free_slot_for_another_disk));
        if(!g.vm()) {
            check(mount.matches("/mnt/[a-zA-Z0-9_-][a-zA-Z0-9._-]{0,62}"),Lang.s(R.string.enter_a_path_such_as_mnt));
            for(String key:cfg.keySet()) if(key.matches("mp[0-9]+")) {
                String used=property(cfg.get(key),"mp").replaceFirst("/+$","");
                check(!used.equals(mount) && !used.startsWith(mount+"/") && !mount.startsWith(used+"/"),
                        Lang.s(R.string.this_path_conflicts_with_an_existing));
            }
        }
        Map<String,String> data=new LinkedHashMap<>();
        data.put(label+slot,store+":"+gib+(g.vm()?"":",mp="+mount));
        String text=label+slot+"  ·  "+store+"  ·  "+gib+" GiB";
        text+=g.vm()?Lang.s(R.string.initialize_the_new_disk_in_the):
                Lang.s(R.string.mounting_at)+mount+Lang.s(R.string.will_hide_existing_files_in_that);
        return edit(g,cfg,"/config",Lang.s(R.string.add_disk),text+Lang.s(R.string.a_restart_may_be_required),false,data);
    }

    static GuestPlan create(String node,boolean vm,String vmid,String name,String cores,String ram,
                            String storage,String size,String media,String bridge) {
        int id=number(vmid,"ID",100,999999999);
        check(name.length()<=253 && !name.isEmpty(),Lang.s(R.string.enter_a_host_name));
        for(String label:name.split("\\.",-1)) {
            check(label.matches("[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?"),
                    Lang.s(R.string.enter_a_valid_host_name_without));
        }
        int count=number(cores,Lang.s(R.string.cores),1,8192);
        int memory=number(ram,"RAM (MiB)",16,999999999);
        int gib=number(size,Lang.s(R.string.disk_gib),1,8388607);
        check(identifier(storage),Lang.s(R.string.select_target_storage));
        check(bridge.isEmpty() || identifier(bridge),Lang.s(R.string.invalid_network_bridge));
        check((vm && media.isEmpty()) || media.matches("[a-zA-Z0-9][a-zA-Z0-9_.-]*:"+
                (vm?"iso":"vztmpl")+"/[^/,\\p{Cntrl}]+"),vm?Lang.s(R.string.select_an_iso_image):Lang.s(R.string.select_an_lxc_template));
        Map<String,String> data=new LinkedHashMap<>();
        data.put("vmid",Integer.toString(id));
        data.put(vm?"name":"hostname",name);
        data.put("memory",Integer.toString(memory));
        data.put("cores",Integer.toString(count));
        data.put(vm?"scsi0":"rootfs",storage+":"+gib);
        if(vm) {
            data.put("scsihw","virtio-scsi-pci");
            data.put("ostype","l26");
            if(!media.isEmpty()) data.put("ide2",media+",media=cdrom");
            data.put("boot",media.isEmpty()?"order=scsi0":"order=scsi0;ide2");
        } else {
            data.put("ostemplate",media);
            data.put("unprivileged","1");
        }
        if(!bridge.isEmpty()) data.put("net0",vm?"virtio,bridge="+bridge:"name=eth0,bridge="+bridge+",ip=dhcp,type=veth");
        String text=Lang.s(R.string.cpu_cores_2)+count+"\nRAM  ·  "+memory+" MiB\n"+storage+"  ·  "+gib+" GiB\n"+
            (media.isEmpty()?Lang.s(R.string.no_iso_image):media)+"\n"+(bridge.isEmpty()?Lang.s(R.string.no_network_adapter):bridge+(vm?"  ·  VirtIO":"  ·  DHCP"))+
            (vm?Lang.s(R.string.linux_x86_64_vm_with_a):Lang.s(R.string.unprivileged_container))+
            Lang.s(R.string.the_new_guest_will_remain_stopped);
        return new GuestPlan(node,vm,id,name,null,null,"",vm?Lang.s(R.string.create_vm):Lang.s(R.string.create_ct),text,false,data);
    }
}
