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

    Details(MainActivity host,PveClient api,Cluster data,Cluster.Item item) {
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
        name.addView(single(small(item.host()?"Węzeł Proxmox VE":item.label()+"   ·   "+item.node)));
        grow(header,name);
        header.addView(status(item));
        gap(header,10);
        ImageView close=symbol(Art.CLOSE,TEXT,"Zamknij");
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
        String[] names={"Ogólne","Dyski","Sieć","Historia"};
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
        TextView loading=pad(small("Pobieranie danych…"),0,12);
        body.addView(loading);
        inFlight.add(host.task(host.detail,() -> api.get(item.path()+path), result -> {
            if (generation!=g || !dialog.isShowing()) return;
            body.removeView(loading);
            if (result==null || result==JSONObject.NULL) body.addView(small("Brak danych."));
            else {
                try { show.accept(result); }
                catch (ClassCastException ex) { body.addView(small("Nieobsługiwany format odpowiedzi.")); }
            }
        }, error -> {
            if (generation!=g || !dialog.isShowing()) return;
            loading.setText(path.startsWith("/agent/")?
                    "Dane z systemu gościa są niedostępne. Sprawdź QEMU Guest Agent i uprawnienia konta.":
                    PveClient.message(error,false));
        }));
    }

    private void overview() {
        pair(body,"Czas pracy",item.live()?Fmt.uptime(item.uptime):"—");
        pair(body,item.host()?"Wątki CPU":"vCPU",item.cpus>0?Long.toString(item.cpus):"—");
        pair(body,"Obciążenie CPU",item.live()?Fmt.percent(item.cpu):"—");
        pair(body,"Pamięć RAM",Fmt.usage(item.live()?item.ram:-1,item.ramMax));
        if (item.host()) {
            pair(body,"System /",Fmt.usage(item.live()?item.disk:-1,item.diskMax));
            if (!item.live()) return;
            fetch("/status", result -> {
                JSONObject status=(JSONObject)result;
                section("PROCESOR I SYSTEM");
                pair(body,"Procesor",Resources.model(status));
                pair(body,"Load 1 / 5 / 15 min",Resources.load(status));
                JSONObject cpu=status.optJSONObject("cpuinfo");
                if (cpu!=null) {
                    showKey(cpu,"cores","Rdzenie");
                    showKey(cpu,"sockets","Gniazda");
                    showKey(cpu,"mhz","Częstotliwość (MHz)");
                }
                JSONObject swap=status.optJSONObject("swap");
                if (swap!=null) pair(body,"Swap",Fmt.usage(swap.optLong("used"),swap.optLong("total")));
                showKey(status,"pveversion","Proxmox VE");
                showKey(status,"kversion","Jądro");
                JSONObject kernel=status.optJSONObject("current-kernel");
                if (kernel!=null) showKey(kernel,"release","Wersja jądra");
            });
        } else {
            if (item.live()) fetch("/status/current", result -> {
                JSONObject stats=(JSONObject)result;
                section("OD URUCHOMIENIA");
                bytes(stats,"netin","Odebrano");
                bytes(stats,"netout","Wysłano");
                bytes(stats,"diskread","Odczyt");
                bytes(stats,"diskwrite","Zapis");
                if (!item.vm()) pair(body,"Swap",Fmt.usage(stats.optLong("swap",-1),stats.optLong("maxswap",-1)));
                showKey(stats,"qmpstatus","Stan QEMU");
                showKey(stats,"running-qemu","Wersja QEMU");
            });
            fetch("/config", result -> {
                JSONObject cfg=(JSONObject)result;
                section("KONFIGURACJA");
                // Only selected non-secret configuration fields are rendered.
                showKey(cfg,"ostype","System");
                showKey(cfg,"arch","Architektura");
                showKey(cfg,"cores","Rdzenie");
                showKey(cfg,"sockets","Gniazda");
                showKey(cfg,"cpu","Typ CPU");
                showKey(cfg,"bios","BIOS");
                showKey(cfg,"tags","Tagi");
                pair(body,"Autostart",cfg.optInt("onboot")==1?"Tak":"Nie");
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
        if (used>=0 && max>=used) pair(body,"Wolne",Fmt.bytes(max-used));
    }

    private void disks() {
        if (item.host()) {
            if (!item.live()) { body.addView(small("Węzeł jest niedostępny.")); return; }
            section("MAGAZYNY PVE");
            for (Cluster.Item v:snapshot.volumes(item.node)) {
                if ("available".equals(v.status)) capacity(v.name+(v.shared?"  ·  wspólny":""),v.disk,v.diskMax);
                else pair(body,v.name,"Niedostępny");
            }
            if (snapshot.volumes(item.node).isEmpty()) body.addView(small("Brak widocznych magazynów."));
            section("NOŚNIKI FIZYCZNE");
            fetch("/disks/list", result -> {
                JSONArray list=(JSONArray)result;
                if (list.length()==0) body.addView(small("Brak widocznych nośników."));
                for(int i=0;i<list.length();i++) {
                    JSONObject d=list.optJSONObject(i);
                    if (d==null) continue;
                    line(body);
                    pair(body,d.optString("devpath","Dysk"),Fmt.bytes(d.optLong("size",-1)));
                    showKey(d,"model","Model");
                    showKey(d,"type","Typ");
                    showKey(d,"health","Stan SMART");
                    showKey(d,"wearout","Zużycie (%)");
                }
            });
            return;
        }
        if (!item.vm()) capacity("System plików /",item.live()?item.disk:-1,item.diskMax);
        else pair(body,"Dysk startowy",item.diskMax>0?Fmt.bytes(item.diskMax):"—");
        fetch("/config", result -> {
            JSONObject cfg=(JSONObject)result;
            section(item.vm()?"DYSKI WIRTUALNE":"PUNKTY MONTOWANIA");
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
                pair(body,key+mount,size.isEmpty()?"Brak rozmiaru":size);
            }
            if (item.vm() && item.live()) {
                section("SYSTEMY PLIKÓW GOŚCIA");
                if (!agentEnabled(cfg)) { body.addView(small("Aby odczytać zajęte miejsce, włącz QEMU Guest Agent w maszynie.")); return; }
                fetch("/agent/get-fsinfo", response -> {
                    JSONArray list=unwrap(response);
                    int shown=0;
                    for(int i=0;i<list.length();i++) {
                        JSONObject fs=list.optJSONObject(i);
                        if (fs==null || fs.optLong("total-bytes")<=0) continue;
                        capacity(fs.optString("mountpoint",fs.optString("name")),fs.optLong("used-bytes",-1),fs.optLong("total-bytes"));
                        shown++;
                    }
                    if(shown==0) body.addView(small("Agent nie zwrócił informacji o zużyciu miejsca."));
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
        if (!item.live() && item.host()) { body.addView(small("Węzeł jest niedostępny.")); return; }
        section("INTERFEJSY SIECIOWE");
        if (!item.live()) {
            fetch("/config",response -> {
                JSONObject cfg=(JSONObject)response;
                for (Iterator<String> it=cfg.keys();it.hasNext();) {
                    String k=it.next();
                    if(k.matches("net\\d+|ipconfig\\d+")) pair(body,k,cfg.optString(k));
                }
                body.addView(small("Dane z konfiguracji. Maszyna jest wyłączona."));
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
                pair(body,"Interfejs",name);
                showKey(dev,"type","Typ");
                showKey(dev,"cidr","IPv4");
                if (!dev.has("cidr")) showKey(dev,"address","IPv4");
                showKey(dev,"cidr6","IPv6");
                showKey(dev,"inet","IPv4");
                showKey(dev,"inet6","IPv6");
                showKey(dev,"hwaddr","MAC");
                showKey(dev,"hardware-address","MAC");
                showKey(dev,"gateway","Brama");
                showKey(dev,"bridge_ports","Porty");
                JSONArray ips=dev.optJSONArray("ip-addresses");
                if(ips!=null) for(int j=0;j<ips.length();j++) {
                    JSONObject ip=ips.optJSONObject(j);
                    if(ip!=null) showKey(ip,"ip-address","IP");
                }
            }
            if(shown==0) body.addView(small("Brak widocznych interfejsów."));
        });
    }

    private void history(int selected) {
        cancel();
        body.removeAllViews();
        LinearLayout periods=row();
        String[] options={"1 godz.","24 godz.","7 dni","Miesiąc"};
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
            body.addView(small("Średnie z Proxmoxa w skali 0–100%. Przerwy oznaczają brak pomiarów."));
        });
    }

    private void chart(String label,List<Float> values,int color) {
        double max=0, sum=0;
        int n=0;
        for(float v:values) if(v>=0) { n++; sum+=v; max=Math.max(max,v); }
        section(label);
        if (n<2) { body.addView(small("Za mało pomiarów w tym okresie.")); return; }
        body.addView(small("Średnio "+Fmt.percent(sum/n)+"     Szczyt "+Fmt.percent(max)));
        gap(body,6);
        body.addView(new Art.Chart(a,values,color,true),FILL,dp(100));
    }
}
