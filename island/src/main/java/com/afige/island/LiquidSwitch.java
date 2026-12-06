package com.afige.island;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.CompoundButton;

/**
 * 液态玻璃开关（按 Kyant0/AndroidLiquidGlass 的 LiquidToggle 参数复刻）：
 * 轨道 64x28，滑块 40x24 白色玻璃胶囊，行程 20dp，
 * 切换时按速度横向拉伸、纵向压扁，按下略微放大。
 */
public class LiquidSwitch extends CompoundButton {

    private static final int TRACK_OFF = 0xFF787878;
    private static int ACCENT = 0xFF0A84FF;

    /** 由界面按当前风格设置强调色（新版绿 / 旧版蓝） */
    public static void setAccent(int color) {
        ACCENT = color;
    }

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF knobRect = new RectF();

    private float progress = 0f;
    private float lastProgress = 0f;
    private float velocity = 0f;
    private float pressed = 0f;
    private float lastLeft = -1f;
    private ValueAnimator anim;
    private boolean dragging = false;
    private float downX = 0f;
    private float startProgress = 0f;

    public LiquidSwitch(Context c) {
        super(c);
        init();
    }

    public LiquidSwitch(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    public LiquidSwitch(Context c, AttributeSet a, int def) {
        super(c, a, def);
        init();
    }

    private void init() {
        setBackground(null);
        setClickable(true);
        setFocusable(true);
        knobPaint.setColor(0xF7FFFFFF);
        shadowPaint.setColor(0x1F000000);
        try {
            shadowPaint.setMaskFilter(new BlurMaskFilter(
                    Math.max(1f, getResources().getDisplayMetrics().density * 2.5f),
                    BlurMaskFilter.Blur.NORMAL));
        } catch (Throwable ignored) {
        }
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 0.8f));
        strokePaint.setColor(0x668C97A6);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        progress = isChecked() ? 1f : 0f;
        lastProgress = progress;
    }

    @Override
    protected synchronized void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(resolveSize(dp(70), wSpec), resolveSize(dp(32), hSpec));
    }

    @Override
    public void setChecked(boolean checked) {
        boolean changed = isChecked() != checked;
        super.setChecked(checked);
        if (changed && !dragging) {
            animateTo(checked ? 1f : 0f);
        }
    }

    private void animateTo(float target) {
        if (anim != null) {
            anim.cancel();
        }
        lastProgress = progress;
        anim = ValueAnimator.ofFloat(progress, target);
        anim.setDuration(260);
        anim.setInterpolator(new OvershootInterpolator(1.4f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float v = (Float) a.getAnimatedValue();
                velocity = Math.min(0.2f, Math.abs(v - lastProgress) * 2f);
                lastProgress = v;
                progress = Math.max(0f, Math.min(1f, v));
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = false;
                downX = e.getX();
                startProgress = progress;
                animatePress(1f, 90);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX;
                if (Math.abs(dx) > dp(3)) {
                    dragging = true;
                    float travel = Math.max(1f, getWidth() - dp(4) - dp(40));
                    progress = Math.max(0f, Math.min(1f, startProgress + dx / travel));
                    velocity = 0f;
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animatePress(0f, 160);
                if (dragging) {
                    boolean on = progress >= 0.5f;
                    super.setChecked(on);
                    animateTo(on ? 1f : 0f);
                    dragging = false;
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(e);
    }

    private void animatePress(float target, long dur) {
        ValueAnimator a = ValueAnimator.ofFloat(pressed, target);
        a.setDuration(dur);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                pressed = (Float) an.getAnimatedValue();
                invalidate();
            }
        });
        a.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        rect.set(0, 0, w, h);

        float t = Math.max(0f, Math.min(1f, progress));
        int r = (int) (Color.red(TRACK_OFF) + (Color.red(ACCENT) - Color.red(TRACK_OFF)) * t);
        int g = (int) (Color.green(TRACK_OFF) + (Color.green(ACCENT) - Color.green(TRACK_OFF)) * t);
        int b = (int) (Color.blue(TRACK_OFF) + (Color.blue(ACCENT) - Color.blue(TRACK_OFF)) * t);
        int alpha = (int) (0.12f * 255 + 0.88f * 255 * t);

        trackPaint.setShader(null);
        if (t < 0.02f) {
            // 未选中：玻璃底（白 + 一点灰，白底上也有轮廓）
            trackPaint.setColor(0x5CFFFFFF);
        } else {
            trackPaint.setColor(Color.argb(alpha, r, g, b));
        }
        canvas.drawRoundRect(rect, h / 2f, h / 2f, trackPaint);
        // 底部内阴影，制造凹陷玻璃感
        Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
        inner.setShader(new LinearGradient(0, h * 0.45f, 0, h,
                new int[]{0x00000000, 0x33000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(1, h * 0.45f, w - 1, h - 1), h / 2f, h / 2f, inner);

        // 轨道内高光 + 上半部玻璃反光
        canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), h / 2f, h / 2f, strokePaint);
        Paint gloss = new Paint(Paint.ANTI_ALIAS_FLAG);
        gloss.setShader(new LinearGradient(0, 0, 0, h * 0.6f,
                new int[]{0x40FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(2, 2, w - 2, h * 0.6f), h / 2f, h / 2f, gloss);

        float margin = dp(2.5f);
        float knobH = dp(28);
        float knobW = dp(46);
        float stretchX = 1f + clamp(velocity * 0.5f, -0.15f, 0.15f);
        float stretchY = 1f - clamp(velocity * 0.25f, -0.1f, 0.1f);
        float drawW = knobW * stretchX * (1f + 0.05f * pressed);
        float drawH = knobH * stretchY * (1f + 0.03f * pressed);
        drawW = Math.min(drawW, w - 2 * margin);
        drawH = Math.min(drawH, h - 2 * margin);

        float travel = w - margin * 2 - knobW;
        float left = margin + travel * t - (drawW - knobW) / 2f;
        float top = (h - drawH) / 2f;
        knobRect.set(left, top, left + drawW, top + drawH);

        // 更明显的柔和投影
        canvas.drawRoundRect(new RectF(left + dp(0.5f), top + dp(2f),
                left + drawW - dp(0.5f), top + drawH + dp(2.5f)),
                drawH / 2f, drawH / 2f, shadowPaint);

        // 玻璃滑块：白→浅灰渐变
        knobPaint.setShader(new LinearGradient(left, top, left, top + drawH,
                new int[]{0xFFFFFFFF, 0xFFEFF2F5}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(knobRect, drawH / 2f, drawH / 2f, knobPaint);
        knobPaint.setShader(null);

        // 液体拖尾：旧位置到新位置之间拉出一条渐隐的水痕
        if (lastLeft > 0 && Math.abs(left - lastLeft) > dp(0.5f)) {
            float trailLeft = Math.min(left, lastLeft);
            float trailRight = Math.max(left + drawW, lastLeft + drawW);
            Paint trail = new Paint(Paint.ANTI_ALIAS_FLAG);
            trail.setShader(new LinearGradient(trailLeft, 0, trailRight, 0,
                    new int[]{0x104A5568, 0x664A5568, 0x104A5568}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(trailLeft, top + dp(2),
                    trailRight, top + drawH - dp(2)),
                    drawH / 2f, drawH / 2f, trail);
        }
        lastLeft = left;

        // 尾随水滴：旧位置的小球，随距离缩小
        if (lastLeft > 0) {
            float dist = Math.min(1f, Math.abs(left - lastLeft) / dp(30));
            float dropR = (drawH / 2f) * (0.55f * (1f - dist));
            if (dropR > dp(1.5f)) {
                Paint drop = new Paint(Paint.ANTI_ALIAS_FLAG);
                drop.setColor(0xB3FFFFFF);
                canvas.drawCircle(lastLeft + drawW / 2f, top + drawH / 2f, dropR, drop);
            }
        }

        // 白色柔光晕（玻璃反光）
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setColor(0x66FFFFFF);
        try {
            halo.setMaskFilter(new BlurMaskFilter(dp(4), BlurMaskFilter.Blur.NORMAL));
        } catch (Throwable ignored) {
        }
        canvas.drawRoundRect(new RectF(left - dp(1), top - dp(1),
                left + drawW + dp(1), top + drawH + dp(1)), drawH / 2f, drawH / 2f, halo);
        // 斜向高光条（玻璃反光）
        Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
        hl.setShader(new LinearGradient(left, top, left + drawW, top + drawH,
                new int[]{0x00FFFFFF, 0xCCFFFFFF, 0x22FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.28f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(knobRect, drawH / 2f, drawH / 2f, hl);

        // 轨道上随滑块移动的光带（液体流动感）
        Paint flow = new Paint(Paint.ANTI_ALIAS_FLAG);
        float bandCx = left + drawW / 2f;
        flow.setShader(new LinearGradient(bandCx - dp(26), 0, bandCx + dp(26), 0,
                new int[]{0x00FFFFFF, 0x40FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(2, 2, w - 2, h - 2), h / 2f, h / 2f, flow);

        // 滑块细描边（灰，白底上可见）
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 0.8f));
        edge.setColor(0x4D7C8794);
        canvas.drawRoundRect(knobRect, drawH / 2f, drawH / 2f, edge);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private int dp(float v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
