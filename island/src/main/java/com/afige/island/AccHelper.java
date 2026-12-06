package com.afige.island;

import android.content.Context;
import android.provider.Settings;

/**
 * 无障碍服务的检测与（借助 Shizuku）自动恢复。
 * MIUI 会在应用长期不用后关掉无障碍，这里用 shell 权限把服务重新写回系统设置。
 */
public class AccHelper {

    private static String component(Context c) {
        return c.getPackageName() + "/" + XiaoAiWatcher.class.getName();
    }

    /** 本应用的无障碍服务是否在系统已启用列表里 */
    public static boolean isEnabled(Context c) {
        try {
            String enabled = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return enabled != null && enabled.contains(c.getPackageName() + "/");
        } catch (Throwable t) {
            return false;
        }
    }

    /** 用 Shizuku 把服务写回系统设置，返回是否成功 */
    public static boolean enableViaShizuku(Context c) {
        if (!ShizukuHelper.available()) {
            return false;
        }
        try {
            String comp = component(c);
            String cur = ShizukuHelper.exec(
                    "settings get secure enabled_accessibility_services").trim();
            if (cur.startsWith("ERR")) {
                return false;
            }
            if ("null".equals(cur)) {
                cur = "";
            }
            if (!cur.contains(comp)) {
                String next = cur.isEmpty() ? comp : cur + ":" + comp;
                String out = ShizukuHelper.exec(
                        "settings put secure enabled_accessibility_services \"" + next + "\"");
                if (out.startsWith("ERR")) {
                    return false;
                }
            }
            ShizukuHelper.exec("settings put secure accessibility_enabled 1");
            return isEnabled(c);
        } catch (Throwable t) {
            return false;
        }
    }
}
