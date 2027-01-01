package space.calisil.proxboard;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import java.util.*;
import static space.calisil.proxboard.Lang.s;

final class PanelOptions extends PanelDialog {
    private final TileStore store;
    private final Deck deck;
    private final Deck.Layout layout;

    PanelOptions(MainActivity host,TileStore store,String scope) {
        super(host,s(R.string.sort_filter),scope);
        this.store=store;
        deck=store.deck;
        layout=deck.layout;
    }

    private static String[] orders() {
        return new String[]{"ID",s(R.string.name),s(R.string.node),s(R.string.guest_status),"CPU",
                s(R.string.ram_used),s(R.string.capacity),s(R.string.uptime),s(R.string.manual_order)};
    }
    static String orderName(Deck.Layout layout) {
        return orders()[layout.order.ordinal()]+(layout.manual()?"":layout.descending?"  ↓":"  ↑");
    }
    static String category(String label) { return label.isEmpty()?s(R.string.no_category):label; }

    Dialog sort(Collection<Cluster.Item> items,Runnable done) {
        section(s(R.string.sort_by));
        Choices sort=new Choices(layout.order.ordinal(),3,orders());
        gap(body,7);
        Choices direction=new Choices(layout.descending?1:0,2,s(R.string.ascending),s(R.string.descending));
        Switch pin=toggle(s(R.string.pin_stars),layout.pin);
        Switch group=toggle(s(R.string.group_category),layout.group);
        TextView tip=pad(small(s(R.string.manual_hint)),0,10);
        body.addView(tip);
        sort.changed=ix->{
            boolean manual=ix==Deck.Order.MANUAL.ordinal();
            tip.setVisibility(manual?View.VISIBLE:View.GONE);
            for(View v:new View[]{pin,group,direction.box}) v.setVisibility(manual?View.GONE:View.VISIBLE);
            if(ix!=layout.order.ordinal()) direction.select(ix>=Deck.Order.CPU.ordinal()?1:0);
            else direction.select(layout.descending?1:0);
        };
        sort.changed.accept(sort.index);
        section(s(R.string.filter_guests));
        Choices type=new Choices(deck.type.equals("lxc")?1:deck.type.equals("qemu")?2:0,
                3,s(R.string.both_types),"CT","VM");
        gap(body,8);
        Choices state=new Choices(deck.status.ordinal(),4,s(R.string.any_state),s(R.string.running),s(R.string.off),s(R.string.other_state));
        Switch favorites=toggle(s(R.string.only_stars),deck.onlyStars);
        Set<String> unique=new TreeSet<>(Deck.CATEGORIES);
        for(Cluster.Item item:items) unique.add(deck.label(item));
        if(deck.category!=null) unique.add(deck.category);
        List<String> categories=new ArrayList<>(unique);
        int current=0;
        Choices labels=null;
        if(!unique.isEmpty() && (!unique.iterator().next().isEmpty() || deck.category!=null)) {
            section(s(R.string.tile_category));
            String[] options=new String[1+categories.size()];
            options[0]=s(R.string.all_categories);
            for(int i=1;i<options.length;i++) {
                String label=categories.get(i-1);
                options[i]=category(label);
                if(label.equalsIgnoreCase(deck.category)) current=i;
            }
            labels=new Choices(current,2,options);
        }
        Choices filter=labels;
        gap(body,8);
        body.addView(small(s(R.string.filter_hint)));
        action(s(R.string.clear_filters),false,()->{
            deck.clear();
            window.dismiss();
            done.run();
        });
        action(s(R.string.apply_panel),true,()->{
            layout.order=Deck.Order.values()[sort.index];
            layout.descending=direction.index==1;
            layout.group=group.isChecked();
            layout.pin=pin.isChecked();
            deck.status=Deck.Status.values()[state.index];
            deck.type=type.index==1?"lxc":type.index==2?"qemu":"";
            deck.onlyStars=favorites.isChecked();
            deck.category=filter==null || filter.index==0?null:categories.get(filter.index-1);
            store.save();
            window.dismiss();
            done.run();
        });
        return show(462);
    }
}
