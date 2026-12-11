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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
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
import io.github.yohann69.sing.protocol.QuizFormat
import io.github.yohann69.sing.protocol.QuizPhase
import io.github.yohann69.sing.protocol.QuizState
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
    val vivid = listOf(0xFFFFC145, 0xFFFF7A3D, 0xFF7BE07B, 0xFFB28DFF, 0xFFFFE45C, 0xFFC6F06B).map { Color(it) }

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
    val rnd = remember(key) { ShowRandom(key) }
    val s = LocalDensity.current.density * 0.7f
    Canvas(modifier.fillMaxSize()) {
        val base = colors.ifEmpty { listOf(Color.White) }
        ShowPainter(this, t, rnd, tier, base, base + ScoreShow.vivid, confetti, s.toDouble(), Offset(size.width * focus.x, size.height * focus.y)).paint()
    }
}

/** Same formulas as ShowPainter in ScoreShow.swift. */
private class ShowPainter(
    val d: DrawScope, val t: Double, val rnd: ShowRandom, val tier: ScoreShow.Tier, val colors: List<Color>, val hues: List<Color>,
    val confetti: Boolean, val s: Double, val c: Offset,
) {
    val w = d.size.width.toDouble()
    val h = d.size.height.toDouble()
    val diag = hypot(w, h)
    val focal = 1400 * s
    val cx = c.x.toDouble()
    val cy = c.y.toDouble()
    fun color(i: Int) = colors[abs(i) % colors.size]
    fun hue(i: Int) = hues[abs(i) % hues.size]
    fun pt(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())
    private fun kick(at: Double): Double { val x = t - at; return if (x > 0) exp(-x * 7) else 0.0 }
    private val settle get() = max(0.0, 1 - (t - (ScoreShow.STAMP + 1.5)) / 1.5)
    private fun a(v: Double) = v.toFloat().coerceIn(0f, 1f)

    private fun project(x: Double, y: Double, z: Double): Pair<Offset, Double> {
        val k = focal / max(focal * 0.25, focal + z)
        return pt(cx + x * k, cy + y * k) to k
    }

    private fun line(from: Offset, to: Offset, brush: Brush, width: Double) =
        d.drawLine(brush, from, to, width.toFloat(), StrokeCap.Round, blendMode = BlendMode.Plus)

    private fun dot(at: Offset, r: Double, color: Color) = d.drawCircle(color, r.toFloat(), at, blendMode = BlendMode.Plus)

    private fun glow(at: Offset, r: Double, colors: List<Color>) {
        if (r <= 0.5) return
        d.drawCircle(Brush.radialGradient(colors, at, r.toFloat()), r.toFloat(), at, blendMode = BlendMode.Plus)
    }

    fun paint() {
        vignette()
        nebula()
        halo()
        if (t < ScoreShow.BURST + 0.4) warp()
        beams()
        if (t < ScoreShow.BURST + 0.2) { converge(); core() }
        rays()
        orbits()
        shockwaves(ScoreShow.BURST, 3, Color.White)
        sparks(ScoreShow.BURST, if (tier == ScoreShow.Tier.Gentle) 160 else 260, 1, 1500.0)
        glitter()
        flare(ScoreShow.BURST, 1.0)
        if (t >= ScoreShow.STAMP) {
            flare(ScoreShow.STAMP, 0.55)
            shockwaves(ScoreShow.STAMP, 2, if (tier == ScoreShow.Tier.Legend) ScoreShow.gold else color(0))
            sparks(ScoreShow.STAMP, if (tier >= ScoreShow.Tier.Fireworks) 140 else 70, 2, 1000.0)
        }
        fireworks()
        if (tier == ScoreShow.Tier.Legend) goldRain()
        if (confetti && tier != ScoreShow.Tier.Gentle) confettiCannons()
        flash()
    }

    private fun nebula() {
        val al = min(1.0, t) * (0.16 + 0.14 * settle)
        if (al <= 0) return
        for (i in 0 until 6) {
            val ang = rnd(i, 101) * PI * 2 + t * (0.05 + 0.05 * rnd(i, 102)) * (if (i % 2 == 0) 1 else -1)
            val dist = diag * (0.12 + 0.22 * rnd(i, 103))
            val at = pt(cx + cos(ang) * dist * 1.3, cy + sin(ang) * dist * 0.7)
            val r = diag * (0.22 + 0.16 * rnd(i, 104))
            val col = hue(i + 1)
            glow(at, r, listOf(col.copy(alpha = a(al)), col.copy(alpha = a(al * 0.4)), Color.Transparent))
        }
    }

    private fun warp() {
        val fade = min(1.0, t / 0.4) * (if (t > ScoreShow.BURST) max(0.0, 1 - (t - ScoreShow.BURST) / 0.4) else 1.0)
        if (fade <= 0) return
        val depth = 3000 * s
        val speed = (900 + 2600 * ScoreShow.easeOut(t / ScoreShow.BURST)) * s
        for (i in 0 until 180) {
            val x0 = (rnd(i, 111) * 2 - 1) * w * 0.9
            val y0 = (rnd(i, 112) * 2 - 1) * h * 0.9
            fun at(time: Double): Pair<Offset, Double> {
                var z = (rnd(i, 113) * depth - time * speed) % depth
                if (z < 0) z += depth
                val k = focal / (focal * 0.4 + z)
                return pt(cx + x0 * k * 0.5, cy + y0 * k * 0.5) to k
            }
            val (head, k) = at(t)
            val (tail, k2) = at(t - 0.035)
            if (k2 >= k) continue
            val wd = (0.8 + 1.6 * rnd(i, 114)) * s * min(3.0, k)
            val al = fade * min(1.0, k * 0.6)
            val col = hue(i)
            line(tail, head, Brush.linearGradient(listOf(col.copy(alpha = 0f), col.copy(alpha = a(al)), Color.White.copy(alpha = a(al))), tail, head), wd)
        }
    }

    private fun orbits() {
        if (t <= ScoreShow.BURST || settle <= 0) return
        val grow = ScoreShow.easeOut((t - ScoreShow.BURST) / 0.9)
        val rings = when (tier) { ScoreShow.Tier.Legend -> 3; ScoreShow.Tier.Gentle -> 1; else -> 2 }
        for (ring in 0 until rings) {
            val radius = (300 + 70 * ring) * s * (0.4 + 0.6 * grow)
            val tilt = 1.15 + 0.25 * ring
            val yaw = ring * 1.1
            val spin = t * (0.9 - 0.25 * ring) * (if (ring % 2 == 0) 1 else -1)
            val n = 70
            for (j in 0 until n) {
                val ang = j.toDouble() / n * PI * 2 + spin
                val x = cos(ang) * radius
                val y0 = sin(ang) * radius
                val y = y0 * cos(tilt)
                val z = y0 * sin(tilt)
                val xr = x * cos(yaw) - y * sin(yaw)
                val yr = x * sin(yaw) + y * cos(yaw)
                val (at, k) = project(xr, yr, z)
                val front = 0.25 + 0.75 * (1 - (z / radius + 1) / 2)
                val r = (1.6 + 2.4 * front) * s * k
                val col = if (tier == ScoreShow.Tier.Legend && ring == 0) ScoreShow.gold else hue(ring * 3 + j / 12)
                val al = front * settle * min(1.0, grow * 1.5)
                glow(at, r * 3, listOf(col.copy(alpha = a(al * 0.5)), Color.Transparent))
                dot(at, r, Color.White.copy(alpha = a(al * 0.9)))
            }
        }
    }

    private fun vignette() {
        val target = if (t < ScoreShow.BURST) 0.66 else 0.66 - 0.2 * min(1.0, (t - ScoreShow.BURST) / 2.5)
        val dim = min(1.0, t / 1.2) * target
        if (dim <= 0) return
        d.drawRect(Brush.radialGradient(listOf(Color.Black.copy(alpha = a(dim * 0.3)), Color.Black.copy(alpha = a(dim))), c, (diag * 0.6).toFloat()))
    }

    private fun halo() {
        if (t <= ScoreShow.BURST) return
        val al = 0.22 * min(1.0, (t - ScoreShow.BURST) / 0.8)
        val col = if (tier == ScoreShow.Tier.Legend) ScoreShow.gold else color(0)
        glow(c, 420 * s, listOf(col.copy(alpha = a(al)), col.copy(alpha = a(al * 0.35)), Color.Transparent))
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
            listOf(0 to 0.11, 1 to 0.035).forEach { (layer, width) ->
                val path = Path().apply {
                    moveTo(o.x, o.y)
                    lineTo((o.x + cos(toward - width) * diag).toFloat(), (o.y + sin(toward - width) * diag).toFloat())
                    lineTo((o.x + cos(toward + width) * diag).toFloat(), (o.y + sin(toward + width) * diag).toFloat())
                    close()
                }
                val al = (if (layer == 0) 0.12 else 0.22) * fadeIn * fadeOut * pulse
                val col = if (layer == 0) hue(i) else Color.White
                d.drawPath(path, Brush.radialGradient(listOf(col.copy(alpha = a(al)), col.copy(alpha = a(al * 0.35)), Color.Transparent), o, (diag * 0.9).toFloat()), blendMode = BlendMode.Plus)
            }
            for (k in 0 until 14) {
                val along = ((rnd(i * 20 + k, 81) + t * 0.08) % 1.0) * diag * 0.7
                val off = (rnd(i * 20 + k, 82) - 0.5) * 0.16
                dot(pt(o.x + cos(toward + off) * along, o.y + sin(toward + off) * along), (1 + 1.6 * rnd(i * 20 + k, 83)) * s, Color.White.copy(alpha = a(0.5 * fadeIn * fadeOut)))
            }
        }
    }

    private fun converge() {
        for (i in 0 until 140) {
            val delay = rnd(i, 1) * 0.6
            if (t <= delay) continue
            fun at(time: Double): Pair<Offset, Double> {
                val p = ((time - delay) / (ScoreShow.BURST - delay)).coerceIn(0.0, 1.0).pow(2.2)
                val r = diag * (0.35 + 0.3 * rnd(i, 2)) * (1 - p)
                val an = rnd(i, 3) * PI * 2 + p * (2.4 + rnd(i, 4))
                return pt(cx + cos(an) * r, cy + sin(an) * r * 0.8) to p
            }
            val (head, p) = at(t)
            if (p >= 1) continue
            val tail = at(t - 0.08).first
            val wd = (1.2 + 2.2 * rnd(i, 5)) * s * (0.6 + p)
            line(tail, head, SolidColor(hue(i).copy(alpha = a(0.35 * (0.3 + p)))), wd * 4)
            line(tail, head, Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.95f)), tail, head), wd)
        }
    }

    private fun core() {
        val g = ScoreShow.easeOut(t / ScoreShow.BURST)
        val r = (30 + 160 * g + 40 * kick(ScoreShow.PUSH1) + 70 * kick(ScoreShow.PUSH2)) * s
        val al = if (t < ScoreShow.BURST) 0.25 + 0.55 * g else max(0.0, 0.8 - (t - ScoreShow.BURST) * 4)
        glow(c, r, listOf(Color.White.copy(alpha = a(al)), color(0).copy(alpha = a(al * 0.6)), Color.Transparent))
        val spin = t * 1.4
        for (k in 0 until 2) {
            val ang = spin + k * PI / 2
            val len = r * (1.6 + 0.6 * g)
            line(pt(cx - cos(ang) * len, cy - sin(ang) * len), pt(cx + cos(ang) * len, cy + sin(ang) * len), SolidColor(Color.White.copy(alpha = a(al * 0.5))), 2 * s)
        }
    }

    private fun flare(start: Double, strength: Double) {
        val x = t - start
        if (x <= 0 || x >= 1.2) return
        val al = strength * exp(-x * 3.2)
        val wd = diag * (0.35 + 0.5 * ScoreShow.easeOut(x / 0.3)) * strength
        val ht = 7 * s * (1 - x / 1.2) + 1
        d.drawOval(
            Brush.horizontalGradient(listOf(Color.Transparent, color(0).copy(alpha = a(al * 0.6)), Color.White.copy(alpha = a(al)), color(0).copy(alpha = a(al * 0.6)), Color.Transparent), (cx - wd).toFloat(), (cx + wd).toFloat()),
            pt(cx - wd, cy - ht / 2), Size((wd * 2).toFloat(), ht.toFloat()), blendMode = BlendMode.Plus,
        )
        star(c, 160 * s * strength * (1 + x), al, Color.White)
        for (k in 1..3) {
            val f = k * 0.45
            val at = pt(cx + (w / 2 - cx) * f * 2, cy + (h / 2 - cy) * f * 2 + k * 30 * s)
            val r = (24 + 30 * k) * s
            d.drawCircle(Brush.radialGradient(0.6f to hue(k).copy(alpha = a(al * 0.18)), 0.8f to hue(k).copy(alpha = a(al * 0.08)), 1f to Color.Transparent, center = at, radius = r.toFloat()),
                r.toFloat(), at, blendMode = BlendMode.Plus)
        }
    }

    private fun star(at: Offset, r: Double, al: Double, col: Color) {
        if (r <= 0.5 || al <= 0.01) return
        for (horizontal in listOf(true, false)) {
            val len = if (horizontal) r else r * 0.7
            val th = max(1.0, r * 0.035)
            val brush = Brush.radialGradient(listOf(col.copy(alpha = a(al)), Color.Transparent), at, len.toFloat())
            if (horizontal) d.drawOval(brush, pt(at.x - len, at.y - th), Size((len * 2).toFloat(), (th * 2).toFloat()), blendMode = BlendMode.Plus)
            else d.drawOval(brush, pt(at.x - th, at.y - len), Size((th * 2).toFloat(), (len * 2).toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun rays() {
        if (t <= ScoreShow.BURST || settle <= 0) return
        val count = listOf(0, 10, 14, 18)[tier.ordinal]
        if (count == 0) return
        val al = min(1.0, (t - ScoreShow.BURST) / 1.2) * settle * (if (tier == ScoreShow.Tier.Legend) 0.2 else 0.12)
        val len = diag * 0.75
        for (i in 0 until count) {
            val ang = i.toDouble() / count * PI * 2 + t * 0.12
            val wd = PI / count * (0.25 + 0.3 * rnd(i, 91))
            val path = Path().apply {
                moveTo(c.x, c.y)
                lineTo((cx + cos(ang - wd) * len).toFloat(), (cy + sin(ang - wd) * len).toFloat())
                lineTo((cx + cos(ang + wd) * len).toFloat(), (cy + sin(ang + wd) * len).toFloat())
                close()
            }
            val col = if (tier == ScoreShow.Tier.Legend) ScoreShow.gold else hue(i)
            d.drawPath(path, Brush.radialGradient(listOf(col.copy(alpha = a(al)), Color.Transparent), c, len.toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun shockwaves(start: Double, count: Int, col: Color) {
        for (k in 0 until count) {
            val x = t - start - k * 0.13
            if (x <= 0 || x >= 1.4) continue
            val r = ScoreShow.easeOut(x / 1.4) * diag * 0.55
            val al = (1 - x / 1.4) * 0.8
            val wd = (16 - k * 4) * s * (1 - x / 1.4) + 1
            val tl = pt(cx - r, cy - r * 0.92)
            val sz = Size((r * 2).toFloat(), (r * 1.84).toFloat())
            val ring = if (k == 0) col else hue(k * 2 + 1)
            d.drawOval(ring.copy(alpha = a(al * 0.35)), tl, sz, style = Stroke((wd * 3).toFloat()), blendMode = BlendMode.Plus)
            d.drawOval(ring.copy(alpha = a(al)), tl, sz, style = Stroke(wd.toFloat()), blendMode = BlendMode.Plus)
        }
    }

    private fun sparks(start: Double, count: Int, id: Int, speed: Double) {
        val x = t - start
        if (x <= 0 || x >= 3) return
        for (i in 0 until count) {
            val life = 1.3 + 1.5 * rnd(i, id * 10 + 1)
            if (x >= life) continue
            val u = rnd(i, id * 10 + 2) * 2 - 1
            val th = rnd(i, id * 10 + 5) * PI * 2
            val q = sqrt(1 - u * u)
            val v = speed * (0.35 + 0.65 * rnd(i, id * 10 + 3)) * s
            fun pos(e0: Double): Pair<Offset, Double> {
                val e = max(0.0, e0)
                val dist = v * (1 - exp(-1.8 * e)) / 1.8
                return project(q * cos(th) * dist, q * sin(th) * dist + 260 * s * e * e, u * dist)
            }
            val (head, k) = pos(x)
            val tail = pos(x - 0.05).first
            val fade = (1 - x / life).pow(1.3) * min(1.0, 0.35 + 0.65 * k)
            val wd = (1.4 + 2.4 * rnd(i, id * 10 + 4)) * s * k
            val col = if (tier == ScoreShow.Tier.Legend && i % 3 == 0) ScoreShow.gold else hue(i)
            line(tail, head, SolidColor(col.copy(alpha = a(fade * 0.35))), wd * 4)
            line(tail, head, Brush.linearGradient(listOf(col.copy(alpha = 0f), col.copy(alpha = a(fade)), Color.White.copy(alpha = a(fade))), tail, head), wd)
            if (i % 7 == 0 && fade > 0.3) star(head, 26 * s * k * fade, fade * (0.6 + 0.4 * sin(x * 40 + i)), Color.White)
        }
    }

    private fun glitter() {
        val x = t - ScoreShow.BURST
        if (x <= 0 || x >= 4) return
        for (i in 0 until 110) {
            val life = 1.8 + 2.2 * rnd(i, 41)
            if (x >= life) continue
            val u = rnd(i, 42) * 2 - 1
            val th = rnd(i, 43) * PI * 2
            val q = sqrt(1 - u * u)
            val dist = (120 + 420 * rnd(i, 44)) * s * ScoreShow.easeOut(x / 1.6)
            val (at, k) = project(q * cos(th) * dist, q * sin(th) * dist + 20 * s * x, u * dist)
            val tw = 0.5 + 0.5 * sin(x * (14 + 10 * rnd(i, 45)) + i)
            val al = (1 - x / life) * tw * min(1.0, k)
            dot(at, (0.8 + 1.4 * rnd(i, 46)) * s * k, (if (i % 4 == 0) hue(i) else Color.White).copy(alpha = a(al)))
        }
    }

    private fun fireworks() {
        val shells = listOf(0, 0, 3, 6)[tier.ordinal]
        if (shells == 0) return
        val interval = if (tier == ScoreShow.Tier.Legend) 0.45 else 0.7
        for (n in 0 until shells) {
            val x = t - (ScoreShow.STAMP - 0.4 + n * interval)
            if (x <= 0 || x >= 3.2) continue
            val base = n * 7 + 100
            val target = pt(w * (if (n % 2 == 0) 0.08 + 0.3 * rnd(base, 1) else 0.62 + 0.3 * rnd(base, 1)), h * (0.12 + 0.3 * rnd(base, 2)))
            val rise = 0.6
            val col = if (tier == ScoreShow.Tier.Legend && n % 2 == 0) ScoreShow.gold else hue(n + 1)
            if (x < rise) {
                val p = ScoreShow.easeOut(x / rise)
                val y0 = h + 20
                val at = pt(target.x.toDouble(), y0 - (y0 - target.y) * p)
                val len = 90 * s * (1 - p * 0.6)
                val end = pt(at.x.toDouble(), at.y + len)
                line(at, end, Brush.linearGradient(listOf(Color.White, col.copy(alpha = 0.7f), Color.Transparent), at, end), 3 * s)
                for (k in 0 until 6) {
                    if (x - k * 0.05 <= 0) continue
                    dot(pt(at.x + (rnd(base + k, 9) - 0.5) * 16 * s, at.y + k * 14 * s), 1.4 * s, ScoreShow.gold.copy(alpha = a(0.8 - k * 0.12)))
                }
                continue
            }
            val e = x - rise
            if (e < 0.3) glow(target, 160 * s * (1 - e / 0.3), listOf(Color.White.copy(alpha = 0.7f), col.copy(alpha = 0.35f), Color.Transparent))
            val count = 120
            val v = (300 + 80 * rnd(base, 4)) * s
            for (i in 0 until count) {
                val z = 1 - 2 * (i + 0.5) / count
                val q = sqrt(1 - z * z)
                val th = i * 2.399963 + rnd(base, 3) * 6.28
                fun pos(e0: Double): Pair<Offset, Double> {
                    val ee = max(0.0, e0)
                    val dd = v * (1 - exp(-2.4 * ee)) / 2.4
                    val k = focal / (focal + z * dd)
                    return pt(target.x + q * cos(th) * dd * k, target.y + (q * sin(th) * dd + 90 * s * ee * ee) * k) to k
                }
                val life = 1.9 + 0.6 * rnd(base + i, 5)
                if (e >= life) continue
                val (head, k) = pos(e)
                val tail = pos(e - 0.14).first
                var fade = (1 - e / life) * min(1.0, 0.4 + 0.6 * k)
                if (e > life * 0.65) fade *= if (rnd(base + i, (e * 30).toInt()) > 0.5) 1.0 else 0.15
                val wd = 2.2 * s * k
                line(tail, head, Brush.linearGradient(listOf(col.copy(alpha = 0f), col.copy(alpha = a(fade))), tail, head), wd)
                dot(head, wd * 1.1, Color.White.copy(alpha = a(fade)))
            }
        }
    }

    private fun goldRain() {
        val x = t - ScoreShow.STAMP
        if (x <= 0 || x >= 6) return
        for (i in 0 until 90) {
            val e = x - rnd(i, 61) * 1.5
            if (e <= 0) continue
            val speed = (160 + 160 * rnd(i, 62)) * s
            val y = e * speed - 20
            if (y >= h + 10) continue
            val px = w * rnd(i, 63) + sin(e * 1.5 + i) * 14 * s
            val tw = 0.5 + 0.5 * sin(e * 9 + i * 2)
            val r = (1.2 + 1.8 * rnd(i, 64)) * s
            line(pt(px, y - speed * 0.05), pt(px, y), SolidColor(ScoreShow.gold.copy(alpha = a((0.3 + 0.7 * tw) * 0.8))), r * 1.4)
        }
    }

    private fun confettiCannons() {
        val x = t - ScoreShow.BURST
        if (x <= 0 || x >= 9) return
        val count = if (tier == ScoreShow.Tier.Bright) 90 else 140
        val drag = 2.2
        val gravity = 520 * s
        for (i in 0 until count) {
            val left = i % 2 == 0
            val e = x - rnd(i, 31) * 0.25
            if (e <= 0) continue
            val spread = 0.25 + 0.55 * rnd(i, 32)
            val ang = -PI / 2 + (if (left) spread else -spread)
            val v = (1300 + 900 * rnd(i, 33)) * s
            val decay = (1 - exp(-drag * e)) / drag
            val px = (if (left) 0.0 else w) + cos(ang) * v * decay + sin(e * (2 + 2 * rnd(i, 36)) + i) * 26 * s * min(1.0, e)
            val py = h + 10 + sin(ang) * v * decay + gravity / drag * (e - decay)
            if (py >= h + 40) continue
            val col = if (tier == ScoreShow.Tier.Legend && i % 4 == 0) ScoreShow.gold else hue(i)
            val shade = (0.75 + 0.25 * sin(e * 7 + i)) * min(1.0, (9 - x) / 2)
            val flip = cos(e * (4 + 6 * rnd(i, 35))).toFloat()
            d.withTransform({
                translate(px.toFloat(), py.toFloat())
                rotate(Math.toDegrees(e * (2 + 4 * rnd(i, 34))).toFloat(), Offset.Zero)
                scale(if (abs(flip) < 0.01f) 0.01f else flip, 1f, Offset.Zero)
            }) {
                val sz = s.toFloat()
                if (i % 5 == 0) drawCircle(col.copy(alpha = a(0.95 * shade)), 6 * sz, Offset.Zero)
                else drawRoundRect(col.copy(alpha = a(0.95 * shade)), Offset(-5 * sz, -10 * sz), Size(10 * sz, 20 * sz), androidx.compose.ui.geometry.CornerRadius(2 * sz))
            }
        }
    }

    private fun flash() {
        val x = t - ScoreShow.BURST
        if (x <= 0 || x >= 0.6) return
        d.drawRect(Color.White.copy(alpha = a(0.75 * exp(-x * 8))))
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
    var area by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var ring by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val focus = if (ring.width > 0 && area.width > 0 && area.height > 0)
        Offset((ring.center.x - area.left) / area.width, (ring.center.y - area.top) / area.height) else Offset(0.28f, 0.5f)
    Box(
        Modifier.fillMaxSize().background(Ember.background)
            .onGloballyPositioned { area = it.boundsInRoot() }
            .clickable(remember { MutableInteractionSource() }, null) { if (canClose) close() },
    ) {
        BlobBackdrop(colors)
        ScoreShowEffects(t, r.entryID, ScoreShow.tier(grade), colors, state.settings.tv.showConfetti, focus)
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
                Box(Modifier.onGloballyPositioned { ring = it.boundsInRoot() }) {
                    ScoreMedallion(t, mine?.total ?: r.total, grade, tint, 300.dp, if (mine != null) tr("Your score") else null)
                }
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

/** The quiz's win and game-over bursts across the whole tablet, in step with the TV. */
@Composable
fun QuizCelebration(vm: PadViewModel, q: QuizState) {
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    val show = quizShow(vm, q)?.takeIf { it.key != dismissed } ?: return
    val age = showTime(q.phaseStartedAt)
    if (age >= show.length) return
    val fade = min(ScoreShow.appear(age, 0.0, 0.35), 1 - ScoreShow.appear(age, show.length - 0.6, 0.6)).toFloat()
    val gold = QuizLook.gold
    Box(
        Modifier.fillMaxSize().alpha(fade)
            .background(Brush.radialGradient(listOf(QuizLook.base.copy(alpha = 0.55f), QuizLook.base.copy(alpha = 0.92f)), radius = 2400f))
            .clickable(remember { MutableInteractionSource() }, null) { dismissed = show.key },
        contentAlignment = Alignment.Center,
    ) {
        ScoreShowEffects(age - show.delay, show.key, show.tier, show.colors, show.confetti, Offset(0.5f, 0.42f))
        Column(Modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val pop = (0.6 + 0.4 * ScoreShow.pop(age, 0.1)).toFloat()
            Text(show.title, fontSize = 76.sp, lineHeight = 82.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(brush = Brush.verticalGradient(listOf(Color.White, gold, QuizLook.amber)),
                    shadow = Shadow(gold.copy(alpha = 0.6f), blurRadius = 40f)),
                modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop })
            show.subtitle?.let {
                Text(it, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(ScoreShow.appear(age, 0.5).toFloat()))
            }
            show.points?.takeIf { it != 0 }?.let { p ->
                val sc = (0.5 + 0.5 * ScoreShow.pop(age, ScoreShow.BURST)).toFloat()
                Text(if (p > 0) "+$p" else "$p", fontSize = 52.sp, fontWeight = FontWeight.Black, color = if (p > 0) gold else QuizLook.wrong,
                    modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc; alpha = ScoreShow.appear(age, ScoreShow.BURST, 0.2).toFloat() }
                        .clip(RoundedCornerShape(50)).background(gold.copy(alpha = 0.15f)).padding(horizontal = 26.dp, vertical = 4.dp))
            }
        }
    }
}

private class QuizShow(
    val key: String, val delay: Double, val tier: ScoreShow.Tier, val colors: List<Color>, val title: String,
    val subtitle: String?, val points: Int?, val length: Double, val confetti: Boolean,
)

private fun quizShow(vm: PadViewModel, q: QuizState): QuizShow? {
    val gold = listOf(QuizLook.gold, QuizLook.amber)
    return when (q.phase) {
        QuizPhase.outcome -> {
            val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
            val winners = ids.filter { id -> q.verdicts?.get(id)?.let { it.isNotEmpty() && it.all { ok -> ok } } == true }
            if (winners.isEmpty()) return null
            val mine = vm.myQuizPlayers(q)
            val me = winners.firstOrNull { it in mine }
            QuizShow(
                "${q.gameID}-${q.round}", 0.0, if (q.inFinale) ScoreShow.Tier.Legend else ScoreShow.Tier.Bright,
                winners.mapNotNull { q.player(it) }.map { hexColor(it.colorHex) } + gold,
                if (q.format == QuizFormat.ensemble) "Bravo !" else "C'est la suite !",
                q.expectedWords?.joinToString(" ") ?: winners.mapNotNull { q.player(it)?.name }.joinToString(" & "),
                if (q.practice) null else me?.let { q.roundPoints?.get(it) }, 6.0, false,
            )
        }
        QuizPhase.gameOver -> {
            if (q.practice) return null
            val winners = (q.winnerIDs ?: emptyList()).mapNotNull { q.player(it) }
            val top = q.players.maxOfOrNull { q.scores[it.id] ?: 0 } ?: 0
            val leaders = q.players.filter { (q.scores[it.id] ?: 0) == top }
            val lead = winners.firstOrNull() ?: leaders.singleOrNull()?.takeIf { top > 0 } ?: return null
            val total = q.scores[lead.id] ?: 0
            if (total <= 0) return null
            QuizShow(
                q.gameID, 1.3, if (q.title != null) ScoreShow.Tier.Legend else ScoreShow.Tier.Fireworks,
                winners.map { hexColor(it.colorHex) } + gold,
                if (winners.size > 1) winners.joinToString(" & ") { it.name } else "Bravo ${lead.name} !",
                q.title ?: "$total points", null, 7.5, true,
            )
        }
        else -> null
    }
}
