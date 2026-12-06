package com.afige.island.catalog

import android.view.Choreographer
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

suspend fun awaitFrame() = suspendCoroutine<Unit> { cont ->
    Choreographer.getInstance().postFrameCallback { cont.resume(Unit) }
}
