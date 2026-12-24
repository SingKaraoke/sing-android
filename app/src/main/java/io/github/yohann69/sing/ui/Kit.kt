package io.github.yohann69.sing.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.transformed
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.tr
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

// MARK: Shapes

private fun Path.addCubics(cubics: List<Cubic>, w: Float, h: Float) {
    cubics.forEachIndexed { i, c ->
        if (i == 0) moveTo(c.anchor0X * w, c.anchor0Y * h)
        cubicTo(c.control0X * w, c.control0Y * h, c.control1X * w, c.control1Y * h, c.anchor1X * w, c.anchor1Y * h)
    }
    close()
}

class PolyShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Generic(Path().apply { addCubics(polygon.cubics, size.width, size.height) })
}

private fun star(points: Int, inner: Float, round: Float, turn: Float = 0f) =
    RoundedPolygon.star(points, innerRadius = inner, rounding = CornerRounding(round)).let { if (turn == 0f) it else it.transformed { x, y -> val a = turn * kotlin.math.PI.toFloat() / 180f; TransformResult(x * kotlin.math.cos(a) - y * kotlin.math.sin(a), x * kotlin.math.sin(a) + y * kotlin.math.cos(a)) } }.normalized()

private val discForm = RoundedPolygon.circle(9).normalized()
private val cookieForm = star(9, 0.82f, 0.5f)

object Forms {
    val cookie = PolyShape(cookieForm)
    val cookie12 = PolyShape(star(12, 0.86f, 0.5f))
    val clover = PolyShape(star(4, 0.52f, 0.46f, 45f))
    val clover8 = PolyShape(star(8, 0.72f, 0.4f))
    val sunny = PolyShape(star(8, 0.8f, 0.15f))
    val burst = PolyShape(star(12, 0.76f, 0.06f))
    val flower = PolyShape(star(6, 0.62f, 0.42f))
    val gem = PolyShape(RoundedPolygon(6, rounding = CornerRounding(0.25f)).normalized())
    val pentagon = PolyShape(RoundedPolygon(5, rounding = CornerRounding(0.35f)).normalized())
    val square = PolyShape(star(4, 0.72f, 0.4f, 45f))
    val hexa = PolyShape(star(5, 0.72f, 0.45f, -90f))
    /** Everyone keeps the same shape everywhere, so people are told apart by more than their colour. */
    private val people = listOf(cookie, clover, sunny, pentagon, flower, square, burst, gem, clover8, hexa)
    fun of(id: Long) = people[(id % people.size).toInt().let { if (it < 0) it + people.size else it }]
}

// MARK: Backdrop

/** Wide flat arches, the show's set. [bright] for the openings, tone on tone behind content. Static: it costs nothing to keep on screen. */
@Composable
fun ShowBackdrop(modifier: Modifier = Modifier, bright: Boolean = false, corner: Offset = Offset(1f, 1f), shift: () -> Float = { 0f }) {
    Box(modifier.fillMaxSize().background(Show.night).drawBehind { arches(bright, Offset(size.width * (corner.x + shift()), size.height * corner.y), if (bright) 0.62f else 0.95f) })
}

private val quiet = listOf(Color(0xFF16392F), Color(0xFF12312B), Color(0xFF173B32), Color(0xFF12312B), Color(0xFF184036))
private val loud = listOf(Show.tangerine, Show.butter, Show.mint, Show.lilac, Show.cream)

fun DrawScope.arches(bright: Boolean, at: Offset, reach: Float, colors: List<Color> = if (bright) loud else quiet) {
    val r = size.height * reach
    val band = r / (colors.size + 1.6f)
    colors.forEachIndexed { i, c -> drawCircle(c, r - band * i, at) }
    drawCircle(Show.night, r - band * colors.size, at)
}

// MARK: Touch

/** The one press feel of the app: the block sinks a little and springs back, with a light tick. */
fun Modifier.press(enabled: Boolean = true, onLongClick: (() -> Unit)? = null, depth: Float = 0.96f, role: Role? = Role.Button, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val s = animateFloatAsState(if (pressed) depth else 1f, spring(0.5f, 900f), label = "press")
    graphicsLayer { scaleX = s.value; scaleY = s.value }
        .combinedClickable(source, null, enabled, role = role, onLongClick = onLongClick) { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
}

// MARK: Blocks

/** A flat panel. */
@Composable
fun Block(modifier: Modifier = Modifier, color: Color = Show.panel, corner: Dp = 32.dp, padding: Dp = 20.dp, content: @Composable BoxScope.() -> Unit) {
    val ink = if (color.luminance() > 0.3f) Show.ink else Show.cream
    CompositionLocalProvider(LocalContentColor provides ink) { Box(modifier.clip(RoundedCornerShape(corner)).background(color).padding(padding), content = content) }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Block(modifier) { content() }

/** The next thing to do, in the room's colour. */
@Composable
fun BigButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, height: Dp = 64.dp, color: Color = accent, enabled: Boolean = true, onClick: () -> Unit) {
    val ink = if (color.luminance() > 0.3f) Show.ink else Show.cream
    Row(modifier.height(height).press(enabled, onClick = onClick).clip(RoundedCornerShape(50)).background(if (enabled) color else Show.raised).padding(horizontal = height * 0.4f),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val c = if (enabled) ink else Show.muted.copy(alpha = 0.6f)
        icon?.let { Icon(it, null, Modifier.size(height * 0.4f), tint = c); Spacer(Modifier.width(10.dp)) }
        Text(text, color = c, fontFamily = FlexWide, fontWeight = FontWeight(800), fontSize = (height.value * 0.29f).coerceIn(16f, 32f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A quieter action. */
@Composable
fun SoftButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, height: Dp = 52.dp, tint: Color = Show.cream, enabled: Boolean = true, onClick: () -> Unit) {
    Row(modifier.height(height).press(enabled, onClick = onClick).clip(RoundedCornerShape(50)).background(Show.raised).padding(horizontal = height * 0.38f),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val c = if (enabled) tint else Show.muted.copy(alpha = 0.5f)
        icon?.let { Icon(it, null, Modifier.size(height * 0.42f), tint = c); Spacer(Modifier.width(8.dp)) }
        Text(text, color = c, fontWeight = FontWeight.Bold, fontSize = (height.value * 0.32f).coerceIn(15f, 22f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 56.dp, color: Color = Show.raised, enabled: Boolean = true, onClick: () -> Unit) {
    val ink = if (color.luminance() > 0.3f) Show.ink else Show.cream
    Box(modifier.size(size).press(enabled, depth = 0.88f, onClick = onClick).clip(CircleShape).background(color).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.48f), tint = if (enabled) ink else ink.copy(alpha = 0.4f))
    }
}

/** An on/off pill: filled with the room's colour when on. */
@Composable
fun Chip(label: String, on: Boolean, icon: ImageVector? = null, modifier: Modifier = Modifier, color: Color = accent, enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) color else Show.raised, label = "chip")
    val ink = if (on) Show.ink else Show.cream
    Row(modifier.height(48.dp).press(enabled, onClick = onClick).clip(RoundedCornerShape(if (on) 16.dp else 24.dp)).background(bg).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) ink else ink.copy(alpha = 0.45f)) {
            leading?.invoke()
            icon?.let { Icon(it, null, Modifier.size(20.dp)) }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            trailing?.invoke()
        }
    }
}

/** A row of exclusive choices with one sliding block. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, height: Dp = 56.dp, color: Color = accent, onPick: (T) -> Unit) {
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val x by animateFloatAsState(index.toFloat(), spring(0.75f, 500f), label = "seg")
    Row(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(Show.deep).drawBehind {
        val p = 5.dp.toPx(); val w = (size.width - 2 * p) / options.size
        drawRoundRect(color, Offset(p + w * x, p), Size(w, size.height - 2 * p), CornerRadius((size.height - 2 * p) / 2))
    }.padding(5.dp)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(Modifier.weight(1f).fillMaxHeight().press(role = Role.Tab) { onPick(v) }, contentAlignment = Alignment.Center) {
                Text(label, color = if (on) Show.ink else Show.cream, fontWeight = FontWeight.ExtraBold, fontSize = (height.value * 0.31f).coerceIn(14f, 20f).sp, maxLines = 1)
            }
        }
    }
}

/**
 * The app's one slider: a thick bar to grab anywhere. It follows the finger at once, sends the value while it moves
 * (at most every 150 ms) and does not jump back while the Mac answers.
 */
@Composable
fun ShowSlider(value: Float, modifier: Modifier = Modifier, range: ClosedFloatingPointRange<Float> = 0f..1f, height: Dp = 48.dp, color: Color = accent, enabled: Boolean = true, step: Float = 0f, label: String = "",
               live: Boolean = true, onMove: (Float) -> Unit = {}, onChange: (Float) -> Unit) {
    var local by remember { mutableStateOf<Float?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val change by rememberUpdatedState(onChange)
    val move by rememberUpdatedState(onMove)
    LaunchedEffect(value, dragging, local) { if (!dragging && local != null) { if (abs(value - local!!) > (range.endInclusive - range.start) * 0.005f) delay(1200); local = null } }
    LaunchedEffect(dragging) { if (dragging && live) { var sent = local; while (true) { delay(150); local?.let { if (it != sent) { sent = it; change(it) } } } } }
    val v = (local ?: value).coerceIn(range.start, range.endInclusive)
    val haptic = LocalHapticFeedback.current
    Box(modifier.height(height).fillMaxWidth()
        .semantics { contentDescription = label; progressBarRangeInfo = ProgressBarRangeInfo(v, range); setProgress { change(it.coerceIn(range.start, range.endInclusive)); true } }
        .then(if (enabled) Modifier.pointerInput(range, step) {
            fun at(x: Float): Float {
                val inset = size.height * 0.35f
                val raw = range.start + ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f) * (range.endInclusive - range.start)
                return if (step > 0f) ((raw - range.start) / step).roundToInt() * step + range.start else raw
            }
            fun set(x: Float) {
                val n = at(x)
                if (n != local) { if (step > 0f || n == range.start || n == range.endInclusive) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); local = n; move(n) }
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                if (drag != null) {
                    dragging = true; set(drag.position.x)
                    horizontalDrag(drag.id) { it.consume(); set(it.position.x) }
                    dragging = false; local?.let(change)
                } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) { set(down.position.x); local?.let(change) }
            }
        } else Modifier)
        .drawBehind {
            val track = size.height * 0.7f; val top = (size.height - track) / 2; val r = CornerRadius(track / 2)
            val inset = size.height * 0.35f
            val f = (v - range.start) / (range.endInclusive - range.start)
            val zero = if (range.start < 0) -range.start / (range.endInclusive - range.start) else 0f
            val x = inset + f * (size.width - 2 * inset)
            drawRoundRect(Show.deep, Offset(0f, top), Size(size.width, track), r)
            val c = if (enabled) color else Show.line
            if (zero > 0f) {
                val z = inset + zero * (size.width - 2 * inset)
                drawRoundRect(c, Offset(minOf(x, z), top), Size(abs(x - z).coerceAtLeast(2f), track), CornerRadius(6f))
                drawCircle(Show.line, 3.dp.toPx(), Offset(z, size.height / 2))
            } else if (f > 0.004f) drawRoundRect(c, Offset(0f, top), Size(x + inset * 0.9f, track), r)
            drawRoundRect(if (enabled) Show.cream else Show.muted, Offset(x - 4.dp.toPx(), 0f), Size(8.dp.toPx(), size.height), CornerRadius(4.dp.toPx()))
        })
}

/** A flat progress or level bar. */
@Composable
fun FlatBar(fraction: () -> Float, modifier: Modifier = Modifier, height: Dp = 14.dp, color: Color = accent, track: Color = Show.deep) =
    Box(modifier.fillMaxWidth().height(height).drawBehind {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val f = fraction().coerceIn(0f, 1f)
        if (f > 0f) drawRoundRect(color, size = Size((size.width * f).coerceAtLeast(size.height), size.height), cornerRadius = r)
    })

// MARK: Rows

@Composable
fun ToggleRow(label: String, value: Boolean, modifier: Modifier = Modifier, detail: String? = null, icon: ImageVector? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(value, remember { MutableInteractionSource() }, null, enabled, Role.Switch, onChange).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, null, Modifier.padding(end = 14.dp).size(26.dp), tint = accent) }
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Show.muted) }
        }
        Switch(value, null, enabled = enabled, thumbContent = if (value) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null,
            colors = SwitchDefaults.colors(checkedThumbColor = Show.ink, checkedIconColor = accent, checkedTrackColor = accent, uncheckedTrackColor = Show.deep, uncheckedBorderColor = Show.line, uncheckedThumbColor = Show.muted))
    }
}

/** One item in a list: a flat row that sinks when touched. */
@Composable
fun ItemRow(title: String, modifier: Modifier = Modifier, detail: String? = null, color: Color = Color.Transparent, leading: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val ink = if (color.alpha > 0.5f && color.luminance() > 0.3f) Show.ink else Show.cream
    CompositionLocalProvider(LocalContentColor provides ink) {
        Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.press(depth = 0.98f, onClick = onClick) else Modifier).clip(RoundedCornerShape(22.dp)).background(color).heightIn(min = 64.dp)
            .padding(horizontal = if (color == Color.Transparent) 0.dp else 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.let { it(); Spacer(Modifier.width(14.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (ink == Show.ink) ink.copy(alpha = 0.75f) else Show.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            trailing?.let { Spacer(Modifier.width(10.dp)); it() }
        }
    }
}

@Composable
fun Heading(t: String, icon: ImageVector? = null, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) =
    Row(modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Box(Modifier.size(40.dp).background(accent, Forms.cookie), contentAlignment = Alignment.Center) { Icon(it, null, Modifier.size(22.dp), tint = Show.ink) }; Spacer(Modifier.width(12.dp)) }
        Text(t, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
    }

/** Titles at the top of a full page over the stage: settings, stats. */
@Composable
fun PageTitle(t: String, close: (() -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t, Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.invoke(this)
        close?.let { Spacer(Modifier.width(12.dp)); RoundButton(Icons.Rounded.Close, tr("Close"), onClick = it) }
    }

// MARK: People

/** A person: their colour, their emoji or initial, and their own shape. */
@Composable
fun Face(name: String, emoji: String?, color: Color, size: Dp, modifier: Modifier = Modifier, seed: Long = name.hashCode().toLong()) =
    Box(modifier.size(size).background(color, Forms.of(seed)), contentAlignment = Alignment.Center) {
        Text(emoji ?: name.take(1).uppercase(), style = TextStyle(fontFamily = FlexWide, fontWeight = FontWeight.Black, fontSize = (size.value * if (emoji != null) 0.46f else 0.42f).sp, color = Show.ink, textAlign = TextAlign.Center), maxLines = 1)
    }

@Composable
fun Face(s: Singer, size: Int, modifier: Modifier = Modifier) = Face(s.name, s.emoji, hexColor(s.colorHex), size.dp, modifier, s.id)

/** Several singers, slightly overlapping. */
@Composable
fun Faces(list: List<Singer>, size: Int) = Row(horizontalArrangement = Arrangement.spacedBy((-size * 0.22f).dp)) { list.take(4).forEach { Face(it, size) } }

// MARK: Play

/** Play and pause: a round button at rest, a turning cookie while the song runs. */
@Composable
fun PlayCookie(playing: Boolean, size: Dp, color: Color = accent, enabled: Boolean = true, label: String, onClick: () -> Unit) {
    val morph = remember { Morph(discForm, cookieForm) }
    val p = animateFloatAsState(if (playing) 1f else 0f, spring(0.5f, 200f), label = "morph")
    var turn by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) { if (playing) { var last = 0L; while (true) withFrameNanos { if (last != 0L) turn = (turn + (it - last) / 1e9f * 18f) % 360f; last = it } } }
    val path = remember { Path() }
    Box(Modifier.size(size).press(enabled, depth = 0.86f, onClick = onClick).semantics { contentDescription = label }.drawBehind {
        path.rewind(); path.addCubics(morph.asCubics(p.value.coerceIn(0f, 1f)), this.size.width, this.size.height)
        withTransform({ rotate(turn) }) { drawPath(path, if (enabled) color else Show.raised) }
    }, contentAlignment = Alignment.Center) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, Modifier.size(size * 0.46f), tint = Show.ink)
    }
}

/** Waiting: a small cookie that turns by jerks. */
@Composable
fun Loading(modifier: Modifier = Modifier, size: Dp = 40.dp, color: Color = accent) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "wait").animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100)), label = "turn")
    Box(modifier.size(size).graphicsLayer { rotationZ = t.value }.background(color, Forms.clover))
}

/** A short message at the top, in every mode. */
@Composable
fun BoxScope.ToastPill(text: String?, color: Color = Show.cream, top: Dp = 16.dp) {
    var last by remember { mutableStateOf("") }
    LaunchedEffect(text) { if (text != null) last = text }
    AnimatedVisibility(text != null, Modifier.align(Alignment.TopCenter), enter = androidx.compose.animation.slideInVertically(spring(0.6f, 400f)) { -it * 2 }, exit = androidx.compose.animation.slideOutVertically { -it * 2 }) {
        Text(text ?: last, Modifier.padding(top = top, start = 24.dp, end = 24.dp).clip(RoundedCornerShape(50)).background(color).padding(horizontal = 28.dp, vertical = 16.dp),
            color = Show.ink, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
