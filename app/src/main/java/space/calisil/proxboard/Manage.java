package space.calisil.proxboard;

import android.widget.*;
import java.util.*;
import static space.calisil.proxboard.GuestPlan.Power.*;

final class Manage extends OperationWindow {
    final Cluster.Item item;
    private final String target;
    private PveOps.Guest guest;

    Manage(MainActivity host,Board board,Cluster.Item item) {
        super(host,board);
        this.item=item;
        target=item.label()+"  ·  "+item.name+"  ·  "+item.node;
        reload();
    }

    private void reload() {
        page(Lang.s(R.string.manage_guest),target,null,675);
        load(()->ops.load(item), g->{ guest=g; overview(); },this::reload);
    }

    private TextView power(GuestPlan.Power action) {
        TextView v=button(Lang.s(action.label),false,()->confirm(GuestPlan.power(item,guest.state,action),guest));
        if(action.force) {
            v.setTextColor(RED);
            press(v,0xff33202b,12,0xff603440,()->confirm(GuestPlan.power(item,guest.state,action),guest));
        } else if(action==START || action==RESUME) v.setTextColor(MINT);
        else if(action==REBOOT) v.setTextColor(GOLD);
        return pad(v,6,9);
    }

    private void commands(GuestPlan.Power... options) {
        LinearLayout row=row();
        for(GuestPlan.Power action:options) {
            if(!action.allowed(item.vm(),guest.state) || (guest.ha && !item.vm() && action==RESET)) continue;
            if(row.getChildCount()>0) gap(row,8);
            grow(row,power(action));
        }
        if(row.getChildCount()>0) { body.addView(row); gap(body,9); }
    }

    private void overview() {
        page(Lang.s(R.string.manage_guest),target,null,675);
        LinearLayout status=row();
        grow(status,title(Lang.s(R.string.power)));
        boolean suspended="suspended".equals(guest.cfg.get("lock"));
        String state=suspended?Lang.s(R.string.hibernating):Fmt.state(guest.state);
        status.addView(txt("●  "+state,14,"running".equals(guest.state)?MINT:GOLD,true));
        gap(status,10); add(status,pad(button(Lang.s(R.string.refresh),false,this::reload),9,4),AUTO,48,0);
        body.addView(status);gap(body,10);
        if(suspended) {
            commands(START);
            info(Lang.s(R.string.start_the_machine_from_its_saved));
            return;
        }
        commands(START,RESUME);
        commands(SHUTDOWN,REBOOT,SUSPEND);
        if(!item.vm()) {
            if("running".equals(guest.state)) info(Lang.s(R.string.lxc_suspension_is_experimental_and_requires));
            else if("stopped".equals(guest.state)) info(Lang.s(R.string.resume_restores_a_saved_lxc_state));
        }
        if(guest.ha) info(Lang.s(R.string.ha_manages_this_guest_the_cluster));
        if(!"running".equals(guest.state) && !"paused".equals(guest.state) && !"stopped".equals(guest.state)) {
            info(Lang.s(R.string.unknown_guest_state_refresh_before_sending)); return;
        }
        section(Lang.s(R.string.configuration));
        String cores=GuestPlan.cores(item.vm(),guest.cfg);
        String sockets=item.vm()?" × "+guest.cfg.getOrDefault("sockets","1"):"";
        link(Lang.s(R.string.cpu_and_memory),(cores.isEmpty()?Lang.s(R.string.no_core_limit):Lang.s(R.string.cpu_cores_2)+cores+sockets)+
                "  ·  "+GuestPlan.memory(guest.cfg)+" MiB RAM",this::resources);
        int volumes=GuestPlan.disks(item.vm(),guest.cfg).size();
        link(Lang.s(R.string.disks_and_storage),volumes>0?Lang.s(R.string.pve_volumes)+volumes+Lang.s(R.string.expand_or_add_a_disk):Lang.s(R.string.add_disk),this::disks);
        link(Lang.s(R.string.more_settings),item.vm()?Lang.s(R.string.name_notes_startup_and_protection):
                Lang.s(R.string.name_startup_protection_dns_and_network),this::options);
        if(STOP.allowed(item.vm(),guest.state)) {
            section(Lang.s(R.string.forced_actions));
            commands(STOP,RESET);
        }
        section(Lang.s(R.string.deletion));
        String block=GuestPlan.deletionBlock(item,guest.cfg,guest.state,guest.ha);
        if(block!=null) info(block);
        else {
            GuestPlan deletion=GuestPlan.remove(item,guest.cfg,guest.state,guest.ha);
            TextView remove=button(deletion.title,false,()->{});
            remove.setTextColor(RED);
            press(remove,0xff33202b,12,0xff603440,()->confirm(deletion,guest));
            body.addView(remove);
        }
    }

    private void options() {
        page(Lang.s(R.string.more_settings),target,this::overview,610);
        section(Lang.s(R.string.general));
        link(Lang.s(R.string.guest_details),Lang.s(R.string.name_tags_and_notes),this::general);
        link(Lang.s(R.string.startup_and_protection),
                Lang.s(R.string.start_at_boot_order_and_deletion),this::startup);
        if(!item.vm()) {
            section(Lang.s(R.string.network_2));
            link("DNS",Lang.s(R.string.dns_servers_and_search_domains),this::dns);
            for(String key:guest.cfg.keySet()) if(key.matches("net[0-9]+")) {
                String raw=guest.cfg.get(key);
                link(key+"  ·  "+Options.part(raw,"name"),Options.part(raw,"bridge")+"  ·  "+
                    Options.value(Options.part(raw,"ip")),()->network(key));
            }
        }
        backOnly();
    }

    private void general() {
        page(Lang.s(R.string.guest_details),target,this::options,575);
        Map<String,String> c=guest.cfg;
        EditText name=name(item.vm()?Lang.s(R.string.machine_name):Lang.s(R.string.host_name),c.getOrDefault(item.vm()?"name":"hostname",""));
        EditText tags=name(Lang.s(R.string.tags_2),c.getOrDefault("tags",""));
        tags.setHint(Lang.s(R.string.separate_with_semicolons));
        EditText notes=notes(c.getOrDefault("description",""));
        submit(Lang.s(R.string.review_changes),()->confirm(Options.general(item,c,value(name),value(tags),
                notes.getText().toString()),guest));
    }

    private void startup() {
        page(Lang.s(R.string.startup_and_protection),target,this::options,610);
        Map<String,String> c=guest.cfg;
        String raw=c.getOrDefault("startup","");
        Switch boot=toggle(Lang.s(R.string.start_at_boot_2),Options.enabled(c,"onboot"));
        EditText order=numeric(body,Lang.s(R.string.order),Options.part(raw,"order"));
        order.setHint(Lang.s(R.string.text_default));
        LinearLayout row=columns();
        EditText up=numeric(row,Lang.s(R.string.delay_s),Options.part(raw,"up"));
        EditText down=numeric(row,Lang.s(R.string.shutdown_timeout_s),Options.part(raw,"down"));
        info(Lang.s(R.string.lower_numbers_start_first_the_delay));
        Switch protection=toggle(Lang.s(R.string.deletion_protection),Options.enabled(c,"protection"));
        submit(Lang.s(R.string.review_changes),()->confirm(Options.startup(item,c,boot.isChecked(),
                protection.isChecked(),value(order),value(up),value(down)),guest));
    }

    private void dns() {
        page("DNS",target,this::options,455);
        Map<String,String> c=guest.cfg;
        EditText servers=name(Lang.s(R.string.dns_servers),c.getOrDefault("nameserver",""));
        EditText search=name(Lang.s(R.string.search_domains),c.getOrDefault("searchdomain",""));
        info(Lang.s(R.string.separate_entries_with_spaces_clearing_a));
        submit(Lang.s(R.string.review_changes),()->confirm(Options.dns(item,c,value(servers),value(search)),guest));
    }

    private void network(String key) {
        String raw=guest.cfg.get(key);
        page(key+"  ·  "+Options.part(raw,"name"),target,this::options,670);
        EditText bridge=name(Lang.s(R.string.network_bridge),Options.part(raw,"bridge"));
        EditText address=name(Lang.s(R.string.ipv4_or_mode),Options.part(raw,"ip"));
        address.setHint("dhcp / manual / 192.0.2.10/24");
        EditText gateway=name(Lang.s(R.string.ipv4_gateway),Options.part(raw,"gw"));
        EditText vlan=numeric(body,"VLAN",Options.part(raw,"tag"));
        vlan.setHint(Lang.s(R.string.untagged));
        Switch firewall=toggle(Lang.s(R.string.interface_firewall),"1".equals(Options.part(raw,"firewall")));
        info(Lang.s(R.string.for_dhcp_enter_dhcp_and_clear));
        submit(Lang.s(R.string.review_changes),()->confirm(Options.network(item,guest.cfg,key,value(bridge),
                value(address),value(gateway),value(vlan),firewall.isChecked()),guest));
    }

    private void resources() {
        page(Lang.s(R.string.cpu_and_memory),target,this::overview);
        Map<String,String> cfg=guest.cfg;
        info(Lang.s(R.string.enter_the_new_values_only_changed));
        LinearLayout row=columns();
        EditText ram=numeric(row,"RAM (MiB)",GuestPlan.memory(cfg));
        EditText cores=numeric(row,item.vm()?Lang.s(R.string.cores_per_socket):Lang.s(R.string.cpu_cores),GuestPlan.cores(item.vm(),cfg));
        row=columns();
        EditText cap=field(row,Lang.s(R.string.cpu_limit_2),"",android.text.InputType.TYPE_CLASS_NUMBER);
        // The numeric keyboard on older Polish tablets may offer only the decimal comma.
        cap.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
        cap.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        cap.setText(Lang.decimal(cfg.getOrDefault("cpulimit","0")));
        cap.setSelection(cap.length());
        EditText swap=item.vm()?null:numeric(row,"Swap (MiB)",cfg.getOrDefault("swap","512"));
        info(Lang.s(R.string.cpu_limit_caps_total_cpu_time));
        if(!item.vm()) {
            cores.setHint(Lang.s(R.string.unlimited_2));
            info(Lang.s(R.string.leave_the_core_count_blank_for));
        } else {
            info(Lang.s(R.string.the_number_of_cpu_sockets_will)+cfg.getOrDefault("sockets","1")+").");
        }
        info(Lang.s(R.string.text_1_gib_1024_mib_some_changes));
        submit(Lang.s(R.string.review_changes),()->confirm(GuestPlan.resources(item,cfg,value(ram),value(cores),
                swap==null?"":value(swap),value(cap).replace(',','.')),guest));
    }

    private void disks() {
        page(Lang.s(R.string.disks_and_storage),target,this::overview);
        List<GuestPlan.Disk> disks=GuestPlan.disks(item.vm(),guest.cfg);
        section(Lang.s(R.string.pve_managed_volumes));
        if(disks.isEmpty()) info(Lang.s(R.string.no_resizable_disks_with_a_known));
        for(GuestPlan.Disk d:disks)
            link(d.label(),Fmt.bytes(d.bytes)+Lang.s(R.string.expand),()->resize(d));
        info(Lang.s(R.string.cd_drives_host_directories_and_disks));
        submit(Lang.s(R.string.add_disk_2),this::addDisk);
    }

    private void resize(GuestPlan.Disk disk) {
        page(Lang.s(R.string.expand_disk),target,this::disks);
        section(Lang.s(R.string.selected_volume));
        pair(body,disk.label(),Fmt.bytes(disk.bytes));
        gap(body,14);
        EditText size=numeric(body,Lang.s(R.string.new_capacity_gib),"");
        size.setHint(Lang.s(R.string.target_size));
        info(Lang.s(R.string.enter_the_total_capacity_after_resizing));
        submit(Lang.s(R.string.review_change),()->confirm(GuestPlan.resize(item,guest.cfg,disk.key,value(size)),guest));
    }

    private void addDisk() {
        page(Lang.s(R.string.add_disk),target,this::disks);
        load(()->ops.inventory(item.node,item.vm(),false),options->{
            if(options.stores.isEmpty()) {
                info(Lang.s(R.string.no_suitable_storage_is_available_on));
                submit(Lang.s(R.string.refresh),this::addDisk);
                return;
            }
            Spinner store=storage(body,options);
            EditText size=numeric(body,Lang.s(R.string.capacity_gib),"8");
            EditText mount=item.vm()?null:name(Lang.s(R.string.mount_point),"/mnt/dane");
            info(item.vm()?Lang.s(R.string.the_new_disk_will_use_a):
                    Lang.s(R.string.choose_a_new_or_empty_directory));
            submit(Lang.s(R.string.review_disk),()->confirm(GuestPlan.addDisk(item,guest.cfg,
                    options.stores.get(store.getSelectedItemPosition()),value(size),mount==null?"":value(mount)),guest));
        },this::addDisk);
    }
}
