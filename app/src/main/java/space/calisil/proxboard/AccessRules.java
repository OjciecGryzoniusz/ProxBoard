package space.calisil.proxboard;

/** Local lock policy. Server authorization is checked separately on every connection. */
final class AccessRules {
    private AccessRules() {}
    static boolean valid(String digits) { return digits!=null && digits.matches("[0-9]{6,12}"); }
    static boolean fresh(long age) { return age>=0 && age<120*60_000L; }
    static long penalty(int errors) {
        return errors<5 ? 0 : 30_000L << Math.min(5,(errors-5)/2);
    }
    static int remaining(long until,long now) {
        return (int)Math.max(0,Math.min(960,(until-now+999)/1000));
    }
}
