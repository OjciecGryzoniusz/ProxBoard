package space.calisil.proxboard;

import android.content.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;

/** A guest follows its VMID across nodes. Layouts are separate for each node and the cluster. */
final class TileStore {
    private final SharedPreferences prefs;
    private final Set<String> icons;
    private String scope;
    final String profile;
    int iconRevision;
    final Deck deck=new Deck();

    TileStore(Context context,PveClient client) {
        profile=profile(client.origin,client.account());
        prefs=context.getSharedPreferences(profile,Context.MODE_PRIVATE);
        deck.stars.addAll(prefs.getStringSet("stars",Collections.emptySet()));
        icons=new HashSet<>(prefs.getStringSet("icons",Collections.emptySet()));
        for(Map.Entry<String,?> entry:prefs.getAll().entrySet()) {
            String key=entry.getKey();
            if(key.startsWith("category:")) deck.labels.put(key.substring(9),(String)entry.getValue());
        }
        load(null);
    }

    private static String profile(String origin,String account) {
        try {
            byte[] data=(origin+"\n"+account).getBytes(StandardCharsets.UTF_8);
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(data);
            return "tiles-"+android.util.Base64.encodeToString(hash,android.util.Base64.NO_WRAP |
                    android.util.Base64.NO_PADDING | android.util.Base64.URL_SAFE);
        } catch(NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    void load(String node) {
        scope=node==null?"all:":"node:"+node+":";
        Deck.Layout view=new Deck.Layout();
        try { view.order=Deck.Order.valueOf(prefs.getString(scope+"sort","ID")); }
        catch(IllegalArgumentException ignored) { view.order=Deck.Order.ID; }
        view.size=prefs.getInt(scope+"size",1);
        view.fields=prefs.getInt(scope+"fields",Deck.DEFAULT_FIELDS);
        view.pin=prefs.getBoolean(scope+"pin",false);
        view.group=prefs.getBoolean(scope+"group",false);
        view.descending=prefs.getBoolean(scope+"desc",false);
        String ids=prefs.getString(scope+"order","");
        if(!ids.isEmpty()) Collections.addAll(view.positions,ids.split(","));
        deck.layout=view;
        deck.clear();
    }

    void save() {
        Deck.Layout view=deck.layout;
        prefs.edit().putString(scope+"sort",view.order.name()).putInt(scope+"size",view.size)
                .putInt(scope+"fields",view.fields).putBoolean(scope+"pin",view.pin)
                .putBoolean(scope+"group",view.group).putBoolean(scope+"desc",view.descending)
                .putString(scope+"order",String.join(",",view.positions)).apply();
    }

    void star(String id,boolean checked) {
        if(checked) deck.stars.add(id); else deck.stars.remove(id);
        prefs.edit().putStringSet("stars",new HashSet<>(deck.stars)).apply();
    }

    String customIcon(String id) { return icons.contains(id)?file(id):null; }
    String file(String id) { return profile+"-"+id.replace('/','-')+".png"; }

    void customize(String id,String category,boolean custom) {
        SharedPreferences.Editor edit=prefs.edit();
        if(category.isEmpty()) {
            deck.labels.remove(id);
            edit.remove("category:"+id);
        } else {
            deck.labels.put(id,category);
            edit.putString("category:"+id,category);
        }
        if(custom || icons.contains(id)) iconRevision++;
        if(custom) icons.add(id); else icons.remove(id);
        edit.putStringSet("icons",new HashSet<>(icons)).apply();
    }

    // Only a confirmed delete should erase local metadata. A missing row may be transient.
    void forget(String id) {
        star(id,false);
        customize(id,"",false);
        deck.layout.positions.remove(id);
        SharedPreferences.Editor edit=prefs.edit();
        for(Map.Entry<String,?> e:prefs.getAll().entrySet()) {
            if(!e.getKey().endsWith(":order")) continue;
            List<String> order=new ArrayList<>(Arrays.asList(((String)e.getValue()).split(",")));
            if(order.remove(id)) edit.putString(e.getKey(),String.join(",",order));
        }
        edit.apply();
    }
}
