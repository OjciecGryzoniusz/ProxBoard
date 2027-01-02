package space.calisil.proxboard;

import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Samples are independent of the dashboard filters. Targets are entered explicitly by the owner. */
final class Watch {
    static final int LIMIT=8;
    static final class Rules {
        boolean enabled, notifications, background, favorites, nodes=true;
        int cpu=90,ram=90,disk=90,seconds=60,confirm=2;
        final List<Target> targets=new ArrayList<>();
    }

    static final class Target {
        final String name;
        final URI uri;
        final boolean tcp;
        Target(String name,String address) {
            this.name=name.trim();
            uri=URI.create(address.trim());
            tcp="tcp".equalsIgnoreCase(uri.getScheme());
            if(this.name.isEmpty() || this.name.length()>40 || address.length()>250 ||
               this.name.matches(".*[\\p{Cntrl}].*") || (!tcp && !"https".equalsIgnoreCase(uri.getScheme())) ||
               uri.getHost()==null || uri.getRawUserInfo()!=null || uri.getHost().contains("%") ||
               uri.getRawFragment()!=null || uri.getRawQuery()!=null || uri.getRawAuthority().endsWith(":") ||
               uri.getPort()>65535 || uri.getPort()==0 || tcp && (uri.getPort()<1 || !uri.getRawPath().isEmpty()))
                throw new IllegalArgumentException();
        }
        Sample check() {
            long start=System.nanoTime();
            boolean ok=false;
            int code=0;
            try {
                if(tcp) {
                    try(Socket socket=new Socket(Proxy.NO_PROXY)) {
                        socket.connect(new InetSocketAddress(uri.getHost(),uri.getPort()),4000);
                        ok=true;
                    }
                } else {
                    HttpsURLConnection c=(HttpsURLConnection)uri.toURL().openConnection(Proxy.NO_PROXY);
                    try {
                        c.setRequestMethod("GET");
                        c.setInstanceFollowRedirects(false);
                        c.setUseCaches(false);
                        c.setConnectTimeout(4000);
                        c.setReadTimeout(4000);
                        c.setRequestProperty("User-Agent","ProxBoard-Health");
                        code=c.getResponseCode();
                        ok=code>=200 && code<400;
                    } finally { c.disconnect(); }
                }
            } catch(javax.net.ssl.SSLException ex) { code=-2; }
            catch(SocketTimeoutException ex) { code=-3; }
            catch(UnknownHostException ex) { code=-4; }
            catch(Exception ignored) { code=-1; }
            return new Sample("service",name,!ok,code,(int)((System.nanoTime()-start)/1000000));
        }
    }

    static final class Sample {
        final String kind,title;
        final boolean bad;
        final int value,ms;
        Sample(String kind,String title,boolean bad,int value,int ms) {
            this.kind=kind;this.title=title;this.bad=bad;this.value=value;this.ms=ms;
        }
        String id() { return kind+"/"+title; }
    }

    static final class State {
        final int failed;
        final boolean active;
        State(int failed,boolean active) { this.failed=failed; this.active=active; }
        State next(boolean bad,int confirm) {
            int n=bad?Math.min(failed+1,3):0;
            return new State(n,bad && (active || n>=confirm));
        }
    }

    static int limit(String value) {
        String v=value.trim();
        if(v.isEmpty()) return 0;
        if(!v.matches("[0-9]{1,3}") || Integer.parseInt(v)>100) throw new IllegalArgumentException();
        return Integer.parseInt(v);
    }

    private static void usage(List<Sample> out,String kind,String name,int threshold,double ratio) {
        if(threshold>0 && ratio>=0 && Double.isFinite(ratio))
            out.add(new Sample(kind,name,ratio>=threshold/100d,(int)Math.floor(ratio*100+0.00001),-1));
    }

    static List<Sample> cluster(Rules rules,Cluster data,Set<String> stars) {
        List<Sample> out=new ArrayList<>();
        if(!rules.enabled) return out;
        out.add(new Sample("api","PVE",data==null,-1,-1));
        if(data==null) return out;
        Set<String> seen=new HashSet<>(),online=new HashSet<>();
        for(Cluster.Item n:data.nodes) {
            if(rules.nodes) out.add(new Sample("node",n.node,!n.live(),-1,-1));
            if(!n.live()) continue;
            online.add(n.node);
            usage(out,"cpu",n.node,rules.cpu,n.cpu);
            if(n.ramMax>0) usage(out,"ram",n.node,rules.ram,(double)n.ram/n.ramMax);
            List<Cluster.Item> volumes=data.volumes(n.node);
            if(volumes.isEmpty() && n.diskMax>0)
                usage(out,"disk",n.node+" /",rules.disk,(double)n.disk/n.diskMax);
            for(Cluster.Item v:volumes) {
                if(!"available".equals(v.status) || v.diskMax<=0 || v.disk<0) continue;
                String key=(v.shared?"":n.node+" / ")+v.name;
                if(seen.add(key)) usage(out,"disk",key,rules.disk,(double)v.disk/v.diskMax);
            }
        }
        if(rules.favorites) for(Cluster.Item item:data.guests) {
            if(stars.contains(item.id()) && online.contains(item.node))
                out.add(new Sample("guest",item.label()+" · "+item.name,!item.live(),-1,-1));
        }
        return out;
    }
}
