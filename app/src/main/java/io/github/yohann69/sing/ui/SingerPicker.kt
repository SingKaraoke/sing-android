package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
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

private val emojis = listOf(
    "🎤", "🎸", "🎹", "🥁", "🎷", "🎺", "🎧", "🎶", "💃", "🕺", "🪩", "✨", "🌟", "🔥", "⚡", "🌈",
    "👑", "😎", "🤩", "🥳", "😈", "🤠", "🧚", "🦸", "🦄", "🐱", "🦊", "🐼", "🐯", "🦁", "🐸", "🐙",
    "🦋", "🐝", "🌵", "🌸", "🍕", "🍩", "🍓", "🥑", "🚀", "🛸", "💎", "🎈", "🍀", "🌙", "☀️", "❤️",
)
private val colors = listOf("#FF8A3D", "#7BE07B", "#FFC145", "#B28DFF", "#FF5E3A", "#C6F06B", "#E8D44D", "#C08A5E", "#5EC8C0", "#FF7AA8")

/** Big avatar cards for picking who sings on this device; a full editor to add someone or (hosts, long press) change them. */
@Composable
fun SingerPicker(vm: PadViewModel, create: Boolean = false, dismiss: () -> Unit) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var editing by remember { mutableStateOf<Editing?>(if (create || state.singers.isEmpty()) Editing(null) else null) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideSystemBars()
        Box(Modifier.fillMaxSize().background(Ember.background.copy(alpha = 0.96f))) {
            BlobBackground(null)
            AnimatedContent(editing, transitionSpec = {
                if (targetState != null) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            }, label = "editor") { e ->
                if (e != null) SingerEditor(vm, e.singer, close = { if (create) dismiss() else editing = null }, done = { if (e.singer == null) dismiss() else editing = null })
                else Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Who's singing?"), fontSize = 40.sp, fontWeight = FontWeight.Black)
                            Text(tr(if (vm.isHost) "Pick yourself. Hold a card to edit it." else "Pick yourself: your songs, scores and voice settings follow you."), color = Ember.text.copy(alpha = 0.7f))
                        }
                        FilledTonalIconButton(dismiss, Modifier.size(56.dp)) { Icon(Icons.Rounded.Close, tr("Close")) }
                    }
                    Spacer(Modifier.height(20.dp))
                    LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { NewCard { editing = Editing(null) } }
                        itemsIndexed(state.singers, key = { _, s -> s.id }) { i, s ->
                            AvatarCard(s, s.id == me, i + 1, onLongClick = if (vm.isHost) ({ editing = Editing(s) }) else null) {
                                vm.choose(s)
                                if (s.prefs?.hasPIN != true || vm.isHost) dismiss()
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Editing(val singer: Singer?)

@Composable
private fun Appear(index: Int, content: @Composable (Float) -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(40L * index.coerceAtMost(12)); a.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
    content(a.value)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AvatarCard(s: Singer, current: Boolean, index: Int, onLongClick: (() -> Unit)?, onClick: () -> Unit) = Appear(index) { t ->
    val c = hexColor(s.colorHex)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (current) 1.04f else 1f, label = "scale")
    Column(
        Modifier.graphicsLayer { alpha = t; scaleX = scale * (0.8f + 0.2f * t); scaleY = scaleX; translationY = (1 - t) * 40f }
            .clip(RoundedCornerShape(28.dp))
            .background(if (current) c.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(if (current) BorderStroke(3.dp, c) else BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(28.dp))
            .combinedClickable(onLongClick = onLongClick, onClick = onClick)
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

/** Create or edit a singer: a live preview on one side, name, emoji, colour and PIN on the other. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingerEditor(vm: PadViewModel, existing: Singer?, close: () -> Unit, done: () -> Unit) {
    val state by vm.state.collectAsState()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var emoji by remember { mutableStateOf(existing?.emoji ?: emojis.random()) }
    var color by remember { mutableStateOf(existing?.colorHex ?: colors.filter { c -> state.singers.none { it.colorHex.equals(c, true) } }.ifEmpty { colors }.random()) }
    val hadPin = existing?.prefs?.hasPIN == true
    var pinOn by remember { mutableStateOf(hadPin) }
    var pin by remember { mutableStateOf("") }
    var other by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val taken = state.singers.any { it.id != existing?.id && it.name.trim().equals(name.trim(), ignoreCase = true) }
    val pinOk = !pinOn || pin.length in 4..6 || (hadPin && pin.isEmpty())
    val canSave = name.isNotBlank() && !taken && pinOk && !saving
    val focus = remember { FocusRequester() }
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(Unit) { if (existing == null) { delay(250); runCatching { focus.requestFocus() } } }
    BackHandler(onBack = close)
    val c by animateColorAsState(hexColor(color), tween(400), label = "color")
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(emoji) { bounce.snapTo(0.7f); bounce.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
    fun save() {
        saving = true; error = null
        vm.saveSinger(existing, name.trim(), emoji, color, when { !pinOn && hadPin -> ""; pinOn && pin.isNotEmpty() -> pin; else -> null }) { e ->
            saving = false
            if (e == null) done() else error = e
        }
    }
    val preview = @Composable { m: Modifier, big: Boolean ->
        Column(
            m.clip(RoundedCornerShape(36.dp)).background(Brush.linearGradient(listOf(c.copy(alpha = 0.55f), c.copy(alpha = 0.12f)))).border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(36.dp)).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(if (big) 180.dp else 110.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }.clip(CircleShape).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.6f)))), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = if (big) 92.sp else 56.sp)
            }
            Spacer(Modifier.height(18.dp))
            Text(name.ifBlank { tr("Your name") }, fontSize = if (big) 38.sp else 28.sp, fontWeight = FontWeight.Black, color = if (name.isBlank()) Ember.text.copy(alpha = 0.4f) else Ember.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tr(if (existing == null) "New singer" else "Editing"), color = Ember.text.copy(alpha = 0.7f))
            if (pinOn) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)); Text(" " + tr("Protected by a PIN"), style = MaterialTheme.typography.labelMedium) }
        }
    }
    val form = @Composable { m: Modifier ->
        Column(m.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            OutlinedTextField(
                name, { name = it.take(24); error = null }, Modifier.fillMaxWidth().focusRequester(focus), label = { Text(tr("Name")) }, singleLine = true,
                isError = taken || error != null, supportingText = { Text(when { taken -> tr("Someone already has this name"); error != null -> error!!; else -> "" }) },
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { fm.clearFocus() }), shape = RoundedCornerShape(18.dp),
            )
            Label(tr("Emoji"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                emojis.forEach { e ->
                    val on = e == emoji
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(if (on) c.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.06f))
                        .border(if (on) 2.dp else 0.dp, if (on) c else Color.Transparent, RoundedCornerShape(16.dp)).clickable { emoji = e }, contentAlignment = Alignment.Center) { Text(e, fontSize = 26.sp) }
                }
                OutlinedTextField(other, { v -> other = v; graphemes(v).lastOrNull()?.let { emoji = it } }, Modifier.width(150.dp).height(52.dp), placeholder = { Text(tr("Other"), style = MaterialTheme.typography.bodySmall) }, singleLine = true, shape = RoundedCornerShape(16.dp), textStyle = MaterialTheme.typography.titleMedium)
            }
            Label(tr("Colour"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                colors.forEach { h ->
                    val on = h.equals(color, true)
                    val used = state.singers.any { it.id != existing?.id && it.colorHex.equals(h, true) }
                    Box(Modifier.size(48.dp).clip(CircleShape).background(hexColor(h)).border(if (on) 3.dp else 0.dp, Color.White, CircleShape).clickable { color = h }, contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Rounded.Check, null, tint = Color(0xFF1A120E))
                        else if (used) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF1A120E).copy(alpha = 0.5f)))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("PIN"), fontWeight = FontWeight.Bold)
                    Text(tr("Only this person can pick this profile."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.65f))
                }
                Switch(pinOn, { pinOn = it; if (!it) pin = "" })
            }
            AnimatedVisibility(pinOn) {
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, Modifier.width(220.dp), label = { Text(tr(if (hadPin) "New PIN (optional)" else "4 to 6 digits")) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), shape = RoundedCornerShape(18.dp))
            }
        }
    }
    val buttons = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(close, Modifier.height(56.dp)) { Text(tr("Cancel")) }
            Button(::save, Modifier.height(56.dp), enabled = canSave, colors = ButtonDefaults.buttonColors(containerColor = c, contentColor = Color(0xFF1A120E))) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF1A120E)) else Icon(Icons.Rounded.Check, null)
                Spacer(Modifier.width(8.dp)); Text(tr(if (existing == null) "That's me" else "Save"), fontWeight = FontWeight.Bold)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
        if (maxWidth >= 760.dp) Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            preview(Modifier.weight(0.42f).fillMaxHeight(), true)
            Column(Modifier.weight(0.58f).fillMaxHeight()) {
                Text(tr(if (existing == null) "New singer" else "Edit singer"), fontSize = 32.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 12.dp))
                form(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.CenterEnd) { buttons() }
            }
        } else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            preview(Modifier.fillMaxWidth(), false)
            form(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { buttons() }
        }
    }
}

@Composable
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Ember.accentSoft)

private fun graphemes(s: String): List<String> {
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(s)
    val out = mutableListOf<String>()
    var start = it.first()
    var end = it.next()
    while (end != java.text.BreakIterator.DONE) { out += s.substring(start, end); start = end; end = it.next() }
    return out.filter { g -> g.codePoints().anyMatch { Character.getType(it) == Character.OTHER_SYMBOL.toInt() || it > 0x2000 } }
}
