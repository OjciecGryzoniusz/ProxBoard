package space.calisil.proxboard;

import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import static space.calisil.proxboard.Lang.s;

/** Per-guest presentation only. This editor never submits anything to Proxmox. */
final class TileEditor extends PanelDialog {
    static final int PICK=2021;
    private final TileStore store;
    private final Cluster.Item item;
    private final Runnable done;
    private final List<Cluster.Item> shown;
    private final int original;
    private EditText position;
    private int destination;
    private final ImageView preview=symbol(Art.BOX,MINT,null);
    private final EditText label=input(s(R.string.category_example),32);
    private final Switch star;
    private final TextView choose,reset;
    private Bitmap selected;
    private boolean changed, reading;
    boolean pending;

    TileEditor(MainActivity host,TileStore store,Cluster.Item item,List<Cluster.Item> shown,Runnable done) {
        super(host,s(R.string.edit_tile),item.label()+"   ·   "+item.name);
        this.store=store;
        this.item=item;
        this.done=done;
        this.shown=shown;
        original=shown.indexOf(item);
        destination=original;
        star=toggle(s(R.string.favorite_tile),store.deck.starred(item));
        if(store.deck.layout.manual() && shown.size()>1 && original>=0) {
            section(s(R.string.tile_position)+"   ·   1–"+shown.size());
            position=input("",9);
            position.setContentDescription(s(R.string.tile_position));
            position.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            position.setText(String.valueOf(original+1));
            position.setSelectAllOnFocus(true);
            body.addView(position);
        }
        section(s(R.string.tile_category));
        label.setText(store.deck.label(item));
        body.addView(label);
        Set<String> names=new TreeSet<>(Deck.CATEGORIES);
        names.addAll(store.deck.labels.values());
        if(!names.isEmpty()) {
            HorizontalScrollView scroll=new HorizontalScrollView(a);
            scroll.setHorizontalScrollBarEnabled(false);
            LinearLayout existing=row();
            scroll.addView(existing);
            for(String name:names) {
                if(existing.getChildCount()>0) gap(existing,6);
                existing.addView(button(name,false,()->label.setText(name)));
            }
            gap(body,7);
            body.addView(scroll);
        }
        section(s(R.string.tile_icon));
        LinearLayout row=row();
        preview.setBackground(round(BG,12,0));
        add(row,pad(preview,9,9),58,58,0);
        gap(row,12);
        choose=button(s(R.string.pick_icon),false,this::pick);
        grow(row,choose);
        body.addView(row);
        gap(body,8);
        reset=button(s(R.string.reset_icon),false,()->{
            selected=null;
            changed=true;
            fallback();
        });
        body.addView(reset);
        String existing=store.customIcon(item.id());
        if(existing!=null) host.icons.custom(existing,preview);
        else fallback();
        gap(body,10);
        body.addView(small(s(R.string.local_only)));
        action(s(R.string.cancel),false,()->window.dismiss());
        action(s(R.string.save),true,this::save);
    }

    private void fallback() {
        preview.setTag(null);
        preview.setBackground(round(BG,12,0));
        preview.setImageDrawable(new Art.Symbol(item.vm()?Art.SCREEN:Art.BOX,item.vm()?BLUE:MINT));
        if(host.prefs.getBoolean("icons",true)) host.icons.bind(item.name,preview);
        reset.setVisibility(View.GONE);
    }

    private void pick() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try {
            pending=true;
            host.startActivityForResult(intent,PICK);
        } catch(ActivityNotFoundException | SecurityException ex) {
            pending=false;
            error();
        }
    }

    void picked(Uri uri) {
        if(!pending || !window.isShowing()) return;
        pending=false;
        if(uri==null) return;
        busy(true);
        host.task(host.detail,()->Icons.thumbnail(host,uri),image->{
            if(!window.isShowing()) return;
            selected=image;
            changed=true;
            preview.setTag(null);
            preview.setBackground(round(BG,12,0));
            preview.setImageBitmap(image);
            reset.setVisibility(View.VISIBLE);
            busy(false);
        },failure->{ if(window.isShowing()) { busy(false); error(); } });
    }

    private void busy(boolean value) {
        reading=value;
        choose.setEnabled(!value);
        reset.setEnabled(!value);
        choose.setText(s(value?R.string.icon_busy:R.string.pick_icon));
    }

    private void error() {
        Toast.makeText(a,s(R.string.icon_error),Toast.LENGTH_LONG).show();
    }

    private void save() {
        if(reading) return;
        if(position!=null) {
            try { destination=Integer.parseInt(position.getText().toString())-1; }
            catch(NumberFormatException e) { destination=-1; }
            if(destination<0 || destination>=shown.size()) {
                position.setError(s(R.string.tile_position)+" · 1–"+shown.size());
                position.requestFocus();
                return;
            }
        }
        String id=item.id(), category=label.getText().toString().trim();
        boolean checked=star.isChecked();
        if(!changed) {
            complete(id,category,checked,store.customIcon(id)!=null);
            return;
        }
        busy(true);
        window.setCancelable(false);
        for(int i=0;i<actions.getChildCount();i++) actions.getChildAt(i).setEnabled(false);
        host.icons.store(store.file(id),selected,ok->{
            if(ok) complete(id,category,checked,selected!=null);
            else if(window.isShowing()) {
                window.setCancelable(true);
                for(int i=0;i<actions.getChildCount();i++) actions.getChildAt(i).setEnabled(true);
                busy(false);
                error();
            }
        });
    }

    private void complete(String id,String category,boolean checked,boolean custom) {
        if(destination!=original && store.deck.move(shown,id,shown.get(destination).id())) store.save();
        store.star(id,checked);
        store.customize(id,category,custom);
        window.dismiss();
        done.run();
    }
}
