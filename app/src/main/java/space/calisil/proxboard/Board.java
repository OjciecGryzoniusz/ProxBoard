package space.calisil.proxboard;

import android.app.*;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.JSONObject;
import static space.calisil.proxboard.Lang.s;

final class Board extends Ui {
    final TileStore store;
    final Monitor monitor;
    private LinearLayout alertButton;
    private TextView alertCount;
    private AlertPanel alerts;
    private TileEditor hiddenEditor;
    private android.net.Uri pendingUri;
    final Deck deck;
    private TileEditor editor;
    private GuestBar bar;
    private int area;
    private List<Cluster.Item> shown=Collections.emptyList();
    private final List<Cluster.Item> cells=new ArrayList<>();
    private final Map<Integer,String> headers=new HashMap<>();
    private boolean folded;
    private String dragging;
    private View dragTarget;
    private final List<GuestTile> phoneCards=new ArrayList<>();
    private boolean mobileGrouped;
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
        store=new TileStore(host,client);
        deck=store.deck;
        monitor=new Monitor(host,this,store.profile);
        layout();
    }

    private void dismiss() {
        alerts=null;
        editor=null;
        menuOptions=null;
        menuState=null;
        updateButton=null;
        if (overlay!=null) overlay.dismiss();
        if (details!=null) details.dismiss();
        if (operations!=null) operations.dismiss();
    }

    void cover() {
        monitor.pause();
        if(bar!=null) bar.hideKeyboard();
        if(editor!=null && editor.pending) {
            hiddenEditor=editor;
            hiddenEditor.window.hide();
            overlay=null;
        }
        dismiss();
    }

    void reveal() {
        layout();
        if(hiddenEditor!=null) {
            editor=hiddenEditor;
            hiddenEditor=null;
            overlay=editor.window;
            overlay.show();
            editor.picked(pendingUri);
            pendingUri=null;
        }
        monitor.start();
    }

    void close() {
        monitor.close();
        if(hiddenEditor!=null) hiddenEditor.window.dismiss();
        closed=true;
        dismiss();
        client.close();
        samples.clear();
        hardware.clear();
    }

    void layout() {
        if(host.locked()) return;
        dismiss();
        dragging=null;
        dragTarget=null;
        wide=width()>=740;
        int railWidth=Math.min(395,Math.max(270,Math.round(width()*.29f)));
        int inset=width()>950?22:14;
        area=width()-(wide?railWidth:0)-inset*2;
        columns=deck.layout.columns(area);
        cells.clear();
        headers.clear();
        phoneCards.clear();
        mobileGrouped=false;
        LinearLayout root=box(wide);
        root.setBackgroundColor(BG);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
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
            ScrollView phoneScroll=new ScrollView(a);
            grow(root,phoneScroll);
            phoneScroll.addView(pad(main,inset,14));
            LinearLayout top=brand(32);
            grow(top,new Space(a));
            add(top,settingsButton(),46,46,0);
            main.addView(top);
            gap(main,10);
            left=main;
        }
        LinearLayout heading=row();
        alertButton=row();
        alertCount=txt("",13,MINT,true);
        if(monitor.enabled()) {
            if(wide) {
                add(heading,alertButton,AUTO,46,0);
                gap(heading,8);
            } else {
                LinearLayout top=(LinearLayout)main.getChildAt(0);
                top.addView(alertButton,top.getChildCount()-1,new LinearLayout.LayoutParams(AUTO,dp(46)));
                Space space=new Space(a);
                top.addView(space,top.getChildCount()-1,new LinearLayout.LayoutParams(dp(6),dp(1)));
            }
            updateAlerts();
        }
        caption=single(txt("",wide?25:22,TEXT,true));
        grow(heading,caption);
        gap(heading,6);
        freshness=small(Lang.s(R.string.connecting));
        heading.addView(freshness);
        gap(heading,10);
        if(wide) {
            add(heading,settingsButton(),46,46,0);
            gap(heading,8);
        }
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
        } else {
            left.addView(nodes);
            ImageView collapse=symbol(Art.CHEVRON,MUTED,s(R.string.fold_nodes));
            collapse.setRotation(folded?180:0);
            add(label,pad(collapse,10,10),40,40,0);
            nodes.setVisibility(folded?View.GONE:View.VISIBLE);
            press(label,BG,10,0,()->{
                folded=!folded;
                nodes.setVisibility(folded?View.GONE:View.VISIBLE);
                collapse.setRotation(folded?180:0);
            });
        }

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
        grow(guests,title(area<490?Lang.s(R.string.guests):Lang.s(R.string.virtual_machines_and_containers)));
        count=small("");
        guests.addView(count);
        gap(guests,10);
        TextView create=button(Lang.s(R.string.create),true,()->create(selected));
        create.setTextSize(14);
        if(!host.kiosk) guests.addView(pad(create,12,5));
        main.addView(guests);
        gap(main,9);
        if(!host.kiosk) bar=new GuestBar(host,main,area,deck,this::searchChanged,this::sortFilter);
        else {
            bar=null;
            LinearLayout info=pad(row(),12,6);
            info.setBackground(round(PANEL,12,BORDER));
            add(info,symbol(Art.LOCK,GOLD,null),17,17,0);
            gap(info,8);
            grow(info,txt(s(R.string.kiosk_active),13,GOLD,true));
            main.addView(info);
        }
        gap(main,12);
        empty=pad(small(Lang.s(R.string.loading_resources)),12,15);
        main.addView(empty);
        if (wide) {
            grid=new GridView(a);
            grid.setNumColumns(columns);
            grid.setHorizontalSpacing(dp(12));
            grid.setVerticalSpacing(dp(12));
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setAdapter(adapter);
            grid.setOnItemClickListener((parent,v,i,id) -> { if(adapter.isEnabled(i)) open(adapter.getItem(i)); });
            grow(main,grid);
        } else {
            grid=null;
            mobileGrid=col();
            main.addView(mobileGrid);
        }
        host.content(root,true);
        render();
    }

    void updateAlerts() {
        if(alertButton==null || !monitor.enabled() || closed || host.locked()) return;
        int n=monitor.active();
        int color=n>0?RED:monitor.checking()?GOLD:MINT;
        alertButton.removeAllViews();
        add(alertButton,pad(symbol(Art.BELL,color,null),10,10),42,42,0);
        alertCount.setText(String.valueOf(n));
        alertCount.setTextColor(color);
        alertButton.addView(alertCount);
        alertButton.setPadding(0,0,dp(12),0);
        alertButton.setContentDescription(s(R.string.alert_center));
        alertButton.setTooltipText(s(R.string.alert_center));
        press(alertButton,CARD,12,n>0?RED:BORDER,()->{
            dismiss();
            alerts=new AlertPanel(host,monitor);
            overlay=alerts.show(490);
        });
        if(alerts!=null && overlay!=null && overlay.isShowing()) alerts.render();
    }

    private ImageView settingsButton() {
        if(host.kiosk) {
            ImageView lock=symbol(Art.LOCK,GOLD,s(R.string.exit_kiosk));
            press(lock,CARD,12,BORDER,host::lock);
            lock.setTooltipText(s(R.string.exit_kiosk));
            return pad(lock,12,12);
        }
        ImageView v=symbol(Art.TILES,GOLD,s(R.string.settings));
        v.setTooltipText(s(R.string.settings));
        press(v,CARD,12,BORDER,this::settings);
        return pad(v,12,12);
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
        if (selected!=null && !data.hasNode(selected)) pickNode(null);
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
        visible=data.new Selection(selected,prefs.getBoolean("hide",false) && deck.status!=Deck.Status.STOPPED);
        summary.removeAllViews();
        stat("CPU",Fmt.percent(visible.cpu),visible.cpu,GOLD);
        gap(summary,8);
        stat("RAM",Fmt.usage(visible.ram,visible.ramMax),Fmt.ratio(visible.ram,visible.ramMax),MINT);
        gap(summary,8);
        stat(width()<800?Lang.s(R.string.disks):Lang.s(R.string.storage),Fmt.usage(visible.disk,visible.diskMax),Fmt.ratio(visible.disk,visible.diskMax),BLUE);
        drawNodes();
        guests();
    }

    private void pickNode(String key) {
        if(Objects.equals(key,selected)) return;
        selected=key;
        store.load(key);
        if(overlay!=null) overlay.dismiss();
        layout();
    }

    private void settings() {
        if(host.kiosk || host.locked()) return;
        dismiss();
        if(bar!=null) bar.hideKeyboard();
        overlay=new AppSettings(host,this,scope()).open();
    }

    private void sortFilter() {
        if(host.kiosk || host.locked()) return;
        dismiss();
        List<Cluster.Item> items=data==null?Collections.emptyList():data.new Selection(selected,false).machines;
        overlay=new PanelOptions(host,store,scope()).sort(items,()->{
            searchChanged();
        });
    }

    private void customize(Cluster.Item g) {
        if(g==null || host.kiosk || host.locked()) return;
        dismiss();
        if(bar!=null) bar.hideKeyboard();
        editor=new TileEditor(host,store,g,shown,()->{ if(!closed) guests(); });
        overlay=editor.show(436);
    }

    void picked(android.net.Uri uri) {
        if(hiddenEditor!=null) pendingUri=uri;
        else if(editor!=null) editor.picked(uri);
    }

    void forget(Cluster.Item item) {
        String file=store.customIcon(item.id());
        if(file!=null) host.icons.store(file,null,ok->{});
        store.forget(item.id());
    }

    private void searchChanged() {
        if(data==null) { if(bar!=null) bar.update(); return; }
        // Explicit status filters override the legacy hide-stopped option.
        visible=data.new Selection(selected,prefs.getBoolean("hide",false) && deck.status!=Deck.Status.STOPPED);
        guests();
        if(grid!=null) grid.setSelection(0);
    }

    private void guests() {
        if(closed || dragging!=null || visible==null) return;
        if(bar!=null) bar.update();
        if(deck.layout.manual()) deck.include(data.new Selection(selected,false).machines);
        shown=deck.select(visible.machines);
        int n=shown.size(), vms=0;
        for(Cluster.Item item:shown) if(item.vm()) vms++;
        count.setText(deck.filtered()?n+" / "+visible.machines.size():vms+" VM   ·   "+(n-vms)+" CT");
        empty.setVisibility(n==0?View.VISIBLE:View.GONE);
        if(n==0) {
            empty.setText(s(deck.filtered()?R.string.no_matches:R.string.no_visible_vms_or_cts_check));
            if(!host.kiosk && deck.filtered()) press(empty,PANEL,11,BORDER,()->{deck.clear();searchChanged();});
            else {empty.setBackground(null);empty.setOnClickListener(null);}
        }
        cells.clear();
        headers.clear();
        String last=null;
        for(Cluster.Item item:shown) {
            String label=deck.label(item);
            if(deck.layout.group && !deck.layout.manual() && !label.equalsIgnoreCase(last)) {
                while(cells.size()%columns!=0) cells.add(null);
                headers.put(cells.size(),PanelOptions.category(label));
                for(int i=0;i<columns;i++) cells.add(null);
                last=label;
            }
            cells.add(item);
        }
        if(wide) adapter.notifyDataSetChanged();
        else {
            // Keep the existing phone rows across ticks and edits with unchanged geometry.
            if(!mobileGrouped && headers.isEmpty() && n==phoneCards.size()) {
                for(int i=0;i<n;i++) phoneCards.get(i).bind(shown.get(i));
                return;
            }
            mobileGrouped=!headers.isEmpty();
            phoneCards.clear();
            mobileGrid.removeAllViews();
            for(int i=0;i<cells.size();i+=columns) {
                if(headers.containsKey(i)) mobileGrid.addView(header(headers.get(i)));
                else {
                    LinearLayout row=row();
                    for(int j=0;j<columns;j++) {
                        if(j>0) gap(row,10);
                        Cluster.Item item=i+j<cells.size()?cells.get(i+j):null;
                        if(item==null) grow(row,new Space(a));
                        else {
                            GuestTile card=new GuestTile();
                            phoneCards.add(card);
                            grow(row,card.bind(item));
                        }
                    }
                    mobileGrid.addView(row);
                }
                gap(mobileGrid,12);
            }
        }
    }

    private TextView header(String label) {
        TextView title=single(txt(label,15,GOLD,true));
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(dp(28));
        return title;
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
        final ImageView icon=symbol(Art.BOX,MINT,s(R.string.edit_tile));
        final ImageView star=symbol(Art.STAR,MUTED,null);
        final TextView name=single(txt("",deck.layout.size==2?19:17,TEXT,true));
        final TextView sub=single(txt("",12,MUTED,false)), state=txt("",11,MUTED,true);
        final TextView category=single(txt("",12,GOLD,true)), uptime=single(small(""));
        final TextView cpu=txt("",13,TEXT,true), ram=txt("",13,TEXT,true), disk=txt("",13,TEXT,true);
        final TextView diskLabel=single(small(""));
        final Art.Bar cpuBar=new Art.Bar(a,0,GOLD), ramBar=new Art.Bar(a,0,MINT), diskBar=new Art.Bar(a,0,BLUE);
        final Art.Chart chart=new Art.Chart(a,Collections.emptyList(),GOLD,false);
        final boolean compact=deck.layout.size==0;
        Cluster.Item bound;
        String boundFile;
        boolean boundStar;
        int iconRevision;

        GuestTile() {
            tile.setTag(this);
            press(tile,CARD,17,BORDER,() -> open(bound));
            tile.setOnLongClickListener(v->{
                if(host.kiosk || host.locked()) return true;
                if(!deck.layout.manual()) { customize(bound); return true; }
                dragging=bound.id();
                boolean started=v.startDragAndDrop(android.content.ClipData.newPlainText("",""),
                        new View.DragShadowBuilder(v),dragging,0);
                if(!started) dragging=null;
                return started;
            });
            tile.setOnDragListener((v,e)->drag(e));
            pad(tile,compact?11:deck.layout.size==2?19:15,compact?10:14);
            LinearLayout head=row();
            icon.setBackground(round(BG,11,0));
            if(!host.kiosk) icon.setOnClickListener(v->customize(bound));
            icon.setFocusable(!host.kiosk);
            add(head,pad(icon,8,8),42,42,0);
            gap(head,compact?7:10);
            LinearLayout label=col();
            label.addView(name);
            gap(label,4);
            label.addView(sub);
            grow(head,label);
            press(star,CARD,12,0,()->{
                if(host.kiosk || host.locked()) return;
                store.star(bound.id(),!deck.starred(bound));
                guests();
            });
            if(!host.kiosk) add(head,pad(star,10,10),44,44,0);
            tile.addView(head);
            gap(tile,compact?5:10);
            LinearLayout info=row();
            info.addView(state);
            gap(info,8);
            grow(info,category);
            if(deck.layout.has(Deck.UPTIME)) info.addView(uptime);
            tile.addView(info);
            if(deck.layout.has(Deck.CPU)) {
                gap(tile,compact?7:12);
                LinearLayout cpuLine=row();
                cpuLine.addView(small("CPU"));
                gap(cpuLine,14);
                add(cpuLine,deck.layout.has(Deck.CHART)?chart:new Space(a),0,16,1);
                gap(cpuLine,14);
                cpuLine.addView(cpu);
                tile.addView(cpuLine);
                gap(tile,5);
                tile.addView(cpuBar,FILL,dp(5));
            }
            if(deck.layout.has(Deck.RAM)) metric(small("RAM"),ram,ramBar);
            if(deck.layout.has(Deck.DISK)) metric(diskLabel,disk,diskBar);
        }
        private boolean drag(DragEvent event) {
            if(dragging==null || bound==null || event.getLocalState()!=dragging) return false;
            switch(event.getAction()) {
                case DragEvent.ACTION_DRAG_ENTERED:
                    dragTarget=tile;
                    tile.setBackground(round(PANEL,17,GOLD));
                    break;
                case DragEvent.ACTION_DRAG_EXITED:
                    press(tile,CARD,17,BORDER,()->open(bound));
                    if(dragTarget==tile) dragTarget=null;
                    break;
                case DragEvent.ACTION_DROP:
                    if(deck.move(shown,dragging,bound.id())) store.save();
                    break;
                case DragEvent.ACTION_DRAG_ENDED:
                    if(dragTarget!=null) {
                        GuestTile target=(GuestTile)dragTarget.getTag();
                        press(dragTarget,CARD,17,BORDER,()->open(target.bound));
                        dragTarget=null;
                    }
                    dragging=null;
                    tile.post(Board.this::guests);
                    break;
            }
            return true;
        }
        private void metric(TextView label,TextView value,Art.Bar bar) {
            gap(tile,compact?7:11);
            LinearLayout r=row();
            grow(r,label);
            gap(r,5);
            r.addView(value);
            tile.addView(r);
            gap(tile,5);
            tile.addView(bar,FILL,dp(5));
        }
        View bind(Cluster.Item g) {
            boolean marked=deck.starred(g);
            boolean changed=bound==null || !bound.id().equals(g.id()) || !bound.name.equals(g.name);
            if(changed || boundStar!=marked) {
                boundStar=marked;
                star.setImageDrawable(new Art.Symbol(marked?Art.MARKED:Art.STAR,marked?GOLD:MUTED));
                star.setSelected(marked);
                star.setContentDescription(s(marked?R.string.unstar:R.string.star_tile)+" · "+g.name);
            }
            String file=store.customIcon(g.id());
            if(changed || !Objects.equals(file,boundFile) || iconRevision!=store.iconRevision) {
                icon.setContentDescription(host.kiosk?null:s(R.string.edit_tile)+" · "+g.name);
                icon.setTag(null);
                icon.setBackground(round(BG,11,0));
                icon.setImageDrawable(new Art.Symbol(g.vm()?Art.SCREEN:Art.BOX,g.vm()?BLUE:MINT));
                if(file!=null) host.icons.custom(file,icon);
                iconRevision=store.iconRevision;
                boundFile=file;
            }
            if(file==null && prefs.getBoolean("icons",true)) host.icons.bind(g.name,icon);
            if(changed) name.setText(g.name);
            if(changed || !bound.node.equals(g.node)) sub.setText(g.label()+"   ·   "+g.node);
            category.setText(deck.layout.group && !deck.layout.manual()?"":deck.label(g));
            uptime.setText(g.live()?Fmt.uptime(g.uptime):"—");
            if (bound==null || !bound.status.equals(g.status)) setStatus(state,g);
            cpu.setText(g.live()?Fmt.percent(g.cpu):"—");
            if(deck.layout.has(Deck.CHART)) chart.update(samples.getOrDefault(g.id(),Collections.emptyList()));
            cpuBar.update(g.live()?g.cpu:-1,GOLD);
            ram.setText(Fmt.usage(g.live()?g.ram:-1,g.ramMax));
            ramBar.update(g.live()?Fmt.ratio(g.ram,g.ramMax):-1,MINT);
            long used=g.live()&&!g.vm()?g.disk:-1;
            diskLabel.setText(g.vm()?s(R.string.boot_disk):s(R.string.disk));
            disk.setText(g.vm()?(g.diskMax>0?Fmt.bytes(g.diskMax):"—"):Fmt.usage(used,g.diskMax));
            diskBar.update(Fmt.ratio(used,g.diskMax),BLUE);
            bound=g;
            return tile;
        }
    }

    private final class GuestAdapter extends BaseAdapter {
        public int getCount() { return cells.size(); }
        public Cluster.Item getItem(int i) { return cells.get(i); }
        public long getItemId(int i) { return getItem(i)==null?-1L-i:getItem(i).vmid; }
        public boolean hasStableIds() { return true; }
        public boolean areAllItemsEnabled() { return false; }
        public boolean isEnabled(int i) { return i>=0 && i<cells.size() && cells.get(i)!=null; }
        public int getViewTypeCount() { return 4; }
        public int getItemViewType(int i) { return isEnabled(i)?0:headers.containsKey(i)?1:headers.containsKey(i-i%columns)?2:3; }
        public View getView(int i,View recycled,ViewGroup parent) {
            if(headers.containsKey(i)) return header(headers.get(i));
            if(getItem(i)==null) {
                Space space=new Space(a);
                // GridView sizes a row from its last cell, including padding cells.
                if(headers.containsKey(i-i%columns)) space.setMinimumHeight(dp(28));
                else {
                    View filler=recycled==null?new GuestTile().tile:recycled;
                    filler.setVisibility(View.INVISIBLE);
                    return filler;
                }
                return space;
            }
            GuestTile card=recycled==null?new GuestTile():(GuestTile)recycled.getTag();
            return card.bind(getItem(i));
        }
    }

    private void open(Cluster.Item item) {
        if(bar!=null) bar.hideKeyboard();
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
        if(host.kiosk || host.locked() || closed) return false;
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
        updateBadge.setVisibility(!host.kiosk && host.updates.available()?View.VISIBLE:View.GONE);
        if (updateButton!=null) host.updates.decorate(updateButton);
    }

    void menu() {
        if(host.locked()) return;
        if(bar!=null) bar.hideKeyboard();
        dismiss();
        LinearLayout menu=pad(col(),16,18);
        menu.setBackground(round(PANEL,18,BORDER));
        menu.addView(title(Lang.s(R.string.select_view)));
        gap(menu,8);
        menuOptions=col();
        boolean compact=height()<465;
        if (compact) menu.addView(menuOptions);
        else {
            ScrollView menuScroll=new ScrollView(a);
            menuScroll.addView(menuOptions);
            // Reserve room for live node changes without moving the other controls.
            int rows=Math.max(4,1+(data==null?0:data.nodes.size()));
            add(menu,menuScroll,FILL,Math.min(height()-(host.vault.enabled()?335:276),rows*54),0);
        }
        drawOptions();
        gap(menu,10);
        line(menu);
        gap(menu,10);
        if(host.vault.enabled()) {
            menu.addView(button(s(host.kiosk?R.string.exit_kiosk:R.string.lock_now),false,host::lock));
            gap(menu,8);
        }
        if(!host.kiosk) {
            updateButton=button("",false,() -> { dismiss(); host.updates.open(); });
            updateLabels();
            menu.addView(updateButton);
            gap(menu,8);
            TextView exit=button(Lang.s(R.string.sign_out),false,() -> host.logout(null));
            exit.setTextColor(RED);
            menu.addView(exit);
            gap(menu,10);
            menu.addView(single(small(client.origin)));
        }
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
        press(opt,active?(GOLD & 0x00ffffff)|0x20000000:PANEL,10,0,() -> {
            overlay.dismiss();
            pickNode(key);
        });
        grow(opt,single(txt(n==null?Lang.s(R.string.entire_cluster):n.name,16,active?GOLD:TEXT,true)));
        if (n!=null) opt.addView(status(n));
        if (active) { gap(opt,8); opt.addView(txt("✓",17,GOLD,true)); }
        add(l,pad(opt,12,0),FILL,52,0);
        gap(l,2);
    }

    void settingsSaved(String language,boolean refresh) {
        if(Lang.english()!=language.equals("en")) {
            host.configureLanguage(language);
            taskText=null;
            error=null;
        }
        layout();
        if(refresh) host.refresh();
    }
}
