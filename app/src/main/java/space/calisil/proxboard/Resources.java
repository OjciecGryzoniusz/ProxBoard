package space.calisil.proxboard;

import org.json.*;
import java.util.*;

final class Resources {
    static Cluster parse(JSONArray raw) throws JSONException {
        List<Cluster.Item> items = new ArrayList<>();
        for (int i = 0; i < raw.length(); i++) {
            JSONObject obj = raw.getJSONObject(i);
            String type = obj.optString("type"), node = obj.optString("node");
            if (obj.optInt("template", 0) == 1 || obj.optBoolean("template")) continue;
            int id = obj.optInt("vmid", -1);
            String name = type.equals("node") ? node :
                    obj.optString(type.equals("storage") ? "storage" : "name", "");
            if (name.isEmpty() || "null".equals(name)) name = (type.equals("lxc") ? "CT " : "VM ") + id;
            items.add(new Cluster.Item(type, node, name, id, obj.optString("status", "unknown"),
                    obj.optInt("shared", 0) == 1 || obj.optBoolean("shared"),
                    obj.optDouble("cpu", -1), obj.optLong("maxcpu", -1),
                    obj.optLong("mem", -1), obj.optLong("maxmem", -1),
                    obj.optLong("disk", -1), obj.optLong("maxdisk", -1), obj.optLong("uptime", -1),
                    obj.optString("tags", "")));
        }
        return new Cluster(items);
    }

    static String model(JSONObject status) {
        JSONObject cpu = status == null ? null : status.optJSONObject("cpuinfo");
        if (cpu == null) return "";
        return cpu.optString("model").replace("(R)", "").replace("(TM)", "").replaceAll("\\s+", " ").trim();
    }
    static String load(JSONObject status) {
        JSONArray values = status == null ? null : status.optJSONArray("loadavg");
        return values == null ? "—" : values.optString(0) + "  /  " + values.optString(1) + "  /  " + values.optString(2);
    }
}
