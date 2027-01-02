package space.calisil.proxboard;

import android.view.*;
import android.widget.*;
import static space.calisil.proxboard.Lang.s;

/** Draft for the Protection tab. Validate all other tabs before committing these changes. */
final class Protection extends Ui {
    final LinearLayout page=col();
    final Switch enabled,biometric,remember,kiosk,pinScreen;
    final EditText oldPin,newPin,repeat;
    private final MainActivity host;
    private final Vault vault;
    private final TextView message;
    private final AppSettings p;
    Protection(AppSettings panel) {
        super(panel.host);
        host=panel.host;
        p=panel;
        vault=host.vault;
        boolean active=vault.enabled();
        message=txt("",14,RED,true);
        page.addView(message);
        enabled=p.toggle(page,s(R.string.enable_pin),active);
        page.addView(small(s(R.string.lock_hint)));
        LinearLayout fields=col();
        oldPin=pin(page,s(R.string.current_pin));
        oldPin.setVisibility(active?View.VISIBLE:View.GONE);
        if(active) {
            page.addView(small(s(R.string.current_pin_hint)));
        }
        page.addView(fields);
        newPin=pin(fields,s(active?R.string.change_pin:R.string.new_pin));
        repeat=pin(fields,s(R.string.repeat_pin));
        boolean available=Biometrics.ready(host);
        biometric=p.toggle(fields,s(R.string.use_biometrics),vault.biometric());
        if(!available) {
            biometric.setEnabled(vault.biometric());
            fields.addView(small(s(R.string.no_sensor)));
        }
        remember=p.toggle(fields,s(R.string.remember_session),vault.remember());
        fields.addView(small(s(R.string.remember_hint)));
        gap(fields,13);line(fields);gap(fields,10);
        fields.addView(title(s(R.string.kiosk_title)));
        kiosk=p.toggle(fields,s(R.string.enter_kiosk),false);
        fields.addView(small(s(R.string.kiosk_hint)));
        LinearLayout system=col();
        fields.addView(system);
        pinScreen=p.toggle(system,s(R.string.pin_screen),false);
        system.addView(small(s(R.string.pin_screen_hint)));
        system.setVisibility(View.GONE);
        kiosk.setOnCheckedChangeListener((v,checked)->system.setVisibility(checked?View.VISIBLE:View.GONE));
        Runnable refresh=()->{
            fields.setVisibility(enabled.isChecked()?View.VISIBLE:View.GONE);
            message.setVisibility(!enabled.isChecked() && active?View.VISIBLE:View.GONE);
            message.setText(s(R.string.remove_pin_hint));
        };
        enabled.setOnCheckedChangeListener((v,checked)->refresh.run());
        refresh.run();
    }
    private EditText pin(LinearLayout parent,String name) {
        gap(parent,9);
        EditText field=p.input(name,12);
        field.setContentDescription(name);
        Gate.secret(field);
        parent.addView(field);
        return field;
    }
    boolean startKiosk() { return enabled.isChecked() && kiosk.isChecked(); }
    boolean apply() {
        boolean active=vault.enabled(), on=enabled.isChecked();
        if(!active && !on) return true;
        String next=newPin.getText().toString();
        if(on && (!active || !next.isEmpty() || repeat.length()>0)) {
            if(!AccessRules.valid(next)) return problem(newPin,s(R.string.pin_digits));
            if(!next.contentEquals(repeat.getText())) return problem(repeat,s(R.string.pin_mismatch));
        }
        boolean change=active!=on || !next.isEmpty() || remember.isChecked()!=vault.remember()
                || biometric.isChecked()!=vault.biometric();
        if(!change) return true;
        try {
            if(active) {
                String digits=oldPin.getText().toString();
                oldPin.getText().clear();
                if(digits.isEmpty()) return problem(oldPin,s(R.string.current_pin));
                if(!vault.verify(digits)) return problem(oldPin,Gate.rejected(vault));
            }
            if(on) vault.configure(next,biometric.isChecked(),remember.isChecked(),p.board.client);
            else vault.disable();
            host.protect();
            return true;
        } catch(Exception e) {
            return problem(active?oldPin:newPin,s(R.string.key_error));
        }
    }
    void erase() {
        oldPin.getText().clear();
        newPin.getText().clear();
        repeat.getText().clear();
    }
    private boolean problem(EditText field,String error) {
        message.setVisibility(View.VISIBLE);
        message.setText(error);
        field.setError(error);
        field.post(field::requestFocus);
        return false;
    }
}
