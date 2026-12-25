package io.github.yohann69.sing.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.R

/**
 * One look for every mode: a variety show's stage. A pine-green night, flat blocks of tangerine, butter, mint and
 * lilac with dark ink on them, extra-wide headlines and playful shapes. No glow, no glass, no gradient.
 */
object Show {
    val night = Color(0xFF12312B)
    val deep = Color(0xFF0C241F)
    val panel = Color(0xFF1B433B)
    val raised = Color(0xFF28594E)
    val line = Color(0xFF3E7466)
    val cream = Color(0xFFFFF3DC)
    val muted = Color(0xFFB9D0C5)
    val ink = Color(0xFF10261F)

    val tangerine = Color(0xFFFF8148)
    val butter = Color(0xFFFFCB47)
    val mint = Color(0xFF7EE0A1)
    val lilac = Color(0xFFC7A6FF)
    val brick = Color(0xFFFF6652)

    /** Points and scores are always butter, right is always mint, wrong is always brick. */
    val score = butter
    val right = mint
    val wrong = brick

    val blocks = listOf(tangerine, butter, mint, lilac, cream)
}

/** Each part of the app has its own colour; everything else about it is shared. */
enum class Room(val accent: Color) { Stage(Show.tangerine), Search(Show.butter), Tonight(Show.mint), Stats(Show.tangerine), Quiz(Show.lilac), Settings(Show.cream), Games(Show.mint) }

private fun flex(weight: Int, width: Float, real: Int = weight) =
    Font(R.font.roboto_flex, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(real), FontVariation.width(width)))

val Flex = FontFamily((400..900 step 100).map { flex(it, 100f) })
/** The show's voice: headlines, numbers, buttons. */
val FlexWide = FontFamily(flex(700, 122f), flex(800, 126f), flex(900, 134f, 1000))
val FlexLyric = FontFamily(flex(800, 108f, 820))

val accent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary

private fun scheme(a: Color) = darkColorScheme(
    primary = a, onPrimary = Show.ink,
    primaryContainer = a.copy(alpha = 0.26f).compositeOver(Show.panel), onPrimaryContainer = Show.cream,
    secondary = a, onSecondary = Show.ink, secondaryContainer = Show.raised, onSecondaryContainer = Show.cream,
    tertiary = Show.butter, onTertiary = Show.ink, tertiaryContainer = Show.raised, onTertiaryContainer = Show.cream,
    background = Show.night, onBackground = Show.cream, surface = Show.panel, onSurface = Show.cream,
    surfaceVariant = Show.raised, onSurfaceVariant = Show.muted, surfaceTint = Color.Transparent,
    surfaceContainerLowest = Show.deep, surfaceContainerLow = Show.panel, surfaceContainer = Show.panel, surfaceContainerHigh = Show.panel, surfaceContainerHighest = Show.raised,
    outline = Show.line, outlineVariant = Show.line, error = Show.brick, onError = Show.ink, errorContainer = Show.brick, onErrorContainer = Show.ink,
    inverseSurface = Show.cream, inverseOnSurface = Show.ink, scrim = Color.Black,
)

private val schemes = Room.entries.associateWith { scheme(it.accent) }

private fun type(k: Float): Typography {
    fun wide(size: Float, w: Int = 900) = TextStyle(fontFamily = FlexWide, fontWeight = FontWeight(w), fontSize = (size * k).sp, lineHeight = (size * k * 1.12f).sp, letterSpacing = (-0.01 * size * k).sp)
    fun text(size: Float, w: Int) = TextStyle(fontFamily = Flex, fontWeight = FontWeight(w), fontSize = (size * k).sp, lineHeight = (size * k * 1.32f).sp)
    return Typography(
        displayLarge = wide(88f), displayMedium = wide(64f), displaySmall = wide(46f),
        headlineLarge = wide(38f), headlineMedium = wide(32f), headlineSmall = wide(26f),
        titleLarge = wide(22f, 800), titleMedium = wide(18f, 800), titleSmall = text(16f, 700),
        bodyLarge = text(18f, 500), bodyMedium = text(16f, 500), bodySmall = text(15f, 500),
        labelLarge = text(16f, 700), labelMedium = text(14f, 600), labelSmall = text(13f, 600),
    )
}

private val tabletType = type(1f)
private val phoneType = type(0.86f)

@Composable
fun SingTheme(room: Room = Room.Stage, content: @Composable () -> Unit) {
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    MaterialTheme(
        colorScheme = schemes.getValue(room),
        shapes = Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(16.dp), RoundedCornerShape(24.dp), RoundedCornerShape(32.dp), RoundedCornerShape(40.dp)),
        typography = if (tablet) tabletType else phoneType,
    ) {
        CompositionLocalProvider(LocalContentColor provides Show.cream, LocalTextStyle provides MaterialTheme.typography.bodyLarge, content = content)
    }
}

/** A landscape tablet, or a phone. */
val isWide: Boolean @Composable @ReadOnlyComposable get() = LocalConfiguration.current.let { it.screenWidthDp >= 840 && it.screenHeightDp >= 560 }

fun hexColor(hex: String?): Color {
    val s = hex?.removePrefix("#") ?: return Show.tangerine
    val v = s.toLongOrNull(16) ?: return Show.tangerine
    return if (s.length == 8) Color((v and 0xFF) shl 24 or (v shr 8)) else Color(0xFF000000 or v)
}

/** Dialogs and sheets get their own window, which shows the system bars again unless told not to. */
@Composable
fun HideSystemBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = generateSequence(view.parent) { it.parent }.filterIsInstance<androidx.compose.ui.window.DialogWindowProvider>().firstOrNull()?.window
        if (window != null) androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {}
    }
}

/** Two fingers pinch the lyrics bigger or smaller; one finger passes through to the pager and swipes; a double tap resets. */
fun Modifier.pinchLyrics(vm: io.github.yohann69.sing.PadViewModel): Modifier = this
    .pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val e = awaitPointerEvent()
                if (e.changes.count { it.pressed } >= 2) {
                    val z = e.calculateZoom()
                    if (z != 1f) vm.setLyricScale(vm.lyricScale.value * z)
                    e.changes.forEach { it.consume() }
                }
            } while (e.changes.any { it.pressed })
        }
    }
    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { vm.setLyricScale(1f) }) }
