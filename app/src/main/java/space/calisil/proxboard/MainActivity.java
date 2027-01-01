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
    private Login login;
    private Board board;
    private boolean visible, loading;
    private final Runnable tick = this::refresh;
    private long nextHardware;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("board", MODE_PRIVATE);
        Ui.appearance(this);
        String code=prefs.getString("language","");
        configureLanguage(code);
        icons = new Icons(getApplicationContext());
        updates = new Updates(this);
        if(code.equals("en") || code.equals("pl")) login=new Login(this,null);
        else new Languages(this).welcome();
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
        if (hasFocus && board != null) systemBars(prefs.getBoolean("full", true));
    }

    void content(View view, boolean monitoring) {
        systemBars(monitoring && prefs.getBoolean("full", true));
        if (monitoring && prefs.getBoolean("awake", true))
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
        board = new Board(this,client);
        nextHardware = 0;
        refresh();
    }

    void logout(String error) {
        main.removeCallbacks(tick);
        updates.dismiss();
        if (board != null) board.close();
        board = null;
        loading = false;
        login = new Login(this, error);
    }

    void refresh() {
        main.removeCallbacks(tick);
        if (board == null || loading || !visible) return;
        loading = true;
        Board target = board;
        target.busy(true);
        task(io, () -> Resources.parse(target.client.resources()), data -> {
            if (board != target) return;
            loading = false;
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
            if (error instanceof PveClient.HttpError && ((PveClient.HttpError)error).code == 401) {
                logout(PveClient.message(error,false));
                return;
            }
            target.failure(PveClient.message(error,false));
            schedule();
        });
    }

    private void schedule() {
        if (visible && board != null) main.postDelayed(tick, prefs.getInt("seconds",10)*1000L);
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

    @Override protected void onStart() { super.onStart(); visible=true; updates.resume(); refresh(); }
    @Override protected void onStop() { visible=false; updates.pause(); main.removeCallbacks(tick); super.onStop(); }
    @Override protected void onDestroy() {
        updates.close();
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
        if (board != null) board.layout();
        else if (login != null) login.layout();
        else new Languages(this).welcome();
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if(request==TileEditor.PICK && board!=null)
            board.picked(result==RESULT_OK && data!=null?data.getData():null);
    }
    @Override public void onBackPressed() {
        if (login != null && login.back()) return;
        if (board != null) { board.menu(); return; }
        super.onBackPressed();
    }
}
