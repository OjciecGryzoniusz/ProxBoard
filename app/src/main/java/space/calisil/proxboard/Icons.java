package space.calisil.proxboard;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.util.*;
import android.widget.ImageView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;

final class Icons {
    private static final String CDN="https://cdn.jsdelivr.net/gh/selfhst/icons/";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LruCache<String,Badge> bitmaps=new LruCache<>(50);
    private final File cache;
    private final Set<String> catalog=new HashSet<>();
    private final Map<String,Long> failed=new HashMap<>();
    private final Map<String,List<ImageView>> pending=new HashMap<>();
    private long indexRetry;
    private volatile boolean closed;

    Icons(Context c) { cache=c.getCacheDir(); }

    private static final class Badge {
        final Bitmap image;
        final boolean dark;
        Badge(Bitmap bitmap) {
            image=bitmap;
            // Some logos are entirely black on a transparent background.
            int total=0, nearBlack=0;
            for (int y=0;y<image.getHeight();y+=3) {
                for (int x=0;x<image.getWidth();x+=3) {
                    int color=image.getPixel(x,y);
                    if (Color.alpha(color)<90) continue;
                    total++;
                    if (Math.max(Color.red(color),Math.max(Color.green(color),Color.blue(color)))<110)
                        nearBlack++;
                }
            }
            dark=nearBlack*2>total;
        }
        void show(ImageView v) {
            v.setImageBitmap(image);
            ((GradientDrawable)v.getBackground()).setColor(dark?Ui.TEXT:Ui.BG);
        }
    }

    void bind(String name, ImageView view) {
        view.setTag(name);
        Badge loaded=bitmaps.get(name);
        if (loaded!=null) { loaded.show(view); return; }
        if (closed || failed.getOrDefault(name,0L)>SystemClock.elapsedRealtime()) return;
        List<ImageView> queue=pending.get(name);
        if (queue!=null) { if (queue.size()<30) queue.add(view); return; }
        List<ImageView> views=new ArrayList<>();
        views.add(view);
        pending.put(name,views);
        worker.submit(() -> {
            Bitmap bitmap=load(name);
            Badge icon=bitmap==null?null:new Badge(bitmap);
            main.post(() -> {
                if (closed) return;
                pending.remove(name);
                if (icon==null) { failed.put(name,SystemClock.elapsedRealtime()+300000); return; }
                bitmaps.put(name,icon);
                for (ImageView v:views) if (name.equals(v.getTag())) icon.show(v);
            });
        });
    }

    private Bitmap load(String name) {
        try {
            String slug=IconNames.resolve(name,catalog);
            if (slug==null && catalog.isEmpty() && indexRetry<SystemClock.elapsedRealtime()) {
                indexRetry=SystemClock.elapsedRealtime()+300000;
                loadCatalog();
                slug=IconNames.resolve(name,catalog);
            }
            if (slug==null || !slug.matches("[a-z0-9-]{1,96}")) return null;
            File file=new File(cache,"icon-"+slug+".png");
            byte[] data=bytes(file,"png/"+slug+".png",1024*1024);
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,opts);
            if (opts.outWidth<=0 || opts.outWidth>4096 || opts.outHeight<=0 || opts.outHeight>4096) {
                file.delete();
                return null;
            }
            opts.inJustDecodeBounds=false;
            opts.inSampleSize=1;
            while (Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>160) opts.inSampleSize*=2;
            return BitmapFactory.decodeByteArray(data,0,data.length,opts);
        } catch (Exception e) { return null; }
    }

    private void loadCatalog() throws IOException {
        File index=new File(cache,"icons-index.json");
        if (index.lastModified()<System.currentTimeMillis()-7L*86400000) index.delete();
        byte[] data=bytes(index,"index.json",6*1024*1024);
        try (JsonReader r=new JsonReader(new InputStreamReader(new ByteArrayInputStream(data),StandardCharsets.UTF_8))) {
            r.beginArray();
            while(r.hasNext()) {
                r.beginObject();
                while (r.hasNext()) {
                    if ("Reference".equals(r.nextName())) catalog.add(r.nextString());
                    else r.skipValue();
                }
                r.endObject();
            }
            r.endArray();
        } catch (Exception ex) { index.delete(); }
    }

    private byte[] bytes(File file,String path,int limit) throws IOException {
        if (file.isFile()) {
            try (InputStream input=new FileInputStream(file)) { return PveClient.read(input,limit); }
        }
        HttpsURLConnection c=(HttpsURLConnection)new URL(CDN+path).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        c.setInstanceFollowRedirects(false);
        try {
            if (c.getResponseCode()!=200) throw new IOException("Icon unavailable");
            try (InputStream input=c.getInputStream()) {
                byte[] data=PveClient.read(input,limit);
                try (OutputStream out=new FileOutputStream(file)) { out.write(data); }
                catch (IOException ignored) { file.delete(); }
                return data;
            }
        } finally { c.disconnect(); }
    }

    void close() {
        closed=true;
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
        pending.clear();
        bitmaps.evictAll();
    }
}
