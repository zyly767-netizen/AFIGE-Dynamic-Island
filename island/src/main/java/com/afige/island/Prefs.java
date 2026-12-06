package com.afige.island;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** 灵动岛的持久化配置 */
public class Prefs {

    private static final String NAME = "island";

    public static final String KEY_X = "x";
    public static final String KEY_Y = "y";
    public static final String KEY_W = "w";
    public static final String KEY_H = "h";
    public static final String KEY_APPS = "apps";
    public static final String KEY_RUNNING = "running";
    public static final String KEY_ALIGN = "align";          // 0=左 1=中 2=右
    public static final String KEY_TEXT_OFFSET = "textOffset"; // 文字独立偏移（dp，正数往右）
    public static final String KEY_ICON_SIDE = "iconSide";     // 0=图标在左 1=图标在右
    public static final String KEY_ICON_OFFSET = "iconOffset"; // 图标独立偏移（dp）
    public static final String KEY_AUTO_CLOSE_RECENT = "autoCloseRecent"; // 退出后自动清任务卡
    public static final String KEY_CANCEL_SYSTEM = "cancelSystem"; // 上岛时关掉系统通知
    public static final String KEY_SIRI_STYLE = "siriStyle"; // Apple智能 玻璃样式（超级小爱）
    public static final String KEY_SIRI_CHECKED = "siriChecked"; // 是否已按小爱存在情况初始化
    public static final String KEY_SIRI_AUTO = "siriAuto"; // 小爱出现时自动显示光晕
    public static final String KEY_POWERSAVE_ISLAND = "powerSaveIsland";
    public static final String KEY_DARK_UI = "darkUi";
    public static final String KEY_UI_STYLE = "uiStyle"; // 0 新版 / 1 旧版科技风
    public static final String KEY_LOCK_POS = "lockPos"; // 固定位置，禁止拖动
    public static final String KEY_THEME_MODE = "themeMode"; // 0 跟随系统 / 1 深色 / 2 浅色
    public static final String KEY_MUSIC_ISLAND = "musicIsland";
    public static final String KEY_VOLUME_ISLAND = "volumeIsland"; // 音乐岛
    public static final String KEY_ISLAND_GLASS = "islandGlass"; // 岛的液态玻璃外观
    public static final String KEY_LANDSCAPE_HIDE = "landscapeHide"; // 横屏时自动隐藏
    public static final String KEY_ALL_APPS = "allApps"; // 全部应用通知上岛（默认关）
    public static final String KEY_ONLY_SELECTED = "onlySelected"; // 旧字段，仅用于迁移
    public static final String KEY_SIRI_UNLOCKED = "siriUnlocked"; // 彩色边是否已通过验证码解锁
    public static final String KEY_ACC_AUTO = "accAuto"; // 无障碍被关掉时自动恢复（需 Shizuku）
    public static final String KEY_CHECK_UPDATE = "checkUpdate";
    public static final String KEY_ACCENT = "accent"; // 0=绿 1=蓝
    public static final String KEY_SHOW_LOCK = "showOnLock"; // 锁屏上也显示灵动岛
    public static final String KEY_APPLE_STYLE = "appleStyle"; // 0=液态玻璃 1=边缘流光 2=双样式
    public static final String KEY_RING_H = "ringHeight";   // Siri 光圈高度（dp），0=自动
    public static final String KEY_RING_W = "ringWidth";    // Siri 光圈宽度（dp），0=自动
    public static final String KEY_RING_DX = "ringDx";       // 水平偏移（dp）
    public static final String KEY_RING_DY = "ringDy";       // 垂直偏移（dp）

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int x(Context c) {
        return get(c).getInt(KEY_X, -1);
    }

    public static int y(Context c) {
        return get(c).getInt(KEY_Y, 60);
    }

    public static int w(Context c) {
        return Math.max(60, Math.min(200, get(c).getInt(KEY_W, 120)));
    }

    public static int h(Context c) {
        return get(c).getInt(KEY_H, 36);
    }

    public static int align(Context c) {
        return get(c).getInt(KEY_ALIGN, 1);
    }

    public static int textOffset(Context c) {
        return get(c).getInt(KEY_TEXT_OFFSET, 0);
    }

    public static boolean autoCloseRecent(Context c) {
        return get(c).getBoolean(KEY_AUTO_CLOSE_RECENT, true);
    }

    public static int iconSide(Context c) {
        return get(c).getInt(KEY_ICON_SIDE, 0);
    }

    public static int iconOffset(Context c) {
        return get(c).getInt(KEY_ICON_OFFSET, 0);
    }

    public static int ringHeight(Context c) {
        return get(c).getInt(KEY_RING_H, 0);
    }

    public static boolean checkUpdate(Context c) {
        return get(c).getBoolean(KEY_CHECK_UPDATE, false);
    }

    public static int accent(Context c) {
        return get(c).getInt(KEY_ACCENT, 0);
    }

    public static boolean showOnLock(Context c) {
        return get(c).getBoolean(KEY_SHOW_LOCK, false);
    }

    public static int appleStyle(Context c) {
        return get(c).getInt(KEY_APPLE_STYLE, 0);
    }

    public static int ringWidth(Context c) {
        return get(c).getInt(KEY_RING_W, 0);
    }

    public static int ringDx(Context c) {
        return get(c).getInt(KEY_RING_DX, 0);
    }

    public static int ringDy(Context c) {
        return get(c).getInt(KEY_RING_DY, 0);
    }

    public static Set<String> apps(Context c) {
        Set<String> s = get(c).getStringSet(KEY_APPS, null);
        if (s == null) {
            // 默认不勾选任何应用（需要用户自己选）
            return new HashSet<>();
        }
        return s;
    }

    public static boolean siriStyle(Context c) {
        return get(c).getBoolean(KEY_SIRI_STYLE, false);
    }

    /** 全部应用通知上岛（默认关闭，关闭时只显示勾选应用） */
    public static boolean allApps(Context c) {
        SharedPreferences sp = get(c);
        if (!sp.contains(KEY_ALL_APPS) && sp.contains(KEY_ONLY_SELECTED)) {
            boolean migrated = !sp.getBoolean(KEY_ONLY_SELECTED, true);
            sp.edit().putBoolean(KEY_ALL_APPS, migrated).apply();
        }
        return sp.getBoolean(KEY_ALL_APPS, false);
    }

    public static boolean siriUnlocked(Context c) {
        return get(c).getBoolean(KEY_SIRI_UNLOCKED, false);
    }

    public static boolean volumeIsland(Context c) {
        return get(c).getBoolean(KEY_VOLUME_ISLAND, true);
    }

    public static boolean powerSaveIsland(Context c) {
        return get(c).getBoolean(KEY_POWERSAVE_ISLAND, true);
    }

    public static int uiStyle(Context c) {
        return get(c).getInt(KEY_UI_STYLE, 0);
    }

    public static boolean lockPos(Context c) {
        return get(c).getBoolean(KEY_LOCK_POS, false);
    }

    public static int themeMode(Context c) {
        return get(c).getInt(KEY_THEME_MODE, 0);
    }

    public static boolean darkUi(Context c) {
        return get(c).getBoolean(KEY_DARK_UI, true);
    }

    public static boolean musicIsland(Context c) {
        return get(c).getBoolean(KEY_MUSIC_ISLAND, true);
    }

    public static boolean islandGlass(Context c) {
        return get(c).getBoolean(KEY_ISLAND_GLASS, true);
    }

    public static boolean landscapeHide(Context c) {
        return get(c).getBoolean(KEY_LANDSCAPE_HIDE, true);
    }

    public static boolean accAuto(Context c) {
        return get(c).getBoolean(KEY_ACC_AUTO, false);
    }

    public static boolean siriAuto(Context c) {
        return get(c).getBoolean(KEY_SIRI_AUTO, true);
    }

    public static boolean xiaoaiInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo("com.miui.voiceassist", 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean cancelSystem(Context c) {
        return get(c).getBoolean(KEY_CANCEL_SYSTEM, true);
    }

    public static void save(Context c, int x, int y, int w, int h) {
        get(c).edit()
                .putInt(KEY_X, x)
                .putInt(KEY_Y, y)
                .putInt(KEY_W, w)
                .putInt(KEY_H, h)
                .apply();
    }
}
