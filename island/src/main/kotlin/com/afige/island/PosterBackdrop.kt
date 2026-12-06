package com.afige.island

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/**
 * 真正的海报背景 Backdrop：把海报按窗口坐标画进卡片区域，
 * 库的 blur/lens 就是对这块真实画面做折射，而不是纯色。
 */
private var cachedPoster: ImageBitmap? = null

@Composable
fun rememberPosterBackdrop(): com.kyant.backdrop.Backdrop {
    val view = LocalView.current
    val cfg = LocalConfiguration.current
    // 全局只解码一次，避免每张卡片都解码大图导致卡顿
    val poster: ImageBitmap? = remember {
        cachedPoster ?: runCatching {
            val bmp = BitmapFactory.decodeResource(view.resources, R.drawable.bg_weilong)
            bmp.asImageBitmap().also { cachedPoster = it }
        }.getOrNull()
    }

    val density = androidx.compose.ui.platform.LocalDensity.current.density
    return rememberCanvasBackdrop {
        val img = poster ?: return@rememberCanvasBackdrop
        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        // 卡片本地区域对应到窗口坐标 (loc.x, loc.y)，再映射到海报
        val wW = cfg.screenWidthDp * density
        val wH = cfg.screenHeightDp * density
        val iw = img.width.toFloat()
        val ih = img.height.toFloat()
        val k = maxOf(wW / iw, wH / ih)
        val drawW = iw * k
        val drawH = ih * k
        val ox = (wW - drawW) / 2f
        val oy = (wH - drawH) / 2f

        translate(-loc[0] - ox, -loc[1] - oy) {
            scale(k, pivot = Offset.Zero) {
                drawImage(
                    img,
                    dstSize = IntSize(img.width, img.height)
                )
            }
        }
    }
}
