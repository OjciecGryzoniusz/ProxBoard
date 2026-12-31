package space.calisil.proxboard;

import java.util.*;
import static space.calisil.proxboard.GuestPlan.check;

final class NodePlan extends Plan {
    final String node, section;
    final Map<String,String> snapshot;
    private NodePlan(String node,String section,Map<String,String> snapshot,String title,String review,
                     boolean risk,Map<String,String> params) {
        super("PUT",path(node,section),title,review,risk,params);
        this.node=node;
        this.section=section;
        this.snapshot=Collections.unmodifiableMap(new TreeMap<>(snapshot));
    }

    static String path(String node,String section) {
        check(GuestPlan.identifier(node) && Arrays.asList("config","time","dns").contains(section),
                Lang.s(R.string.invalid_node_or_section));
        return "/nodes/"+node+"/"+section;
    }
    @Override String target() { return Lang.s(R.string.node)+"  ·  "+node; }

    static NodePlan settings(String node,Map<String,String> cfg,String notes,String delay,String balloon,String mac) {
        Options o=new Options(cfg);
        o.notes(notes,65536);
        String delayKey="startall-onboot-delay", ramKey="ballooning-target";
        o.change(delayKey,Options.integer(delay,Lang.s(R.string.delay_s),0,300),
                Lang.s(R.string.boot_delay_s));
        o.change(ramKey,Options.integer(balloon,Lang.s(R.string.ram_target),0,100),
                Lang.s(R.string.ram_usage_target));
        String wake=o.old("wakeonlan");
        if(!Options.part(wake,"mac").equalsIgnoreCase(mac)) {
            check(mac.isEmpty() || mac.matches("(?i)[a-f0-9]{2}(:[a-f0-9]{2}){5}"),
                Lang.s(R.string.enter_a_mac_address_in_the));
            o.change("wakeonlan",mac.isEmpty()?"":Options.merge(wake,
                Collections.singletonMap("mac",mac.toUpperCase(Locale.ROOT)),"mac"),"Wake-on-LAN");
        }
        String review=o.review();
        if(cfg.containsKey("digest")) o.changes.put("digest",cfg.get("digest"));
        boolean affectsGuests=!o.old(ramKey).equals(balloon) || !o.old(delayKey).equals(delay);
        return new NodePlan(node,"config",cfg,Lang.s(R.string.save_node_options),review,
                affectsGuests || o.changes.containsKey("delete"),o.changes);
    }

    static NodePlan time(String node,Map<String,String> cfg,String zone) {
        check(zone.equals("UTC") || zone.matches("[A-Za-z0-9_+-]+(/[A-Za-z0-9_+-]+)+"),
                Lang.s(R.string.select_a_time_zone));
        check(Arrays.asList(TimeZone.getAvailableIDs()).contains(zone),Lang.s(R.string.unknown_time_zone));
        Options o=new Options(cfg);
        o.change("timezone",zone,Lang.s(R.string.time_zone));
        return new NodePlan(node,"time",cfg,Lang.s(R.string.save_time_zone),o.review()+"\n\n"+
                Lang.s(R.string.the_change_affects_the_node_s),true,o.changes);
    }

    static NodePlan dns(String node,Map<String,String> cfg,String search,String first,String second,String third) {
        check(!first.isEmpty() && (third.isEmpty() || !second.isEmpty()),
            Lang.s(R.string.enter_the_first_dns_server_and));
        Map<String,String> data=new LinkedHashMap<>();
        data.put("search",Options.dnsList(search,false));
        String[] servers={first,second,third};
        Options o=new Options(cfg);
        o.change("search",data.get("search"),Lang.s(R.string.search_domains));
        for(int i=0;i<servers.length;i++) {
            String key="dns"+(i+1),server=servers[i];
            if(!server.isEmpty()) {
                check(Options.ip(server),Lang.s(R.string.enter_dns_server_ip_addresses));
                data.put(key,server);
            }
            o.change(key,server,"DNS "+(i+1));
        }
        return new NodePlan(node,"dns",cfg,Lang.s(R.string.save_node_dns),o.review()+"\n\n"+
            Lang.s(R.string.this_replaces_dns_settings_for_the),true,data);
    }
}
