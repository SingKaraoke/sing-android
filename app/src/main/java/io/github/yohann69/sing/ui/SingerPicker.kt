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
import io.github.yohann69.sing.watch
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
    val singers = vm.watch { it.singers }
    val pinFor by vm.pinFor.collectAsState()
    val me by vm.singerId.collectAsState()
    var editing by remember { mutableStateOf<Editing?>(if (create || singers.isEmpty()) Editing(null) else null) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideSystemBars()
        PinDialog(vm)
        // A PIN was asked and accepted: the profile is picked, nothing left to do here.
        var asked by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(pinFor, me) { if (pinFor != null) asked = pinFor?.id else if (asked != null && me == asked) dismiss() }
        Box(Modifier.fillMaxSize()) {
            ShowBackdrop(corner = androidx.compose.ui.geometry.Offset(0f, 1f))
            AnimatedContent(editing, transitionSpec = {
                if (targetState != null) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            }, label = "editor") { e ->
                if (e != null) SingerEditor(vm, e.singer, close = { if (create) dismiss() else editing = null }, done = { if (e.singer == null) dismiss() else editing = null })
                else Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 28.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Who's singing?"), style = MaterialTheme.typography.displaySmall)
                            Text(tr(if (vm.isHost) "Pick yourself. Hold a card to edit it." else "Pick yourself: your songs, scores and voice settings follow you."), color = Show.muted)
                        }
                        RoundButton(Icons.Rounded.Close, tr("Close"), size = 64.dp, onClick = dismiss)
                    }
                    Spacer(Modifier.height(20.dp))
                    LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { NewCard { editing = Editing(null) } }
                        itemsIndexed(singers, key = { _, s -> s.id }) { i, s ->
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

@Composable
private fun AvatarCard(s: Singer, current: Boolean, index: Int, onLongClick: (() -> Unit)?, onClick: () -> Unit) = Appear(index) { t ->
    val c = hexColor(s.colorHex)
    Column(
        Modifier.graphicsLayer { alpha = t.coerceIn(0f, 1f); scaleX = 0.8f + 0.2f * t; scaleY = scaleX }.press(onLongClick = onLongClick, onClick = onClick)
            .clip(RoundedCornerShape(36.dp)).background(if (current) c else Show.panel).padding(vertical = 22.dp, horizontal = 12.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ink = if (current) Show.ink else Show.cream
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(112.dp).clip(Forms.of(s.id)).background(if (current) Show.cream else c), contentAlignment = Alignment.Center) {
                Text(s.emoji ?: s.name.take(1).uppercase(), fontSize = 50.sp, fontFamily = FlexWide, fontWeight = FontWeight.Black, color = Show.ink)
            }
            if (s.prefs?.hasPIN == true) Box(Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(Show.cream), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, tr("PIN"), Modifier.size(18.dp), tint = Show.ink)
            }
        }
        Text(s.name, Modifier.padding(top = 12.dp), color = ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (current) tr("That's me") else if (s.isGuest == true) tr("Guest") else " ", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.75f))
    }
}

@Composable
private fun NewCard(onClick: () -> Unit) {
    Column(Modifier.press(onClick = onClick).clip(RoundedCornerShape(36.dp)).background(Show.raised).padding(vertical = 22.dp, horizontal = 12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(112.dp).clip(Forms.cookie).background(accent), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, Modifier.size(56.dp), tint = Show.ink) }
        Text(tr("New singer"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(" ", style = MaterialTheme.typography.labelMedium)
    }
}

/** Create or edit a singer: a live preview on one side, name, emoji, colour and PIN on the other. */
@Composable
private fun SingerEditor(vm: PadViewModel, existing: Singer?, close: () -> Unit, done: () -> Unit) {
    val singers = vm.watch { it.singers }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var emoji by remember { mutableStateOf(existing?.emoji ?: emojis.random()) }
    var color by remember { mutableStateOf(existing?.colorHex ?: colors.filter { c -> singers.none { it.colorHex.equals(c, true) } }.ifEmpty { colors }.random()) }
    val hadPin = existing?.prefs?.hasPIN == true
    var pinOn by remember { mutableStateOf(hadPin) }
    var pin by remember { mutableStateOf("") }
    var other by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val taken = singers.any { it.id != existing?.id && it.name.trim().equals(name.trim(), ignoreCase = true) }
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
            m.clip(RoundedCornerShape(44.dp)).background(c).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(if (big) 220.dp else 96.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }.clip(existing?.let { Forms.of(it.id) } ?: Forms.cookie).background(Show.cream), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = if (big) 104.sp else 46.sp)
            }
            Spacer(Modifier.height(18.dp))
            Text(name.ifBlank { tr("Your name") }, style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium, color = if (name.isBlank()) Show.ink.copy(alpha = 0.45f) else Show.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tr(if (existing == null) "New singer" else "Editing"), color = Show.ink.copy(alpha = 0.75f))
            if (pinOn) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp), tint = Show.ink); Text(" " + tr("Protected by a PIN"), color = Show.ink, style = MaterialTheme.typography.labelMedium) }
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
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(if (on) c else Show.panel).clickable { emoji = e }, contentAlignment = Alignment.Center) { Text(e, fontSize = 26.sp) }
                }
                OutlinedTextField(other, { v -> other = v; graphemes(v).lastOrNull()?.let { emoji = it } }, Modifier.width(150.dp).height(52.dp), placeholder = { Text(tr("Other"), style = MaterialTheme.typography.bodySmall) }, singleLine = true, shape = RoundedCornerShape(16.dp), textStyle = MaterialTheme.typography.titleMedium)
            }
            Label(tr("Colour"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                colors.forEach { h ->
                    val on = h.equals(color, true)
                    val used = singers.any { it.id != existing?.id && it.colorHex.equals(h, true) }
                    Box(Modifier.size(56.dp).press(depth = 0.85f) { color = h }.clip(if (on) Forms.cookie else CircleShape).background(hexColor(h)), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Rounded.Check, null, tint = Show.ink)
                        else if (used) Box(Modifier.size(8.dp).clip(CircleShape).background(Show.ink.copy(alpha = 0.5f)))
                    }
                }
            }
            ToggleRow(tr("PIN"), pinOn, detail = tr("Only this person can pick this profile."), icon = Icons.Rounded.Lock) { pinOn = it; if (!it) pin = "" }
            AnimatedVisibility(pinOn) {
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, Modifier.width(220.dp), label = { Text(tr(if (hadPin) "New PIN (optional)" else "4 to 6 digits")) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), shape = RoundedCornerShape(18.dp))
            }
        }
    }
    val buttons = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftButton(tr("Cancel"), height = 64.dp, onClick = close)
            BigButton(if (saving) "…" else tr(if (existing == null) "That's me" else "Save"), Icons.Rounded.Check, height = 64.dp, color = c, enabled = canSave) { save() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
        if (maxWidth >= 760.dp) Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            preview(Modifier.weight(0.42f).fillMaxHeight(), true)
            Column(Modifier.weight(0.58f).fillMaxHeight()) {
                Text(tr(if (existing == null) "New singer" else "Edit singer"), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(bottom = 12.dp))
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
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.titleLarge)

private fun graphemes(s: String): List<String> {
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(s)
    val out = mutableListOf<String>()
    var start = it.first()
    var end = it.next()
    while (end != java.text.BreakIterator.DONE) { out += s.substring(start, end); start = end; end = it.next() }
    return out.filter { g -> g.codePoints().anyMatch { Character.getType(it) == Character.OTHER_SYMBOL.toInt() || it > 0x2000 } }
}
