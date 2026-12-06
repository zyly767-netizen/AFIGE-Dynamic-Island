package com.afige.island;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * 看门狗：定时/开机/任务被划掉时把灵动岛服务拉起来。
 */
public class ReviveReceiver extends BroadcastReceiver {

    public static final String ACTION_REVIVE = "com.afige.island.REVIVE";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Prefs.get(context).getBoolean(Prefs.KEY_RUNNING, false)) {
            return;
        }
        keepAccessibility(context);
        // 解锁（USER_PRESENT）时若服务已被杀，立刻拉起来
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_USER_PRESENT.equals(action)) {
            startService(context);
        }
        final Context app = context.getApplicationContext();
        if (!startService(app)) {
            // 后台启动受限时，30 秒后再试一次
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    startService(app);
                }
            }, 30_000L);
        }
    }

    /** 无障碍被关掉时顺手恢复（不依赖灵动岛服务存活） */
    private void keepAccessibility(Context context) {
        try {
            if (!Prefs.accAuto(context) || AccHelper.isEnabled(context)) {
                return;
            }
            ShizukuHelper.init(null);
            if (ShizukuHelper.available()) {
                AccHelper.enableViaShizuku(context);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean startService(Context context) {
        IslandLog.log(context, "ReviveReceiver start (" + context.getClass().getSimpleName() + ")");
        try {
            Intent i = new Intent(context, IslandService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(i);
            } else {
                context.startService(i);
            }
            return true;
        } catch (Throwable t) {
            IslandLog.log(context, "start failed: " + t);
            return false;
        }
    }
}
