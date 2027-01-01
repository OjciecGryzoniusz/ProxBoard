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
    private final File cache, files;
    private final ExecutorService local=Executors.newSingleThreadExecutor();
    private final Set<String> catalog=new HashSet<>();
    private final Map<String,Long> failed=new HashMap<>();
    private final Map<String,List<ImageView>> pending=new HashMap<>();
    private long indexRetry;
    private volatile boolean closed;

    Icons(Context c) { cache=c.getCacheDir(); files=c.getFilesDir(); }

    // Only read a URI granted by the system picker. Keep a bounded, local thumbnail.
    static Bitmap thumbnail(Context context,android.net.Uri uri) throws IOException {
        if(!"content".equals(uri.getScheme())) throw new IOException();
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        try(InputStream in=context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in,null,opts);
        }
        int side=Math.max(opts.outWidth,opts.outHeight);
        if(side<=0 || side>16384 || opts.outWidth<=0 || opts.outHeight<=0) throw new IOException();
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=1;
        while(side/opts.inSampleSize>288) opts.inSampleSize*=2;
        Bitmap image;
        try(InputStream in=context.getContentResolver().openInputStream(uri)) {
            image=BitmapFactory.decodeStream(in,null,opts);
        }
        if(image==null) throw new IOException();
        int w=image.getWidth(),h=image.getHeight();
        float scale=Math.min(1f,144f/Math.max(w,h));
        return Bitmap.createScaledBitmap(image,Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),true);
    }

    void custom(String file,ImageView view) {
        String key="/"+file;
        view.setTag(key);
        Badge badge=bitmaps.get(key);
        if(badge!=null) { badge.show(view); return; }
        local.submit(()->{
            Bitmap bitmap=BitmapFactory.decodeFile(new File(files,file).getPath());
            if(bitmap==null) return;
            Badge icon=new Badge(bitmap);
            main.post(()->{
                if(closed) return;
                bitmaps.put(key,icon);
                if(key.equals(view.getTag())) icon.show(view);
            });
        });
    }

    void store(String file,Bitmap image,java.util.function.Consumer<Boolean> done) {
        local.submit(()->{
            AtomicFile dest=new AtomicFile(new File(files,file));
            FileOutputStream out=null;
            try {
                if(image==null) dest.delete();
                else {
                    out=dest.startWrite();
                    if(!image.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException();
                    dest.finishWrite(out);
                }
            } catch(IOException | RuntimeException e) {
                if(out!=null) dest.failWrite(out);
                main.post(()->{ if(!closed) done.accept(false); });
                return;
            }
            Badge badge=image==null?null:new Badge(image);
            main.post(()->{
                if(closed) return;
                if(badge==null) bitmaps.remove("/"+file); else bitmaps.put("/"+file,badge);
                done.accept(true);
            });
        });
    }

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
        local.shutdown();
        main.removeCallbacksAndMessages(null);
        pending.clear();
        bitmaps.evictAll();
    }
}
