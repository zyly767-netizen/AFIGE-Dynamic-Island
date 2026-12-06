package com.afige.island

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.shapes.RoundedRectangularShape
import androidx.compose.foundation.shape.RoundedCornerShape

/** 所有卡片共用的玻璃底：ComposeView 垫在最底层，内容照旧叠在上面 */
class GlassCardLayout(ctx: Context, private val radiusDp: Int, private val dark: Boolean) : LinearLayout(ctx) {

    private val glass: ComposeView
    private var img: ImageBitmap? = null

    init {
        orientation = VERTICAL
        val owner = ComposeOwner()
        glass = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            isClickable = false
            isFocusable = false
            setContent { Glass() }
        }
        super.addView(glass, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
        if (child === glass || child === inner) {
            super.addView(child, index, params)
            return
        }
        // 内容统一交给内层 LinearLayout
        if (inner == null) {
            inner = LinearLayout(context)
            inner!!.orientation = orientation
            inner!!.gravity = gravity
            val lp = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            super.addView(inner, lp)
        }
        inner!!.addView(child, params)
    }

    private var inner: LinearLayout? = null

    @Composable
    private fun Glass() {
        if (img == null) {
            img = remember {
                runCatching {
                    val full = BitmapFactory.decodeResource(resources, R.drawable.bg_weilong)
                    val small = Bitmap.createScaledBitmap(
                        full,
                        maxOf(4, full.width / 18),
                        maxOf(4, full.height / 18),
                        true
                    )
                    full.recycle()
                    small.asImageBitmap()
                }.getOrNull()
            }
        }
        val image = img
        val backdrop = rememberCanvasBackdrop {
            val b = image ?: return@rememberCanvasBackdrop
            drawImage(
                b,
                dstSize = IntSize(size.width.toInt(), size.height.toInt())
            )
        }
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(radiusDp.dp) },
                    effects = {
                        blur(6f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    onDrawSurface = {
                        drawRect(
                            if (dark) androidx.compose.ui.graphics.Color(0xFF101915).copy(0.86f)
                            else androidx.compose.ui.graphics.Color.White.copy(0.66f)
                        )
                    }
                )
        )
    }
}
