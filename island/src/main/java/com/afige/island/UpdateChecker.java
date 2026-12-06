package com.afige.island;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 检查更新：登录蓝奏云目录（带提取码）→ 解析最新 APK 文件名里的版本号 → 与本地 versionName 比较。
 */
public class UpdateChecker {

    private static final String PAGE = "https://wwr.lanzoui.com/b019wag5sd";
    /** 官网直链更新源（可选）：{"version":"3.3.12","url":"https://.../AFIGE灵动岛3.3.12.apk"} */
    private static final String JSON_URL = "https://afigeldd.netlify.app/update.json";
    private static final String PWD = "6j0k";
    private static final String UA = "Mozilla/5.0 (Linux; Android 14)";

    public interface Callback {
        void onResult(String latest, boolean newer, String error, String pageUrl);
    }

    public static void check(final Context ctx, final Callback cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String latest = null, err = null, page = null;
                try {
                    String[] j = fetchJson();
                    if (j != null) {
                        latest = j[0];
                        page = j[1];
                    }
                } catch (Throwable ignored) {
                }
                if (latest == null) try {
                    String[] r = fetchLatest();
                    if (r != null) {
                        latest = r[0];
                        page = r[1];
                    }
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName();
                }
                final String fLatest = latest, fErr = err, fPage = page;
                boolean newer = false;
                try {
                    String cur = ctx.getPackageManager()
                            .getPackageInfo(ctx.getPackageName(), 0).versionName;
                    newer = fLatest != null && compare(fLatest, cur) > 0;
                } catch (Throwable ignored) {
                }
                final boolean fNewer = newer;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(fLatest, fNewer, fErr, fPage);
                    }
                });
            }
        }).start();
    }

    /** 读官网 update.json：{版本号, APK 直链} */
    private static String[] fetchJson() throws Exception {
        String body = get(JSON_URL);
        if (body == null || !body.contains("version")) return null;
        String ver = find(body, "\"version\"\\s*:\\s*\"([0-9.]+)\"");
        String url = find(body, "\"url\"\\s*:\\s*\"([^\"]+)\"");
        if (ver == null || url == null) return null;
        return new String[]{ver, url};
    }

    /** 抓目录并返回 {最大版本号, 该文件页地址}，失败返回 null */
    private static String[] fetchLatest() throws Exception {
        String html = get(PAGE);
        // 蓝奏云每次请求的变量名是随机的（如 ibar59/_h9372），先取 data 里的变量名再取值
        String tName = find(html, "'t'\\s*:\\s*([A-Za-z0-9_]+)");
        String kName = find(html, "'k'\\s*:\\s*([A-Za-z0-9_]+)");
        String t = tName == null ? null : find(html, "var\\s+" + tName + "\\s*=\\s*'([^']+)'");
        String k = kName == null ? null : find(html, "var\\s+" + kName + "\\s*=\\s*'([^']+)'");
        String uid = find(html, "'uid'\\s*:\\s*'(\\d+)'");
        String puid = find(html, "'puid'\\s*:\\s*'([^']+)'");
        String fid = find(html, "'fid'\\s*:\\s*(\\d+)");
        if (fid == null) {
            fid = find(html, "file=(\\d+)");
        }
        if (t == null || k == null || uid == null || puid == null || fid == null) {
            return null;
        }
        String body = "lx=2&fid=" + enc(fid) + "&uid=" + enc(uid) + "&puid=" + enc(puid)
                + "&pg=1&rep=0&t=" + enc(t) + "&k=" + enc(k) + "&up=1&ls=1&pwd=" + enc(PWD);
        String json = post("https://wwr.lanzoui.com/filemoreajax.php?file=" + fid, body);

        JSONObject o = new JSONObject(json);
        JSONArray arr = o.optJSONArray("text");
        String best = null, bestId = null;
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.getJSONObject(i);
                String name = it.optString("name_all", "");
                String id = it.optString("id", "");
                Matcher m = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(name);
                if (m.find()) {
                    String v = m.group(1) + "." + m.group(2) + "." + m.group(3);
                    if (best == null || compare(v, best) > 0) {
                        best = v;
                        bestId = id; // 必须保留 ?webpage= 令牌，否则文件页要密码
                    }
                }
            }
        }
        if (best == null) return null;
        return new String[]{best, "https://wwr.lanzoui.com/" + bestId};
    }

    private static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int vi = i < x.length ? Integer.parseInt(x[i]) : 0;
            int wi = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (vi != wi) return vi - wi;
        }
        return 0;
    }

    private static String find(String s, String re) {
        Matcher m = Pattern.compile(re).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String enc(String s) throws Exception {
        return URLEncoder.encode(s, "UTF-8");
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("Pragma", "no-cache");
        InputStream in = c.getInputStream();
        return read(in);
    }

    private static String post(String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setRequestProperty("Pragma", "no-cache");
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        c.setRequestProperty("Referer", PAGE);
        OutputStream os = c.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.close();
        return read(c.getInputStream());
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toString("UTF-8");
    }
}
