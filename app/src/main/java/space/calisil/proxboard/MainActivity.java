package space.calisil.proxboard;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    final Handler main = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final ExecutorService detail = Executors.newFixedThreadPool(3);
    final ExecutorService commands = Executors.newSingleThreadExecutor();
    SharedPreferences prefs;
    Icons icons;
    Updates updates;
    Vault vault;
    private Gate gate;
    boolean kiosk;
    private boolean pinned;
    private PveClient resuming;
    private Login login;
    private Board board;
    private boolean visible, loading;
    private final Runnable tick = this::refresh;
    private long nextHardware;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("board", MODE_PRIVATE);
        vault=new Vault(this);
        protect();
        Ui.appearance(this);
        String code=prefs.getString("language","");
        configureLanguage(code);
        icons = new Icons(getApplicationContext());
        updates = new Updates(this);
        if(vault.enabled()) gate=new Gate(this);
        else if(code.equals("en") || code.equals("pl")) login=new Login(this,null);
        else new Languages(this).welcome();
    }

    boolean locked() { return gate!=null || resuming!=null; }
    boolean watching() { return visible && !locked() && board!=null; }

    void protect() {
        if(vault.enabled()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    void lock() {
        if(!vault.enabled() || gate!=null) return;
        main.removeCallbacks(tick);
        updates.dismiss();
        if(resuming!=null) { resuming.close(); resuming=null; }
        if(login!=null) { login.close(); login=null; }
        if(board!=null) board.cover();
        gate=new Gate(this);
    }

    void unlocked(Gate from) {
        if(!visible || gate!=from) return;
        gate.close();
        gate=null;
        if(board!=null) {
            leaveKiosk();
            board.reveal();
            refresh();
            return;
        }
        if(!vault.hasSession()) { login=new Login(this,null); return; }
        try {
            PveClient client=vault.restore();
            resuming=client;
            Ui ui=new Ui(this);
            TextView waiting=ui.txt(Lang.s(R.string.restoring),16,Ui.GOLD,true);
            waiting.setGravity(Gravity.CENTER);
            content(waiting,false);
            task(io,client::resources,data->{
                if(resuming!=client) return;
                resuming=null;
                authenticated(client);
            },error->{
                if(resuming!=client) return;
                resuming=null;
                client.close();
                logout(PveClient.message(error,false));
            });
        } catch(Exception error) { logout(Lang.s(R.string.restore_failed)); }
    }

    void enterKiosk(boolean pinScreen) {
        kiosk=true;
        board.client.readOnly=true;
        board.deck.clear();
        board.operation(null,Ui.TEXT);
        board.layout();
        if(pinScreen) {
            try {
                android.app.ActivityManager am=getSystemService(android.app.ActivityManager.class);
                if(am.getLockTaskModeState()==android.app.ActivityManager.LOCK_TASK_MODE_NONE) {
                    startLockTask();
                    pinned=true;
                }
            } catch(RuntimeException e) { Toast.makeText(this,Lang.s(R.string.pin_unavailable),Toast.LENGTH_LONG).show(); }
        }
    }

    private void leaveKiosk() {
        if(!kiosk) return;
        kiosk=false;
        if(board!=null) board.client.readOnly=false;
        if(pinned) {
            try { stopLockTask(); } catch(RuntimeException ignored) {}
            pinned=false;
        }
    }

    void resumeKiosk() {
        if(!kiosk || gate==null || board==null) return;
        gate.close();
        gate=null;
        board.reveal();
        refresh();
    }

    private void remember(PveClient client) {
        try { vault.save(client); }
        catch(Exception e) {
            vault.forget();
            Toast.makeText(this,Lang.s(R.string.session_save_error),Toast.LENGTH_LONG).show();
        }
    }

    void startLanguage(String code) {
        prefs.edit().putString("language",code).apply();
        configureLanguage(code);
        login=new Login(this,null);
    }

    void configureLanguage(String code) {
        Configuration config=new Configuration(getResources().getConfiguration());
        config.setLocale("en".equals(code)?java.util.Locale.US:java.util.Locale.forLanguageTag("pl-PL"));
        android.content.res.Resources localized=getApplicationContext().createConfigurationContext(config).getResources();
        Lang.use(code,localized::getString);
        if(updates!=null) updates.languageChanged();
    }

    void updateLabels() {
        if (login != null) login.updateLabels();
        if (board != null) board.updateLabels();
    }

    private void systemBars(boolean full) {
        getWindow().getDecorView().setSystemUiVisibility(full ?
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && board != null && !locked()) systemBars(kiosk || prefs.getBoolean("full", true));
    }

    void content(View view, boolean monitoring) {
        systemBars(monitoring && (kiosk || prefs.getBoolean("full", true)));
        if (monitoring && (kiosk || prefs.getBoolean("awake", true)))
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.addView(view);
        setContentView(root);
    }

    void authenticated(PveClient client) {
        login = null;
        prefs.edit().putString("last", client.origin).apply();
        remember(client);
        board = new Board(this,client);
        board.monitor.start();
        nextHardware = 0;
        refresh();
    }

    void logout(String error) {
        leaveKiosk();
        vault.forget();
        ServiceJob.clear(this);
        if(gate!=null && board!=null) { gate.close(); gate=null; }
        main.removeCallbacks(tick);
        updates.dismiss();
        if (board != null) board.close();
        board = null;
        loading = false;
        if(!visible && vault.enabled()) gate=new Gate(this);
        else login = new Login(this, error);
    }

    void refresh() {
        main.removeCallbacks(tick);
        if (!watching() || loading) return;
        loading = true;
        Board target = board;
        target.busy(true);
        task(io, () -> Resources.parse(target.client.resources()), data -> {
            if (board != target) return;
            loading = false;
            if(locked()) return;
            remember(target.client);
            target.monitor.cluster(data);
            boolean allDue = SystemClock.elapsedRealtime() >= nextHardware;
            if (allDue) nextHardware = SystemClock.elapsedRealtime() + 60000;
            for (Cluster.Item item : data.nodes) {
                if (item.live() && (allDue || !target.knownOnline(item.node))) {
                    task(detail, () -> (JSONObject)target.client.get(item.path()+"/status"),
                        status -> {
                            if (board == target) target.hardware(item.node,status);
                        }, error -> {
                            if (board == target) target.hardware(item.node,null);
                        });
                }
            }
            target.update(data);
            schedule();
        }, error -> {
            if (board != target) return;
            loading = false;
            if(locked()) return;
            if (error instanceof PveClient.HttpError && ((PveClient.HttpError)error).code == 401) {
                logout(PveClient.message(error,false));
                return;
            }
            target.monitor.cluster(null);
            target.failure(PveClient.message(error,false));
            schedule();
        });
    }

    private void schedule() {
        if (watching()) main.postDelayed(tick, prefs.getInt("seconds",10)*1000L);
    }

    <T> Future<?> task(ExecutorService pool, Callable<T> fn, Consumer<T> success, Consumer<Exception> fail) {
        return pool.submit(() -> {
            try {
                T result = fn.call();
                main.post(() -> { if (!isDestroyed() && !isFinishing()) success.accept(result); });
            } catch (Exception ex) {
                main.post(() -> { if (!isDestroyed() && !isFinishing()) fail.accept(ex); });
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        visible=true;
        updates.resume();
        if(board!=null && !locked()) board.monitor.start();
        refresh();
    }
    @Override protected void onStop() {
        visible=false;
        updates.pause();
        main.removeCallbacks(tick);
        if(board!=null) board.monitor.pause();
        if(gate!=null) gate.close();
        if(!kiosk && !isFinishing()) lock();
        if(board!=null && kiosk && gate==null) board.cover();
        if(isFinishing() && kiosk) leaveKiosk();
        super.onStop();
    }
    @Override protected void onDestroy() {
        updates.close();
        if(gate!=null) gate.close();
        if(resuming!=null) resuming.close();
        if(isFinishing()) leaveKiosk();
        if (login != null) login.close();
        if (board != null) board.close();
        main.removeCallbacksAndMessages(null);
        icons.close();
        io.shutdownNow();
        commands.shutdownNow();
        detail.shutdownNow();
        super.onDestroy();
    }
    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        Ui.appearance(this);
        updates.dismiss();
        if(gate!=null) { gate.close(); gate=new Gate(this); }
        else if(resuming!=null) return;
        else if (board != null) board.layout();
        else if (login != null) login.layout();
        else new Languages(this).welcome();
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if(request==TileEditor.PICK && board!=null)
            board.picked(result==RESULT_OK && data!=null?data.getData():null);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==220 && (results.length==0 || results[0]!=android.content.pm.PackageManager.PERMISSION_GRANTED))
            Toast.makeText(this,Lang.s(R.string.notify_denied),Toast.LENGTH_LONG).show();
    }
    @Override public void onBackPressed() {
        if(locked()) {
            if(kiosk) resumeKiosk(); else moveTaskToBack(true);
            return;
        }
        if (login != null && login.back()) return;
        if (board != null) { board.menu(); return; }
        super.onBackPressed();
    }
}
