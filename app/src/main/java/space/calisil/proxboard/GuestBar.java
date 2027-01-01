package space.calisil.proxboard;

import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import static space.calisil.proxboard.Lang.s;

final class GuestBar extends Ui {
    final EditText search=new EditText(a);
    private final Deck deck;
    private final ImageView clear=symbol(Art.CLOSE,MUTED,s(R.string.clear_search));
    private final ImageView stars=symbol(Art.STAR,MUTED,s(R.string.only_stars));
    private final ImageView sliders=symbol(Art.SETTINGS,TEXT,s(R.string.sort_filter));
    private final TextView label=single(txt("",14,TEXT,true));
    private final TextView active=single(txt("",13,GOLD,true));
    private final LinearLayout sort=row();
    private final boolean detailed;

    GuestBar(MainActivity host,LinearLayout main,int area,Deck deck,Runnable changed,Runnable filters) {
        super(host);
        this.deck=deck;
        detailed=area>=580;
        LinearLayout row=row(), input=row();
        input.setBackground(round(PANEL,13,BORDER));
        add(input,pad(symbol(Art.SEARCH,MUTED,null),9,9),39,40,0);
        search.setTextColor(TEXT);
        search.setBackground(null);
        search.setHintTextColor(MUTED);
        search.setTextSize(15);
        search.setHint(s(area>=555?R.string.search_guests:R.string.search_short));
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v,id,key)->{ hideKeyboard(); return true; });
        search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        search.setText(deck.query);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t,int a,int b,int c) {}
            public void onTextChanged(CharSequence t,int a,int b,int c) {}
            public void afterTextChanged(Editable t) {
                if(!deck.query.contentEquals(t)) {
                    deck.query=t.toString();
                    changed.run();
                }
            }
        });
        pad(search,0,0);
        add(input,search,0,46,1);
        press(clear,PANEL,11,0,()->search.setText(""));
        add(input,pad(clear,12,12),44,44,0);
        add(row,input,0,48,1);
        gap(row,8);
        press(stars,CARD,13,BORDER,()->{deck.onlyStars=!deck.onlyStars;changed.run();});
        add(row,pad(stars,12,12),48,48,0);
        gap(row,8);
        press(sort,CARD,13,BORDER,()->{hideKeyboard();filters.run();});
        add(sort,pad(sliders,12,12),46,46,0);
        if(detailed) grow(sort,pad(label,2,0));
        sort.setContentDescription(s(R.string.sort_filter));
        add(row,sort,detailed?166:48,48,0);
        main.addView(row);
        press(active,BG,8,0,()->{deck.clear();changed.run();});
        active.setGravity(Gravity.CENTER_VERTICAL);
        add(main,active,FILL,42,0);
        update();
    }

    void hideKeyboard() {
        search.clearFocus();
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
    }

    void update() {
        if(!deck.query.contentEquals(search.getText())) search.setText(deck.query);
        clear.setVisibility(deck.query.isEmpty()?View.GONE:View.VISIBLE);
        stars.setImageDrawable(new Art.Symbol(deck.onlyStars?Art.MARKED:Art.STAR,deck.onlyStars?BG:MUTED));
        stars.setSelected(deck.onlyStars);
        stars.setBackground(round(deck.onlyStars?GOLD:CARD,13,deck.onlyStars?GOLD:BORDER));
        List<String> info=new ArrayList<>();
        if(!deck.type.isEmpty()) info.add(deck.type.equals("lxc")?"CT":"VM");
        if(deck.status!=Deck.Status.ANY)
            info.add(s(deck.status==Deck.Status.RUNNING?R.string.running:deck.status==Deck.Status.STOPPED?R.string.off:R.string.other_state));
        if(deck.category!=null) info.add(PanelOptions.category(deck.category));
        String sortName=PanelOptions.orderName(deck.layout);
        boolean filtered=!info.isEmpty();
        label.setText(sortName);
        sliders.setImageDrawable(new Art.Symbol(Art.SETTINGS,filtered?GOLD:TEXT));
        sort.setBackground(round(CARD,13,filtered?GOLD:BORDER));
        sort.setContentDescription(s(R.string.sort_filter)+" · "+sortName);
        if(deck.onlyStars) info.add(s(R.string.only_stars));
        active.setVisibility(info.isEmpty()?View.GONE:View.VISIBLE);
        active.setText("×   "+s(R.string.clear_filters)+"   ·   "+String.join("  ·  ",info));
    }
}
