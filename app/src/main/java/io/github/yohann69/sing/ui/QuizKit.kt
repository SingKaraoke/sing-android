package io.github.yohann69.sing.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** The quiz is read from further away than the rest: the same voice, one size up, nothing under 18 sp. */
object QType {
    private fun wide(size: Int, w: Int = 900) = TextStyle(fontFamily = FlexWide, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = (size * 1.1f).sp, letterSpacing = (-0.012 * size).sp, color = Show.cream)
    val display = wide(82)
    val headline = wide(44)
    val title = wide(32)
    val subtitle = wide(24, 800)
    val body = TextStyle(fontFamily = Flex, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 27.sp, color = Show.muted)
    val number = wide(42)
}

object QSpace {
    val margin = 28.dp
    val gutter = 20.dp
    val rail = 380.dp
}

@Composable
fun Glass(modifier: Modifier = Modifier, color: Color = Show.panel, padding: Dp = 24.dp, corner: Dp = 36.dp, content: @Composable BoxScope.() -> Unit) = Block(modifier, color, corner, padding, content)

/** What this screen is about, as a flat label. */
@Composable
fun Eyebrow(text: String, color: Color = accent, modifier: Modifier = Modifier) = Text(text, modifier, color = color, fontFamily = Flex, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** A round control with an optional caption under it. */
@Composable
fun RoundControl(icon: ImageVector, label: String?, modifier: Modifier = Modifier, size: Dp = 64.dp, color: Color = Show.raised, enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RoundButton(icon, label.orEmpty(), size = size, color = color, enabled = enabled, onClick = onClick)
        label?.let { Text(it, Modifier.padding(top = 6.dp), color = Show.muted, fontFamily = Flex, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

/** Hold to confirm: a cookie whose ring fills; letting go early cancels. */
@Composable
fun HoldRing(size: Dp, hold: Boolean, done: Boolean, color: Color = accent, millis: Int = 600, onDone: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val finish by rememberUpdatedState(onDone)
    Box(Modifier.size(size).graphicsLayer { val s = 1f - 0.08f * fill.value; scaleX = s; scaleY = s }
        .drawWithContent {
            drawContent()
            val w = 12.dp.toPx()
            if (fill.value > 0f) drawArc(Show.cream, -90f, 360f * fill.value, false, Offset(w / 2, w / 2), Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        .pointerInput(hold, done) {
            if (done) return@pointerInput
            detectTapGestures(onPress = {
                if (!hold) { if (tryAwaitRelease()) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); finish() }; return@detectTapGestures }
                val job = scope.launch { fill.animateTo(1f, tween(millis, easing = LinearEasing)); haptic.performHapticFeedback(HapticFeedbackType.Confirm); finish() }
                tryAwaitRelease()
                job.cancel()
                scope.launch { fill.animateTo(0f, tween(160)) }
            })
        }.padding(8.dp).clip(if (done) CircleShape else Forms.cookie12).background(if (done) Show.raised else color), contentAlignment = Alignment.Center, content = content)
}
