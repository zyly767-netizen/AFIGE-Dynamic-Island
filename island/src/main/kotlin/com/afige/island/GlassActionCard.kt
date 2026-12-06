package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.view.View
import androidx.compose.foundation.clickable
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
import com.afige.island.catalog.LiquidToggle
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object GlassActionCard {
    interface Cb {
        fun onToggle(v: Boolean)
        fun onAction()
    }

    @JvmStatic
    fun create(ctx: Context, title: String, sub: String, action: String,
               checked: Boolean, dark: Boolean, cb: Cb): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent {
            var on by remember { mutableStateOf(checked) }
            val bd = rememberPosterBackdrop()
            val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)
            val subC = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)
            val accent = Color(UiTheme.accent)
            Column(
                Modifier.fillMaxWidth()
                    .drawBackdrop(bd, { RoundedCornerShape(26.dp) },
                        { blur(6f.dp.toPx()); lens(22f.dp.toPx(), 22f.dp.toPx()) },
                        onDrawSurface = { drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f)) })
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BasicText(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                        Spacer(Modifier.height(3.dp))
                        BasicText(sub, style = TextStyle(fontSize = 11.sp, color = subC))
                    }
                    Box(Modifier.size(84.dp, 46.dp)) {
                        LiquidToggle(selected = { on }, onSelect = { n ->
                            on = n; cb.onToggle(n)
                        }, backdrop = bd, modifier = Modifier.width(56.dp).height(34.dp)
                            .align(androidx.compose.ui.Alignment.Center))
                    }
                }
                Spacer(Modifier.height(10.dp))
                BasicText(action, modifier = Modifier.clickable { cb.onAction() }
                    .padding(vertical = 6.dp),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent))
            }
        }
        return v
    }
}
