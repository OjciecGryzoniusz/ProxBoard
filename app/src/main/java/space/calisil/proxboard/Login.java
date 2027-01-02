package space.calisil.proxboard;

import android.app.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import org.json.*;

final class Login extends Ui {
    private final MainActivity host;
    private PveClient api;
    private String address;
    private LinearLayout form;
    private TextView error, submit, updateButton;
    private boolean waiting;
    private int generation;
    private Dialog pinDialog;

    Login(MainActivity activity, String message) {
        super(activity);
        host=activity;
        address=host.prefs.getString("last","");
        server();
        if (message!=null) error.setText(message);
    }

    void close() {
        generation++;
        if (pinDialog != null) pinDialog.dismiss();
        if (api != null) api.close();
    }

    boolean back() {
        if (api == null && !waiting) return false;
        server();
        return true;
    }

    void layout() {
        if (form.getParent() != null) ((ViewGroup)form.getParent()).removeView(form);
        boolean wide = width() >= 760 && width() > height();
        LinearLayout root = box(wide);
        root.setBackgroundColor(BG);
        if (wide) {
            LinearLayout art = pad(col(),32,32);
            art.setBackgroundColor(RAIL);
            art.addView(brand(38));
            gap(art,24);
            grow(art,new Art.Rack(a));
            gap(art,24);
            art.addView(title(Lang.s(R.string.proxmox_ve_monitor)));
            add(root,art,0,FILL,0.46f);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        LinearLayout wrap = pad(col(),22,24);
        wrap.setGravity(Gravity.CENTER);
        if (!wide) {
            wrap.addView(brand(36));
            gap(wrap,30);
        }
        add(wrap,form,Math.min(410, (wide ? Math.round(width()*0.54f) : width()) - 52),AUTO,0);
        scroll.addView(wrap);
        if (wide) add(root,scroll,0,FILL,0.54f); else grow(root,scroll);
        host.content(root,false);
    }

    private void start(String label, String header, String hint) {
        updateButton=null;
        form=col();
        TextView tag=title(label);
        tag.setTextColor(GOLD);
        form.addView(tag);
        gap(form,10);
        form.addView(txt(header,30,TEXT,true));
        gap(form,10);
        TextView subtitle=txt(hint,15,MUTED,false);
        subtitle.setLineSpacing(dp(2),1);
        form.addView(subtitle);
        gap(form,24);
    }

    private void end(String label, Runnable action) {
        error=txt("",14,RED,false);
        gap(form,10);
        form.addView(error);
        gap(form,10);
        submit=button(label,true,action);
        add(form,submit,FILL,52,0);
        layout();
    }

    private EditText field(String label,String hint,int type) {
        form.addView(txt(label,14,TEXT,true));
        gap(form,7);
        EditText v=new EditText(a);
        v.setHint(hint);
        v.setHintTextColor(0xff889bb2);
        v.setSingleLine(true);
        v.setTextColor(TEXT);
        v.setTextSize(16);
        v.setInputType(type);
        v.setSaveEnabled(false);
        v.setBackground(round(CARD,11,BORDER));
        pad(v,15,0);
        v.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        v.setOnEditorActionListener((view,id,e) -> {
            if (id!=EditorInfo.IME_ACTION_DONE) return false;
            if (!waiting) submit.performClick();
            return true;
        });
        add(form,v,FILL,52,0);
        return v;
    }

    private void server() {
        close();
        waiting=false;
        api=null;
        start(Lang.s(R.string.connection), Lang.s(R.string.connect_to_proxmox), Lang.s(R.string.enter_the_address_you_use_to));
        EditText url=field(Lang.s(R.string.server_address),Lang.s(R.string.domain_or_ip_8006),InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        url.setText(address);
        url.setSelection(address.length());
        gap(form,10);
        form.addView(small(Lang.s(R.string.the_default_port_is_8006_for)));
        end(Lang.s(R.string.connect), () -> {
            try {
                address=Address.normalize(url.getText().toString());
                url.setText(address);
                connect(host.prefs.getString("pin:"+address,null));
            } catch (IllegalArgumentException ex) { error.setText(ex.getMessage()); }
        });
        TextView forget=button(Lang.s(R.string.forget_certificate_fingerprint),false, () -> {
            try {
                String origin=Address.normalize(url.getText().toString());
                pinDialog=new AlertDialog.Builder(a).setTitle(Lang.s(R.string.forget_fingerprint))
                    .setMessage(origin+Lang.s(R.string.verify_the_server_certificate_again_the))
                    .setNegativeButton(Lang.s(R.string.cancel),null)
                    .setPositiveButton(Lang.s(R.string.remove),(d,i) -> {
                        host.prefs.edit().remove("pin:"+origin).apply();
                        server();
                    }).show();
            } catch (IllegalArgumentException ex) { error.setText(ex.getMessage()); }
        });
        gap(form,10);
        updateButton=button("",false,host.updates::open);
        updateLabels();
        form.addView(updateButton);
        gap(form,10);
        form.addView(button(Lang.english()?"Language  ·  Polski":"Język  ·  English",false,()->{
            if(waiting) return;
            address=url.getText().toString();
            String code=Lang.english()?"pl":"en";
            host.prefs.edit().putString("language",code).apply();
            host.configureLanguage(code);
            server();
        }));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(FILL,AUTO);
        lp.topMargin=dp(10);
        form.addView(forget,lp);
        Runnable showPin=() -> {
            boolean known=false;
            try { known=host.prefs.contains("pin:"+Address.normalize(url.getText().toString())); }
            catch (IllegalArgumentException ignored) {}
            forget.setVisibility(known?View.VISIBLE:View.GONE);
        };
        showPin.run();
        url.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) { showPin.run(); }
        });
    }

    void updateLabels() {
        if (updateButton!=null) host.updates.decorate(updateButton);
    }

    private void connect(String pin) {
        PveClient client=new PveClient(address,pin);
        run(client::realms, realms -> {
            if (realms.length()==0) { error.setText(Lang.s(R.string.the_server_did_not_return_any)); return; }
            api=client;
            if (pin!=null) host.prefs.edit().putString("pin:"+address,pin).apply();
            host.prefs.edit().putString("last",address).apply();
            credentials(realms);
        });
    }

    private void credentials(JSONArray realms) {
        List<String> names=new ArrayList<>(), labels=new ArrayList<>();
        int selected=0;
        boolean hasDefault=false;
        for(int i=0;i<realms.length();i++) {
            JSONObject item=realms.optJSONObject(i);
            if (item==null || "openid".equals(item.optString("type"))) continue;
            String name=item.optString("realm");
            if (name.isEmpty()) continue;
            if (item.optInt("default")==1 || item.optBoolean("default")) {
                selected=names.size(); hasDefault=true;
            } else if (name.equals("pam") && !hasDefault) selected=names.size();
            names.add(name);
            labels.add(name.equals("pam")?"Linux PAM  ·  pam":name.equals("pve")?"Proxmox VE  ·  pve":name);
        }
        if (names.isEmpty()) { server(); error.setText(Lang.s(R.string.no_realms_support_username_and_password)); return; }
        start("PROXMOX VE", Lang.s(R.string.sign_in), address);
        EditText login=field(Lang.s(R.string.username),Lang.s(R.string.username_or_username_realm),InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        login.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        gap(form,14);
        EditText password=field(Lang.s(R.string.password),Lang.s(R.string.enter_password),InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        login.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        gap(form,14);
        form.addView(txt(Lang.s(R.string.login_realm),14,TEXT,true));
        gap(form,7);
        Spinner spinner=new Spinner(a,Spinner.MODE_DROPDOWN);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected);
        LinearLayout box=row();
        box.setBackground(round(CARD,11,BORDER));
        add(box,spinner,FILL,52,0);
        form.addView(pad(box,6,0));
        end(Lang.s(R.string.sign_in),() -> {
            String secret=password.getText().toString();
            if (secret.isEmpty()) { error.setText(Lang.s(R.string.enter_your_password)); return; }
            try {
                String user=Address.account(login.getText().toString(),names.get(spinner.getSelectedItemPosition()));
                password.getText().clear();
                PveClient client=api;
                run(() -> client.login(user,secret), ok -> {
                    if (ok) host.authenticated(client); else otp();
                });
            } catch (IllegalArgumentException ex) { error.setText(ex.getMessage()); }
        });
        gap(form,10);
        form.addView(button(Lang.s(R.string.change_server),false,this::server));
    }

    private void otp() {
        start(Lang.s(R.string.verification), Lang.s(R.string.one_time_code), Lang.s(R.string.enter_the_totp_code_from_your));
        EditText code=field(Lang.s(R.string.totp_code),"000000",InputType.TYPE_CLASS_NUMBER);
        end(Lang.s(R.string.confirm),() -> {
            String value=code.getText().toString();
            code.getText().clear();
            PveClient client=api;
            run(() -> client.secondFactor(value), ok -> {
                if (ok) host.authenticated(client); else error.setText(Lang.s(R.string.the_server_requires_another_2fa_method));
            });
        });
        gap(form,10);
        form.addView(button(Lang.s(R.string.cancel),false,this::server));
    }

    private void confirm(String fingerprint) {
        StringBuilder print=new StringBuilder();
        for (int i=0;i<fingerprint.length();i+=24) {
            print.append(fingerprint,i,Math.min(i+23,fingerprint.length())).append('\n');
        }
        pinDialog=new AlertDialog.Builder(a).setTitle(Lang.s(R.string.verify_certificate))
            .setMessage(address+Lang.s(R.string.android_could_not_verify_the_server)
                    +print+Lang.s(R.string.only_accept_if_both_fingerprints_match))
            .setNegativeButton(Lang.s(R.string.cancel),null)
            .setPositiveButton(Lang.s(R.string.fingerprints_match),(d,i) -> connect(fingerprint)).show();
    }

    private void busy(boolean busy) {
        waiting=busy;
        for(int i=0;i<form.getChildCount();i++) form.getChildAt(i).setEnabled(!busy);
        submit.setAlpha(busy?0.65f:1f);
        error.setTextColor(busy?MUTED:RED);
        error.setText(busy?Lang.s(R.string.connecting):"");
    }

    private <T> void run(Callable<T> action,Consumer<T> success) {
        if(waiting) return;
        ((InputMethodManager)a.getSystemService(Activity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(form.getWindowToken(),0);
        busy(true);
        int start=++generation;
        host.task(host.io,action, data -> {
            if (start!=generation) return;
            busy(false);
            success.accept(data);
        }, ex -> {
            if (start!=generation) return;
            busy(false);
            if (ex instanceof Tls.Untrusted) confirm(((Tls.Untrusted)ex).fingerprint);
            else error.setText(PveClient.message(ex,true));
        });
    }
}
