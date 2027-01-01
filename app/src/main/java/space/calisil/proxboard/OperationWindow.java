package space.calisil.proxboard;

import android.app.Dialog;
import android.content.Context;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Shared form, confirmation and task UI. Cancelling a read never cancels a submitted PVE task. */
abstract class OperationWindow extends Ui {
    final MainActivity host;
    final Board board;
    final PveOps ops;
    final Dialog window;
    final LinearLayout body;
    private final ScrollView scroll;
    private final TextView heading, subtitle, error, primary, back;
    private final LinearLayout footer;
    private Runnable previous;
    private Future<?> read;
    private Dialog review;
    private int page;
    private boolean running;
    private EditText secret;

    OperationWindow(MainActivity host,Board board) {
        super(host);
        this.host=host;
        this.board=board;
        ops=new PveOps(board.client);
        LinearLayout shell=pad(col(),width()<480?14:22,16);
        shell.setBackground(round(PANEL,18,BORDER));
        LinearLayout header=row(), names=col();
        heading=single(txt("",21,TEXT,true));
        subtitle=single(txt("",13,GOLD,false));
        names.addView(heading);
        gap(names,4);
        names.addView(subtitle);
        grow(header,names);
        gap(header,6);
        ImageView close=symbol(Art.CLOSE,TEXT,Lang.s(R.string.close));
        press(close,BORDER,12,0,this::dismiss);
        add(header,pad(close,13,13),46,46,0);
        shell.addView(header);
        gap(shell,13);
        line(shell);
        scroll=new ScrollView(a);
        body=pad(col(),1,12);
        scroll.addView(body);
        grow(shell,scroll);
        error=pad(txt("",14,RED,false),0,6);
        shell.addView(error);
        footer=row();
        back=button(Lang.s(R.string.back),false,this::goBack);
        primary=button("",true,()->{});
        add(footer,back,0,AUTO,.32f);
        gap(footer,8);
        add(footer,primary,0,AUTO,.68f);
        shell.addView(footer);
        window=dialog(shell,570,550,false);
        window.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        window.setOnDismissListener(ignored -> clear());
        window.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK || previous==null || running) return false;
            if(event.getAction()==KeyEvent.ACTION_UP) goBack();
            return true;
        });
    }

    private void goBack() { if(previous==null) dismiss(); else previous.run(); }
    void dismiss() { clear(); window.dismiss(); }
    private void clear() {
        page++;
        if(read!=null) read.cancel(true);
        if(review!=null) review.dismiss();
        if(secret!=null) secret.getText().clear();
        secret=null;
    }

    void page(String title,String target,Runnable previous) {
        page(title,target,previous,550);
    }

    void page(String title,String target,Runnable previous,int preferredHeight) {
        clear();
        window.getWindow().setLayout(dp(Math.min(width()-24,preferredHeight>650?650:570)),
                dp(Math.min(height()-36,preferredHeight)));
        this.previous=previous;
        heading.setText(title);
        subtitle.setText(target);
        body.removeAllViews();
        scroll.scrollTo(0,0);
        footer.setVisibility(View.GONE);
        error.setVisibility(View.GONE);
        primary.setOnClickListener(null);
        back.setText(previous==null?Lang.s(R.string.close):Lang.s(R.string.back));
    }

    void submit(String label,Runnable task) {
        footer.setVisibility(View.VISIBLE);
        pad(footer,0,4);
        primary.setText(label);
        primary.setOnClickListener(v -> {
            try { task.run(); }
            catch(IllegalArgumentException ex) { invalid(ex.getMessage()); }
        });
    }
    void invalid(String message) { error.setText(message); error.setVisibility(View.VISIBLE); }
    void info(String text) {
        TextView message=small(text);
        message.setLineSpacing(dp(2),1);
        body.addView(message);
        gap(body,10);
    }
    void section(String text) {
        gap(body,6); body.addView(title(text)); gap(body,8);
    }

    <T> void load(Callable<T> getter,Consumer<T> render,Runnable retry) {
        int token=page;
        body.addView(pad(small(Lang.s(R.string.loading_data_from_proxmox)),0,12));
        read=host.task(host.detail,getter,result->{
            if(!window.isShowing() || token!=page) return;
            read=null;
            body.removeAllViews();
            render.accept(result);
        },failure->{
            if(!window.isShowing() || token!=page) return;
            read=null;
            body.removeAllViews();
            info(PveClient.message(failure,false));
            submit(Lang.s(R.string.try_again),retry);
        });
    }

    void link(String label,String details,Runnable fn) {
        LinearLayout card=pad(row(),14,12), labels=col();
        labels.addView(txt(label,16,TEXT,true));
        gap(labels,4);labels.addView(small(details));
        grow(card,labels);gap(card,6);
        ImageView arrow=symbol(Art.CHEVRON,GOLD,null);
        arrow.setRotation(90);
        add(card,arrow,20,20,0);
        press(card,CARD,12,BORDER,fn);
        body.addView(card);gap(body,9);
    }

    Switch toggle(String label,boolean checked) {
        Switch sw=new Switch(a);
        sw.setText(label);
        sw.setTextColor(TEXT);
        sw.setTextSize(15);
        sw.setChecked(checked);
        sw.setSwitchPadding(dp(8));
        add(body,sw,FILL,AUTO,0);
        sw.setMinHeight(dp(52));
        return sw;
    }
    EditText notes(String value) {
        EditText text=name(Lang.s(R.string.notes),value);
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        text.setSingleLine(false);
        text.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        text.setGravity(Gravity.TOP|Gravity.START);
        text.getLayoutParams().height=dp(114);
        pad(text,12,10);
        text.setSelection(0);
        return text;
    }
    void backOnly() {
        TextView go=button(Lang.s(R.string.back),false,this::goBack);
        body.addView(go);
    }

    LinearLayout columns() {
        LinearLayout fields=box(width()>=435);
        body.addView(fields);
        return fields;
    }

    EditText field(LinearLayout parent,String label,String value,int type) {
        LinearLayout group=col();
        group.addView(txt(label,14,TEXT,true));
        gap(group,6);
        EditText box=new EditText(a);
        box.setContentDescription(label);
        box.setInputType(type);
        box.setSingleLine(true);
        box.setSaveEnabled(false);
        box.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        box.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        box.setTextColor(TEXT); box.setHintTextColor(MUTED);
        box.setTextSize(16);
        box.setBackground(round(CARD,11,BORDER));
        box.setText(value);
        box.setSelection(value.length());
        add(group,pad(box,12,0),FILL,48,0);
        gap(group,12);
        addGroup(parent,group);
        return box;
    }
    private void addGroup(LinearLayout parent,LinearLayout group) {
        if(parent.getOrientation()==LinearLayout.HORIZONTAL) {
            if(parent.getChildCount()>0) gap(parent,10);
            grow(parent,group);
        } else parent.addView(group);
    }
    EditText numeric(LinearLayout parent,String label,String value) {
        return field(parent,label,value,InputType.TYPE_CLASS_NUMBER);
    }
    EditText name(String label,String value) {
        return field(body,label,value,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    }
    void password() {
        secret=field(body,Lang.s(R.string.root_password_for_the_new_ct),"",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secret.setHint(Lang.s(R.string.at_least_8_characters));
    }
    static String value(EditText v) { return v.getText().toString().trim(); }

    Spinner choose(String label,List<String> items,int selected) {
        return choose(body,label,items,selected);
    }
    Spinner choose(LinearLayout parent,String label,List<String> items,int selected) {
        LinearLayout group=col();
        group.addView(txt(label,14,TEXT,true));
        gap(group,6);
        Spinner selector=new Spinner(a,Spinner.MODE_DROPDOWN);
        selector.setContentDescription(label);
        selector.setPopupBackgroundDrawable(round(CARD,12,BORDER));
        selector.setBackground(round(CARD,11,BORDER));
        selector.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_item,items) {
            @Override public View getView(int i,View unused,ViewGroup parent) {
                LinearLayout item=pad(row(),12,0);
                TextView text=single(txt(getItem(i),15,TEXT,false));
                text.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                grow(item,text);
                item.addView(txt("  ▾",18,GOLD,true));
                return item;
            }
            @Override public View getDropDownView(int i,View unused,ViewGroup parent) {
                TextView option=pad(txt(getItem(i),15,TEXT,false),14,12);
                option.setMinHeight(dp(48)); option.setGravity(Gravity.CENTER_VERTICAL);
                return option;
            }
        });
        selector.setSelection(Math.max(0,selected));
        add(group,selector,FILL,48,0);
        gap(group,12);
        addGroup(parent,group);
        return selector;
    }
    Spinner storage(LinearLayout parent,PveOps.Inventory options) {
        List<String> labels=new ArrayList<>();
        for(String store:options.stores) {
            long available=options.free.get(store);
            labels.add(store+(available<0?"":Lang.s(R.string.free_2)+Fmt.bytes(available)));
        }
        return choose(parent,Lang.s(R.string.target_storage),labels,0);
    }

    void confirm(Plan plan,PveOps.Guest guest) {
        if(running || (review!=null && review.isShowing())) return;
        if(secret!=null && (secret.length()<8 || secret.getText().toString().trim().isEmpty())) {
            secret.requestFocus();
            invalid(Lang.s(R.string.enter_a_root_password_of_at)); return;
        }
        error.setVisibility(View.GONE);
        InputMethodManager keyboard=(InputMethodManager)a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if(keyboard!=null) keyboard.hideSoftInputFromWindow(body.getWindowToken(),0);
        LinearLayout box=pad(col(),20,20);
        box.setBackground(round(PANEL,18,BORDER));
        TextView label=title(plan.risk?Lang.s(R.string.caution_high_risk_action):Lang.s(R.string.confirm_action));
        label.setTextColor(plan.risk?RED:GOLD); box.addView(label);
        gap(box,10);
        box.addView(txt(plan.title,22,TEXT,true));
        gap(box,6);
        box.addView(txt(plan.target(),15,BLUE,true));
        gap(box,12);
        TextView summary=pad(txt(plan.summary,15,TEXT,false),14,14);
        summary.setLineSpacing(dp(2),1);
        summary.setBackground(round(CARD,12,BORDER));
        box.addView(summary);
        gap(box,16);
        LinearLayout actions=row();
        TextView yes=button(plan.title,true,()->{});
        yes.setOnClickListener(v -> {
            if(v.isEnabled() && !running && review!=null && review.isShowing()
                    && v.getRootView()==review.getWindow().getDecorView())
                execute(plan,guest);
        });
        if(plan.risk) {
            yes.setBackground(round(RED,12,0));
            CheckBox ack=new CheckBox(a);
            ack.setText(Lang.s(R.string.i_understand_the_risk_and_want));
            ack.setTextColor(TEXT);
            ack.setMinHeight(dp(48));
            yes.setEnabled(false); yes.setAlpha(.45f);
            if(plan.removing()) {
                GuestPlan deletion=(GuestPlan)plan;
                EditText id=numeric(box,Lang.s(deletion.vm?R.string.delete_vm_id:R.string.delete_ct_id),"");
                EditText name=field(box,Lang.s(deletion.vm?R.string.delete_vm_name:R.string.delete_ct_name),"",
                        InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                Runnable validate=()->enable(yes,ack.isChecked()&&deletion.confirms(id.getText().toString(),name.getText().toString()));
                android.text.TextWatcher watcher=new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence t,int i,int count,int after) {}
                    public void onTextChanged(CharSequence t,int i,int before,int count) { validate.run(); }
                    public void afterTextChanged(android.text.Editable t) {}
                };
                id.addTextChangedListener(watcher);
                name.addTextChangedListener(watcher);
                ack.setOnCheckedChangeListener((v,on)->validate.run());
            } else ack.setOnCheckedChangeListener((v,on)->enable(yes,on));
            box.addView(ack);
            gap(box,10);
        }
        add(actions,button(Lang.s(R.string.cancel),false,()->review.dismiss()),0,AUTO,.36f);
        gap(actions,8);add(actions,yes,0,AUTO,.64f);
        box.addView(actions);
        ScrollView viewport=new ScrollView(a);
        viewport.addView(box);
        review=dialog(viewport,plan.removing()?510:465,AUTO,false);
        review.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        review.setCanceledOnTouchOutside(!plan.removing());
    }

    private void enable(TextView v,boolean enabled) {
        v.setEnabled(enabled); v.setAlpha(enabled?1:.45f);
    }

    private void execute(Plan plan,PveOps.Guest guest) {
        if(board.working) return;
        running=true;
        board.working=true;
        String password=secret==null?null:secret.getText().toString();
        page(plan.title,plan.target(),null,340);
        LinearLayout strip=row();
        add(strip,new ProgressBar(a),32,32,0);gap(strip,12);
        TextView progress=txt(Lang.s(R.string.checking_current_state),16,TEXT,true);
        grow(strip,progress);body.addView(strip);
        gap(body,14);
        info(Lang.s(R.string.closing_this_window_does_not_cancel));
        board.operation(Lang.s(R.string.in_progress)+plan.title+"  ·  "+plan.target(),BLUE);
        host.task(host.commands,()->{
            ops.execute(plan,guest,password,text->host.main.post(()->{
                if(window.isShowing() && running) progress.setText(text);
            }));
            return true;
        }, ok->finish(plan,guest,null), failure->finish(plan,guest,failure));
    }

    private void finish(Plan plan,PveOps.Guest guest,Exception e) {
        running=false;
        board.working=false;
        if(board.closed) return;
        String title=e==null?Lang.s(R.string.complete):Lang.s(R.string.check_result);
        String message;
        if(e!=null) {
            message=PveClient.message(e,false);
            if(!(e instanceof PveClient.HttpError) && !(e instanceof IllegalArgumentException))
                message+=Lang.s(R.string.check_the_state_in_pve_before);
        } else if(plan instanceof NodePlan) {
            message=Lang.s(R.string.node_settings_saved);
        } else if(plan.removing()) {
            if(guest!=null) board.forget(guest.item);
            message=Lang.s(R.string.proxmox_confirmed_deletion_of_the_guest);
        } else if(((GuestPlan)plan).create) {
            message=!((GuestPlan)plan).vm?Lang.s(R.string.container_created_you_can_start_it):
                    plan.params.containsKey("ide2")?Lang.s(R.string.vm_created_start_it_and_use):
                    Lang.s(R.string.vm_created_with_an_empty_disk);
            if(host.prefs.getBoolean("hide",false)) message+=Lang.s(R.string.to_see_its_tile_turn_off);
        } else if(plan.path.endsWith("/config")) {
            message=Lang.s(R.string.proxmox_accepted_the_configuration_pending_changes);
        } else if(((GuestPlan)plan).vm && plan.path.endsWith("/resize")) {
            message=Lang.s(R.string.disk_expanded_check_the_partition_and);
        } else message=Lang.s(R.string.proxmox_confirmed_task_completion);
        board.operation(window.isShowing()?null:title+"  ·  "+plan.title+"  ·  "+plan.target()+"\n"+message,e==null?MINT:RED);
        if(window.isShowing()) {
            page(plan.title,plan.target(),null,380);
            body.addView(txt(title,21,e==null?MINT:RED,true));gap(body,12);
            body.addView(txt(message,15,TEXT,false));
            if(plan instanceof NodePlan) submit(Lang.s(R.string.node_settings),()->board.manageNode(((NodePlan)plan).node));
            else if(guest!=null && !plan.removing() && !plan.params.containsKey("name") && !plan.params.containsKey("hostname"))
                submit(Lang.s(R.string.refresh_guest),()->board.manage(guest.item));
            else { gap(body,18); body.addView(button(Lang.s(R.string.close),true,this::dismiss)); }
        }
        host.refresh();
    }
}
