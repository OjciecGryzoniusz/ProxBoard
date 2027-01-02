package space.calisil.proxboard;

import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import static space.calisil.proxboard.Lang.s;

final class AlertOptions extends Ui {
    private final PanelDialog form;
    private final WatchBook book;
    final LinearLayout page=col();
    private final LinearLayout rows=col();
    private final Switch on,nodes,stars,notifications,background;
    private final EditText cpu,ram,disk;
    private final TextView addButton;
    private final int[] intervals={30,60,300};
    private final PanelDialog.Choices seconds,confirm;
    private final List<TargetRow> targets=new ArrayList<>();

    AlertOptions(PanelDialog panel,WatchBook book) {
        super(panel.host);
        form=panel;
        this.book=book;
        Watch.Rules rules=book.load();
        on=form.toggle(page,s(R.string.enable_alerts),rules.enabled);
        page.addView(small(s(R.string.monitor_hint)));
        LinearLayout content=col();
        page.addView(content);
        content.setVisibility(rules.enabled?View.VISIBLE:View.GONE);
        on.setOnCheckedChangeListener((v,value)->content.setVisibility(value?View.VISIBLE:View.GONE));
        nodes=form.toggle(content,s(R.string.node_offline_alert),rules.nodes);
        stars=form.toggle(content,s(R.string.star_alert),rules.favorites);
        section(content,s(R.string.usage_limits));
        LinearLayout limits=row();
        cpu=limit(limits,"CPU",rules.cpu);
        gap(limits,8);
        ram=limit(limits,"RAM",rules.ram);
        gap(limits,8);
        disk=limit(limits,s(R.string.storage),rules.disk);
        content.addView(limits);
        gap(content,6);
        content.addView(small(s(R.string.limits_hint)));
        section(content,s(R.string.failures_needed));
        confirm=form.new Choices(content,rules.confirm-1,3,"1","2","3");
        gap(content,6);
        content.addView(small(s(R.string.confirm_hint)));
        section(content,s(R.string.service_checks));
        content.addView(small(s(R.string.target_hint)));
        gap(content,10);
        seconds=form.new Choices(content,rules.seconds==30?0:rules.seconds==60?1:2,3,"30 s","1 min","5 min");
        content.addView(rows);
        gap(content,10);
        addButton=button(s(R.string.add_target),false,()->append("",""));
        content.addView(addButton);
        for(Watch.Target t:rules.targets) append(t.name,t.uri.toString());
        gap(content,16);line(content);
        notifications=form.toggle(content,s(R.string.android_alerts),rules.notifications);
        if(rules.notifications && !book.canNotify()) content.addView(small(s(R.string.notify_denied)));
        background=form.toggle(content,s(R.string.job_services),rules.background);
        content.addView(small(s(R.string.job_hint)));
    }
    private void section(LinearLayout parent,String name) {
        gap(parent,14); parent.addView(title(name));gap(parent,8);
    }
    private EditText limit(LinearLayout parent,String name,int value) {
        LinearLayout block=col();
        block.addView(single(small(name)));
        gap(block,5);
        EditText input=form.input("0",3);
        input.setContentDescription(name+" %");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(value));
        input.setSelectAllOnFocus(true);
        block.addView(input);
        grow(parent,block);
        return input;
    }
    private final class TargetRow {
        final LinearLayout view=col();
        final EditText name=form.input(s(R.string.target_name),40), url=form.input("https://  /  tcp://",250);
        TargetRow(String label,String endpoint) {
            name.setText(label);
            name.setContentDescription(s(R.string.target_name));
            url.setText(endpoint);
            url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
            url.setContentDescription(s(R.string.target_address));
            gap(view,12);
            LinearLayout heading=row();
            grow(heading,name);
            gap(heading,6);
            ImageView remove=symbol(Art.CLOSE,RED,s(R.string.remove_target));
            press(remove,CARD,11,BORDER,()->{
                targets.remove(this);
                if(targets.isEmpty()) background.setChecked(false);
                rows.removeView(view);
                addButton.setVisibility(View.VISIBLE);
            });
            add(heading,pad(remove,12,12),46,46,0);
            view.addView(heading);
            gap(view,6);
            view.addView(url);
            rows.addView(view);
        }
    }
    private void append(String name,String url) {
        if(targets.size()>=Watch.LIMIT) return;
        TargetRow added=new TargetRow(name,url);
        targets.add(added);
        if(targets.size()>=Watch.LIMIT) addButton.setVisibility(View.GONE);
        if(name.isEmpty()) added.name.requestFocus();
    }
    private Watch.Rules failure(EditText field,int string) {
        field.setError(s(string));
        field.post(field::requestFocus);
        return null;
    }
    Watch.Rules draft() {
        if(!on.isChecked()) { Watch.Rules prior=book.load(); prior.enabled=false; return prior; }
        Watch.Rules r=new Watch.Rules();
        r.enabled=on.isChecked();
        r.nodes=nodes.isChecked();
        r.favorites=stars.isChecked();
        r.notifications=notifications.isChecked();
        r.background=background.isChecked();
        r.seconds=intervals[seconds.index];
        r.confirm=confirm.index+1;
        EditText field=cpu;
        try {
            r.cpu=Watch.limit(cpu.getText().toString());
            field=ram; r.ram=Watch.limit(ram.getText().toString());
            field=disk; r.disk=Watch.limit(disk.getText().toString());
        } catch(IllegalArgumentException ex) { return failure(field,R.string.limit_error); }
        Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for(TargetRow row:targets) {
            String name=row.name.getText().toString().trim(),url=row.url.getText().toString().trim();
            if(name.isEmpty() && url.isEmpty()) continue;
            if(name.isEmpty() || !names.add(name)) return failure(row.name,R.string.target_name_error);
            try { r.targets.add(new Watch.Target(name,url)); }
            catch(IllegalArgumentException ex) { return failure(row.url,R.string.target_error); }
        }
        if(r.targets.isEmpty() && background.isChecked()) {
            if(targets.isEmpty()) append("","");
            return failure(targets.get(0).name,R.string.add_first);
        }
        return r;
    }
}
