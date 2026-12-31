package space.calisil.proxboard;

import java.util.Locale;
import java.util.function.IntFunction;

/** The text provider belongs to an application configuration context, never an Activity. */
final class Lang {
    private static volatile Lang current;
    final Locale locale;
    private final IntFunction<String> strings;
    private Lang(String code,IntFunction<String> strings) {
        this.locale="en".equals(code)?Locale.US:Locale.forLanguageTag("pl-PL");
        this.strings=strings;
    }
    static void use(String code,IntFunction<String> strings) { current=new Lang(code,strings); }
    static String s(int id) { return current.strings.apply(id); }
    static Locale locale() { return current.locale; }
    static boolean english() { return "en".equals(locale().getLanguage()); }
    static String decimal(String s) { return english()?s:s.replace('.',','); }
}
