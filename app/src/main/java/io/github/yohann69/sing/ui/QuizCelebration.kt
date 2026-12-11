package io.github.yohann69.sing.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.*

/** Warm stage colours plus greens and violet, so a win looks like a party. Never pink or blue. */
val festive = listOf(0xFFFFC145, 0xFFFF7A2E, 0xFF9BE564, 0xFFB28DFF, 0xFFFFE45C, 0xFF4FD08A, 0xFFF2A541, 0xFFE8FF6B).map { Color(it) }

/** Seconds since `startMs` on the Mac's clock, ticking every frame. */
@Composable
fun frameAge(startMs: Double): Double {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMs) { while (true) withFrameMillis { now = System.currentTimeMillis() } }
    return ((now + io.github.yohann69.sing.protocol.Clock.offsetMs - startMs) / 1000.0).coerceAtLeast(0.0)
}

/**
 * A full-screen, colourful 3D light show behind a win: drifting colour glows, a spinning floor of rays seen in
 * perspective, tilted rings of light and sparks rising in depth. Same idea as QuizCelebration.swift on the TV.
 */
@Composable
fun QuizCelebration(t: Double, colors: List<Color>, modifier: Modifier = Modifier, intensity: Float = 1f) {
    val all = (colors + festive).ifEmpty { festive }
    val a = (ScoreShow.easeOut(t / 0.8) * intensity).toFloat()
    val density = LocalDensity.current.density
    Box(modifier.fillMaxSize()) {
        // Glows
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 6) {
                val r = size.maxDimension * 0.42f
                val c = Offset((size.width * (0.5 + 0.36 * cos(t * 0.31 + i * 1.1))).toFloat(), (size.height * (0.5 + 0.3 * sin(t * 0.23 + i * 2.3))).toFloat())
                drawCircle(Brush.radialGradient(listOf(all[i % all.size].copy(alpha = 0.55f * a), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
            }
        }
        // Ray floor, tilted away from the viewer.
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            rotationX = 62f; cameraDistance = 9f * density; translationY = size.height * 0.22f; alpha = 0.5f * a
        }) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.maxDimension * 1.2f
            val n = 18
            rotate((t * 14).toFloat(), c) {
                for (i in 0 until n) {
                    val a0 = 2 * PI * i / n
                    val a1 = a0 + PI / n
                    val p = Path().apply {
                        moveTo(c.x, c.y)
                        lineTo(c.x + (r * cos(a0)).toFloat(), c.y + (r * sin(a0)).toFloat())
                        lineTo(c.x + (r * cos(a1)).toFloat(), c.y + (r * sin(a1)).toFloat())
                        close()
                    }
                    drawPath(p, Brush.radialGradient(listOf(all[i % all.size].copy(alpha = 0.85f), Color.Transparent), c, r), blendMode = BlendMode.Plus)
                }
            }
        }
        // Rings, each on its own tilt.
        for (i in 0 until 4) {
            val pop = ScoreShow.pop(t, 0.15 + i * 0.18).toFloat().coerceAtLeast(0.01f)
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                rotationX = (68 + sin(t * 0.7 + i) * 8).toFloat()
                rotationY = if (i % 2 == 1) 14f else 0f
                rotationZ = (t * (30 + i * 12) * if (i % 2 == 0) 1 else -1).toFloat()
                cameraDistance = 10f * density
                scaleX = pop; scaleY = pop
                alpha = (0.85f - i * 0.12f) * a
            }) {
                val d = size.minDimension * (0.55f + i * 0.2f)
                val sweep = Brush.sweepGradient(all.take(6) + all.first(), Offset(size.width / 2, size.height / 2))
                drawCircle(sweep, d / 2, Offset(size.width / 2, size.height / 2), style = Stroke(width = (14 - i * 2) * density), blendMode = BlendMode.Plus)
                drawCircle(all[i % all.size].copy(alpha = 0.25f), d / 2, Offset(size.width / 2, size.height / 2), style = Stroke(width = (34 - i * 4) * density), blendMode = BlendMode.Plus)
            }
        }
        // Sparks rising in depth: farther ones smaller and slower.
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 80) {
                val seed = i * 12.9898
                val rx = (sin(seed) * 43758.5453).let { it - floor(it) } - 0.5
                val rz = (sin(seed * 1.7) * 24634.6345).let { it - floor(it) }
                val depth = 0.35 + rz * 0.65
                val speed = 90 * depth * density
                val span = size.height + 80
                val y = size.height + 40 - ((t * speed + (rx + 0.5) * span * 1.3) % span)
                val x = size.width * (0.5 + rx * 1.1) + sin(t * 1.3 + seed) * 30 * density * depth
                val r = ((3 + 9 * depth) * density * 0.8).toFloat()
                val tw = (0.55 + 0.45 * sin(t * 6 + seed)).toFloat()
                drawCircle(all[i % all.size].copy(alpha = (tw * depth * a).toFloat().coerceIn(0f, 1f)), r, Offset(x.toFloat(), y.toFloat()), blendMode = BlendMode.Plus)
            }
        }
    }
}

/** A headline that flips in towards the viewer in 3D, then floats gently. */
fun Modifier.flipIn(t: Double, at: Double = 0.1): Modifier = graphicsLayer {
    val p = ScoreShow.pop(t, at).toFloat()
    rotationX = (1 - p) * 75f + sin(t * 1.4).toFloat() * 4f
    rotationY = sin(t * 0.9).toFloat() * 3f
    cameraDistance = 8f * density
    scaleX = 0.6f + 0.4f * p; scaleY = scaleX
    translationY = sin(t * 1.1).toFloat() * 6f * density
    alpha = (p * 1.5f).coerceIn(0f, 1f)
}

/** The night-stage gradient behind the full-screen shows. */
fun Modifier.celebrationBackdrop(win: Boolean): Modifier = background(
    Brush.radialGradient(
        if (win) listOf(Color(0xFF4A1F52), Color(0xFF1A0B1E), Color(0xFF0B050C)) else listOf(Color(0xFF2A1A22), Color(0xFF120914), Color(0xFF070407)),
    ),
)
