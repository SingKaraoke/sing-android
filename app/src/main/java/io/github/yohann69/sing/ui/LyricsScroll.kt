package io.github.yohann69.sing.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.protocol.LyricLine
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Apple Music style lyrics: every line keeps its size and the column glides so the sung line always sits at the
 * same height. Lines follow in a short wave (the nearest ones move first) and fade and blur with distance.
 * During a long silence three dots take the sung line's place.
 */
@Composable
fun LyricsScroll(
    lines: List<LyricLine>,
    pos: Double,
    modifier: Modifier = Modifier,
    style: TextStyle,
    anchor: Float = 0.36f,
    align: TextAlign = TextAlign.Start,
    pause: Double? = null,
    before: Int = 3,
    after: Int = 6,
    voice: (LyricLine) -> Color? = { null },
    faded: (LyricLine) -> Boolean = { false },
    below: @Composable (LyricLine) -> Unit = {},
) {
    if (lines.isEmpty()) return
    val focus = remember(lines, pos) {
        val i = lines.indexOfLast { it.start <= pos + 0.15 }.coerceAtLeast(0)
        if (pos > lines[i].end + 0.4 && i + 1 < lines.size && lines[i].start <= pos) i + 1 else i
    }
    val waiting = pos < lines[focus].start - 0.2
    val heights = remember(lines) { mutableStateMapOf<Int, Int>() }
    val density = LocalDensity.current
    val gap = with(density) { (style.fontSize.value * 0.45f).dp.toPx() }
    val estimate = with(density) { (style.lineHeight.value.takeIf { !it.isNaN() } ?: (style.fontSize.value * 1.25f)).dp.toPx() }
    val dotsH = with(density) { 48.dp.toPx() }
    val lo = (focus - before).coerceAtLeast(0)
    val hi = (focus + after).coerceAtMost(lines.lastIndex)
    // Offsets from the anchor, the anchor row (the dots in a silence, else the sung line) at 0.
    val dotsID = -1
    val ids = (lo..hi).toMutableList().also { if (pause != null) it.add(it.indexOf(focus).coerceAtLeast(0), dotsID) }
    val anchorID = if (pause != null) dotsID else focus
    fun h(id: Int): Float = if (id == dotsID) dotsH else (heights[id]?.toFloat() ?: estimate)
    val offsets = HashMap<Int, Float>()
    val a = ids.indexOf(anchorID)
    offsets[anchorID] = 0f
    var y = 0f
    for (k in a - 1 downTo 0) { y -= h(ids[k]) + gap; offsets[ids[k]] = y }
    y = 0f
    for (k in a + 1 until ids.size) { y += h(ids[k - 1]) + gap; offsets[ids[k]] = y }

    BoxWithConstraints(modifier.fillMaxSize()
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            // Lines fade out towards the top and bottom edges.
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.12f to Color.Black, 0.85f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }) {
        val top = constraints.maxHeight * anchor
        ids.forEach { id ->
            key(id) {
                val d = if (id == dotsID) 0 else abs(id - focus) + if (pause != null && id >= focus) 1 else 0
                val target = top + (offsets[id] ?: 0f)
                val anim = remember { Animatable(target) }
                LaunchedEffect(target) {
                    // The wave: rows nearest the sung line move first.
                    delay(minOf(d, 6) * 35L)
                    anim.animateTo(target, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessLow))
                }
                if (id == dotsID) {
                    Box(Modifier.fillMaxWidth().height(48.dp).graphicsLayer { translationY = anim.value },
                        contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) { PauseDots(pause ?: 0.0, 18) }
                } else {
                    val line = lines[id]
                    val current = id == focus && !waiting && pause == null
                    val past = id < focus
                    val alpha = when {
                        current -> 1f
                        faded(line) -> 0.15f
                        else -> ((if (past) 0.45f else 0.6f) - (d - 1) * 0.09f).coerceAtLeast(0.1f)
                    }
                    val blur = if (current) 0.dp else (minOf(d, 5) * 1.3f).dp
                    Column(
                        Modifier.fillMaxWidth()
                            .onSizeChanged { heights[id] = it.height }
                            .graphicsLayer {
                                translationY = anim.value
                                this.alpha = alpha
                                val s = if (current) 1f else 0.95f
                                scaleX = s; scaleY = s
                                transformOrigin = TransformOrigin(if (align == TextAlign.Center) 0.5f else 0f, 0.5f)
                            }
                            .blur(blur),
                        horizontalAlignment = if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
                    ) {
                        val t = when { past -> line.end + 1; id > focus || waiting -> line.start - 1; else -> pos }
                        Text(if (faded(line)) buildAnnotatedString { append(line.text) } else karaoke(line, t, voice(line)), style = style.copy(textAlign = align), modifier = Modifier.fillMaxWidth())
                        if (current) below(line)
                    }
                }
            }
        }
    }
}
