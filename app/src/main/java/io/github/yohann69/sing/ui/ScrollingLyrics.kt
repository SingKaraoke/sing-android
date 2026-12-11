package io.github.yohann69.sing.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.protocol.LyricLine
import io.github.yohann69.sing.protocol.Lyrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

private sealed interface LyricRow { val line: Int; val id: Int }
private data class LineRow(override val line: Int) : LyricRow { override val id get() = line * 2 + 1 }
private data class DotsRow(override val line: Int) : LyricRow { override val id get() = line * 2 }

/** The line to show: the one being sung, or the next one during a short break. */
fun Lyrics.focusIndex(t: Double): Int {
    val i = lineIndex(t + 0.25) ?: return 0
    return if (t > lines[i].end + 0.4 && i + 1 < lines.size) i + 1 else i
}

private fun Lyrics.breakBetween(a: Int, b: Int) = a != b && (min(a, b) + 1..max(a, b)).any { hasBreak(it) }

/**
 * Apple Music style scrolling lyrics: the sung line stays at the same height and the column glides up to it
 * in a short staggered wave; neighbours are smaller, dimmer and blurred; a long silence scrolls in the dots alone.
 */
@Composable
fun ScrollingLyrics(
    l: Lyrics,
    pos: Double,
    size: Float,
    voiceOn: Boolean,
    modifier: Modifier = Modifier,
    before: Int = 1,
    after: Int = 2,
    faded: (LyricLine) -> Boolean = { false },
) {
    val lines = l.lines
    if (lines.isEmpty()) return
    val focus = l.focusIndex(pos)
    val pause = l.breakProgress(pos)
    val waiting = pause == null && pos < lines[focus].start - 0.2
    val rows = (max(0, focus - before - 2)..min(lines.size - 1, focus + after + 2)).flatMap {
        if (l.hasBreak(it)) listOf(DotsRow(it), LineRow(it)) else listOf(LineRow(it))
    }
    val focusRow: LyricRow = if (pause != null && DotsRow(focus) in rows) DotsRow(focus) else LineRow(focus)
    val fpos = rows.indexOf(focusRow).coerceAtLeast(0)
    val heights = remember(l) { mutableStateMapOf<Int, Int>() }
    val density = LocalDensity.current
    val big = LyricStyle.copy(fontSize = size.sp, lineHeight = (size * 1.22f).sp, textAlign = TextAlign.Center)

    BoxWithConstraints(
        modifier.fillMaxSize().clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.1f to Color.Black, 0.9f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    ) {
        val boxH = constraints.maxHeight.toFloat()
        val gap = with(density) { (size * 0.32f).sp.toPx() }
        val fallback = with(density) { (size * 1.3f).sp.toPx() }
        val scales = rows.map { if (it == focusRow) (if (waiting) 0.9f else 1f) else 0.7f }
        fun h(k: Int) = (heights[rows[k].id]?.toFloat() ?: fallback) * scales[k]
        val tops = FloatArray(rows.size)
        tops[fpos] = boxH * 0.44f - h(fpos) / 2
        for (k in fpos + 1 until rows.size) tops[k] = tops[k - 1] + h(k - 1) + gap
        for (k in fpos - 1 downTo 0) tops[k] = tops[k + 1] - gap - h(k)

        rows.forEachIndexed { k, row ->
            key(row.id) {
                val d = row.line - focus
                val isFocus = row == focusRow
                val line = lines[row.line]
                val visible = when {
                    focusRow is DotsRow -> isFocus
                    row is DotsRow -> false
                    else -> d in -before..after && !l.breakBetween(row.line, focus)
                }
                val targetAlpha = when {
                    !visible -> 0f
                    isFocus -> if (waiting) 0.8f else 1f
                    d > 0 -> max(0.2f, 0.6f - (d - 1) * 0.18f)
                    else -> max(0.15f, 0.42f - (-d - 1) * 0.15f)
                } * if (faded(line)) 0.35f else 1f
                val y = remember { Animatable(tops[k]) }
                val sc = remember { Animatable(scales[k]) }
                val alpha = remember { Animatable(0f) }
                LaunchedEffect(tops[k], scales[k]) {
                    delay(max(0, d) * 60L)
                    launch { sc.animateTo(scales[k], spring(dampingRatio = 0.86f, stiffness = 90f)) }
                    y.animateTo(tops[k], spring(dampingRatio = 0.86f, stiffness = 90f))
                }
                LaunchedEffect(targetAlpha) { alpha.animateTo(targetAlpha, tween(450)) }
                val blur by animateDpAsState(if (isFocus) 0.dp else (2 + 2 * (max(1, kotlin.math.abs(d)) - 1)).coerceAtMost(8).dp, tween(500), label = "blur")
                Box(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { heights[row.id] = it.height }
                        .graphicsLayer {
                            translationY = y.value
                            scaleX = sc.value; scaleY = sc.value
                            this.alpha = alpha.value
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                        .blur(blur),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (row is DotsRow) PauseDots(if (isFocus) pause ?: 0.0 else 0.0, (size * 0.6f).toInt())
                    else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val voice = voiceColor(l, line, voiceOn)
                        Text(
                            if (isFocus && !waiting && !faded(line)) karaoke(line, pos, voice) else buildAnnotatedString { append(line.text) },
                            style = big, color = voice ?: Color.White, modifier = Modifier.fillMaxWidth(),
                        )
                        if (isFocus) {
                            val small = big.copy(fontSize = (size * 0.55f).sp, lineHeight = (size * 0.7f).sp)
                            line.romanization?.let { Text(it, style = small, color = Ember.text.copy(alpha = 0.75f)) }
                            line.translation?.let { Text(it, style = small.copy(fontStyle = FontStyle.Italic), color = Ember.accentSoft) }
                        }
                    }
                }
            }
        }
    }
}
