package io.github.yohann69.sing.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.*

/** Warm stage colours plus greens and violet, so a win looks like a party. Never pink or blue. */
val festive = listOf(Show.butter, Show.tangerine, Show.mint, Show.lilac, Show.cream)

/** Seconds since `startMs` on the Mac's clock. Read it while drawing: it changes every frame. */
@Composable
fun rememberAge(startMs: Double): State<Double> {
    fun age() = ((System.currentTimeMillis() + io.github.yohann69.sing.protocol.Clock.offsetMs - startMs) / 1000.0).coerceAtLeast(0.0)
    val t = remember(startMs) { mutableDoubleStateOf(age()) }
    LaunchedEffect(t) { while (true) withFrameNanos { t.doubleValue = age() } }
    return t
}

/** A win's set: a floor of flat rays turning in perspective and hoops tumbling in depth, in the show's colours. */
@Composable
fun QuizCelebration(t: () -> Double, colors: List<Color>, modifier: Modifier = Modifier) {
    val all = (colors + festive).distinct()
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            rotationX = 58f; cameraDistance = 9f * density; translationY = size.height * 0.2f; alpha = ScoreShow.easeOut(t() / 0.5).toFloat()
        }) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.maxDimension * 1.3f
            val n = all.size * 3
            for (i in 0 until n) drawArc(lerp(Show.night, all[i % all.size], 0.82f), (t() * 12 + 360.0 * i / n).toFloat(), 360f / n + 0.3f, true, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r))
        }
        for (i in 0 until 3) Canvas(Modifier.fillMaxSize().graphicsLayer {
            val now = t()
            rotationX = (66 + sin(now * 0.7 + i) * 10).toFloat(); rotationY = if (i % 2 == 1) 16f else -8f
            cameraDistance = 10f * density
            val pop = ScoreShow.pop(now, 0.1 + i * 0.14).toFloat().coerceAtLeast(0.01f)
            scaleX = pop; scaleY = pop
        }) { drawCircle(if (i == 1) Show.ink else Show.cream, size.minDimension * (0.36f + i * 0.13f), center, style = Stroke(width = (26 - i * 4) * density)) }
    }
}

/** A block that flips in towards the viewer in 3D and lands. */
fun Modifier.flipIn(t: State<Double>, at: Double = 0.05): Modifier = graphicsLayer {
    val p = ScoreShow.pop(t.value, at).toFloat()
    rotationX = (1 - p) * 75f
    rotationZ = (1 - p) * -8f
    cameraDistance = 8f * density
    scaleX = (0.5f + 0.5f * p).coerceAtLeast(0f); scaleY = scaleX
    alpha = (p * 1.5f).coerceIn(0f, 1f)
}
