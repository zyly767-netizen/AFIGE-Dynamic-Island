package com.afige.island

import com.afige.island.UiTheme

import android.content.Context
import android.widget.CompoundButton
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.shapes.Capsule

/** 用库的玻璃渲染做的开关，接口对齐 CompoundButton */
class GlassSwitch(ctx: Context) : FrameLayout(ctx) {

    private var checkedState = false
    private var listener: CompoundButton.OnCheckedChangeListener? = null
    private var accent = UiTheme.accent
    private var dark = false
    private var bgColor = 0xFFF6F7F5.toInt()

    private val stub: CompoundButton = android.widget.CheckBox(ctx)

    private val compose = ComposeView(ctx)

    init {
        clipChildren = false
        clipToPadding = false
        addView(compose, LayoutParams(dp(74), dp(46)))
        val lo = ComposeOwner()
        compose.setViewTreeLifecycleOwner(lo)
        compose.setViewTreeViewModelStoreOwner(lo)
        compose.setViewTreeSavedStateRegistryOwner(lo)
        compose.setContent { Body() }
    }

    fun setAccentColor(c: Int) { accent = c; refresh() }
    fun setDarkMode(d: Boolean) { dark = d; refresh() }
    fun setBg(c: Int) { bgColor = c; refresh() }

    private var tick by mutableIntStateOf(0)
    private fun refresh() { tick++ }

    fun setChecked(c: Boolean) {
        if (checkedState == c) return
        checkedState = c
        refresh()
    }

    fun isChecked(): Boolean = checkedState

    fun setOnCheckedChangeListener(l: CompoundButton.OnCheckedChangeListener?) {
        listener = l
    }

    private fun toggle() {
        checkedState = !checkedState
        refresh()
        listener?.onCheckedChanged(stub, checkedState)
    }

    @Composable
    private fun Body() {
        val t = tick
        val on = checkedState
        val backdrop = rememberCanvasBackdrop { drawRect(Color(bgColor)) }
        if (t < 0) Unit
        com.afige.island.catalog.LiquidToggle(
            selected = { checkedState },
            onSelect = { v ->
                if (checkedState != v) {
                    checkedState = v
                    refresh()
                    listener?.onCheckedChanged(stub, checkedState)
                }
            },
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize().padding(9.dp)
        )
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

}
