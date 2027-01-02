package space.calisil.proxboard;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.json.*;

final class Details extends Ui {
    private final MainActivity host;
    private final PveClient api;
    private final Cluster snapshot;
    private final Cluster.Item item;
    private final Dialog dialog;
    private final LinearLayout body, tabs;
    private final ScrollView scroll;
    private final List<Future<?>> inFlight=new ArrayList<>();
    private int generation;

    Details(MainActivity host,PveClient api,Cluster data,Cluster.Item item,Runnable manage,Runnable nodeOptions) {
        super(host);
        this.host=host;
        this.api=api;
        this.snapshot=data;
        this.item=item;
        LinearLayout wrap=pad(col(),width()<550?14:22,19);
        wrap.setBackground(round(PANEL,20,BORDER));
        LinearLayout header=row();
        LinearLayout name=col();
        name.addView(single(txt(item.name,22,TEXT,true)));
        gap(name,4);
        name.addView(single(small(item.host()?Lang.s(R.string.proxmox_ve_node):item.label()+"   ·   "+item.node)));
        grow(header,name);
        header.addView(status(item));
        gap(header,10);
        ImageView close=symbol(Art.CLOSE,TEXT,Lang.s(R.string.close));
        press(close,BORDER,12,0,this::dismiss);
        add(header,pad(close,12,12),44,44,0);
        wrap.addView(header);
        gap(wrap,16);
        tabs=row();
        wrap.addView(tabs);
        gap(wrap,10);
        scroll=new ScrollView(a);
        body=pad(col(),2,5);
        scroll.addView(body);
        grow(wrap,scroll);
        if(!host.kiosk && (!item.host() || item.live())) {
            gap(wrap,8);
            if(item.host()) {
                LinearLayout actions=row();
                grow(actions,button(Lang.s(R.string.create_ct_or_vm),false,manage));
                gap(actions,8);
                grow(actions,button(Lang.s(R.string.node_settings),true,nodeOptions));
                wrap.addView(actions);
            } else wrap.addView(button(item.vm()?Lang.s(R.string.manage_vm):Lang.s(R.string.manage_ct),true,manage));
        }
        dialog=dialog(wrap,610,625,false);
        dialog.setOnDismissListener(ignored -> cancel());
        show(0);
    }

    private void cancel() {
        generation++;
        for (Future<?> task:inFlight) task.cancel(true);
        inFlight.clear();
    }
    void dismiss() { cancel(); dialog.dismiss(); }

    private void show(int index) {
        cancel();
        tabs.removeAllViews();
        body.removeAllViews();
        scroll.scrollTo(0,0);
        String[] names={Lang.s(R.string.overview),Lang.s(R.string.disks_2),Lang.s(R.string.network),Lang.s(R.string.history)};
        for (int i=0;i<names.length;i++) {
            int chosen=i;
            TextView t=button(names[i],i==index,() -> show(chosen));
            t.setTextSize(width()<460?12:14);
            pad(t,1,6);
            if(i>0) gap(tabs,5);
            grow(tabs,t);
        }
        switch (index) {
            case 0: overview(); break;
            case 1: disks(); break;
            case 2: network(); break;
            case 3: history(0); break;
        }
    }

    private void section(String text) {
        gap(body,14);
        body.addView(title(text));
        gap(body,7);
    }

    private void fetch(String path,Consumer<Object> show) {
        int g=generation;
        TextView loading=pad(small(Lang.s(R.string.loading_data)),0,12);
        body.addView(loading);
        inFlight.add(host.task(host.detail,() -> api.get(item.path()+path), result -> {
            if (generation!=g || !dialog.isShowing()) return;
            body.removeView(loading);
            if (result==null || result==JSONObject.NULL) body.addView(small(Lang.s(R.string.no_data_2)));
            else {
                try { show.accept(result); }
                catch (ClassCastException ex) { body.addView(small(Lang.s(R.string.unsupported_response_format))); }
            }
        }, error -> {
            if (generation!=g || !dialog.isShowing()) return;
            loading.setText(path.startsWith("/agent/")?
                    Lang.s(R.string.guest_data_is_unavailable_check_qemu):
                    PveClient.message(error,false));
        }));
    }

    private void overview() {
        pair(body,Lang.s(R.string.uptime),item.live()?Fmt.uptime(item.uptime):"—");
        pair(body,item.host()?Lang.s(R.string.cpu_threads):"vCPU",item.cpus>0?Long.toString(item.cpus):"—");
        pair(body,Lang.s(R.string.cpu_usage),item.live()?Fmt.percent(item.cpu):"—");
        pair(body,Lang.s(R.string.memory),Fmt.usage(item.live()?item.ram:-1,item.ramMax));
        if (item.host()) {
            pair(body,"System /",Fmt.usage(item.live()?item.disk:-1,item.diskMax));
            if (!item.live()) return;
            fetch("/status", result -> {
                JSONObject status=(JSONObject)result;
                section(Lang.s(R.string.processor_and_system));
                pair(body,Lang.s(R.string.processor),Resources.model(status));
                pair(body,Lang.s(R.string.load_intervals),Resources.load(status));
                JSONObject cpu=status.optJSONObject("cpuinfo");
                if (cpu!=null) {
                    showKey(cpu,"cores",Lang.s(R.string.cores));
                    showKey(cpu,"sockets",Lang.s(R.string.sockets));
                    showKey(cpu,"mhz",Lang.s(R.string.frequency_mhz));
                }
                JSONObject swap=status.optJSONObject("swap");
                if (swap!=null) pair(body,"Swap",Fmt.usage(swap.optLong("used"),swap.optLong("total")));
                showKey(status,"pveversion","Proxmox VE");
                showKey(status,"kversion",Lang.s(R.string.kernel));
                JSONObject kernel=status.optJSONObject("current-kernel");
                if (kernel!=null) showKey(kernel,"release",Lang.s(R.string.kernel_version));
            });
        } else {
            if (item.live()) fetch("/status/current", result -> {
                JSONObject stats=(JSONObject)result;
                section(Lang.s(R.string.since_startup));
                bytes(stats,"netin",Lang.s(R.string.received));
                bytes(stats,"netout",Lang.s(R.string.sent));
                bytes(stats,"diskread",Lang.s(R.string.read));
                bytes(stats,"diskwrite",Lang.s(R.string.written));
                if (!item.vm()) pair(body,"Swap",Fmt.usage(stats.optLong("swap",-1),stats.optLong("maxswap",-1)));
                showKey(stats,"qmpstatus",Lang.s(R.string.qemu_status));
                showKey(stats,"running-qemu",Lang.s(R.string.qemu_version));
            });
            fetch("/config", result -> {
                JSONObject cfg=(JSONObject)result;
                section(Lang.s(R.string.configuration));
                // Only selected non-secret configuration fields are rendered.
                showKey(cfg,"ostype","System");
                showKey(cfg,"arch",Lang.s(R.string.architecture));
                showKey(cfg,"cores",Lang.s(R.string.cores));
                showKey(cfg,"sockets",Lang.s(R.string.sockets));
                showKey(cfg,"cpu",Lang.s(R.string.cpu_type));
                showKey(cfg,"bios","BIOS");
                showKey(cfg,"tags",Lang.s(R.string.tags));
                pair(body,Lang.s(R.string.start_at_boot),cfg.optInt("onboot")==1?Lang.s(R.string.yes):Lang.s(R.string.no));
            });
        }
    }

    private void showKey(JSONObject obj,String key,String title) {
        if (!obj.isNull(key) && !obj.optString(key).isEmpty()) pair(body,title,obj.optString(key));
    }
    private void bytes(JSONObject obj,String key,String title) {
        if (!obj.isNull(key)) pair(body,title,Fmt.bytes(obj.optLong(key,-1)));
    }
    private void capacity(String label,long used,long max) {
        gap(body,12);
        meter(body,label,Fmt.usage(used,max),Fmt.ratio(used,max),BLUE);
        if (used>=0 && max>=used) pair(body,Lang.s(R.string.free),Fmt.bytes(max-used));
    }

    private void disks() {
        if (item.host()) {
            if (!item.live()) { body.addView(small(Lang.s(R.string.the_node_is_unavailable))); return; }
            section(Lang.s(R.string.pve_storage));
            for (Cluster.Item v:snapshot.volumes(item.node)) {
                if ("available".equals(v.status)) capacity(v.name+(v.shared?Lang.s(R.string.shared):""),v.disk,v.diskMax);
                else pair(body,v.name,Lang.s(R.string.unavailable));
            }
            if (snapshot.volumes(item.node).isEmpty()) body.addView(small(Lang.s(R.string.no_visible_storage)));
            section(Lang.s(R.string.physical_drives));
            fetch("/disks/list", result -> {
                JSONArray list=(JSONArray)result;
                if (list.length()==0) body.addView(small(Lang.s(R.string.no_visible_drives)));
                for(int i=0;i<list.length();i++) {
                    JSONObject d=list.optJSONObject(i);
                    if (d==null) continue;
                    line(body);
                    pair(body,d.optString("devpath",Lang.s(R.string.disk)),Fmt.bytes(d.optLong("size",-1)));
                    showKey(d,"model","Model");
                    showKey(d,"type",Lang.s(R.string.type));
                    showKey(d,"health",Lang.s(R.string.smart_status));
                    showKey(d,"wearout",Lang.s(R.string.wear));
                }
            });
            return;
        }
        if (!item.vm()) capacity(Lang.s(R.string.file_system),item.live()?item.disk:-1,item.diskMax);
        else pair(body,Lang.s(R.string.boot_disk),item.diskMax>0?Fmt.bytes(item.diskMax):"—");
        fetch("/config", result -> {
            JSONObject cfg=(JSONObject)result;
            section(item.vm()?Lang.s(R.string.virtual_disks):Lang.s(R.string.mount_points));
            List<String> keys=new ArrayList<>();
            for (Iterator<String> it=cfg.keys();it.hasNext();) {
                String k=it.next();
                if (k.matches("(scsi|virtio|sata|ide|mp)\\d+|rootfs")) keys.add(k);
            }
            Collections.sort(keys);
            for (String key:keys) {
                String definition=cfg.optString(key);
                if (definition.contains("media=cdrom")) continue;
                String size="", mount="";
                for(String part:definition.split(",")) {
                    if (part.startsWith("size=")) size=part.substring(5);
                    if (part.startsWith("mp=")) mount=" · "+part.substring(3);
                }
                pair(body,key+mount,size.isEmpty()?Lang.s(R.string.unknown_size):size);
            }
            if (item.vm() && item.live()) {
                section(Lang.s(R.string.guest_file_systems));
                if (!agentEnabled(cfg)) { body.addView(small(Lang.s(R.string.enable_qemu_guest_agent_in_the))); return; }
                fetch("/agent/get-fsinfo", response -> {
                    JSONArray list=unwrap(response);
                    int shown=0;
                    for(int i=0;i<list.length();i++) {
                        JSONObject fs=list.optJSONObject(i);
                        if (fs==null || fs.optLong("total-bytes")<=0) continue;
                        capacity(fs.optString("mountpoint",fs.optString("name")),fs.optLong("used-bytes",-1),fs.optLong("total-bytes"));
                        shown++;
                    }
                    if(shown==0) body.addView(small(Lang.s(R.string.the_agent_returned_no_disk_usage)));
                });
            }
        });
    }

    private static boolean agentEnabled(JSONObject cfg) {
        String agent=cfg.optString("agent");
        return agent.matches("(^|.*,)(enabled=)?(1|yes|on|true)(,.*|$)");
    }
    private static JSONArray unwrap(Object value) {
        if (value instanceof JSONArray) return (JSONArray)value;
        JSONArray result=((JSONObject)value).optJSONArray("result");
        return result==null?new JSONArray():result;
    }

    private void network() {
        if (!item.live() && item.host()) { body.addView(small(Lang.s(R.string.the_node_is_unavailable))); return; }
        section(Lang.s(R.string.network_interfaces));
        if (!item.live()) {
            fetch("/config",response -> {
                JSONObject cfg=(JSONObject)response;
                for (Iterator<String> it=cfg.keys();it.hasNext();) {
                    String k=it.next();
                    if(k.matches("net\\d+|ipconfig\\d+")) pair(body,k,cfg.optString(k));
                }
                body.addView(small(Lang.s(R.string.configuration_only_the_guest_is_stopped)));
            });
            return;
        }
        fetch(item.host()?"/network":item.vm()?"/agent/network-get-interfaces":"/interfaces", response -> {
            JSONArray list=unwrap(response);
            int shown=0;
            for (int i=0;i<list.length();i++) {
                JSONObject dev=list.optJSONObject(i);
                if (dev==null) continue;
                String name=dev.optString("iface",dev.optString("name",""));
                if (name.equals("lo")) continue;
                if(shown++>0) line(body);
                pair(body,Lang.s(R.string.text_interface),name);
                showKey(dev,"type",Lang.s(R.string.type));
                showKey(dev,"cidr","IPv4");
                if (!dev.has("cidr")) showKey(dev,"address","IPv4");
                showKey(dev,"cidr6","IPv6");
                showKey(dev,"inet","IPv4");
                showKey(dev,"inet6","IPv6");
                showKey(dev,"hwaddr","MAC");
                showKey(dev,"hardware-address","MAC");
                showKey(dev,"gateway",Lang.s(R.string.gateway));
                showKey(dev,"bridge_ports",Lang.s(R.string.ports));
                JSONArray ips=dev.optJSONArray("ip-addresses");
                if(ips!=null) for(int j=0;j<ips.length();j++) {
                    JSONObject ip=ips.optJSONObject(j);
                    if(ip!=null) showKey(ip,"ip-address","IP");
                }
            }
            if(shown==0) body.addView(small(Lang.s(R.string.no_visible_interfaces)));
        });
    }

    private void history(int selected) {
        cancel();
        body.removeAllViews();
        LinearLayout periods=row();
        String[] options={Lang.s(R.string.text_1_hour),Lang.s(R.string.text_24_hours),Lang.s(R.string.text_7_days),Lang.s(R.string.month)};
        String[] apiPeriods={"hour","day","week","month"};
        for(int i=0;i<options.length;i++) {
            int index=i;
            TextView t=button(options[i],i==selected,() -> history(index));
            t.setTextSize(12);
            pad(t,2,6);
            if (i>0) gap(periods,4);
            grow(periods,t);
        }
        body.addView(periods);
        fetch("/rrddata?timeframe="+apiPeriods[selected]+"&cf=AVERAGE", response -> {
            JSONArray rows=(JSONArray)response;
            List<Float> cpu=new ArrayList<>(), ram=new ArrayList<>();
            for (int i=0;i<rows.length();i++) {
                JSONObject r=rows.optJSONObject(i);
                if (r==null) continue;
                cpu.add((float)r.optDouble("cpu",-1));
                long used=r.optLong("memused",r.optLong("mem",-1));
                long total=r.optLong("memtotal",r.optLong("maxmem",item.ramMax));
                ram.add((float)Fmt.ratio(used,total));
            }
            chart("CPU",cpu,GOLD);
            chart("RAM",ram,MINT);
            gap(body,8);
            body.addView(small(Lang.s(R.string.average_values_from_proxmox_on_a)));
        });
    }

    private void chart(String label,List<Float> values,int color) {
        double max=0, sum=0;
        int n=0;
        for(float v:values) if(v>=0) { n++; sum+=v; max=Math.max(max,v); }
        section(label);
        if (n<2) { body.addView(small(Lang.s(R.string.not_enough_readings_for_this_period))); return; }
        body.addView(small(Lang.s(R.string.average)+Fmt.percent(sum/n)+Lang.s(R.string.peak)+Fmt.percent(max)));
        gap(body,6);
        body.addView(new Art.Chart(a,values,color,true),FILL,dp(100));
    }
}
