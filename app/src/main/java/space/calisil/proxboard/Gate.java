package space.calisil.proxboard;

import android.os.CancellationSignal;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.security.SecureRandom;
import javax.crypto.Mac;
import static space.calisil.proxboard.Lang.s;

final class Gate extends Ui {
    private final MainActivity host;
    private final EditText digits;
    private final TextView message;
    private CancellationSignal listening;
    Gate(MainActivity host) {
        super(host);
        this.host=host;
        ScrollView root=new ScrollView(a);
        root.setFillViewport(true);
        LinearLayout wrap=pad(col(),18,24);
        wrap.setGravity(Gravity.CENTER);
        root.addView(wrap);
        LinearLayout card=pad(col(),22,22);
        card.setBackground(round(PANEL,18,BORDER));
        card.setFocusableInTouchMode(true);
        add(wrap,card,Math.min(width()-40,390),AUTO,0);
        card.addView(brand(32));
        gap(card,24);
        card.addView(txt(s(host.kiosk?R.string.exit_kiosk:R.string.unlock_board),23,TEXT,true));
        gap(card,8);
        card.addView(small(s(R.string.local_pin_hint)));
        gap(card,14);
        digits=pad(new EditText(a),12,8);
        digits.setTextColor(TEXT); digits.setHintTextColor(MUTED);
        digits.setBackground(round(BG,10,BORDER));
        digits.setMinHeight(dp(52)); digits.setHint(s(R.string.enter_pin));
        digits.setSingleLine(true);
        secret(digits);
        digits.setOnEditorActionListener((v,id,e)->{
            if(id!=EditorInfo.IME_ACTION_DONE) return false;
            submit(); return true;
        });
        card.addView(digits);
        message=pad(txt("",14,RED,false),0,9);
        card.addView(message);
        card.addView(button(s(R.string.unlock),true,this::submit));
        if(host.vault.biometric() && Biometrics.ready(a)) {
            gap(card,9);
            card.addView(button(s(R.string.use_biometrics),false,this::bio));
        }
        if(host.kiosk) {
            gap(card,10);
            card.addView(button(s(R.string.return_kiosk),false,host::resumeKiosk));
        }
        card.requestFocus();
        host.content(root,false);
        if(host.vault.waitSeconds()>0) error();
    }

    static void secret(EditText field) {
        field.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_DONE);
    }
    static String rejected(Vault v) {
        int delay=v.waitSeconds();
        return delay>0?s(R.string.pin_wait)+delay+" s":s(R.string.pin_wrong);
    }
    private void error() { message.setText(rejected(host.vault)); }
    void close() {
        cancel();
        digits.getText().clear();
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(digits.getWindowToken(),0);
    }
    void cancel() {
        CancellationSignal signal=listening;
        listening=null;
        if(signal!=null) signal.cancel();
    }
    private void submit() {
        cancel();
        String value=digits.getText().toString();
        digits.getText().clear();
        if(value.isEmpty()) return;
        try {
            if(host.vault.verify(value)) host.unlocked(this);
            else error();
        } catch(Exception e) { message.setText(s(R.string.key_error)); }
    }
    private void bio() {
        cancel();
        CancellationSignal attempt=new CancellationSignal();
        listening=attempt;
        message.setText(s(R.string.touch_sensor));
        try {
            Mac mac=host.vault.biometricMac();
            Biometrics.start(a,mac,attempt,approved->{
                if(listening!=attempt || attempt.isCanceled()) return;
                cancel();
                try {
                    byte[] challenge=new byte[32];
                    new SecureRandom().nextBytes(challenge);
                    if(approved!=null && approved==mac && approved.doFinal(challenge).length==32) {
                        host.vault.success();
                        host.unlocked(this);
                        return;
                    }
                } catch(RuntimeException ignored) {}
                message.setText(s(R.string.bio_error));
            });
        } catch(Exception ex) {
            cancel();
            message.setText(s(R.string.bio_error));
        }
    }
}
