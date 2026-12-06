package com.afige.island;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/**
 * 玻璃折射色散层（超级岛 Pro 的 01 号 AGSL 原样搬过来）：
 * 沿圆角边缘把内容采样 7 次（红→紫），边缘出现一条彩虹光带。
 * 内容用一条玻璃渐变代替真实背景，没有背景采样也能出效果。
 * Android 13 以下不绘制。
 */
public class DispersionView extends View {

    private static final String SHADER_SRC = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
uniform float contentScale;
uniform float concavePinch;
uniform float junctionHalfWidth;
uniform float junctionTransition;
uniform float dispersionLimit;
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
float circleMap(float x) {
 return 1.0 - sqrt(1.0 - x * x);
}
half4 main(float2 coord) {
 float2 halfSize = size * 0.5;
 float2 localCoord = coord + offset;
 float2 centeredCoord = localCoord - halfSize;
 float safeScale = max(contentScale, 1.0);
 float2 zoomedCoord = halfSize + centeredCoord / safeScale - offset;
 if (junctionHalfWidth > 0.01) {
  float start = max(0.0, junctionHalfWidth - junctionTransition);
  float plateau = 1.0 - smoothstep(start, junctionHalfWidth, abs(centeredCoord.x));
  zoomedCoord = coord + (centeredCoord / safeScale - centeredCoord) * plateau;
  zoomedCoord.y += centeredCoord.y * plateau * concavePinch;
 }
 float radius = radiusAt(coord, cornerRadii);
 float sd = sdRoundedRect(centeredCoord, halfSize, radius);
 if (-sd >= refractionHeight) { return content.eval(zoomedCoord); }
 sd = min(sd, 0.0);
 float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
 float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
 float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius)
  + depthEffect * normalize(centeredCoord));
 float2 refractedCoord = zoomedCoord + d * grad;
 if (chromaticAberration <= 0.0) return content.eval(refractedCoord);
 float dispersionIntensity = chromaticAberration
  * (0.30 + 0.70 * abs((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y)));
 float2 dispersedCoord = grad * min(abs(d) * dispersionIntensity, dispersionLimit);
 half4 color = half4(0.0);
 half4 red = content.eval(refractedCoord + dispersedCoord);
 color.r += red.r / 3.5; color.a += red.a / 7.0;
 half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
 color.r += orange.r / 3.5; color.g += orange.g / 7.0; color.a += orange.a / 7.0;
 half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
 color.r += yellow.r / 3.5; color.g += yellow.g / 3.5; color.a += yellow.a / 7.0;
 half4 green = content.eval(refractedCoord);
 color.g += green.g / 3.5; color.a += green.a / 7.0;
 half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
 color.g += cyan.g / 3.5; color.b += cyan.b / 3.0; color.a += cyan.a / 7.0;
 half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
 color.b += blue.b / 3.0; color.a += blue.a / 7.0;
 half4 purple = content.eval(refractedCoord - dispersedCoord);
 color.r += purple.r / 7.0; color.b += purple.b / 3.0; color.a += purple.a / 7.0;
 return color;
}
""";

    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int screenX = 0;
    private int screenY = 0;
    private static boolean warned = false;
    private RuntimeShader shader;
    private BitmapShader contentShader;
    private boolean ok = false;

    /** 用无障碍截屏的真实屏幕画面作为 content */
    public void setBackdrop(android.graphics.Bitmap b) {
        if (b == null) return;
        try {
            contentShader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            backdropW = b.getWidth();
            backdropH = b.getHeight();
            ok = true;   // 有了内容源就可以画了
            invalidate();
        } catch (Throwable t) {
            fail("backdrop 设置失败 " + t.getClass().getSimpleName());
        }
    }

    /** 岛在屏幕上的位置，用于把壁纸采样对齐到"背后" */
    public void setScreenOffset(int x, int y) {
        if (x != screenX || y != screenY) {
            screenX = x;
            screenY = y;
            invalidate();
        }
    }

    public DispersionView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_HARDWARE, null);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                shader = new RuntimeShader(SHADER_SRC);
                ok = true;
            } catch (Throwable t) {
                ok = false;
                fail("AGSL 编译失败 " + t.getClass().getSimpleName());
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        rect.set(0, 0, w, h);
        float radius = Math.min(w, h) / 2f;

        if (!ok) {
            drawFallbackBand(canvas, w, h);
            return;
        }
        if (contentShader == null) {
            drawFallbackBand(canvas, w, h);
            return;
        }
        try {
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setScale(w / (float) backdropW, h / (float) backdropH);
            m.postTranslate(-screenX, -screenY);
            contentShader.setLocalMatrix(m);

            shader.setInputShader("content", contentShader);
            shader.setFloatUniform("size", w, h);
            shader.setFloatUniform("offset", 0f, 0f);
            shader.setFloatUniform("cornerRadii", radius, radius, radius, radius);
            shader.setFloatUniform("refractionHeight", dp(22));
            shader.setFloatUniform("refractionAmount", dp(11));
            shader.setFloatUniform("depthEffect", 0f);
            shader.setFloatUniform("chromaticAberration", 1.0f);
            shader.setFloatUniform("contentScale", 1f);
            shader.setFloatUniform("concavePinch", 0f);
            shader.setFloatUniform("junctionHalfWidth", 0f);
            shader.setFloatUniform("junctionTransition", 0f);
            shader.setFloatUniform("dispersionLimit", dp(7));
            paint.setShader(shader);
            canvas.drawRect(rect, paint);

        } catch (Throwable t) {
            ok = false;
            fail("着色器绘制异常 " + t.getClass().getSimpleName());
            drawFallbackBand(canvas, w, h);
        }
    }

    private int backdropW = 1, backdropH = 1;

    private void fail(String msg) {
        IslandLog.log(getContext(), "dispersion: " + msg);
        if (!warned) {
            warned = true;
            try {
                android.widget.Toast.makeText(getContext(),
                        "液态玻璃着色器未生效：" + msg, android.widget.Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 失败时的近似：底部彩虹带 */
    private void drawFallbackBand(Canvas canvas, int w, int h) {
        float radius = Math.min(w, h) / 2f;
        int save = canvas.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(new RectF(0, 0, w, h), radius, radius, android.graphics.Path.Direction.CW);
        canvas.clipPath(clip);
        float band = Math.max(dp(8), h * 0.34f);
        float baseY = h - dp(1.2f);
        int[] colors = {0x00FF8FB1, 0xFFFF8FB1, 0xFFFFC46B, 0xFFA8E08C,
                0xFF8FD8FF, 0xFF9AA8FF, 0xFFC98FFF, 0x00C98FFF};
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, 0, colors, null, Shader.TileMode.CLAMP));
        p.setAlpha(110);
        p.setMaskFilter(new android.graphics.BlurMaskFilter(dp(4),
                android.graphics.BlurMaskFilter.Blur.NORMAL));
        canvas.drawRect(dp(2), baseY - band, w - dp(2), baseY, p);
        canvas.restoreToCount(save);
    }

    private int dp(float v) {
        return Math.round(density * v);
    }
}
