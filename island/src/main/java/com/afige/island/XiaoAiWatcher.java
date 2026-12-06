package com.afige.island;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * 监听「超级小爱」界面是否出现：
 * 出现 → 通知灵动岛显示彩色边；离开 → 关闭。
 * 带 1.2 秒延迟复查与最小显示时长，避免事件抖动导致光晕闪一下就没。
 */
public class XiaoAiWatcher extends AccessibilityService {

    /** 无障碍服务实例：灵动岛借它来画「无障碍覆盖层」（可覆盖状态栏且能接收触摸） */
    private static volatile XiaoAiWatcher instance;

    public static android.view.WindowManager hostWindowManager() {
        XiaoAiWatcher svc = instance;
        return svc == null ? null
                : (android.view.WindowManager) svc.getSystemService(WINDOW_SERVICE);
    }

    private static final String XIAOAI_PKG = "com.miui.voiceassist";

    /** 超级小爱/小爱可能出现在这些包名下（HyperOS 上是 com.miui.voiceassistProxy） */
    private static boolean isXiaoAiPkg(CharSequence pkg) {
        if (pkg == null) return false;
        String p = pkg.toString();
        return p.startsWith("com.miui.voiceassist")
                || p.startsWith("com.xiaomi.aia")
                || p.startsWith("com.miui.mibrain")
                || p.equals("com.miui.voiceassistProxy");
    }
    private static final long MIN_SHOW_MS = 700L;
    private static final long RECHECK_DELAY_MS = 500L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean active = false;
    private long shownAt = 0L;
    private String lastOtherActivityPkg = null;
    private long lastOtherActivityAt = 0L;

    private final Runnable hideCheck = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            long elapsed = System.currentTimeMillis() - shownAt;
            if (elapsed < MIN_SHOW_MS) {
                handler.postDelayed(this, MIN_SHOW_MS - elapsed);
                return;
            }
            Boolean stillThere = hasXiaoAiWindow();
            if (stillThere == null) {
                // 窗口列表拿不到时，用"是否有别的应用切到前台"来兜底
                boolean otherApp = lastOtherActivityPkg != null
                        && System.currentTimeMillis() - lastOtherActivityAt < 3000
                        && !isXiaoAiPkg(lastOtherActivityPkg)
                        && !getPackageName().equals(lastOtherActivityPkg);
                if (!otherApp) {
                    handler.postDelayed(this, MIN_SHOW_MS);
                    return;
                }
                stillThere = false;
            }
            if (!stillThere) {
                active = false;
                IslandBus.xiaoAi(false);
            }
        }
    };

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            Boolean there = hasXiaoAiWindow();
            if (Boolean.TRUE.equals(there) && !active) {
                active = true;
                shownAt = System.currentTimeMillis();
                IslandBus.xiaoAi(true);
            } else if (Boolean.FALSE.equals(there) && active
                    && System.currentTimeMillis() - shownAt >= MIN_SHOW_MS) {
                active = false;
                IslandBus.xiaoAi(false);
            }
            handler.postDelayed(this, 700);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        IslandBus.onA11yReady();
        active = false;
        IslandBus.xiaoAi(false);
        handler.removeCallbacks(pollTask);
        handler.postDelayed(pollTask, 700);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }
        CharSequence pkg = event.getPackageName();
        boolean fromXiaoAi = isXiaoAiPkg(pkg);

        if (fromXiaoAi) {
            if (!active) {
                active = true;
                shownAt = System.currentTimeMillis();
                IslandBus.xiaoAi(true);
            }
            handler.removeCallbacks(hideCheck);
            return;
        }

        if (!active) {
            return;
        }
        // 只有「其他应用切换了界面」才可能代表离开小爱，避免系统窗口事件误伤
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (pkg != null && event.getClassName() != null) {
                lastOtherActivityPkg = pkg.toString();
                lastOtherActivityAt = System.currentTimeMillis();
            }
            handler.removeCallbacks(hideCheck);
            handler.postDelayed(hideCheck, RECHECK_DELAY_MS);
        }
    }

    /** 无障碍截屏（API 30+），失败回调 null */
    public static void captureScreen(final java.util.function.Consumer<android.graphics.Bitmap> cb) {
        final XiaoAiWatcher svc = instance;
        if (svc == null || android.os.Build.VERSION.SDK_INT < 30) {
            cb.accept(null);
            return;
        }
        try {
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, svc.getMainExecutor(),
                    new android.accessibilityservice.AccessibilityService.TakeScreenshotCallback() {
                        @Override
                        public void onSuccess(
                                android.accessibilityservice.AccessibilityService.ScreenshotResult r) {
                            android.graphics.Bitmap out = null;
                            try {
                                android.graphics.Bitmap hw = android.graphics.Bitmap.wrapHardwareBuffer(
                                        r.getHardwareBuffer(), r.getColorSpace());
                                if (hw != null) {
                                    out = hw.copy(android.graphics.Bitmap.Config.ARGB_8888, false);
                                }
                            } catch (Throwable ignored) {
                            }
                            cb.accept(out);
                        }

                        @Override
                        public void onFailure(int errorCode) {
                            cb.accept(null);
                        }
                    });
        } catch (Throwable t) {
            cb.accept(null);
        }
    }

    /** 小爱输入条在屏幕上的位置（取不到时返回 null） */
    public static android.graphics.Rect xiaoAiBarBounds() {
        XiaoAiWatcher svc = instance;
        if (svc == null) return null;
        try {
            AccessibilityNodeInfo root = svc.getRootInActiveWindow();
            if (root != null && isXiaoAiPkg(root.getPackageName())) {
                android.graphics.Rect r = findBarBounds(root, 0);
                if (r != null) return r;
            }
            java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws = svc.getWindows();
            if (ws != null) {
                for (android.view.accessibility.AccessibilityWindowInfo win : ws) {
                    AccessibilityNodeInfo n = win.getRoot();
                    if (n != null && isXiaoAiPkg(n.getPackageName())) {
                        android.graphics.Rect nr = findBarBounds(n, 0);
                        if (plausibleBar(nr)) return nr;
                        android.graphics.Rect r = new android.graphics.Rect();
                        win.getBoundsInScreen(r);
                        if (plausibleBar(r)) return r;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean plausibleBar(android.graphics.Rect r) {
        if (r == null || r.width() <= 0 || r.height() <= 0) return false;
        int sw = android.content.res.Resources.getSystem().getDisplayMetrics().widthPixels;
        int sh = android.content.res.Resources.getSystem().getDisplayMetrics().heightPixels;
        if (r.height() < dpStatic(30) || r.height() > dpStatic(120)) return false;
        if (r.width() < dpStatic(120) || r.width() > sw * 0.98f) return false;
        // 只认上半屏（小爱胶囊在顶部，底部是键盘里的“问一问小爱”）
        return r.top >= 0 && r.bottom < sh * 0.45f;
    }

    private static int dpStatic(int v) {
        return Math.round(android.content.res.Resources.getSystem().getDisplayMetrics().density * v);
    }

    private static android.graphics.Rect findBarBounds(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 14) return null;
        CharSequence text = node.getText();
        CharSequence cls = node.getClassName();
        boolean hit = text != null && text.toString().contains("等待输入");
        boolean edit = cls != null && cls.toString().contains("EditText")
                && text != null && text.toString().contains("问一问小爱");
        if (hit || edit) {
            android.graphics.Rect r = new android.graphics.Rect();
            node.getBoundsInScreen(r);
            android.view.accessibility.AccessibilityNodeInfo p = node.getParent();
            if (p != null) {
                android.graphics.Rect pr = new android.graphics.Rect();
                p.getBoundsInScreen(pr);
                if (plausibleBar(pr)) return pr;
            }
            if (plausibleBar(r)) return r;
        }
        int n = node.getChildCount();
        for (int i = 0; i < n; i++) {
            android.graphics.Rect r = findBarBounds(node.getChild(i), depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    /** true=还在，false=已离开，null=无法判断 */
    private Boolean hasXiaoAiWindow() {
        try {
            // 1) 当前焦点窗口就是小爱 → 一定在
            AccessibilityNodeInfo focused = getRootInActiveWindow();
            if (focused != null && isXiaoAiPkg(focused.getPackageName())) {
                return true;
            }
            List<android.view.accessibility.AccessibilityWindowInfo> windows = getWindows();
            if (windows == null || windows.isEmpty()) {
                return null;
            }
            for (android.view.accessibility.AccessibilityWindowInfo w : windows) {
                AccessibilityNodeInfo root = w.getRoot();
                if (root != null && isXiaoAiPkg(root.getPackageName())) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        instance = null;
        handler.removeCallbacks(pollTask);
        handler.removeCallbacks(hideCheck);
        IslandBus.xiaoAi(false);
        // 被系统关掉：立刻用 Shizuku 尝试写回
        try {
            final android.content.Context app = getApplicationContext();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Thread.sleep(1500);
                        if (!AccHelper.isEnabled(app)) {
                            ShizukuHelper.init(null);
                            AccHelper.enableViaShizuku(app);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
