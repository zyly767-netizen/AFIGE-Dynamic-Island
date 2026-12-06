package com.afige.island;

/** 通知监听服务与悬浮窗服务之间的简单通道（同进程） */
public class IslandBus {

    /** 最近一条通知的点击意图（点岛时直接进入通知所在页面） */
    private static volatile android.app.PendingIntent lastAction = null;

    public static void setAction(android.app.PendingIntent pi) {
        lastAction = pi;
    }

    public static android.app.PendingIntent action() {
        return lastAction;
    }

    public static void clearAction() {
        lastAction = null;
    }


    /** 当前正在播放的音乐应用（音乐岛优先级最高） */
    private static volatile String musicPkg = null;

    public static void setMusic(String pkg) {
        musicPkg = pkg;
    }

    public static void clearMusic(String pkg) {
        if (pkg == null || pkg.equals(musicPkg)) {
            musicPkg = null;
        }
    }

    public static boolean hasMusic() {
        return musicPkg != null;
    }

    public static String musicPackage() {
        return musicPkg;
    }

    static IslandService service;

    static void xiaoAi(boolean on) {
        if (service != null) {
            service.setXiaoAiActive(on);
        }
    }

    static volatile String pendingPkg;
    static volatile String pendingTitle;
    static volatile String pendingText;
    static volatile long pendingAt;

    static void showArt(String pkg, String title, String text,
                        android.graphics.Bitmap art) {
        IslandService svc = service;
        if (svc != null) {
            svc.showNotificationArt(pkg, title, text, art);
        }
    }

    static void pauseMusic() {
        IslandService svc = service;
        if (svc != null) {
            svc.collapseMusic();
        }
    }

    static void show(String pkg, String title, String text) {
        // 先缓存，服务不在时等服务起来再显示
        pendingPkg = pkg;
        pendingTitle = title;
        pendingText = text;
        pendingAt = System.currentTimeMillis();
        if (service != null) {
            service.showNotification(pkg, title, text);
        }
    }

    /** 服务启动/重建后把缓存的通知补显示出来（10 秒内的） */
    static void flush() {
        if (service == null || pendingPkg == null) {
            return;
        }
        if (System.currentTimeMillis() - pendingAt > 10_000L) {
            return;
        }
        String pkg = pendingPkg;
        String title = pendingTitle;
        String text = pendingText;
        pendingPkg = null;
        service.showNotification(pkg, title, text);
    }

    /** 无障碍服务就绪：让灵动岛改用无障碍覆盖层重画 */
    public static void onA11yReady() {
        IslandService svc = IslandBus.service;
        if (svc != null) {
            svc.rebuildOverlay();
        }
    }
}
