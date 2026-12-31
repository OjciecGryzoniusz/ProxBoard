package space.calisil.proxboard;

import android.widget.*;
import java.util.*;

final class Provision extends OperationWindow {
    private final List<String> nodes=new ArrayList<>();
    private String node;
    private boolean vm;

    Provision(MainActivity host,Board board,Cluster snapshot,String selected) {
        super(host,board);
        node=selected;
        if(snapshot!=null) for(Cluster.Item n:snapshot.nodes) if(n.live()) nodes.add(n.node);
        chooseType();
    }

    private void chooseType() {
        page(Lang.s(R.string.create_guest),Lang.s(R.string.step_1_2_type_and_node),null,430);
        if(nodes.isEmpty()) {
            info(Lang.s(R.string.no_nodes_online_refresh_the_dashboard));
            return;
        }
        section(Lang.s(R.string.guest_type));
        LinearLayout choices=row();
        body.addView(choices);gap(body,12);
        info(vm?Lang.s(R.string.linux_kvm_machine_with_a_scsi):
                Lang.s(R.string.unprivileged_container_from_an_lxc_template));
        Spinner target=choose(Lang.s(R.string.target_node),nodes,nodes.indexOf(node));
        TextView ct=button(Lang.s(R.string.lxc_container),!vm,()->changeType(false,target));
        TextView machine=button(Lang.s(R.string.virtual_machine),vm,()->changeType(true,target));
        grow(choices,ct);gap(choices,8);grow(choices,machine);
        info(Lang.s(R.string.storage_images_and_network_bridges_will));
        submit(Lang.s(R.string.next),()->{ node=nodes.get(target.getSelectedItemPosition()); configure(); });
    }

    private void changeType(boolean machine,Spinner target) {
        if(vm==machine) return;
        node=nodes.get(target.getSelectedItemPosition());
        vm=machine;
        chooseType();
    }

    private void configure() {
        page(vm?Lang.s(R.string.new_virtual_machine):Lang.s(R.string.new_container),Lang.s(R.string.step_2_2)+node,this::chooseType,vm?665:745);
        load(()->ops.inventory(node,vm,true),this::form,this::configure);
    }

    private void form(PveOps.Inventory options) {
        if(options.partial) info(Lang.s(R.string.some_resources_are_unavailable_check_your));
        if(options.stores.isEmpty() || (!vm && options.media.isEmpty())) {
            info(options.stores.isEmpty()?Lang.s(R.string.no_active_storage_of_type)+(vm?"images":"rootdir")+Lang.s(R.string.on_this_node):
                    Lang.s(R.string.no_lxc_templates_available_download_one));
            submit(Lang.s(R.string.refresh),this::configure);
            return;
        }
        EditText name=name(vm?Lang.s(R.string.machine_name):Lang.s(R.string.host_name),"");
        name.setHint(vm?Lang.s(R.string.e_g_linux_test):Lang.s(R.string.e_g_web_server));
        LinearLayout row=columns();
        EditText id=numeric(row,vm?Lang.s(R.string.vm_id):Lang.s(R.string.container_id),options.next);
        EditText cores=numeric(row,Lang.s(R.string.cpu_cores),vm?"2":"1");
        row=columns();
        EditText ram=numeric(row,"RAM (MiB)",vm?"2048":"1024");
        EditText size=numeric(row,Lang.s(R.string.disk_gib),vm?"32":"8");
        row=columns();
        Spinner store=storage(row,options);
        List<String> nets=new ArrayList<>(options.bridges);
        nets.add(Lang.s(R.string.no_network_adapter));
        Spinner bridge=choose(row,Lang.s(R.string.network_bridge),nets,0);
        List<String> files=new ArrayList<>(options.media);
        if(vm) files.add(Lang.s(R.string.no_iso_empty_disk));
        Spinner media=choose(vm?Lang.s(R.string.iso_image):Lang.s(R.string.lxc_template),files,0);
        if(!vm) password();
        info(vm?Lang.s(R.string.scsi_boot_disk_virtio_adapter_start):
                Lang.s(R.string.proxboard_only_uses_the_password_to));
        submit(Lang.s(R.string.review_settings),()->{
            int image=media.getSelectedItemPosition(), net=bridge.getSelectedItemPosition();
            confirm(GuestPlan.create(node,vm,value(id),value(name),value(cores),value(ram),
                    options.stores.get(store.getSelectedItemPosition()),value(size),
                    image==options.media.size()?"":files.get(image),
                    net==options.bridges.size()?"":nets.get(net)),null);
        });
    }
}
