package space.calisil.proxboard;

import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** The public feed uses platform TLS and no PVE cookie, certificate exception or server address. */
final class ReleaseFeed {
    private ReleaseFeed() {}

    static final class Status extends IOException {
        final int code;
        Status(int code) { this.code=code; }
    }

    static Release latest() throws Exception {
        HttpsURLConnection http=(HttpsURLConnection)new URL(Release.API).openConnection();
        try {
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(6500);
            http.setReadTimeout(10000);
            http.setRequestProperty("Accept","application/vnd.github+json");
            http.setRequestProperty("User-Agent","ProxBoard-Android");
            int status=http.getResponseCode();
            if (status!=200) throw new Status(status);
            try (InputStream input=http.getInputStream()) {
                return parse(new String(PveClient.read(input,512*1024), StandardCharsets.UTF_8));
            }
        } finally { http.disconnect(); }
    }

    static Release parse(String response) throws JSONException {
        JSONObject data=new JSONObject(response);
        if(data.getBoolean("draft") || data.getBoolean("prerelease")) throw new JSONException("Not stable");
        String tag=data.getString("tag_name");
        String filename="ProxBoard-"+Release.versionOf(tag)+".apk";
        String link=null;
        JSONArray assets=data.getJSONArray("assets");
        for(int i=0;i<assets.length();i++) {
            JSONObject asset=assets.optJSONObject(i);
            if (asset!=null && filename.equals(asset.optString("name"))
                    && "uploaded".equals(asset.optString("state")) && asset.optLong("size")>0) {
                link=asset.optString("browser_download_url");
                break;
            }
        }
        String notes=data.isNull("body")?"":data.optString("body").trim();
        if (notes.length()>3000) notes=notes.substring(0,2999)+"…";
        return new Release(tag,notes,link);
    }

    static String message(Exception ex) {
        if (ex instanceof Status) {
            int status=((Status)ex).code;
            if (status==404) return Lang.s(R.string.github_has_not_returned_a_public);
            if (status==403 || status==429) return Lang.s(R.string.github_rate_limit_reached_try_again);
            return Lang.s(R.string.github_returned_http)+status+".";
        }
        if (ex instanceof IOException) return Lang.s(R.string.unable_to_connect_to_github_check);
        return Lang.s(R.string.could_not_read_github_release_information);
    }
}
