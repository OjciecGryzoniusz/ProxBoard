package space.calisil.proxboard;

import android.app.*;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.JSONObject;

final class Board extends Ui {
    private final MainActivity host;
    final PveClient client;
    private final SharedPreferences prefs;
    private final Map<String,JSONObject> hardware=new HashMap<>();
    private final Map<String,List<Float>> samples=new HashMap<>();
    private final SimpleDateFormat time=new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    private final GuestAdapter adapter=new GuestAdapter();
    private Cluster data;
    private Cluster.Selection visible;
    private String selected, timestamp, error;
    private Dialog overlay;
    private Details details;
    private OperationWindow operations;
    boolean working, closed;
    private TextView taskBanner;
    private String taskText;
    private int taskColor;
    private LinearLayout menuOptions;
    private List<String> menuState;
    private boolean wide;
    private int columns;
    private LinearLayout nodes, summary, mobileGrid;
    private GridView grid;
    private ImageView refresh;
    private TextView caption, freshness, message, count, filter, online, empty;
    private TextView updateButton, updateBadge;

    Board(MainActivity host,PveClient client) {
        super(host);
        this.host=host;
        this.client=client;
        prefs=host.prefs;
        layout();
    }

    private void dismiss() {
        menuOptions=null;
        menuState=null;
        updateButton=null;
        if (overlay!=null) overlay.dismiss();
        if (details!=null) details.dismiss();
        if (operations!=null) operations.dismiss();
    }

    void close() {
        closed=true;
        dismiss();
        client.close();
        samples.clear();
        hardware.clear();
    }

    void layout() {
        dismiss();
        wide=width()>=740;
        int railWidth=Math.min(395,Math.max(270,Math.round(width()*.29f)));
        int inset=width()>950?22:14;
        int area=width()-(wide?railWidth:0)-inset*2;
        columns=area>=925?3:area>=484?2:1;
        LinearLayout root=box(wide);
        root.setBackgroundColor(BG);
        LinearLayout main=col();
        LinearLayout left=col();
        left.setBackgroundColor(RAIL);
        if (wide) {
            add(root,left,railWidth,FILL,0);
            View separator=new View(a);
            separator.setBackgroundColor(BORDER);
            root.addView(separator,1,FILL);
            add(root,main,0,FILL,1);
            left.addView(pad(brand(34),inset,20));
            pad(main,inset,14);
        } else {
            ScrollView scroll=new ScrollView(a);
            grow(root,scroll);
            scroll.addView(pad(main,inset,14));
            main.addView(brand(32));
            gap(main,10);
            left=main;
        }
        LinearLayout heading=row();
        caption=single(txt("",wide?25:22,TEXT,true));
        grow(heading,caption);
        gap(heading,6);
        freshness=small(Lang.s(R.string.connecting));
        heading.addView(freshness);
        gap(heading,10);
        refresh=symbol(Art.REFRESH,TEXT,Lang.s(R.string.refresh));
        press(refresh,CARD,12,BORDER,host::refresh);
        add(heading,pad(refresh,12,12),46,46,0);
        main.addView(heading);
        message=txt("",13,RED,false);
        message.setVisibility(View.GONE);
        main.addView(pad(message,0,6));
        taskBanner=pad(small(""),12,9);
        main.addView(taskBanner);
        operation(taskText,taskColor);
        gap(main,12);
        summary=row();
        main.addView(summary);
        gap(main,18);

        LinearLayout label=row();
        grow(label,title(Lang.s(R.string.pve_nodes)));
        online=small("");
        label.addView(online);
        if (wide) pad(label,inset,0);
        left.addView(label);
        gap(left,10);
        nodes=col();
        if (wide) {
            ScrollView nodeScroll=new ScrollView(a);
            nodeScroll.addView(pad(nodes,inset,0));
            grow(left,nodeScroll);
        } else left.addView(nodes);

        LinearLayout nav=row();
        press(nav,GOLD,14,0,this::menu);
        add(nav,symbol(Art.MENU,BG,Lang.s(R.string.node_menu)),22,22,0);
        gap(nav,12);
        filter=single(txt("",16,BG,true));
        grow(nav,filter);
        updateBadge=pad(txt(Lang.s(R.string.new_version),10,GOLD,true),7,4);
        updateBadge.setBackground(round(BG,8,0));
        nav.addView(updateBadge);
        updateLabels();
        add(nav,symbol(Art.CHEVRON,BG,null),18,18,0);
        LinearLayout footer=pad(col(),inset,wide?15:10);
        footer.setBackgroundColor(RAIL);
        add(footer,pad(nav,16,0),FILL,52,0);
        (wide?left:root).addView(footer);

        LinearLayout guests=row();
        grow(guests,title(width()<460?Lang.s(R.string.guests):Lang.s(R.string.virtual_machines_and_containers)));
        count=small("");
        guests.addView(count);
        gap(guests,10);
        TextView create=button(Lang.s(R.string.create),true,()->create(selected));
        create.setTextSize(14);
        guests.addView(pad(create,12,5));
        main.addView(guests);
        gap(main,12);
        empty=pad(small(Lang.s(R.string.loading_resources)),0,12);
        main.addView(empty);
        if (wide) {
            grid=new GridView(a);
            grid.setNumColumns(columns);
            grid.setHorizontalSpacing(dp(12));
            grid.setVerticalSpacing(dp(12));
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setAdapter(adapter);
            grid.setOnItemClickListener((parent,v,i,id) -> open(adapter.getItem(i)));
            grow(main,grid);
        } else {
            grid=null;
            mobileGrid=col();
            main.addView(mobileGrid);
        }
        host.content(root,true);
        render();
    }

    void busy(boolean value) {
        refresh.setEnabled(!value);
        refresh.setAlpha(value?.55f:1f);
    }

    void failure(String text) {
        busy(false);
        error=text;
        for (List<Float> line:samples.values()) line.clear();
        render();
    }

    void update(Cluster snapshot) {
        data=snapshot;
        timestamp=time.format(new Date());
        error=null;
        if (!data.hasNode(selected)) selected=null;
        Set<String> keys=new HashSet<>();
        for (List<Cluster.Item> group:Arrays.asList(data.nodes,data.guests)) {
            for (Cluster.Item item:group) {
                keys.add(item.id());
                List<Float> points=samples.computeIfAbsent(item.id(),ignored -> new ArrayList<>());
                if (item.live() && item.cpu>=0) points.add((float)item.cpu); else points.clear();
                if (points.size()>60) points.remove(0);
            }
        }
        samples.keySet().retainAll(keys);
        hardware.keySet().removeIf(k -> !snapshot.hasNode(k));
        if (menuOptions!=null && overlay!=null && overlay.isShowing()) drawOptions();
        busy(false);
        render();
    }

    boolean knownOnline(String node) {
        if (data!=null) for (Cluster.Item n:data.nodes) if (n.node.equals(node)) return n.live();
        return false;
    }

    void hardware(String node, JSONObject status) {
        if (data==null || !data.hasNode(node)) return;
        if (status==null) hardware.remove(node); else hardware.put(node,status);
        drawNodes();
    }

    private String scope() { return selected==null?Lang.s(R.string.entire_cluster):selected; }

    private void render() {
        caption.setText(scope());
        filter.setText(scope());
        message.setVisibility(error==null?View.GONE:View.VISIBLE);
        if (error!=null) {
            message.setText(error+(timestamp==null?"":Lang.s(R.string.last_updated_at)+timestamp+"."));
            freshness.setText(Lang.s(R.string.no_data));
            freshness.setTextColor(RED);
        } else if (timestamp!=null) {
            freshness.setText("●  "+timestamp);
            freshness.setTextColor(MINT);
        }
        if (data==null) {
            empty.setText(error==null?Lang.s(R.string.loading_resources):Lang.s(R.string.try_refreshing_or_switch_accounts_in));
            return;
        }
        visible=data.new Selection(selected,prefs.getBoolean("hide",false));
        summary.removeAllViews();
        stat("CPU",Fmt.percent(visible.cpu),visible.cpu,GOLD);
        gap(summary,8);
        stat("RAM",Fmt.usage(visible.ram,visible.ramMax),Fmt.ratio(visible.ram,visible.ramMax),MINT);
        gap(summary,8);
        stat(width()<800?Lang.s(R.string.disks):Lang.s(R.string.storage),Fmt.usage(visible.disk,visible.diskMax),Fmt.ratio(visible.disk,visible.diskMax),BLUE);
        drawNodes();
        int n=visible.machines.size();
        count.setText(visible.vms+" VM   ·   "+(n-visible.vms)+" CT");
        empty.setVisibility(n==0?View.VISIBLE:View.GONE);
        empty.setText(Lang.s(R.string.no_visible_vms_or_cts_check));
        if (wide) adapter.notifyDataSetChanged();
        else {
            mobileGrid.removeAllViews();
            for(int i=0;i<n;i+=columns) {
                LinearLayout row=row();
                for(int j=0;j<columns;j++) {
                    if (j>0) gap(row,10);
                    grow(row,i+j<n?new GuestTile().bind(visible.machines.get(i+j)):new Space(a));
                }
                mobileGrid.addView(row);
                gap(mobileGrid,12);
            }
        }
    }

    private void stat(String label,String amount,double fraction,int color) {
        LinearLayout tile=pad(col(),width()<800?9:15,13);
        tile.setBackground(round(PANEL,14,BORDER));
        tile.addView(title(label));
        gap(tile,6);
        TextView value=fit(txt(amount,20,TEXT,true),width()>950?21:17);
        value.setGravity(Gravity.CENTER_VERTICAL);
        add(tile,value,FILL,27,0);
        gap(tile,9);
        tile.addView(new Art.Bar(a,fraction,fraction>.90?RED:color),FILL,dp(5));
        grow(summary,tile);
    }

    private void drawNodes() {
        nodes.removeAllViews();
        online.setText(Lang.s(R.string.active_nodes)+visible.online+" / "+visible.hosts.size());
        if (visible.hosts.isEmpty()) nodes.addView(pad(small(Lang.s(R.string.no_visible_nodes_check_the_sys)),0,16));
        for (Cluster.Item n:visible.hosts) {
            LinearLayout tile=col();
            press(tile,CARD,17,BORDER,() -> open(n));
            pad(tile,15,16);
            LinearLayout head=row();
            add(head,symbol(Art.SERVER,GOLD,null),23,23,0);
            gap(head,9);
            grow(head,single(txt(n.node,18,TEXT,true)));
            head.addView(status(n));
            tile.addView(head);
            gap(tile,9);
            JSONObject status=hardware.get(n.node);
            String model=Resources.model(status);
            if (!model.isEmpty() && n.live()) tile.addView(single(small(model)));
            if (n.live()) {
                gap(tile,6);
                tile.addView(single(small((n.cpus>0?n.cpus+" CPU   ·   ":"")+Lang.s(R.string.uptime)+" "+Fmt.uptime(n.uptime))));
                gap(tile,14);
                cpu(tile,n);
                gap(tile,12);
                meter(tile,"RAM",Fmt.usage(n.ram,n.ramMax),Fmt.ratio(n.ram,n.ramMax),MINT);
                gap(tile,16);
                line(tile);
                gap(tile,13);
                tile.addView(title(Lang.s(R.string.storage)));
                List<Cluster.Item> mounts=data.volumes(n.node);
                if (mounts.isEmpty()) {
                    gap(tile,9);
                    meter(tile,"System /",Fmt.usage(n.disk,n.diskMax),Fmt.ratio(n.disk,n.diskMax),BLUE);
                }
                for (Cluster.Item s:mounts) {
                    gap(tile,10);
                    boolean ready="available".equals(s.status);
                    meter(tile,s.name,ready?Fmt.usage(s.disk,s.diskMax):Lang.s(R.string.unavailable),
                            ready?Fmt.ratio(s.disk,s.diskMax):-1,BLUE);
                }
            } else tile.addView(small(Lang.s(R.string.no_current_readings)));
            nodes.addView(tile);
            gap(nodes,12);
        }
    }

    private void cpu(LinearLayout tile,Cluster.Item item) {
        List<Float> values=samples.get(item.id());
        if (values==null || values.size()<3) {
            meter(tile,"CPU",item.live()?Fmt.percent(item.cpu):"—",item.live()?item.cpu:-1,GOLD);
            return;
        }
        LinearLayout r=row();
        r.addView(small("CPU"));
        gap(r,14);
        add(r,new Art.Chart(a,values,GOLD,false),0,16,1);
        gap(r,14);
        r.addView(txt(Fmt.percent(item.cpu),13,TEXT,true));
        tile.addView(r);
        gap(tile,5);
        tile.addView(new Art.Bar(a,item.cpu,item.cpu>.9?RED:GOLD),FILL,dp(5));
    }

    /** Rebind measurements in place instead of inflating dozens of views per guest per tick. */
    private final class GuestTile {
        final LinearLayout tile=col();
        final ImageView icon=symbol(Art.BOX,MINT,null);
        final TextView name=single(txt("",17,TEXT,true)), sub=single(txt("",12,MUTED,false));
        final TextView state=txt("",11,MUTED,true);
        final TextView cpu=txt("",13,TEXT,true), ram=txt("",13,TEXT,true), disk=txt("",13,TEXT,true);
        final TextView diskLabel=single(small(""));
        final Art.Bar cpuBar=new Art.Bar(a,0,GOLD), ramBar=new Art.Bar(a,0,MINT), diskBar=new Art.Bar(a,0,BLUE);
        final Art.Chart chart=new Art.Chart(a,Collections.emptyList(),GOLD,false);
        Cluster.Item bound;

        GuestTile() {
            tile.setTag(this);
            press(tile,CARD,17,BORDER,() -> open(bound));
            pad(tile,width()>=970?18:13,16);
            LinearLayout head=row();
            icon.setBackground(round(BG,11,0));
            add(head,pad(icon,8,8),40,40,0);
            gap(head,10);
            LinearLayout label=col();
            label.addView(name);
            gap(label,4);
            label.addView(sub);
            grow(head,label);
            gap(head,4);
            head.addView(state);
            tile.addView(head);
            gap(tile,16);
            LinearLayout cpuLine=row();
            cpuLine.addView(small("CPU"));
            gap(cpuLine,14);
            add(cpuLine,chart,0,16,1);
            gap(cpuLine,14);
            cpuLine.addView(cpu);
            tile.addView(cpuLine);
            gap(tile,5);
            tile.addView(cpuBar,FILL,dp(5));
            metric(small("RAM"),ram,ramBar);
            metric(diskLabel,disk,diskBar);
        }
        private void metric(TextView label,TextView value,Art.Bar bar) {
            gap(tile,11);
            LinearLayout r=row();
            grow(r,label);
            gap(r,5);
            r.addView(value);
            tile.addView(r);
            gap(tile,5);
            tile.addView(bar,FILL,dp(5));
        }
        View bind(Cluster.Item g) {
            if (bound==g) return tile;
            if (bound==null || !bound.name.equals(g.name) || !bound.id().equals(g.id())) {
                icon.setTag(null);
                icon.setBackground(round(BG,11,0));
                icon.setImageDrawable(new Art.Symbol(g.vm()?Art.SCREEN:Art.BOX,g.vm()?BLUE:MINT));
            }
            if (prefs.getBoolean("icons",true)) host.icons.bind(g.name,icon);
            name.setText(g.name);
            sub.setText(g.label()+"   ·   "+g.node);
            if (bound==null || !bound.status.equals(g.status)) setStatus(state,g);
            cpu.setText(g.live()?Fmt.percent(g.cpu):"—");
            chart.update(samples.getOrDefault(g.id(),Collections.emptyList()));
            cpuBar.update(g.live()?g.cpu:-1,GOLD);
            ram.setText(Fmt.usage(g.live()?g.ram:-1,g.ramMax));
            ramBar.update(g.live()?Fmt.ratio(g.ram,g.ramMax):-1,MINT);
            // VM boot volume capacity is distinct from guest filesystem usage.
            long used=g.live()&&!g.vm()?g.disk:-1;
            diskLabel.setText(g.vm()?Lang.s(R.string.boot_disk):Lang.s(R.string.disk));
            disk.setText(g.vm()?(g.diskMax>0?Fmt.bytes(g.diskMax):"—"):Fmt.usage(used,g.diskMax));
            diskBar.update(Fmt.ratio(used,g.diskMax),BLUE);
            bound=g;
            return tile;
        }
    }

    private final class GuestAdapter extends BaseAdapter {
        public int getCount() { return visible==null?0:visible.machines.size(); }
        public Cluster.Item getItem(int i) { return visible.machines.get(i); }
        public long getItemId(int i) { return getItem(i).vmid; }
        public boolean hasStableIds() { return true; }
        public View getView(int i,View recycled,ViewGroup parent) {
            GuestTile card=recycled==null?new GuestTile():(GuestTile)recycled.getTag();
            return card.bind(getItem(i));
        }
    }

    private void open(Cluster.Item item) {
        dismiss();
        details=new Details(host,client,data,item,()->{
            if(item.host()) create(item.node);
            else manage(item);
        },()->manageNode(item.node));
    }

    void manageNode(String node) {
        if(!ready()) return;
        if(!knownOnline(node)) {
            operation(Lang.s(R.string.the_node_is_unavailable),RED);
            return;
        }
        operations=new NodeSettings(host,this,node);
    }

    void operation(String text,int color) {
        taskText=text;
        taskColor=color;
        taskBanner.setVisibility(text==null?View.GONE:View.VISIBLE);
        taskBanner.setText(text);
        taskBanner.setTextColor(color);
        press(taskBanner,CARD,10,BORDER,()->{if(!working) operation(null,TEXT);});
    }

    private boolean ready() {
        if(working || data==null || error!=null) {
            Toast.makeText(a,working?Lang.s(R.string.wait_for_the_previous_task_to):Lang.s(R.string.refresh_the_cluster_data_before_continuing),Toast.LENGTH_LONG).show();
            return false;
        }
        dismiss();
        operation(null,TEXT);
        return true;
    }

    void manage(Cluster.Item item) {
        if(!ready()) return;
        if(!knownOnline(item.node)) {
            operation(Lang.s(R.string.the_node_is_unavailable),RED);
            return;
        }
        operations=new Manage(host,this,item);
    }

    private void create(String node) {
        if(!ready()) return;
        if(node!=null && !knownOnline(node)) {
            operation(Lang.s(R.string.the_selected_node_is_unavailable),RED);
            return;
        }
        operations=new Provision(host,this,data,node);
    }

    void updateLabels() {
        updateBadge.setVisibility(host.updates.available()?View.VISIBLE:View.GONE);
        if (updateButton!=null) host.updates.decorate(updateButton);
    }

    void menu() {
        dismiss();
        LinearLayout menu=pad(col(),16,18);
        menu.setBackground(round(PANEL,18,BORDER));
        menu.addView(title(Lang.s(R.string.select_view)));
        gap(menu,8);
        menuOptions=col();
        boolean compact=height()<435;
        if (compact) menu.addView(menuOptions);
        else {
            ScrollView menuScroll=new ScrollView(a);
            menuScroll.addView(menuOptions);
            // Reserve room for live node changes without moving the other controls.
            int rows=Math.max(4,1+(data==null?0:data.nodes.size()));
            add(menu,menuScroll,FILL,Math.min(height()-330,rows*54),0);
        }
        drawOptions();
        gap(menu,10);
        line(menu);
        gap(menu,10);
        menu.addView(button(Lang.s(R.string.settings),false,this::settings));
        gap(menu,8);
        updateButton=button("",false,() -> { dismiss(); host.updates.open(); });
        updateLabels();
        menu.addView(updateButton);
        gap(menu,8);
        TextView exit=button(Lang.s(R.string.sign_out),false,() -> host.logout(null));
        exit.setTextColor(RED);
        menu.addView(exit);
        gap(menu,10);
        menu.addView(single(small(client.origin)));
        if (compact) {
            ScrollView scroll=new ScrollView(a);
            scroll.addView(menu);
            overlay=dialog(scroll,335,AUTO,true);
        } else overlay=dialog(menu,335,AUTO,true);
    }

    private void drawOptions() {
        List<String> state=new ArrayList<>();
        state.add(selected);
        if (data!=null) for (Cluster.Item node:data.nodes) {
            state.add(node.node);
            state.add(node.status);
        }
        if (state.equals(menuState)) return;
        menuState=state;
        menuOptions.removeAllViews();
        option(menuOptions,null);
        if (data!=null) for (Cluster.Item n:data.nodes) option(menuOptions,n);
    }

    private void option(LinearLayout l,Cluster.Item n) {
        String key=n==null?null:n.node;
        boolean active=Objects.equals(selected,key);
        LinearLayout opt=row();
        press(opt,active?0xff393323:PANEL,10,0,() -> {
            selected=key;
            overlay.dismiss();
            render();
            if (grid!=null) grid.setSelection(0);
        });
        grow(opt,single(txt(n==null?Lang.s(R.string.entire_cluster):n.name,16,active?GOLD:TEXT,true)));
        if (n!=null) opt.addView(status(n));
        if (active) { gap(opt,8); opt.addView(txt("✓",17,GOLD,true)); }
        add(l,pad(opt,12,0),FILL,52,0);
        gap(l,2);
    }

    private void settings() {
        dismiss();
        ScrollView scroll=new ScrollView(a);
        scroll.setBackground(round(PANEL,18,BORDER));
        LinearLayout box=pad(col(),22,22);
        scroll.addView(box);
        box.addView(txt(Lang.s(R.string.settings),23,TEXT,true));
        gap(box,16);
        box.addView(title(Lang.s(R.string.app_language)));
        gap(box,8);
        String[] language={Lang.english()?"en":"pl"};
        box.addView(new Languages(host).selector(code->language[0]=code));
        gap(box,16);
        box.addView(title(Lang.s(R.string.refresh_interval)));
        gap(box,8);
        int[] values={5,10,20,30,60};
        LinearLayout rates=row();
        int[] interval={prefs.getInt("seconds",10)};
        for(int seconds:values) {
            TextView v=button(seconds+" s",seconds==interval[0],() -> {});
            v.setTextSize(13);
            pad(v,2,6);
            v.setOnClickListener(t -> {
                interval[0]=seconds;
                for (int i=0;i<rates.getChildCount();i++) {
                    if (!(rates.getChildAt(i) instanceof TextView)) continue;
                    TextView child=(TextView)rates.getChildAt(i);
                    child.setBackground(round(t==child?GOLD:BORDER,10,0));
                    child.setTextColor(t==child?BG:TEXT);
                }
            });
            if (rates.getChildCount()>0) gap(rates,6);
            grow(rates,v);
        }
        box.addView(rates);
        gap(box,10);
        String[] keys={"hide","full","awake","icons"};
        String[] labels={Lang.s(R.string.hide_stopped_vms_and_cts),Lang.s(R.string.full_screen),Lang.s(R.string.keep_screen_on),Lang.s(R.string.download_project_icons)};
        Switch[] switches=new Switch[keys.length];
        for (int i=0;i<keys.length;i++) {
            Switch toggle=new Switch(a);
            toggle.setText(labels[i]);
            toggle.setTextSize(15);
            toggle.setTextColor(TEXT);
            toggle.setChecked(prefs.getBoolean(keys[i],i!=0));
            add(box,toggle,FILL,52,0);
            switches[i]=toggle;
        }
        box.addView(small(Lang.s(R.string.icons_from_selfh_st_icons_cc)));
        gap(box,22);
        box.addView(button(Lang.s(R.string.save),true,() -> {
            SharedPreferences.Editor edit=prefs.edit().putInt("seconds",interval[0]);
            for(int i=0;i<keys.length;i++) edit.putBoolean(keys[i],switches[i].isChecked());
            boolean changed=Lang.english()!=language[0].equals("en");
            if(changed && working) {
                Toast.makeText(a,Lang.s(R.string.wait_for_the_previous_task_to),Toast.LENGTH_LONG).show();
                return;
            }
            edit.putString("language",language[0]).apply();
            if(changed) {
                host.configureLanguage(language[0]);
                taskText=null;
                error=null;
            }
            layout();
            host.refresh();
        }));
        overlay=dialog(scroll,410,AUTO,false);
    }
}
