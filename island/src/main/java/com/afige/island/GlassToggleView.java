package com.afige.island;

import android.content.Context;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * 用库里的 <liquid-glass mode="single-toggle"> 渲染的液态玻璃开关。
 */
public class GlassToggleView extends FrameLayout {

    public interface OnToggle {
        void onChanged(boolean on);
    }

    private WebView web;
    private boolean checked;
    private boolean ready;
    private boolean suppress;
    private OnToggle listener;

    public GlassToggleView(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
        web = new WebView(context);
        web.setBackgroundColor(0x00000000);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        addView(web, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        web.loadUrl("file:///android_asset/glass_toggle.html#on=0");
    }

    public void setChecked(boolean on) {
        checked = on;
        if (ready && web != null) {
            web.evaluateJavascript("window.setOn(" + (on ? "true" : "false") + ")", null);
        }
    }

    public boolean isChecked() {
        return checked;
    }

    public void setOnToggle(OnToggle l) {
        listener = l;
    }

    private class Bridge {
        @JavascriptInterface
        public void ready() {
            post(new Runnable() {
                @Override
                public void run() {
                    ready = true;
                    web.evaluateJavascript("window.setOn(" + (checked ? "true" : "false") + ")",
                            null);
                }
            });
        }

        @JavascriptInterface
        public void changed(final boolean on) {
            post(new Runnable() {
                @Override
                public void run() {
                    if (suppress) {
                        return;
                    }
                    checked = on;
                    if (listener != null) {
                        listener.onChanged(on);
                    }
                }
            });
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(dp(84), dp(44));
    }

    private int dp(float v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
