package com.afige.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** 底部的一层柔光色块：给液态玻璃提供可折射的色彩 */
public class GlassGlow extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GlassGlow(Context c) {
        super(c);
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cy = h - h * 0.06f;

        drawBlob(canvas, w * 0.18f, cy, w * 0.55f, 0x66FF7AB6);
        drawBlob(canvas, w * 0.52f, cy + h * 0.01f, w * 0.60f, 0x5580D1FF);
        drawBlob(canvas, w * 0.86f, cy, w * 0.55f, 0x5564E0A0);
    }

    private void drawBlob(Canvas c, float cx, float cy, float r, int color) {
        p.setShader(new RadialGradient(cx, cy, r, color, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
    }
}
