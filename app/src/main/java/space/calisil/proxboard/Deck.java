package space.calisil.proxboard;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import space.calisil.proxboard.Cluster.Item;

/** Local projection of the current selection. Never changes the PVE snapshot or its totals. */
final class Deck {
    static final int CPU=1, RAM=2, DISK=4, UPTIME=8, CHART=16;
    static final int DEFAULT_FIELDS=CPU|RAM|DISK|CHART;
    enum Order { ID, NAME, NODE, STATE, CPU, MEMORY, CAPACITY, UPTIME, MANUAL }
    enum Status { ANY, RUNNING, STOPPED, OTHER }
    static final class Layout {
        Order order=Order.ID;
        int size=1, fields=DEFAULT_FIELDS;
        boolean descending, pin, group;
        final List<String> positions=new ArrayList<>();

        boolean has(int field) { return (fields & field)!=0; }
        boolean manual() { return order==Order.MANUAL; }
        int columns(int available) {
            int min=size==0?225:size==2?450:288;
            return Math.max(1, Math.min(5,(available+12)/(min+12)));
        }
    }

    final Set<String> stars=new HashSet<>();
    final Map<String,String> labels=new HashMap<>();
    Layout layout=new Layout();
    String query="", type="", category=null;
    boolean onlyStars;
    Status status=Status.ANY;
    boolean filtered() { return onlyStars || !type.isEmpty() || status!=Status.ANY || category!=null || !query.trim().isEmpty(); }
    void clear() {
        query=type="";
        category=null;
        onlyStars=false;
        status=Status.ANY;
    }

    String label(Item item) { return labels.getOrDefault(item.id(),""); }
    boolean starred(Item item) { return stars.contains(item.id()); }
    static final Comparator<String> CATEGORIES=(a,b)->{
        if (a.isEmpty()!=b.isEmpty()) return a.isEmpty()?1:-1;
        return a.compareToIgnoreCase(b);
    };

    private static final Pattern MARKS=Pattern.compile("\\p{M}+");
    private static String fold(String s) {
        return MARKS.matcher(Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('\u0142','l'),
                Normalizer.Form.NFD)).replaceAll("");
    }
    private boolean matches(Item g,String[] words) {
        if (onlyStars && !starred(g)) return false;
        if (!type.isEmpty() && !type.equals(g.type)) return false;
        if (category!=null && !category.equalsIgnoreCase(label(g))) return false;
        boolean stopped="stopped".equals(g.status);
        if (status==Status.RUNNING && !g.live() || status==Status.STOPPED && !stopped ||
                status==Status.OTHER && (g.live() || stopped)) return false;
        if (words.length==0) return true;
        String text=fold(g.name+" "+g.label()+" "+g.type+" "+g.node+" "+g.tags+" "+label(g));
        for (String word:words) if (!text.contains(word)) return false;
        return true;
    }

    private double measure(Item g) {
        switch(layout.order) {
            case CPU: return g.live()?g.cpu:-1;
            case MEMORY: return g.live()?g.ram:-1;
            case CAPACITY: return g.diskMax>0?g.diskMax:-1;
            case UPTIME: return g.live()?g.uptime:-1;
            default: return g.vmid;
        }
    }
    private int compare(Item a,Item b,Map<String,Integer> rank) {
        if (layout.manual()) {
            return Integer.compare(rank.getOrDefault(a.id(),Integer.MAX_VALUE),rank.getOrDefault(b.id(),Integer.MAX_VALUE));
        }
        int order;
        if(layout.group && (order=CATEGORIES.compare(label(a),label(b)))!=0) return order;
        if(layout.pin && starred(a)!=starred(b)) return starred(a)?-1:1;
        switch(layout.order) {
            case NAME: order=a.name.compareToIgnoreCase(b.name); break;
            case NODE: order=a.node.compareToIgnoreCase(b.node); break;
            case STATE: order=a.status.compareTo(b.status); break;
            default:
                double x=measure(a), y=measure(b);
                // Keep unavailable readings last in both directions.
                if ((x<0)!=(y<0)) return x<0?1:-1;
                order=Double.compare(x,y);
        }
        return layout.descending?-order:order;
    }

    List<Item> select(List<Item> items) {
        List<Item> result=new ArrayList<>();
        String[] words=query.trim().isEmpty()?new String[0]:fold(query.trim()).split("\\s+");
        for (Item g:items) if (matches(g,words)) result.add(g);
        Map<String,Integer> rank=new HashMap<>();
        if (layout.manual()) for(String id:layout.positions) rank.put(id,rank.size());
        result.sort((a,b)->{
            int cmp=compare(a,b,rank);
            return cmp!=0?cmp:Integer.compare(a.vmid,b.vmid);
        });
        return result;
    }

    // Establish the complete scope before the first move, even if a filter is active.
    void include(List<Item> items) {
        Set<String> seen=new HashSet<>(layout.positions);
        for(Item item:items) if(seen.add(item.id())) layout.positions.add(item.id());
    }

    /** Reorder just the visible slots. Keep filtered and temporarily absent guests in place. */
    boolean move(List<Item> shown, String source, String target) {
        if (!layout.manual() || source.equals(target)) return false;
        List<String> ids=new ArrayList<>();
        for(Item item:shown) ids.add(item.id());
        int from=ids.indexOf(source), to=ids.indexOf(target);
        if(from<0 || to<0) return false;
        Set<String> all=new LinkedHashSet<>(layout.positions);
        all.addAll(ids);
        Set<String> moving=new HashSet<>(ids);
        ids.add(to,ids.remove(from));
        Iterator<String> next=ids.iterator();
        layout.positions.clear();
        for(String id:all) layout.positions.add(moving.contains(id)?next.next():id);
        return true;
    }
}
