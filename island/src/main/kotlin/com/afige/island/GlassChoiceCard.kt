package com.afige.island

import com.afige.island.UiTheme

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
import com.afige.island.catalog.LiquidButton
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object GlassChoiceCard {
    interface Cb { fun onPick(i: Int) }

    @JvmStatic
    fun create(ctx: Context, title: String, sub: String, labels: Array<String>,
               selected: Int, dark: Boolean, cb: Cb): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent {
            var pick by remember { mutableIntStateOf(selected) }
            val backdrop = rememberPosterBackdrop()
            val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)
            val accent = Color(UiTheme.accent)
            Column(
                Modifier.fillMaxWidth()
                    .drawBackdrop(backdrop = backdrop,
                        shape = { RoundedCornerShape(26.dp) },
                        effects = { blur(6f.dp.toPx()); lens(22f.dp.toPx(), 22f.dp.toPx()) },
                        onDrawSurface = { drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f)) })
                    .padding(16.dp)
            ) {
                BasicText(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                Spacer(Modifier.height(3.dp))
                BasicText(sub, style = TextStyle(fontSize = 11.sp, color = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    labels.forEachIndexed { i, label ->
                        LiquidButton(
                            onClick = { pick = i; cb.onPick(i) },
                            backdrop = backdrop,
                            modifier = Modifier.weight(1f).height(40.dp),
                            surfaceColor = if (pick == i) accent.copy(alpha = 0.85f)
                            else if (dark) Color.White.copy(0.12f) else Color.White.copy(0.30f)
                        ) {
                            BasicText(label, modifier = Modifier.fillMaxWidth(),
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = if (pick == i) Color.White else accent))
                        }
                    }
                }
            }
        }
        return v
    }
}
