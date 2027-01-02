package space.calisil.proxboard;

import java.util.*;

public final class CoreChecks {
    private static int n;
    static void check(boolean ok,String label) {
        if (!ok) throw new AssertionError(label);
        n++;
    }
    static void invalid(String url) {
        try {
            Address.normalize(url);
            throw new AssertionError("Rejected URL expected: "+url);
        } catch (IllegalArgumentException ok) { n++; }
    }

    static void releases() {
        String apk="https://github.com/OjciecGryzoniusz/ProxBoard/releases/download/v1.10.0/ProxBoard-1.10.0.apk";
        Release current=new Release("v1.10.0","",apk);
        check(apk.equals(current.apk),"official release asset");
        check(current.compareToInstalled("1.9.9")>0,"numeric minor");
        check(current.compareToInstalled("1.10")==0,"missing patch");
        check(current.compareToInstalled("1.10.1")<0,"do not downgrade");
        check(current.compareToInstalled("2.0.0")<0,"numeric major");
        check(new Release("1.0.12","",null).compareToInstalled("1.0.2")>0,"numeric patch");
        check(new Release("v1.10.0","",null).apk==null,"release without APK");
        for (String url:Arrays.asList(apk.replace("github.com","github.com.invalid"),
                apk.replace("OjciecGryzoniusz","other"),apk.replace("v1.10.0","v1.9.0"),
                apk+"?file=other",apk.replace("https:","http:"),apk+".exe"))
            check(new Release("v1.10.0","",url).apk==null,"rejected APK source");
        for (String tag:Arrays.asList("v1.1.0-beta","v1.1/../","v1..2","1.0.1.4","v1234567890.0.0","",null)) {
            try {
                new Release(tag,"",null);
                throw new AssertionError("Invalid tag accepted: "+tag);
            } catch (IllegalArgumentException ok) { n++; }
        }
        check(Release.due(10,0,100),"initial check");
        check(!Release.due(109,10,100),"throttle repeated requests");
        check(Release.due(110,10,100),"check due");
        check(Release.due(2,10,100),"device clock rolled back");
    }
    static Cluster.Item node(String name,long n,double cpu,String status) {
        return new Cluster.Item("node",name,name,-1,status,false,cpu,n,4,8,-1,-1,100);
    }
    static Cluster.Item disk(String name,boolean shared) {
        return new Cluster.Item("storage",name,shared?"shared":"local",-1,"available",shared,-1,-1,-1,-1,30,100,0);
    }
    static Cluster.Item guest(String name,int id,boolean active) {
        return new Cluster.Item(active?"lxc":"qemu",name,"app",id,active?"running":"stopped",false,0,1,1,2,2,20,0);
    }

    static void rejects(Runnable attempt) {
        try {
            attempt.run();
            throw new AssertionError("Invalid change accepted");
        } catch (IllegalArgumentException ok) { n++; }
    }

    static void management() {
        Cluster.Item ct=guest("node-a",101,true), vm=guest("node-b",111,false);
        Map<String,String> c=new HashMap<>();
        c.put("digest","first"); c.put("memory","2048"); c.put("cores","2");
        c.put("rootfs","fast:subvol-101-disk-0,size=8G");
        c.put("mp0","/srv/docs,mp=/mnt/docs,size=10G");
        c.put("mp2","volume=fast:subvol-101-disk-1,mp=/mnt/music,size=1536M");
        Map<String,String> v=new HashMap<>();
        v.put("digest","second"); v.put("memory","current=4096,max=8192");
        v.put("balloon","2048"); v.put("sockets","2"); v.put("cores","4"); v.put("vcpus","4");
        v.put("scsi0","file=fast:vm-111-disk-0,size=1.5T");
        v.put("scsi2","fast:vm-111-cloudinit,size=4M");
        v.put("ide2","local:iso/os.iso,media=cdrom,size=5G");
        v.put("sata3","/dev/sdc,size=64G");
        GuestPlan res=GuestPlan.resources(ct,c,"3072","3","0","0");
        check("PUT".equals(res.method) && res.path.equals("/nodes/node-a/lxc/101/config"),"target CT config");
        check(res.params.size()==4 && res.params.get("digest").equals("first") && res.params.get("memory").equals("3072")
                && res.params.get("cores").equals("3") && res.params.get("swap").equals("0"),"CT swap and limits");
        check(!res.risk && GuestPlan.resources(ct,c,"512","2","512","0").risk,"RAM decrease needs acknowledgement");
        res=GuestPlan.resources(ct,c,"2048","","512","0");
        check(res.params.size()==2 && "cores".equals(res.params.get("delete")),"remove only CT core cap");
        res=GuestPlan.resources(vm,v,"6144","4","","0");
        check(res.params.size()==2 && "current=6144,max=8192".equals(res.params.get("memory")),"preserve extra memory keys");
        rejects(()->GuestPlan.resources(ct,c,"2048","2","512","0"));
        rejects(()->GuestPlan.resources(ct,c,"2048","-1","512","0"));
        rejects(()->GuestPlan.resources(ct,c,"2048","2","1.5","0"));
        rejects(()->GuestPlan.resources(vm,v,"1024","4","","0"));
        rejects(()->GuestPlan.resources(vm,v,"4096","1","","0"));
        rejects(()->GuestPlan.resources(vm,v,"4096","","","0"));
        rejects(()->GuestPlan.resources(ct,Collections.emptyMap(),"4096","2","0","0"));
        check("1.5".equals(GuestPlan.resources(ct,c,"2048","2","512","1,5").params.get("cpulimit")),"Polish decimal cap");
        rejects(()->GuestPlan.resources(ct,c,"2048","2","512","NaN"));
        rejects(()->GuestPlan.resources(ct,c,"2048","2","512","8192.1"));
        rejects(()->GuestPlan.resources(ct,c,"2048","2","512","1e3"));
        check(GuestPlan.disks(false,c).size()==2 && GuestPlan.disks(false,c).get(0).key.equals("rootfs"),"managed mounts only");
        check(GuestPlan.disks(true,v).size()==1 && GuestPlan.disks(true,v).get(0).bytes==(1536L<<30),"VM data disks only");
        check(GuestPlan.capacity("1536M")==1610612736L && GuestPlan.capacity("8Gi")<0,"capacity units");
        GuestPlan grow=GuestPlan.resize(ct,c,"mp2","2");
        check(grow.method.equals("PUT") && grow.path.equals("/nodes/node-a/lxc/101/resize") && grow.risk,"LXC resize");
        check(grow.params.get("size").equals("2G") && grow.params.get("disk").equals("mp2")
                && grow.params.get("digest").equals("first"),"absolute size, exact slot and digest");
        for(String bad:Arrays.asList("0","7","8","+5","9223372036854775808","8.5"))
            rejects(()->GuestPlan.resize(ct,c,"rootfs",bad));
        rejects(()->GuestPlan.resize(ct,c,"mp0","30"));
        rejects(()->GuestPlan.resize(vm,v,"ide2","100"));
        rejects(()->GuestPlan.resize(vm,v,"scsi0","1536"));
        check(GuestPlan.resize(vm,v,"scsi0","1537").path.equals("/nodes/node-b/qemu/111/resize"),"VM resize");
        check("fast:8,mp=/mnt/files".equals(GuestPlan.addDisk(ct,c,"fast","8","/mnt/files").params.get("mp1")),"free mp slot");
        check("fast:24".equals(GuestPlan.addDisk(vm,v,"fast","24","").params.get("scsi1")),"free scsi slot");
        for(String bad:Arrays.asList("/mnt/docs","/mnt/music","/mnt/../etc","/mnt/..","/mnt/dir,ro=1","/home","/mnt/"))
            rejects(()->GuestPlan.addDisk(ct,c,"fast","8",bad));
        rejects(()->GuestPlan.addDisk(ct,c,"fast,ro=1","8","/mnt/data"));
        for(GuestPlan.Power action:GuestPlan.Power.values()) {
            String state=action==GuestPlan.Power.START?"stopped":action==GuestPlan.Power.RESUME?"paused":"running";
            GuestPlan p=GuestPlan.power(vm,state,action);
            check(p.method.equals("POST") && p.params.isEmpty() && p.path.endsWith("/status/"+action.endpoint),"VM "+action);
            rejects(()->GuestPlan.power(ct,"unknown",action));
        }
        GuestPlan reset=GuestPlan.power(ct,"running",GuestPlan.Power.RESET);
        check(reset.risk && reset.hardRestartCT() && reset.path.endsWith("/status/stop"),"CT reset starts with stop");
        check(!GuestPlan.power(vm,"running",GuestPlan.Power.RESET).hardRestartCT(),"direct VM reset");
        check(GuestPlan.Power.RESUME.allowed(false,"stopped") && !GuestPlan.Power.RESUME.allowed(true,"stopped"),"CT checkpoint");
        rejects(()->GuestPlan.power(ct,"running",GuestPlan.Power.START));
        rejects(()->GuestPlan.power(vm,"stopped",GuestPlan.Power.STOP));
        rejects(()->GuestPlan.power(node("host",4,0,"online"),"running",GuestPlan.Power.STOP));
        String tpl="local:vztmpl/os.tar.zst", iso="nas:iso/os.iso";
        GuestPlan a=GuestPlan.create("node-b",false,"204","test.ct","1","1024","fast","8",tpl,"vmbr9");
        check(a.create && a.method.equals("POST") && a.path.equals("/nodes/node-b/lxc") && a.id==204,"create on selected node");
        check(a.params.get("unprivileged").equals("1") && a.params.get("ostemplate").equals(tpl)
                && a.params.get("rootfs").equals("fast:8") && a.params.get("net0").contains("bridge=vmbr9,ip=dhcp"),"CT template and bridge");
        check(!a.params.containsKey("password") && !a.params.containsKey("start") && !a.params.containsKey("force"),"no secrets, autostart or overwrite in plan");
        GuestPlan b=GuestPlan.create("node-a",true,"205","linux","2","2048","fast","32",iso,"");
        check(b.path.equals("/nodes/node-a/qemu") && b.params.get("scsi0").equals("fast:32")
                && b.params.get("ide2").equals(iso+",media=cdrom") && b.params.get("boot").equals("order=scsi0;ide2"),"VM ISO installer");
        check(!b.params.containsKey("net0") && !b.params.containsKey("start"),"offline VM");
        check(!GuestPlan.create("a",true,"300","vm","1","512","fast","8","","").params.containsKey("ide2"),"optional ISO");
        for(String bad:Arrays.asList("99","1000000000","/101","abc",""))
            rejects(()->GuestPlan.create("a",false,bad,"ct","1","512","fast","8",tpl,""));
        for(String bad:Arrays.asList("","..","-host","test.","a b","a/b","a\nb"))
            rejects(()->GuestPlan.create("a",false,"300",bad,"1","512","fast","8",tpl,""));
        rejects(()->GuestPlan.create("a/b",true,"300","vm","1","512","fast","8",iso,""));
        rejects(()->GuestPlan.create("a",true,"300","vm","1","512","fast","8",tpl,""));
        rejects(()->GuestPlan.create("a",false,"300","ct","1","512","fast","8","",""));
        rejects(()->GuestPlan.create("a",true,"300","vm","1","512","fast","8",iso+",foo",""));
        rejects(()->GuestPlan.create("a",false,"300","ct","1","512","fast","8",tpl,"test,tag=2"));
    }

    static int count() { return n; }
    static void bilingual() {
        check(Lang.s(GuestPlan.Power.RESET.label).equals("Hard reset"),"switch power labels at runtime");
        check(Fmt.state("running").equals("Running") && Fmt.uptime(3800).contains(" h "),"English state and uptime");
        check(Fmt.usage(1L<<29,1L<<30).equals("0.5 / 1 GiB"),"English decimal point");
        check(GuestPlan.remove(guest("node",123,true),Collections.singletonMap("digest","v"),"stopped",false).title.equals("Delete CT"),"English action");
        check(GuestPlan.power(guest("node",123,true),"running",GuestPlan.Power.STOP).summary.contains("immediately"),"English warning");
        check(Lang.s(R.string.node_settings).equals("Node settings"),"node labels");
        check(Lang.s(R.string.check_your_username_password_login_realm).startsWith("Check"),"English login failure");
    }

    static void settingsAndDeletion() {
        Cluster.Item ct=guest("node-a",111,true),vm=guest("node-b",211,false);
        Map<String,String> c=new HashMap<>();
        c.put("digest","old");
        GuestPlan remove=GuestPlan.remove(ct,c,"stopped",false);
        check(remove.path.equals("/nodes/node-a/lxc/111") && remove.removing() && !remove.create && remove.risk && remove.params.isEmpty(),"narrow CT DELETE");
        check(remove.confirms("111","app") && !remove.confirms("0111","app") && !remove.confirms("111","App") && !remove.confirms("112","app"),"typed confirmation");
        GuestPlan delvm=GuestPlan.remove(vm,c,"stopped",false);
        check(delvm.path.equals("/nodes/node-b/qemu/211") && delvm.method.equals("DELETE") && delvm.params.isEmpty(),"VM DELETE without purge");
        for(Cluster.Item g:Arrays.asList(ct,vm)) {
            for(String s:Arrays.asList("running","paused","suspended","unknown",""))rejects(()->GuestPlan.remove(g,c,s,false));
            rejects(()->GuestPlan.remove(g,c,"stopped",true));
            rejects(()->GuestPlan.remove(g,Collections.emptyMap(),"stopped",false));
            for(String key:Arrays.asList("protection","template","lock")) {
                c.put(key,"1");
                rejects(()->GuestPlan.remove(g,c,"stopped",false));c.remove(key);
            }
        }
        rejects(()->GuestPlan.remove(node("host",4,0,"online"),c,"stopped",false));
        rejects(()->GuestPlan.remove(guest("a/b",120,true),c,"stopped",false));
        rejects(()->GuestPlan.remove(new Cluster.Item("lxc","node","",120,"stopped",false,0,1,1,2,1,2,0),c,"stopped",false));
        c.put("hostname","app");
        c.put("startup","order=4,up=20,down=90");
        GuestPlan startup=Options.startup(ct,c,true,true,"4","20","90");
        check(startup.params.size()==3 && "1".equals(startup.params.get("protection")) &&
                "1".equals(startup.params.get("onboot")) && startup.params.containsKey("digest"),"minimal options");
        c.put("protection","1");
        GuestPlan restore=Options.startup(ct,c,false,false,"","","");
        check(restore.risk && "startup".equals(restore.params.get("delete")) && "0".equals(restore.params.get("protection")),"explicit protection removal");
        rejects(()->Options.startup(ct,c,false,true,"4","20","90"));
        rejects(()->Options.startup(ct,c,true,true,"4","-1",""));
        check(Options.general(ct,c,"app","demo;server","a\nb").params.get("description").equals("a\nb"),"notes preserve lines");
        rejects(()->Options.general(ct,c,"bad host","",""));
        rejects(()->Options.general(ct,c,"app","tag=bad",""));
        check(Options.dns(ct,c,"192.0.2.1,2001:db8::1","example.org").params.get("nameserver").equals("192.0.2.1 2001:db8::1"),"IPv4 / IPv6 DNS");
        rejects(()->Options.dns(vm,c,"192.0.2.1",""));
        rejects(()->Options.dns(ct,c,"dns.example",""));
        rejects(()->Options.dns(ct,c,"1.2.3.400",""));
        rejects(()->Options.dns(ct,c,"fe80::not-ip",""));
        c.put("net0","name=eth0,bridge=vmbr7,hwaddr=02:00:00:00:00:01,ip=dhcp,ip6=auto,rate=20,type=veth");
        GuestPlan net=Options.network(ct,c,"net0","vmbr7","192.0.2.2/24","192.0.2.1","21",true);
        String raw=net.params.get("net0");
        check(net.risk && raw.contains("rate=20") && raw.contains("hwaddr=02:00:00:00:00:01") &&
                raw.contains("ip6=auto") && raw.contains("firewall=1") && raw.contains("tag=21"),"preserve NIC fields");
        rejects(()->Options.network(ct,c,"net1","vmbr7","dhcp","","",false));
        rejects(()->Options.network(ct,c,"net0","a,tag=2","dhcp","","",false));
        rejects(()->Options.network(ct,c,"net0","vmbr7","dhcp","192.0.2.1","",false));
        rejects(()->Options.network(ct,c,"net0","vmbr7","bad/24","","",false));
        rejects(()->Options.network(ct,c,"net0","vmbr7","192.0.2.2/33","","",false));
        rejects(()->Options.network(ct,c,"net0","vmbr7","dhcp","","4095",false));
        Map<String,String> n=new HashMap<>();
        n.put("digest","node-version");n.put("wakeonlan","02:00:00:00:02:01,bind-interface=vmbr7");
        NodePlan p=NodePlan.settings("test",n,"abc","45","80","02:00:00:00:02:02");
        check(p.path.equals("/nodes/test/config") && p.method.equals("PUT") && p.params.get("digest").equals("node-version"),"node PUT digest");
        check(p.params.get("wakeonlan").contains("bind-interface=vmbr7") && p.risk,"preserve WOL options");
        rejects(()->NodePlan.settings("test",n,"","301","",""));
        rejects(()->NodePlan.settings("test",n,"","","101",""));
        rejects(()->NodePlan.settings("test",n,"","","","not-mac"));
        rejects(()->NodePlan.path("test","reboot"));
        rejects(()->NodePlan.time("test",n,"invalid/zone"));
        check(NodePlan.time("test",n,"Europe/Warsaw").params.size()==1,"timezone only");
        rejects(()->NodePlan.dns("test",n,"","","192.0.2.1",""));
        rejects(()->NodePlan.dns("test",n,"","192.0.2.1","","192.0.2.2"));
        check(NodePlan.dns("test",n,"corp.test","192.0.2.1","::1","").path.equals("/nodes/test/dns"),"replace node DNS");
    }

    static void dashboard() {
        Cluster.Item a=new Cluster.Item("lxc","atlas","Zebra",101,"running",false,.8,2,500,700,17,75,63,"test;edge");
        Cluster.Item b=new Cluster.Item("qemu","other","Alpha",102,"stopped",false,0,8,0,70,0,50,0);
        Cluster.Item c=new Cluster.Item("qemu","atlas","beta",103,"running",false,.2,4,600,700,31,100,213);
        Cluster.Item d=new Cluster.Item("lxc","atlas","beta",104,"paused",false,0,1,-1,50,-1,-1,-1);
        List<Cluster.Item> all=Arrays.asList(a,b,c,d);
        Cluster snapshot=new Cluster(Arrays.asList(a,b,c,d,node("atlas",2,.5,"online"),node("other",4,.2,"online")));
        Cluster.Selection atlas=snapshot.new Selection("atlas",false);
        Deck deck=new Deck();
        deck.labels.put(a.id(),"Łączność");
        deck.labels.put(c.id(),"Zdjęcia");
        deck.stars.add(c.id());
        check(deck.select(all).equals(all),"defaults by VMID");
        deck.query="  LACznosc   AtLas  CT 101   EDGE ";
        check(deck.select(all).equals(Collections.singletonList(a)),"multi-term search, accents and tags");
        deck.query="VM 102";
        check(deck.select(atlas.machines).isEmpty(),"search scoped to node");
        check(atlas.machines.size()==3 && atlas.cpu==.5 && snapshot.guests.equals(all),"unaltered snapshot and totals");
        deck.query=" Zdjecia ";
        check(deck.select(all).equals(Collections.singletonList(c)),"category search");
        deck.query="";
        deck.type="qemu"; deck.status=Deck.Status.STOPPED;
        check(deck.select(all).equals(Collections.singletonList(b)),"status and type");
        deck.onlyStars=true;
        check(deck.select(all).isEmpty(),"favorites intersect filters");
        deck.status=Deck.Status.RUNNING;
        check(deck.select(all).equals(Collections.singletonList(c)),"only running favorites");
        deck.clear();
        check(!deck.filtered() && deck.starred(c),"clear transient filters only");
        deck.status=Deck.Status.OTHER;
        check(deck.select(all).equals(Collections.singletonList(d)),"paused guest");
        deck.clear();
        deck.category="";
        check(deck.select(all).equals(Arrays.asList(b,d)),"uncategorized only");
        deck.category="zdjęcia";
        check(deck.select(all).equals(Collections.singletonList(c)),"category case");
        deck.clear();
        Deck.Layout view=deck.layout;
        view.order=Deck.Order.NAME;
        check(deck.select(all).equals(Arrays.asList(b,c,d,a)),"name case and stable tie");
        view.descending=true;
        check(deck.select(all).equals(Arrays.asList(a,c,d,b)),"reverse name still stable");
        view.order=Deck.Order.NODE;
        check(deck.select(all).equals(Arrays.asList(b,a,c,d)),"node sort");
        view.order=Deck.Order.STATE;
        check(deck.select(all).equals(Arrays.asList(b,a,c,d)),"state sort");
        view.order=Deck.Order.CPU;
        check(deck.select(all).equals(Arrays.asList(a,c,b,d)),"CPU high to low");
        view.descending=false;
        check(deck.select(all).equals(Arrays.asList(c,a,b,d)),"stale CPU readings last");
        view.order=Deck.Order.MEMORY;
        check(deck.select(all).equals(Arrays.asList(a,c,b,d)),"used memory");
        view.order=Deck.Order.CAPACITY;
        check(deck.select(all).equals(Arrays.asList(b,a,c,d)),"disk capacity includes offline");
        view.order=Deck.Order.UPTIME;
        check(deck.select(all).equals(Arrays.asList(a,c,b,d)),"uptime");
        view.order=Deck.Order.ID;view.pin=true;
        check(deck.select(all).equals(Arrays.asList(c,a,b,d)),"pin favorites");
        deck.labels.put(a.id(),"Alpha");
        view.group=true;
        check(deck.select(all).equals(Arrays.asList(a,c,b,d)),"group before favorites");
        check(!deck.move(all,a.id(),b.id()),"ignore drop outside manual mode");
        Deck firstMove=new Deck();
        firstMove.layout.order=Deck.Order.MANUAL;
        firstMove.include(all);
        check(firstMove.move(Arrays.asList(a,c),a.id(),c.id()) &&
                firstMove.select(all).equals(Arrays.asList(c,b,a,d)),"initial move with filters keeps other slots");
        view.order=Deck.Order.MANUAL;
        check(deck.select(all).equals(all),"manual overrides pinning and grouping");
        check(deck.move(all,a.id(),c.id()) && deck.select(all).equals(Arrays.asList(b,c,a,d)),"drag down");
        List<Cluster.Item> filtered=deck.select(Arrays.asList(a,b,d));
        check(deck.move(filtered,d.id(),b.id()) && deck.select(all).equals(Arrays.asList(d,c,b,a)),"drag up preserves hidden slots");
        check(!deck.move(filtered,c.id(),a.id()) && !deck.move(all,a.id(),a.id()),"stale drag or same cell");
        check(deck.select(Arrays.asList(a,c)).equals(Arrays.asList(c,a)),"temporary disappearance");
        check(deck.select(Arrays.asList(guest("atlas",99,true),b,d)).get(2).vmid==99,"new items append");
        check(deck.starred(new Cluster.Item("qemu","elsewhere","new",103,"stopped",false,0,0,0,0,0,0,0)),"favorite follows migration");
        check(!deck.starred(guest("atlas",103,true)),"CT does not inherit VM favorite");
        check(view.has(Deck.CPU) && !view.has(Deck.UPTIME) && view.columns(860)==2,"standard 10 inch grid");
        view.size=0;
        check(view.columns(860)==3 && view.columns(220)==1,"compact and phone");
        view.size=2;
        check(view.columns(865)==1,"large");
    }
    static void monitoring() {
        check(!AccessRules.valid(null) && !AccessRules.valid("12345"),"reject short PIN");
        check(AccessRules.valid("012345") && AccessRules.valid("012345678901"),"numeric PIN with leading zero");
        check(!AccessRules.valid("1234567890123") && !AccessRules.valid("12345a"),"length and character check");
        check(AccessRules.fresh(0) && !AccessRules.fresh(-1),"ticket clock rollback");
        check(!AccessRules.fresh(7200000) && AccessRules.fresh(7199999),"ticket expiry");
        check(AccessRules.penalty(4)==0 && AccessRules.penalty(5)==30000,"delay after five failures");
        check(AccessRules.penalty(7)==60000 && AccessRules.penalty(70)==960000,"bounded backoff");
        check(AccessRules.remaining(1001,1000)==1 && AccessRules.remaining(1000,1001)==0,"cooldown edge");
        for(String bad:Arrays.asList("","file:///etc/config","http://host","https://user@host/",
                "https://example.test/a?token=x","https://host/#frag","https://host:0",
                "https://host:65536","https://bad host/","tcp://host","tcp://host:443/x","tcp://host:443?x",
                "tcp://host:","tcp://host:65536","tcp://host:0","tcp://[::1]:-1","tcp://user:pass@host:80"))
            rejects(()->new Watch.Target("Service",bad));
        rejects(()->new Watch.Target(" ","https://host"));
        check(!new Watch.Target("Health","https://example.test:8443/status").tcp,"HTTPS path");
        check(new Watch.Target("TCP","tcp://[::1]:443").tcp,"TCP v6");
        check(Watch.limit("100")==100 && Watch.limit(" 0 ")==0 && Watch.limit("")==0,"threshold edges");
        for(String bad:Arrays.asList("-1","101","..","1.5")) rejects(()->Watch.limit(bad));
        Watch.State initial=new Watch.State(0,false);
        Watch.State pending=initial.next(true,2);
        check(!pending.active && pending.failed==1,"first failure debounced");
        check(!pending.next(false,2).next(true,2).active,"success breaks sequence");
        Watch.State open=pending.next(true,2);
        check(open.active && open.next(true,2).active,"remain active");
        check(!open.next(false,2).active && open.next(false,2).failed==0,"recovery");
        check(initial.next(true,1).active && !open.next(false,3).active,"one-sample mode");
        Cluster c=new Cluster(Arrays.asList(node("a",2,.90,"online"),node("b",2,0,"online"),
                node("z",1,1,"offline"),guest("a",101,false),guest("b",102,false),guest("z",103,false),
                disk("a",true),disk("b",true),disk("z",false),disk("a",false)));
        Watch.Rules r=new Watch.Rules();
        Set<String> stars=new HashSet<>(Arrays.asList("qemu/101","qemu/103"));
        check(Watch.cluster(r,c,stars).isEmpty(),"opt in only");
        r.enabled=true;
        check(Watch.cluster(r,null,stars).get(0).bad,"API unavailable");
        r.favorites=true; r.disk=30; r.ram=50;
        List<String> problems=new ArrayList<>();
        for(Watch.Sample s:Watch.cluster(r,c,stars)) if(s.bad) problems.add(s.id());
        check(problems.size()==7,"unique cluster alerts");
        check(Collections.frequency(problems,"disk/shared")==1,"shared storage counted once");
        check(problems.contains("disk/a / local") && problems.contains("cpu/a"),"inclusive limits");
        check(problems.contains("ram/b") && !problems.contains("ram/z"),"ignore stale metrics");
        check(problems.contains("guest/VM 101 · app") && !problems.contains("guest/VM 102 · app"),"favorite only");
        check(problems.contains("node/z") && !problems.contains("guest/VM 103 · app"),"suppress dependent alarm");
        r.nodes=r.favorites=false;r.ram=r.disk=r.cpu=0;
        check(Watch.cluster(r,c,stars).size()==1,"only the API remains");
    }

    public static void main(String[] args) {
        monitoring();
        settingsAndDeletion();
        releases();
        dashboard();
        management();
        check(Address.normalize(" 10.1.2.3 ").equals("https://10.1.2.3:8006"),"IPv4");
        check(Address.normalize("cluster.test").equals("https://cluster.test"),"proxy");
        check(Address.normalize("https://cluster.test:9443/#v1:0:18").equals("https://cluster.test:9443"),"UI fragment");
        check(Address.normalize("https://10.1.2.3/").equals("https://10.1.2.3"),"explicit HTTPS");
        check(Address.normalize("example.test:8006").equals("https://example.test:8006"),"port");
        check(Address.normalize("2001:db8::1").equals("https://[2001:db8::1]:8006"),"IPv6");
        check(Address.normalize("[2001:db8::a]:8042").equals("https://[2001:db8::a]:8042"),"IPv6 port");
        for (String url:Arrays.asList("http://x","user:secret@example.com","https://x:0","x:99999",
                "https://x/path","https://x?secret","//x","https://","",":8006","no space")) invalid(url);
        check(Address.account("viewer","lab").equals("viewer@lab"),"realm");
        check(Address.account("viewer@pve","lab").equals("viewer@pve"),"override");
        Cluster c=new Cluster(Arrays.asList(
            node("b",6,.50,"online"),node("a",2,1.0,"online"),node("z",8,1,"offline"),
            disk("a",false),disk("b",false),disk("a",true),disk("b",true),disk("z",false),
            guest("a",2,true),guest("b",1,false),guest("b",3,true),guest("../escape",4,true)));
        Cluster.Selection all=c.new Selection(null,false);
        check(all.hosts.size()==3 && all.online==2,"membership");
        check(all.hosts.get(0).node.equals("a"),"sort");
        check(all.cpu==.625,"weighted CPU");
        check(all.ram==8 && all.ramMax==16,"online memory");
        check(all.disk==90 && all.diskMax==300,"shared deduplication and separate local disks");
        check(all.machines.size()==3 && all.vms==1 && all.running==2,"guest count");
        Cluster.Selection a=c.new Selection("a",false);
        check(a.diskMax==200 && a.hosts.size()==1 && a.machines.size()==1 && a.cpu==1.0,"filter");
        check(c.new Selection("b",true).machines.size()==1,"hide stopped");
        check(c.new Selection("gone",false).hosts.size()==3,"removed node");
        check(c.new Selection("z",false).cpu<0,"missing CPU");
        check(new Cluster(Collections.emptyList()).nodes.isEmpty(),"no static nodes");
        check("immich".equals(IconNames.resolve("ct-Immich-prod-123",Collections.emptySet())),"icon token");
        check("fedora".equals(IconNames.resolve("fedora43",Collections.emptySet())),"numeric suffix");
        check("matrix".equals(IconNames.resolve("matrix-synapse",Collections.emptySet())),"icon alias");
        check(IconNames.resolve("unrecognised-private-server-77",Collections.emptySet())==null,"private hostname");
        check("myproject".equals(IconNames.resolve("ct-myproject",Collections.singleton("myproject"))),"catalog");
        check(Fmt.ratio(0,0)<0 && Fmt.ratio(-1,500)<0,"unknown disk");
        check(Fmt.bytes(1L<<40).equals("1 TiB"),"byte units");
        check(Fmt.usage(1L<<29,1L<<30).equals("0,5 / 1 GiB"),"Polish formatting");
        System.out.println("OK: "+n+" checks");
    }
}
