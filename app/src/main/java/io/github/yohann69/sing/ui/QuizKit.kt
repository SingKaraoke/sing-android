package io.github.yohann69.sing.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * The quiz's game-show kit for a landscape tablet: a living stage behind everything, frosted glass panels, a large
 * type scale (nothing under 20 sp), and big pill and round controls (64 dp and more).
 */
object QType {
    val display = TextStyle(fontSize = 88.sp, lineHeight = 92.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp, color = Color.White)
    val headline = TextStyle(fontSize = 57.sp, lineHeight = 62.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp, color = Color.White)
    val title = TextStyle(fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Black, color = Color.White)
    val subtitle = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = Color.White)
    val body = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.78f))
    val label = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = QuizLook.gold)
    val number = TextStyle(fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black, color = Color.White)
}

object QSpace {
    val margin = 48.dp
    val gutter = 24.dp
    val rail = 404.dp
    val corner = 32.dp
}

val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

/** Gold to amber, the one colour of "go". */
val GoldBrush = Brush.linearGradient(listOf(Color(0xFFFFD873), QuizLook.gold, Color(0xFFF08A2A)))

fun Color.dim(a: Float) = copy(alpha = a)

/**
 * The stage at night: deep aubergine above, an amber glow on the floor, four spotlights sweeping slowly.
 * `glow` tints the floor with the singer on stage.
 */
@Composable
fun StageBackdrop(modifier: Modifier = Modifier, glow: Color = QuizLook.amber, beams: Boolean = true) {
    val glowColor by animateColorAsState(glow, tween(900), label = "glow")
    val t by rememberInfiniteTransition(label = "stage").animateFloat(0f, 6.2832f, infiniteRepeatable(tween(36_000, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(0f to Color(0xFF2C0F35), 0.55f to Color(0xFF14081A), 1f to Color(0xFF2A1408)))
        // Floor glow, breathing.
        val breathe = 0.85f + 0.15f * sin(t * 3f)
        drawRect(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.42f * breathe), glowColor.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 1.05f), radius = size.width * 0.62f))
        drawRect(Brush.radialGradient(listOf(Color(0xFF6B2A6E).copy(alpha = 0.35f), Color.Transparent),
            center = Offset(size.width * (0.15f + 0.05f * sin(t)), size.height * 0.1f), radius = size.width * 0.45f))
        if (beams) for (i in 0 until 4) {
            val origin = Offset(size.width * (0.12f + 0.25f * i), -size.height * 0.05f)
            val angle = sin(t * (1f + i * 0.17f) + i * 1.7f) * 0.32f
            val len = size.height * 1.25f
            val tip = Offset(origin.x + sin(angle) * len, origin.y + cos(angle) * len)
            val spread = size.width * 0.085f
            val path = Path().apply {
                moveTo(origin.x - 8f, origin.y); lineTo(origin.x + 8f, origin.y)
                lineTo(tip.x + spread, tip.y); lineTo(tip.x - spread, tip.y); close()
            }
            drawPath(path, Brush.linearGradient(listOf(Color(0xFFFFD9A0).copy(alpha = 0.13f), Color(0xFFFFB45A).copy(alpha = 0.05f), Color.Transparent), origin, tip))
        }
        // Vignette.
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), center = center, radius = size.maxDimension * 0.75f))
    }
}

/** A frosted glass panel: the stage blurred behind it, a soft sheen and a light rim. */
@Composable
fun Glass(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    strength: Float = 1f,
    corner: Dp = QSpace.corner,
    padding: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    val haze = LocalHaze.current
    Box(modifier
        .clip(shape)
        .then(if (haze != null) Modifier.hazeEffect(haze, HazeStyle(Color(0xFF1A0B1E).copy(alpha = 0.35f), HazeTint(tint.copy(alpha = 0.06f * strength)), blurRadius = 36.dp, noiseFactor = 0.08f)) else Modifier)
        .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.13f * strength), tint.copy(alpha = 0.045f * strength))))
        .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))), shape)
        .padding(padding), content = content)
}

@Composable
fun Eyebrow(text: String, color: Color = QuizLook.gold, modifier: Modifier = Modifier) =
    Text(text.uppercase(), modifier, style = QType.label.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)

/** The one obvious next action: a gold pill with a warm glow. */
@Composable
fun GoldPill(text: String, icon: ImageVector?, modifier: Modifier = Modifier, height: Dp = 96.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsStateCompat()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    val shape = RoundedCornerShape(50)
    Row(modifier.height(height).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.45f }
        .shadow(if (enabled) 28.dp else 0.dp, shape, ambientColor = QuizLook.gold, spotColor = QuizLook.gold)
        .clip(shape).background(if (enabled) GoldBrush else SolidColor(Color.White.copy(alpha = 0.14f)))
        .clickable(press, null, enabled = enabled, onClick = onClick).padding(horizontal = 36.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        val ink = if (enabled) Color(0xFF1B0D05) else Color.White.copy(alpha = 0.7f)
        icon?.let { Icon(it, null, Modifier.size(height * 0.36f), tint = ink); Spacer(Modifier.width(14.dp)) }
        Text(text, color = ink, fontSize = (height.value * 0.31f).coerceIn(22f, 36f).sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

/** A secondary action: an outlined glass pill. */
@Composable
fun GhostPill(text: String, icon: ImageVector?, modifier: Modifier = Modifier, height: Dp = 72.dp, color: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(modifier.height(height).graphicsLayer { alpha = if (enabled) 1f else 0.4f }.clip(shape).background(color.copy(alpha = 0.08f))
        .border(2.dp, color.copy(alpha = 0.55f), shape).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        icon?.let { Icon(it, null, Modifier.size(28.dp), tint = color); Spacer(Modifier.width(10.dp)) }
        Text(text, color = color, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

/** A round glass control with an optional caption under it. */
@Composable
fun RoundControl(icon: ImageVector, label: String?, modifier: Modifier = Modifier, size: Dp = 64.dp, color: Color = Color.White, active: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier.graphicsLayer { alpha = if (enabled) 1f else 0.4f }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).clip(CircleShape).background(if (active) color.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.10f))
            .border(1.5.dp, color.copy(alpha = if (active) 1f else 0.35f), CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(size * 0.46f), tint = if (active) Color(0xFF1B0D05) else color)
        }
        label?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

/** A large segmented choice: glass pills, the chosen one gold. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    Row(modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(50)).background(if (on) GoldBrush else SolidColor(Color.Transparent))
                .clickable { onPick(v) }, contentAlignment = Alignment.Center) {
                Text(label, color = if (on) Color(0xFF1B0D05) else Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
        }
    }
}

/** A big on/off switch drawn for the stage. */
@Composable
fun StageSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.6f), label = "sw")
    Box(Modifier.size(96.dp, 56.dp).clip(RoundedCornerShape(50)).background(if (on) GoldBrush else SolidColor(Color.White.copy(alpha = 0.16f))).clickable { onChange(!on) }.padding(6.dp)) {
        Box(Modifier.offset(x = 40.dp * x).size(44.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** A player's round avatar: their colour, their emoji or initial. */
@Composable
fun Avatar(name: String, emoji: String?, color: Color, size: Dp, modifier: Modifier = Modifier, ring: Boolean = false) {
    Box(modifier.size(size).then(if (ring) Modifier.border(4.dp, color, CircleShape).padding(7.dp) else Modifier).clip(CircleShape)
        .background(Brush.linearGradient(listOf(color, color.copy(red = color.red * 0.6f, green = color.green * 0.6f, blue = color.blue * 0.6f)))),
        contentAlignment = Alignment.Center) {
        Text(emoji ?: name.take(1).uppercase(), fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black, color = Color(0xFF1B0D05))
    }
}

/** Text that glows: a gradient fill and a soft halo, for the big numbers and titles of the show. */
fun glowStyle(base: TextStyle, color: Color = QuizLook.gold, dark: Boolean = false) = base.copy(
    brush = Brush.verticalGradient(listOf(Color.White, color, Color(0xFFFF7A2E))),
    shadow = if (dark) Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 6f), 28f) else Shadow(color.copy(alpha = 0.55f), Offset(0f, 4f), 36f),
)

/** A ring that fills while it is held; releases early cancel. */
@Composable
fun HoldRing(
    size: Dp,
    hold: Boolean,
    done: Boolean,
    color: Color = QuizLook.gold,
    millis: Int = 600,
    onDone: () -> Unit,
    content: @Composable BoxScope.(Float) -> Unit,
) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pulse by rememberInfiniteTransition(label = "hold").animateFloat(1f, 1.06f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "p")
    Box(Modifier.size(size).graphicsLayer { val s = if (done) 1f else pulse; scaleX = s; scaleY = s }
        .shadow(if (done) 0.dp else 30.dp, CircleShape, ambientColor = color, spotColor = color)
        .clip(CircleShape).background(if (done) SolidColor(color.copy(alpha = 0.3f)) else GoldBrush)
        .drawBehind {
            val w = 10.dp.toPx()
            drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(w, w), Size(this.size.width - 2 * w, this.size.height - 2 * w), style = Stroke(w))
            drawArc(Color.White, -90f, 360f * fill.value, false, Offset(w, w), Size(this.size.width - 2 * w, this.size.height - 2 * w), style = Stroke(w, cap = StrokeCap.Round))
        }
        .pointerInput(hold, done) {
            if (done) return@pointerInput
            detectTapGestures(onPress = {
                if (!hold) { onDone(); return@detectTapGestures }
                val job = scope.launch {
                    fill.animateTo(1f, tween(millis, easing = LinearEasing))
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onDone()
                }
                tryAwaitRelease()
                job.cancel()
                scope.launch { fill.animateTo(0f, tween(180)) }
            })
        }, contentAlignment = Alignment.Center) { content(fill.value) }
}

@Composable
private fun androidx.compose.foundation.interaction.InteractionSource.collectIsPressedAsStateCompat(): State<Boolean> {
    val pressed = remember { mutableStateOf(false) }
    LaunchedEffect(this) {
        val presses = mutableListOf<androidx.compose.foundation.interaction.PressInteraction.Press>()
        interactions.collect { i ->
            when (i) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> presses.add(i)
                is androidx.compose.foundation.interaction.PressInteraction.Release -> presses.remove(i.press)
                is androidx.compose.foundation.interaction.PressInteraction.Cancel -> presses.remove(i.press)
            }
            pressed.value = presses.isNotEmpty()
        }
    }
    return pressed
}

/** A thick stage slider: a glass track, a gold fill and a big thumb, 64 dp tall. */
@Composable
fun StageSlider(value: Float, modifier: Modifier = Modifier, onChange: (Float) -> Unit, onDone: () -> Unit) {
    var width by remember { mutableIntStateOf(1) }
    Box(modifier.height(64.dp).onSizeChanged { width = it.width.coerceAtLeast(1) }
        .pointerInput(Unit) {
            detectTapGestures(onPress = { o -> onChange((o.x / width).coerceIn(0f, 1f)); tryAwaitRelease(); onDone() })
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(onDragEnd = onDone) { change, _ -> onChange((change.position.x / width).coerceIn(0f, 1f)) }
        }, contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)))
        Box(Modifier.fillMaxWidth(value.coerceIn(0.001f, 1f)).height(20.dp).clip(RoundedCornerShape(50)).background(GoldBrush))
        val density = androidx.compose.ui.platform.LocalDensity.current
        Box(Modifier.offset(x = with(density) { (width * value).toDp() } - 26.dp).size(52.dp).shadow(10.dp, CircleShape, spotColor = QuizLook.gold).clip(CircleShape).background(Color.White))
    }
}


@Composable
fun Centered(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 3) =
    Text(text, modifier, style = style, textAlign = TextAlign.Center, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
