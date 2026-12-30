package space.calisil.proxboard;

import android.app.Dialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** One foreground poller per activity. Only the Android browser handles downloading the APK. */
final class Updates extends Ui {
    private static final long DAY=86_400_000L;
    private static final long RETRY=3_600_000L;
    private final MainActivity host;
    private final SharedPreferences cache;
    private final String installed;
    private final Runnable timer=this::autoCheck;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Runnable deadline=this::timeout;
    private Future<?> request;
    private int generation;
    private Dialog window;
    private LinearLayout body;
    private boolean running, foreground;
    private Release latest;
    private String error;
    private long checked;

    Updates(MainActivity activity) {
        super(activity);
        host=activity;
        cache=a.getSharedPreferences("updates",Context.MODE_PRIVATE);
        try {
            installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;
        } catch (PackageManager.NameNotFoundException impossible) {
            throw new IllegalStateException(impossible);
        }
        if(cache.contains("tag")) {
            try {
                latest=new Release(cache.getString("tag",""),cache.getString("notes",""),cache.getString("apk",null));
                checked=cache.getLong("checked",0);
            } catch (IllegalArgumentException ex) { cache.edit().remove("tag").apply(); }
        }
    }

    boolean available() { return latest!=null && latest.compareToInstalled(installed)>0; }
    void decorate(TextView button) {
        button.setText(available()?"Aktualizacje  ·  "+latest.version:"Aktualizacje");
        button.setTextColor(available()?GOLD:TEXT);
    }

    void resume() { foreground=true; autoCheck(); }
    void pause() { foreground=false; host.main.removeCallbacks(timer); }
    void dismiss() { if(window!=null) window.dismiss(); }
    void close() {
        pause();
        dismiss();
        host.main.removeCallbacks(deadline);
        worker.shutdownNow();
    }

    // A DNS lookup can outlast the HTTP connect timeout, especially on LAN-only tablets.
    private void timeout() {
        if (!running) return;
        generation++;
        request.cancel(true);
        running=false;
        error="GitHub nie odpowiedział na czas. Sprawdź dostęp do internetu i spróbuj ponownie.";
        render();
        autoCheck();
    }

    private void autoCheck() {
        host.main.removeCallbacks(timer);
        if (!foreground || !cache.getBoolean("daily",false) || running) return;
        long now=System.currentTimeMillis();
        long attempted=cache.getLong("attempt",0);
        long interval=attempted>checked?RETRY:DAY;
        if (Release.due(now,attempted,interval)) check();
        else host.main.postDelayed(timer,interval-(now-attempted));
    }

    private void check() {
        if (running) return;
        running=true;
        error=null;
        cache.edit().putLong("attempt",System.currentTimeMillis()).apply();
        render();
        int id=++generation;
        host.main.postDelayed(deadline,16_000L);
        request=host.task(worker,ReleaseFeed::latest, release -> {
            if (generation!=id) return;
            host.main.removeCallbacks(deadline);
            running=false;
            latest=release;
            checked=System.currentTimeMillis();
            cache.edit().putString("tag",release.tag).putString("notes",release.notes)
                    .putString("apk",release.apk).putLong("checked",checked).putLong("attempt",checked).apply();
            host.updateLabels();
            render();
            autoCheck();
        }, ex -> {
            if (generation!=id) return;
            host.main.removeCallbacks(deadline);
            running=false;
            error=ReleaseFeed.message(ex);
            render();
            autoCheck();
        });
    }

    void open() {
        dismiss();
        LinearLayout shell=pad(col(),20,18);
        shell.setBackground(round(PANEL,18,BORDER));
        LinearLayout header=row();
        grow(header,txt("Aktualizacje",23,TEXT,true));
        ImageView close=symbol(Art.CLOSE,TEXT,"Zamknij");
        press(close,BORDER,12,0,this::dismiss);
        add(header,pad(close,12,12),44,44,0);
        shell.addView(header);
        gap(shell,12);
        ScrollView scroll=new ScrollView(a);
        body=col();
        scroll.addView(body);
        shell.addView(scroll);
        Dialog dialog=dialog(shell,475,AUTO,false);
        window=dialog;
        dialog.setOnDismissListener(ignored -> {
            if (window==dialog) { window=null; body=null; }
        });
        render();
        if(!running && Release.due(System.currentTimeMillis(),checked,5*60_000L)) check();
    }

    private void render() {
        if (body==null || window==null || !window.isShowing()) return;
        body.removeAllViews();
        LinearLayout card=pad(col(),16,14);
        card.setBackground(round(CARD,14,BORDER));
        card.addView(title("PROXBOARD  /  GITHUB RELEASES"));
        gap(card,10);
        int delta=latest==null?0:latest.compareToInstalled(installed);
        String status=running?"Sprawdzam wydania…":error!=null?"Nie udało się sprawdzić":latest==null?"Sprawdź wersję":
                delta>0?"Dostępna aktualizacja":delta<0?"Masz nowszą wersję":"Masz aktualną wersję";
        card.addView(txt(status,19,running?TEXT:error!=null?RED:delta>0?GOLD:MINT,true));
        gap(card,6);
        pair(card,"Zainstalowana",installed);
        pair(card,error==null?"Na GitHubie":"Ostatnio znana",latest==null?"—":latest.version);
        if (checked>0) card.addView(small("Ostatni odczyt  "+new SimpleDateFormat("dd.MM.yyyy, HH:mm",Locale.ROOT).format(new Date(checked))));
        body.addView(card);
        if (error!=null) {
            gap(body,10);
            body.addView(txt(error,14,RED,false));
        }
        gap(body,12);
        boolean download=available() && latest.apk!=null;
        if (download) {
            String url=latest.apk;
            body.addView(button("Pobierz APK  ·  "+latest.version,true,() -> browse(url)));
            gap(body,7);
            body.addView(small("Pobieranie otworzy się w przeglądarce. Otwórz pobrany plik i potwierdź aktualizację w Androidzie."));
            gap(body,10);
        } else if (available()) {
            body.addView(small("Brak pasującego pliku APK. Zobacz szczegóły wydania na GitHubie."));
            gap(body,10);
        }
        TextView check=button(running?"Sprawdzanie…":"Sprawdź teraz",!download,this::check);
        check.setEnabled(!running);
        check.setAlpha(running?.55f:1f);
        body.addView(check);
        gap(body,8);
        body.addView(button("Wydania na GitHubie",false,() -> browse(Release.PAGE)));
        gap(body,10);
        Switch daily=new Switch(a);
        daily.setText("Sprawdzaj raz dziennie");
        daily.setTextSize(15);
        daily.setTextColor(TEXT);
        daily.setChecked(cache.getBoolean("daily",false));
        daily.setOnCheckedChangeListener((v,on) -> {
            cache.edit().putBoolean("daily",on).apply();
            autoCheck();
        });
        add(body,daily,FILL,48,0);
        body.addView(small("Tylko podczas korzystania z aplikacji. ProxBoard nie wysyła do GitHuba danych z Proxmoxa."));
        if(latest!=null && !latest.notes.isEmpty()) {
            gap(body,16);
            line(body);
            gap(body,14);
            body.addView(title("ZMIANY W WERSJI "+latest.version));
            gap(body,8);
            TextView notes=txt(latest.notes,14,TEXT,false);
            notes.setLineSpacing(dp(2),1);
            body.addView(notes);
        }
    }

    private void browse(String link) {
        try {
            Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(link));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            a.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException ex) {
            ClipboardManager clip=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clip!=null) {
                clip.setPrimaryClip(ClipData.newPlainText("ProxBoard",link));
                Toast.makeText(a,"Brak przeglądarki. Skopiowano link do schowka.",Toast.LENGTH_LONG).show();
            }
        }
    }
}
