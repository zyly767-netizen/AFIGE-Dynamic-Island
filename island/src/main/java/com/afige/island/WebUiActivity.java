package com.afige.island;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

/** 网页版界面（实验）：整个界面在 WebView 里，底栏用 CSS 实时模糊 */
public class WebUiActivity extends Activity {

    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFFF6F8F5);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                pushState();
            }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl("file:///android_asset/app_ui.html");
        setContentView(web);
    }

    private void pushState() {
        try {
            JSONObject o = new JSONObject();
            o.put("running", Prefs.get(this).getBoolean(Prefs.KEY_RUNNING, false));
            o.put("darkUi", Prefs.darkUi(this));
            o.put("allApps", Prefs.allApps(this));
            o.put("musicIsland", Prefs.musicIsland(this));
            o.put("volumeIsland", Prefs.volumeIsland(this));
            o.put("powerSaveIsland", Prefs.powerSaveIsland(this));
            o.put("lockPos", Prefs.lockPos(this));
            o.put("islandGlass", Prefs.islandGlass(this));
            o.put("siriAuto", Prefs.siriAuto(this));
            o.put("uiStyleOld", Prefs.uiStyle(this) == 1);
            o.put("overlay", canOverlay() ? "已开启" : "未开启（点这里去开）");
            o.put("notif", Diag.connected ? "已连接" : "未连接（点这里去开）");
            String ver0 = "?";
            try {
                ver0 = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Throwable ignored) {
            }
            final String ver = ver0;
            o.put("version", ver);
            final String json = o.toString();
            web.post(new Runnable() {
                @Override
                public void run() {
                    web.evaluateJavascript("window.__applyState && window.__applyState("
                            + JSONObject.quote(json) + ")", null);
                    web.evaluateJavascript(
                            "document.getElementById('verText') && "
                                    + "(document.getElementById('verText').textContent='"
                                    + ver + "')", null);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private boolean canOverlay() {
        return android.provider.Settings.canDrawOverlays(this);
    }

    private class Bridge {
        @JavascriptInterface
        public void ready() {
            pushState();
        }

        @JavascriptInterface
        public void setBool(final String key, final boolean value) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    android.content.SharedPreferences.Editor e = Prefs.get(WebUiActivity.this).edit();
                    if ("allApps".equals(key)) {
                        e.putBoolean(Prefs.KEY_ALL_APPS, value);
                    } else if ("musicIsland".equals(key)) {
                        e.putBoolean(Prefs.KEY_MUSIC_ISLAND, value);
                    } else if ("volumeIsland".equals(key)) {
                        e.putBoolean(Prefs.KEY_VOLUME_ISLAND, value);
                    } else if ("powerSaveIsland".equals(key)) {
                        e.putBoolean(Prefs.KEY_POWERSAVE_ISLAND, value);
                    } else if ("lockPos".equals(key)) {
                        e.putBoolean(Prefs.KEY_LOCK_POS, value);
                    } else if ("islandGlass".equals(key)) {
                        e.putBoolean(Prefs.KEY_ISLAND_GLASS, value);
                    } else if ("siriAuto".equals(key)) {
                        e.putBoolean(Prefs.KEY_SIRI_AUTO, value);
                    } else if ("darkUi".equals(key)) {
                        e.putInt(Prefs.KEY_THEME_MODE, value ? 1 : 2);
                    } else if ("uiStyleOld".equals(key)) {
                        e.putInt(Prefs.KEY_UI_STYLE, value ? 1 : 0);
                    }
                    e.apply();
                    pushUpdate();
                    if ("darkUi".equals(key)) {
                        recreate();
                    }
                }
            });
        }

        @JavascriptInterface
        public void action(final String what) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if ("start".equals(what)) {
                            Intent i = new Intent(WebUiActivity.this, IslandService.class);
                            startForegroundService(i);
                            Prefs.get(WebUiActivity.this).edit()
                                    .putBoolean(Prefs.KEY_RUNNING, true).apply();
                        } else if ("stop".equals(what)) {
                            Prefs.get(WebUiActivity.this).edit()
                                    .putBoolean(Prefs.KEY_RUNNING, false).apply();
                            stopService(new Intent(WebUiActivity.this, IslandService.class));
                        } else if ("test".equals(what)) {
                            Intent i = new Intent(WebUiActivity.this, IslandService.class);
                            i.setAction(IslandService.ACTION_TEST);
                            startService(i);
                        } else if ("overlay".equals(what)) {
                            startActivity(new Intent(
                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())));
                        } else if ("notif".equals(what)) {
                            startActivity(new Intent(
                                    "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                        } else if ("site".equals(what)) {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://afigeldd.netlify.app")));
                        } else if ("afdian".equals(what)) {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://afdian.com/a/awmpp")));
                        } else if ("qq".equals(what)) {
                            android.content.ClipboardManager cm =
                                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                                        "QQ群号", "1132600154"));
                            }
                            android.widget.Toast.makeText(WebUiActivity.this,
                                    "QQ群号 1132600154 已复制",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    } catch (Throwable ignored) {
                    }
                    pushState();
                }
            });
        }

        @JavascriptInterface
        public void tab(final String which) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    web.evaluateJavascript("window.__showPage && window.__showPage('"
                            + which + "')", null);
                }
            });
        }
    }

    private void pushUpdate() {
        try {
            Intent i = new Intent(this, IslandService.class);
            i.setAction(IslandService.ACTION_UPDATE);
            startService(i);
        } catch (Throwable ignored) {
        }
    }
}
