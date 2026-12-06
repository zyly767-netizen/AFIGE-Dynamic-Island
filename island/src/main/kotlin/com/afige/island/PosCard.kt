package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import com.afige.island.catalog.LiquidButton
import com.afige.island.catalog.LiquidSlider
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object PosCard {

    interface Cb {
        fun onAlign(v: Int)
        fun onTextOffset(v: Int)
        fun onIconSide(v: Int)
        fun onIconOffset(v: Int)
    }

    @JvmStatic
    fun create(
        ctx: Context,
        align: Int,
        textOffset: Int,
        iconSide: Int,
        iconOffset: Int,
        dark: Boolean,
        bg: Int,
        cb: Cb
    ): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(align, textOffset, iconSide, iconOffset, dark, bg, cb) }
        return v
    }

    @Composable
    private fun Body(a0: Int, t0: Int, i0: Int, o0: Int, dark: Boolean, bg: Int, cb: Cb) {
        var align by remember { mutableIntStateOf(a0) }
        var tOff by remember { mutableIntStateOf(t0) }
        var side by remember { mutableIntStateOf(i0) }
        var iOff by remember { mutableIntStateOf(o0) }

        val backdrop = rememberPosterBackdrop()
        val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)
        val sub = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)
        val accent = Color(UiTheme.accent)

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
            BasicText("文字位置", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("靠左", align == 0, accent, dark, backdrop, modifier = Modifier.weight(1f)) { align = 0; cb.onAlign(0) }
                Chip("居中", align == 1, accent, dark, backdrop, modifier = Modifier.weight(1f)) { align = 1; cb.onAlign(1) }
                Chip("靠右", align == 2, accent, dark, backdrop, modifier = Modifier.weight(1f)) { align = 2; cb.onAlign(2) }
            }
            Spacer(Modifier.height(12.dp))
            BasicText("左右偏移：$tOff dp", style = TextStyle(fontSize = 12.sp, color = sub))
            LiquidSlider(
                value = { tOff.toFloat() },
                onValueChange = { v ->
                    val iv = v.toInt()
                    if (iv != tOff) { tOff = iv; cb.onTextOffset(iv) }
                },
                valueRange = 0f..80f,
                visibilityThreshold = 1f,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
            Spacer(Modifier.height(12.dp))
            BasicText("图标位置", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("图标靠左", side == 0, accent, dark, backdrop, modifier = Modifier.weight(1f)) { side = 0; cb.onIconSide(0) }
                Chip("图标靠右", side == 1, accent, dark, backdrop, modifier = Modifier.weight(1f)) { side = 1; cb.onIconSide(1) }
            }
            Spacer(Modifier.height(12.dp))
            BasicText("图标偏移：$iOff dp", style = TextStyle(fontSize = 12.sp, color = sub))
            LiquidSlider(
                value = { iOff.toFloat() },
                onValueChange = { v ->
                    val iv = v.toInt()
                    if (iv != iOff) { iOff = iv; cb.onIconOffset(iv) }
                },
                valueRange = 0f..80f,
                visibilityThreshold = 1f,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().height(36.dp)
            )
        }
    }

    @Composable
    private fun Chip(
        label: String,
        on: Boolean,
        accent: Color,
        dark: Boolean,
        backdrop: com.kyant.backdrop.Backdrop,
        modifier: Modifier,
        click: () -> Unit
    ) {
        LiquidButton(
            onClick = click,
            backdrop = backdrop,
            modifier = modifier.height(40.dp),
            surfaceColor = if (on) accent.copy(alpha = 0.85f)
            else if (dark) Color.White.copy(0.12f) else Color.White.copy(0.30f)
        ) {
            BasicText(
                label,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (on) Color.White else accent
                )
            )
        }
    }
}
