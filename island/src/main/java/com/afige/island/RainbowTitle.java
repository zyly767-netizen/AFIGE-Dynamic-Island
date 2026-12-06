package com.afige.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.TextView;

/** 炫彩双线标题：白色描边 + 渐变填充 */
public class RainbowTitle extends TextView {

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    public RainbowTitle(Context c) {
        super(c);
    }

    public RainbowTitle(Context c, AttributeSet a) {
        super(c, a);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Paint p = getPaint();
        if (getWidth() > 0) {
            p.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
                    new int[]{0xFFFF4D8D, 0xFFFF9F0A, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2},
                    null, Shader.TileMode.CLAMP));
        }
        // 第一层：白色粗描边（双线的外线）
        stroke.set(p);
        stroke.setShader(null);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(3.5f));
        stroke.setColor(0xFFFFFFFF);
        canvas.save();
        canvas.translate(getPaddingLeft(), getPaddingTop());
        canvas.drawText(getText().toString(), 0, getBaseline() - getPaddingTop(), stroke);
        canvas.restore();

        // 第二层：渐变填充
        p.setStyle(Paint.Style.FILL);
        super.onDraw(canvas);
    }

    private float dp(float v) {
        return getResources().getDisplayMetrics().density * v;
    }
}
