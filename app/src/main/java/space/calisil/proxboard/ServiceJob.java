package space.calisil.proxboard;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

/** An opt-in periodic network check. This component never opens the vault or accesses PVE. */
public final class ServiceJob extends JobService {
    private static final int ID=2208;
    private static final String PROFILE="watch_profile";
    private final Handler main=new Handler(Looper.getMainLooper());
    private ExecutorService worker;

    static void clear(Context c) {
        c.getSharedPreferences("board",0).edit().remove(PROFILE).apply();
        c.getSystemService(JobScheduler.class).cancel(ID);
        WatchBook.clearNotification(c);
    }
    static boolean schedule(Context c,WatchBook book,Watch.Rules rules) {
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        SharedPreferences settings=c.getSharedPreferences("board",0);
        if(!rules.enabled || !rules.background || rules.targets.isEmpty()) {
            settings.edit().remove(PROFILE).apply();
            scheduler.cancel(ID);
            return true;
        }
        if(book.profile.equals(settings.getString(PROFILE,"")) && scheduler.getPendingJob(ID)!=null) return true;
        settings.edit().putString(PROFILE,book.profile).apply();
        JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,ServiceJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15*60*1000L).build();
        try { return scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS; }
        catch(RuntimeException e) { return false; }
    }

    @Override public boolean onStartJob(JobParameters params) {
        String profile=getSharedPreferences("board",0).getString(PROFILE,"");
        if(profile.isEmpty() || Monitor.foreground!=null) return false;
        WatchBook book=new WatchBook(this,profile);
        Watch.Rules r=book.load();
        if(!r.enabled || !r.background || r.targets.isEmpty()) return false;
        ExecutorService current=Executors.newSingleThreadExecutor();
        worker=current;
        current.submit(()->{
            List<Watch.Sample> samples=Monitor.run(r);
            main.post(()->{
                if(worker!=current) return;
                worker=null;
                current.shutdown();
                Watch.Rules latest=book.load();
                if(Monitor.foreground==null && latest.enabled && latest.background &&
                        profile.equals(getSharedPreferences("board",0).getString(PROFILE,"")) &&
                        Monitor.sameTargets(r,latest)) book.record(true,samples,latest);
                jobFinished(params,false);
            });
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if(worker!=null) worker.shutdownNow();
        worker=null;
        return false;
    }
}
