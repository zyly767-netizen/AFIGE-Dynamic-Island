package com.afige.island;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private TextView overlayState;
    private TextView listenerState;
    private TextView appsCount;
    private TextView listenerDiag;
    private TextView batteryState;
    private TextView accState;
    private TextView shizukuState;
    private TextView wValue;
    private TextView hValue;

    private SeekBar wSlider;
    private SeekBar hSlider;
    private SeekBar xSlider;
    private SeekBar ySlider;

    private final TextView[] alignChips = new TextView[3];
    private final TextView[] iconSideChips = new TextView[2];

    /** 是否正跳去系统设置页（那时不要清任务卡，否则回来会被踢回桌面） */
    private boolean leavingForSettings = false;
    /** 程序化改开关状态时，忽略监听回调 */
    private boolean suppressSwitchCallback = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applySystemBarStyle();
        applyRecentsVisibility();
        migrateDefaults();
        buildUi();
        ShizukuHelper.init(new ShizukuHelper.ResultListener() {
            @Override
            public void onResult(boolean granted) {
                refreshShizukuState();
                refreshAccState();
            }
        });
        autoRequestShizuku();
        checkFirstRunTips();
    }

    /** 按「自动关闭应用卡片」开关决定任务卡是否出现在最近任务里 */
    private void applyRecentsVisibility() {
        try {
            boolean hide = Prefs.autoCloseRecent(this);
            android.app.ActivityManager am =
                    (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) {
                return;
            }
            for (android.app.ActivityManager.AppTask task : am.getAppTasks()) {
                task.setExcludeFromRecents(hide);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean dark() {
        return resolveDark();
    }

    private boolean systemDark() {
        return (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private boolean resolveDark() {
        int mode = Prefs.themeMode(this);
        if (mode == 1) {
            return true;
        }
        if (mode == 2) {
            return false;
        }
        return systemDark();
    }

    private int uiBg() {
        return dark() ? 0xFF0B1210 : 0xFFF6F7F5;
    }

    private int uiCard() {
        return dark() ? 0xFF14201B : 0xFFFFFFFF;
    }

    private int uiTitle() {
        return dark() ? 0xFFEAF2EE : 0xFF10201A;
    }

    private int uiSub() {
        return dark() ? 0xFF90A39A : 0xFF7C8A83;
    }

    private int uiAccent() {
        boolean blueTheme = Prefs.accent(this) == 1 || Prefs.uiStyle(this) == 1;
        if (blueTheme) {
            return dark() ? 0xFF6EA8FF : 0xFF0A84FF;
        }
        return dark() ? 0xFF7FD1A6 : 0xFF2F6B4F;
    }

    private int uiAccentSoft() {
        if (Prefs.uiStyle(this) == 1) {
            return dark() ? 0xFF14243A : 0xFFE6F0FF;
        }
        return dark() ? 0xFF1B2A21 : 0xFFE3F0E8;
    }

    private int uiLink() {
        return dark() ? 0xFF6FD3A6 : 0xFF2E7D5B;
    }

    /** 按主题重新着色整棵视图树 */
    private void applyThemeColors(View root) {
        boolean d = dark();
        try {
            root.setBackgroundColor(uiBg());
        } catch (Throwable ignored) {
        }
        tintTree(root, d);
        if (Prefs.uiStyle(this) == 0) {
            mergeAll(root);
        }
    }

    private void mergeAll(View v) {
        try {
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                mergeCardRuns(g);
                for (int i = 0; i < g.getChildCount(); i++) {
                    mergeAll(g.getChildAt(i));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** 把连续的卡片合并成一整块白色列表（首尾圆角、中间直角） */
    private void mergeCardRuns(ViewGroup parent) {
        try {
            int n = parent.getChildCount();
            int i = 0;
            while (i < n) {
                if (!"uiCard".equals(parent.getChildAt(i).getTag())) {
                    i++;
                    continue;
                }
                int start = i;
                while (i < n && "uiCard".equals(parent.getChildAt(i).getTag())) {
                    i++;
                }
                int end = i; // [start, end)
                for (int k = start; k < end; k++) {
                    View child = parent.getChildAt(k);
                    boolean first = k == start;
                    boolean last = k == end - 1;
                    GradientDrawable bg = new GradientDrawable();
                    float r = dp(22);
                    float tl = first ? r : 0f;
                    float tr = first ? r : 0f;
                    float br = last ? r : 0f;
                    float bl = last ? r : 0f;
                    bg.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
                    bg.setColor(uiCard());
                    bg.setStroke(dp(1), dark() ? 0x1FFFFFFF : 0xFFE6EBE5);
                    child.setBackground(bg);
                    child.setElevation(0f);
                    ViewGroup.LayoutParams lp = child.getLayoutParams();
                    if (lp instanceof LinearLayout.LayoutParams) {
                        LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) lp;
                        llp.bottomMargin = last ? dp(14) : 0;
                        llp.topMargin = 0;
                        child.setLayoutParams(llp);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void tintTree(View v, boolean d) {
        try {
            if ("uiCard".equals(v.getTag())) {
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(dp(28));
                bg.setColor(uiCard());
                bg.setStroke(dp(1), d ? 0x1FFFFFFF : 0xFFE6EBE5);
                v.setBackground(bg);
                v.setElevation(dp(d ? 0 : 3));
            }
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                int c = tv.getCurrentTextColor();
                tv.setTextColor(mapColor(c, d));
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    tintTree(g.getChildAt(i), d);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private int mapColor(int c, boolean d) {
        if (c == 0xFF0A84FF || c == 0xFF6EA8FF) {
            return uiAccent();
        }
        if (c == 0xFF8A8A93 || c == 0xFF5A5A66 || c == 0xFF7B7F87) {
            return uiSub();
        }
        if (c == 0xFF10131A || c == 0xFFEDF0F4 || c == 0xFFE3E7EC) {
            return uiTitle();
        }
        if (c == 0xFFE5484D) {
            return d ? 0xFFFF6B6B : 0xFFD93036;
        }
        return c;
    }

    /** 递归把所有文字设为粗体 */
    private void boldifyAll(View v) {
        try {
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            }
            if (v instanceof android.view.ViewGroup) {
                android.view.ViewGroup g = (android.view.ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    boldifyAll(g.getChildAt(i));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private int navBarHeight() {
        try {
            int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            if (id > 0) {
                return getResources().getDimensionPixelSize(id);
            }
        } catch (Throwable ignored) {
        }
        return dp(16);
    }

    /** 状态栏/导航栏跟随浅色界面 */
    private void applySystemBarStyle() {
        try {
            int barColor = uiBg();
            getWindow().setStatusBarColor(barColor);
            getWindow().setNavigationBarColor(0x00000000);
            if (Build.VERSION.SDK_INT >= 30) {
                int light = dark() ? 0
                        : (android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                getWindow().getDecorView().getWindowInsetsController()
                        .setSystemBarsAppearance(light, light);
            } else if (Build.VERSION.SDK_INT >= 23) {
                int flags = getWindow().getDecorView().getSystemUiVisibility();
                if (!dark()) {
                    flags |= android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags &= ~android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    flags |= android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                getWindow().getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 一次性修正历史版本的默认值 */
    private void migrateDefaults() {
        if (!Prefs.get(this).getBoolean("siriDefaultV3", false)) {
            Prefs.get(this).edit()
                    .putBoolean(Prefs.KEY_SIRI_STYLE, false)
                    .putBoolean("siriDefaultV3", true)
                    .apply();
        }
    }

    @Override
    protected void onResume() {
        boolean nowRunning = Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false);
        if (nowRunning != lastRunningState) {
            recreate();
        }
        super.onResume();
        leavingForSettings = false;
        if (barHostView != null) {
            barHostView.removeCallbacks(backdropLoop);
            barHostView.postDelayed(backdropLoop, 300);
        }
        refreshStates();
        syncSliders();
        refreshAlignChips();
        refreshIconChips();
        refreshShizukuState();
        refreshAccState();
        autoRequestShizuku();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (Prefs.themeMode(this) == 0) {
            recreate();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (barHostView != null) {
            barHostView.removeCallbacks(scrollBackdropTask);
        }
        // 说明：不再调用 finishAndRemoveTask()。
        // 某些机型（MIUI）在任务被移除时会把整个进程（含前台服务）一起回收，
        // 表现为「一离开前台灵动岛就消失」。现在改为清单里 excludeFromRecents，
        // 任务卡本来就不显示，也就不用移除任务了。
        IslandLog.log(this, "MainActivity.onStop (running="
                + Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false) + ")");
    }

    private void autoRequestShizuku() {
        if (ShizukuHelper.status() == 1) {
            ShizukuHelper.requestPermission();
        }
    }

    // ---------------- 界面 ----------------

    private FrameLayout contentHost;
    private ScrollView settingsScroll;
    private ScrollView homeScroll;
    private TextView runStateChip;
    private TextView tabHome;
    private boolean lastRunningState;
    private View contentRootForGlass;
    private View barWebView;
    private View barHostView;
    private TextView tabSettings;
    private static android.webkit.WebView sWeb;
    private static MainActivity sCurrent;
    private final Runnable scrollBackdropTask = new Runnable() {
        @Override
        public void run() {
            pushBarBackdrop();
        }
    };

    private void buildUi() {
        lastRunningState = Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false);
        if (Prefs.uiStyle(this) == 1) {
            try {
                getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                        dark() ? 0xFF000000 : 0xFFF5F5F5));
            } catch (Throwable ignored) {
            }
            setContentView(com.afige.island.MiuixHome.create(
                    this, dark(),
                    Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false),
                    Prefs.volumeIsland(this), Prefs.powerSaveIsland(this), Prefs.musicIsland(this),
                    Prefs.islandGlass(this),
                    Prefs.get(this).getBoolean(Prefs.KEY_SIRI_AUTO, false),
                    Prefs.get(this).getBoolean(Prefs.KEY_LOCK_POS, false),
                    Prefs.get(this).getBoolean(Prefs.KEY_AUTO_CLOSE_RECENT, false),
                    Prefs.get(this).getBoolean(Prefs.KEY_LANDSCAPE_HIDE, false),
                    Prefs.allApps(this),
                    Prefs.cancelSystem(this),
                    verName(),
                    Prefs.w(this), Prefs.h(this), uiAccent(),
                    new com.afige.island.MiuixHome.Cb() {
                        @Override public void onAction(String kind) {
                            try {
                                if ("overlay".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:" + getPackageName())));
                                } else if ("notif".equals(kind)) {
                                    startActivity(new Intent(
                                            "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                                } else if ("shizuku".equals(kind)) {
                                    ShizukuHelper.requestPermission();
                                } else if ("lock".equals(kind)) {
                                    Prefs.get(MainActivity.this).edit()
                                            .putBoolean(Prefs.KEY_SHOW_LOCK,
                                                    !Prefs.showOnLock(MainActivity.this)).apply();
                                    pushUpdate();
                                    recreate();
                                } else if ("checkUpdate".equals(kind)) {
                                    runUpdateCheck(true);
                                } else if ("accent_green".equals(kind)) {
                                    Prefs.get(MainActivity.this).edit()
                                            .putInt(Prefs.KEY_ACCENT, 0).apply();
                                    recreate();
                                } else if ("accent_blue".equals(kind)) {
                                    Prefs.get(MainActivity.this).edit()
                                            .putInt(Prefs.KEY_ACCENT, 1).apply();
                                    recreate();
                                } else if ("installperm".equals(kind) || "unknown".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:" + getPackageName())));
                                } else if ("unknown".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:" + getPackageName())));
                                } else if ("apps".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                                } else if ("test".equals(kind)) {
                                    Intent it = new Intent(MainActivity.this, IslandService.class);
                                    it.setAction(IslandService.ACTION_TEST);
                                    startService(it);
                                } else if ("exportLog".equals(kind)) {
                                    String txt = IslandLog.read(MainActivity.this);
                                    java.io.File f = new java.io.File(
                                            "/sdcard/Download/AFIGE/island-log.txt");
                                    java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                                    fos.write(txt.getBytes("UTF-8"));
                                    fos.close();
                                    toast("日志已导出到 Download/AFIGE/island-log.txt");
                                } else if ("battery".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                                } else if ("autostart".equals(kind)) {
                                    startActivity(new Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:" + getPackageName())));
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                        @Override public void onUiStyle(boolean miuix) {
                            Prefs.get(MainActivity.this).edit()
                                    .putInt(Prefs.KEY_UI_STYLE, miuix ? 1 : 0).apply();
                            recreate();
                        }
                        @Override public void onDark(boolean on) {
                            Prefs.get(MainActivity.this).edit()
                                    .putInt(Prefs.KEY_THEME_MODE, on ? 1 : 2).apply();
                            recreate();
                        }
                        @Override public void onFollowSystem(boolean on) {
                            Prefs.get(MainActivity.this).edit()
                                    .putInt(Prefs.KEY_THEME_MODE, on ? 0 : (resolveDark() ? 1 : 2)).apply();
                            recreate();
                        }
                        @Override public void onPickApps() { pickApps(); }
                        @Override public void onAccAuto(boolean on) {
                            Prefs.get(MainActivity.this).edit()
                                    .putBoolean(Prefs.KEY_ACC_AUTO, on).apply();
                            pushUpdate();
                        }
                        @Override public void onRestoreAcc() { restoreAccessibility(); }
                        @Override public void onNotifyToggle(String key, boolean on) {
                            if ("all".equals(key)) {
                                Prefs.get(MainActivity.this).edit()
                                        .putBoolean(Prefs.KEY_ALL_APPS, on)
                                        .remove(Prefs.KEY_ONLY_SELECTED).apply();
                            } else {
                                Prefs.get(MainActivity.this).edit()
                                        .putBoolean(Prefs.KEY_CANCEL_SYSTEM, on).apply();
                            }
                            pushUpdate();
                        }
                        @Override public void onAlign(int v) {
                            Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ALIGN, v).apply();
                            pushUpdate();
                        }
                        @Override public void onTextOffset(int v) {
                            Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_TEXT_OFFSET, v).apply();
                            pushUpdate();
                        }
                        @Override public void onIconSide(int v) {
                            Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ICON_SIDE, v).apply();
                            pushUpdate();
                        }
                        @Override public void onIconOffset(int v) {
                            Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ICON_OFFSET, v).apply();
                            pushUpdate();
                        }
                        @Override public void onSize(int w, int h) {
                            Prefs.get(MainActivity.this).edit()
                                    .putInt(Prefs.KEY_W, w).putInt(Prefs.KEY_H, h).apply();
                            pushUpdate();
                        }
                        @Override public void onToggle(String key, boolean on) {
                            if ("volume".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_VOLUME_ISLAND, on).apply();
                            } else if ("power".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_POWERSAVE_ISLAND, on).apply();
                            } else if ("glass".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_ISLAND_GLASS, on).apply();
                            } else if ("lock".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_LOCK_POS, on).apply();
                            } else if ("autoClose".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_AUTO_CLOSE_RECENT, on).apply();
                            } else if ("landscape".equals(key)) {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_LANDSCAPE_HIDE, on).apply();
                            } else if ("siri".equals(key)) {
                                if (on) {
                                    // 开启前必须验证码；取消则保持关闭
                                    Prefs.get(MainActivity.this).edit()
                                            .putBoolean(Prefs.KEY_SIRI_AUTO, false).apply();
                                    showUnlockDialog();
                                    recreate();
                                    return;
                                }
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_SIRI_AUTO, on).apply();
                            } else {
                                Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_MUSIC_ISLAND, on).apply();
                            }
                            pushUpdate();
                        }
                    }));
            return;
        }
        try {
            getWindow().setBackgroundDrawableResource(R.drawable.bg_weilong);
        } catch (Throwable ignored) {
        }
        LiquidSwitch.setAccent(uiAccent());
        com.afige.island.UiTheme.INSTANCE.setAccent(uiAccent());
        FrameLayout host = new FrameLayout(this);
        host.setBackgroundColor(0x00000000);
        ImageView bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        java.io.File custom = new java.io.File(getFilesDir(), "bg_custom.jpg");
        if (custom.exists()) {
            bgImage.setImageBitmap(android.graphics.BitmapFactory.decodeFile(custom.getAbsolutePath()));
        } else {
            bgImage.setImageResource(R.drawable.bg_weilong);
        }
        host.addView(bgImage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        contentHost = host;

        ScrollView scroll = new ScrollView(this);
        homeScroll = scroll;
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(0x00000000);
        scroll.setPadding(0, dp(38), 0, dp(96));
        host.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(root);

        boolean newUi = true;

        // ---------- 新版顶栏 ----------
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView pageTitle = new TextView(this);
        pageTitle.setText("灵动岛");
        pageTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        pageTitle.setTypeface(Typeface.DEFAULT_BOLD);
        pageTitle.setTextColor(uiTitle());
        pageTitle.setGravity(Gravity.CENTER);
        topBar.addView(pageTitle, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(12);
        if (newUi) {
            root.addView(topBar, topLp);
        } else {
            RainbowTitle legacyTitle = new RainbowTitle(this);
            legacyTitle.setText("灵动岛");
            legacyTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
            legacyTitle.setTypeface(Typeface.DEFAULT_BOLD);
            legacyTitle.setTextColor(dark() ? 0xFFFFFFFF : 0xFF12151B);
            legacyTitle.setPadding(dp(2), dp(4), dp(2), dp(4));
            root.addView(legacyTitle);
            TextView legacySub = new TextView(this);
            legacySub.setText("黑色胶囊常驻 · 可拖动缩放 · 通知上岛");
            legacySub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            legacySub.setTextColor(uiSub());
            LinearLayout.LayoutParams lsp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lsp.topMargin = dp(6);
            lsp.bottomMargin = dp(10);
            root.addView(legacySub, lsp);
        }

        // ---------- 两枚胶囊：运行状态 / 测试通知（库的液态玻璃按钮）----------
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        View segButtons = com.afige.island.GlassButtons.create(
                this, this,
                Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false),
                dark(), uiAccent(), dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassButtons.Cb() {
                    @Override
                    public void onRun() {
                        if (Prefs.get(MainActivity.this).getBoolean(Prefs.KEY_RUNNING, false)) {
                            stopIsland();
                        } else {
                            startIsland();
                        }
                    }

                    @Override
                    public void onTest() {
                        try {
                            Intent it = new Intent(MainActivity.this, IslandService.class);
                            it.setAction(IslandService.ACTION_TEST);
                            startService(it);
                        } catch (Throwable t) {
                            toast("发送测试通知失败");
                        }
                    }
                });
        seg.addView(segButtons, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segLp.bottomMargin = dp(16);
        if (newUi) {
            root.addView(seg, segLp);
        }
        // 运行状态由 Compose 按钮自己刷新

        // ---------- 权限 ----------
        root.addView(sectionLabel("权限"));
        View permCard = com.afige.island.GlassTextCard.create(
                this,
                new String[]{
                        "✓ 悬浮窗权限",
                        "开启悬浮窗权限",
                        "✓ 通知使用权",
                        "开启通知使用权",
                        "申请 Shizuku 授权",
                        "锁屏显示：" + (Prefs.showOnLock(this) ? "开（点这里关闭）" : "关（点这里开启）"),
                        "获取应用列表（点这里授权）",
                        "安装未知应用权限（点这里授权）"
                },
                new boolean[]{false, true, false, true, true, true, true, true},
                dark(),
                new com.afige.island.GlassTextCard.Cb() {
                    @Override public void onRow(int i) {
                        try {
                            if (i == 1) {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:" + getPackageName())));
                            } else if (i == 3) {
                                startActivity(new Intent(
                                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                            } else if (i == 4) {
                                ShizukuHelper.requestPermission();
                            } else if (i == 5) {
                                Prefs.get(MainActivity.this).edit()
                                        .putBoolean(Prefs.KEY_SHOW_LOCK,
                                                !Prefs.showOnLock(MainActivity.this)).apply();
                                pushUpdate();
                                recreate();
                            } else if (i == 6) {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                            } else if (i == 7) {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName())));
                            } else if (i == 7) {
                                Intent it = new Intent(
                                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName()));
                                startActivity(it);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                });
        root.addView(permCard);

                root.addView(sectionLabel("大小与位置（也可直接拖动、双指缩放岛上）"));
        View sizeCard = com.afige.island.SizeCard.create(
                this, Prefs.w(this), Prefs.h(this),
                Prefs.get(this).getInt(Prefs.KEY_X, -1),
                Prefs.get(this).getInt(Prefs.KEY_Y, 60),
                dark(), dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.SizeCard.Cb() {
                    @Override public void onW(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_W, v).apply();
                        pushUpdate();
                    }
                    @Override public void onH(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_H, v).apply();
                        pushUpdate();
                    }
                    @Override public void onX(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_X, v).apply();
                        pushUpdate();
                    }
                    @Override public void onY(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_Y, v).apply();
                        pushUpdate();
                    }
                });
        root.addView(sizeCard);

        // ---------- 小米专属功能 ----------
        root.addView(sectionLabel("小米专属功能"));

        View siriCard = com.afige.island.GlassCard.create(
                this, "✨", "Apple智能效果", "彩光围绕屏幕边框",
                Prefs.get(this).getBoolean(Prefs.KEY_SIRI_AUTO, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        if (on) {
                            // 打开前先验证码；成功后由弹窗写入并重建
                            Prefs.get(MainActivity.this).edit()
                                    .putBoolean(Prefs.KEY_SIRI_AUTO, false).apply();
                            showUnlockDialog();
                            return;
                        }
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_SIRI_AUTO, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(siriCard);
        View siriTestCard = com.afige.island.GlassTextCard.create(
                this,
                new String[]{"▶ 测试动效（持续 15 秒）"},
                new boolean[]{true},
                dark(),
                new com.afige.island.GlassTextCard.Cb() {
                    @Override public void onRow(int i) {
                        try {
                            Intent it = new Intent(MainActivity.this, IslandService.class);
                            it.setAction(IslandService.ACTION_SIRI_TEST);
                            startService(it);
                        } catch (Throwable ignored) {
                        }
                    }
                });
        root.addView(siriTestCard);

        View siriAccCard = com.afige.island.GlassTextCard.create(
                this,
                new String[]{
                        "✓ 无障碍服务已开启（用于检测超级小爱）",
                        "开启无障碍服务"
                },
                new boolean[]{false, true},
                dark(),
                new com.afige.island.GlassTextCard.Cb() {
                    @Override public void onRow(int i) {
                        if (i == 1) {
                            pickBackground();
                            return;
                        } else if (i == 2) {
                            try {
                                java.io.File f = new java.io.File(getFilesDir(), "bg_custom.jpg");
                                if (f.exists()) f.delete();
                                recreate();
                            } catch (Throwable ignored) {
                            }
                            return;
                        }
                        if (i == 3) {
                            try {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                });
        root.addView(siriAccCard);

        // ---------- 文字位置 ----------
        root.addView(sectionLabel("位置"));
        View lockCard = com.afige.island.GlassCard.create(
                this, "📍", "位置固定", "开启后无法拖动灵动岛，防止误触移动",
                Prefs.get(this).getBoolean(Prefs.KEY_LOCK_POS, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putBoolean(Prefs.KEY_LOCK_POS, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(lockCard);

        // ---------- 音量岛 ----------
        root.addView(sectionLabel("音量岛"));
        View volCard = com.afige.island.GlassCard.create(
                this, "🔊", "音量岛", "按音量键时在岛上显示音量条",
                Prefs.volumeIsland(this), dark(), dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putBoolean(Prefs.KEY_VOLUME_ISLAND, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(volCard);

        // ---------- 省电模式岛 ----------
        root.addView(sectionLabel("省电模式岛"));
        View powerCard = com.afige.island.GlassCard.create(
                this, "⚡", "省电模式岛", "开启省电模式时在岛上提示 2 秒",
                Prefs.get(this).getBoolean(Prefs.KEY_POWERSAVE_ISLAND, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_POWERSAVE_ISLAND, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(powerCard);

        // ---------- 音乐岛 ----------
        root.addView(sectionLabel("音乐岛"));
        View musicCard = com.afige.island.GlassCard.create(
                this, "🎵", "音乐岛", "自动识别所有音乐应用",
                Prefs.get(this).getBoolean(Prefs.KEY_MUSIC_ISLAND, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_MUSIC_ISLAND, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(musicCard);


        // ---------- 灵动岛外观 ----------

        root.addView(sectionLabel("灵动岛外观"));
        View glassCard = com.afige.island.GlassCard.create(
                this, "🫧", "液态玻璃白色岛", "上半浅黑、下半透明，带一点深色；关闭则为纯黑",
                Prefs.get(this).getBoolean(Prefs.KEY_ISLAND_GLASS, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_ISLAND_GLASS, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(glassCard);

        // ---------- 自动恢复无障碍 ----------
        root.addView(sectionLabel("自动恢复无障碍（MIUI 长期不用会关掉）"));
        View accCard = com.afige.island.GlassActionCard.create(
                this, "无障碍服务", "被关闭时自动重新开启（需 Shizuku）",
                "立即恢复无障碍（用 Shizuku）",
                Prefs.get(this).getBoolean(Prefs.KEY_ACC_AUTO, true), dark(),
                new com.afige.island.GlassActionCard.Cb() {
                    @Override public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putBoolean(Prefs.KEY_ACC_AUTO, on).apply();
                        pushUpdate();
                    }
                    @Override public void onAction() { restoreAccessibility(); }
                });
        root.addView(accCard);

        // ---------- 后台保活 ----------
        root.addView(sectionLabel("后台保活（防止灵动岛被系统杀掉）"));
        View keepCard = com.afige.island.GlassTextCard.create(
                this,
                new String[]{
                        "✓ 电池优化：已关闭（不会被省电策略杀）",
                        "关闭电池优化",
                        "自启动权限（MIUI/EMUI/ColorOS 等机型需要）",
                        "打开自启动设置"
                },
                new boolean[]{false, true, false, true},
                dark(),
                new com.afige.island.GlassTextCard.Cb() {
                    @Override public void onRow(int i) {
                        try {
                            if (i == 1) {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                            } else if (i == 3) {
                                Intent it = new Intent(
                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + getPackageName()));
                                startActivity(it);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                });
        root.addView(keepCard);

        // ---------- 大小与位置 ----------




        root.addView(sectionLabel("文字位置（文字被摄像头挡住时调这里）"));
        View alignCard = com.afige.island.PosCard.create(
                this,
                Prefs.get(this).getInt(Prefs.KEY_ALIGN, 1),
                Prefs.get(this).getInt(Prefs.KEY_TEXT_OFFSET, 0),
                Prefs.get(this).getInt(Prefs.KEY_ICON_SIDE, 0),
                Prefs.get(this).getInt(Prefs.KEY_ICON_OFFSET, 0),
                dark(), dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.PosCard.Cb() {
                    @Override public void onAlign(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ALIGN, v).apply();
                        pushUpdate();
                    }
                    @Override public void onTextOffset(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_TEXT_OFFSET, v).apply();
                        pushUpdate();
                    }
                    @Override public void onIconSide(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ICON_SIDE, v).apply();
                        pushUpdate();
                    }
                    @Override public void onIconOffset(int v) {
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.KEY_ICON_OFFSET, v).apply();
                        pushUpdate();
                    }
                });
        root.addView(alignCard);

        // ---------- 通知上岛 ----------
        root.addView(sectionLabel("通知上岛"));
        View notifyCard = com.afige.island.GlassNotifyCard.create(
                this,
                "监听：已连接 · 只显示已勾选的应用",
                Prefs.allApps(this),
                Prefs.cancelSystem(this),
                dark(),
                new com.afige.island.GlassNotifyCard.Cb() {
                    @Override public void onPickApps() { pickApps(); }
                    @Override public void onAllApps(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putBoolean(Prefs.KEY_ALL_APPS, on)
                                .remove(Prefs.KEY_ONLY_SELECTED).apply();
                        pushUpdate();
                    }
                    @Override public void onCancelSystem(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putBoolean(Prefs.KEY_CANCEL_SYSTEM, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(notifyCard);

        // ---------- 自动关闭应用卡片 ----------
        View autoCard = com.afige.island.GlassCard.create(
                this, "🗂", "自动关闭应用卡片", "退出后从最近任务里移除，防止误划关掉灵动岛",
                Prefs.get(this).getBoolean(Prefs.KEY_AUTO_CLOSE_RECENT, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_AUTO_CLOSE_RECENT, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(autoCard);

        View landCard = com.afige.island.GlassCard.create(
                this, "📱", "横屏时自动关闭", "横屏看视频玩游戏时自动隐藏，转回竖屏恢复",
                Prefs.get(this).getBoolean(Prefs.KEY_LANDSCAPE_HIDE, false), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit().putBoolean(Prefs.KEY_LANDSCAPE_HIDE, on).apply();
                        pushUpdate();
                    }
                });
        root.addView(landCard);

        // ---------- 启动 / 停止 ----------
        TextView startBtn = new TextView(this);
        startBtn.setText("启动灵动岛");
        startBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        startBtn.setTypeface(Typeface.DEFAULT_BOLD);
        startBtn.setTextColor(0xFFFFFFFF);
        startBtn.setGravity(Gravity.CENTER);
        GradientDrawable startBg = new GradientDrawable();
        startBg.setCornerRadius(dp(30));
        startBg.setColor(0xFF2E7D5B);
        startBtn.setBackground(startBg);
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        sbp.topMargin = dp(18);
        if (!newUi) {
            root.addView(startBtn, sbp);
        }
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startIsland();
            }
        });

        TextView stopBtn = new TextView(this);
        stopBtn.setText("停止灵动岛");
        stopBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        stopBtn.setTextColor(0xFFE5484D);
        stopBtn.setGravity(Gravity.CENTER);
        GradientDrawable stopBg = new GradientDrawable();
        stopBg.setCornerRadius(dp(30));
        stopBg.setStroke(dp(1), 0x66E5484D);
        stopBg.setColor(0x0FE5484D);
        stopBtn.setBackground(stopBg);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        stp.topMargin = dp(10);
        if (!newUi) {
            root.addView(stopBtn, stp);
        }
        stopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 先标记为用户主动停止，避免看门狗把服务又拉起来
                Prefs.get(MainActivity.this).edit()
                        .putBoolean(Prefs.KEY_RUNNING, false).apply();
                stopService(new Intent(MainActivity.this, IslandService.class));
                refreshStates();
                toast("灵动岛已停止");
            }
        });

        TextView testBtn = new TextView(this);
        testBtn.setText("测试通知");
        testBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        testBtn.setTextColor(uiAccent());
        testBtn.setGravity(Gravity.CENTER);
        GradientDrawable testBg = new GradientDrawable();
        testBg.setCornerRadius(dp(30));
        testBg.setStroke(dp(1), 0x660A84FF);
        testBg.setColor(0x0F0A84FF);
        testBtn.setBackground(testBg);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        tbp.topMargin = dp(10);
        if (!newUi) {
            root.addView(testBtn, tbp);
        }
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!Prefs.get(MainActivity.this).getBoolean(Prefs.KEY_RUNNING, false)) {
                    toast("先启动灵动岛");
                    return;
                }
                Intent i = new Intent(MainActivity.this, IslandService.class);
                i.setAction(IslandService.ACTION_TEST);
                startService(i);
            }
        });

        // ===== 设置页 =====
        settingsScroll = new ScrollView(this);
        settingsScroll.setPadding(0, dp(38), 0, dp(96));
        settingsScroll.setBackgroundColor(0x00000000);
        settingsScroll.setClipToPadding(false);
        settingsScroll.setClipToPadding(false);
        settingsScroll.setBackgroundColor(0x00000000);
        settingsScroll.setVisibility(View.GONE);
        LinearLayout settingsRoot = new LinearLayout(this);
        settingsRoot.setOrientation(LinearLayout.VERTICAL);
        settingsRoot.setBackgroundColor(0x00000000);
        settingsRoot.setPadding(dp(20), dp(28), dp(20), dp(24));
        settingsScroll.addView(settingsRoot);
        host.addView(settingsScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextView sTitle = new TextView(this);
        sTitle.setText("设置");
        sTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        sTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sTitle.setTextColor(0xFF10131A);
        settingsRoot.addView(sTitle);

        settingsRoot.addView(sectionLabel("界面"));
        View uiCard = com.afige.island.GlassChoiceCard.create(
                this, "选择界面", "原生界面为液态玻璃，miuix 为 HyperOS 风格",
                new String[]{"原生界面", "miuix"},
                Prefs.uiStyle(this) == 0 ? 0 : 1, dark(),
                new com.afige.island.GlassChoiceCard.Cb() {
                    @Override public void onPick(int i) {
                        Prefs.get(MainActivity.this).edit()
                                .putInt(Prefs.KEY_UI_STYLE, i == 0 ? 0 : 1).apply();
                        recreate();
                    }
                });
        settingsRoot.addView(uiCard);

        View accentCard = com.afige.island.GlassChoiceCard.create(
                this, "主题色", "开关、按钮、底栏跟随所选颜色",
                new String[]{"绿色", "蓝色"},
                Prefs.accent(this), dark(),
                new com.afige.island.GlassChoiceCard.Cb() {
                    @Override public void onPick(int i) {
                        Prefs.get(MainActivity.this).edit()
                                .putInt(Prefs.KEY_ACCENT, i).apply();
                        recreate();
                    }
                });
        settingsRoot.addView(accentCard);



        settingsRoot.addView(sectionLabel("外观"));
        View darkCard = com.afige.island.GlassCard.create(
                this, "🌙", "深色模式", "开关深色/浅色主题（跟随系统时以系统为准）",
                Prefs.themeMode(this) == 0 ? systemDark() : resolveDark(), dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putInt(Prefs.KEY_THEME_MODE, on ? 1 : 2).apply();
                        recreate();
                    }
                });
        settingsRoot.addView(darkCard);

        View autoThemeCard = com.afige.island.GlassCard.create(
                this, "🌗", "跟随系统", "打开后深色/浅色随手机系统自动切换",
                Prefs.themeMode(this) == 0, dark(),
                dark() ? 0xFF0B1210 : 0xFFF6F7F5,
                new com.afige.island.GlassCard.Cb() {
                    @Override
                    public void onToggle(boolean on) {
                        Prefs.get(MainActivity.this).edit()
                                .putInt(Prefs.KEY_THEME_MODE, on ? 0 : (resolveDark() ? 1 : 2))
                                .apply();
                        recreate();
                    }
                });
        settingsRoot.addView(autoThemeCard);

        settingsRoot.addView(sectionLabel("关于"));
        View aboutCard = com.afige.island.GlassTextCard.create(
                this,
                new String[]{
                        "版本：" + verName(),
                        "自选背景图片（原生界面）",
                        "恢复默认背景",
                        "官网",
                        "QQ群号：1132600154",
                        "自由玲耶制作"
                },
                new boolean[]{false, true, true, true, true, false},
                dark(),
                new com.afige.island.GlassTextCard.Cb() {
                    @Override public void onRow(int i) {
                        if (i == 1) {
                            pickBackground();
                            return;
                        } else if (i == 2) {
                            try {
                                java.io.File f = new java.io.File(getFilesDir(), "bg_custom.jpg");
                                if (f.exists()) f.delete();
                                recreate();
                            } catch (Throwable ignored) {
                            }
                            return;
                        }
                        if (i == 3) {
                            try {
                                startActivity(new Intent(Intent.ACTION_VIEW,
                                        Uri.parse("https://afigeldd.netlify.app")));
                            } catch (Throwable ignored) {
                            }
                        } else if (i == 4) {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                                        "QQ群号", "1132600154"));
                                toast("QQ群号 1132600154 已复制");
                            }
                        }
                    }
                });
        settingsRoot.addView(aboutCard);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(10);
        settingsRoot.addView(buildUpdateCard(), ulp);

        // 署名已并入玻璃「关于」卡，删除原来的独立卡片


        // ===== 液态玻璃底栏（Kyant 库，layerBackdrop 真实折射）=====
        setContentView(com.afige.island.GlassBarHost.create(
                this, this, host, dark(), 0,
                new com.afige.island.GlassBarHost.TabCallback() {
                    @Override
                    public void onSelect(int index) {
                        showTab(index == 0);
                    }
                }));
        boldifyAll(host);
        applyThemeColors(host);
        showTab(true);

        View homeSpacer = new View(this);
        root.addView(homeSpacer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(120)));
        View settingsSpacer = new View(this);
        settingsRoot.addView(settingsSpacer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(120)));

        android.view.View.OnScrollChangeListener scroller =
                new android.view.View.OnScrollChangeListener() {
                    @Override
                    public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
                        if (barHostView == null) {
                            return;
                        }
                        barHostView.removeCallbacks(scrollBackdropTask);
                        barHostView.postDelayed(scrollBackdropTask, 50);
                    }
                };
        android.view.View.OnScrollChangeListener cardRefresh =
                new android.view.View.OnScrollChangeListener() {
                    @Override
                    public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
                        // 卡片背景是按"卡片在窗口中的位置"取样的，滚动后必须重绘
                        invalidateCards(contentHost);
                    }
                };
        scroll.setOnScrollChangeListener(cardRefresh);
        settingsScroll.setOnScrollChangeListener(cardRefresh);

        refreshAlignChips();
        refreshIconChips();
    }

    /** 创建并加载库版底栏 WebView */
    private android.webkit.WebView obtainGlassWebView() {
        final android.webkit.WebView wv = new android.webkit.WebView(this);
        wv.setBackgroundColor(0x00000000);
        wv.setVerticalScrollBarEnabled(false);
        wv.setHorizontalScrollBarEnabled(false);
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        android.webkit.WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        wv.setWebViewClient(new android.webkit.WebViewClient() {
            @Override
            public void onPageFinished(android.webkit.WebView view, String url) {
                view.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        pushBarBackdrop();
                    }
                }, 350);
            }
        });
        wv.addJavascriptInterface(new GlassBridge(), "Android");
        wv.loadUrl("file:///android_asset/glass_bar.html");
        return wv;
    }

    /** 液�态玻璃底栏 → 原生回调 */

    private class GlassBridge {
        @android.webkit.JavascriptInterface
        public void ready() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (barWebView != null) {
                        barWebView.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (barWebView != null) {
                                    barWebView.setVisibility(View.VISIBLE);
                                }
                            }
                        }, 120);
                    }
                }
            });
        }

        @android.webkit.JavascriptInterface
        public void tab(final String which) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showTab("home".equals(which));
                }
            });
        }
    }

    /** 截底栏背后界面喂给玻璃当背景 */
    private int backdropAttempts = 0;
    private final Runnable backdropLoop = new Runnable() {
        @Override
        public void run() {
            pushBarBackdrop();
            if (barHostView != null) {
                barHostView.postDelayed(this, 50);
            }
        }
    };

    /** 只喂一张静态渐变图：保留玻璃质感，不再实时截屏 */
    private void pushStaticBackdrop() {
        if (!(barWebView instanceof android.webkit.WebView)) {
            return;
        }
        try {
            int w = 420, h = 96;
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    w, h, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(bmp);
            boolean d = dark();
            int top = d ? 0xFF16211B : 0xFFF3F7F4;
            int bottom = d ? 0xFF0A100D : 0xFFFFFFFF;
            android.graphics.Paint p = new android.graphics.Paint();
            p.setShader(new android.graphics.LinearGradient(0, 0, w, h,
                    new int[]{top, bottom}, null, android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            android.graphics.Paint hl = new android.graphics.Paint();
            hl.setShader(new android.graphics.RadialGradient(w * 0.28f, h * 0.28f, w * 0.55f,
                    d ? 0x337FD1A6 : 0x332F6B4F, 0x00000000,
                    android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, hl);
            java.io.File f = new java.io.File(getCacheDir(), "bar_static.png");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, fos);
            fos.close();
            bmp.recycle();
            ((android.webkit.WebView) barWebView).loadUrl(
                    "javascript:window.__setBackdrop && window.__setBackdrop('file://"
                            + f.getAbsolutePath() + "?t=" + System.currentTimeMillis() + "')");
        } catch (Throwable ignored) {
        }
    }

    private void pushBarBackdrop() {
        if (!(barWebView instanceof android.webkit.WebView) || barHostView == null) {
            return;
        }
        try {
            View decor = getWindow().getDecorView();
            int w = decor.getWidth();
            int h = decor.getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            int[] loc = new int[2];
            barHostView.getLocationInWindow(loc);
            int top = Math.max(0, loc[1]);
            int bh = Math.min(barHostView.getHeight(), h - top);
            if (bh <= 0) {
                if (backdropAttempts < 5) {
                    backdropAttempts++;
                    barHostView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            pushBarBackdrop();
                        }
                    }, 250);
                }
                return;
            }
            backdropAttempts = 0;
            barHostView.setVisibility(View.INVISIBLE);
            float scale = 0.5f;
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    Math.max(1, (int) (w * scale)), Math.max(1, (int) (bh * scale)),
                    android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(bmp);
            c.scale(scale, scale);
            c.translate(0, -top);
            decor.draw(c);
            java.io.File f = new java.io.File(getCacheDir(), "bar_bg.png");
            if (f.exists()) {
                f.delete();
            }
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 85, fos);
            fos.close();
            bmp.recycle();
            barHostView.setVisibility(View.VISIBLE);
            final java.io.File shot = f;
            ((android.webkit.WebView) barWebView).loadUrl(
                    "javascript:window.__setBackdrop && window.__setBackdrop('file://"
                            + f.getAbsolutePath() + "?t=" + System.currentTimeMillis() + "')");
            if (barHostView != null) {
                barHostView.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            shot.delete();
                        } catch (Throwable ignored) {
                        }
                    }
                }, 100);
            }
        } catch (Throwable ignored) {
            if (barHostView != null) {
                barHostView.setVisibility(View.VISIBLE);
            }
        }
    }

    /** 把页面里所有开关都换成液态玻璃样式 */


    /** 底栏项目：图标 + 文字 */
    private TextView makeTabItem(String label, boolean isHome) {
        TextView tv = new TextView(this);
        tv.setText((isHome ? "⌂  " : "⚙  ") + label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(10), 0, dp(10));
        return tv;
    }

    private TextView makeTab(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(12), 0, dp(12));
        return tv;
    }

    /** 切换底部导航 */
    private void showTab(boolean home) {
        if (contentHost == null || homeScroll == null || settingsScroll == null) {
            return;
        }
        View homeView = homeScroll;
        View settingsView = settingsScroll;
        View show = home ? homeView : settingsView;
        View hide = home ? settingsView : homeView;
        if (hide.getVisibility() == View.VISIBLE) {
            hide.animate().alpha(0f).translationX(home ? dp(24) : -dp(24))
                    .setDuration(130).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            hide.setVisibility(View.GONE);
                        }
                    }).start();
        }
        if (show.getVisibility() != View.VISIBLE) {
            show.setAlpha(0f);
            show.setTranslationX(home ? -dp(24) : dp(24));
            show.setVisibility(View.VISIBLE);
            show.animate().alpha(1f).translationX(0f).setDuration(180).start();
        }
        styleTab(tabHome, home);
        styleTab(tabSettings, !home);

    }

    private void styleTab(TextView tv, boolean selected) {
        if (tv == null) {
            return;
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        if (selected) {
            bg.setColor(uiAccent());
        } else {
            bg.setColor(0x00000000);
        }
        tv.setBackground(bg);
        tv.setTextColor(selected ? 0xFFFFFFFF : 0xFF5A5A66);
    }

    /** 开启 Apple智能效果 前的验证码弹窗（v3.0.2） */
    private void showUnlockDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);

        final EditText input = new EditText(this);
        input.setHint("请输入验证码");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        box.addView(input);

        TextView getCode = new TextView(this);
        getCode.setText("获取验证码");
        getCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        getCode.setTextColor(uiAccent());
        getCode.setPadding(0, dp(10), 0, 0);
        getCode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                leavingForSettings = true;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://afdian.com/a/awmpp")));
                } catch (Exception e) {
                    toast("无法打开链接");
                }
            }
        });
        box.addView(getCode);

        new AlertDialog.Builder(this)
                .setTitle("输入验证码")
                .setView(box)
                .setPositiveButton("确认", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String code = input.getText().toString().trim();
                        if ("646894".equals(code)) {
                            Prefs.get(MainActivity.this).edit()
                                    .putBoolean(Prefs.KEY_SIRI_UNLOCKED, true)
                                    .putBoolean(Prefs.KEY_SIRI_AUTO, true).apply();
                            suppressSwitchCallback = false;
                            pushUpdate();
                            toast("验证成功，已开启 Apple智能效果");
                            recreate();
                        } else {
                            toast("验证码错误");
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------- 控件工具 ----------------

    private interface OnValue {
        void onValue(int value);
    }

    private TextView addSlider(LinearLayout parent, String title, int min, int max, int value,
                              final OnValue onValue) {
        final TextView valueView = new TextView(this);
        valueView.setText(title + "：" + value + (title.contains("位置") ? "" : " dp"));
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        valueView.setTextColor(0xFF5A5A66);
        parent.addView(valueView);

        final SeekBar bar = new SeekBar(this);
        try {
            if (bar.getProgressDrawable() != null) {
                bar.getProgressDrawable().setTint(uiAccent());
            }
            if (android.os.Build.VERSION.SDK_INT >= 21 && bar.getThumb() != null) {
                bar.getThumb().setTint(uiAccent());
            }
        } catch (Throwable ignored) {
        }
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(bar, lp);

        final int lo = min;
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                int v = lo + progress;
                if (title.contains("位置")) {
                    valueView.setText(title + "：" + v);
                } else {
                    valueView.setText(title + "：" + v + " dp");
                }
                onValue.onValue(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        if (title.startsWith("宽")) {
            wSlider = bar;
        } else if (title.startsWith("高")) {
            hSlider = bar;
        } else if (title.startsWith("水平")) {
            xSlider = bar;
        } else {
            ySlider = bar;
        }
        return valueView;
    }

    private void syncSliders() {
        if (wSlider != null) {
            wSlider.setProgress(Math.max(0, Math.min(wSlider.getMax(), Prefs.w(this) - 60)));
        }
        if (hSlider != null) {
            hSlider.setProgress(Math.max(0, Math.min(hSlider.getMax(), Prefs.h(this) - 24)));
        }
        if (xSlider != null) {
            xSlider.setProgress(Math.max(0, Math.min(xSlider.getMax(), Prefs.x(this))));
        }
        if (ySlider != null) {
            ySlider.setProgress(Math.max(0, Math.min(ySlider.getMax(), Prefs.y(this))));
        }
        if (listenerDiag != null) {
            listenerDiag.setText("监听：" + (Diag.connected ? "已连接" : "未连接")
                    + " · 已接收 " + Diag.count + " 条通知");
        }
        if (appsCount != null) {
            int n = Prefs.apps(this).size();
            if (Prefs.allApps(this)) {
                appsCount.setText("当前：全部应用通知都会上岛");
                appsCount.setTextColor(0xFF5A5A66);
            } else {
                appsCount.setText(n == 0
                        ? "⚠ 只显示勾选应用，但一个都没选（点下面「选择应用」）"
                        : "只显示已勾选的 " + n + " 个应用");
                appsCount.setTextColor(n == 0 ? 0xFFE5484D : 0xFF5A5A66);
            }
            appsCount.setTextColor(n == 0 ? 0xFFE5484D : 0xFF5A5A66);
        }
        if (wValue != null) {
            wValue.setText("宽度：" + Prefs.w(this) + " dp");
        }
        if (hValue != null) {
            hValue.setText("高度：" + Prefs.h(this) + " dp");
        }
    }

    private TextView makeChip(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(10), dp(8), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        tv.setBackground(bg);
        return tv;
    }

    private void refreshAlignChips() {
        int cur = Prefs.align(this);
        for (int i = 0; i < alignChips.length; i++) {
            TextView chip = alignChips[i];
            if (chip == null) {
                continue;
            }
            styleChip(chip, i == cur);
        }
    }

    private void refreshIconChips() {
        int cur = Prefs.iconSide(this);
        for (int i = 0; i < iconSideChips.length; i++) {
            TextView chip = iconSideChips[i];
            if (chip == null) {
                continue;
            }
            styleChip(chip, i == cur);
        }
    }

    private void styleChip(TextView chip, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        if (selected) {
            bg.setColor(uiAccent());
        } else {
            bg.setColor(0xFFEDF0F4);
            bg.setStroke(dp(1), 0xFFE3E7EC);
        }
        chip.setBackground(bg);
        chip.setTextColor(selected ? 0xFFFFFFFF : 0xFF5A5A66);
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(uiTitle());
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(10), dp(20), 0, dp(8));
        tv.setLayoutParams(lp);
        return tv;
    }

    private static final int REQ_PICK_BG = 4321;

    private void pickBackground() {
        try {
            Intent it = new Intent(Intent.ACTION_GET_CONTENT);
            it.setType("image/*");
            startActivityForResult(it, REQ_PICK_BG);
        } catch (Throwable e) {
            toast("打不开相册");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK_BG && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                java.io.File f = new java.io.File(getFilesDir(), "bg_custom.jpg");
                java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                out.close();
                toast("背景已设置");
                recreate();
            } catch (Throwable e) {
                toast("设置失败：" + e);
            }
        }
    }

    /** 让所有玻璃卡重新取样背景 */
    private void invalidateCards(View v) {
        if (v == null) return;
        if ("uiCard".equals(v.getTag())) {
            v.invalidate();
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                invalidateCards(g.getChildAt(i));
            }
        }
    }

    private String verName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setTag("uiCard");
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.setBackground(new com.afige.island.GlassCardDrawable(c, dp(28), dark()));

        c.setElevation(dp(3f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        c.setLayoutParams(lp);
        return c;
    }

    /** 圆角彩色图标块（新风格左侧的图标） */
    private TextView iconTile(int color, String glyph) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tv.setTextColor(0xFFFFFFFF);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(uiAccentSoft());
        bg.setStroke(dp(1), dark() ? 0x337FD1A6 : 0xFFDCE9DF);
        tv.setTextColor(uiAccent());
        tv.setBackground(bg);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        return tv;
    }

    private TextView linkButton(String text, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(uiAccent());
        tv.setPadding(0, dp(10), 0, 0);
        tv.setOnClickListener(listener);
        return tv;
    }

    // ---------------- 状态 ----------------

    private void refreshRunChip() {
        if (runStateChip == null) {
            return;
        }
        boolean running = Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false);
        runStateChip.setText(running ? "● 已开启" : "○ 未开启");
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(999));
        bg.setColor(running ? uiAccent() : (dark() ? 0xFF1B2A21 : 0xFFE3F0E8));
        runStateChip.setBackground(bg);
        runStateChip.setTextColor(running ? 0xFFFFFFFF : uiAccent());
    }

    private void refreshStates() {
        refreshRunChip();
        if (overlayState != null) {
            boolean ok = canDrawOverlay();
            overlayState.setText(ok
                    ? "✓ 悬浮窗权限：已开启"
                    : "✗ 悬浮窗权限：未开启（必须开启才能显示灵动岛）");
            overlayState.setTextColor(ok ? uiAccent() : 0xFFE5484D);
        }
        if (listenerState != null) {
            boolean ok = listenerEnabled();
            listenerState.setText(ok
                    ? "✓ 通知使用权：已开启"
                    : "✗ 通知使用权：未开启（开启后通知才能上岛）");
            listenerState.setTextColor(ok ? uiAccent() : 0xFFE5484D);
        }
        if (batteryState != null) {
            boolean ok = isIgnoringBattery();
            batteryState.setText(ok
                    ? "✓ 电池优化：已关闭（不会被省电策略杀）"
                    : "✗ 电池优化：未关闭（息屏后可能被系统杀掉）");
            batteryState.setTextColor(ok ? uiAccent() : 0xFFE5484D);
        }
    }

    private void refreshShizukuState() {
        if (shizukuState == null) {
            return;
        }
        int status = ShizukuHelper.status();
        if (status == 2) {
            shizukuState.setText("✓ Shizuku：已授权（可强制清除通知）");
            shizukuState.setTextColor(uiAccent());
        } else if (status == 1) {
            shizukuState.setText("Shizuku 已运行，等待授权…");
            shizukuState.setTextColor(0xFFF59E0B);
        } else {
            shizukuState.setText("Shizuku 未运行（不影响基本功能，仅强清通知需要）");
            shizukuState.setTextColor(0xFF8A8A93);
        }
    }

    private void refreshAccState() {
        if (accState == null) {
            return;
        }
        boolean enabled = AccHelper.isEnabled(this);
        boolean sz = ShizukuHelper.available();
        String text = (enabled ? "✓ 无障碍服务：已开启" : "✗ 无障碍服务：已关闭（小爱检测不可用）")
                + (sz ? " · Shizuku 已授权" : " · Shizuku 未授权");
        accState.setText(text);
        accState.setTextColor(enabled ? uiAccent() : 0xFFE5484D);
    }

    private boolean canDrawOverlay() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private boolean listenerEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    "enabled_notification_listeners");
            return enabled != null && enabled.contains(getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    private boolean accServiceEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    "enabled_accessibility_services");
            return enabled != null && enabled.contains("XiaoAiWatcher");
        } catch (Throwable t) {
            return false;
        }
    }

    // ---------------- 动作 ----------------

    private void onShizukuClick() {
        int status = ShizukuHelper.status();
        if (status == 0) {
            toast("请先安装并启动 Shizuku");
        } else if (status == 1) {
            ShizukuHelper.requestPermission();
        } else {
            toast("Shizuku 已授权");
        }
    }

    /** 用 Shizuku(shell) 直接把本应用写进「通知使用权」白名单 */
    private void grantListenerViaShizuku() {
        if (!ShizukuHelper.available()) {
            toast("需要先授权 Shizuku");
            return;
        }
        final String comp = getPackageName() + "/" + IslandNotificationListener.class.getName();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String cur = ShizukuHelper.exec(
                        "settings get secure enabled_notification_listeners").trim();
                if (cur.startsWith("ERR") || "null".equals(cur)) {
                    cur = "";
                }
                String msg;
                if (cur.contains(comp)) {
                    msg = "已开启";
                } else {
                    String next = cur.isEmpty() ? comp : cur + ":" + comp;
                    String out = ShizukuHelper.exec(
                            "settings put secure enabled_notification_listeners \"" + next + "\"");
                    msg = out.startsWith("ERR") ? ("失败：" + out) : "已开启";
                }
                final String result = msg;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        toast("通知使用权：" + result);
                        refreshStates();
                    }
                });
            }
        }).start();
    }

    private void restoreAccessibility() {
        if (!ShizukuHelper.available()) {
            toast("需要先授权 Shizuku");
            return;
        }
        toast("正在恢复…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = AccHelper.enableViaShizuku(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        toast(ok ? "无障碍已恢复" : "恢复失败，请手动开启一次");
                        refreshAccState();
                    }
                });
            }
        }).start();
    }

    private void stopIsland() {
        Prefs.get(this).edit().putBoolean(Prefs.KEY_RUNNING, false).apply();
        try {
            stopService(new Intent(this, IslandService.class));
        } catch (Throwable ignored) {
        }
        refreshStates();
        toast("灵动岛已停止");
        runOnUiThread(new Runnable() { public void run() { recreate(); } });
    }

    private void startIsland() {
        if (!canDrawOverlay()) {
            toast("请先开启悬浮窗权限");
            return;
        }
        Intent i = new Intent(this, IslandService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(i);
            } else {
                startService(i);
            }
            Prefs.get(this).edit().putBoolean(Prefs.KEY_RUNNING, true).apply();
            toast("灵动岛已启动");
            refreshRunChip();
        } catch (Exception e) {
            toast("启动失败：" + e.getMessage());
        }
        runOnUiThread(new Runnable() { public void run() { recreate(); } });
    }

    private void pushUpdate() {
        if (!Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false)) {
            return;
        }
        try {
            Intent i = new Intent(this, IslandService.class);
            i.setAction(IslandService.ACTION_UPDATE);
            startService(i);
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 保活 ----------------

    private boolean isIgnoringBattery() {
        try {
            if (Build.VERSION.SDK_INT < 23) {
                return true;
            }
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private void requestIgnoreBattery() {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                leavingForSettings = true;
                startActivity(new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
        } catch (Throwable ignored) {
        }
        try {
            leavingForSettings = true;
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Throwable ignored) {
            toast("无法打开电池优化设置");
        }
    }

    private void openAutoStartSettings() {
        String[][] targets = {
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"}
        };
        for (String[] target : targets) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(target[0], target[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                leavingForSettings = true;
                startActivity(i);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            leavingForSettings = true;
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable ignored) {
            toast("请到系统设置里手动允许自启动");
        }
    }

    private void checkFirstRunTips() {
        if (Prefs.get(this).getBoolean("firstTipsDone", false)) {
            return;
        }
        Prefs.get(this).edit().putBoolean("firstTipsDone", true).apply();

        if (!isIgnoringBattery()) {
            new AlertDialog.Builder(this)
                    .setTitle("关闭电池优化")
                    .setMessage("为了让灵动岛常驻，请把本应用加入电池优化白名单，否则息屏后可能被系统杀掉。")
                    .setPositiveButton("去关闭", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            requestIgnoreBattery();
                        }
                    })
                    .setNegativeButton("稍后", null)
                    .setOnDismissListener(new DialogInterface.OnDismissListener() {
                        @Override
                        public void onDismiss(DialogInterface dialog) {
                            showAutoStartTip();
                        }
                    })
                    .show();
            return;
        }
        showAutoStartTip();
    }

    private void showAutoStartTip() {
        String maker = (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER).toUpperCase();
        if (!(maker.contains("XIAOMI") || maker.contains("REDMI") || maker.contains("POCO")
                || maker.contains("HUAWEI") || maker.contains("HONOR")
                || maker.contains("OPPO") || maker.contains("VIVO") || maker.contains("ONEPLUS"))) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("开启自启动")
                .setMessage("你的机型需要在系统设置里允许「AFIGE灵动岛」自启动，否则重启或息屏后灵动岛可能不再出现。")
                .setPositiveButton("去开启", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openAutoStartSettings();
                    }
                })
                .setNegativeButton("稍后", null)
                .show();
    }

    // ---------------- 选择应用 ----------------

    private void pickApps() {
        PackageManager pm = getPackageManager();
        final List<String> labels = new ArrayList<>();
        final List<String> packages = new ArrayList<>();
        List<android.content.pm.PackageInfo> infos;
        try {
            infos = pm.getInstalledPackages(0);
        } catch (Exception e) {
            toast("读取应用列表失败");
            return;
        }
        for (android.content.pm.PackageInfo info : infos) {
            if (info.applicationInfo == null || info.packageName.equals(getPackageName())) {
                continue;
            }
            labels.add(info.applicationInfo.loadLabel(pm).toString());
            packages.add(info.packageName);
        }

        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            idx.add(i);
        }
        Collections.sort(idx, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return labels.get(a).compareToIgnoreCase(labels.get(b));
            }
        });
        final List<String> display = new ArrayList<>();
        final List<String> pkgs = new ArrayList<>();
        for (int i : idx) {
            display.add(labels.get(i));
            pkgs.add(packages.get(i));
        }

        final Set<String> selected = new HashSet<>(Prefs.apps(this));
        final boolean[] checked = new boolean[display.size()];
        for (int i = 0; i < display.size(); i++) {
            checked[i] = selected.contains(pkgs.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("选择哪些应用的通知上岛")
                .setMultiChoiceItems(display.toArray(new CharSequence[0]), checked,
                        new DialogInterface.OnMultiChoiceClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which, boolean isChecked) {
                                checked[which] = isChecked;
                            }
                        })
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Set<String> result = new HashSet<>();
                        for (int i = 0; i < checked.length; i++) {
                            if (checked[i]) {
                                result.add(pkgs.get(i));
                            }
                        }
                        Prefs.get(MainActivity.this).edit()
                                .putStringSet(Prefs.KEY_APPS, result).apply();
                        syncSliders();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 把运行日志复制到 下载/AFIGE/ 方便排查 */
    private void exportLogFile() {
        String content = IslandLog.read(this);
        if (content.isEmpty()) {
            toast("暂无日志");
            return;
        }
        String name = "island-log-" + System.currentTimeMillis() + ".txt";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues v = new android.content.ContentValues();
                v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_DOWNLOADS + "/AFIGE");
                android.net.Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri != null) {
                    java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(content.getBytes("UTF-8"));
                        os.close();
                        toast("已导出到 下载/AFIGE/" + name);
                        return;
                    }
                }
            }
            toast("导出失败");
        } catch (Throwable t) {
            toast("导出失败：" + t.getMessage());
        }
    }    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** 检查更新卡片：图标 + 标题 + 说明 + 右侧按钮 */
    private View buildUpdateCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(dark() ? 0xE60B1210 : 0xD9FFFFFF);
        bg.setStroke(dp(1), dark() ? 0x33FFFFFF : 0x33FFFFFF);
        card.setBackground(bg);

        TextView icon = new TextView(this);
        icon.setText("🔄");
        icon.setTextSize(20);
        icon.setGravity(android.view.Gravity.CENTER);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setShape(GradientDrawable.OVAL);
        ibg.setColor(uiAccentSoft());
        icon.setBackground(ibg);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
        ilp.rightMargin = dp(12);
        card.addView(icon, ilp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("检查更新");
        title.setTextSize(15);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(dark() ? 0xFFEAF2EE : 0xFF10131A);
        TextView sub = new TextView(this);
        sub.setText("查询网盘最新版本，点击右侧检查");
        sub.setTextSize(12);
        sub.setTextColor(dark() ? 0xFF90A39A : 0xFF8A8A93);
        texts.addView(title);
        texts.addView(sub);
        card.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView btn = new TextView(this);
        btn.setText("检查");
        btn.setTextSize(13);
        btn.setTextColor(0xFFFFFFFF);
        GradientDrawable bbg = new GradientDrawable();
        bbg.setCornerRadius(dp(18));
        bbg.setColor(uiAccent());
        btn.setBackground(bbg);
        btn.setPadding(dp(16), dp(8), dp(16), dp(8));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                runUpdateCheck(true);
            }
        });
        card.addView(btn);

        return card;
    }

    /** 检查网盘最新版本；showResult=false 时只有发现新版才提示 */
    private void runUpdateCheck(final boolean showResult) {
        UpdateChecker.check(this, new UpdateChecker.Callback() {
            @Override
            public void onResult(String latest, boolean newer, String error, final String pageUrl) {
                if (latest == null) {
                    if (showResult) {
                        toast("检查失败：" + (error == null ? "网络或网盘结构变化" : error));
                    }
                    return;
                }
                if (newer) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("发现新版本 " + latest)
                            .setMessage("当前版本：" + verName() + "\n网盘最新：" + latest)
                            .setPositiveButton("下载并安装", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    downloadAndInstall(pageUrl, latest);
                                }
                            })
                            .setNegativeButton("稍后", null)
                            .setNeutralButton("用浏览器打开", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    try {
                                        startActivity(new Intent(Intent.ACTION_VIEW,
                                                Uri.parse(pageUrl)));
                                    } catch (Throwable ignored) {
                                    }
                                }
                            })
                            .show();
                } else if (showResult) {
                    toast("已是最新：本机 " + verName() + " ≥ 网盘 " + latest);
                }
            }
        });
    }

    /** 下载更新包并唤起安装程序 */
    private void downloadAndInstall(String pageUrl, final String version) {
        if (pageUrl == null) {
            toast("没有拿到文件页地址");
            return;
        }
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("正在下载 " + version + " …");
        pd.setCancelable(true);
        pd.show();
        ApkDownloader.Cb doneCb = new ApkDownloader.Cb() {
            @Override
            public void onDone(android.net.Uri uri, String name, String error) {
                if (pd.isShowing()) {
                    pd.dismiss();
                }
                if (uri == null) {
                    toast("下载失败：" + (error == null ? "未知错误" : error));
                    return;
                }
                toast("已保存到 下载/AFIGE/" + name);
                ApkDownloader.install(MainActivity.this, uri);
            }
        };
        if (pageUrl != null && pageUrl.endsWith(".apk")) {
            ApkDownloader.startDirect(this, pageUrl, version, doneCb);
        } else {
            ApkDownloader.start(this, pageUrl, version, doneCb);
        }
    }

    private int dp(float v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
