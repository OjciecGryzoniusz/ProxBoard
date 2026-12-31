package space.calisil.proxboard;

import java.util.*;

/** One immutable review and its matching request. */
abstract class Plan {
    final String method, path, title, summary;
    final boolean risk;
    final Map<String,String> params;

    Plan(String method,String path,String title,String summary,boolean risk,Map<String,String> params) {
        this.method=method;
        this.path=path;
        this.title=title;
        this.summary=summary;
        this.risk=risk;
        this.params=Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    abstract String target();
    final boolean removing() { return "DELETE".equals(method); }
}
