package space.calisil.proxboard;

import android.widget.*;
import java.util.*;

final class NodeSettings extends OperationWindow {
    private final String node;

    NodeSettings(MainActivity host,Board board,String node) {
        super(host,board);
        this.node=node;
        home();
    }

    private void home() {
        page(Lang.s(R.string.node_settings),node,null,455);
        section(Lang.s(R.string.system));
        link(Lang.s(R.string.node_options),Lang.s(R.string.notes_boot_delay_ram_and_wake),
                ()->section("config",Lang.s(R.string.node_options),this::options,705));
        link("DNS",Lang.s(R.string.dns_servers_and_search_domains),
                ()->section("dns",Lang.s(R.string.node_dns),this::dns,610));
        link(Lang.s(R.string.time_zone),Lang.s(R.string.node_local_time),
                ()->section("time",Lang.s(R.string.time_zone),this::time,390));
        info(Lang.s(R.string.changes_apply_to_this_entire_node));
    }

    private void section(String key,String title,java.util.function.Consumer<Map<String,String>> render,int height) {
        page(title,node,this::home,height);
        load(()->ops.node(node,key),render,()->section(key,title,render,height));
    }

    private void options(Map<String,String> c) {
        EditText text=notes(c.getOrDefault("description",""));
        LinearLayout row=columns();
        EditText delay=numeric(row,Lang.s(R.string.boot_delay_s_2),c.getOrDefault("startall-onboot-delay",""));
        delay.setHint("0–300");
        EditText ram=numeric(row,Lang.s(R.string.ram_target),c.getOrDefault("ballooning-target",""));
        ram.setHint("0–100");
        info(Lang.s(R.string.the_delay_applies_to_guests_that));
        EditText mac=name("Wake-on-LAN  ·  MAC",Options.part(c.getOrDefault("wakeonlan",""),"mac"));
        mac.setHint("00:11:22:33:44:55");
        info(Lang.s(R.string.clearing_the_mac_address_removes_the));
        submit(Lang.s(R.string.review_changes),()->confirm(NodePlan.settings(node,c,text.getText().toString(),
                value(delay),value(ram),value(mac)),null));
    }

    private void dns(Map<String,String> c) {
        EditText search=name(Lang.s(R.string.search_domains),c.getOrDefault("search",""));
        EditText first=name("DNS 1",c.getOrDefault("dns1",""));
        EditText second=name("DNS 2",c.getOrDefault("dns2",""));
        EditText third=name("DNS 3",c.getOrDefault("dns3",""));
        info(Lang.s(R.string.enter_up_to_three_ipv4_or));
        submit(Lang.s(R.string.review_changes),()->confirm(NodePlan.dns(node,c,value(search),value(first),
                value(second),value(third)),null));
    }

    private void time(Map<String,String> c) {
        String current=c.getOrDefault("timezone","");
        List<String> zones=new ArrayList<>();
        for(String id:TimeZone.getAvailableIDs()) if(id.contains("/") || id.equals("UTC")) zones.add(id);
        Collections.sort(zones);
        if(!zones.contains(current)) zones.add(0,Options.value(current));
        Spinner zone=choose(Lang.s(R.string.time_zone),zones,zones.indexOf(Options.value(current)));
        info(Lang.s(R.string.this_device_provides_the_time_zone));
        submit(Lang.s(R.string.review_changes),()->confirm(NodePlan.time(node,c,
                zones.get(zone.getSelectedItemPosition())),null));
    }
}
