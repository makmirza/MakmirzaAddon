package com.makmirza.addon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import com.makmirza.addon.engines.MoonPhaseMath
import com.makmirza.addon.renderers.Moon3DRenderer

@Composable
fun Moon3DGlobe(modifier: Modifier = Modifier) {
    val phase = remember { MoonPhaseMath.phaseFraction() }
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.42f
        Moon3DRenderer.drawMoon(drawContext.canvas.nativeCanvas, cx, cy, r, phase)
    }
}
