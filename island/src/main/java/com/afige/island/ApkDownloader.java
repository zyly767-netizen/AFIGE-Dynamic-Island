package com.afige.island;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;

/**
 * 自动下载更新：用 WebView 打开蓝奏云文件页，等它自己算出直链，
 * 通过 DownloadListener 抓到地址，再带 Cookie/UA 下载到 Download/AFIGE/。
 */
public class ApkDownloader {

    public interface Cb {
        void onDone(Uri uri, String name, String error);
    }

    /** 直接下载给定直链（官网 update.json 的 url） */
    public static void startDirect(final Activity act, final String directUrl, final String version,
                                   final Cb cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                Uri uri = null;
                String name = "AFIGE灵动岛" + version + ".apk";
                try {
                    String ua = "Mozilla/5.0 (Linux; Android 14)";
                    uri = fetchValidated(act, directUrl, ua, null, name);
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ":" + t.getMessage());
                }
                final Uri fUri = uri;
                final String fErr = err;
                final String fName = name;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onDone(fUri, fName, fErr);
                    }
                });
            }
        }).start();
    }

    /** 纯 HTTP 解析：文件页(带 webpage 令牌) → /tp 中转页 → 拼出 CDN 直链 → 下载 */
    public static void start(final Activity act, final String filePageUrl, final String version,
                             final Cb cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                Uri uri = null;
                String name = "AFIGE灵动岛" + version + ".apk";
                try {
                    String ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
                            + "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";
                    String html = httpGet(filePageUrl, ua, null, null);
                    String tp = find(html, "link\\.href = '([^']+)'");
                    if (tp == null) throw new Exception("no-tp");
                    String tpUrl = tp.startsWith("http") ? tp : "https://wwr.lanzoui.com" + tp;
                    String page = httpGet(tpUrl, ua, null, filePageUrl);
                    String dom = find(page, "vkjxld = '([^']+)'");
                    String id = find(page, "hyggid = '([^']+)'");
                    if (dom == null || id == null) {
                        // 老结构：apifile2 + sign
                        String sign = find(page, "var vidksek = '([^']+)'");
                        String api = find(page, "url : '(https://apifile2\\.woozooo\\.com/ajaxfile\\.php\\?file=\\d+)'");
                        if (sign == null || api == null) throw new Exception("no-link");
                        String body = "action=downprocess&sign=" + java.net.URLEncoder.encode(sign, "UTF-8")
                                + "&p=&kd=1";
                        String json = httpPost(api, body, ua, tpUrl);
                        String d = find(json, "\"dom\":\"([^\"]+)\"");
                        String u = find(json, "\"url\":\"([^\"]+)\"");
                        if (d == null || u == null) throw new Exception("api-denied");
                        dom = d.replace("\\/", "/");
                        id = "/file/" + u.replace("\\/", "/");
                    }
                    String direct = dom + id;
                    uri = fetchValidated(act, direct, ua,
                            CookieManager.getInstance().getCookie("https://wwr.lanzoui.com"), name);
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ":" + t.getMessage());
                }
                final Uri fUri = uri;
                final String fErr = err;
                final String fName = name;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onDone(fUri, fName, fErr);
                    }
                });
            }
        }).start();
    }

    private static String httpGet(String url, String ua, String cookie, String referer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", ua);
        if (cookie != null) c.setRequestProperty("Cookie", cookie);
        if (referer != null) c.setRequestProperty("Referer", referer);
        return read(c.getInputStream());
    }

    private static String httpPost(String url, String body, String ua, String referer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        c.setRequestProperty("Referer", referer);
        OutputStream os = c.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.close();
        return read(c.getInputStream());
    }

    private static String find(String s, String re) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(re).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String read(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toString("UTF-8");
    }

    private static String q(String s) {
        return "'" + s.replace("'", "") + "'";
    }

    private static void startFetch(final Activity act, final String url, final String version,
                                   final Cb cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        final String ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";
        final String cookie = CookieManager.getInstance().getCookie("https://wwr.lanzoui.com");
        final String name = "AFIGE灵动岛" + version + ".apk";
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                Uri uri = null;
                try {
                    uri = fetchToDownloads(act, url, ua, cookie, name);
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName();
                }
                final Uri fUri = uri;
                final String fErr = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onDone(fUri, name, fErr);
                    }
                });
            }
        }).start();
    }

    /** 下载到 cache 并校验（ZIP 魔数 + PackageManager 解析），通过后再拷到下载目录 */
    private static Uri fetchValidated(Context ctx, String url, String ua, String cookie,
                                      String name) throws Exception {
        java.io.File cache = new java.io.File(ctx.getCacheDir(), "update.apk");
        if (cache.exists()) cache.delete();

        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", ua);
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        c.setRequestProperty("Referer", "https://wwr.lanzoui.com/");

        String type = c.getContentType();
        if (type != null && type.toLowerCase().contains("text/html")) {
            throw new Exception("html-response");
        }
        InputStream in = c.getInputStream();
        java.io.FileOutputStream fos = new java.io.FileOutputStream(cache);
        byte[] buf = new byte[65536];
        long total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            if (total == 0 && (buf[0] != 'P' || buf[1] != 'K')) {
                fos.close();
                in.close();
                throw new Exception("not-apk");
            }
            fos.write(buf, 0, n);
            total += n;
        }
        fos.close();
        in.close();
        if (total < 1024 * 512) {
            throw new Exception("too-small(" + total + ")");
        }
        android.content.pm.PackageInfo pi = ctx.getPackageManager()
                .getPackageArchiveInfo(cache.getAbsolutePath(), 0);
        if (pi == null) {
            throw new Exception("apk-invalid");
        }

        // 通过校验后再写进 Download/AFIGE 留档
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS + "/AFIGE");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri != null) {
            OutputStream os = ctx.getContentResolver().openOutputStream(uri);
            java.io.FileInputStream fis = new java.io.FileInputStream(cache);
            int m;
            while ((m = fis.read(buf)) > 0) os.write(buf, 0, m);
            os.close();
            fis.close();
            v.clear();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            ctx.getContentResolver().update(uri, v, null, null);
        }
        return uri;
    }

    private static Uri fetchToDownloads(Context ctx, String url, String ua, String cookie,
                                        String name) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", ua);
        if (cookie != null && !cookie.isEmpty()) {
            c.setRequestProperty("Cookie", cookie);
        }
        c.setRequestProperty("Referer", "https://wwr.lanzoui.com/");

        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS + "/AFIGE");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new Exception("insert failed");

        InputStream in = c.getInputStream();
        OutputStream os = ctx.getContentResolver().openOutputStream(uri);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) {
            os.write(buf, 0, n);
        }
        os.close();
        in.close();

        v.clear();
        v.put(MediaStore.MediaColumns.IS_PENDING, 0);
        ctx.getContentResolver().update(uri, v, null, null);
        return uri;
    }

    /** 唤起系统安装程序：优先用已校验的 cache 文件（FileProvider 授权） */
    public static void install(Context ctx, Uri fallback) {
        Uri target = fallback;
        try {
            java.io.File cache = new java.io.File(ctx.getCacheDir(), "update.apk");
            if (cache.exists()) {
                target = androidx.core.content.FileProvider.getUriForFile(ctx,
                        ctx.getPackageName() + ".fileprovider", cache);
            }
        } catch (Throwable ignored) {
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(target, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }
}
