package space.calisil.proxboard;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.os.Build;
import org.json.*;
import java.util.*;

/** Private per-account settings, current samples and a bounded history. Mutations run on the main thread. */
final class WatchBook {
    static final String CHANNEL="availability";
    private final Context app;
    private final SharedPreferences prefs;
    final String profile;
    WatchBook(Context c,String profile) {
        this.profile=profile;
        app=c.getApplicationContext();
        prefs=app.getSharedPreferences("alerts-"+profile,Context.MODE_PRIVATE);
    }
    private static JSONArray array(String text) {
        try { return new JSONArray(text); }
        catch(JSONException e) { return new JSONArray(); }
    }
    Watch.Rules load() {
        Watch.Rules r=new Watch.Rules();
        r.enabled=prefs.getBoolean("on",false);
        r.nodes=prefs.getBoolean("nodes",true);
        r.favorites=prefs.getBoolean("stars",false);
        r.notifications=prefs.getBoolean("notify",false);
        r.background=prefs.getBoolean("job",false);
        r.cpu=prefs.getInt("cpu",90);
        r.ram=prefs.getInt("ram",90);
        r.disk=prefs.getInt("disk",90);
        r.confirm=prefs.getInt("confirm",2);
        r.seconds=prefs.getInt("seconds",60);
        JSONArray list=array(prefs.getString("targets","[]"));
        for(int i=0;i<list.length() && i<Watch.LIMIT;i++) {
            try {
                JSONArray pair=list.getJSONArray(i);
                r.targets.add(new Watch.Target(pair.getString(0),pair.getString(1)));
            } catch(JSONException|IllegalArgumentException ignored) {}
        }
        return r;
    }
    void save(Watch.Rules r) {
        JSONArray targets=new JSONArray();
        for(Watch.Target t:r.targets) targets.put(new JSONArray().put(t.name).put(t.uri.toString()));
        SharedPreferences.Editor edit=prefs.edit().putBoolean("on",r.enabled).putBoolean("nodes",r.nodes)
                .putBoolean("stars",r.favorites).putBoolean("notify",r.notifications).putBoolean("job",r.background)
                .putInt("cpu",r.cpu).putInt("ram",r.ram).putInt("disk",r.disk)
                .putInt("seconds",r.seconds).putInt("confirm",r.confirm).putString("targets",targets.toString());
        if(!r.enabled || !targets.toString().equals(prefs.getString("targets","[]"))) edit.remove("checks");
        if(!r.enabled) edit.remove("cluster");
        if(!r.enabled || !r.notifications) clearNotification(app);
        edit.apply();
    }

    static final class Entry {
        final Watch.Sample sample;
        final Watch.State state;
        final long time;
        Entry(Watch.Sample sample,Watch.State state,long time) {
            this.sample=sample;this.state=state;this.time=time;
        }
        JSONArray encode() {
            return new JSONArray().put(sample.kind).put(sample.title).put(sample.bad).put(sample.value)
                    .put(sample.ms).put(state.failed).put(state.active).put(time);
        }
        Entry(JSONArray row) throws JSONException {
            this(new Watch.Sample(row.getString(0),row.getString(1),row.getBoolean(2),row.getInt(3),row.getInt(4)),
                    new Watch.State(row.getInt(5),row.getBoolean(6)),row.getLong(7));
        }
    }
    List<Entry> read(String key) {
        ArrayList<Entry> entries=new ArrayList<>();
        JSONArray data=array(prefs.getString(key,"[]"));
        for(int i=0;i<data.length();i++) {
            try { entries.add(new Entry(data.getJSONArray(i))); } catch(JSONException ignored) {}
        }
        return entries;
    }
    List<Entry> current() {
        List<Entry> results=read("cluster");
        results.addAll(read("checks"));
        return results;
    }
    void record(boolean services,List<Watch.Sample> samples,Watch.Rules r) {
        if(!r.enabled) return;
        String key=services?"checks":"cluster";
        Map<String,Entry> old=new LinkedHashMap<>();
        for(Entry entry:read(key)) old.put(entry.sample.id(),entry);
        JSONArray next=new JSONArray(),events=new JSONArray();
        int opened=0;
        long now=System.currentTimeMillis();
        for(Watch.Sample sample:samples) {
            Entry previous=old.remove(sample.id());
            Watch.State state=previous==null?new Watch.State(0,false):previous.state;
            Watch.State result=state.next(sample.bad,r.confirm);
            Entry e=new Entry(sample,result,now);
            // Store actionable readings and service timings, not healthy cluster telemetry.
            if(services || sample.bad) next.put(e.encode());
            if(result.active!=state.active) {
                if(result.active) opened++;
                if(events.length()<50) events.put(e.encode());
            }
        }
        // A PVE outage is not evidence that a guest or storage problem has cleared.
        if(!services && !samples.isEmpty() && samples.get(0).bad)
            for(Entry entry:old.values()) if(entry.state.active) next.put(entry.encode());
        SharedPreferences.Editor edit=prefs.edit().putString(key,next.toString());
        int changed=events.length();
        if(changed>0) {
            for(Entry e:read("events")) if(events.length()<50) events.put(e.encode());
            edit.putString("events",events.toString());
        }
        edit.apply();
        if(changed>0 && r.notifications) notifyChange(opened,changed-opened);
    }

    static void clearNotification(Context c) {
        c.getSystemService(NotificationManager.class).cancel(220);
    }
    boolean canNotify() {
        NotificationManager nm=app.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    private void notifyChange(int opened,int resolved) {
        NotificationManager nm=app.getSystemService(NotificationManager.class);
        if(!canNotify()) return;
        boolean en="en".equals(app.getSharedPreferences("board",0).getString("language","pl"));
        Configuration cfg=new Configuration(app.getResources().getConfiguration());
        cfg.setLocale(en?Locale.US:Locale.forLanguageTag("pl-PL"));
        Context c=app.createConfigurationContext(cfg);
        try {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,c.getString(R.string.alert_center),
                    NotificationManager.IMPORTANCE_DEFAULT));
            Intent intent=new Intent(app,MainActivity.class).setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap=PendingIntent.getActivity(app,220,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            String text=c.getString(R.string.new_alarms)+opened+"   ·   "+c.getString(R.string.recovered_count)+resolved;
            nm.notify(220,new Notification.Builder(app,CHANNEL).setSmallIcon(R.drawable.ic_watch)
                    .setContentTitle(c.getString(R.string.alert_center)).setContentText(text)
                    .setContentIntent(tap).setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setAutoCancel(true).setCategory(Notification.CATEGORY_STATUS).build());
        } catch(SecurityException ignored) {}
    }
}
