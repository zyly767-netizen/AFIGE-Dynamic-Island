package com.afige.island;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 歌词：用网易云公开接口按「歌名 歌手」搜索，再取 LRC，按播放进度取当前行。
 */
public class LyricsFetcher {

    public interface Callback {
        void onLine(String line);
    }

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static String cachedKey = null;
    private static long[] times = new long[0];
    private static String[] lines = new String[0];

    public static void fetchLine(final String title, final String artist,
                                 final long positionMs, final Callback cb) {
        final String key = title + "|" + artist;
        if (key.equals(cachedKey) && lines.length > 0) {
            cb.onLine(lineAt(positionMs));
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String lrc = loadLrc(title, artist);
                    if (lrc != null) {
                        parse(lrc);
                        cachedKey = key;
                    }
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onLine(lineAt(positionMs));
                        }
                    });
                } catch (Throwable ignored) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onLine(null);
                        }
                    });
                }
            }
        }).start();
    }

    private static String lineAt(long pos) {
        if (lines.length == 0) {
            return null;
        }
        String out = null;
        for (int i = 0; i < times.length; i++) {
            if (times[i] <= pos) {
                out = lines[i];
            } else {
                break;
            }
        }
        return out;
    }

    private static String loadLrc(String title, String artist) throws Exception {
        String q = URLEncoder.encode(title + " " + artist, "UTF-8");
        String searchUrl = "https://music.163.com/api/search/get/web?s=" + q + "&type=1&limit=1";
        String json = get(searchUrl);
        if (json == null) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\"id\"\\s*:\\s*(\\d+),").matcher(json);
        if (!m.find()) {
            return null;
        }
        String id = m.group(1);
        String lyricJson = get("https://music.163.com/api/song/lyric?id=" + id
                + "&lv=-1&kv=-1&tv=-1");
        if (lyricJson == null) {
            return null;
        }
        java.util.regex.Matcher lm = java.util.regex.Pattern
                .compile("\"lyric\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"", java.util.regex.Pattern.DOTALL)
                .matcher(lyricJson);
        if (!lm.find()) {
            return null;
        }
        return lm.group(1).replace("\\n", "\n").replace("\\\"", "\"");
    }

    private static void parse(String lrc) {
        List<Long> t = new ArrayList<>();
        List<String> l = new ArrayList<>();
        for (String raw : lrc.split("\n")) {
            String line = raw.trim();
            if (!line.startsWith("[")) {
                continue;
            }
            int close = line.indexOf(']');
            if (close < 0) {
                continue;
            }
            String stamp = line.substring(1, close);
            String text = line.substring(close + 1).trim();
            if (text.isEmpty()) {
                continue;
            }
            try {
                String[] p = stamp.split(":");
                if (p.length < 2) {
                    continue;
                }
                long ms = (long) (Double.parseDouble(p[0]) * 60000
                        + Double.parseDouble(p[1]) * 1000);
                t.add(ms);
                l.add(text);
            } catch (Throwable ignored) {
            }
        }
        times = new long[t.size()];
        lines = new String[l.size()];
        for (int i = 0; i < t.size(); i++) {
            times[i] = t.get(i);
            lines[i] = l.get(i);
        }
    }

    private static String get(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        c.setRequestProperty("Referer", "https://music.163.com/");
        if (c.getResponseCode() != 200) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            sb.append(line).append('\n');
        }
        r.close();
        c.disconnect();
        return sb.toString();
    }
}
