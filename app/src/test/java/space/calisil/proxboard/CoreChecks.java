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

    public static void main(String[] args) {
        releases();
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
