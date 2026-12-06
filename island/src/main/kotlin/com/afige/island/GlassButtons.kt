package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.afige.island.catalog.LiquidButton
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/** 库的液态玻璃按钮，包成 View 塞进原生布局 */
object GlassButtons {

    interface Cb {
        fun onRun()
        fun onTest()
    }

    @JvmStatic
    fun create(
        ctx: Context,
        owner: Any,
        running: Boolean,
        dark: Boolean,
        accent: Int,
        bg: Int,
        cb: Cb
    ): View {
        val v = ComposeView(ctx)
        val lo = if (owner is LifecycleOwner && owner is ViewModelStoreOwner &&
            owner is androidx.savedstate.SavedStateRegistryOwner) owner else ComposeOwner()
        v.setViewTreeLifecycleOwner(lo as LifecycleOwner)
        v.setViewTreeViewModelStoreOwner(lo as ViewModelStoreOwner)
        v.setViewTreeSavedStateRegistryOwner(lo as androidx.savedstate.SavedStateRegistryOwner)
        v.setContent { Row(Modifier.fillMaxWidth().height(48.dp)) { Btn(running, dark, accent, bg, cb) } }
        return v
    }

    @Composable
    private fun Row(
        modifier: Modifier,
        content: @Composable () -> Unit
    ) = androidx.compose.foundation.layout.Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }

    @Composable
    private fun Btn(running: Boolean, dark: Boolean, accent: Int, bg: Int, cb: Cb) {
        val backdrop = rememberCanvasBackdrop {
            drawRect(Color(bg))
        }
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidButton(
                onClick = { cb.onRun() },
                backdrop = backdrop,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                surfaceColor = if (running) Color(accent).copy(alpha = 0.85f)
                else if (dark) Color.White.copy(alpha = 0.14f)
                else Color.White.copy(alpha = 0.55f)
            ) {
                BasicText(
                    if (running) "● 已开启" else "○ 未开启",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = if (running) Color.White else Color(accent)
                    )
                )
            }
            LiquidButton(
                onClick = { cb.onTest() },
                backdrop = backdrop,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                surfaceColor = if (dark) Color.White.copy(alpha = 0.10f)
                else Color.White.copy(alpha = 0.50f)
            ) {
                BasicText(
                    "⇪ 测试通知",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(accent)
                    )
                )
            }
        }
    }
}
