package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import com.afige.island.catalog.LiquidToggle
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.shapes.Capsule

object GlassCard {

    interface Cb {
        fun onToggle(v: Boolean)
    }

    /** 开关前的拦截：返回 false 则本次不生效（用于验证码等） */
    interface Gate {
        fun allow(v: Boolean): Boolean
    }

    @JvmStatic
    fun create(
        ctx: Context,
        icon: String,
        title: String,
        sub: String,
        checked: Boolean,
        dark: Boolean,
        bg: Int,
        cb: Cb
    ): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Card(icon, title, sub, checked, dark, bg, cb) }
        return v
    }

    @JvmStatic
    fun createGated(
        ctx: Context,
        icon: String,
        title: String,
        sub: String,
        checked: Boolean,
        dark: Boolean,
        bg: Int,
        cb: Cb,
        gate: Gate
    ): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Card(icon, title, sub, checked, dark, bg, cb, gate) }
        return v
    }

    @Composable
    private fun Card(icon: String, title: String, sub: String, checked: Boolean, dark: Boolean, bg: Int, cb: Cb, gate: Gate? = null) {
        var on by remember { mutableStateOf(checked) }
        val backdrop = rememberPosterBackdrop()
        Row(
            Modifier
                .fillMaxWidth()
                .height(74.dp)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(22.dp) },
                    effects = { blur(6f.dp.toPx()); lens(28f.dp.toPx(), 28f.dp.toPx()) },
                    onDrawSurface = {
                        drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f))
                    }
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).background(Color(0x220F8A5A), CircleShape),
                contentAlignment = Alignment.Center
            ) { BasicText(icon, style = TextStyle(fontSize = 18.sp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)))
                Spacer(Modifier.height(2.dp))
                BasicText(sub, style = TextStyle(fontSize = 11.sp, color = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)))
            }
            Box(Modifier.size(84.dp, 46.dp), contentAlignment = Alignment.Center) {
                LiquidToggle(
                    selected = { on },
                    onSelect = { v ->
                        if (on != v) {
                            if (gate != null && !gate.allow(v)) {
                                return@LiquidToggle
                            }
                            on = v
                            cb.onToggle(v)
                        }
                    },
                    backdrop = backdrop,
                    modifier = Modifier.width(56.dp).height(34.dp)
                )
            }
        }
    }
}
