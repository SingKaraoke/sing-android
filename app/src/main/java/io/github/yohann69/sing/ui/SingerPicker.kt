package io.github.yohann69.sing.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.tr
import kotlinx.coroutines.delay

private val emojis = listOf("🎤", "🎸", "🦄", "🔥", "🌟", "🐱", "🦊", "🐼", "👑", "🎧", "💃", "🕺", "🌈", "🍕", "🚀", "😎")
private val colors = listOf("#FF8A3D", "#7BE07B", "#FFC145", "#B28DFF", "#FF5E3A", "#C6F06B", "#E8D44D", "#C08A5E", "#5EC8C0", "#FF7AA8")

/** Big avatar cards for picking who sings on this device, and a card to add someone new. */
@Composable
fun SingerPicker(vm: PadViewModel, dismiss: () -> Unit) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var creating by remember { mutableStateOf(state.singers.isEmpty()) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideSystemBars()
        Box(Modifier.fillMaxSize().background(Ember.background.copy(alpha = 0.96f))) {
            BlobBackground(null)
            Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Who's singing?"), fontSize = 40.sp, fontWeight = FontWeight.Black)
                        Text(tr("Pick yourself: your songs, scores and voice settings follow you."), color = Ember.text.copy(alpha = 0.7f))
                    }
                    FilledTonalIconButton(dismiss, Modifier.size(56.dp)) { Icon(Icons.Rounded.Close, tr("Close")) }
                }
                Spacer(Modifier.height(20.dp))
                LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        AnimatedVisibility(creating, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            NewSingerCard(vm) { creating = false; dismiss() }
                        }
                    }
                    itemsIndexed(state.singers, key = { _, s -> s.id }) { i, s ->
                        AvatarCard(s, s.id == me, i) {
                            vm.choose(s)
                            if (s.prefs?.hasPIN != true || vm.isHost) dismiss()
                        }
                    }
                    if (!creating) item { NewCard { creating = true } }
                }
            }
        }
    }
}

@Composable
private fun Appear(index: Int, content: @Composable (Float) -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(40L * index.coerceAtMost(12)); a.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
    content(a.value)
}

@Composable
private fun AvatarCard(s: Singer, current: Boolean, index: Int, onClick: () -> Unit) = Appear(index) { t ->
    val c = hexColor(s.colorHex)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (current) 1.04f else 1f, label = "scale")
    Column(
        Modifier.graphicsLayer { alpha = t; scaleX = scale * (0.8f + 0.2f * t); scaleY = scaleX; translationY = (1 - t) * 40f }
            .clip(RoundedCornerShape(28.dp))
            .background(if (current) c.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(if (current) BorderStroke(3.dp, c) else BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 22.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) {
                Text(s.emoji ?: s.name.take(1).uppercase(), fontSize = if (s.emoji != null) 46.sp else 40.sp, fontWeight = FontWeight.Black, color = Color(0xFF1A120E))
            }
            if (s.prefs?.hasPIN == true) Box(Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(Color(0xFF2A1E18)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, tr("PIN"), Modifier.size(16.dp))
            }
            if (current) Box(Modifier.align(Alignment.TopEnd).size(30.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = Color(0xFF1A120E))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(s.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (current) tr("That's me") else if (s.isGuest == true) tr("Guest") else " ", style = MaterialTheme.typography.labelMedium, color = if (current) c else Ember.text.copy(alpha = 0.6f))
    }
}

@Composable
private fun NewCard(onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(28.dp)).border(BorderStroke(2.dp, Ember.accentSoft.copy(alpha = 0.6f)), RoundedCornerShape(28.dp))
            .clickable(onClick = onClick).padding(vertical = 22.dp, horizontal = 12.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(Ember.accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, Modifier.size(44.dp), tint = Ember.accentSoft) }
        Spacer(Modifier.height(12.dp))
        Text(tr("New singer"), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ember.accentSoft)
        Text(" ", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun NewSingerCard(vm: PadViewModel, done: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(emojis.random()) }
    var color by remember { mutableStateOf(colors.random()) }
    var error by remember { mutableStateOf<String?>(null) }
    val c = hexColor(color)
    val avatar = @Composable {
        Box(Modifier.size(120.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 60.sp) }
    }
    val fields = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it; error = null }, Modifier.fillMaxWidth(), label = { Text(tr("Name")) }, singleLine = true, isError = error != null, supportingText = error?.let { { Text(it) } })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(emojis) { e ->
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (e == emoji) c.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.06f)).clickable { emoji = e }, contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                items(colors) { h ->
                    val on = h == color
                    Box(Modifier.size(if (on) 36.dp else 30.dp).clip(CircleShape).background(hexColor(h)).then(if (on) Modifier.border(3.dp, Color.White, CircleShape) else Modifier).clickable { color = h })
                }
            }
        }
    }
    val create = @Composable {
        Button({ vm.createSinger(name.trim(), emoji, color) { e -> if (e == null) done() else error = e } }, Modifier.height(56.dp), enabled = name.isNotBlank()) {
            Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(6.dp)); Text(tr("That's me"))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.07f)).padding(20.dp)) {
        if (maxWidth < 600.dp) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) { avatar(); fields(Modifier.fillMaxWidth()); create() }
        else Row(verticalAlignment = Alignment.CenterVertically) { avatar(); Spacer(Modifier.width(24.dp)); fields(Modifier.weight(1f)); Spacer(Modifier.width(20.dp)); create() }
    }
}
