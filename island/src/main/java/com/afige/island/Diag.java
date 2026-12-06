package com.afige.island;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 通知监听的实时自检数据（显示在设置页，便于定位问题） */
public class Diag {
    public static volatile boolean connected = false;
    public static volatile int count = 0;
    public static volatile String lastPkg = "-";
    public static volatile String lastTime = "-";
    public static volatile String lastReason = "-";
    public static volatile int taps = 0;
    public static volatile String channel = "-";
    public static volatile String lastTap = "-";

    public static void onTap() {
        taps++;
        lastTap = new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date());
    }

    public static void onEvent(String pkg, String reason) {
        count++;
        lastPkg = pkg;
        lastTime = new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date());
        lastReason = reason;
    }
}
