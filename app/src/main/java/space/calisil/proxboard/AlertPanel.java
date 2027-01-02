package space.calisil.proxboard;

import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import static space.calisil.proxboard.Lang.s;

final class AlertPanel extends PanelDialog {
    private final Monitor monitor;
    private final TextView check;
    private final SimpleDateFormat date=new SimpleDateFormat("dd.MM · HH:mm:ss",Locale.ROOT);
    AlertPanel(MainActivity host,Monitor monitor) {
        super(host,s(R.string.alert_center),s(R.string.whole_view));
        this.monitor=monitor;
        action(s(R.string.close),false,()->window.dismiss());
        check=button("",true,monitor::checkNow);
        gap(actions,8);
        grow(actions,check);
        render();
    }

    void render() {
        body.removeAllViews();
        check.setEnabled(!monitor.checking());
        check.setText(s(monitor.checking()?R.string.checking_now:R.string.probe_now));
        List<WatchBook.Entry> current=monitor.book.current();
        int count=monitor.active();
        section(s(R.string.active_alarms)+"   ·   "+count);
        boolean pending=false;
        for(WatchBook.Entry e:current) if(e.sample.bad) {
            if(!e.state.active) pending=true;
            if(!e.sample.kind.equals("service")) entry(e,false);
        }
        if(count==0) body.addView(txt(s(pending?R.string.check_pending:R.string.no_alerts),15,pending?GOLD:MINT,true));
        Watch.Rules rules=monitor.book.load();
        if(rules.notifications && !monitor.book.canNotify()) body.addView(small(s(R.string.notify_denied)));
        if(!rules.targets.isEmpty()) {
            section(s(R.string.service_checks));
            for(Watch.Target target:rules.targets) {
                WatchBook.Entry found=null;
                for(WatchBook.Entry e:current)
                    if(e.sample.kind.equals("service") && e.sample.title.equals(target.name)) found=e;
                if(found==null) pair(body,target.name,s(R.string.pending_sample));
                else entry(found,false);
            }
        }
        section(s(R.string.alert_history));
        List<WatchBook.Entry> history=monitor.book.read("events");
        if(history.isEmpty()) body.addView(small(s(R.string.empty_history)));
        for(WatchBook.Entry e:history) entry(e,true);
    }
    private void entry(WatchBook.Entry e,boolean history) {
        Watch.Sample sample=e.sample;
        int color=e.state.active?RED:sample.bad?GOLD:MINT;
        String status=s(e.state.active?R.string.problem:sample.bad?R.string.pending_sample:
                history?R.string.recovered:R.string.online);
        LinearLayout row=pad(col(),11,9);
        row.setBackground(round(CARD,11,0));
        LinearLayout top=row();
        grow(top,txt(sample.title,15,TEXT,true));
        gap(top,6);
        top.addView(txt(status,12,color,true));
        row.addView(top);
        gap(row,4);
        row.addView(small(info(sample)+"   ·   "+date.format(new Date(e.time))));
        body.addView(row);
        gap(body,6);
    }
    private static String info(Watch.Sample sample) {
        switch(sample.kind) {
            case "api": return s(R.string.pve_link);
            case "guest": return s(R.string.watched_guest);
            case "node": return s(R.string.node);
            case "service":
                String result=sample.value==-4?"DNS":sample.value==-3?s(R.string.probe_timeout):
                        sample.value==-2?"TLS":sample.value==-1?s(R.string.probe_failed):
                        sample.value==0?"TCP":"HTTP "+sample.value;
                return result+" · "+sample.ms+" ms";
            default:
                return ("disk".equals(sample.kind)?s(R.string.storage):sample.kind.toUpperCase(Locale.ROOT))+" · "+sample.value+"%";
        }
    }
}
