package com.afige.island;

import android.content.pm.PackageManager;
import android.service.notification.StatusBarNotification;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

/**
 * Shizuku 辅助：查状态、申请权限、以 shell 权限清通知。
 * api 13.1.5 的 newProcess 为私有方法，用反射调用（版本已锁定）。
 */
public class ShizukuHelper {

    public static final int REQUEST_CODE = 9527;

    public interface ResultListener {
        void onResult(boolean granted);
    }

    private static ResultListener listener;
    private static boolean registered = false;

    public static void init(final ResultListener l) {
        listener = l;
        if (registered) {
            return;
        }
        registered = true;
        try {
            Shizuku.addRequestPermissionResultListener(
                    new Shizuku.OnRequestPermissionResultListener() {
                        @Override
                        public void onRequestPermissionResult(int requestCode, int grantResult) {
                            if (requestCode == REQUEST_CODE && listener != null) {
                                listener.onResult(
                                        grantResult == PackageManager.PERMISSION_GRANTED);
                            }
                        }
                    });
        } catch (Throwable ignored) {
        }
        try {
            Shizuku.addBinderReceivedListenerSticky(new Shizuku.OnBinderReceivedListener() {
                @Override
                public void onBinderReceived() {
                    if (listener != null) {
                        listener.onResult(available());
                    }
                }
            });
            Shizuku.addBinderDeadListener(new Shizuku.OnBinderDeadListener() {
                @Override
                public void onBinderDead() {
                    if (listener != null) {
                        listener.onResult(false);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /** 0=Shizuku 未运行 1=运行未授权 2=已授权 */
    public static int status() {
        try {
            if (Shizuku.pingBinder()) {
                return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                        ? 2 : 1;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    public static boolean available() {
        return status() == 2;
    }

    public static void requestPermission() {
        try {
            Shizuku.requestPermission(REQUEST_CODE);
        } catch (Throwable ignored) {
        }
    }

    public static String exec(String command) {
        try {
            Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process p = (Process) m.invoke(null,
                    new Object[]{new String[]{"sh", "-c", command}, null, null});
            BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(line);
            }
            in.close();
            return sb.toString();
        } catch (Throwable t) {
            return "ERR:" + t.getMessage();
        }
    }

    /** 用 shell 强制清掉一条通知（普通接口关不掉时兜底） */
    public static boolean cancelNotification(StatusBarNotification sbn) {
        if (sbn == null || !available()) {
            return false;
        }
        try {
            String tag = sbn.getTag();
            String cmd = "cmd notification cancel " + sbn.getPackageName() + " "
                    + (tag == null ? "null" : "\"" + tag + "\"") + " " + sbn.getId();
            String out = exec(cmd);
            return !out.startsWith("ERR");
        } catch (Throwable t) {
            return false;
        }
    }
}
