package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.afige.island.catalog.LiquidSlider
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object SizeCard {

    interface Cb {
        fun onW(v: Int)
        fun onH(v: Int)
        fun onX(v: Int)
        fun onY(v: Int)
    }

    @JvmStatic
    fun create(ctx: Context, w: Int, h: Int, x: Int, y: Int, dark: Boolean, bg: Int, cb: Cb): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(w, h, x, y, dark, bg, cb) }
        return v
    }

    @Composable
    private fun Body(w0: Int, h0: Int, x0: Int, y0: Int, dark: Boolean, bg: Int, cb: Cb) {
        var w by remember { mutableIntStateOf(w0) }
        var h by remember { mutableIntStateOf(h0) }
        var x by remember { mutableIntStateOf(x0) }
        var y by remember { mutableIntStateOf(y0) }
        val backdrop = rememberPosterBackdrop()
        val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF6B7A72)

        Column(
            Modifier
                .fillMaxWidth()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(26.dp) },
                    effects = { blur(6f.dp.toPx()); lens(22f.dp.toPx(), 22f.dp.toPx()) },
                    onDrawSurface = {
                        drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f))
                    }
                )
                .padding(16.dp)
        ) {
            Label("宽度：$w dp", ink)
            LiquidSlider(
                value = { (w - 60).toFloat() },
                onValueChange = { v ->
                    val nv = 60 + v.toInt()
                    if (nv != w) { w = nv; cb.onW(nv) }
                },
                valueRange = 0f..260f, visibilityThreshold = 1f, backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
            Label("高度：$h dp", ink)
            LiquidSlider(
                value = { (h - 20).toFloat() },
                onValueChange = { v ->
                    val nv = 20 + v.toInt()
                    if (nv != h) { h = nv; cb.onH(nv) }
                },
                valueRange = 0f..120f, visibilityThreshold = 1f, backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
            Label("水平位置：$x", ink)
            LiquidSlider(
                value = { x.toFloat() },
                onValueChange = { v ->
                    val nv = v.toInt()
                    if (nv != x) { x = nv; cb.onX(nv) }
                },
                valueRange = 0f..1000f, visibilityThreshold = 1f, backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
            Label("竖直位置：$y", ink)
            LiquidSlider(
                value = { y.toFloat() },
                onValueChange = { v ->
                    val nv = v.toInt()
                    if (nv != y) { y = nv; cb.onY(nv) }
                },
                valueRange = 0f..600f, visibilityThreshold = 1f, backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
        }
    }

    @Composable
    private fun Label(t: String, c: Color) {
        BasicText(
            t,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c)
        )
    }
}
