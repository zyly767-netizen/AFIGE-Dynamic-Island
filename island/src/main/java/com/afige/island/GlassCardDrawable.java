package com.afige.island;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/** 卡片背景：把身后的海报做"模糊取样"再画进圆角卡里，做出玻璃卡的感觉 */
public class GlassCardDrawable extends Drawable {

    private static Bitmap sBlur;   // 缩小版海报（画大时自然模糊）
    private static int sImgW, sImgH;

    private final View host;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final int radius;
    private final boolean dark;

    public GlassCardDrawable(View v, int radiusPx, boolean darkTheme) {
        host = v;
        radius = radiusPx;
        dark = darkTheme;
        if (sBlur == null) {
            try {
                Bitmap full = BitmapFactory.decodeResource(
                        v.getResources(), R.drawable.bg_weilong);
                sImgW = full.getWidth();
                sImgH = full.getHeight();
                int bw = Math.max(8, sImgW / 24);
                int bh = Math.max(8, sImgH / 24);
                sBlur = Bitmap.createScaledBitmap(full, bw, bh, true);
                full.recycle();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        rect.set(getBounds());
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);

        if (sBlur != null) {
            int[] loc = new int[2];
            host.getLocationInWindow(loc);
            View root = host.getRootView();
            int ww = root.getWidth();
            int wh = root.getHeight();
            if (ww > 0 && wh > 0) {
                float scale = Math.max((float) ww / sImgW, (float) wh / sImgH);
                float drawW = sImgW * scale;
                float drawH = sImgH * scale;
                float ox = (ww - drawW) / 2f;
                float oy = (wh - drawH) / 2f;

                // 视图位置映射到海报坐标
                float left = Math.max(0, loc[0] - ox);
                float top = Math.max(0, loc[1] - oy);
                float right = Math.min(drawW, loc[0] + getBounds().width() - ox);
                float bottom = Math.min(drawH, loc[1] + getBounds().height() - oy);
                if (right > left && bottom > top) {
                    src.set(
                            (int) (left / scale), (int) (top / scale),
                            (int) (right / scale), (int) (bottom / scale));
                    canvas.drawBitmap(sBlur, src, rect, paint);
                }
            }
        }

        tint.setColor(dark ? 0xCC101915 : 0xB8FFFFFF);
        canvas.drawRoundRect(rect, radius, radius, tint);
        // 顶部高光
        tint.setColor(dark ? 0x18FFFFFF : 0x66FFFFFF);
        canvas.drawRoundRect(new RectF(rect.left, rect.top, rect.right, rect.top + radius * 0.5f),
                radius, radius, tint);
        canvas.restore();

        tint.setColor(dark ? 0x22FFFFFF : 0x88FFFFFF);
        tint.setStyle(Paint.Style.STROKE);
        tint.setStrokeWidth(2f);
        canvas.drawRoundRect(rect, radius, radius, tint);
        tint.setStyle(Paint.Style.FILL);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter cf) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
