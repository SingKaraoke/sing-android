package io.github.yohann69.sing.ui

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import io.github.yohann69.sing.protocol.LyricLine
import io.github.yohann69.sing.protocol.Lyrics
import io.github.yohann69.sing.protocol.voicePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

val LyricStyle = TextStyle(fontFamily = FlexLyric, fontWeight = FontWeight.ExtraBold, color = Show.cream)

fun voiceColor(l: Lyrics, line: LyricLine): Color? = l.voiceIndex(line)?.let { Color(voicePalette[it % voicePalette.size]) }

/** The line to show: the one being sung, or the next one during a short break. */
fun Lyrics.focusIndex(t: Double): Int {
    val i = lineIndex(t + 0.25) ?: return 0
    return if (t > lines[i].end + 0.4 && i + 1 < lines.size) i + 1 else i
}

/**
 * Apple Music style lyrics for every mode. The sung line keeps its height, the others glide after it in a short wave,
 * dimmed and blurred with distance; a long silence brings three dots.
 *
 * Text is laid out once. Each frame only moves and paints: [position] (seconds) is read inside the frame, so nothing
 * recomposes while a song plays, and nothing is drawn at all once a paused song has settled.
 */
@Composable
fun LyricsStage(
    l: Lyrics,
    position: () -> Double,
    size: TextUnit,
    modifier: Modifier = Modifier,
    anchor: Float = 0.36f,
    before: Int = 1,
    after: Int = 4,
    voices: Boolean = true,
    center: Boolean = false,
    faded: (LyricLine) -> Boolean = { false },
) {
    if (l.lines.isEmpty()) return
    val measurer = rememberTextMeasurer(0)
    val density = LocalDensity.current
    val graphics = LocalGraphicsContext.current
    var box by remember { mutableStateOf(IntSize.Zero) }
    val duet = voices && l.voices.size >= 2
    val reel = remember(l, size, box.width, density, duet, center) { if (box.width == 0) null else Reel(l, measurer, density, box.width, size, duet, center) }
    val now by rememberUpdatedState(position)
    val fade by rememberUpdatedState(faded)
    var tick by remember { mutableLongStateOf(0L) }
    DisposableEffect(reel) { onDispose { reel?.release(graphics::releaseGraphicsLayer) } }
    LaunchedEffect(reel, box.height, anchor, before, after) {
        val r = reel ?: return@LaunchedEffect
        r.snap = true
        var last = 0L
        while (true) withFrameNanos { t ->
            val dt = if (last == 0L) 0.016f else ((t - last) / 1e9f).coerceIn(0.001f, 0.05f)
            last = t
            if (r.step(now(), dt, box.height * anchor, before, after, fade)) tick = t
        }
    }
    androidx.compose.foundation.layout.Spacer(modifier.fillMaxSize().onSizeChanged { box = it }.clipToBounds()
        .semantics { reel?.let { text = AnnotatedString(l.lines[it.focus].text) } }
        .drawBehind { tick; reel?.draw(this, graphics::createGraphicsLayer) })
}

private class Word(val rects: List<Rect>, val start: Double, val end: Double)

private class LyricRow(val line: LyricLine, val text: TextLayoutResult, val extra: List<TextLayoutResult>, val color: Color, val words: List<Word>, val x: Float) {
    var y = 0f; var vy = 0f; var scale = 0.84f; var alpha = 0f
    var target = 0f; var goal = 0f; var goalAt = 0f
    var blur = -1
    var layer: GraphicsLayer? = null
}

private class Reel(val l: Lyrics, val measurer: TextMeasurer, val density: Density, val width: Int, val size: TextUnit, val duet: Boolean, val centered: Boolean) {
    private val rows = arrayOfNulls<LyricRow>(l.lines.size)
    private val px = with(density) { size.toPx() }
    private val gap = px * 0.42f
    private val dots = px * 1.3f
    private val pad = px * 0.5f
    private val small = 0.84f
    var focus = 0
    var snap = true
    private var pause: Double? = null
    private var waiting = false
    private var shown = 0..0
    private var pos = 0.0
    private var drawn = Double.NaN
    private var clock = 0f
    private var lastFocus = -1
    private var lastPause = false
    private var dotsY = 0f
    private var fresh = true

    private fun row(i: Int): LyricRow = rows[i] ?: build(i).also { rows[i] = it }

    private fun build(i: Int): LyricRow {
        val line = l.lines[i]
        val second = duet && (l.voiceIndex(line) ?: 0) % 2 == 1
        val align = if (centered) TextAlign.Center else if (second) TextAlign.End else TextAlign.Start
        val full = buildString { line.segments.forEachIndexed { k, s -> append(s.text); if (s.endsWord && k < line.segments.lastIndex) append(' ') } }
        val limit = Constraints(minWidth = width, maxWidth = width)
        fun measure(k: Float) = measurer.measure(AnnotatedString(full), LyricStyle.copy(fontSize = size * k, lineHeight = size * k * 1.16f, textAlign = align), constraints = limit)
        // A line slightly too long is set smaller rather than split in two.
        var text = measure(1f)
        if (text.lineCount > 1) for (k in listOf(0.9f, 0.8f, 0.72f)) { val m = measure(k); if (m.lineCount == 1 || k == 0.72f) { text = if (m.lineCount == 1) m else measure(0.86f); break } }
        val extra = listOf(line.romanization to FontStyle.Normal, line.translation to FontStyle.Italic).mapNotNull { (s, st) ->
            s?.let { measurer.measure(AnnotatedString(it), LyricStyle.copy(fontSize = size * 0.5f, lineHeight = size * 0.62f, textAlign = align, fontStyle = st, color = if (st == FontStyle.Italic) Show.butter else Show.muted), constraints = limit) }
        }
        var at = 0
        val words = line.segments.map { s ->
            val from = at.coerceAtMost(full.length); val to = (at + s.text.length).coerceAtMost(full.length)
            at = to + if (s.endsWord) 1 else 0
            Word(boxes(text, from, to), s.start, s.end)
        }
        return LyricRow(line, text, extra, if (duet) voiceColor(l, line) ?: Show.cream else Show.cream, words, if (centered) 0.5f else if (second) 1f else 0f)
    }

    private fun boxes(t: TextLayoutResult, from: Int, to: Int): List<Rect> {
        if (to <= from) return emptyList()
        return (t.getLineForOffset(from)..t.getLineForOffset(to - 1)).map { n ->
            val a = max(from, t.getLineStart(n)); val b = min(to, t.getLineEnd(n, true))
            val first = t.getBoundingBox(a); val last = t.getBoundingBox((b - 1).coerceAtLeast(a))
            Rect(min(first.left, last.left), t.getLineTop(n), max(first.right, last.right), t.getLineBottom(n))
        }
    }

    private fun height(i: Int): Float = row(i).let { r -> if (i == focus) r.text.size.height + r.extra.sumOf { it.size.height } + (if (r.extra.isEmpty()) 0f else px * 0.12f) else r.text.size.height * small }

    /** Moves everything by one frame; false when nothing changed since the last one. */
    fun step(t: Double, dt: Float, top: Float, before: Int, after: Int, faded: (LyricLine) -> Boolean): Boolean {
        pos = t; clock += dt
        focus = l.focusIndex(t)
        pause = l.breakProgress(t)
        waiting = pause == null && t < l.lines[focus].start - 0.2
        val range = max(0, focus - before - 2)..min(l.lines.lastIndex, focus + after + 2)
        shown = range
        val jump = snap || abs(focus - lastFocus) > 3
        val moved = jump || focus != lastFocus || (pause != null) != lastPause
        val fromFocus = lastFocus
        lastFocus = focus; lastPause = pause != null; snap = false
        val start = top - height(focus) / 2 + if (pause != null) dots + gap else 0f
        dotsY = top - height(focus) / 2
        var y = start
        for (i in focus..range.last) { place(i, y, jump, max(0, i - focus) * 0.05f, moved, fromFocus); y += height(i) + gap }
        y = start - if (pause != null) dots + gap else 0f
        for (i in focus - 1 downTo range.first) { y -= height(i) + gap; place(i, y, jump, 0f, moved, fromFocus) }
        var busy = jump || fresh || pause != null || t != drawn
        fresh = false
        for (i in range) {
            val r = row(i); val d = i - focus
            if (clock >= r.goalAt) r.target = r.goal
            val force = (r.target - r.y) * 110f - r.vy * (2f * 0.88f * sqrt(110f))
            r.vy += force * dt; r.y += r.vy * dt
            val on = i == focus && pause == null
            val s = if (on) (if (waiting) 0.94f else 1f) else small
            r.scale += (s - r.scale) * min(1f, dt * 9f)
            val a = when {
                d !in -before..after -> 0f
                on -> if (waiting) 0.8f else 1f
                pause != null && d < 0 -> 0f
                d > 0 || pause != null -> max(0.22f, 0.62f - max(0, d - 1) * 0.12f)
                else -> max(0.12f, 0.36f - (-d - 1) * 0.14f)
            } * if (faded(r.line)) 0.35f else 1f
            r.alpha += (a - r.alpha) * min(1f, dt * 7f)
            if (abs(r.vy) > 0.5f || abs(r.target - r.y) > 0.5f || abs(a - r.alpha) > 0.01f) busy = true
        }
        drawn = t
        return busy
    }

    private fun place(i: Int, y: Float, jump: Boolean, wait: Float, moved: Boolean, from: Int) {
        val r = row(i)
        if (jump || r.alpha == 0f && from >= 0 && r.goal == 0f) { if (jump) { r.y = y; r.vy = 0f } else r.y = y + (focus - from) * gap * 2; r.target = y }
        if (r.goal != y) { r.goal = y; if (moved) r.goalAt = clock + wait }
    }

    fun draw(d: DrawScope, create: () -> GraphicsLayer) = with(d) {
        pause?.let { dots(this, it) }
        for (i in shown) {
            val r = rows[i] ?: continue
            if (r.alpha < 0.01f || r.y > this.size.height || r.y + r.text.size.height < -pad) continue
            val on = i == focus && pause == null && !waiting
            // Lines fade out towards the top and bottom edges.
            val edge = this.size.height * 0.14f
            val mid = r.y + r.text.size.height * r.scale / 2
            val a = r.alpha * min(1f, min(mid / edge, (this.size.height - mid) / edge)).coerceAtLeast(0f)
            val layer = r.layer ?: create().also { r.layer = it }
            val far = abs(i - focus)
            val blur = if (on || i == focus) 0 else min(4, far)
            if (on || blur != r.blur || r.blur == -1) {
                layer.record(IntSize(width, (r.text.size.height + pad * 2 + if (i == focus) r.extra.sumOf { it.size.height } + px * 0.12f else 0f).toInt())) { translate(0f, pad) { paint(r, on, i == focus) } }
                if (blur != r.blur && Build.VERSION.SDK_INT >= 31) layer.renderEffect = if (blur == 0) null else BlurEffect(blur * px * 0.022f, blur * px * 0.022f, TileMode.Decal)
                r.blur = blur
            }
            layer.pivotOffset = Offset(width * r.x, pad)
            layer.scaleX = r.scale; layer.scaleY = r.scale; layer.alpha = a.coerceIn(0f, 1f)
            layer.translationY = r.y - pad
            drawLayer(layer)
        }
    }

    private fun DrawScope.paint(r: LyricRow, singing: Boolean, focused: Boolean) {
        if (!singing) drawText(r.text, r.color)
        else {
            val dim = r.color.copy(alpha = 0.36f)
            drawText(r.text, dim)
            for (w in r.words) {
                if (pos <= w.start) continue
                val p = ((pos - w.start) / max(0.01, w.end - w.start)).coerceIn(0.0, 1.0).toFloat()
                for (b in w.rects) {
                    if (p >= 1f) clipRect(b.left - px * 0.08f, b.top, b.right + 1f, b.bottom) { drawText(r.text, r.color) }
                    else {
                        val soft = px * 0.3f
                        val x = b.left - soft + (b.width + soft) * p
                        clipRect(b.left - px * 0.08f, b.top, min(b.right + 1f, x + soft), b.bottom) {
                            drawText(r.text, Brush.horizontalGradient(0f to r.color, 1f to r.color.copy(alpha = 0f), startX = x, endX = x + soft))
                        }
                    }
                }
            }
        }
        if (focused) { var y = r.text.size.height + px * 0.12f; r.extra.forEach { drawText(it, topLeft = Offset(0f, y)); y += it.size.height } }
    }

    /** The dots grow in, fill one by one while breathing, then shrink away just before the next line. */
    private fun dots(d: DrawScope, progress: Double) = with(d) {
        fun ease(x: Double) = x.coerceIn(0.0, 1.0).let { (it * it * (3 - 2 * it)).toFloat() }
        val enter = ease(progress / 0.06); val leave = ease((progress - 0.94) / 0.06)
        val k = (0.6f + 0.4f * enter) * (1f - 0.85f * leave)
        val r = px * 0.26f
        val x0 = if (centered) width / 2f - r * 3f else r * 1.2f
        for (i in 0 until 3) {
            val fill = ((min(1.0, progress / 0.9) * 3) - i).coerceIn(0.0, 1.0).toFloat()
            val breathe = 1f + 0.07f * sin(clock * 2 * PI.toFloat() / 2.4f)
            drawCircle(Show.blocks[i].copy(alpha = (0.25f + 0.75f * fill) * enter * (1 - leave)), r * k * breathe * (0.8f + 0.2f * fill), Offset(x0 + i * r * 3f, dotsY + dots / 2))
        }
    }

    fun release(free: (GraphicsLayer) -> Unit) { rows.forEach { r -> r?.layer?.let(free); r?.layer = null } }
}
