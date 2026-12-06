package com.afige.island;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 空岛点击：一圈彩色柔光边，像彩色边但更浅，从岛的位置向上下左右平推。
 */
public class GlowRippleView extends View {

    private static final int[] COLORS = {
            0x804F46E5, 0x8006B6D4, 0x80A855F7,
            0x80F43F5E, 0x803B82F6, 0x804F46E5
    };

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();
    private final float density;
    private final int accent;
    private float t = 0f;
    private float phase = 0f;
    private ValueAnimator anim;
    private Runnable onEnd;
    private SweepGradient gradient;
    private int gw = -1, gh = -1;

    public static int lightAccent(boolean legacyBlue) {
        return legacyBlue ? 0xFF8FC4FF : 0xFFA8E6C4;
    }

    public GlowRippleView(Context c, int accentColor) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        accent = accentColor;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    private float pillCx = -1f, pillCy = -1f, pillW = 0f, pillH = 0f;

    /** 窗口里胶囊的中心与尺寸（窗口比胶囊大很多时用） */
    public void setPillCenter(float cx, float cy) {
        pillCx = cx;
        pillCy = cy;
    }

    public void setPillSize(float w, float h) {
        pillW = w;
        pillH = h;
    }

    private float targetW = 0f, targetH = 0f;

    /** 光晕最终扩到的尺寸（默认按胶囊比例放大） */
    public void setTargetSize(float w, float h) {
        targetW = w;
        targetH = h;
    }

    public void setOnEnd(Runnable r) {
        onEnd = r;
    }

    public void start() {
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1500);
        anim.setInterpolator(new DecelerateInterpolator(1.4f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                t = (Float) a.getAnimatedValue();
                phase = 40f * t;
                invalidate();
            }
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                if (onEnd != null) {
                    onEnd.run();
                }
            }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) {
            anim.cancel();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float cx = pillCx >= 0 ? pillCx : w / 2f;
        float cy = pillCy >= 0 ? pillCy : h / 2f;

        float pw = pillW > 0 ? pillW : Math.max(dp(60), w * 0.4f);
        float ph = pillH > 0 ? pillH : Math.max(dp(28), h * 0.19f);

        float fade = (1f - t) * (t < 0.10f ? t / 0.10f : 1f);
        if (fade <= 0.01f) {
            return;
        }

        // 平推：从胶囊尺寸放大到约 2.2 倍
        float grow = 1f + 1.2f * t;
        float cw = pw * grow;
        float ch = ph * grow;
        rect.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
        float radius = ch / 2f;

        int wi = (int) w;
        int hi = (int) h;
        if (gradient == null || gw != wi || gh != hi) {
            gradient = new SweepGradient(cx, cy, COLORS, null);
            gw = wi;
            gh = hi;
        }
        matrix.setRotate(phase, cx, cy);
        gradient.setLocalMatrix(matrix);

        // 外层柔光（宽描边 + 模糊），做出"光被推开"的质感
        halo.setShader(gradient);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeWidth(dp(9f));
        halo.setAlpha((int) (fade * 90));
        try {
            halo.setMaskFilter(new BlurMaskFilter(dp(8), BlurMaskFilter.Blur.NORMAL));
        } catch (Throwable ignored) {
        }
        canvas.drawRoundRect(rect, radius, radius, halo);

        // 内层彩边：细一圈，颜色更实
        ring.setShader(gradient);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(dp(2.2f));
        ring.setAlpha((int) (fade * 210));
        canvas.drawRoundRect(rect, radius, radius, ring);

        // 主题色补一层极淡的内发光，避免彩边太冷
        Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tint.setStyle(Paint.Style.STROKE);
        tint.setStrokeWidth(dp(14f));
        tint.setColor((((int) (fade * 40)) << 24) | (accent & 0x00FFFFFF));
        try {
            tint.setMaskFilter(new BlurMaskFilter(dp(12), BlurMaskFilter.Blur.NORMAL));
        } catch (Throwable ignored) {
        }
        canvas.drawRoundRect(rect, radius, radius, tint);
    }

    private float dp(float v) {
        return density * v;
    }
}
