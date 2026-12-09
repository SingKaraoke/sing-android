package io.github.yohann69.sing.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.Clock
import io.github.yohann69.sing.protocol.PerformanceResult
import io.github.yohann69.sing.protocol.PlaybackState
import io.github.yohann69.sing.protocol.SingerScore
import io.github.yohann69.sing.tr
import kotlin.math.*

/** The end-of-song show, in step with the TV. Same timings and random numbers as ScoreShow.swift (see protocol/score-show.md in sing-apple). */
object ScoreShow {
    const val PUSH1 = 0.726
    const val PUSH2 = 1.089
    const val BURST = 1.452
    const val COUNT_START = 1.55
    const val COUNT_END = 3.6
    const val STAMP = 3.75
    const val TEXT = 4.1
    const val DETAILS = 4.5
    const val BADGES = 5.4
    const val BOARD = 5.8

    enum class Tier { Gentle, Bright, Fireworks, Legend }

    fun tier(grade: String?) = when (grade) {
        "S" -> Tier.Legend
        "A" -> Tier.Fireworks
        "B", null -> Tier.Bright
        else -> Tier.Gentle
    }

    val gold = Color(0xFFFFC145)

    fun appear(t: Double, at: Double, over: Double = 0.7) = ((t - at) / over).coerceIn(0.0, 1.0)
    fun easeOut(x: Double) = 1 - (1 - x.coerceIn(0.0, 1.0)).pow(3)
    fun pop(t: Double, at: Double): Double { val x = t - at; return if (x <= 0) 0.0 else 1 - exp(-6 * x) * cos(11 * x) }
    fun countUp(total: Int, t: Double) = (total * easeOut((t - COUNT_START) / (COUNT_END - COUNT_START))).roundToInt()
    fun shake(t: Double, s: Float): Offset {
        fun kick(at: Double, amp: Double): Double { val x = t - at; return if (x > 0) amp * exp(-9 * x) else 0.0 }
        val a = kick(BURST, 14.0) + kick(STAMP, 9.0)
        return Offset((sin(t * 63) * a * s).toFloat(), (cos(t * 51) * a * s).toFloat())
    }

    fun palette(r: PerformanceResult): List<Color> =
        (r.singers.map { it.colorHex } + r.details.orEmpty().mapNotNull { it.colorHex }).distinct().map { hexColor(it) } + listOf(Ember.accent, Ember.accentSoft, Color.White)
}

/** FNV-1a of the entry id, then a 32-bit integer hash: the same numbers as on the Mac and iPad. */
class ShowRandom(key: String) {
    private val seed: Int = key.encodeToByteArray().fold(0x811C9DC5.toInt()) { h, b -> (h xor (b.toInt() and 0xFF)) * 16777619 }

    operator fun invoke(i: Int, k: Int): Double {
        var x = seed + i * 0x9E3779B9.toInt() + k * 0x85EBCA6B.toInt()
        x = x xor (x ushr 16)
        x *= 0x7FEB352D
        x = x xor (x ushr 15)
        x *= 0x846CA68B.toInt()
        x = x xor (x ushr 16)
        return (x.toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}

/** Seconds since the song ended on the Mac's clock, ticking every frame. */
@Composable
fun showTime(endedAtMs: Double): Double {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endedAtMs) { while (true) withFrameMillis { now = System.currentTimeMillis() } }
    return (now + Clock.offsetMs - endedAtMs) / 1000.0
}

@Composable
fun ScoreShowEffects(t: Double, key: String, tier: ScoreShow.Tier, colors: List<Color>, confetti: Boolean, focus: Offset, modifier: Modifier = Modifier) {
    val icons = listOf(Icons.Rounded.Star, Icons.Rounded.MusicNote, Icons.Rounded.AutoAwesome, Icons.Rounded.Mic, Icons.Rounded.Favorite, Icons.Rounded.LibraryMusic)
        .map { rememberVectorPainter(it) }
    val crown = rememberVectorPainter(Icons.Rounded.WorkspacePremium)
    val trophy = rememberVectorPainter(Icons.Rounded.EmojiEvents)
    val rnd = remember(key) { ShowRandom(key) }
    val s = LocalDensity.current.density * 0.7f
    Canvas(modifier.fillMaxSize()) {
        val p = ShowPainter(this, t, rnd, tier, colors.ifEmpty { listOf(Color.White) }, confetti, s, Offset(size.width * focus.x, size.height * focus.y))
        var symbols = icons
        if (tier == ScoreShow.Tier.Legend) symbols = symbols + crown
        if (tier >= ScoreShow.Tier.Fireworks) symbols = symbols + trophy
        p.paint(symbols, setOf(crown, trophy))
    }
}

private class ShowPainter(
    val d: DrawScope, val t: Double, val rnd: ShowRandom, val tier: ScoreShow.Tier, val colors: List<Color>,
    val confetti: Boolean, val s: Float, val c: Offset,
) {
    val w = d.size.width.toDouble()
    val h = d.size.height.toDouble()
    val diag = hypot(w, h)
    fun color(i: Int) = colors[abs(i) % colors.size]
    fun pt(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())
    private fun kick(at: Double): Double { val x = t - at; return if (x > 0) exp(-x * 7) else 0.0 }

    fun paint(symbols: List<Painter>, golden: Set<Painter>) {
        vignette()
        beams()
        if (t < ScoreShow.BURST + 0.2) { converge(); core() }
        rays()
        shockwaves(ScoreShow.BURST, 3, Color.White)
        sparks(ScoreShow.BURST, 150, 1, 1500.0)
        if (t >= ScoreShow.STAMP) {
            shockwaves(ScoreShow.STAMP, 2, if (tier == ScoreShow.Tier.Legend) ScoreShow.gold else color(0))
            sparks(ScoreShow.STAMP, if (tier >= ScoreShow.Tier.Fireworks) 90 else 50, 2, 1000.0)
        }
        if (tier >= ScoreShow.Tier.Fireworks) fireworks()
        if (tier == ScoreShow.Tier.Legend) goldRain()
        if (tier == ScoreShow.Tier.Gentle) bubbles()
        objects(symbols, golden)
        if (confetti && tier != ScoreShow.Tier.Gentle) confettiFall()
        flash()
    }

    private fun vignette() {
        val dim = min(1.0, t / 1.2) * (if (t < ScoreShow.BURST) 0.62 else 0.62 - 0.22 * min(1.0, (t - ScoreShow.BURST) / 2))
        if (dim <= 0) return
        d.drawRect(Brush.radialGradient(listOf(Color.Black.copy(alpha = (dim * 0.35).toFloat()), Color.Black.copy(alpha = dim.toFloat())), c, (diag * 0.6).toFloat()))
    }

    private fun beams() {
        if (t <= 0 || t >= ScoreShow.BURST + 0.6) return
        val fadeIn = min(1.0, t / 0.5)
        val fadeOut = if (t > ScoreShow.BURST) max(0.0, 1 - (t - ScoreShow.BURST) / 0.6) else 1.0
        val pulse = 1 + 0.9 * kick(ScoreShow.PUSH1) + 1.3 * kick(ScoreShow.PUSH2)
        val origins = listOf(Offset(0f, 0f), Offset(w.toFloat(), 0f), Offset(0f, h.toFloat()), Offset(w.toFloat(), h.toFloat()))
        origins.forEachIndexed { i, o ->
            val sweep = (1 - ScoreShow.easeOut(t / ScoreShow.BURST)) * (if (i % 2 == 0) 1 else -1) * 0.5
            val toward = atan2((c.y - o.y).toDouble(), (c.x - o.x).toDouble()) + sweep
            val width = 0.09 + 0.02 * sin(t * 3 + i)
            val path = Path().apply {
                moveTo(o.x, o.y)
                lineTo((o.x + cos(toward - width) * diag).toFloat(), (o.y + sin(toward - width) * diag).toFloat())
                lineTo((o.x + cos(toward + width) * diag).toFloat(), (o.y + sin(toward + width) * diag).toFloat())
                close()
            }
            val a = (0.16 * fadeIn * fadeOut * pulse).toFloat().coerceAtMost(1f)
            d.drawPath(path, Brush.radialGradient(listOf(color(i).copy(alpha = a), color(i).copy(alpha = a * 0.4f), Color.Transparent), o, (diag * 0.9).toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun converge() {
        for (i in 0 until 110) {
            val delay = rnd(i, 1) * 0.6
            if (t <= delay) continue
            val p = ((t - delay) / (ScoreShow.BURST - delay)).coerceIn(0.0, 1.0).pow(2.2)
            if (p >= 1) continue
            val r0 = diag * (0.35 + 0.3 * rnd(i, 2))
            val a = rnd(i, 3) * PI * 2 + p * (2.4 + rnd(i, 4))
            val r = r0 * (1 - p)
            val at = pt(c.x + cos(a) * r, c.y + sin(a) * r * 0.8)
            val rad = ((2 + 3 * rnd(i, 5)) * s * (0.6 + p)).toFloat()
            d.drawCircle(Brush.radialGradient(listOf(color(i).copy(alpha = (0.5 * p + 0.2).toFloat()), Color.Transparent), at, rad * 3), rad * 3, at, blendMode = BlendMode.Plus)
            d.drawCircle(Color.White.copy(alpha = 0.9f), rad, at, blendMode = BlendMode.Plus)
        }
    }

    private fun core() {
        val g = ScoreShow.easeOut(t / ScoreShow.BURST)
        val r = ((30 + 140 * g + 40 * kick(ScoreShow.PUSH1) + 60 * kick(ScoreShow.PUSH2)) * s).toFloat()
        val a = (if (t < ScoreShow.BURST) 0.25 + 0.5 * g else max(0.0, 0.75 - (t - ScoreShow.BURST) * 4)).toFloat()
        if (r <= 0f) return
        d.drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), color(0).copy(alpha = a * 0.6f), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
    }

    private fun rays() {
        if (t <= ScoreShow.BURST) return
        val count = listOf(0, 8, 12, 16)[tier.ordinal]
        if (count == 0) return
        val a = (min(1.0, (t - ScoreShow.BURST) / 1.2) * (if (tier == ScoreShow.Tier.Legend) 0.2 else 0.12)).toFloat()
        val len = diag * 0.75
        for (i in 0 until count) {
            val ang = i.toDouble() / count * PI * 2 + t * 0.12
            val wd = PI / count * 0.45
            val path = Path().apply {
                moveTo(c.x, c.y)
                lineTo((c.x + cos(ang - wd) * len).toFloat(), (c.y + sin(ang - wd) * len).toFloat())
                lineTo((c.x + cos(ang + wd) * len).toFloat(), (c.y + sin(ang + wd) * len).toFloat())
                close()
            }
            val col = if (tier == ScoreShow.Tier.Legend) ScoreShow.gold else color(i)
            d.drawPath(path, Brush.radialGradient(listOf(col.copy(alpha = a), Color.Transparent), c, len.toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun shockwaves(start: Double, count: Int, col: Color) {
        for (k in 0 until count) {
            val x = t - start - k * 0.13
            if (x <= 0 || x >= 1.4) continue
            val r = (ScoreShow.easeOut(x / 1.4) * diag * 0.55).toFloat()
            val a = ((1 - x / 1.4) * 0.8).toFloat()
            d.drawCircle(col.copy(alpha = a), r, c, style = Stroke(((14 - k * 4) * s * (1 - x / 1.4) + 1).toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun sparks(start: Double, count: Int, id: Int, speed: Double) {
        val x = t - start
        if (x <= 0 || x >= 2.8) return
        for (i in 0 until count) {
            val life = 1.4 + 1.3 * rnd(i, id * 10 + 1)
            if (x >= life) continue
            val ang = rnd(i, id * 10 + 2) * PI * 2
            val v = speed * (0.35 + 0.65 * rnd(i, id * 10 + 3)) * s
            val drag = 1.8
            val dist = v * (1 - exp(-drag * x)) / drag
            val fall = 260.0 * s * x * x
            val head = pt(c.x + cos(ang) * dist, c.y + sin(ang) * dist + fall)
            val vNow = v * exp(-drag * x)
            val tail = pt(head.x - cos(ang) * vNow * 0.045, head.y - sin(ang) * vNow * 0.045 - 2 * 260.0 * s * x * 0.045)
            val fade = (1 - x / life).toFloat()
            val col = if (tier == ScoreShow.Tier.Legend && i % 3 == 0) ScoreShow.gold else color(i)
            d.drawLine(Brush.linearGradient(listOf(Color.Transparent, col.copy(alpha = fade), Color.White.copy(alpha = fade)), tail, head), tail, head,
                ((2 + 2.5 * rnd(i, id * 10 + 4)) * s).toFloat(), StrokeCap.Round, blendMode = BlendMode.Plus)
        }
    }

    private fun fireworks() {
        val interval = if (tier == ScoreShow.Tier.Legend) 0.55 else 0.95
        val since = t - ScoreShow.STAMP
        if (since <= 0) return
        val newest = (since / interval).toInt()
        for (n in max(0, newest - 4)..newest) {
            val x = t - (ScoreShow.STAMP + n * interval)
            if (x <= 0) continue
            val base = n * 7 + 100
            val target = pt(w * (0.12 + 0.76 * rnd(base, 1)), h * (0.12 + 0.33 * rnd(base, 2)))
            val rise = 0.6
            val col = if (tier == ScoreShow.Tier.Legend && n % 2 == 0) ScoreShow.gold else color(n)
            if (x < rise) {
                val p = ScoreShow.easeOut(x / rise)
                val at = pt(target.x.toDouble(), h + 20 - (h + 20 - target.y) * p)
                d.drawCircle(Color.White, 4 * s, at, blendMode = BlendMode.Plus)
                val end = Offset(at.x, at.y + 70 * s)
                d.drawLine(Brush.linearGradient(listOf(col.copy(alpha = 0.9f), Color.Transparent), at, end), at, end, 3 * s, blendMode = BlendMode.Plus)
                continue
            }
            val e = x - rise
            if (e >= 2) continue
            val fade = 1 - e / 2
            if (e < 0.25) {
                val r = (120 * s * (1 - e / 0.25)).toFloat()
                if (r > 0) d.drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), col.copy(alpha = 0.3f), Color.Transparent), target, r), r, target, blendMode = BlendMode.Plus)
            }
            for (i in 0 until 64) {
                val ang = i / 64.0 * PI * 2 + rnd(base, 3)
                val v = (260 + 60 * rnd(base + i, 4)) * s
                val dist = v * (1 - exp(-2.2 * e)) / 2.2
                val at = pt(target.x + cos(ang) * dist, target.y + sin(ang) * dist + 70.0 * s * e * e)
                val twinkle = 0.6 + 0.4 * sin(e * 30 + i)
                d.drawCircle((if (i % 5 == 0) Color.White else col).copy(alpha = (fade * twinkle).toFloat().coerceIn(0f, 1f)), 2.6f * s, at, blendMode = BlendMode.Plus)
            }
        }
    }

    private fun goldRain() {
        if (t <= ScoreShow.STAMP) return
        val x = t - ScoreShow.STAMP
        for (i in 0 until 70) {
            val e = x - rnd(i, 61) * 2
            if (e <= 0) continue
            val speed = (120 + 120 * rnd(i, 62)) * s
            val y = (e * speed) % (h + 40) - 20
            val px = w * rnd(i, 63) + sin(e * 1.5 + i) * 14 * s
            val tw = 0.5 + 0.5 * sin(e * 9 + i * 2)
            d.drawCircle(ScoreShow.gold.copy(alpha = (0.4 + 0.6 * tw).toFloat()), ((1.5 + 1.5 * rnd(i, 64)) * s).toFloat(), pt(px, y), blendMode = BlendMode.Plus)
        }
    }

    private fun bubbles() {
        if (t <= ScoreShow.BURST) return
        val x = t - ScoreShow.BURST
        for (i in 0 until 40) {
            val e = x - rnd(i, 71) * 3
            if (e <= 0) continue
            val speed = (50 + 70 * rnd(i, 72)) * s
            val y = h + 40 - (e * speed) % (h + 80)
            val px = w * rnd(i, 73) + sin(e * 1.2 + i) * 24 * s
            val r = ((8 + 22 * rnd(i, 74)) * s).toFloat()
            val at = pt(px, y)
            d.drawCircle(color(i).copy(alpha = 0.45f), r, at, style = Stroke(1.5f * s), blendMode = BlendMode.Plus)
            d.drawCircle(Color.White.copy(alpha = 0.35f), r * 0.45f, Offset(at.x - r * 0.3f, at.y - r * 0.3f), blendMode = BlendMode.Plus)
        }
    }

    private fun objects(symbols: List<Painter>, golden: Set<Painter>) {
        if (t <= ScoreShow.BURST) return
        val count = listOf(14, 22, 26, 30)[tier.ordinal]
        val x = t - ScoreShow.BURST
        for (i in 0 until count) {
            val depth = 0.45 + 0.55 * rnd(i, 21)
            val ang = rnd(i, 22) * PI * 2
            val throwDist = (180 + 320 * rnd(i, 23)) * s * depth
            val out = ScoreShow.easeOut(x / 1.1)
            val rise = max(0.0, x - 0.6) * (26 + 40 * rnd(i, 24)) * s * depth
            val span = h + 160 * s
            var y = (c.y + sin(ang) * throwDist * out * 0.75 - rise + 80 * s) % span
            if (y < 0) y += span
            val at = pt(c.x + cos(ang) * throwDist * out + sin(x * (0.8 + rnd(i, 25)) + i) * 18 * s, y - 80 * s)
            val grow = ScoreShow.pop(t, ScoreShow.BURST + rnd(i, 26) * 0.25)
            val side = ((34 + 46 * rnd(i, 27)) * s * depth * grow).toFloat()
            if (side <= 1f) continue
            val painter = symbols[i % symbols.size]
            val col = if ((tier == ScoreShow.Tier.Legend && i % 3 == 0) || painter in golden) ScoreShow.gold else color(i)
            val rot = Math.toDegrees(sin(x * (0.6 + rnd(i, 28)) + i) * 0.5).toFloat()
            d.withTransform({ translate(at.x - side / 2, at.y - side / 2); rotate(rot, Offset(side / 2, side / 2)) }) {
                with(painter) { draw(Size(side, side), alpha = (0.35 + 0.55 * depth).toFloat(), colorFilter = ColorFilter.tint(col)) }
            }
        }
    }

    private fun confettiFall() {
        if (t <= ScoreShow.BURST) return
        val x = t - ScoreShow.BURST
        val count = if (tier == ScoreShow.Tier.Bright) 70 else 100
        for (i in 0 until count) {
            val e = x - rnd(i, 31) * 2.5
            if (e <= 0) continue
            val speed = (140 + 170 * rnd(i, 32)) * s
            val y = (e * speed) % (h + 60) - 30
            val px = w * rnd(i, 33) + sin(e * 2 + i) * 22 * s
            val col = if (tier == ScoreShow.Tier.Legend && i % 4 == 0) ScoreShow.gold else color(i)
            val flip = cos(e * (3 + 4 * rnd(i, 35))).toFloat()
            d.withTransform({
                translate(px.toFloat(), y.toFloat())
                rotate(Math.toDegrees(e * (2 + 3 * rnd(i, 34))).toFloat(), Offset.Zero)
                scale(if (abs(flip) < 0.01f) 0.01f else flip, 1f, Offset.Zero)
            }) {
                drawRoundRect(col.copy(alpha = 0.9f), Offset(-6 * s, -11 * s), Size(12 * s, 22 * s), androidx.compose.ui.geometry.CornerRadius(3 * s))
            }
        }
    }

    private fun flash() {
        val x = t - ScoreShow.BURST
        if (x <= 0 || x >= 0.6) return
        d.drawRect(Color.White.copy(alpha = (0.75 * exp(-x * 8)).toFloat()))
    }
}

/** The score in a ring that fills as it counts up, with the grade stamped in at the end. */
@Composable
fun ScoreMedallion(t: Double, total: Int?, grade: String?, color: Color, diameter: androidx.compose.ui.unit.Dp, label: String? = null) {
    val dPx = diameter.value
    val land = ScoreShow.pop(t, ScoreShow.BURST).toFloat()
    val legend = grade == "S"
    Box(
        Modifier.size(diameter).graphicsLayer { scaleX = 0.2f + 0.8f * land; scaleY = 0.2f + 0.8f * land; alpha = min(1f, land * 3) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.45f), Color.Transparent), center, r), r)
            if (total != null) {
                val stroke = r * 0.052f
                drawCircle(Color.White.copy(alpha = 0.14f), r - stroke, style = Stroke(r * 0.028f))
                val shown = ScoreShow.countUp(total, t)
                drawArc(
                    Brush.sweepGradient(listOf(color, Color.White, if (legend) ScoreShow.gold else color)), -90f, 360f * shown / 100f, false,
                    Offset(stroke, stroke), Size(size.width - stroke * 2, size.height - stroke * 2), style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        if (total != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                label?.let { Text(it.uppercase(), fontSize = (dPx * 0.06f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.alpha(0.75f)) }
                Text("${ScoreShow.countUp(total, t)}", fontSize = (dPx * 0.36f).sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif, lineHeight = (dPx * 0.4f).sp)
            }
            if (grade != null) {
                val stamp = ScoreShow.pop(t, ScoreShow.STAMP).toFloat()
                val sc = if (t < ScoreShow.STAMP) 3f else 3f - 2f * stamp
                Box(
                    Modifier.align(Alignment.Center).offset(x = diameter * 0.36f, y = diameter * 0.33f).size(diameter * 0.26f)
                        .graphicsLayer { scaleX = sc; scaleY = sc; rotationZ = -12f; alpha = ScoreShow.appear(t, ScoreShow.STAMP, 0.12).toFloat() }
                        .clip(CircleShape).background(if (legend) ScoreShow.gold else color),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(grade, fontSize = (dPx * 0.13f).sp, fontWeight = FontWeight.Black, color = if (legend) Color.Black else Color.White)
                }
                if (legend) Icon(Icons.Rounded.WorkspacePremium, null, Modifier.align(Alignment.Center).offset(x = diameter * 0.36f, y = diameter * 0.12f).size(diameter * 0.1f)
                    .alpha(ScoreShow.appear(t, ScoreShow.STAMP + 0.2, 0.3).toFloat()), tint = ScoreShow.gold)
            }
        } else {
            Text(tr("Bravo!"), fontSize = (dPx * 0.22f).sp, fontWeight = FontWeight.Black)
        }
    }
}

/** This tablet's own score when it sang through its own mic, or as one of the singers. */
fun myScore(r: PerformanceResult, padID: String?, singerID: Long?): SingerScore? =
    r.details?.firstOrNull { it.padID != null && it.padID == padID } ?: r.details?.firstOrNull { it.singerID != null && it.singerID == singerID }

/** Full-screen show over the whole app while the results are up, until closed. */
@Composable
fun ScoreShowOverlay(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val saved by vm.saved.collectAsState()
    val me by vm.singerId.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    val r = state.result?.takeIf {
        state.settings.tv.immersiveReveal && state.nowPlaying.state == PlaybackState.finished && it.entryID != dismissed && it.endedAt > 0 &&
            System.currentTimeMillis() + Clock.offsetMs - it.endedAt < 90_000
    }
    AnimatedVisibility(r != null, enter = fadeIn(), exit = fadeOut()) {
        val res = r ?: return@AnimatedVisibility
        ScoreShowScreen(vm, res, myScore(res, saved?.padID, me)) { dismissed = res.entryID }
    }
}

@Composable
private fun ScoreShowScreen(vm: PadViewModel, r: PerformanceResult, mine: SingerScore?, close: () -> Unit) {
    val state by vm.state.collectAsState()
    val t = showTime(r.endedAt)
    val grade = mine?.grade ?: r.grade
    val colors = remember(r.entryID, r.details) { ScoreShow.palette(r) }
    val tint = mine?.colorHex?.let { hexColor(it) } ?: r.singers.firstOrNull()?.let { hexColor(it.colorHex) } ?: Ember.accent
    val canClose = t >= ScoreShow.DETAILS
    Box(
        Modifier.fillMaxSize().background(Ember.background)
            .clickable(remember { MutableInteractionSource() }, null) { if (canClose) close() },
    ) {
        BlobBackdrop(colors)
        ScoreShowEffects(t, r.entryID, ScoreShow.tier(grade), colors, state.settings.tv.showConfetti, Offset(0.28f, 0.5f))
        val shake = ScoreShow.shake(t, LocalDensity.current.density * 0.6f)
        Row(
            Modifier.fillMaxSize().offset { IntOffset(shake.x.roundToInt(), shake.y.roundToInt()) }.padding(horizontal = 40.dp, vertical = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.rise(ScoreShow.appear(t, 0.2)), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(r.songTitle, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(mine?.name ?: r.singers.joinToString(" & ") { it.name }, fontWeight = FontWeight.SemiBold, color = Ember.text.copy(alpha = 0.75f))
                }
                ScoreMedallion(t, mine?.total ?: r.total, grade, tint, 300.dp, if (mine != null) tr("Your score") else null)
                Text(mine?.title ?: r.title, fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.rise(ScoreShow.appear(t, ScoreShow.TEXT)))
                Text(mine?.comment ?: r.comment, fontSize = 18.sp, color = Ember.text.copy(alpha = 0.85f), textAlign = TextAlign.Center, maxLines = 3,
                    modifier = Modifier.rise(ScoreShow.appear(t, ScoreShow.TEXT + 0.3)))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                (mine?.categories ?: r.categories).forEachIndexed { i, c ->
                    val a = ScoreShow.appear(t, ScoreShow.DETAILS + i * 0.15)
                    val fill = ScoreShow.easeOut(a).toFloat()
                    Column(Modifier.rise(a), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(c.name), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("${(c.value * fill).roundToInt()}", fontWeight = FontWeight.Black, fontSize = 22.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.14f))) {
                            Box(Modifier.fillMaxWidth(c.value / 100f * fill).fillMaxHeight().clip(RoundedCornerShape(5.dp))
                                .background(Brush.horizontalGradient(listOf(tint, Color.White))))
                        }
                        if (c.note.isNotBlank()) Text(tr(c.note), fontSize = 14.sp, color = Ember.text.copy(alpha = 0.7f))
                    }
                }
                val others = r.details.orEmpty().filter { it.id != mine?.id }
                if (mine != null && (others.isNotEmpty() || r.total != null)) {
                    Row(
                        Modifier.rise(ScoreShow.appear(t, ScoreShow.BADGES)).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (r.total != null && r.details.orEmpty().size > 1) Grade("${r.total}", tr("Together"), Ember.text)
                        others.forEach { o -> Grade(o.grade, o.name, o.colorHex?.let { hexColor(it) } ?: Ember.text) }
                    }
                }
                if (r.badges.isNotEmpty() || r.applause != null) {
                    Row(Modifier.rise(ScoreShow.appear(t, ScoreShow.BOARD)), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        r.badges.forEach { b -> Chip(b, tint.copy(alpha = 0.35f)) }
                        r.applause?.let { Chip("👏 $it", Color.White.copy(alpha = 0.12f)) }
                    }
                }
            }
        }
        if (canClose) IconButton(close, Modifier.align(Alignment.TopEnd).padding(20.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
            Icon(Icons.Rounded.Close, tr("Close"))
        }
    }
}

@Composable
private fun Grade(value: String, name: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 30.sp, fontWeight = FontWeight.Black, color = color)
        Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color.copy(alpha = 0.85f))
    }
}

@Composable
private fun Chip(text: String, bg: Color) {
    Text(text, Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 14.dp, vertical = 7.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

/** Soft colour blobs drifting behind the show. */
@Composable
private fun BlobBackdrop(colors: List<Color>) {
    val t = showTime(0.0)
    Canvas(Modifier.fillMaxSize()) {
        colors.take(4).forEachIndexed { i, c ->
            val a = t / 30 * PI * 2 + i * 1.7
            val at = Offset((size.width * (0.5 + 0.35 * cos(a + i))).toFloat(), (size.height * (0.5 + 0.35 * sin(a * 0.8 + i * 2))).toFloat())
            val r = size.maxDimension * 0.5f
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent), at, r), r, at)
        }
        drawRect(Color.Black.copy(alpha = 0.35f))
    }
}

private fun Modifier.rise(a: Double): Modifier = graphicsLayer {
    alpha = a.toFloat()
    translationY = (1 - a.toFloat()) * 24.dp.toPx()
}
