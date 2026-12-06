package com.afige.island;

import android.app.Application;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** 进程级崩溃兜底：任何未捕获异常都写到手机存储，方便排查 */
public class IslandApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    File dir = new File("/sdcard/Download/AFIGE");
                    if (!dir.exists()) dir.mkdirs();
                    File f = new File(dir, "glass-crash.txt");
                    FileOutputStream fos = new FileOutputStream(f, false);
                    fos.write(("thread=" + t.getName() + "\n" + sw).getBytes("UTF-8"));
                    fos.close();
                } catch (Throwable ignored) {
                }
                if (prev != null) {
                    prev.uncaughtException(t, e);
                }
            }
        });
    }
}
