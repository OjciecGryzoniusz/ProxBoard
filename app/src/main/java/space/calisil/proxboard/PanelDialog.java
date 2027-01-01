package space.calisil.proxboard;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import static space.calisil.proxboard.Lang.s;

/** Dashboard controls share a scrollable body and an always reachable action row. */
class PanelDialog extends Ui {
    final MainActivity host;
    final LinearLayout frame=pad(col(),18,14), body=col(), actions=row();
    final ScrollView scroll=new ScrollView(a);
    Dialog window;
    PanelDialog(MainActivity host,String heading,String context) {
        super(host);
        this.host=host;
        frame.setBackground(round(PANEL,18,BORDER));
        LinearLayout header=row();
        grow(header,txt(heading,21,TEXT,true));
        ImageView close=symbol(Art.CLOSE,MUTED,s(R.string.close));
        press(close,CARD,12,0,()->window.dismiss());
        add(header,pad(close,12,12),44,44,0);
        frame.addView(header);
        frame.addView(pad(single(txt(context,13,GOLD,true)),0,6));
        gap(frame,4);
        scroll.addView(body);
        add(frame,scroll,FILL,AUTO,1);
        gap(frame,12);
        frame.addView(actions);
        frame.setFocusableInTouchMode(true);
        frame.requestFocus();
    }
    Dialog show(int w) {
        window=dialog(frame,w,AUTO,false);
        window.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        return window;
    }
    void section(String text) {
        gap(body,12);
        body.addView(title(text));
        gap(body,8);
    }
    void action(String label,boolean primary,Runnable run) {
        if(actions.getChildCount()>0) gap(actions,8);
        grow(actions,pad(button(label,primary,run),7,8));
    }
    Switch toggle(String text,boolean active) {
        return toggle(body,text,active);
    }
    Switch toggle(LinearLayout parent,String text,boolean active) {
        Switch sw=new Switch(a);
        sw.setText(text);
        sw.setTextSize(15);
        sw.setTextColor(TEXT);
        sw.setSwitchPadding(dp(10));
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{GOLD,MUTED}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{(GOLD & 0x00ffffff)|0x60000000,DIM}));
        sw.setChecked(active);
        sw.setMinHeight(dp(46));
        parent.addView(sw,FILL,AUTO);
        return sw;
    }
    EditText input(String hint,int limit) {
        EditText field=pad(new EditText(a),12,8);
        field.setBackground(round(BG,10,BORDER));
        field.setTextSize(15);
        field.setTextColor(TEXT);
        field.setHintTextColor(MUTED);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setMinHeight(dp(48));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE |
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return field;
    }

    final class Choices {
        final ArrayList<TextView> cells=new ArrayList<>();
        final LinearLayout box=col();
        int index;
        IntConsumer changed;
        Choices(int initial,int columns,String... names) {
            this(body,initial,columns,names);
        }
        Choices(LinearLayout parent,int initial,int columns,String... names) {
            LinearLayout row=null;
            for(int i=0;i<names.length;i++) {
                if(i%columns==0) {
                    if(i>0) gap(box,6);
                    row=row();
                    box.addView(row);
                } else gap(row,6);
                int ix=i;
                TextView cell=pad(txt(names[i],14,TEXT,true),4,7);
                cell.setGravity(Gravity.CENTER);
                cell.setMinHeight(dp(44));
                cell.setOnClickListener(v->select(ix));
                cell.setFocusable(true);
                cells.add(cell);
                grow(row,cell);
            }
            select(initial);
            parent.addView(box);
        }
        void select(int selected) {
            index=selected;
            for(int i=0;i<cells.size();i++) {
                TextView v=cells.get(i);
                boolean on=i==selected;
                v.setSelected(on);
                v.setTextColor(on?GOLD:TEXT);
                v.setBackground(round(on?(GOLD & 0x00ffffff)|0x1e000000:CARD,10,on?GOLD:BORDER));
            }
            if(changed!=null) changed.accept(selected);
        }
    }
}
