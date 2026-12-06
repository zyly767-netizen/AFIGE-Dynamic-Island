package com.afige.island;

import android.animation.ValueAnimator;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 常驻灵动岛：黑色胶囊悬浮窗。
 * 空闲 →（通知）图标+标题 → 点一下展开全文 → 再点打开应用；展开 1.5 秒后自动收起。
 */
public class IslandService extends Service {

    public static final String ACTION_UPDATE = "com.afige.island.UPDATE";
    public static final String ACTION_TEST = "com.afige.island.TEST";
    public static final String ACTION_SIRI_TEST = "com.afige.island.SIRI_TEST";

    private static final String CHANNEL = "island";

    private WindowManager wm;
    private FrameLayout island;
    private FrameLayout pillBox;
    private GlowRippleView tapGlow;
    private LinearLayout content;
    private SiriGlowView siriGlow;
    private SiriGlowView siriRing;
    private boolean ringTestActive = false;
    private boolean glowPadded = true;
    private android.graphics.Rect lastBarBase;

    private final Runnable hideRingTest = new Runnable() {
        @Override
        public void run() {
            ringTestActive = false;
            if (!(siriActive() && xiaoAiActive)) {
                hideSiriRing();
            }
        }
    };
    private LinearLayout header;
    private ImageView iconView;
    private TextView titleView;
    private TextView bodyView;
    private TextView closeButton;
    private LinearLayout controlsRow;
    private TextView playButton;
    private WindowManager.LayoutParams lp;
    private ScaleGestureDetector scaleDetector;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private float downRawX;
    private float downRawY;
    private int startX;
    private int startY;
    private long downTime;
    private boolean moved;
    private View.OnTouchListener touchHandler;

    private int compactH;
    private int compactW;
    private int anchorX;
    private float sheenT = -1f;
    private ValueAnimator sheenAnim;
    private long lastCollapseAt;
    private int anchorY;
    private int expandedH;

    private volatile boolean xiaoAiActive = false;

    private ValueAnimator heightAnim;
    private ValueAnimator zoomAnim;
    private ValueAnimator pulseAnim;
    private boolean pulsing = false;
    private boolean expanded;
    private boolean hasNotification;
    private final BroadcastReceiver wakeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            ui.removeCallbacks(accWatchTask);
            ui.post(accWatchTask);
        }
    };

    private final Runnable accWatchTask = new Runnable() {
        @Override
        public void run() {
            try {
                if (Prefs.accAuto(IslandService.this)
                        && !AccHelper.isEnabled(IslandService.this)
                        && ShizukuHelper.available()) {
                    AccHelper.enableViaShizuku(IslandService.this);
                }
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 60 * 1000L);
        }
    };
    private final Runnable sizeGuardTask = new Runnable() {
        @Override
        public void run() {
            try {
                boolean busy = expanded || pulsing
                        || (heightAnim != null && heightAnim.isRunning())
                        || (pulseAnim != null && pulseAnim.isRunning());
                if (island != null && !busy
                        && (lp.width > compactW + dp(4) || lp.height > compactH + dp(4))) {
                    lp.width = compactW;
                    lp.height = compactH;
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                }
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 1000);
        }
    };
    private final Runnable collapseTask = new Runnable() {
        @Override
        public void run() {
            collapse();
        }
    };
    private final Runnable resetTask = new Runnable() {
        @Override
        public void run() {
            reset();
        }
    };
    private boolean musicMode;
    private long transientUntil = 0L;
    private String pendingPkg;

    private final Rect cutout = new Rect();

    private final BroadcastReceiver configReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            applyOrientation();
        }
    };

    /** 音乐暂停：收起卡片，别让尺寸留在展开态 */
    void collapseMusic() {
        ui.post(new Runnable() {
            @Override
            public void run() {
                ui.removeCallbacks(collapseTask);
                collapse();
            }
        });
    }

    /** 解锁/亮屏后立刻检查一次无障碍是否被关掉 */
    private android.database.ContentObserver volumeObserver;
    private Runnable volumeReset;
    private boolean volumeShowing = false;
    private boolean powerShowing = false;
    private long lastPowerShowAt = 0L;
    private Runnable powerReset;
    private android.media.AudioManager volumeAm;
    private static final int[] VOL_STREAMS = {
            android.media.AudioManager.STREAM_MUSIC,
            android.media.AudioManager.STREAM_RING,
            android.media.AudioManager.STREAM_NOTIFICATION,
            android.media.AudioManager.STREAM_ALARM
    };
    private static final String[] VOL_NAMES = {"媒体音量", "铃声音量", "通知音量", "闹钟音量"};
    private final int[] lastVols = {-1, -1, -1, -1};
    private boolean lastPowerSave = false;
    private final int[] volumeLastShown = {-1};
    private android.media.session.MediaSessionManager musicMgr;
    private android.content.ComponentName musicComp;

    private final Runnable musicPollTask = new Runnable() {
        @Override
        public void run() {
            try {
                pollMusicInService();
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 2000);
        }
    };

    private void pollMusicInService() {
        if (!Prefs.musicIsland(this) || island == null) {
            return;
        }
        if (musicMgr == null) {
            musicMgr = (android.media.session.MediaSessionManager)
                    getSystemService(MEDIA_SESSION_SERVICE);
            musicComp = new android.content.ComponentName(this,
                    IslandNotificationListener.class);
        }
        if (musicMgr == null || musicComp == null) {
            return;
        }
        java.util.List<android.media.session.MediaController> list =
                musicMgr.getActiveSessions(musicComp);
        for (android.media.session.MediaController c : list) {
            android.media.session.PlaybackState st = c.getPlaybackState();
            if (st == null) {
                continue;
            }
            int state = st.getState();
            if (state != android.media.session.PlaybackState.STATE_PLAYING
                    && state != android.media.session.PlaybackState.STATE_PAUSED) {
                continue;
            }
            android.media.MediaMetadata md = c.getMetadata();
            if (md == null) {
                continue;
            }
            String title = md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);
            String artist = md.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST);
            if (title == null || title.isEmpty()) {
                continue;
            }
            MediaBridge.set(c);
            IslandBus.setMusic(c.getPackageName());
            String body = "♪ " + (artist == null ? "" : artist);
            if (state == android.media.session.PlaybackState.STATE_PAUSED) {
                body = "⏸ " + body;
            }
            android.graphics.Bitmap art = null;
            try {
                art = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) {
                    art = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
                }
            } catch (Throwable ignored) {
            }
            if (art != null) {
                showNotificationArt(c.getPackageName(), title, body, art);
            } else {
                showNotification(c.getPackageName(), title, body);
            }
            return;
        }
    }

    private final Runnable volumePollTask = new Runnable() {
        @Override
        public void run() {
            try {
                if (volumeAm == null) {
                    volumeAm = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
                }
                // 同时轮询省电模式，避免广播被 MIUI 拦掉
                try {
                    boolean ps = Prefs.powerSaveIsland(IslandService.this) && isPowerSaveOn();
                    if (lastPowerSave != ps) {
                        lastPowerSave = ps;
                        if (ps && System.currentTimeMillis() - lastPowerShowAt > 30000) {
                            lastPowerShowAt = System.currentTimeMillis();
                            showPowerSave();
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (volumeAm != null && Prefs.volumeIsland(IslandService.this)) {
                    for (int i = 0; i < VOL_STREAMS.length; i++) {
                        int cur = volumeAm.getStreamVolume(VOL_STREAMS[i]);
                        if (lastVols[i] < 0) {
                            lastVols[i] = cur;
                            continue;
                        }
                        if (cur != lastVols[i]) {
                            lastVols[i] = cur;
                            if (Prefs.volumeIsland(IslandService.this)) {
                                showVolume(VOL_STREAMS[i], VOL_NAMES[i], cur);
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 100);
        }
    };
    private String savedTitle = null;
    private String savedBody = null;
    private int savedBodyVisibility = View.GONE;


    /** 临时在岛上显示一段文字，ms 毫秒后恢复原内容 */
    private void showTransient(String mark, String body, long ms) {
        try {
            if (island == null || titleView == null) {
                return;
            }
            if (!volumeShowing) {
                volumeShowing = true;
                savedTitle = titleView.getText() == null ? "" : titleView.getText().toString();
                savedBody = bodyView == null || bodyView.getText() == null
                        ? "" : bodyView.getText().toString();
                savedBodyVisibility = bodyView == null ? View.GONE : bodyView.getVisibility();
            }
            titleView.setText(mark);
            titleView.setTextColor(0xFFEDEDF2);
            if (bodyView != null) {
                bodyView.setText(body);
                bodyView.setTextColor(0xFFFFFFFF);
                bodyView.setVisibility(View.VISIBLE);
            }
            int cw = dp(Prefs.w(this));
            int ch = Math.max(dp(30), dp(Prefs.h(this)));
            int sw = getResources().getDisplayMetrics().widthPixels;
            if (useRingSize()) {
                cw = ringSizeW();
                ch = ringSizeH();
            }
            int px = Prefs.x(this);
            if (px >= 0) {
                lp.x = clamp(px, 0, Math.max(0, sw - cw));
            }
            if (lp.width != cw || lp.height != ch) {
                compactW = cw;
                compactH = ch;
                lp.width = cw;
                lp.height = ch;
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }
            if (volumeReset != null) {
                ui.removeCallbacks(volumeReset);
            }
            volumeReset = new Runnable() {
                @Override
                public void run() {
                    if (titleView != null) {
                        titleView.setText(savedTitle == null ? "" : savedTitle);
                    }
                    if (bodyView != null) {
                        bodyView.setText(savedBody == null ? "" : savedBody);
                        bodyView.setVisibility(savedBodyVisibility);
                    }
                    savedTitle = null;
                    savedBody = null;
                    volumeShowing = false;
                }
            };
            ui.postDelayed(volumeReset, ms);
        } catch (Throwable ignored) {
        }
    }


    /** 是否处于省电模式（兼容 MIUI 自己的开关） */
    private boolean isPowerSaveOn() {
        try {
            android.os.PowerManager pm =
                    (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && pm.isPowerSaveMode()) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            int v = android.provider.Settings.System.getInt(
                    getContentResolver(), "POWER_SAVE_MODE_OPEN", 0);
            if (v == 1) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            int v2 = android.provider.Settings.System.getInt(
                    getContentResolver(), "power_save_mode_open", 0);
            if (v2 == 1) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 省电模式：单独显示 1 秒，不和音量岛共享状态 */
    private void showPowerSave() {
        try {
            if (island == null || titleView == null) {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showPowerSave();
                    }
                }, 400);
                return;
            }
            if (powerShowing) {
                return; // 正在显示，忽略重复触发
            }
            powerShowing = true;
            if (volumeReset != null) {
                ui.removeCallbacks(volumeReset);
                volumeReset = null;
                volumeShowing = false;
            }
            final String oldTitle = titleView.getText() == null ? "" : titleView.getText().toString();
            final String oldBody = bodyView == null || bodyView.getText() == null
                    ? "" : bodyView.getText().toString();
            final int oldVis = bodyView == null ? View.GONE : bodyView.getVisibility();
            final int oldH = lp.height;

            transientUntil = System.currentTimeMillis() + 2000;
            if (closeButton != null) {
                closeButton.setVisibility(View.GONE);
            }
            if (content != null) {
                content.setGravity(Gravity.CENTER);
            }
            if (titleView != null) {
                titleView.setGravity(Gravity.CENTER);
                titleView.setTranslationX(0f);
            }
            titleView.setText("省电模式");
            titleView.setTextColor(0xFFEDEDF2);
            if (bodyView != null) {
                bodyView.setText("已开启");
                bodyView.setTextColor(0xFFFFFFFF);
                bodyView.setVisibility(View.VISIBLE);
            }
            int cw = dp(Prefs.w(this));
            int ch = Math.max(dp(30), dp(Prefs.h(this)));
            int sw = getResources().getDisplayMetrics().widthPixels;
            if (useRingSize()) {
                cw = ringSizeW();
                ch = ringSizeH();
            }
            int px = Prefs.x(this);
            if (px >= 0) {
                lp.x = clamp(px, 0, Math.max(0, sw - cw));
            }
            compactW = cw;
            compactH = ch;
            lp.width = cw;
            lp.height = Math.max(dp(44), ch);
            try {
                activeWm().updateViewLayout(island, lp);
                updatePillShape();
            } catch (Throwable ignored) {
            }

            if (powerReset != null) {
                ui.removeCallbacks(powerReset);
            }
            powerReset = new Runnable() {
                @Override
                public void run() {
                    if (!hasNotification && !musicMode) {
                        reset();
                        powerShowing = false;
                        return;
                    }
                    if (titleView != null) {
                        titleView.setText(oldTitle);
                    }
                    if (bodyView != null) {
                        bodyView.setText(oldBody);
                        bodyView.setVisibility(oldVis);
                    }
                    if (closeButton != null) {
                        closeButton.setVisibility(View.GONE);
                    }
                    if (content != null) {
                        content.setGravity(Gravity.CENTER_VERTICAL);
                    }
                    applyTextStyle();
                    lp.width = dp(Prefs.w(IslandService.this));
                    lp.height = expanded
                            ? (oldH > 0 ? oldH : expandedH)
                            : Math.max(dp(30), dp(Prefs.h(IslandService.this)));
                    try {
                        activeWm().updateViewLayout(island, lp);
                        updatePillShape();
                    } catch (Throwable ignored) {
                    }
                    powerShowing = false;
                }
            };
            ui.postDelayed(powerReset, 2000);
        } catch (Throwable ignored) {
        }
    }

    /** 省电模式开关 */
    private final BroadcastReceiver powerSaveReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                if (isPowerSaveOn()) {
                    showPowerSave();
                }
            } catch (Throwable ignored) {
            }
        }
    };

    /** 音量变化时在岛上显示「音量 ▲/▼ + 进度条」 */
    private void showVolume(int stream, String name, int cur) {
        try {
            android.media.AudioManager am =
                    (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null || island == null || titleView == null) {
                return;
            }
            int max = Math.max(1, am.getStreamMaxVolume(stream));
            int direction = 0;
            if (volumeLastShown[0] >= 0) {
                direction = cur > volumeLastShown[0] ? 1 : (cur < volumeLastShown[0] ? -1 : 0);
            }
            volumeLastShown[0] = cur;
            int pct = Math.round(cur * 100f / max);
            StringBuilder bar = new StringBuilder();
            int filled = Math.round(pct / 10f);
            for (int i = 0; i < 10; i++) {
                bar.append(i < filled ? "▮" : "▯");
            }
            transientUntil = System.currentTimeMillis() + 900;
            String mark = name + (direction > 0 ? " ＋" : (direction < 0 ? " －" : ""));
            String body = bar + "  " + pct + "%";

            if (!volumeShowing) {
                volumeShowing = true;
                savedTitle = titleView.getText() == null ? "" : titleView.getText().toString();
                savedBody = bodyView == null || bodyView.getText() == null
                        ? "" : bodyView.getText().toString();
                savedBodyVisibility = bodyView == null ? View.GONE : bodyView.getVisibility();
            }
            titleView.setText(mark);
            titleView.setTextColor(0xFFEDEDF2);
            if (bodyView != null) {
                bodyView.setText(body);
                bodyView.setTextColor(0xFFFFFFFF);
                bodyView.setVisibility(View.VISIBLE);
            }
            // 已经是紧凑尺寸就不再动窗口，避免每次音量都重排
            int cw = dp(Prefs.w(this));
            int ch = Math.max(dp(30), dp(Prefs.h(this)));
            int sw = getResources().getDisplayMetrics().widthPixels;
            if (useRingSize()) {
                cw = ringSizeW();
                ch = ringSizeH();
            }
            int px = Prefs.x(this);
            if (px >= 0) {
                lp.x = clamp(px, 0, Math.max(0, sw - cw));
            }
            if (lp.width != cw || lp.height != ch) {
                compactW = cw;
                compactH = ch;
                lp.width = cw;
                lp.height = ch;
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }

            if (volumeReset != null) {
                ui.removeCallbacks(volumeReset);
            }
            volumeReset = new Runnable() {
                @Override
                public void run() {
                    if (titleView != null) {
                        titleView.setText(savedTitle == null ? "" : savedTitle);
                    }
                    if (bodyView != null) {
                        bodyView.setText(savedBody == null ? "" : savedBody);
                        bodyView.setVisibility(savedBodyVisibility);
                    }
                    savedTitle = null;
                    savedBody = null;
                    volumeShowing = false;
                }
            };
            ui.postDelayed(volumeReset, 900);
        } catch (Throwable ignored) {
        }
    }

    /** 没有无障碍覆盖层时（重装/重启后常见），用 Shizuku 自动把无障碍开回来 */
    private void ensureA11yForOverlay() {
        if (useA11yOverlay()) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!ShizukuHelper.available()) {
                        return;
                    }
                    if (AccHelper.isEnabled(IslandService.this)) {
                        return;
                    }
                    AccHelper.enableViaShizuku(IslandService.this);
                    IslandLog.log(IslandService.this, "a11y auto restored");
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    /** 无障碍服务就绪/断开时重建覆盖层（切换窗口类型） */
    void rebuildOverlay() {
        ui.post(new Runnable() {
            @Override
            public void run() {
                IslandLog.log(IslandService.this, "rebuildOverlay a11y=" + useA11yOverlay());
                if (island != null) {
                    try {
                        activeWm().removeView(island);
                    } catch (Throwable ignored) {
                    }
                    island = null;
                }
                ensureOverlay();
            }
        });
    }


    /** 优先用无障碍覆盖层（可画进状态栏/挖孔），否则用普通悬浮窗 */
    private WindowManager activeWm() {
        WindowManager host = XiaoAiWatcher.hostWindowManager();
        return host != null ? host : wm;
    }

    private boolean useA11yOverlay() {
        return XiaoAiWatcher.hostWindowManager() != null;
    }

    /** 构建灵动岛窗口（精简稳定版：黑胶囊 + 标题/正文 + 关闭） */
    private void buildIsland() {
        FrameLayout root = new FrameLayout(this);
        island = root;

        tapGlow = new GlowRippleView(this, GlowRippleView.lightAccent(Prefs.uiStyle(this) == 1));
        tapGlow.setVisibility(View.GONE);
        root.addView(tapGlow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        pillBox = new FrameLayout(this);
        root.addView(pillBox, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        // 彩色边（Siri 光晕）层：放在最底下，默认隐藏
        siriGlow = new SiriGlowView(this);
        siriGlow.setVisibility(View.GONE);
        pillBox.addView(siriGlow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(14), dp(3), dp(14), dp(3));
        pillBox.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        titleView = new TextView(this);
        titleView.setTextColor(0xFFEDEDF2);
        titleView.setTextSize(12);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        titleView.setMarqueeRepeatLimit(-1);
        titleView.setSelected(true);
        titleView.setIncludeFontPadding(false);
        titleView.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(titleView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        iconView = new ImageView(this);
        iconView.setVisibility(View.GONE);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        iconLp.leftMargin = dp(6);
        header.addView(iconView, iconLp);

        bodyView = new TextView(this);
        bodyView.setTextColor(0xFFEDEDF2);
        bodyView.setTextSize(11);
        bodyView.setMaxLines(2);
        bodyView.setEllipsize(TextUtils.TruncateAt.END);
        bodyView.setGravity(Gravity.CENTER);
        bodyView.setIncludeFontPadding(false);
        bodyView.setVisibility(View.GONE);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(2);
        content.addView(bodyView, bodyLp);

        closeButton = new TextView(this);
        closeButton.setText("✖");
        closeButton.setTextSize(10);
        closeButton.setTextColor(0xFFEDEDF2);
        closeButton.setGravity(Gravity.CENTER);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setColor(0x33FFFFFF);
        closeBg.setCornerRadius(dp(10));
        closeButton.setBackground(closeBg);
        closeButton.setVisibility(View.GONE);
        FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(
                dp(20), dp(20), Gravity.TOP | Gravity.END);
        closeLp.topMargin = dp(3);
        closeLp.rightMargin = dp(5);
        pillBox.addView(closeButton, closeLp);
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ui.removeCallbacks(collapseTask);
                collapse();
            }
        });

        compactW = useRingSize() ? ringSizeW() : dp(Prefs.w(this));
        compactH = useRingSize() ? ringSizeH() : Math.max(dp(30), dp(Prefs.h(this)));
        expandedH = Math.max(dp(96), compactH + dp(56));
        try {
            if (content != null) {
                content.setGravity(Gravity.CENTER_VERTICAL);
            }
            applyTextStyle();
        } catch (Throwable ignored) {
        }

        int type = useA11yOverlay()
                ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                : (Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE);
        lp = new WindowManager.LayoutParams(compactW, compactH, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        // 注意：不要给悬浮窗加 FLAG_BLUR_BEHIND —— 在部分 ROM 上会把整块屏幕模糊掉
        if (useA11yOverlay()) {
            lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams
                        .LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
        }
        int wantX = Prefs.x(this);
        lp.x = wantX >= 0 ? wantX : defaultX();
        int wantY = Prefs.y(this) > 0 ? Prefs.y(this) : defaultY();
        int sb = statusBarHeight();
        lp.y = useA11yOverlay() ? Math.max(0, wantY) : Math.max(0, wantY - sb);
        anchorX = lp.x;
        anchorY = lp.y;

        scaleDetector = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float f = detector.getScaleFactor();
                        lp.width = clamp((int) (lp.width * f), dp(60), dp(320));
                        compactW = lp.width;
                        compactH = clamp((int) (compactH * f), dp(30), dp(96));
                        if (!expanded) {
                            lp.height = compactH;
                        }
                        try {
                            activeWm().updateViewLayout(island, lp);
                        } catch (Throwable ignored) {
                        }
                        updatePillShape();
                        return true;
                    }

                    @Override
                    public void onScaleEnd(ScaleGestureDetector detector) {
                        saveGeometry();
                    }
                });

        final View.OnTouchListener touch = new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                scaleDetector.onTouchEvent(event);
                if (scaleDetector.isInProgress()) {
                    return true;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = lp.x;
                        startY = lp.y;
                        downTime = System.currentTimeMillis();
                        moved = false;
                        Diag.onTap();
                        pressFeedback(true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        if (Prefs.lockPos(IslandService.this)) {
                            return true; // 已固定位置，忽略拖动
                        }
                        int dx = (int) (event.getRawX() - downRawX);
                        int dy = (int) (event.getRawY() - downRawY);
                        if (Math.abs(dx) > dp(14) || Math.abs(dy) > dp(14)) {
                            moved = true;
                        }
                        int screenW = getResources().getDisplayMetrics().widthPixels;
                        lp.x = clamp(startX + dx, 0, Math.max(0, screenW - lp.width));
                        lp.y = Math.max(0, startY + dy);
                        try {
                            activeWm().updateViewLayout(island, lp);
                        } catch (Throwable ignored) {
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        pressFeedback(false);
                        long held = System.currentTimeMillis() - downTime;
                        if (moved) {
                            saveGeometry();
                            anchorX = lp.x;
                            anchorY = lp.y;
                            return true;
                        }
                        if (held >= 900) {
                            openMain();
                            return true;
                        }
                        onTap();
                        return true;
                    }
                    case MotionEvent.ACTION_CANCEL:
                        pressFeedback(false);
                        return true;
                    default:
                        return false;
                }
            }
        };
        root.setOnTouchListener(touch);
        content.setOnTouchListener(touch);

        Diag.channel = useA11yOverlay() ? "无障碍覆盖层" : "普通悬浮窗";
        boolean added = false;
        try {
            activeWm().addView(root, lp);
            added = true;
        } catch (Throwable t) {
            IslandLog.log(this, "a11y addView failed: " + t);
        }
        if (!added) {
            // 无障碍覆盖层失败：退回普通悬浮窗，保证岛能显示出来
            try {
                lp.type = Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE;
                lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
                lp.y = Math.max(0, lp.y - statusBarHeight());
                Diag.channel = "普通悬浮窗";
                wm.addView(root, lp);
                added = true;
            } catch (Throwable t2) {
                IslandLog.log(this, "fallback addView failed: " + t2);
            }
        }
        if (!added) {
            island = null;
            throw new RuntimeException("addView failed");
        }
        IslandLog.log(this, "overlay built " + Diag.channel + " "
                + lp.width + "x" + lp.height + " @" + lp.x + "," + lp.y);
        updatePillShape();
        applyTextStyle();
        applyIconStyle();
        try {
            lastPowerSave = isPowerSaveOn();
        } catch (Throwable ignored) {
        }
    }

    private void pressFeedback(boolean down) {
        if (island == null) {
            return;
        }
        island.animate().cancel();
        if (down) {
            island.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).start();
        } else {
            island.animate().scaleX(1f).scaleY(1f).setDuration(200)
                    .setInterpolator(new OvershootInterpolator(1.6f)).start();
        }
    }


    @Override
    public void onCreate() {
        super.onCreate();
        String ver = "?";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        IslandLog.log(this, "IslandService.onCreate v" + ver);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        IslandBus.service = this;
        try {
            ShizukuHelper.init(null);
        } catch (Throwable ignored) {
        }
        try {
            registerReceiver(configReceiver,
                    new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED));
        } catch (Throwable ignored) {
        }
        try {
            IntentFilter wake = new IntentFilter();
            wake.addAction(Intent.ACTION_SCREEN_ON);
            wake.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(wakeReceiver, wake);
        } catch (Throwable ignored) {
        }
        // 只用 100ms 轮询，避免系统设置变化误触发
        try {
            registerReceiver(powerSaveReceiver, new IntentFilter(
                    android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        IslandLog.log(this, "onStartCommand action="
                + (intent == null ? "null" : intent.getAction()));
        try {
            startForeground(1, buildNotification());
        } catch (Throwable t) {
            IslandLog.log(this, "startForeground failed: " + t);
        }
        ensureOverlay();
        scheduleWatchdog();
        ensureA11yForOverlay();
        IslandBus.flush();
        applyPrefs(true);
        Prefs.get(this).edit().putBoolean(Prefs.KEY_RUNNING, true).apply();
        ui.removeCallbacks(accWatchTask);
        ui.postDelayed(accWatchTask, 5 * 1000L);
        ui.removeCallbacks(volumePollTask);
        ui.postDelayed(volumePollTask, 200);
        ui.removeCallbacks(musicPollTask);
        ui.postDelayed(musicPollTask, 600);
        ui.removeCallbacks(sizeGuardTask);
        ui.postDelayed(sizeGuardTask, 1200);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_SIRI_TEST.equals(action)) {
            ringTestActive = true;
            showSiriRing();
            ui.removeCallbacks(hideRingTest);
            ui.postDelayed(hideRingTest, 15000);
        }
        if (ACTION_TEST.equals(action)) {
            showNotification(getPackageName(), "灵动岛",
                    "这是一条测试通知：点一下展开，再点打开应用");
        }
        return START_STICKY;
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "灵动岛", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                        : PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setContentTitle("AFIGE灵动岛")
                .setContentText("灵动岛正在运行")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    /** 确保悬浮窗存在（被系统回收后能重建） */
    private int overlayRetry = 0;

    private void ensureOverlay() {
        if (island != null) {
            return;
        }
        try {
            buildIsland();
            overlayRetry = 0;
            IslandLog.log(this, "overlay built channel=" + Diag.channel
                    + " " + lp.width + "x" + lp.height + " @" + lp.x + "," + lp.y);
        } catch (Throwable t) {
            IslandLog.log(this, "buildIsland failed: " + t
                    + " | a11y=" + useA11yOverlay());
            if (overlayRetry < 8) {
                overlayRetry++;
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        ensureOverlay();
                    }
                }, 2000);
            }
        }
    }

    /** 每 10 分钟由系统唤醒一次做自检，防止被省电策略悄悄杀掉 */
    private void scheduleWatchdog() {
        try {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am == null) {
                return;
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pi = PendingIntent.getBroadcast(this, 7,
                    new Intent(this, ReviveReceiver.class)
                            .setAction(ReviveReceiver.ACTION_REVIVE), flags);
            am.cancel(pi);
            long interval = 10 * 60 * 1000L;
            // setAndAllowWhileIdle 在 Doze 下也能叫醒，不等系统批量对齐
            long trigger = System.currentTimeMillis() + interval;
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, trigger, pi);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 从最近任务里划掉后尽快复活 */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        IslandLog.log(this, "onTaskRemoved");
        try {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null) {
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) {
                    flags |= PendingIntent.FLAG_IMMUTABLE;
                }
                PendingIntent pi = PendingIntent.getBroadcast(this, 8,
                        new Intent(this, ReviveReceiver.class)
                                .setAction(ReviveReceiver.ACTION_REVIVE), flags);
                am.set(AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 1500L, pi);
            }
        } catch (Throwable ignored) {
        }
        super.onTaskRemoved(rootIntent);
    }

    /** 横屏时按设置隐藏灵动岛 */
    private void applyOrientation() {
        if (island == null) {
            return;
        }
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        boolean hide = Prefs.landscapeHide(this) && landscape;
        island.setVisibility(hide ? View.GONE : View.VISIBLE);
        if (siriGlow != null) {
            if (hide) {
                siriGlow.stopGlow();
            } else if (siriActive()) {
                siriGlow.startGlow();
            }
        }
    }

    /** 按设置调整文字对齐与左右偏移 */
    private void applyTextStyle() {
        if (island == null || header == null || titleView == null) {
            return;
        }
        int align = Prefs.align(this);
        int gravity;
        if (align == 0) {
            gravity = Gravity.START;
        } else if (align == 2) {
            gravity = Gravity.END;
        } else {
            gravity = Gravity.CENTER_HORIZONTAL;
        }
        titleView.setGravity(gravity | Gravity.CENTER_VERTICAL);
        // 文字偏移只作用于文字本身，不影响图标
        titleView.setTranslationX(dp(Prefs.textOffset(this)));
        content.setPadding(dp(12), dp(3), dp(12), dp(3));
    }

    /** 图标位置：靠左/靠右 + 独立偏移 */
    private void applyIconStyle() {
        if (header == null || iconView == null || titleView == null) {
            return;
        }
        header.removeAllViews();
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (Prefs.iconSide(this) == 0) {
            iconLp.rightMargin = dp(6);
            header.addView(iconView, iconLp);
            header.addView(titleView, titleLp);
        } else {
            iconLp.leftMargin = dp(6);
            header.addView(titleView, titleLp);
            header.addView(iconView, iconLp);
        }
        iconView.setTranslationX(dp(Prefs.iconOffset(this)));
    }

    /** 点击：空闲→打开设置；紧凑→展开；展开→打开对应应用 */
    private void onTap() {
        IslandLog.log(this, "tap hasNotification=" + hasNotification + " expanded=" + expanded);
        // 收起动画刚结束时的误触直接忽略，避免又触发一次放大
        if (System.currentTimeMillis() - lastCollapseAt < 450) {
            return;
        }
        if (heightAnim != null && heightAnim.isRunning()) {
            return;
        }
        // 小爱模式只显示 Apple智能效果，不响应展开
        if (xiaoAiActive && siriActive()) {
            return;
        }
        boolean hasContent = hasNotification || musicMode;
        if (!hasContent) {
            playTapGlow();
            return;
        }

        if (!expanded) {
            // 先光晕扩到展开尺寸，光晕结束后 0.5 秒再展开
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int tw = musicMode
                    ? Math.min(screenW - dp(40), Math.round(compactW * 2.4f))
                    : screenW - dp(12);
            int th = musicMode
                    ? Math.max(dp(108), compactH + dp(58))
                    : Math.max(dp(92), compactH + dp(46));
            expand();
        } else {
            // 展开状态下再点一下：打开应用
            ui.removeCallbacks(collapseTask);
            openPendingApp();
            reset();
        }
    }

    /** 长按有通知的岛：展开查看全文（再长按收起） */
    private void toggleExpand() {
        if (expanded) {
            ui.removeCallbacks(collapseTask);
            collapse();
        } else {
            expand();
        }
    }

    private TextView musicButton(String symbol) {
        TextView tv = new TextView(this);
        tv.setText(symbol);
        tv.setTextSize(18);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(18), dp(4), dp(18), dp(4));
        return tv;
    }

    private void refreshPlayIcon() {
        if (playButton != null) {
            playButton.setText(MediaBridge.isPlaying() ? "⏸" : "▶");
        }
    }

    /** 液态玻璃渐变；sheen 在 0~1 时叠加一条从上往下扫的高光 */
    private GradientDrawable glassGradient(float sheen) {
        int top = 0xD9000000;
        int upper = 0xB3000000;
        int lower = 0x59000000;
        int bottom = 0x33000000;
        if (sheen < 0f || sheen > 1f) {
            return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{top, upper, lower, bottom});
        }
        // 7 段：把高光带放到 sheen 对应的位置
        int[] stops = new int[7];
        int sheenColor = 0x33FFFFFF;
        int[] base = {top, upper, upper, lower, lower, bottom, bottom};
        for (int i = 0; i < 7; i++) {
            stops[i] = base[i];
        }
        int idx = Math.min(6, Math.max(0, Math.round(sheen * 6f)));
        stops[idx] = sheenColor;
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, stops);
    }

    /** 点击/展开时让玻璃"流动"一下 */
    private void playGlassSheen() {
        if (!Prefs.islandGlass(this)) {
            return;
        }
        if (sheenAnim != null) {
            sheenAnim.cancel();
        }
        sheenAnim = ValueAnimator.ofFloat(0f, 1.25f);
        sheenAnim.setDuration(520);
        sheenAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                sheenT = (Float) a.getAnimatedValue();
                updatePillShape();
            }
        });
        sheenAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                sheenT = -1f;
                updatePillShape();
            }
        });
        sheenAnim.start();
    }

    /** 按下缩小一点、松开弹回，给每次点击一个明确手感 */
    
    private void expand() {
        IslandLog.log(this, "expand");
        expanded = true;
        bodyView.setAlpha(0f);
        bodyView.setVisibility(View.VISIBLE);
        // 展开态：文字一律居中，避免沿用设置里的左/右偏移
        try {
            if (content != null) {
                content.setGravity(Gravity.CENTER);
            }
            if (titleView != null) {
                titleView.setGravity(Gravity.CENTER);
                titleView.setTranslationX(0f);
            }
            if (bodyView != null) {
                bodyView.setGravity(Gravity.CENTER);
            }
        } catch (Throwable ignored) {
        }
        bodyView.animate().alpha(1f).setDuration(180).start();
        if (closeButton != null) {
            closeButton.setVisibility(View.VISIBLE);
            closeButton.setAlpha(0f);
            closeButton.animate().alpha(1f).setDuration(180).start();
        }
        // 不再做缩放回弹，避免看起来"又变大"
        island.animate().cancel();
        island.setScaleX(1f);
        island.setScaleY(1f);

        // 展开成"摄像头那块"的宽胶囊：顶部不动，向两侧和下方长
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int targetW = screenW - dp(4);
        if (controlsRow != null) {
            controlsRow.setVisibility(musicMode ? View.VISIBLE : View.GONE);
            refreshPlayIcon();
        }
        int targetH = dp(85);   // 和光效那条贴边带一样高
        anchorX = lp.x;
        anchorY = lp.y;
        // 以中心为基准向四周放大：左右各扩一半，上下也各扩一半
        int targetX = dp(2);
        int targetY = dp(2);
        IslandLog.log(this, "expand " + lp.width + "x" + lp.height
                + " -> " + targetW + "x" + targetH);
        animateSize(lp.width, lp.height, targetW, targetH, targetX, targetY, 300,
                new OvershootInterpolator(0.8f));

        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (expanded && island != null && lp.height <= compactH + dp(8)) {
                    lp.height = Math.max(expandedH, compactH + dp(56));
                    try {
                        activeWm().updateViewLayout(island, lp);
                        updatePillShape();
                    } catch (Throwable t) {
                        IslandLog.log(IslandService.this, "force expand failed: " + t);
                    }
                }
            }
        }, 400);

        ui.removeCallbacks(collapseTask);
        // 展开后 8 秒自动收起（点 ✖ 可立即收起）
        // 音乐卡片 5 秒收起，普通通知 8 秒
        ui.postDelayed(collapseTask, musicMode ? 5000 : 8000);
    }

    /** 空闲状态被点一下：整体放大并保持 1.2 秒再回弹（不改窗口尺寸会裁切，所以按尺寸做） */
    private void playIdlePulse() {
        if (pulsing || island == null) {
            return;
        }
        if (hasNotification || (heightAnim != null && heightAnim.isRunning())) {
            return;
        }
        pulsing = true;
        final int baseW = dp(Prefs.w(this));
        final int baseH = compactH;
        if (lp.x <= 0 && lp.y <= 0) {
            pulsing = false;
            return;
        }
        final int cx = lp.x + lp.width / 2;
        final int cy = lp.y + lp.height / 2;
        final int toW = Math.round(baseW * 1.35f);
        final int toH = Math.round(baseH * 1.35f);
        // 恢复旧版：放大再回弹
        animateToSize(toW, toH, cx, cy, 300, new OvershootInterpolator(1.2f));
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (island == null) {
                    pulsing = false;
                    return;
                }
                animateToSize(baseW, baseH, cx, cy, 320, new DecelerateInterpolator());
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        pulsing = false;
                    }
                }, 340);
            }
        }, 1800);
    }

    /** 以中心为锚做尺寸动画（放大/缩小都不会偏移） */
    private void animateToSize(final int toW, final int toH, final int cx, final int cy,
                               int duration, android.animation.TimeInterpolator interpolator) {
        if (pulseAnim != null) {
            pulseAnim.cancel();
        }
        final int fromW = lp.width;
        final int fromH = lp.height;
        final int fixedX = lp.x;
        final int fixedY = lp.y;
        pulseAnim = ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(duration);
        pulseAnim.setInterpolator(interpolator);
        pulseAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = (Float) animation.getAnimatedValue();
                int w = Math.round(fromW + (toW - fromW) * t);
                int h = Math.round(fromH + (toH - fromH) * t);
                // 以中心为锚点对称放大/缩小
                lp.width = Math.max(dp(20), w);
                lp.height = Math.max(dp(18), h);
                lp.x = Math.max(0, cx - lp.width / 2);
                lp.y = Math.max(0, cy - lp.height / 2);
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }
        });
        pulseAnim.start();
    }

    private View rippleView;
    private int glowSavedW, glowSavedH, glowSavedX, glowSavedY;
    private boolean glowActive = false;
    private Runnable glowAfter;

    /** 空岛点击：在岛自己的窗口里向四周推开柔光（不依赖第二个窗口） */
    private WindowManager.LayoutParams glowLp;

    /** 常驻的透明光晕窗口：建岛时就加好，点击时只改位置与可见性 */
    private void ensureGlowWindow() {
        if (tapGlow != null || island == null || lp == null) {
            return;
        }
        try {
            int size = Math.max(dp(420), Math.max(lp.width, lp.height) * 4);
            tapGlow = new GlowRippleView(this, GlowRippleView.lightAccent(Prefs.uiStyle(this) == 1));
            tapGlow.setVisibility(View.GONE);

            int type = useA11yOverlay()
                    ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                    : (Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE);
            glowLp = new WindowManager.LayoutParams(size, size, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            glowLp.gravity = Gravity.TOP | Gravity.START;
            glowLp.x = lp.x + lp.width / 2 - size / 2;
            glowLp.y = lp.y + lp.height / 2 - size / 2;
            activeWm().addView(tapGlow, glowLp);
            IslandLog.log(this, "glow window ready " + size);
        } catch (Throwable t) {
            IslandLog.log(this, "glow window failed: " + t);
            tapGlow = null;
        }
    }

    /** 2.2.5：光晕在岛窗口内部绘制，胶囊固定居中，窗口四周各留 80dp */
    private void playTapGlow() {
        if (island == null || lp == null || tapGlow == null || glowActive) {
            return;
        }
        // 全宽岛：窗口已经贴满屏幕，再加 padding 会被推到屏幕外（看起来岛消失了）
        if (lp.width >= getResources().getDisplayMetrics().widthPixels - dp(8)) {
            glowActive = true;
            glowPadded = false;
            try {
                tapGlow.setPillCenter(lp.width / 2f, lp.height / 2f);
                tapGlow.setPillSize(lp.width, lp.height);
                tapGlow.setVisibility(View.VISIBLE);
                tapGlow.bringToFront();
                tapGlow.setOnEnd(new Runnable() {
                    @Override
                    public void run() {
                        glowActive = false;
                        if (tapGlow != null) {
                            tapGlow.stop();
                            tapGlow.setVisibility(View.GONE);
                        }
                    }
                });
                tapGlow.start();
            } catch (Throwable t) {
                tapGlow.setVisibility(View.GONE);
                glowActive = false;
            }
            return;
        }
        try {
            glowPadded = true;
            glowActive = true;
            final int pad = dp(80);
            glowSavedW = lp.width;
            glowSavedH = lp.height;
            glowSavedX = lp.x;
            glowSavedY = lp.y;

            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    glowSavedW, glowSavedH, Gravity.CENTER);
            content.setLayoutParams(clp);

            GradientDrawable inner = Prefs.islandGlass(this)
                    ? glassGradient(sheenT) : new GradientDrawable();
            if (!Prefs.islandGlass(this)) {
                inner.setColor(0xFF000000);
            }
            inner.setCornerRadius(Math.min(glowSavedH / 2f, dp(26)));
            inner.setStroke(dp(1), 0x33FFFFFF);
            island.setBackground(new android.graphics.drawable.InsetDrawable(inner, pad, pad, pad, pad));

            lp.x = glowSavedX - pad;
            lp.y = glowSavedY - pad;
            lp.width = glowSavedW + pad * 2;
            lp.height = glowSavedH + pad * 2;
            activeWm().updateViewLayout(island, lp);

            tapGlow.setPillCenter(lp.width / 2f, lp.height / 2f);
            tapGlow.setPillSize(glowSavedW, glowSavedH);
            tapGlow.setVisibility(View.VISIBLE);
            tapGlow.bringToFront();
            tapGlow.setOnEnd(new Runnable() {
                @Override
                public void run() {
                    endTapGlow();
                }
            });
            tapGlow.start();
            IslandLog.log(this, "glow 2.2.5 " + lp.width + "x" + lp.height);
        } catch (Throwable t) {
            IslandLog.log(this, "glow failed: " + t);
            endTapGlow();
        }
    }

    private void endTapGlow() {
        if (!glowActive) {
            return;
        }
        glowActive = false;
        try {
            if (tapGlow != null) {
                tapGlow.stop();
                tapGlow.setVisibility(View.GONE);
            }
            if (glowPadded) {
                lp.width = glowSavedW;
                lp.height = glowSavedH;
                lp.x = glowSavedX;
                lp.y = glowSavedY;
                activeWm().updateViewLayout(island, lp);
            }

            content.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            island.setBackground(null);
            updatePillShape();
        } catch (Throwable ignored) {
        }
    }

    /** 空岛点击：从岛向上下左右推开的光晕 */
    private void showTapRipple() {
        try {
            if (island == null || lp == null) {
                return;
            }
            removeTapRipple();
            int cx = lp.x + lp.width / 2;
            int cy = lp.y + lp.height / 2;
            int size = Math.max(dp(420), Math.max(lp.width, lp.height) * 4);
            final GlowRippleView rv = new GlowRippleView(this, darkAccent());
            rippleView = rv;

            int type = useA11yOverlay()
                    ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                    : (Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE);
            WindowManager.LayoutParams rlp = new WindowManager.LayoutParams(
                    size, size, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            rlp.gravity = Gravity.TOP | Gravity.START;
            // 允许负坐标：否则光晕中心会被推到屏幕中间，看起来像"没出现"
            rlp.x = cx - size / 2;
            rlp.y = cy - size / 2;
            if (useA11yOverlay()) {
                rlp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            }
            boolean added = false;
            try {
                activeWm().addView(rv, rlp);
                added = true;
            } catch (Throwable t1) {
                IslandLog.log(this, "ripple a11y addView failed: " + t1);
            }
            if (!added) {
                try {
                    rlp.type = Build.VERSION.SDK_INT >= 26
                            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE;
                    rlp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
                    rlp.y = Math.max(0, rlp.y - statusBarHeight());
                    wm.addView(rv, rlp);
                    added = true;
                } catch (Throwable t2) {
                    IslandLog.log(this, "ripple fallback addView failed: " + t2);
                }
            }
            if (!added) {
                rippleView = null;
                return;
            }
            IslandLog.log(this, "ripple shown " + size);
            rv.setOnEnd(new Runnable() {
                @Override
                public void run() {
                    removeTapRipple();
                }
            });
            rv.start();
        } catch (Throwable t) {
            IslandLog.log(this, "ripple failed: " + t);
            rippleView = null;
        }
    }

    private void removeTapRipple() {
        if (rippleView == null) {
            return;
        }
        try {
            ((GlowRippleView) rippleView).stop();
        } catch (Throwable ignored) {
        }
        try {
            activeWm().removeView(rippleView);
        } catch (Throwable ignored) {
        }
        rippleView = null;
    }

    private int darkAccent() {
        return Prefs.uiStyle(this) == 1 ? 0xFF6EA8FF : 0xFF7FD1A6;
    }

    /** 空岛点击：1.2 秒「放大再回弹」动画 */
    private void playIdleZoom() {
        if (island == null || zoomAnim != null && zoomAnim.isRunning()) {
            return;
        }
        final int startW = lp.width;
        final int startH = lp.height;
        final int startX = lp.x;
        final int startY = lp.y;
        final int growW = Math.max(dp(10), (int) (startW * 0.12f));
        final int growH = Math.max(dp(8), (int) (startH * 0.35f));
        zoomAnim = ValueAnimator.ofFloat(0f, 1f);
        zoomAnim.setDuration(1200);
        zoomAnim.setInterpolator(new android.view.animation.LinearInterpolator());
        zoomAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = (Float) animation.getAnimatedValue();
                float k = (float) Math.sin(t * Math.PI); // 0 → 1 → 0
                lp.width = startW + (int) (growW * k);
                lp.height = startH + (int) (growH * k);
                lp.x = startX - (lp.width - startW) / 2;
                lp.y = startY - (lp.height - startH) / 2;
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }
        });
        zoomAnim.start();
    }

    /** 高度平滑过渡，带来展开/收回的动画感 */
    /** 宽高一起动画，保持中心不动 */
    private void animateSize(int fromW, int fromH, final int toW, final int toH,
                             final int toX, final int toY, int duration,
                             android.animation.TimeInterpolator interpolator) {
        if (heightAnim != null) {
            heightAnim.cancel();
        }
        final int startX = lp.x;
        final int startY = lp.y;
        heightAnim = ValueAnimator.ofFloat(0f, 1f);
        heightAnim.setDuration(duration);
        heightAnim.setInterpolator(interpolator);
        heightAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = Math.min(1f, (Float) animation.getAnimatedValue());
                lp.width = Math.round(fromW + (toW - fromW) * t);
                lp.height = Math.round(fromH + (toH - fromH) * t);
                lp.x = Math.round(startX + (toX - startX) * t);
                lp.y = Math.round(startY + (toY - startY) * t);
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }
        });
        heightAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                // 收尾精确归位，避免回弹插值留下的"拉长"
                lp.width = toW;
                lp.height = toH;
                lp.x = toX;
                lp.y = toY;
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable ignored) {
                }
            }
        });
        heightAnim.start();
    }

    private void animateHeight(int from, int to, int duration,
                               android.animation.TimeInterpolator interpolator) {
        if (heightAnim != null) {
            heightAnim.cancel();
        }
        heightAnim = ValueAnimator.ofInt(from, to);
        heightAnim.setDuration(duration);
        heightAnim.setInterpolator(interpolator);
        heightAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                lp.height = (Integer) animation.getAnimatedValue();
                try {
                    activeWm().updateViewLayout(island, lp);
                    updatePillShape();
                } catch (Throwable t) {
                    IslandLog.log(IslandService.this, "updateViewLayout failed: " + t);
                    try {
                        activeWm().removeView(island);
                    } catch (Throwable ignored) {
                    }
                    try {
                        activeWm().addView(island, lp);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
        heightAnim.start();
    }

    private void collapse() {
        // 即使 expanded 标记为 false，只要窗口还比紧凑尺寸大，也要收回去
        if (!expanded && lp != null
                && lp.width <= compactW + dp(4) && lp.height <= compactH + dp(4)) {
            return;
        }
        expanded = false;
        lastCollapseAt = System.currentTimeMillis();
        bodyView.animate().alpha(0f).setDuration(120).withEndAction(new Runnable() {
            @Override
            public void run() {
                bodyView.setVisibility(View.GONE);
            }
        }).start();
        if (closeButton != null) {
            closeButton.animate().alpha(0f).setDuration(120).withEndAction(new Runnable() {
                @Override
                public void run() {
                    closeButton.setVisibility(View.GONE);
                }
            }).start();
        }
        compactW = useRingSize() ? ringSizeW() : dp(Prefs.w(this));
        compactH = useRingSize() ? ringSizeH() : Math.max(dp(30), dp(Prefs.h(this)));
        expandedH = Math.max(dp(96), compactH + dp(56));
        try {
            if (content != null) {
                content.setGravity(Gravity.CENTER_VERTICAL);
            }
            applyTextStyle();
        } catch (Throwable ignored) {
        }
        // 收起时回到「展开前那一下」记录的位置，保证原路返回
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int restoreX = anchorX;
        if (restoreX <= 0) {
            restoreX = Prefs.x(this);
        }
        restoreX = clamp(restoreX, 0, Math.max(0, screenW - compactW));
        int restoreY = Prefs.y(this) > 0 ? Prefs.y(this) : anchorY;
        anchorX = restoreX;
        anchorY = restoreY;
        animateSize(lp.width, lp.height, compactW, compactH, restoreX, restoreY, 220,
                new DecelerateInterpolator());
    }

    /** 清空内容回到空闲胶囊 */
    private void reset() {
        ui.removeCallbacks(collapseTask);
        ui.removeCallbacks(resetTask);
        // 取消还在跑的尺寸动画，否则它会把窗口继续放大
        if (heightAnim != null) {
            heightAnim.cancel();
            heightAnim = null;
        }
        if (island != null) {
            island.animate().cancel();
            island.setScaleX(1f);
            island.setScaleY(1f);
        }
        expanded = false;
        hasNotification = false;
        pendingPkg = null;
        titleView.setText("");
        bodyView.setText("");
        bodyView.setVisibility(View.GONE);
        if (closeButton != null) {
            closeButton.setVisibility(View.GONE);
        }
        iconView.setImageDrawable(null);
        iconView.setVisibility(View.GONE);
        compactW = useRingSize() ? ringSizeW() : dp(Prefs.w(this));
        compactH = useRingSize() ? ringSizeH() : Math.max(dp(30), dp(Prefs.h(this)));
        lp.width = compactW;
        lp.height = compactH;
        // 位置按设置复位，否则会停在展开时的居中偏移（看起来偏左）
        int sw = getResources().getDisplayMetrics().widthPixels;
        if (useRingSize()) {
            lp.x = dp(2);
            lp.y = dp(2);
        } else {
            int rx = Prefs.x(this);
            if (rx < 0) {
                rx = anchorX;
            }
            lp.x = clamp(rx, 0, Math.max(0, sw - compactW));
            int ry = Prefs.y(this) > 0 ? Prefs.y(this) : anchorY;
            lp.y = Math.max(0, ry);
        }
        anchorX = lp.x;
        anchorY = lp.y;
        try {
            activeWm().updateViewLayout(island, lp);
            updatePillShape();
        } catch (Throwable ignored) {
        }
    }

    private void openPendingApp() {
        // 优先走通知自己的点击意图：能直达对应聊天/页面
        try {
            android.app.PendingIntent intent = IslandBus.action();
            if (intent != null) {
                intent.send(this, 0, null);
                IslandLog.log(this, "opened by contentIntent");
                return;
            }
        } catch (Throwable t) {
            IslandLog.log(this, "contentIntent failed: " + t);
        }
        if (pendingPkg == null) {
            openMain();
            return;
        }
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(pendingPkg);
            if (i == null) {
                openMain();
                return;
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void openMain() {
        try {
            Intent i = new Intent(this, MainActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    /** 读取屏幕挖孔位置（只用于默认摆放，不影响文字位置） */
    private int statusBarHeight() {
        try {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) {
                return getResources().getDimensionPixelSize(id);
            }
        } catch (Throwable ignored) {
        }
        return dp(28);
    }

    private void loadCutout() {
        cutout.setEmpty();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                Display display = wm.getDefaultDisplay();
                DisplayCutout dc = display.getCutout();
                if (dc != null && !dc.getBoundingRects().isEmpty()) {
                    cutout.set(dc.getBoundingRects().get(0));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private int defaultX() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return dm.widthPixels / 2 - dp(Prefs.w(this)) / 2;
    }

    private int defaultY() {
        return cutout.isEmpty() ? dp(60) : cutout.bottom + dp(8);
    }

    /** 小爱界面出现/消失时由无障碍服务调用 */
    void setXiaoAiActive(boolean on) {
        xiaoAiActive = on;
        updatePillShape();
    }

    /** 开了 Siri 效果时，通知岛尺寸跟光效范围一致 */
    private boolean useRingSize() {
        return siriActive() && !xiaoAiActive;
    }

    private int ringSizeW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int ringSizeH() {
        return dp(85);
    }

    private boolean siriActive() {
        return Prefs.siriStyle(this) || (Prefs.siriAuto(this) && xiaoAiActive);
    }

    /** 黑色胶囊背景；Siri 模式改用彩色光晕层 */

    /** 围绕小爱输入条的光效层（不补岛、不挡触摸） */
    private final Runnable ringSync = new Runnable() {
        @Override
        public void run() {
            if (siriRing == null) return;
            try {
                android.graphics.Rect b = XiaoAiWatcher.xiaoAiBarBounds();
                if (b != null) {
                    lastBarBase = b;
                }
                applyRingRect(lastBarBase != null ? lastBarBase : defaultRingRect());
            } catch (Throwable ignored) {
            }
            ui.postDelayed(this, 600);
        }
    };

    /** 固定参数（完全按你给的）：宽 234dp、高 85dp、水平 0、垂直 -30dp
     *  以检测到的小爱胶囊左上角为锚点，偏移量直接加在左上角上，位置不再漂移 */
    private static final int RING_W_DP = 234;
    private static final int RING_H_DP = 85;
    private static final int RING_DX_DP = 0;
    private static final int RING_DY_DP = -30;

    private void applyRingRect(android.graphics.Rect b) {
        if (siriRing == null) return;
        // 沿整块屏幕四边贴边流动
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int inset = dp(2);
        siriRing.setTargetRect(new android.graphics.Rect(inset, inset, sw - inset, sh - inset));
    }

    private void showSiriRing() {
        if (siriRing != null) {
            return;
        }
        try {
            android.view.WindowManager wm = XiaoAiWatcher.hostWindowManager();
            if (wm == null) {
                wm = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
            }
            siriRing = new SiriGlowView(this);
            android.view.WindowManager.LayoutParams lp = new android.view.WindowManager.LayoutParams(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    android.graphics.PixelFormat.TRANSLUCENT);
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
            lp.flags |= android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams
                        .LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                lp.setFitInsetsTypes(0);
            }
            wm.addView(siriRing, lp);
            android.graphics.Rect b = XiaoAiWatcher.xiaoAiBarBounds();
            if (b == null) {
                b = defaultRingRect();
            }
            lastBarBase = b;
            applyRingRect(b);
            if (siriRing == null) return;
            siriRing.startGlow();
            ui.removeCallbacks(ringSync);
            ui.postDelayed(ringSync, 600);
        } catch (Throwable t) {
            IslandLog.log(this, "showSiriRing failed: " + t);
            siriRing = null;
        }
    }

    private android.graphics.Rect defaultRingRect() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        return new android.graphics.Rect((int) (sw * 0.18f), dp(34),
                (int) (sw * 0.82f), dp(34) + dp(58));
    }

    private void hideSiriRing() {
        ui.removeCallbacks(ringSync);
        if (siriRing == null) {
            return;
        }
        try {
            siriRing.stopGlow();
            android.view.WindowManager wm = XiaoAiWatcher.hostWindowManager();
            if (wm == null) {
                wm = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
            }
            wm.removeView(siriRing);
        } catch (Throwable ignored) {
        }
        siriRing = null;
    }
    private void updatePillShape() {
        if (island == null) {
            return;
        }
        boolean siri = siriActive();
        // 小爱开启时：收掉岛内容和文字，只留 Apple智能效果；小爱关闭后恢复
        boolean siriOnly = siri && xiaoAiActive;
        // 效果显示时岛也保留（只叠一层屏幕边框光效，不再收掉内容）
        if (content != null) {
            content.setVisibility(View.VISIBLE);
        }
        if (siriOnly) {
            showSiriRing();
        } else if (!ringTestActive) {
            hideSiriRing();
        }
        if (siriGlow != null) {
            boolean islandGlow = siri && !(siriOnly && siriRing != null);
            siriGlow.setVisibility(islandGlow ? View.VISIBLE : View.GONE);
            if (islandGlow) {
                siriGlow.startGlow();
            } else {
                siriGlow.stopGlow();
            }
        }
        View target = pillBox != null ? pillBox : island;
        if (siri) {
            // 小爱模式：岛保持可见（玻璃底或纯黑底），光效只是叠加的边框
            boolean glass = Prefs.islandGlass(this);
            if (siriGlow != null) {
                siriGlow.setRingMode(true);
            }
            if (glass) {
                // 彩色边 + 玻璃岛：保留玻璃底，彩边作为外圈
                GradientDrawable bg = glassGradient(sheenT);
                bg.setCornerRadius(Math.min(lp.height / 2f, dp(46)));
                bg.setStroke(dp(1), 0x33FFFFFF);
                target.setBackground(bg);
            } else {
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(0xFF000000);
                bg.setCornerRadius(Math.min(lp.height / 2f, dp(46)));
                bg.setStroke(dp(1), 0x33FFFFFF);
                target.setBackground(bg);
            }
        } else {
            if (siriGlow != null) {
                siriGlow.setRingMode(false);
            }
            // 液态玻璃：上半深黑、下半微透；关闭时用纯黑
            GradientDrawable bg;
            if (Prefs.islandGlass(this)) {
                bg = glassGradient(sheenT);
            } else {
                bg = new GradientDrawable();
                bg.setColor(0xFF000000);
            }
            bg.setCornerRadius(Math.min(lp.height / 2f, dp(46)));
            bg.setStroke(dp(1), 0x33FFFFFF);
            target.setBackground(bg);
        }
    }

    private void applyPrefs(boolean force) {
        if (island == null) {
            return;
        }
        boolean ringSized = useRingSize();
        int w = ringSized ? ringSizeW() : dp(Prefs.w(this));
        int h = ringSized ? ringSizeH() : dp(Prefs.h(this));
        int x = ringSized ? dp(2) : Prefs.x(this);
        int y = ringSized ? dp(2) : Prefs.y(this);
        compactH = ringSized ? ringSizeH() : Math.max(dp(30), h);
        if (force || w != lp.width) {
            lp.width = w;
        }
        if (!expanded) {
            lp.height = h;
        }
        if (x >= 0) {
            lp.x = x;
        }
        if (y > 0) {
            lp.y = y;
        }
        if (Prefs.showOnLock(this)) {
            lp.flags |= android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED;
        } else {
            lp.flags &= ~android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED;
        }
        updatePillShape();
        applyTextStyle();
        applyIconStyle();
        try {
            activeWm().updateViewLayout(island, lp);
        } catch (Throwable ignored) {
        }
    }

    private void saveGeometry() {
        Prefs.save(this,
                lp.x,
                lp.y,
                dpToPx(lp.width),
                dpToPx(compactH));
    }

    /** 通知上岛：图标 + 标题（长文本跑马灯），点一下展开全文 */
    private String lastMusicTitle = null;
    private String lastMusicText = null;

    void showNotificationArt(String pkg, String title, String text,
                             android.graphics.Bitmap art) {
        if (musicMode && title != null && title.equals(lastMusicTitle)
                && text != null && text.equals(lastMusicText)) {
            return; // 同一首歌，别每 3 秒重置一次窗口
        }
        lastMusicTitle = title;
        lastMusicText = text;
        showNotification(pkg, title, text);
        musicMode = true;
        // 音乐岛保持紧凑胶囊，不要展开
        if (expanded) {
            ui.removeCallbacks(collapseTask);
            expanded = false;
            if (bodyView != null) {
                bodyView.setVisibility(View.GONE);
            }
            if (closeButton != null) {
                closeButton.setVisibility(View.GONE);
            }
        }
        lp.width = compactW;
        lp.height = compactH;
        try {
            activeWm().updateViewLayout(island, lp);
            updatePillShape();
        } catch (Throwable ignored) {
        }
        try {
            if (art != null && iconView != null) {
                iconView.setImageBitmap(art);
                iconView.setVisibility(View.VISIBLE);
            }
        } catch (Throwable ignored) {
        }
    }

    void showNotification(String pkg, String title, String text) {
        if (System.currentTimeMillis() < transientUntil) {
            return; // 正在显示音量/省电提示，别覆盖
        }
        IslandLog.log(this, "showNotification pkg=" + pkg + " title=" + title);
        if (island == null) {
            IslandLog.log(this, "showNotification ignored: island==null");
            return;
        }
        ui.removeCallbacks(collapseTask);
        ui.removeCallbacks(resetTask);
        hasNotification = true;
        musicMode = false;
        pendingPkg = pkg;
        expanded = false;
        // 清掉上一次的展开动画与 ✖ 按钮，避免卡住
        if (heightAnim != null) {
            heightAnim.cancel();
            heightAnim = null;
        }
        if (island != null) {
            island.animate().cancel();
            island.setScaleX(1f);
            island.setScaleY(1f);
        }
        if (closeButton != null) {
            closeButton.animate().cancel();
            closeButton.setAlpha(1f);
            closeButton.setVisibility(View.GONE);
        }
        if (bodyView != null) {
            bodyView.animate().cancel();
            bodyView.setAlpha(1f);
        }

        try {
            Drawable icon = getPackageManager().getApplicationIcon(pkg);
            iconView.setImageDrawable(icon);
            iconView.setVisibility(View.VISIBLE);
        } catch (Throwable ignored) {
            iconView.setVisibility(View.GONE);
        }

        try {
            if (titleView != null) {
                titleView.setTextColor(0xFFEDEDF2);
                titleView.setTextSize(12);
            }
            if (bodyView != null) {
                bodyView.setTextColor(0xFFEDEDF2);
                bodyView.setTextSize(11);
            }
        } catch (Throwable ignored) {
        }
        String head = title == null || title.isEmpty() ? text : title;
        titleView.setText(head == null ? "" : head);
        titleView.setSelected(true);
        bodyView.setText(text == null ? "" : text);
        bodyView.setVisibility(View.GONE);

        compactW = useRingSize() ? ringSizeW() : dp(Prefs.w(this));
        compactH = useRingSize() ? ringSizeH() : Math.max(dp(30), dp(Prefs.h(this)));
        // 音乐岛样式：标题淡绿、正文大一号
        try {
            if (titleView != null) {
                titleView.setTextColor(0xFF8CB8FF);
                titleView.setTextSize(13);
            }
            if (bodyView != null) {
                bodyView.setTextColor(0xFFFFFFFF);
                bodyView.setTextSize(12);
            }
        } catch (Throwable ignored) {
        }
        lp.width = compactW;
        lp.height = compactH;
        // 只有锚点有效时才用锚点，否则按设置的位置，避免岛跳到左上角
        int safeX = Prefs.x(this);
        int safeY = Prefs.y(this);
        int sw2 = getResources().getDisplayMetrics().widthPixels;
        if (anchorX > 0 && anchorY > 0) {
            lp.x = anchorX;
            lp.y = anchorY;
        } else if (safeX >= 0 && safeY > 0) {
            lp.x = clamp(safeX, 0, Math.max(0, sw2 - compactW));
            lp.y = safeY;
            anchorX = lp.x;
            anchorY = lp.y;
        }
        try {
            activeWm().updateViewLayout(island, lp);
            updatePillShape();
        } catch (Throwable ignored) {
        }

        if (!musicMode) {
            ui.postDelayed(resetTask, 15000);
        }
    }

    @Override
    public void onDestroy() {
        IslandLog.log(this, "IslandService.onDestroy running="
                + Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false));
        IslandBus.service = null;
        hideSiriRing();
        if (Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false)) {
            // 被系统杀掉（非用户停止）→ 4 秒后尝试复活
            try {
                AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) {
                    flags |= PendingIntent.FLAG_IMMUTABLE;
                }
                PendingIntent pi = PendingIntent.getBroadcast(this, 9,
                        new Intent(this, ReviveReceiver.class)
                                .setAction(ReviveReceiver.ACTION_REVIVE), flags);
                if (am != null) {
                    am.set(AlarmManager.RTC_WAKEUP,
                            System.currentTimeMillis() + 4000L, pi);
                }
            } catch (Throwable ignored) {
            }
        }
        Prefs.get(this).edit().putBoolean(Prefs.KEY_RUNNING, false).apply();
        ui.removeCallbacksAndMessages(null);
        ui.removeCallbacks(sizeGuardTask);
        ui.removeCallbacks(volumePollTask);
        ui.removeCallbacks(accWatchTask);
        if (siriGlow != null) {
            siriGlow.stopGlow();
        }
        try {
            unregisterReceiver(configReceiver);
        } catch (Throwable ignored) {
        }
        try {
            unregisterReceiver(wakeReceiver);
        } catch (Throwable ignored) {
        }

        try {
            unregisterReceiver(powerSaveReceiver);
        } catch (Throwable ignored) {
        }
        if (island != null) {
            try {
                activeWm().removeView(island);
            } catch (Throwable ignored) {
            }
            island = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private int dp(float v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private int dpToPx(int px) {
        float d = getResources().getDisplayMetrics().density;
        return Math.round(px / d);
    }
}
