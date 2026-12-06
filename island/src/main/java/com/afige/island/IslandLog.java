package com.afige.island;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 简易运行日志：写到应用私有目录，可在 App 里一键导出 */
public class IslandLog {

    private static final String FILE = "island.log";

    public static void log(Context context, String message) {
        try {
            File dir = context.getExternalFilesDir("logs");
            if (dir == null) {
                return;
            }
            if (!dir.exists() && !dir.mkdirs()) {
                return;
            }
            String time = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)
                    .format(new Date());
            File file = new File(dir, FILE);
            FileOutputStream fos = new FileOutputStream(file, true);
            fos.write((time + " " + message + "\n").getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    public static String read(Context context) {
        try {
            File dir = context.getExternalFilesDir("logs");
            if (dir == null) {
                return "";
            }
            File file = new File(dir, FILE);
            if (!file.exists()) {
                return "";
            }
            byte[] buf = new byte[(int) file.length()];
            java.io.FileInputStream fis = new java.io.FileInputStream(file);
            int read = fis.read(buf);
            fis.close();
            return read > 0 ? new String(buf, 0, read, "UTF-8") : "";
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context context) {
        try {
            File dir = context.getExternalFilesDir("logs");
            if (dir != null) {
                File file = new File(dir, FILE);
                if (file.exists()) {
                    file.delete();
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
