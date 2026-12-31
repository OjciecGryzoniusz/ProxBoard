package space.calisil.proxboard;

import java.net.*;
import java.util.*;
import static space.calisil.proxboard.GuestPlan.check;
import static space.calisil.proxboard.GuestPlan.number;

/** Apply only the fields exposed by a specific settings form. Empty optional values mean "inherit". */
final class Options {
    final Map<String,String> before;
    final Map<String,String> changes=new LinkedHashMap<>();
    private final List<String> cleared=new ArrayList<>();
    private final List<String> rows=new ArrayList<>();

    Options(Map<String,String> before) { this.before=before; }
    String old(String key) { return before.getOrDefault(key,""); }
    static String value(String v) { return v.isEmpty()?Lang.s(R.string.text_default_2):v; }
    static String yes(boolean v) { return v?Lang.s(R.string.yes):Lang.s(R.string.no); }
    static boolean enabled(Map<String,String> cfg,String key) { return "1".equals(cfg.get(key)); }

    void change(String key,String next,String label) {
        if(old(key).equals(next)) return;
        if(next.isEmpty()) cleared.add(key); else changes.put(key,next);
        String line=label+"\n"+value(old(key))+" → "+value(next);
        if("description".equals(key) && old(key).length()+next.length()>700)
            line=label+"\n"+old(key).length()+" → "+next.length()+" "+Lang.s(R.string.characters)+"\n"+next.substring(0,Math.min(next.length(),300))+"…";
        rows.add(line);
    }
    void toggle(String key,boolean next,String label) {
        if(enabled(before,key)==next) return;
        changes.put(key,next?"1":"0");
        rows.add(label+"  ·  "+yes(!next)+" → "+yes(next));
    }
    void notes(String text,int max) {
        check(text.length()<=max,Lang.s(R.string.the_note_is_too_long_character)+max+".");
        change("description",text,Lang.s(R.string.notes));
    }
    String review() {
        check(!rows.isEmpty(),Lang.s(R.string.the_values_have_not_changed));
        if(!cleared.isEmpty()) changes.put("delete",String.join(",",cleared));
        return String.join("\n\n",rows);
    }
    GuestPlan save(Cluster.Item g,String title,boolean risk,String note) {
        check(g.vm()||"lxc".equals(g.type),Lang.s(R.string.select_a_ct_or_vm));
        return GuestPlan.edit(g,before,"/config",title,review()+(note.isEmpty()?"":"\n\n"+note),risk,changes);
    }

    static boolean domain(String host) {
        if(host.isEmpty() || host.length()>253) return false;
        for(String part:host.split("\\.",-1)) {
            if(!part.matches("[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?")) return false;
        }
        return true;
    }
    static boolean ipv4(String s) {
        if(!s.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) return false;
        for(String part:s.split("\\.")) if((part.length()>1 && part.startsWith("0")) || Integer.parseInt(part)>255) return false;
        return true;
    }
    static boolean ip(String address) {
        if(ipv4(address)) return true;
        if(address.length()>45 || !address.contains(":") || !address.matches("[0-9A-Fa-f:.]+")) return false;
        // A numeric IPv6 literal only. Never resolve a user-provided hostname.
        try { InetAddress.getByName(address); return true; }
        catch(UnknownHostException e) { return false; }
    }
    static String dnsList(String text,boolean servers) {
        if(text.trim().isEmpty()) return "";
        String[] parts=text.trim().split("[,;\\s]+");
        check(parts.length>0 && parts.length<=(servers?3:6),Lang.s(R.string.enter_up_to_3_servers_and));
        for(String p:parts) {
            if(servers) check(ip(p),Lang.s(R.string.enter_dns_server_ip_addresses));
            else check(domain(p)||p.equals("."),Lang.s(R.string.invalid_search_domain));
        }
        return String.join(" ",parts);
    }
    static GuestPlan dns(Cluster.Item g,Map<String,String> cfg,String servers,String search) {
        check("lxc".equals(g.type),Lang.s(R.string.select_a_container));
        Options o=new Options(cfg);
        if(!o.old("nameserver").equals(servers)) o.change("nameserver",dnsList(servers,true),Lang.s(R.string.dns_servers));
        if(!o.old("searchdomain").equals(search)) o.change("searchdomain",dnsList(search,false),Lang.s(R.string.search_domains));
        return o.save(g,Lang.s(R.string.save_dns),true,networkWarning());
    }

    static GuestPlan general(Cluster.Item g,Map<String,String> cfg,String name,String tags,String notes) {
        Options o=new Options(cfg);
        String key=g.vm()?"name":"hostname";
        if(!o.old(key).equals(name)) {
            check(domain(name),Lang.s(R.string.enter_a_valid_host_name));
            o.change(key,name,Lang.s(R.string.name));
        }
        if(!o.old("tags").equals(tags)) {
            Set<String> normalized=new LinkedHashSet<>();
            if(!tags.isEmpty()) for(String t:tags.split("[,;\\s]+")) {
                check(t.matches("[a-zA-Z0-9_][a-zA-Z0-9_.+:-]*"),Lang.s(R.string.invalid_tag));
                normalized.add(t);
            }
            check(tags.isEmpty()||!normalized.isEmpty(),Lang.s(R.string.invalid_tag));
            o.change("tags",String.join(";",normalized),Lang.s(R.string.tags_2));
        }
        o.notes(notes,8192);
        return o.save(g,Lang.s(R.string.save_details),false,o.changes.containsKey(key)?
                Lang.s(R.string.after_renaming_reopen_the_guest_from):"");
    }

    static String part(String raw,String key) {
        for(String p:raw.split(",")) {
            if(p.startsWith(key+"=")) return p.substring(key.length()+1);
            if(!p.isEmpty() && !p.contains("=") && (key.equals("order")||key.equals("mac"))) return p;
        }
        return "";
    }
    static String integer(String value,String label,int low,int high) {
        return value.isEmpty()?"":Integer.toString(number(value,label,low,high));
    }

    static GuestPlan startup(Cluster.Item g,Map<String,String> cfg,boolean autostart,boolean protection,
                             String order,String up,String down) {
        Options o=new Options(cfg);
        o.toggle("onboot",autostart,Lang.s(R.string.start_at_boot));
        o.toggle("protection",protection,Lang.s(R.string.deletion_protection));
        String raw=o.old("startup");
        if(!part(raw,"order").equals(order) || !part(raw,"up").equals(up) || !part(raw,"down").equals(down)) {
            Map<String,String> values=new LinkedHashMap<>();
            values.put("order",integer(order,Lang.s(R.string.order),0,999999));
            values.put("up",integer(up,Lang.s(R.string.delay_s),0,86400));
            values.put("down",integer(down,Lang.s(R.string.shutdown_timeout_s),0,86400));
            o.change("startup",merge(raw,values,"order"),Lang.s(R.string.order_and_timeouts));
        }
        boolean disabling=enabled(cfg,"protection") && !protection;
        return o.save(g,Lang.s(R.string.save_options),disabling,disabling?
            Lang.s(R.string.you_are_disabling_deletion_protection_for):"");
    }

    // Retain every property outside the edited subset, including MAC, IPv6 and rate limits.
    static String merge(String raw,Map<String,String> edits,String defaultKey) {
        List<String> out=new ArrayList<>();
        Map<String,String> todo=new LinkedHashMap<>(edits);
        for(String entry:raw.split(",")) {
            if(entry.isEmpty()) continue;
            String k=entry.contains("=")?entry.substring(0,entry.indexOf('=')):defaultKey;
            if(!todo.containsKey(k)) out.add(entry);
            else {
                String v=todo.remove(k);
                if(!v.isEmpty()) out.add(k+"="+v);
            }
        }
        for(Map.Entry<String,String> e:todo.entrySet())
            if(!e.getValue().isEmpty()) out.add(e.getKey()+"="+e.getValue());
        return String.join(",",out);
    }

    static String networkWarning() {
        return Lang.s(R.string.incorrect_settings_can_interrupt_network_access);
    }
    static GuestPlan network(Cluster.Item g,Map<String,String> cfg,String key,String bridge,String address,
                             String gateway,String vlan,boolean firewall) {
        check("lxc".equals(g.type) && key.matches("net[0-9]+") && cfg.containsKey(key),
              Lang.s(R.string.select_a_container_interface));
        String raw=cfg.get(key);
        Map<String,String> edits=new LinkedHashMap<>();
        if(!part(raw,"bridge").equals(bridge)) {
            check(GuestPlan.identifier(bridge),Lang.s(R.string.enter_a_valid_network_bridge));
            edits.put("bridge",bridge);
        }
        if(!address.isEmpty() && !address.equals("dhcp") && !address.equals("manual")) {
            String[] halves=address.split("/",-1);
            check(halves.length==2 && ipv4(halves[0]),Lang.s(R.string.enter_an_ipv4_address_with_a));
            number(halves[1],Lang.s(R.string.ipv4_prefix),0,32);
        }
        check(gateway.isEmpty() || (address.contains("/") && ipv4(gateway)),
                Lang.s(R.string.a_gateway_requires_a_static_ipv4));
        if(!part(raw,"ip").equals(address)) edits.put("ip",address);
        if(!part(raw,"gw").equals(gateway)) edits.put("gw",gateway);
        if(!part(raw,"tag").equals(vlan)) edits.put("tag",integer(vlan,"VLAN",1,4094));
        if("1".equals(part(raw,"firewall"))!=firewall) edits.put("firewall",firewall?"1":"0");
        Options o=new Options(cfg);
        o.change(key,merge(raw,edits,""),key);
        return o.save(g,Lang.s(R.string.save_network),true,networkWarning());
    }
}
