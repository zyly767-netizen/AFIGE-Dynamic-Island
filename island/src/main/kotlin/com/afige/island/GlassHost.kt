package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur

/** 把任意原生 View 包进 Compose，并叠一条 Kyant 液态玻璃底栏 */
private class FallbackOwner : LifecycleOwner {
    val registry = androidx.lifecycle.LifecycleRegistry(this)
    override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
    init { registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
    companion object {
        val store = object : ViewModelStoreOwner {
            override val viewModelStore = androidx.lifecycle.ViewModelStore()
        }
    }
}

object GlassHost {

    /** Java 友好的回调，避免在 Java 里出现 Kotlin 函数类型 */
    interface TabCallback {
        fun onSelect(index: Int)
    }

    @JvmStatic
    fun create(
        ctx: Context,
        owner: Any,
        contentView: View,
        isDark: Boolean,
        startIndex: Int,
        cb: TabCallback
    ): ComposeView = create(ctx, owner, contentView, isDark, startIndex) { cb.onSelect(it) }

    @JvmStatic
    fun create(
        ctx: Context,
        owner: Any,
        contentView: View,
        isDark: Boolean,
        startIndex: Int,
        onSelect: (Int) -> Unit
    ): ComposeView {
        // 先把它从原来的父容器里摘出来，否则 AndroidView 会因已有 parent 崩溃
        (contentView.parent as? android.view.ViewGroup)?.removeView(contentView)
        val view = ComposeView(ctx)
        val lo: LifecycleOwner = if (owner is LifecycleOwner) owner else FallbackOwner()
        view.setViewTreeLifecycleOwner(lo)
        if (owner is ViewModelStoreOwner) {
            view.setViewTreeViewModelStoreOwner(owner)
        } else {
            view.setViewTreeViewModelStoreOwner(FallbackOwner.store)
        }
        if (owner is androidx.savedstate.SavedStateRegistryOwner) {
            view.setViewTreeSavedStateRegistryOwner(owner)
        }
        view.setContent {
            HostRoot(contentView, isDark, startIndex, onSelect)
        }
        return view
    }

    @Composable
    private fun HostRoot(content: View, dark: Boolean, initial: Int, listener: (Int) -> Unit) {
        val lb = rememberLayerBackdrop()
        var sel by remember { mutableIntStateOf(initial) }
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { content },
                modifier = Modifier.fillMaxSize().layerBackdrop(lb)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .height(72.dp)
                    .drawBackdrop(
                        backdrop = lb,
                        shape = { RoundedCornerShape(36.dp) },
                        effects = { blur(22f) }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Tab("🏠", "主页", sel == 0, dark) {
                    sel = 0
                    listener.invoke(0)
                }
                Tab("⚙️", "设置", sel == 1, dark) {
                    sel = 1
                    listener.invoke(1)
                }
            }
        }
    }

    @Composable
    private fun Tab(icon: String, label: String, on: Boolean, dark: Boolean, click: () -> Unit) {
        Column(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = click
                )
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicText(icon, style = TextStyle(fontSize = 18.sp, textAlign = TextAlign.Center))
            BasicText(
                label,
                style = TextStyle(
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = when {
                        on -> Color(UiTheme.accent)
                        dark -> Color(0xFF93A79A)
                        else -> Color(0xFF7C8A81)
                    }
                )
            )
        }
    }
}

