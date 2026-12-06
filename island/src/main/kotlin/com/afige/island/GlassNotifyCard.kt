package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.afige.island.catalog.LiquidToggle
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

object GlassNotifyCard {
    interface Cb {
        fun onPickApps()
        fun onAllApps(v: Boolean)
        fun onCancelSystem(v: Boolean)
    }

    @JvmStatic
    fun create(
        ctx: Context,
        status: String,
        allApps: Boolean,
        cancelSystem: Boolean,
        dark: Boolean,
        cb: Cb
    ): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(status, allApps, cancelSystem, dark, cb) }
        return v
    }

    @Composable
    private fun Body(status: String, all0: Boolean, can0: Boolean, dark: Boolean, cb: Cb) {
        var all by remember { mutableStateOf(all0) }
        var can by remember { mutableStateOf(can0) }
        val bd = rememberPosterBackdrop()
        val ink = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)
        val sub = if (dark) Color(0xFF90A39A) else Color(0xFF8A8A93)
        val accent = Color(UiTheme.accent)

        Column(
            Modifier.fillMaxWidth()
                .drawBackdrop(bd, { RoundedCornerShape(26.dp) },
                    { blur(6f.dp.toPx()); lens(22f.dp.toPx(), 22f.dp.toPx()) },
                    onDrawSurface = { drawRect(if (dark) Color(0xFF101915).copy(0.20f) else Color.White.copy(0.18f)) })
                .padding(16.dp)
        ) {
            BasicText(status, style = TextStyle(fontSize = 12.sp, color = sub))
            Spacer(Modifier.height(8.dp))
            BasicText("选择应用", modifier = Modifier.clickable { cb.onPickApps() }
                .padding(vertical = 6.dp),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent))
            Spacer(Modifier.height(4.dp))
            SwitchRow("全部应用通知上岛", all, dark, ink) { all = it; cb.onAllApps(it) }
            Spacer(Modifier.height(6.dp))
            SwitchRow("上岛时关闭系统横幅（需 Shizuku）", can, dark, ink) { can = it; cb.onCancelSystem(it) }
            Spacer(Modifier.height(8.dp))
            BasicText("只显示勾选应用的通知；开启后尝试用 Shizuku 压掉该应用的横幅，通知本身仍留在通知栏",
                style = TextStyle(fontSize = 10.sp, color = sub))
        }
    }

    @Composable
    private fun SwitchRow(label: String, on0: Boolean, dark: Boolean, ink: Color, cb: (Boolean) -> Unit) {
        var on by remember { mutableStateOf(on0) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ink))
            Box(Modifier.size(84.dp, 46.dp)) {
                LiquidToggle(selected = { on }, onSelect = { on = it; cb(it) },
                    backdrop = rememberPosterBackdrop(),
                    modifier = Modifier.width(56.dp).height(34.dp).align(Alignment.Center))
            }
        }
    }
}
