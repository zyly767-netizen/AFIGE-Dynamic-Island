package com.afige.island;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

/**
 * Apple智能效果：把超级岛 Pro 里的 AGSL 棱镜着色器原样搬过来（RuntimeShader，Android 13+）。
 * prism 段用 0.5+0.5*cos(phase + 2π/3*k) 生成光谱描边，沿胶囊边缘流动。
 * Android 13 以下回退到 Canvas 渐变描边。
 */
public class SiriGlowView extends View {

    /** 超级岛 Pro 原始 shader（dex 中提取，未改动） */
    private static final String SHADER_SRC = """
uniform float2 size;
uniform float2 origin;
uniform float4 cornerRadii;
layout(color) uniform half4 materialColor;
layout(color) uniform half4 highlightColor;
layout(color) uniform half4 innerShadowColor;
uniform float angle;
uniform float falloff;
uniform float innerShadowRadius;
uniform float rimWidth;
uniform float rimOpacity;
uniform float surfaceStage;
uniform float prismOpacity;
uniform float prismWidth;
uniform float2 interactivePosition;
uniform float interactiveRadius;
uniform float interactiveProgress;
uniform float time;
float radiusAt(float2 coord, float4 radii) {
 if (coord.x >= 0.0) {
  if (coord.y <= 0.0) return radii.y; else return radii.z;
 } else {
  if (coord.y <= 0.0) return radii.x; else return radii.w;
 }
}
float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
 float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
 float outside = length(max(cornerCoord, 0.0)) - radius;
 float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
 return outside + inside;
}
float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
 float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
 if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
  return sign(coord) * normalize(max(cornerCoord, 0.0));
 } else {
  float gradX = step(cornerCoord.y, cornerCoord.x);
  return sign(coord) * float2(gradX, 1.0 - gradX);
 }
}
half4 main(float2 coord) {
 float2 local = coord - origin;
 float2 halfSize = size * 0.5;
 float2 centeredCoord = local - halfSize;
 float radius = radiusAt(local, cornerRadii);
 float sd = sdRoundedRect(centeredCoord, halfSize, radius);
 float coverage = clamp(0.5 - sd, 0.0, 1.0);
 if (coverage <= 0.001) return half4(0.0);
 float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
 float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
 float2 normal = float2(cos(angle), sin(angle));
 float direction = dot(grad, normal);
 float defaultHighlight = pow(abs(direction), falloff);
 float edge = 1.0 - smoothstep(0.0, innerShadowRadius, -min(sd, 0.0));
 float shadowDirection = max(dot(grad, float2(0.45, 0.89)), 0.0);
 float dist = distance(coord, interactivePosition);
 float interactive = smoothstep(interactiveRadius, interactiveRadius * 0.5, dist)
  * interactiveProgress;
 float fixedBar = step(0.001, rimOpacity);
 float sideEdge = 1.0 - smoothstep(0.0, max(1.0, rimWidth * 1.4), -min(sd, 0.0));
 float lensEdge = 1.0 - smoothstep(0.0, max(1.0, rimWidth * 1.6), -min(sd, 0.0));
 float darkEdge = mix(lensEdge * (0.25 + 0.75 * pow(abs(grad.x), 2.0)),
  sideEdge * pow(abs(grad.x), 2.0), fixedBar);
 float fixedHighlightEdge = 1.0 - smoothstep(0.0, max(1.0, rimWidth * 1.25), -min(sd, 0.0));
 float brightEdge = mix(pow(abs(grad.y), 3.0) * lensEdge,
  pow(abs(grad.y), 3.0) * fixedHighlightEdge, fixedBar);
 half materialAlpha = materialColor.a * coverage;
 half4 result = half4(materialColor.rgb * materialAlpha, materialAlpha);
 if (surfaceStage == 1.0) return result;
 if (surfaceStage == 2.0) result = half4(0.0);
 half shadowAlpha = innerShadowColor.a * darkEdge * coverage;
 result = half4(innerShadowColor.rgb * shadowAlpha, shadowAlpha)
  + result * (1.0 - shadowAlpha);
 if (prismOpacity > 0.0) {
  float prismDepth = -min(sd, 0.0);
  float phase = atan(grad.y, grad.x) * 2.0 + prismDepth / prismWidth * 3.141593 + time;
  half3 spectral = half3(0.5 + 0.5 * cos(float3(0.0, 2.094395, 4.188790) + phase));
  half prismAlpha = prismOpacity * (1.0 - smoothstep(0.0, prismWidth, prismDepth)) * coverage;
  result = half4(spectral * prismAlpha, prismAlpha) + result * (1.0 - prismAlpha);
 }
 half highlightAlpha = highlightColor.a
  * clamp(brightEdge + interactive * 0.20 * (1.0 - fixedBar) * lensEdge, 0.0, 1.0) * coverage;
 result = half4(highlightColor.rgb * highlightAlpha, highlightAlpha)
  + result * (1.0 - highlightAlpha);
 half rimAlpha = (1.0 - smoothstep(0.0, rimWidth, -min(sd, 0.0)))
  * rimOpacity * pow(abs(grad.y), 2.0) * coverage;
 result = half4(half3(rimAlpha), rimAlpha) + result * (1.0 - rimAlpha);
 return result;
}
""";

    private final float density;
    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeMain = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowWide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private static final int[] LEGACY_COLORS = {
            0xFFFF5F9E, 0xFFC46BFF, 0xFF6E8BFF, 0xFF4FD8FF, 0xFFFFFFFF, 0xFFFF5F9E
    };

    private android.graphics.Rect targetRect;

    /** 指定光效包围的矩形（屏幕坐标，view 自身可全屏） */
    public void setTargetRect(android.graphics.Rect r) {
        targetRect = r == null ? null : new android.graphics.Rect(r);
        invalidate();
    }

    private RuntimeShader shader;
    private boolean shaderOk = false;
    private boolean ringMode = false;
    private boolean running = false;
    private long startAt = 0L;
    private float angle = 0f;
    private float time = 0f;

    // 旧设备回退用
    private SweepGradient legacyGradient;
    private final Matrix legacyMatrix = new Matrix();
    private float legacyPhase = 0f;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            angle = (angle + 0.05f) % 6.2831853f;
            time = (time + 0.06f) % 6.2831853f;
            legacyPhase = (legacyPhase + 2.2f) % 360f;
            invalidate();
            postDelayed(this, 33);
        }
    };

    public SiriGlowView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        blackPaint.setColor(0xFF000000);
        glowWide.setStyle(Paint.Style.STROKE);
        glowWide.setMaskFilter(new BlurMaskFilter(dp(6), BlurMaskFilter.Blur.NORMAL));
        strokeMain.setStyle(Paint.Style.STROKE);

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                shader = new RuntimeShader(SHADER_SRC);
                shaderOk = true;
            } catch (Throwable t) {
                shaderOk = false;
            }
        }
    }

    /** 玻璃岛模式下只画彩边，不盖住中间的玻璃 */
    public void setRingMode(boolean ring) {
        ringMode = ring;
        invalidate();
    }

    public void startGlow() {
        if (!running) {
            running = true;
            startAt = SystemClock.uptimeMillis();
            post(tick);
        }
    }

    public void stopGlow() {
        running = false;
        removeCallbacks(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopGlow();
        super.onDetachedFromWindow();
    }

    /** 语音感包络：说话时棱镜更亮 */
    private float envelope() {
        float s = (SystemClock.uptimeMillis() - startAt) / 1000f;
        float e = 0.62f
                + 0.18f * (float) Math.sin(s * 2 * Math.PI * 0.62f)
                + 0.10f * (float) Math.sin(s * 2 * Math.PI * 1.9f + 1.1f);
        return Math.max(0.35f, Math.min(1f, e));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) {
            return;
        }
        float inset = dp(4);
        android.graphics.Rect draw;
        if (targetRect != null && targetRect.width() > 0 && targetRect.height() > 0) {
            draw = new android.graphics.Rect(targetRect);
            draw.inset(-(int) inset, -(int) inset);
        } else {
            draw = new android.graphics.Rect((int) inset, (int) inset,
                    vw - (int) inset, vh - (int) inset);
        }
        rect.set(draw);
        float radius = Math.min(Math.min(rect.width(), rect.height()) / 2f, dp(46));

        if (shaderOk) {
            drawWithShader(canvas, vw, vh, radius);
        } else {
            drawLegacy(canvas, vw, vh, radius);
        }
    }

    private void drawWithShader(Canvas canvas, int w, int h, float radius) {
        try {
            if (rect.width() < dp(20) || rect.height() < dp(10)) {
                return;
            }
            float e = running ? envelope() : 0.7f;
            shader.setFloatUniform("size", rect.width(), rect.height());
            shader.setFloatUniform("origin", rect.left, rect.top);
            shader.setFloatUniform("cornerRadii", radius, radius, radius, radius);
            shader.setColorUniform("materialColor", 0x00000000);
            shader.setColorUniform("innerShadowColor", 0x00000000);
            shader.setColorUniform("highlightColor",
                    ((int) (0.55f * 255) << 24) | 0x00FFFFFF);
            shader.setFloatUniform("angle", angle);
            shader.setFloatUniform("falloff", 4.0f);
            shader.setFloatUniform("innerShadowRadius", dp(10));
            shader.setFloatUniform("rimWidth", dp(1.2f));
            shader.setFloatUniform("rimOpacity", 0.55f);
            shader.setFloatUniform("surfaceStage", 2.0f);
            shader.setFloatUniform("prismOpacity", 0.95f + 0.05f * e);
            shader.setFloatUniform("prismWidth", dp(9f));
            shader.setFloatUniform("interactivePosition", -10000f, -10000f);
            shader.setFloatUniform("interactiveRadius", 1f);
            shader.setFloatUniform("interactiveProgress", 0f);
            shader.setFloatUniform("time", time);
            shaderPaint.setShader(shader);
            canvas.drawRect(0, 0, w, h, shaderPaint);
        } catch (Throwable t) {
            shaderOk = false;
            drawLegacy(canvas, w, h, radius);
        }
    }

    /** Android 13 以下：渐变描边近似 */
    private void drawLegacy(Canvas canvas, int w, int h, float radius) {
        if (legacyGradient == null) {
            legacyGradient = new SweepGradient(w / 2f, h / 2f, LEGACY_COLORS, null);
        }
        legacyMatrix.setRotate(legacyPhase, w / 2f, h / 2f);
        legacyGradient.setLocalMatrix(legacyMatrix);
        float e = running ? envelope() : 0.7f;

        glowWide.setShader(legacyGradient);
        glowWide.setStrokeWidth(dp(8));
        glowWide.setAlpha((int) (55 + 90 * e));
        canvas.drawRoundRect(rect, radius, radius, glowWide);

        strokeMain.setShader(legacyGradient);
        strokeMain.setStrokeWidth(dp(2.2f));
        strokeMain.setAlpha((int) (170 + 85 * e));
        canvas.drawRoundRect(rect, radius, radius, strokeMain);
    }

    private int dp(float v) {
        return Math.round(density * v);
    }
}
