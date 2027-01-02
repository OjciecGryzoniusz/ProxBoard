package space.calisil.proxboard;

import android.os.Build;
import android.widget.Toast;
import java.util.*;
import java.util.concurrent.*;
import static space.calisil.proxboard.Lang.s;

final class Monitor {
    static Monitor foreground;
    final WatchBook book;
    private Watch.Rules rules;
    private final MainActivity host;
    private final Board board;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> running;
    private int generation;
    private final Runnable tick=this::check;

    Monitor(MainActivity host,Board board,String profile) {
        this.host=host;
        this.board=board;
        book=new WatchBook(host,profile);
        rules=book.load();
    }

    boolean enabled() { return rules.enabled; }
    boolean checking() { return running!=null; }
    int active() {
        int n=0;
        for(WatchBook.Entry e:book.current()) if(e.state.active) n++;
        return n;
    }
    void start() {
        if(foreground==this || !host.watching() || board.closed) return;
        foreground=this;
        if(!ServiceJob.schedule(host,book,rules)) Toast.makeText(host,s(R.string.job_error),Toast.LENGTH_LONG).show();
        if(enabled()) { board.updateAlerts(); check(); }
    }
    void pause() {
        if(foreground==this) foreground=null;
        generation++;
        host.main.removeCallbacks(tick);
        if(running!=null) running.cancel(true);
        running=null;
    }
    void close() { pause(); worker.shutdownNow(); }

    void configure(Watch.Rules next) {
        boolean ask=next.enabled && next.notifications && (!rules.enabled || !rules.notifications);
        pause();
        rules=next;
        book.save(next);
        if(ask && Build.VERSION.SDK_INT>=33 && host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                !=android.content.pm.PackageManager.PERMISSION_GRANTED)
            host.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},220);
        else if(ask && !book.canNotify()) Toast.makeText(host,s(R.string.notify_denied),Toast.LENGTH_LONG).show();
    }

    void cluster(Cluster snapshot) {
        if(!enabled() || foreground!=this) return;
        book.record(false,Watch.cluster(rules,snapshot,board.deck.stars),rules);
        board.updateAlerts();
    }

    void checkNow() {
        if(foreground!=this) return;
        host.refresh();
        check();
    }
    private void check() {
        if(!enabled() || rules.targets.isEmpty() || foreground!=this || running!=null) return;
        host.main.removeCallbacks(tick);
        int start=++generation;
        Watch.Rules config=rules;
        running=host.task(worker,()->run(config),samples->{
            if(start!=generation || foreground!=this) return;
            book.record(true,samples,config);
            finish();
        },ex->{ if(start==generation) finish(); });
        board.updateAlerts();
    }
    private void finish() {
        running=null;
        board.updateAlerts();
        host.main.postDelayed(tick,rules.seconds*1000L);
    }

    static boolean sameTargets(Watch.Rules a,Watch.Rules b) {
        if(a.targets.size()!=b.targets.size()) return false;
        for(int i=0;i<a.targets.size();i++) {
            Watch.Target x=a.targets.get(i), y=b.targets.get(i);
            if(!x.name.equals(y.name) || !x.uri.equals(y.uri)) return false;
        }
        return true;
    }
    static List<Watch.Sample> run(Watch.Rules config) {
        List<Watch.Sample> results=new ArrayList<>();
        for(Watch.Target t:config.targets) {
            if(Thread.currentThread().isInterrupted()) break;
            results.add(t.check());
        }
        return results;
    }
}
