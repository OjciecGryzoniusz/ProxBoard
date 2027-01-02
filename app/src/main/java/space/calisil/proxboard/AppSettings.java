package space.calisil.proxboard;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.Locale;
import static space.calisil.proxboard.Lang.s;

/** One settings window. Changing tabs does not apply or discard edits. */
final class AppSettings extends PanelDialog {
    final Board board;
    private final AlertOptions alerts;
    private final Protection security;
    private final TileStore store;
    private final Deck.Layout layout;
    private final SharedPreferences prefs;
    private final LinearLayout general=col();
    private final Choices tabs, interval;
    private final int[] seconds={5,10,20,30,60};
    private final Switch hide,full,awake,icons;
    private String language=Lang.english()?"en":"pl";

    AppSettings(MainActivity host,Board board,String scope) {
        super(host,s(R.string.settings),scope);
        this.board=board;
        store=board.store;
        layout=store.deck.layout;
        prefs=host.prefs;

        LinearLayout navigation=col();
        frame.addView(navigation,frame.indexOfChild(scroll));
        tabs=new Choices(navigation,0,width()>=570?4:2,s(R.string.tab_general),s(R.string.personalize),
                s(R.string.tab_protection),s(R.string.tab_alerts));
        security=new Protection(this);
        alerts=new AlertOptions(this,board.monitor.book);
        gap(navigation,4);

        gap(general,12);
        general.addView(title(s(R.string.app_language)));
        gap(general,8);
        general.addView(new Languages(host).selector(code->language=code));
        gap(general,16);
        general.addView(title(s(R.string.refresh_interval)));
        gap(general,8);
        int selected=1;
        String[] times=new String[seconds.length];
        for(int i=0;i<seconds.length;i++) {
            times[i]=seconds[i]+" s";
            if(seconds[i]==prefs.getInt("seconds",10)) selected=i;
        }
        interval=new Choices(general,selected,seconds.length,times);
        gap(general,10);
        hide=toggle(general,s(R.string.hide_stopped_vms_and_cts),prefs.getBoolean("hide",false));
        full=toggle(general,s(R.string.full_screen),prefs.getBoolean("full",true));
        awake=toggle(general,s(R.string.keep_screen_on),prefs.getBoolean("awake",true));
        icons=toggle(general,s(R.string.download_project_icons),prefs.getBoolean("icons",true));
        general.addView(small(s(R.string.icons_from_selfh_st_icons_cc)));
    }

    Dialog open() {
        section(s(R.string.tile_size));
        Choices size=new Choices(layout.size,3,s(R.string.compact_tiles),s(R.string.normal_tiles),s(R.string.large_tiles));
        gap(body,8);
        body.addView(small(s(R.string.scope_hint)));
        section(s(R.string.tile_metrics));
        int[] bits={Deck.CPU,Deck.CHART,Deck.RAM,Deck.DISK,Deck.UPTIME};
        String[] names={"CPU",s(R.string.cpu_chart),s(R.string.memory),s(R.string.disk),s(R.string.uptime)};
        Switch[] fields=new Switch[bits.length];
        for(int i=0;i<bits.length;i++) fields[i]=toggle(names[i],layout.has(bits[i]));
        fields[1].setEnabled(fields[0].isChecked());
        fields[1].setAlpha(fields[0].isChecked()?1f:.4f);
        fields[0].setOnCheckedChangeListener((v,on)->{fields[1].setEnabled(on);fields[1].setAlpha(on?1f:.4f);});
        gap(body,8);
        body.addView(small(s(R.string.edit_tile_hint)));
        gap(body,14);
        line(body);
        section(s(R.string.app_theme));
        Switch black=toggle(s(R.string.black_theme),prefs.getBoolean("black",false));
        boolean supports=Build.VERSION.SDK_INT>=31;
        Switch system=supports?toggle(s(R.string.system_color),prefs.getBoolean("dynamic",false)):null;
        section(s(R.string.accent_color));
        LinearLayout colors=row();
        body.addView(colors);
        int[] palette={DEFAULT_ACCENT,0xffffa37e,0xffff90b3,0xffc6a5ff,BLUE,0xff60d6eb,MINT};
        String[] descriptions={s(R.string.gold_color),s(R.string.orange_color),s(R.string.pink_color),
                s(R.string.purple_color),s(R.string.blue_color),s(R.string.cyan_color),s(R.string.mint_color)};
        gap(body,8);
        LinearLayout custom=row();
        EditText hex=input("#RRGGBB",7);
        hex.setContentDescription(s(R.string.accent_color));
        hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        grow(custom,hex);
        gap(custom,10);
        TextView preview=pad(txt("",15,BG,true),12,0);
        preview.setGravity(Gravity.CENTER);
        add(custom,preview,60,46,0);
        body.addView(custom);
        hex.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int a,int b,int c) {}
            public void onTextChanged(CharSequence t,int a,int b,int c) {}
            public void afterTextChanged(android.text.Editable t) {
                int color=parse(t.toString());
                preview.setBackground(round(color==0?BG:readable(color),11,BORDER));
                preview.setText(color==0?"":"Aa");
                for(int i=0;i<colors.getChildCount();i++) {
                    TextView swatch=(TextView)colors.getChildAt(i);
                    swatch.setSelected(color==palette[i]);
                    swatch.setText(color==palette[i]?"✓":"");
                }
            }
        });
        for(int i=0;i<palette.length;i++) {
            int value=palette[i];
            TextView mark=txt("",19,BG,true);
            mark.setContentDescription(descriptions[i]);
            mark.setGravity(Gravity.CENTER);
            mark.setBackground(new android.graphics.drawable.InsetDrawable(round(value,30,0),dp(3)));
            mark.setFocusable(true);
            mark.setOnClickListener(v->hex.setText(hex(value)));
            add(colors,mark,0,45,1);
        }
        hex.setText(hex(prefs.getInt("accent",DEFAULT_ACCENT)));
        if(system!=null) {
            system.setOnCheckedChangeListener((v,on)->accentInputs(on,colors,custom));
            accentInputs(system.isChecked(),colors,custom);
        }
        gap(body,6);
        body.addView(small(s(R.string.color_hint)));
        Runnable defaults=()->{
            size.select(1);
            for(int i=0;i<bits.length;i++) fields[i].setChecked((Deck.DEFAULT_FIELDS & bits[i])!=0);
            black.setChecked(false);
            if(system!=null) system.setChecked(false);
            hex.setText(hex(DEFAULT_ACCENT));
        };
        TextView secondary=button(s(R.string.cancel),false,()->{
            if(tabs.index!=1) window.dismiss();
            else defaults.run();
        });
        grow(actions,secondary);
        tabs.changed=index->{
            if(frame.getWindowToken()!=null)
                a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(frame.getWindowToken(),0);
            frame.requestFocus();
            scroll.removeAllViews();
            scroll.addView(index==0?general:index==1?body:index==2?security.page:alerts.page);
            scroll.scrollTo(0,0);
            if(window!=null) secureTab(index);
            secondary.setText(s(index!=1?R.string.cancel:R.string.panel_defaults));
        };
        tabs.select(0);
        action(s(R.string.save),true,()->{
            boolean languageChanged=Lang.english()!=language.equals("en");
            if((languageChanged || security.startKiosk()) && board.working) {
                Toast.makeText(a,s(R.string.wait_for_the_previous_task_to),Toast.LENGTH_LONG).show();
                return;
            }
            boolean dynamic=system!=null && system.isChecked();
            int color=parse(hex.getText().toString());
            if(!dynamic && color==0) {
                if(tabs.index!=1) tabs.select(1);
                hex.setError(s(R.string.color_error));
                hex.requestFocus();
                return;
            }
            Watch.Rules rules=alerts.draft();
            if(rules==null) { tabs.select(3); return; }
            if(!security.apply()) { tabs.select(2); return; }
            layout.size=size.index;
            layout.fields=0;
            for(int i=0;i<bits.length;i++) if(fields[i].isChecked()) layout.fields|=bits[i];
            store.save();
            int rate=seconds[interval.index];
            boolean refresh=languageChanged || rate!=prefs.getInt("seconds",10);
            prefs.edit().putInt("seconds",rate).putString("language",language)
                    .putBoolean("hide",hide.isChecked()).putBoolean("full",full.isChecked())
                    .putBoolean("awake",awake.isChecked()).putBoolean("icons",icons.isChecked())
                    .putBoolean("black",black.isChecked()).putBoolean("dynamic",dynamic)
                    .putInt("accent",color==0?DEFAULT_ACCENT:color).apply();
            Ui.appearance(host);
            window.dismiss();
            board.monitor.configure(rules);
            board.settingsSaved(language,refresh || rules.enabled);
            if(security.startKiosk()) host.enterKiosk(security.pinScreen.isChecked());
            board.monitor.start();
        });
        show(540);
        window.setOnDismissListener(ignored->security.erase());
        window.setOnKeyListener((dialog,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK || tabs.index==0) return false;
            if(event.getAction()==KeyEvent.ACTION_UP && !event.isCanceled()) tabs.select(0);
            return true;
        });
        return window;
    }

    private void secureTab(int tab) {
        if(tab==2 || host.vault.enabled() || security.enabled.isChecked()) window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else window.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private static void accentInputs(boolean dynamic,View... controls) {
        for(View control:controls) control.setVisibility(dynamic?View.GONE:View.VISIBLE);
    }
    private static int parse(String value) {
        return value.matches("#?[0-9a-fA-F]{6}")?Color.parseColor(value.startsWith("#")?value:"#"+value):0;
    }
    private static String hex(int color) { return String.format(Locale.ROOT,"#%06X",color & 0x00ffffff); }
}
