package space.calisil.proxboard;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import java.util.List;

import static space.calisil.proxboard.Ui.*;

final class Art {
    static final int SERVER=1, MENU=2, REFRESH=3, CLOSE=4, CHEVRON=5, BOX=6, SCREEN=7, SETTINGS=8,
            SEARCH=9, STAR=10, MARKED=11, TILES=12, LOCK=13, BELL=14;

    static final class Symbol extends Drawable {
        final int type;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Symbol(int type, int color) {
            this.type = type;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
        }
        @Override public int getIntrinsicWidth() { return 24; }
        @Override public int getIntrinsicHeight() { return 24; }
        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save();
            Rect b = getBounds();
            c.translate(b.left,b.top);
            c.scale(b.width()/24f,b.height()/24f);
            switch (type) {
                case SERVER:
                    for (int y : new int[]{3,14}) {
                        c.drawRoundRect(2,y,22,y+7,2,2,p);
                        c.drawLine(6,y+3.5f,7,y+3.5f,p);
                    }
                    break;
                case MENU:
                    for (int y : new int[]{5,12,19}) c.drawLine(3,y,21,y,p);
                    break;
                case REFRESH:
                    c.drawArc(3,3,21,21,-45,302,false,p);
                    c.drawLine(19,3,19,9,p); c.drawLine(13,9,19,9,p);
                    break;
                case CLOSE:
                    c.drawLine(5,5,19,19,p); c.drawLine(5,19,19,5,p);
                    break;
                case CHEVRON:
                    c.drawLine(6,15,12,9,p); c.drawLine(12,9,18,15,p);
                    break;
                case BOX:
                    Path path = new Path();
                    path.moveTo(12,2); path.lineTo(21,7); path.lineTo(21,17);
                    path.lineTo(12,22); path.lineTo(3,17); path.lineTo(3,7); path.close();
                    path.lineTo(12,2);
                    c.drawPath(path,p);
                    c.drawLine(3,7,12,12,p); c.drawLine(12,12,21,7,p); c.drawLine(12,12,12,22,p);
                    break;
                case SCREEN:
                    c.drawRoundRect(2,3,22,17,2,2,p);
                    c.drawLine(12,17,12,21,p); c.drawLine(7,21,17,21,p);
                    break;
                case SEARCH:
                    c.drawCircle(10,10,6.6f,p);
                    c.drawLine(15,15,21,21,p);
                    break;
                case STAR:
                case MARKED:
                    Path star=new Path();
                    for(int i=0;i<10;i++) {
                        double angle=i*Math.PI/5-Math.PI/2;
                        float r=i%2==0?10:4.9f;
                        float x=12+r*(float)Math.cos(angle), y=12.5f+r*(float)Math.sin(angle);
                        if(i==0) star.moveTo(x,y); else star.lineTo(x,y);
                    }
                    star.close();
                    if(type==MARKED) p.setStyle(Paint.Style.FILL_AND_STROKE);
                    c.drawPath(star,p);
                    break;
                case LOCK:
                    c.drawRoundRect(4,10,20,21,3,3,p);
                    c.drawArc(7,2,17,13,180,180,false,p);
                    c.drawLine(7,7,7,10,p); c.drawLine(17,7,17,10,p);
                    c.drawLine(12,14,12,17,p);
                    break;
                case BELL:
                    Path bell=new Path();
                    bell.moveTo(4,17); bell.quadTo(6,15,6,10);
                    bell.cubicTo(6,1,18,1,18,10);
                    bell.quadTo(18,15,20,17); bell.close();
                    c.drawPath(bell,p);
                    c.drawLine(12,2,12,3,p);
                    c.drawArc(9,16,15,22,32,116,false,p);
                    break;
                case TILES:
                    for(int x:new int[]{3,14}) for(int y:new int[]{3,14})
                        c.drawRoundRect(x,y,x+7,y+7,1.5f,1.5f,p);
                    break;
                case SETTINGS:
                    for (int y : new int[]{6,12,18}) {
                        int x = y == 12 ? 16 : 8;
                        c.drawLine(3,y,x-2,y,p); c.drawLine(x+2,y,21,y,p); c.drawCircle(x,y,2,p);
                    }
                    break;
            }
            c.restore();
        }
    }

    static final class Bar extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color;
        float amount;
        Bar(Context c,double fraction,int color) {
            super(c);
            update(fraction,color);
        }
        void update(double fraction,int tint) {
            color=fraction>.9?RED:tint;
            amount=(float)Math.max(0,Math.min(1,fraction));
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            paint.setColor(DIM);
            c.drawRoundRect(0,0,w,h,h,h,paint);
            if (amount > 0) {
                paint.setColor(color);
                c.drawRoundRect(0,0,w*amount,h,h,h,paint);
            }
        }
    }

    static final class Chart extends View {
        float[] values;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final int color;
        final boolean grid;
        Chart(Context c,List<Float> data, int color, boolean grid) {
            super(c);
            this.color=color;
            this.grid=grid;
            update(data);
        }
        void update(List<Float> data) {
            if (values==null || values.length!=data.size()) values=new float[data.size()];
            for(int i=0;i<values.length;i++) values[i]=data.get(i);
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(), h=getHeight(), s=getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s);
            p.setColor(BORDER);
            if (grid) for (int i=0;i<5;i++) c.drawLine(0,i*h/4,w,i*h/4,p);
            if (values.length<(grid?2:3)) return;
            path.reset();
            boolean skip=true;
            float scale=1;
            if (!grid) {
                scale=.15f;
                for (float v:values) scale=Math.max(scale,v);
            }
            for (int i=0;i<values.length;i++) {
                float v=values[i];
                if (v<0 || Float.isNaN(v)) { skip=true; continue; }
                float x=i*w/(values.length-1), y=h-2*s-Math.min(1,v/scale)*(h-4*s);
                if (skip) path.moveTo(x,y); else path.lineTo(x,y);
                skip=false;
            }
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(2*s);
            p.setColor(color);
            c.drawPath(path,p);
        }
    }

    /** Vector rack illustration for the connection screen, independent of server data. */
    static final class Rack extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        Rack(Context c) { super(c); }
        void shape(Canvas c,int fill,float... points) {
            path.reset();
            path.moveTo(points[0],points[1]);
            for(int i=2;i<points.length;i+=2) path.lineTo(points[i],points[i+1]);
            path.close();
            p.setColor(fill); p.setStyle(Paint.Style.FILL); c.drawPath(path,p);
            p.setStyle(Paint.Style.STROKE); p.setColor(0xff45566d); p.setStrokeWidth(1);
            c.drawPath(path,p); p.setStyle(Paint.Style.FILL);
        }
        @Override protected void onDraw(Canvas c) {
            float scale=Math.min(getWidth()/420f,getHeight()/340f);
            c.translate(getWidth()/2f,getHeight()/2f); c.scale(scale,scale);
            p.setColor(0xff273342);
            for (int y=-8; y<=8; y++) for(int x=-10;x<=10;x++) {
                c.drawCircle(x*20, y*20,1.15f,p);
            }
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int s : new int[]{-1,1}) {
                p.setStrokeWidth(1.6f); p.setColor(0xff79879e);
                c.drawLine(0,136,188*s,42,p); c.drawLine(188*s,42,188*s,-27,p);
                c.drawLine(0,121,168*s,37,p);
                c.drawCircle(168*s,37,4,p);
                p.setColor(GOLD);
                c.drawCircle(188*s,-27,4,p);
            }
            for (int i=1;i>=-1;i--) {
                int y=i*43-18;
                shape(c,0xff29384c,-116,y,0,y+56,0,y+88,-116,y+32);
                shape(c,0xff1a2738,0,y+56,116,y,116,y+32,0,y+88);
                shape(c,0xff384a61,-116,y,0,y-56,116,y,0,y+56);
                p.setColor(i==0?MINT:GOLD);
                for(int j=0;j<3;j++) c.drawCircle(-96+j*10,y+25+j*5,2.7f,p);
                p.setStrokeWidth(3.2f); p.setColor(0xff627692);
                for(int x=32;x<100;x+=7) c.drawLine(x,y+66-x*.48f,x,y+76-x*.48f,p);
            }
            shape(c,GOLD,-41,-61,0,-81,41,-61,0,-41);
            p.setColor(BG);p.setStrokeWidth(3);
            c.drawLine(-16,-61,0,-53,p); c.drawLine(0,-53,16,-61,p);
        }
    }
}
