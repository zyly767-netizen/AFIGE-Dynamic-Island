package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.background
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

@Composable
private fun MiuixTab(icon: String, label: String, on: Boolean, dark: Boolean, click: () -> Unit) {
    Column(
        Modifier.clickable { click() }.padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BasicText(icon, style = TextStyle(fontSize = 18.sp,
            color = if (on) Color(0xFF3482FF) else if (dark) Color(0xFF8E8E93) else Color(0xFF8E8E93)))
        BasicText(label, style = TextStyle(fontSize = 11.sp,
            color = if (on) Color(0xFF3482FF) else if (dark) Color(0xFF8E8E93) else Color(0xFF8E8E93)))
    }
}

object MiuixSkeleton {
    @JvmStatic
    fun create(ctx: Context, dark: Boolean): View {
        val v = ComposeView(ctx)
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(dark) }
        return v
    }

    @Composable
    private fun Body(dark: Boolean) {
        var tab by remember { mutableIntStateOf(0) }
        val backdrop = rememberPosterBackdrop()
        Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(24.dp).padding(bottom = 96.dp)) {
                    BasicText(if (tab == 0) "miuix · 主页" else "miuix · 设置",
                        style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold,
                            color = if (dark) Color(0xFFEAF2EE) else Color(0xFF10131A)))
                    Spacer(Modifier.height(10.dp))
                    BasicText("Miuix 库已接入，下一步用它的 Card / Switch / Slider 重建卡片",
                        style = TextStyle(fontSize = 13.sp,
                            color = if (dark) Color(0xFF90A39A) else Color(0xFF6B7A72)))
                }
                // Miuix 底栏：不使用任何液态玻璃，保持 HyperOS 的实底风格
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F7)),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixTab("⌂", "主页", tab == 0, dark) { tab = 0 }
                    MiuixTab("⚙", "设置", tab == 1, dark) { tab = 1 }
                }
        }
    }
}
