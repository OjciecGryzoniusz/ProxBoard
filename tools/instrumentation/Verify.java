package test.proxboard.android;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import android.util.*;

/** Instrumentation for the dedicated loopback fixture. Never included in the application. */
public class Verify extends Instrumentation {
    Activity a;
    @Override public void onCreate(Bundle b) { super.onCreate(b); opts=b;start(); }
    void report(String s) { Log.i("PbVerify",s); Bundle b=new Bundle();b.putString("result",s);sendStatus(1,b); }
    <T extends View> T find(View root,Class<T> cls,String text){
        if(("Połącz".equals(text)||"Zaloguj się".equals(text)) && cls.isInstance(root) && !root.isClickable())return null;
        if(cls.isInstance(root) && (text==null ||
                root instanceof TextView && ((TextView)root).getText().toString().contains(text) ||
                root instanceof EditText && String.valueOf(((EditText)root).getHint()).contains(text)))return cls.cast(root);
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){ T v=find(group.getChildAt(i),cls,text); if(v!=null)return v; }
        }
        return null;
    }
    <T extends View> T waitView(Class<T> cls,String text) throws Exception {
        View[] result=new View[1];
        for(int i=0;i<60;i++){
            runOnMainSync(()->result[0]=find(a.getWindow().getDecorView(),cls,text));
            if(result[0]!=null)return cls.cast(result[0]);
            Thread.sleep(400);
        }
        throw new RuntimeException("No view "+text);
    }
    void type(String hint,String value) throws Exception{
        EditText t=waitView(EditText.class,hint);
        runOnMainSync(()->t.setText(value));
    }
    void press(String label)throws Exception{
        TextView t=waitView(TextView.class,label);
        for(int i=0;i<20 && !t.isEnabled();i++) Thread.sleep(250);
        runOnMainSync(()->t.performClick());
    }

    private Object member(Object o, String key) throws Exception {
        for(Class<?> type=o.getClass();type!=null;type=type.getSuperclass()) {
            try {java.lang.reflect.Field f=type.getDeclaredField(key); f.setAccessible(true);return f.get(o);}
            catch(NoSuchFieldException ex){}
        }
        throw new RuntimeException("No field "+key);
    }
    Dialog w;
    Object board,op;
    GridView grid;
    View exact(View v,String label,boolean button){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if((!button || v.isClickable()) && (label.equals(v.getContentDescription()) || (v instanceof TextView && label.equals(((TextView)v).getText().toString()))))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View out=exact(g.getChildAt(i),label,button);if(out!=null)return out;}}
        return null;
    }
    String labels(View v){
        String out=(v instanceof TextView && !(v instanceof EditText))?((TextView)v).getText().toString()+"|":"";
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)out+=labels(g.getChildAt(i));}
        return out;
    }
    View expect(String label)throws Exception{
        View[] res={null};
        for(int i=0;i<80;i++) {
            runOnMainSync(()->{View v=w.getWindow().getDecorView();res[0]=exact(v,label,true);if(res[0]==null)res[0]=exact(v,label,false);});
            if(res[0]!=null && w.isShowing())return res[0];
            Thread.sleep(200);
        }
        throw new RuntimeException("Missing "+label+" found "+labels(w.getWindow().getDecorView()));
    }
    void click(String what)throws Exception{
        View v=expect(what);
        while(v!=null && !v.isClickable()) v=(View)v.getParent();
        if(v==null || !v.isEnabled())throw new RuntimeException("Disabled "+what);
        runOnMainSync(v::performClick);
    }
    void fill(String label,String s)throws Exception{
        View v=expect(label);
        if(!(v instanceof EditText)) { v=searchByLabel(w.getWindow().getDecorView(),label,EditText.class); }
        EditText t=(EditText)v;
        runOnMainSync(()->t.setText(s));
    }
    View searchByLabel(View v,String label,Class<?> type){
        if(label.equals(v.getContentDescription())&&type.isInstance(v))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View out=searchByLabel(g.getChildAt(i),label,type);if(out!=null)return out;}}
        return null;
    }
    void active()throws Exception{
        op=member(board,"operations");w=(Dialog)member(op,"window");
    }
    void open(int pos)throws Exception{
        runOnMainSync(()->grid.performItemClick(grid.getChildAt(pos),pos,grid.getItemIdAtPosition(pos)));
        w=(Dialog)member(member(board,"details"),"dialog");
        click(pos==0?"Zarządzaj CT":"Zarządzaj VM");
        active();expect("Procesor i pamięć");
    }
    void review(String trigger,String action,boolean risk,boolean ok)throws Exception{
        click(trigger);w=(Dialog)member(op,"review");
        if(w==null||!w.isShowing())throw new RuntimeException("No confirmation "+trigger);
        if(risk) {
            if(expect(action).isEnabled()) throw new AssertionError("Risk confirmation");

            click("Rozumiem ryzyko i chcę kontynuować");
        }
        click(action);
        active();expect(ok?"Zakończono":"Sprawdź wynik");
        report((ok?"OK ":"Expected failure ")+action);
    }
    void next()throws Exception{
        click("Odśwież gościa");active();expect("Procesor i pamięć");
    }
    void close()throws Exception{
        runOnMainSync(w::dismiss);Thread.sleep(340);
    }
    void mode(String name)throws Exception{
        report("MODE "+name);Thread.sleep(1800);
    }
    Bundle opts;
    void test()throws Exception{
        board=member(a,"board");
        grid=waitView(GridView.class,null);
        if(grid.getCount()!=8)throw new RuntimeException("reset fixture first");

        open(0);

        click("Wymuś stop");
        w=(Dialog)member(op,"review");click("Anuluj");active();
        if((Boolean)member(board,"working"))throw new AssertionError("cancel issued command");
        report("Cancel OK");
        click("Procesor i pamięć");
        fill("RAM (MiB)","6144");fill("Rdzenie CPU","3");fill("Swap (MiB)","1024");fill("Limit CPU","1,5");

        review("Sprawdź zmiany","Zapisz zasoby",false,true);next();
        click("Procesor i pamięć");
        if(!"1,5".equals(((EditText)searchByLabel(w.getWindow().getDecorView(),"Limit CPU",EditText.class)).getText().toString()))
            throw new AssertionError("Decimal CPU limit lost");
        click("Wróć");
        click("Dyski i przestrzeń");click("rootfs  ·  /  ·  fast");
        fill("Nowa pojemność (GiB)","65");click("Sprawdź zmianę");
        expect("Nowa pojemność musi być większa od obecnej. Dysku nie można zmniejszyć.");
        fill("Nowa pojemność (GiB)","155");review("Sprawdź zmianę","Powiększ dysk",true,true);next();
        click("Dyski i przestrzeń");click("+  Dodaj dysk");expect("Punkt montowania");
        fill("Punkt montowania","/mnt/pliki");review("Sprawdź dysk","Dodaj dysk",false,true);next();
        click("Dyski i przestrzeń");expect("mp1  ·  /mnt/pliki  ·  fast");click("Wróć");
        review("Restart","Restart",false,true);next();
        review("Wstrzymaj","Wstrzymaj",false,true);next();
        review("Wznów","Wznów",false,true);next();
        mode("stale");
        review("Twardy reset","Twardy reset",true,false);
        expect("Stan lub konfiguracja gościa zmieniły się. Otwórz ponownie i sprawdź wartości. Przed ponowieniem sprawdź stan w PVE.");
        mode("ha");next();
        if(exact(w.getWindow().getDecorView(),"Twardy reset",true)!=null)throw new AssertionError("HA reset");
        mode("locked");click("Odśwież");expect("Trwa inna operacja w PVE. Sprawdź blokadę gościa i odśwież widok.");
        mode("failstop");click("Spróbuj ponownie");expect("Procesor i pamięć");
        review("Twardy reset","Twardy reset",true,false);next();
        mode("normal");
        review("Twardy reset","Twardy reset",true,true);next();
        review("Wyłącz","Wyłącz",false,true);next();
        review("Start","Start",false,true);next();
        review("Wymuś stop","Wymuś stop",true,true);next();
        mode("denied");
        review("Start","Start",false,false);expect("Konto nie ma uprawnień do tej operacji w Proxmoxie.");next();
        mode("changed");click("Procesor i pamięć");fill("RAM (MiB)","7168");
        review("Sprawdź zmiany","Zapisz zasoby",false,false);expect("Konfiguracja lub stan zasobu uległy zmianie. Odśwież dane.");close();
        mode("normal");open(2);
        review("Twardy reset","Twardy reset",true,true);next();
        review("Wstrzymaj","Wstrzymaj",false,true);next();
        review("Wznów","Wznów",false,true);next();
        click("Procesor i pamięć");fill("RAM (MiB)","8192");fill("Rdzenie na gniazdo","6");
        review("Sprawdź zmiany","Zapisz zasoby",false,true);next();
        click("Dyski i przestrzeń");click("scsi0  ·  fast");fill("Nowa pojemność (GiB)","165");
        review("Sprawdź zmianę","Powiększ dysk",true,true);next();
        click("Dyski i przestrzeń");click("+  Dodaj dysk");expect("Pojemność (GiB)");
        review("Sprawdź dysk","Dodaj dysk",false,true);close();
        press("+  Utwórz");active();
        mode("empty");click("Dalej");
        expect("Brak dostępnych szablonów LXC. Pobierz szablon do magazynu CT Templates w Proxmoxie i odśwież listę.");
        mode("normal");click("Odśwież");expect("Nazwa hosta");fill("Nazwa hosta","test-lxc");
        click("Sprawdź ustawienia");expect("Wpisz hasło roota o długości co najmniej 8 znaków.");
        fill("Hasło roota w nowym CT","demo+&=test!");
        review("Sprawdź ustawienia","Utwórz CT",false,true);close();
        press("+  Utwórz");active();
        Spinner selector=(Spinner)searchByLabel(w.getWindow().getDecorView(),"Węzeł docelowy",Spinner.class);
        runOnMainSync(()->selector.setSelection(1));
        click("Maszyna VM");click("Dalej");expect("KROK 2 / 2   ·   orion");
        expect("Nazwa maszyny");fill("Nazwa maszyny","test-linux");

        review("Sprawdź ustawienia","Utwórz VM",false,true);close();
        for(int i=0;i<60 && grid.getCount()!=10;i++)Thread.sleep(350);
        if(grid.getCount()!=10)throw new AssertionError("new guests missing");
        report("ALL TESTS PASSED");
    }

    void pressExact(String what)throws Exception{
        waitView(TextView.class,what);
        View[] views={null};
        runOnMainSync(()->{
            View root=a.getWindow().getDecorView(),v=exact(root,what,true);
            if(v==null)v=exact(root,what,false);
            while(v!=null && !v.isClickable() && v.getParent() instanceof View)v=(View)v.getParent();
            views[0]=v;
            if(v!=null && v.isEnabled())v.performClick();
        });
        if(views[0]==null)throw new AssertionError("Missing "+what);
    }
    void absent(String label)throws Exception{
        runOnMainSync(()->{
            if(exact(w.getWindow().getDecorView(),label,false)!=null)report("UNEXPECTED "+label);
        });
        if(exact(w.getWindow().getDecorView(),label,false)!=null)throw new AssertionError(label);
    }
    private void appSettings(boolean en)throws Exception{
        String root=en?"Settings":"Ustawienia", personal=en?"Personalization":"Personalizacja";
        View icon=control(root);
        if(!(icon instanceof ImageView))throw new AssertionError("Expected settings icon");
        runOnMainSync(()->{
            View panel=a.getWindow().getDecorView();
            if(exact(panel,personal,true)!=null)throw new AssertionError("Direct personalization shortcut");
            icon.performClick();
        });
        w=(Dialog)member(board,"overlay");
        expect(root);expect(personal);
        if(!expect(en?"General":"Ogólne").isSelected())throw new AssertionError("Open General first");
        expect(en?"English":"Polski");
        absent(en?"Compact":"Małe");
    }
    private void personalization(boolean en)throws Exception{
        appSettings(en);
        click(en?"Personalization":"Personalizacja");
        expect(en?"Compact":"Małe");
        absent(en?"REFRESH INTERVAL":"ODŚWIEŻANIE");
    }
    private void nodeMenu(boolean en)throws Exception{
        runOnMainSync(a::onBackPressed);
        w=(Dialog)member(board,"overlay");
        expect(en?"Entire cluster":"Cały klaster");
        expect(en?"Sign out":"Wyloguj się");
        absent(en?"Settings":"Ustawienia");
        absent(en?"Personalization":"Personalizacja");
        close();
    }
    private void settings(boolean en)throws Exception{
        nodeMenu(en);
        appSettings(en);
        click(en?"Polski":"English");click(en?"Save":"Zapisz");
        grid=waitView(GridView.class,null);
    }
    private void checkSettingsDraft()throws Exception{
        SharedPreferences prefs=a.getSharedPreferences("board",0);
        int before=prefs.getInt("seconds",10);
        boolean dark=prefs.getBoolean("black",false);
        int rate=before==30?20:30;
        appSettings(false);
        click(rate+" s");
        click("Personalizacja");
        click("Czarne tło (AMOLED)");
        runOnMainSync(()->{
            w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK));
            w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK));
        });
        if(!expect("Ogólne").isSelected() || !expect(rate+" s").isSelected())
            throw new AssertionError("General draft lost");
        click("Personalizacja");
        if(((Switch)expect("Czarne tło (AMOLED)")).isChecked()==dark)
            throw new AssertionError("Personalization draft lost");
        click("Ogólne");click("Anuluj");
        if(prefs.getInt("seconds",10)!=before || prefs.getBoolean("black",false)!=dark)
            throw new AssertionError("Cancelled settings were saved");
        report("Settings navigation, drafts, Back and cancellation OK");
    }
    void select(String label,String option)throws Exception{
        Spinner spin=(Spinner)searchByLabel(w.getWindow().getDecorView(),label,Spinner.class);
        for(int i=0;i<spin.getCount();i++){
            int pos=i;
            if(spin.getItemAtPosition(i).equals(option)){runOnMainSync(()->spin.setSelection(pos));return;}
        }
        throw new AssertionError("Missing "+option);
    }
    void erase(String kind,String id,String name,String mode,boolean en,boolean ok)throws Exception{
        String action=(en?"Delete ":"Usuń ")+kind;
        String ack=en?"I understand the risk and want to continue":"Rozumiem ryzyko i chcę kontynuować";
        String idField=en?kind+" ID":"ID "+kind;
        String nameField=en?kind+" name":"Nazwa "+kind;
        click(action);w=(Dialog)member(op,"review");
        click(ack);
        if(expect(action).isEnabled())throw new AssertionError("Missing identity");
        fill(idField,"123456");fill(nameField,name);
        if(expect(action).isEnabled())throw new AssertionError("Wrong ID");
        fill(idField,id);fill(nameField,id);
        if(expect(action).isEnabled())throw new AssertionError("ID entered twice");
        fill(nameField,name);
        if(!expect(action).isEnabled())throw new AssertionError("Correct ID and name rejected");
        click(ack);
        if(expect(action).isEnabled())throw new AssertionError("Missing acknowledgement");
        if("cancel".equals(mode)) {
            click(en?"Cancel":"Anuluj");active();
            if((Boolean)member(board,"working"))throw new AssertionError("cancel issued DELETE");
            report("Cancelled deletion safely");return;
        }
        click(ack);
        if(!"normal".equals(mode))mode(mode);
        click(action);active();expect(en?(ok?"Complete":"Check result"):(ok?"Zakończono":"Sprawdź wynik"));
        report("DELETE "+id+" mode "+mode+" expected success "+ok);
        if(!"normal".equals(mode))mode("normal");
        close();
    }
    void checkCount(int n)throws Exception{
        for(int i=0;i<70 && grid.getCount()!=n;i++)Thread.sleep(300);
        if(grid.getCount()!=n)throw new AssertionError("Expected "+n+" guests, got "+grid.getCount());
    }
    void englishGuest(int pos)throws Exception{
        runOnMainSync(()->grid.performItemClick(grid.getChildAt(pos),pos,grid.getItemIdAtPosition(pos)));
        w=(Dialog)member(member(board,"details"),"dialog");
        click(pos==0?"Manage CT":"Manage VM");active();expect("CPU and memory");
    }
    void englishNode()throws Exception{
        pressExact("atlas");
        w=(Dialog)member(member(board,"details"),"dialog");
        click("Node settings");active();expect("Node options");
    }
    void saveEn(String name,boolean risk,boolean ok)throws Exception{
        click("Review changes");w=(Dialog)member(op,"review");
        if(risk) {
            if(expect(name).isEnabled())throw new AssertionError("Risk confirmation");
            click("I understand the risk and want to continue");
        }
        click(name);active();expect(ok?"Complete":"Check result");
        report((ok?"OK ":"Expected failure ")+name);
    }

    private View control(String name)throws Exception {
        View[] found={null};
        for(int i=0;i<55;i++){
            runOnMainSync(()->found[0]=exact(a.getWindow().getDecorView(),name,true));
            if(found[0]!=null)return found[0];
            Thread.sleep(250);
        }
        throw new AssertionError("Missing control "+name);
    }
    private void hit(String name)throws Exception {
        View v=control(name);
        runOnMainSync(v::performClick);
    }
    private void popup(String name)throws Exception {
        hit(name);
        w=(Dialog)member(board,"overlay");
        if(w==null || !w.isShowing())throw new AssertionError("Dialog "+name);
    }
    private void query(String value,int count)throws Exception {
        EditText text=(EditText)member(member(board,"bar"),"search");
        runOnMainSync(()->text.setText(value));
        checkCount(count);
    }
    private void switchView(String name,int count)throws Exception {
        runOnMainSync(a::onBackPressed);
        w=(Dialog)member(board,"overlay");
        click(name);
        grid=waitView(GridView.class,null);
        checkCount(count);
    }
    private void order()throws Exception {
        View sort=(View)member(member(board,"bar"),"sort");
        runOnMainSync(sort::performClick);
        w=(Dialog)member(board,"overlay");
        expect("Sortowanie i filtry");
    }
    private void firstGuest(int vmid)throws Exception {
        if(((Number)member(grid.getItemAtPosition(0),"vmid")).intValue()!=vmid)
            throw new AssertionError("Expected first guest "+vmid);
    }

    private void assertPersisted()throws Exception {
        Object store=member(board,"store"), client=member(board,"client");
        java.lang.reflect.Constructor<?> ctor=store.getClass().getDeclaredConstructor(Context.class,client.getClass());
        ctor.setAccessible(true);
        Object other=ctor.newInstance(a,client);
        Object deck=member(other,"deck");
        if(!((java.util.Set<?>)member(deck,"stars")).contains("lxc/101") ||
           !"Zdjęcia".equals(((java.util.Map<?,?>)member(deck,"labels")).get("lxc/101")))
            throw new AssertionError("Per-profile state was not saved");
        java.lang.reflect.Method profile=store.getClass().getDeclaredMethod("profile",String.class,String.class);
        profile.setAccessible(true);
        String id=(String)member(store,"profile");
        String url="https://127.0.0.1:8006";
        if(!id.equals(profile.invoke(null,url,"viewer@lab")) || id.equals(profile.invoke(null,url,"viewer@pam"))
                || id.equals(profile.invoke(null,"https://127.0.0.1:8443","viewer@lab")))
            throw new AssertionError("Endpoint or realm isolation");
        report("Profile persistence and isolation OK");
    }
    void panel()throws Exception {
        board=member(a,"board");
        grid=waitView(GridView.class,null);
        checkCount(8);
        firstGuest(101);
        query("ATLas 101",1);
        query("ORION 101",0);
        query("imMIch",1);
        hit("Dodaj do ulubionych · immich");
        query("",8);
        hit("Tylko ulubione");
        checkCount(1);
        popup("Edytuj kafelek · immich");
        EditText category=find(w.getWindow().getDecorView(),EditText.class,null);
        runOnMainSync(()->category.setText("Zdjęcia"));
        click("Zapisz");
        hit("Tylko ulubione");
        query("ZDJECIA",1);
        query("",8);
        hit("Dodaj do ulubionych · vaultwarden");
        assertPersisted();
        report("Local search, favorites and categories OK");
        checkSettingsDraft();
        order();
        click("VM");click("Wył.");click("Nazwa");
        click("Zastosuj");
        checkCount(1);firstGuest(105);
        order();click("Wyczyść filtry");
        checkCount(8);firstGuest(108);
        order();
        click("Ulubione na początku");click("Grupuj według kategorii");
        click("Zastosuj");waitView(TextView.class,"Bez kategorii");
        order();click("Grupuj według kategorii");click("Zastosuj");
        checkCount(8);firstGuest(101);
        personalization(false);
        click("Małe");click("Czas pracy");click("Miętowy");click("Czarne tło (AMOLED)");
        click("Zapisz");
        grid=waitView(GridView.class,null);
        checkCount(8);
        int compact=grid.getNumColumns();
        if(!a.getSharedPreferences("board",0).getBoolean("black",false))throw new AssertionError("OLED");
        switchView("atlas",4);
        firstGuest(101);
        personalization(false);click("Duże");click("Dysk");click("Zapisz");
        grid=waitView(GridView.class,null);
        int large=grid.getNumColumns();
        if(compact<large)throw new AssertionError("Unexpected column count");
        order();click("ID");click("Malejąco");click("Zastosuj");firstGuest(107);
        switchView("Cały klaster",8);
        if(compact!=grid.getNumColumns())throw new AssertionError("Cluster layout not restored");
        firstGuest(101);
        hit("Tylko ulubione");checkCount(2);
        switchView("atlas",4);
        if(large!=grid.getNumColumns())throw new AssertionError("Node layout not restored");
        firstGuest(107);
        personalization(false);click("Domyślne");click("Zapisz");
        grid=waitView(GridView.class,null);
        order();click("Rosnąco");click("Zastosuj");
        switchView("Cały klaster",8);
        order();click("Ręcznie");click("Zastosuj");
        firstGuest(101);
        popup("Edytuj kafelek · immich");
        fill("POZYCJA NA LIŚCIE","2");click("Zapisz");
        firstGuest(102);
        switchView("atlas",4);
        switchView("Cały klaster",8);
        firstGuest(102);
        query("immich",1);
        query("",8);firstGuest(102);
        popup("Edytuj kafelek · immich");
        fill("POZYCJA NA LIŚCIE","1");click("Zapisz");
        firstGuest(101);
        report("Manual order saved and restored");
        order();click("ID");click("Ulubione na początku");click("Zastosuj");
        firstGuest(101);
        hit("Usuń z ulubionych · vaultwarden");
        popup("Edytuj kafelek · immich");
        EditText label=find(w.getWindow().getDecorView(),EditText.class,null);
        runOnMainSync(()->label.setText(""));
        click("Ulubione");click("Zapisz");
        hit("Tylko ulubione");checkCount(0);hit("Tylko ulubione");checkCount(8);
        personalization(false);click("Domyślne");click("Zapisz");
        grid=waitView(GridView.class,null);
        settings(false);
        personalization(true);expect("Compact");expect("CPU graph");close();
        hit("Favorites only");checkCount(0);hit("Favorites only");checkCount(8);
        settings(true);
        checkCount(8);firstGuest(101);
        report("ALL PANEL TESTS PASSED");
    }
    void extended()throws Exception{
        panel();
        board=member(a,"board");
        grid=waitView(GridView.class,null);
        checkCount(8);
        waitView(TextView.class,"Cały klaster");
        open(0);absent("Usuń CT");
        click("Więcej ustawień");
        click("Uruchamianie i ochrona");click("Uruchamiaj wraz z węzłem");
        fill("Kolejność","3");fill("Opóźnienie (s)","15");click("Ochrona przed usunięciem");
        review("Sprawdź zmiany","Zapisz opcje",false,true);next();
        expect("Włączona ochrona przed usunięciem.");absent("Usuń CT");
        click("Więcej ustawień");click("Uruchamianie i ochrona");click("Ochrona przed usunięciem");
        review("Sprawdź zmiany","Zapisz opcje",true,true);next();
        click("Więcej ustawień");click("DNS");
        fill("Serwery DNS","192.0.2.1 2001:db8::1");fill("Domeny wyszukiwania","example.org");
        review("Sprawdź zmiany","Zapisz DNS",true,true);next();
        click("Więcej ustawień");click("net0  ·  eth0");
        fill("IPv4 lub tryb","192.0.2.31/24");fill("Brama IPv4","192.0.2.1");fill("VLAN","37");click("Zapora interfejsu");
        review("Sprawdź zmiany","Zapisz sieć",true,true);next();
        click("Więcej ustawień");click("Dane gościa");
        fill("Etykiety","web;demo");fill("Notatki","żółć + &= one\ntwo");
        review("Sprawdź zmiany","Zapisz dane",false,true);next();
        review("Wyłącz","Wyłącz",false,true);next();
        erase("CT","101","immich","cancel",false,false);
        erase("CT","101","immich","stale",false,false);
        open(0);erase("CT","101","immich","running",false,false);
        open(0);erase("CT","101","immich","protected",false,false);
        open(0);erase("CT","101","immich","ha",false,false);
        open(0);erase("CT","101","immich","faildelete",false,false);
        checkCount(8);
        open(4);erase("VM","105","debian","cancel",false,false);close();
        settings(false);
        waitView(TextView.class,"Entire cluster");
        englishGuest(0);expect("Delete CT");expect("Start");expect("Resume");
        erase("CT","101","immich","cancel",true,false);close();
        englishNode();
        click("Node options");expect("Notes");fill("Notes","Example node");
        fill("Boot delay (s)","23");fill("Wake-on-LAN  ·  MAC","02:00:00:00:00:03");
        saveEn("Save node options",true,true);close();
        englishNode();click("DNS");expect("DNS 1");fill("DNS 2","192.0.2.53");
        mode("stale");saveEn("Save node DNS",true,false);mode("normal");close();
        englishNode();click("DNS");expect("DNS 1");fill("DNS 2","192.0.2.53");
        saveEn("Save node DNS",true,true);close();
        englishNode();click("Time zone");expect("Review changes");select("Time zone","Europe/Warsaw");
        saveEn("Save time zone",true,true);close();
        englishGuest(4);erase("VM","105","debian","denied",true,false);
        englishGuest(4);erase("VM","105","debian","normal",true,true);
        checkCount(7);
        settings(true);
        waitView(TextView.class,"Cały klaster");open(0);erase("CT","101","immich","normal",false,true);
        checkCount(6);
        report("ALL EXTENDED TESTS PASSED");
    }
    private void enterCode(String code)throws Exception {
        type("PIN aplikacji",code);
        hit("Odblokuj");
    }
    private void guardAndAlerts()throws Exception {
        board=member(a,"board");
        appSettings(false);
        click("Alerty"); click("Monitoruj klaster i usługi"); click("1");
        fill("CPU %","101");
        click("Zapisz");
        if(!w.isShowing()) throw new AssertionError("Invalid threshold saved");
        fill("CPU %","20");
        click("+  Dodaj usługę");
        fill("Nazwa usługi","PVE · TCP");
        fill("Adres usługi","tcp://127.0.0.1:8006");
        click("Powiadomienia Androida");
        click("Sprawdzaj usługi w tle");
        click("Zapisz");
        android.app.job.JobScheduler jobs=a.getSystemService(android.app.job.JobScheduler.class);
        if(jobs.getPendingJob(2208)==null)throw new AssertionError("Periodic service job not scheduled");
        report("Threshold validation and service configuration OK");
        Thread.sleep(1800);
        popup("Centrum alertów");
        expect("PVE · TCP"); expect("Problem"); expect("orion");
        expect("Dostępny");
        close();
        appSettings(false);click("Alerty");fill("CPU %","90");click("Zapisz");
        Thread.sleep(1500);
        popup("Centrum alertów");
        expect("Przywrócono");expect("Brak aktywnych alertów");
        close();
        report("Real loopback TCP, incident and recovery OK");
        appSettings(false);click("Ochrona");
        click("Chroń aplikację PIN-em");
        fill("Nowy PIN","039128");fill("Powtórz PIN","039129");
        click("Zapisz");expect("Wpisane kody PIN są różne.");
        fill("Powtórz PIN","039128");click("Zapamiętaj sesję PVE");click("Włącz kiosk po zapisaniu");
        click("Zapisz");
        if(w.isShowing())throw new AssertionError("Vault setup: "+labels(w.getWindow().getDecorView()));
        waitView(TextView.class,"Kiosk · Tylko podgląd");
        if(!((Boolean)member(member(board,"client"),"readOnly")))throw new AssertionError("API not read-only");
        if(exact(a.getWindow().getDecorView(),"Ustawienia",true)!=null)throw new AssertionError("Settings visible");
        runOnMainSync(a::onBackPressed);
        w=(Dialog)member(board,"overlay");
        absent("Wyloguj się");absent("Aktualizacje");expect("Wyjdź z kiosku");close();
        grid=waitView(GridView.class,null);
        runOnMainSync(()->grid.performItemClick(grid.getChildAt(0),0,grid.getItemIdAtPosition(0)));
        w=(Dialog)member(member(board,"details"),"dialog");
        absent("Zarządzaj CT");absent("Zarządzaj VM");close();
        hit("Wyjdź z kiosku");
        enterCode("444444");
        waitView(TextView.class,"Błędny PIN");
        hit("Wróć do kiosku");
        hit("Wyjdź z kiosku");enterCode("039128");
        waitView(TextView.class,"immich");
        control("Ustawienia");
        if(((Boolean)member(member(board,"client"),"readOnly")))throw new AssertionError("API still restricted");
        report("Kiosk, invalid PIN, cancellation, read-only details and unlock OK");
        SharedPreferences local=a.getSharedPreferences("access",0);
        String saved=local.getAll().toString();
        if(!local.contains("box") || !local.contains("iv") || saved.contains("PVE:viewer:fixture") ||
                saved.contains("039128") || saved.contains("dummy") || saved.contains("viewer@lab"))
            throw new AssertionError("Unsafe session storage");
        runOnMainSync(a::onBackPressed);
        w=(Dialog)member(board,"overlay");click("Zablokuj aplikację");
        waitView(TextView.class,"Odblokuj ProxBoard");
        report("ALL PROTECTION TESTS PASSED");
    }
    private void restoreSession(Context c)throws Exception {
        Intent main=new Intent().setClassName(c,"space.calisil.proxboard.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        a=startActivitySync(main);
        waitView(TextView.class,"Odblokuj ProxBoard");
        if(member(a,"board")!=null)throw new AssertionError("Session opened before unlocking");
        enterCode("039128");
        waitView(TextView.class,"immich");
        board=member(a,"board");
        report("Session restored and validated after cold start");
        appSettings(false);click("Ochrona");click("Chroń aplikację PIN-em");
        fill("Obecny PIN","111111");click("Zapisz");expect("Błędny PIN. Spróbuj ponownie.");
        click("Anuluj");
        runOnMainSync(a::onBackPressed);
        w=(Dialog)member(board,"overlay");click("Wyloguj się");
        waitView(TextView.class,"Połącz z Proxmoxem");
        SharedPreferences local=c.getSharedPreferences("access",0);
        if(local.contains("box") || local.contains("iv") || c.getSharedPreferences("board",0).contains("watch_profile"))
            throw new AssertionError("Sign-out did not clear session and job");
        if(c.getSystemService(android.app.job.JobScheduler.class).getPendingJob(2208)!=null)
            throw new AssertionError("Periodic job still scheduled");
        report("ALL SESSION TESTS PASSED");
    }
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            String pin=opts.getString("pin");
            if(pin==null || !pin.matches("(?:[A-F0-9]{2}:){31}[A-F0-9]{2}"))
                throw new AssertionError("Expected fixture certificate fingerprint");
            if(c.getResources().getConfiguration().screenWidthDp<740)
                throw new AssertionError("Use a tablet AVD in landscape mode (at least 740 dp wide).");
            if("3".equals(opts.getString("extended"))) {
                restoreSession(c);
                runOnMainSync(a::finish);
                finish(Activity.RESULT_OK,new Bundle());
                return;
            }
            c.getSharedPreferences("board",0).edit().remove("language").putString("pin:https://127.0.0.1:8006",pin)
                    .putBoolean("hide",false).putBoolean("icons",false).putInt("seconds",10).commit();
            Intent main=new Intent().setClassName(c,"space.calisil.proxboard.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a=startActivitySync(main);
            waitView(TextView.class,"Choose your language");
            if("1".equals(opts.getString("extended"))) {
                pressExact("English");waitView(TextView.class,"Connect to Proxmox");
                pressExact("Language  ·  Polski");
            } else pressExact("Polski");
            waitView(TextView.class,"Połącz z Proxmoxem");
            type("domena lub IP","127.0.0.1");
            press("Połącz");
            Spinner realms=waitView(Spinner.class,null);
            if(realms.getCount()!=3)throw new RuntimeException("Expected 3 realms.");
            report("Server certificate remembered, three realms loaded");
            runOnMainSync(()->realms.setSelection(2));
            type("login lub login@domena","viewer");
            type("Wpisz hasło","intentionally-invalid");
            press("Zaloguj się");
            waitView(TextView.class,"Sprawdź login");
            report("Wrong password rejected");
            type("Wpisz hasło","demo");
            press("Zaloguj się");
            type("000000","123456");
            press("Potwierdź");
            waitView(TextView.class,"immich");
            waitView(TextView.class,"orion");
            if("2".equals(opts.getString("extended")))guardAndAlerts();
            else if("1".equals(opts.getString("extended")))extended();else test();
            runOnMainSync(a::finish);
            finish(Activity.RESULT_OK,new Bundle());
        } catch(Throwable t) {
            report(Log.getStackTraceString(t));
            finish(Activity.RESULT_CANCELED,new Bundle());
        }
    }
}
