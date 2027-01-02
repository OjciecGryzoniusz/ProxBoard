package space.calisil.proxboard;

import android.app.*;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;

class Ui {
    static final int DEFAULT_ACCENT=0xffffd053;
    static int BG=0xff0c1119, RAIL=0xff101722, CARD=0xff182231, PANEL=0xff141d2a, GOLD=DEFAULT_ACCENT;
    static final int BORDER=0xff2a384a, TEXT=0xfff1f5fb, MUTED=0xffa4b4c9,
            MINT = 0xff5fe1b5, BLUE = 0xff83afff, RED = 0xffff8588, DIM = 0xff354254,
            FILL = ViewGroup.LayoutParams.MATCH_PARENT, AUTO = ViewGroup.LayoutParams.WRAP_CONTENT;
    static void appearance(MainActivity host) {
        boolean black=host.prefs.getBoolean("black",false);
        BG=black?Color.BLACK:0xff0c1119;
        RAIL=black?Color.BLACK:0xff101722;
        CARD=black?0xff0d1015:0xff182231;
        PANEL=black?0xff090b10:0xff141d2a;
        int accent=host.prefs.getInt("accent",DEFAULT_ACCENT);
        if(android.os.Build.VERSION.SDK_INT>=31 && host.prefs.getBoolean("dynamic",false))
            accent=host.getColor(android.R.color.system_accent1_200);
        GOLD=readable(accent);
        host.getWindow().setStatusBarColor(BG);
        host.getWindow().setNavigationBarColor(BG);
        host.getWindow().setBackgroundDrawable(new ColorDrawable(BG));
    }
    // Lighten very dark user colours so the dark text on filled buttons remains legible.
    static int readable(int color) {
        while(Color.luminance(color)<.36f)
            color=Color.rgb((Color.red(color)*4+255)/5,(Color.green(color)*4+255)/5,(Color.blue(color)*4+255)/5);
        return color;
    }
    final Activity a;
    Ui(Activity context) { a = context; }
    int dp(float value) { return Math.round(value * a.getResources().getDisplayMetrics().density); }
    int width() { return a.getResources().getConfiguration().screenWidthDp; }
    int height() { return a.getResources().getConfiguration().screenHeightDp; }
    LinearLayout box(boolean horizontal) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        l.setGravity(horizontal ? Gravity.CENTER_VERTICAL : Gravity.START);
        return l;
    }
    LinearLayout col() { return box(false); }
    LinearLayout row() { return box(true); }
    <T extends View> T pad(T v, int x, int y) {
        v.setPadding(dp(x), dp(y), dp(x), dp(y));
        return v;
    }
    void add(LinearLayout parent, View v, int w, int h, float weight) {
        parent.addView(v, new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h), weight));
    }
    void grow(LinearLayout parent, View v) {
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) add(parent,v,0,AUTO,1);
        else add(parent,v,FILL,0,1);
    }
    void gap(LinearLayout l, int size) { add(l, new Space(a), size, size, 0); }
    void line(LinearLayout l) {
        View divider = new View(a);
        divider.setBackgroundColor(BORDER);
        l.addView(divider, FILL, 1);
    }
    TextView txt(String value, int sp, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }
    TextView small(String value) { return txt(value, 13, MUTED, false); }
    TextView title(String value) {
        TextView v = txt(value, 11, MUTED, true);
        v.setLetterSpacing(0.11f);
        return v;
    }
    TextView single(TextView v) {
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    TextView fit(TextView v, int max) {
        v.setMaxLines(1);
        v.setAutoSizeTextTypeUniformWithConfiguration(10, max, 1, TypedValue.COMPLEX_UNIT_SP);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(radius));
        d.setColor(color);
        if (stroke != 0) d.setStroke(Math.max(1, dp(0.8f)), stroke);
        return d;
    }
    void press(View v, int color, int radius, int stroke, Runnable action) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                round(color,radius,stroke),round(TEXT,radius,0)));
        v.setFocusable(true);
        v.setOnClickListener(ignored -> action.run());
    }
    TextView button(String label, boolean primary, Runnable fn) {
        TextView t = txt(label, 15, primary ? BG : TEXT, true);
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER);
        press(t, primary ? GOLD : BORDER, 12, 0, fn);
        return pad(t,14,9);
    }
    ImageView symbol(int type, int color, String hint) {
        ImageView v = new ImageView(a);
        v.setImageDrawable(new Art.Symbol(type,color));
        if (hint != null) v.setContentDescription(hint);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }
    LinearLayout brand(int size) {
        LinearLayout l = row();
        ImageView mark = new ImageView(a);
        mark.setImageResource(R.drawable.ic_launcher);
        add(l,mark,size,size,0);
        gap(l,10);
        l.addView(txt("Prox", size * 2 / 3, TEXT, true));
        l.addView(txt("Board", size * 2 / 3, GOLD, true));
        return l;
    }
    TextView status(Cluster.Item item) {
        TextView t = txt("", 11, MUTED, true);
        setStatus(t,item);
        return t;
    }
    void setStatus(TextView t,Cluster.Item item) {
        int c = item.live() ? MINT : "offline".equals(item.status) ? RED : MUTED;
        t.setText("●  " + Fmt.state(item.status));
        t.setTextColor(c);
        t.setBackground(round((c & 0x00ffffff) | 0x17000000, 20, 0));
        pad(t,9,5);
    }
    void meter(LinearLayout l, String label, String value, double ratio, int color) {
        LinearLayout r = row();
        grow(r, single(small(label)));
        gap(r,5);
        r.addView(txt(value, 13, TEXT, true));
        l.addView(r);
        gap(l,5);
        if (ratio > 0.9) color = RED;
        l.addView(new Art.Bar(a,ratio,color), FILL, dp(5));
    }
    void pair(LinearLayout l, String label, String value) {
        LinearLayout r = pad(row(),0,7);
        add(r,txt(label,14,MUTED,false),0,AUTO,0.42f);
        TextView v = txt(value,14,TEXT,true);
        v.setGravity(Gravity.END);
        add(r,v,0,AUTO,0.58f);
        l.addView(r);
    }
    Dialog dialog(View body, int w, int h, boolean bottomLeft) {
        Dialog d = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
        d.setContentView(body);
        Window window = d.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if(a instanceof MainActivity && ((MainActivity)a).vault.enabled())
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setDimAmount(.64f);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if (bottomLeft) {
            window.setGravity(Gravity.BOTTOM | Gravity.START);
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.x = attrs.y = dp(10);
            window.setAttributes(attrs);
        }
        d.setCanceledOnTouchOutside(true);
        d.show();
        window.setLayout(Math.min(dp(w),dp(width()-24)), h < 0 ? h : dp(Math.min(h,height()-36)));
        return d;
    }
}
