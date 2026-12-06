package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.afige.island.catalog.LiquidBottomTab
import com.afige.island.catalog.LiquidBottomTabs
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** 用库的 layerBackdrop 录制原生界面，底栏走 LiquidBottomTabs 的真实折射 */
object GlassBarHost {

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
    ): View {
        (contentView.parent as? android.view.ViewGroup)?.removeView(contentView)
        val compose = ComposeView(ctx)
        val lo = ComposeOwner()
        compose.setViewTreeLifecycleOwner(lo)
        compose.setViewTreeViewModelStoreOwner(lo)
        compose.setViewTreeSavedStateRegistryOwner(lo)
        compose.setContent { Root(contentView, isDark, startIndex, cb) }
        return compose
    }

    @Composable
    private fun Root(content: View, dark: Boolean, startIndex: Int, cb: TabCallback) {
        val backdrop = rememberLayerBackdrop()
        var selected by remember { mutableIntStateOf(startIndex) }


        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { content },
                modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)
            )
            LiquidBottomTabs(
                selectedTabIndex = { selected },
                onTabSelected = { idx ->
                    selected = idx
                    cb.onSelect(idx)
                },
                backdrop = backdrop,
                tabsCount = 2,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .height(70.dp)
            ) {
                LiquidBottomTab(onClick = { selected = 0; cb.onSelect(0) }) {
                    VectorIcon(HOME_ICON, if (selected == 0) Color(UiTheme.accent) else Color(0xFF7C8A81))
                    BasicText(
                        "主页",
                        style = TextStyle(
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            color = if (selected == 0) Color(UiTheme.accent) else Color(0xFF7C8A81)
                        )
                    )
                }
                LiquidBottomTab(onClick = { selected = 1; cb.onSelect(1) }) {
                    VectorIcon(GEAR_ICON, if (selected == 1) Color(UiTheme.accent) else Color(0xFF7C8A81))
                    BasicText(
                        "设置",
                        style = TextStyle(
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            color = if (selected == 1) Color(UiTheme.accent) else Color(0xFF7C8A81)
                        )
                    )
                }
            }
        }
    }

    private const val HOME_ICON = "M4 11 L12 4 L20 11 V20 H14 V15 H10 V20 H4 Z"
    private const val GEAR_ICON =
        "M19.14 12.94c.04-.3.06-.61.06-.94 0-.33-.02-.64-.06-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.04.3-.06.61-.06.94s.02.64.06.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z"

    @Composable
    private fun VectorIcon(pathData: String, color: Color) {
        val path = remember(pathData) {
            PathParser().parsePathString(pathData).toPath()
        }
        Canvas(Modifier.size(20.dp)) {
            val k = size.minDimension / 24f
            withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                drawPath(path, color)
            }
        }
    }
}
