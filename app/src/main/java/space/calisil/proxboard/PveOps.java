package space.calisil.proxboard;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.*;
import java.util.function.Consumer;
import org.json.*;

/** One confirmed plan per call. Writes are never retried, including when a task times out. */
final class PveOps {
    interface Transport {
        Object get(String path) throws Exception;
        Object write(String method, String path, Map<String,String> values) throws Exception;
    }
    private final Transport api;
    PveOps(Transport api) { this.api=api; }

    private static boolean flag(JSONObject o,String key) {
        return o.optBoolean(key,false) || o.optInt(key,0)==1;
    }

    static final class Guest {
        final Cluster.Item item;
        final Map<String,String> cfg=new TreeMap<>();
        final String state, uid;
        final boolean ha;

        Guest(Cluster.Item item,JSONObject config,JSONObject status) throws IOException {
            this.item=item;
            if(flag(config,"template") || flag(status,"template")) throw new IOException(Lang.s(R.string.templates_cannot_be_managed_here));
            for(Iterator<String> it=config.keys();it.hasNext();) {
                String k=it.next();
                if(k.matches("memory|swap|cores|cpulimit|sockets|vcpus|balloon|digest|lock|rootfs|name|hostname|description|tags|startup|nameserver|searchdomain|(net|scsi|virtio|ide|sata|mp)[0-9]+") && !config.isNull(k))
                    cfg.put(k,config.optString(k));
            }
            for(String key:Arrays.asList("protection","onboot"))
                cfg.put(key,flag(config,key)?"1":"0");
            if(flag(status,"protection")) cfg.put("protection","1");
            if(!status.optString("lock","").isEmpty() && !status.isNull("lock")) cfg.put("lock",status.optString("lock"));
            String name=config.optString(item.vm()?"name":"hostname","");
            if(!name.isEmpty() && !name.equals(item.name) && !name.startsWith(item.name+"."))
                throw new IOException(Lang.s(R.string.guest_name_changed_refresh_the_dashboard));
            String raw=status.optString("status","unknown");
            String qmp=status.optString("qmpstatus","");
            state=("paused".equals(qmp) || "suspended".equals(raw))?"paused":raw;
            uid=status.optString("uid","");
            JSONObject haInfo=status.optJSONObject("ha");
            ha=haInfo!=null && (flag(haInfo,"managed") || haInfo.has("state")) || flag(status,"ha");
        }
        boolean sameAs(Guest other) {
            return uid.equals(other.uid) && !cfg.getOrDefault("digest","").isEmpty() &&
                    cfg.get("digest").equals(other.cfg.get("digest")) &&
                    Objects.equals(cfg.get("hostname"),other.cfg.get("hostname")) &&
                    Objects.equals(cfg.get("name"),other.cfg.get("name"));
        }
        void checkUnlocked() throws IOException {
            String lock=cfg.get("lock");
            if (lock!=null && !lock.isEmpty() && !("suspended".equals(lock) && item.vm()))
                throw new IOException(Lang.s(R.string.another_pve_task_is_in_progress));
        }
    }

    Guest load(Cluster.Item item) throws Exception {
        if(item.host() || !GuestPlan.identifier(item.node)) throw new IllegalArgumentException(Lang.s(R.string.select_a_ct_or_vm));
        JSONObject cfg=(JSONObject)api.get(item.path()+"/config");
        JSONObject status=(JSONObject)api.get(item.path()+"/status/current");
        Guest guest=new Guest(item,cfg,status);
        guest.checkUnlocked();
        return guest;
    }

    static final class Inventory {
        final List<String> stores=new ArrayList<>(), media=new ArrayList<>(), bridges=new ArrayList<>();
        final Map<String,Long> free=new HashMap<>();
        String next="";
        boolean partial;
    }

    Inventory inventory(String node,boolean vm,boolean creation) throws Exception {
        GuestPlan.check(GuestPlan.identifier(node),Lang.s(R.string.invalid_node));
        Inventory result=new Inventory();
        String root="/nodes/"+node;
        String type=vm?"iso":"vztmpl";
        JSONArray stores=(JSONArray)api.get(root+"/storage?enabled=1");
        for(int i=0;i<stores.length();i++) {
            JSONObject s=stores.getJSONObject(i);
            String key=s.optString("storage");
            if(!GuestPlan.identifier(key) || !flag(s,"active") || (s.has("enabled") && !flag(s,"enabled"))) continue;
            List<String> kinds=Arrays.asList(s.optString("content").split("[,;\\s]+"));
            if(kinds.contains(vm?"images":"rootdir")) {
                result.stores.add(key);
                result.free.put(key,s.optLong("avail",-1));
            }
            if(!creation || !kinds.contains(type)) continue;
            try {
                JSONArray list=(JSONArray)api.get(root+"/storage/"+key+"/content?content="+type);
                for(int k=0;k<list.length();k++) {
                    JSONObject file=list.getJSONObject(k);
                    String vol=file.optString("volid");
                    if(vol.startsWith(key+":"+type+"/") && !vol.contains(",") && !vol.contains("\n")) result.media.add(vol);
                }
            } catch(PveClient.HttpError ex) {
                if(ex.code==401) throw ex;
                result.partial=true;
            }
        }
        Collections.sort(result.stores);
        Collections.sort(result.media);
        if(creation) {
            result.next=String.valueOf(api.get("/cluster/nextid"));
            try {
                JSONArray network=(JSONArray)api.get(root+"/network");
                for(int i=0;i<network.length();i++) {
                    JSONObject n=network.getJSONObject(i);
                    String iface=n.optString("iface");
                    if(("bridge".equals(n.optString("type")) || "OVSBridge".equals(n.optString("type"))) &&
                            GuestPlan.identifier(iface) && (!n.has("active") || flag(n,"active"))) result.bridges.add(iface);
                }
            } catch(PveClient.HttpError ex) {
                if(ex.code==401) throw ex;
                result.partial=true;
            }
            Collections.sort(result.bridges);
        }
        return result;
    }

    Map<String,String> node(String name,String section) throws Exception {
        JSONObject obj=(JSONObject)api.get(NodePlan.path(name,section));
        Map<String,String> data=new TreeMap<>();
        String keys=section.equals("time")?"timezone":section.equals("dns")?"search|dns[123]":
                "digest|description|startall-onboot-delay|ballooning-target|wakeonlan";
        for(Iterator<String> it=obj.keys();it.hasNext();) {
            String k=it.next();
            if(k.matches(keys) && !obj.isNull(k)) data.put(k,obj.optString(k));
        }
        return data;
    }

    void execute(Plan request,Guest shown,String password,Consumer<String> progress) throws Exception {
        if(request instanceof NodePlan) {
            NodePlan change=(NodePlan)request;
            if(!change.snapshot.equals(node(change.node,change.section)))
                throw new IOException(Lang.s(R.string.node_settings_have_changed_reopen_them));
            progress.accept(Lang.s(R.string.saving_node_settings));
            await(api.write(change.method,change.path,change.params),true,180,progress);
            return;
        }
        GuestPlan plan=(GuestPlan)request;
        if(plan.create) {
            Object free=api.get("/cluster/nextid?vmid="+plan.id);
            GuestPlan.check(String.valueOf(plan.id).equals(String.valueOf(free)),Lang.s(R.string.check_the_id_it_might_already));
        } else {
            Guest current=load(shown.item);
            boolean correctTarget=plan.removing()?plan.path.equals(shown.item.path()) && plan.name.equals(shown.item.name):
                    plan.path.startsWith(shown.item.path()+"/");
            if(!current.sameAs(shown) || !correctTarget || !shown.state.equals(current.state))
                throw new IOException(Lang.s(R.string.guest_state_or_configuration_changed_reopen));
            if(plan.removing()) {
                String blocked=GuestPlan.deletionBlock(current.item,current.cfg,current.state,current.ha);
                if(blocked!=null) throw new IOException(blocked);
            }
            if(plan.power!=null && (!current.state.equals(plan.expectedState) || !plan.power.allowed(plan.vm,current.state)))
                throw new IOException(Lang.s(R.string.the_guest_state_does_not_allow));
            if(plan.hardRestartCT() && current.ha) throw new IOException(Lang.s(R.string.hard_reset_is_unavailable_for_ha));
        }
        Map<String,String> data=new LinkedHashMap<>(plan.params);
        if(plan.create && !plan.vm) {
            GuestPlan.check(password!=null && password.length()>=8,Lang.s(R.string.the_root_password_must_contain_at));
            data.put("password",password);
        }
        progress.accept(plan.hardRestartCT()?Lang.s(R.string.text_1_2_stopping_the_ct):Lang.s(R.string.sending_to_proxmox));
        Object response;
        try {
            response=api.write(plan.method,plan.path,data);
        } finally {
            data.remove("password");
        }
        await(response,plan.path.endsWith("/config"),plan.create?600:180,progress);
        if(!plan.hardRestartCT()) return;
        // Never start after a failed, uncertain or incomplete stop.
        progress.accept(Lang.s(R.string.text_2_2_checking_the_state_and));
        try {
            Guest stopped=load(shown.item);
            if(!"stopped".equals(stopped.state) || !stopped.sameAs(shown) || stopped.ha)
                throw new IOException(Lang.s(R.string.ct_state_or_configuration_changed_after));
            await(api.write("POST",shown.item.path()+"/status/start",Collections.emptyMap()),false,180,progress);
        } catch(Exception failure) {
            throw new IOException(Lang.s(R.string.stop_completed_ct_startup_was_not)+
                    PveClient.message(failure,false));
        }
    }

    private void await(Object response,boolean sync,int seconds,Consumer<String> progress) throws Exception {
        if(sync && response==JSONObject.NULL) return;
        String upid=String.valueOf(response);
        String[] parts=upid.split(":",-1);
        if(parts.length<4 || !"UPID".equals(parts[0]) || !GuestPlan.identifier(parts[1]) || upid.contains("/"))
            throw new IOException(Lang.s(R.string.no_confirmation_received_check_pve_tasks));
        String path="/nodes/"+parts[1]+"/tasks/"+URLEncoder.encode(upid,"UTF-8")+"/status";
        long start=System.nanoTime();
        progress.accept(Lang.s(R.string.proxmox_is_running_a_task_on)+parts[1]+"…");
        while(System.nanoTime()-start<seconds*1_000_000_000L) {
            JSONObject result;
            try { result=(JSONObject)api.get(path); }
            catch(Exception e) { throw new IOException(Lang.s(R.string.could_not_confirm_the_result_check)+parts[1]+". "+PveClient.message(e,false)); }
            if("stopped".equals(result.optString("status"))) {
                String exit=result.optString("exitstatus","");
                if("OK".equals(exit)) return;
                String reason=exit.startsWith("WARNINGS:")?Lang.s(R.string.task_completed_with_warnings):
                        Lang.s(R.string.proxmox_did_not_confirm_successful_task);
                throw new IOException(reason+Lang.s(R.string.check_the_task_log_on_node)+parts[1]+".");
            }
            if(!"running".equals(result.optString("status"))) break;
            Thread.sleep(1400);
        }
        throw new IOException(Lang.s(R.string.the_task_may_still_be_running)+parts[1]+Lang.s(R.string.before_retrying));
    }
}
