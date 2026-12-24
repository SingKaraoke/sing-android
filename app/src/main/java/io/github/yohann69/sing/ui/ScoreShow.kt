package io.github.yohann69.sing.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.Clock
import io.github.yohann69.sing.protocol.PerformanceResult
import io.github.yohann69.sing.protocol.PlaybackState
import io.github.yohann69.sing.protocol.SingerScore
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.drawBehind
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

    val gold = Show.butter
    val vivid = listOf(Show.butter, Show.tangerine, Show.mint, Show.lilac, Show.cream, Show.butter)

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
        (r.singers.map { it.colorHex } + r.details.orEmpty().mapNotNull { it.colorHex }).distinct().map { hexColor(it) } + listOf(Show.tangerine, Show.butter, Show.cream)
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

/** The light and paper effects. Everything is read and painted inside the frame: nothing recomposes. */
@Composable
fun ScoreShowEffects(t: () -> Double, key: String, tier: ScoreShow.Tier, colors: List<Color>, confetti: Boolean, focus: () -> Offset, modifier: Modifier = Modifier, paperOnly: Boolean = false) {
    val rnd = remember(key) { ShowRandom(key) }
    val s = LocalDensity.current.density * 0.7f
    Canvas(modifier.fillMaxSize()) {
        val base = colors.ifEmpty { listOf(Show.cream) }
        val f = focus()
        ShowPainter(this, t(), rnd, tier, base, base + ScoreShow.vivid, confetti, s.toDouble(), Offset(size.width * f.x, size.height * f.y)).run { if (paperOnly) paper() else paint() }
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

    /** Over an already bright set: only what flies, no light. */
    fun paper() {
        sparks(ScoreShow.BURST, 160, 1, 1500.0)
        sparks(ScoreShow.STAMP, 70, 2, 1000.0)
        fireworks()
        confettiCannons()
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
        val al = min(1.0, t) * (0.07 + 0.07 * settle)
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
            line(tail, head, SolidColor(col.copy(alpha = a(al))), wd)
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
                dot(at, r * 1.5, col.copy(alpha = a(al)))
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
            line(tail, head, SolidColor(hue(i).copy(alpha = a(0.3 + p))), wd * 2)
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
        val al = min(1.0, (t - ScoreShow.BURST) / 1.2) * settle * 0.62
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
            d.drawPath(path, ScoreShow.vivid[i % 4].copy(alpha = a(al)))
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
            line(tail, head, SolidColor(col.copy(alpha = a(fade))), wd * 1.8)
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
                line(tail, head, SolidColor(col.copy(alpha = a(fade * 0.8))), wd)
                dot(head, wd * 1.1, Show.cream.copy(alpha = a(fade)))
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

/** The score on a big turning cookie that counts up, with the grade stamped on at the end. */
@Composable
fun ScoreMedallion(t: () -> Double, total: Int?, grade: String?, color: Color, diameter: androidx.compose.ui.unit.Dp, label: String? = null) {
    val d = diameter.value
    val shown by remember(total) { derivedStateOf { ScoreShow.countUp(total ?: 0, t()) } }
    Box(Modifier.size(diameter).graphicsLayer { val land = ScoreShow.pop(t(), ScoreShow.BURST).toFloat(); scaleX = 0.2f + 0.8f * land; scaleY = scaleX; alpha = min(1f, land * 3).coerceAtLeast(0f) }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = (t() * 6).toFloat() }.background(color, Forms.cookie12))
        if (total != null) Canvas(Modifier.fillMaxSize(0.78f)) {
            val w = size.minDimension * 0.045f
            drawCircle(Show.ink.copy(alpha = 0.16f), size.minDimension / 2 - w, style = Stroke(w))
            drawArc(Show.ink, -90f, 360f * (total * ScoreShow.easeOut((t() - ScoreShow.COUNT_START) / (ScoreShow.COUNT_END - ScoreShow.COUNT_START))).toFloat() / 100f, false, Offset(w, w), Size(size.width - w * 2, size.height - w * 2), style = Stroke(w, cap = StrokeCap.Round))
        }
        if (total == null) Text(tr("Bravo!"), color = Show.ink, fontFamily = FlexWide, fontSize = (d * 0.15f).sp, fontWeight = FontWeight.Black)
        else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                label?.let { Text(it, color = Show.ink, fontSize = (d * 0.05f).sp, fontWeight = FontWeight.Bold) }
                Text("$shown", color = Show.ink, fontFamily = FlexWide, fontSize = (d * 0.29f).sp, fontWeight = FontWeight.Black, lineHeight = (d * 0.32f).sp)
            }
            if (grade != null) Box(
                Modifier.align(Alignment.Center).offset(x = diameter * 0.38f, y = diameter * 0.34f).size(diameter * 0.32f)
                    .graphicsLayer { val now = t(); val sc = if (now < ScoreShow.STAMP) 3f else 3f - 2f * ScoreShow.pop(now, ScoreShow.STAMP).toFloat(); scaleX = sc; scaleY = sc; rotationZ = -12f; alpha = ScoreShow.appear(now, ScoreShow.STAMP, 0.12).toFloat() }
                    .background(if (color == Show.score) Show.cream else Show.score, Forms.burst),
                contentAlignment = Alignment.Center,
            ) { Text(grade, fontFamily = FlexWide, fontSize = (d * 0.15f).sp, fontWeight = FontWeight.Black, color = Show.ink) }
        }
    }
}

/** This tablet's own score when it sang through its own mic, or as one of the singers. */
fun myScore(r: PerformanceResult, padID: String?, singerID: Long?): SingerScore? =
    r.details?.firstOrNull { it.padID != null && it.padID == padID } ?: r.details?.firstOrNull { it.singerID != null && it.singerID == singerID }

/** Full-screen show over the whole app while the results are up, until closed. */
@Composable
fun ScoreShowOverlay(vm: PadViewModel) {
    val saved by vm.saved.collectAsState()
    val me by vm.singerId.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    val r = vm.watch(dismissed) { st ->
        st.result?.takeIf {
            st.settings.tv.immersiveReveal && st.nowPlaying.state == PlaybackState.finished && it.entryID != dismissed && it.endedAt > 0 &&
                System.currentTimeMillis() + Clock.offsetMs - it.endedAt < 90_000
        }
    }
    var last by remember { mutableStateOf(r) }
    if (r != null) last = r
    val confetti = vm.watch { it.settings.tv.showConfetti }
    AnimatedVisibility(r != null, enter = fadeIn(), exit = fadeOut()) {
        val res = last ?: return@AnimatedVisibility
        ScoreShowScreen(res, myScore(res, saved?.padID, me), confetti) { dismissed = res.entryID }
    }
}

@Composable
fun ScoreShowScreen(r: PerformanceResult, mine: SingerScore?, confetti: Boolean, close: () -> Unit) {
    val time = rememberAge(r.endedAt)
    val t = { time.value }
    val grade = mine?.grade ?: r.grade
    val colors = remember(r.entryID, r.details) { ScoreShow.palette(r) }
    val tint = mine?.colorHex?.let { hexColor(it) } ?: r.singers.firstOrNull()?.let { hexColor(it.colorHex) } ?: Show.tangerine
    val canClose by remember { derivedStateOf { time.value >= ScoreShow.DETAILS } }
    var area by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var ring by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val focus = {
        if (ring.width > 0 && area.width > 0 && area.height > 0) Offset((ring.center.x - area.left) / area.width, (ring.center.y - area.top) / area.height) else Offset(0.28f, 0.5f)
    }
    val wide = isWide
    Box(
        Modifier.fillMaxSize().background(Show.night)
            .onGloballyPositioned { area = it.boundsInRoot() }
            .clickable(remember { MutableInteractionSource() }, null) { if (canClose) close() }
            // The arches open behind the score at the burst.
            .drawBehind { val f = focus(); val open = ScoreShow.easeOut((t() - ScoreShow.BURST) / 0.9).toFloat(); if (open > 0f) arches(true, Offset(size.width * f.x, size.height * f.y), open * 0.78f, listOf(Show.raised, Show.panel, Show.raised, Show.panel)) },
    ) {
        ScoreShowEffects(t, r.entryID, ScoreShow.tier(grade), colors, confetti, focus)
        val score = @Composable { m: Modifier ->
            Column(m, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.rise { ScoreShow.appear(t(), 0.2) }.clip(RoundedCornerShape(32.dp)).background(Show.night).padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(r.songTitle, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(mine?.name ?: r.singers.joinToString(" & ") { it.name }, style = MaterialTheme.typography.bodyLarge, color = Show.muted)
                }
                Box(Modifier.onGloballyPositioned { ring = it.boundsInRoot() }) { ScoreMedallion(t, mine?.total ?: r.total, grade, tint, if (wide) 380.dp else 240.dp, if (mine != null) tr("Your score") else null) }
                Text(trHost(mine?.title ?: r.title), Modifier.rise { ScoreShow.appear(t(), ScoreShow.TEXT) }, style = if (wide) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(trHost(mine?.comment ?: r.comment), Modifier.rise { ScoreShow.appear(t(), ScoreShow.TEXT + 0.3) }, style = MaterialTheme.typography.bodyLarge, color = Show.muted, textAlign = TextAlign.Center, maxLines = 3)
            }
        }
        val details = @Composable { m: Modifier ->
            Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                (mine?.categories ?: r.categories).forEachIndexed { i, c ->
                    val fill = { ScoreShow.easeOut(ScoreShow.appear(t(), ScoreShow.DETAILS + i * 0.15)).toFloat() }
                    val n by remember(c) { derivedStateOf { (c.value * fill()).roundToInt() } }
                    val hue = Show.blocks[i % 4]
                    Box(Modifier.rise { ScoreShow.appear(t(), ScoreShow.DETAILS + i * 0.15) }.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Show.panel).drawBehind { drawRect(hue, size = Size(size.width * c.value / 100f * fill(), size.height)) }) {
                        Row(Modifier.padding(horizontal = 24.dp, vertical = if (wide) 16.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tr(c.name), color = Show.ink, style = MaterialTheme.typography.titleLarge)
                                if (c.note.isNotBlank()) Text(trHost(c.note), color = Show.ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(Modifier.size(60.dp).background(Show.ink, Forms.cookie), contentAlignment = Alignment.Center) { Text("$n", color = hue, style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                }
                val others = r.details.orEmpty().filter { it.id != mine?.id }
                if (mine != null && (others.isNotEmpty() || r.total != null)) FlowRow(Modifier.rise { ScoreShow.appear(t(), ScoreShow.BADGES) }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (r.total != null && r.details.orEmpty().size > 1) Pip("${tr("Together")} ${r.total}", Show.cream)
                    others.forEach { o -> Pip("${o.name} ${o.grade}", o.colorHex?.let { hexColor(it) } ?: Show.cream) }
                }
                if (r.badges.isNotEmpty() || r.applause != null) FlowRow(Modifier.rise { ScoreShow.appear(t(), ScoreShow.BOARD) }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.badges.forEach { b -> Pip(trHost(b), Show.butter) }
                    r.applause?.let { Pip("👏 $it", Show.lilac) }
                }
            }
        }
        val shaken = Modifier.fillMaxSize().safeDrawingPadding().graphicsLayer { val k = ScoreShow.shake(t(), density * 0.6f); translationX = k.x; translationY = k.y }
        if (wide) Row(shaken.padding(horizontal = 48.dp, vertical = 28.dp), horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) { score(Modifier.weight(1f)); details(Modifier.weight(1f)) }
        else Column(shaken.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) { score(Modifier.fillMaxWidth()); details(Modifier.fillMaxWidth()) }
        if (canClose) RoundButton(Icons.Rounded.Close, tr("Close"), Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(24.dp), size = 64.dp, onClick = close)
    }
}

private fun Modifier.rise(a: () -> Double): Modifier = graphicsLayer {
    val v = a().toFloat()
    alpha = v
    translationY = (1 - ScoreShow.easeOut(v.toDouble()).toFloat()) * 48.dp.toPx()
}
