package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object GlassTextCard {
    interface Cb { fun onRow(i: Int) }

    @JvmStatic
    fun create(ctx: Context, rows: Array<String>, clickable: BooleanArray,
               dark: Boolean, cb: Cb): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(rows, clickable, dark, cb) }
        return v
    }

    @Composable
    private fun Body(rows: Array<String>, clickable: BooleanArray, dark: Boolean, cb: Cb) {
        val bd = rememberPosterBackdrop()
        val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)
        val accent = Color(UiTheme.accent)
        val dim = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)
        Column(
            Modifier.fillMaxWidth()
                .drawBackdrop(bd, { RoundedCornerShape(26.dp) },
                    { blur(6f.dp.toPx()); lens(22f.dp.toPx(), 22f.dp.toPx()) },
                    onDrawSurface = { drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f)) })
                .padding(vertical = 6.dp)
        ) {
            rows.forEachIndexed { i, label ->
                val can = clickable.getOrElse(i) { false }
                BasicText(
                    label,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (can) Modifier.clickable { cb.onRow(i) } else Modifier)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (can) accent else ink
                    )
                )
                if (i < rows.size - 1) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .height(1.dp)
                        .background(if (dark) Color(0x1AFFFFFF) else Color(0x14000000)))
                }
            }
        }
    }
}


