package space.calisil.proxboard;

import android.view.Gravity;
import android.widget.*;
import java.util.function.Consumer;

/** Both names use their native spelling, including when a user needs to undo a selection. */
final class Languages extends Ui {
    private final MainActivity host;
    Languages(MainActivity host) { super(host); this.host=host; }

    void welcome() {
        ScrollView root=new ScrollView(a);
        root.setBackgroundColor(BG);
        root.setFillViewport(true);
        LinearLayout wrap=pad(col(),18,22);
        wrap.setGravity(Gravity.CENTER);
        root.addView(wrap);
        LinearLayout card=pad(col(),width()<435?18:28,28);
        card.setBackground(round(PANEL,20,BORDER));
        card.addView(brand(38));
        gap(card,27);
        card.addView(txt("Wybierz język",26,TEXT,true));
        gap(card,4);
        card.addView(txt("Choose your language",19,MUTED,false));
        gap(card,22);
        for(String code:new String[]{"pl","en"}) {
            LinearLayout row=pad(row(),16,14);
            TextView mark=pad(txt(code.toUpperCase(java.util.Locale.ROOT),13,GOLD,true),9,7);
            mark.setBackground(round((GOLD & 0x00ffffff)|0x20000000,9,0));
            row.addView(mark);gap(row,14);
            grow(row,txt("pl".equals(code)?"Polski":"English",18,TEXT,true));
            ImageView arrow=symbol(Art.CHEVRON,GOLD,null);
            arrow.setRotation(90);add(row,arrow,22,22,0);
            press(row,CARD,12,BORDER,()->host.startLanguage(code));
            card.addView(row);gap(card,10);
        }
        gap(card,6);
        card.addView(small("Język możesz zmienić w ustawieniach."));
        gap(card,4);
        card.addView(small("You can change this later in Settings."));
        add(wrap,card,Math.min(width()-36,455),AUTO,0);
        host.content(root,false);
    }

    LinearLayout selector(Consumer<String> onSelect) {
        LinearLayout choices=row();
        TextView pl=button("Polski",!Lang.english(),()->{});
        TextView en=button("English",Lang.english(),()->{});
        grow(choices,pl);gap(choices,8);grow(choices,en);
        for(TextView v:new TextView[]{pl,en}) {
            v.setSelected((v==en)==Lang.english());
            v.setOnClickListener(clicked->{
                for(TextView opt:new TextView[]{pl,en}) {
                    opt.setSelected(opt==v);
                    opt.setTextColor(opt==v?BG:TEXT);
                    opt.setBackground(round(opt==v?GOLD:BORDER,12,0));
                }
                onSelect.accept(v==en?"en":"pl");
            });
        }
        return choices;
    }
}
