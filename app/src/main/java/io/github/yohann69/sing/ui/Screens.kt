package io.github.yohann69.sing.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.net.Endpoint
import io.github.yohann69.sing.protocol.QueueEntry
import io.github.yohann69.sing.protocol.SongSummary
import io.github.yohann69.sing.protocol.Suggestion
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

fun durationText(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Artwork(vm: PadViewModel, song: SongSummary?, size: Int, radius: Int = 16) = ArtworkFill(vm, song, Modifier.size(size.dp), radius)

/** The song's artwork filling [modifier], or a record in the show's colours when it has none. */
@Composable
fun ArtworkFill(vm: PadViewModel, song: SongSummary?, modifier: Modifier, radius: Int = 16) {
    val shape = RoundedCornerShape(radius.dp)
    val url = song?.takeIf { it.hasArtwork }?.let { vm.client?.artworkUrl(it.id) }
    val c = Show.blocks[((song?.id ?: 0) % 4).toInt()]
    if (url != null) AsyncImage(url, null, modifier.clip(shape).background(Show.raised), contentScale = ContentScale.Crop)
    else Box(modifier.clip(shape).background(c).drawBehind {
        drawCircle(Show.ink, size.minDimension * 0.36f); drawCircle(Show.cream, size.minDimension * 0.13f); drawCircle(Show.ink, size.minDimension * 0.03f)
    })
}

// MARK: Connect

@Composable
fun ConnectScreen(vm: PadViewModel, onScan: () -> Unit) {
    val found by vm.discovery.found.collectAsState()
    var target by remember { mutableStateOf<Endpoint?>(null) }
    var manual by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.discovery.start() }
    val wide = isWide
    ShowBackdrop(bright = wide, corner = Offset(0f, 1f))
    val title = @Composable { m: Modifier ->
        Column(m) {
            Text("Sing!", style = MaterialTheme.typography.displayLarge)
            Text(tr("Join the karaoke Mac on this Wi‑Fi"), style = MaterialTheme.typography.headlineSmall)
        }
    }
    val form = @Composable { m: Modifier ->
        LazyColumn(m, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), contentPadding = PaddingValues(vertical = 24.dp)) {
            if (found.isEmpty()) item {
                Block(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Loading(color = Show.butter); Text(tr("Looking for Sing! Macs…"), Modifier.padding(start = 16.dp)) } }
            }
            items(found, key = { it.name }) { ep ->
                ItemRow(ep.name, detail = ep.host, color = Show.mint, leading = { Icon(Icons.Rounded.DesktopMac, null, Modifier.size(34.dp)) }, onClick = { target = ep }) { Icon(Icons.Rounded.ChevronRight, null) }
            }
            item { BigButton(tr("Scan the TV code"), Icons.Rounded.QrCodeScanner, Modifier.fillMaxWidth(), height = 76.dp, onClick = onScan) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(manual, { manual = it }, Modifier.weight(1f), label = { Text(tr("Mac address")) }, singleLine = true, shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Show.panel, focusedContainerColor = Show.panel))
                    SoftButton(tr("Next"), height = 60.dp, enabled = manual.isNotBlank()) { manual.trim().split(":").let { target = Endpoint(it[0], it[0], it.getOrNull(1)?.toIntOrNull() ?: 47800) } }
                }
            }
            item { AppLanguage(Modifier.padding(top = 8.dp)) }
        }
    }
    if (wide) Row(Modifier.fillMaxSize().safeDrawingPadding().padding(48.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        title(Modifier.weight(1f)); form(Modifier.weight(1f).fillMaxHeight())
    } else Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) { title(Modifier.padding(top = 24.dp)); form(Modifier.weight(1f)) }
    target?.let { ep -> CodeDialog(ep, vm) { target = null } }
}

@Composable
fun CodeDialog(ep: Endpoint, vm: PadViewModel, dismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    androidx.compose.ui.window.Dialog(dismiss) {
        HideSystemBars()
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        fun join() { busy = true; vm.pair(ep, code) { e -> busy = false; if (e == null) dismiss() else error = e } }
        Block(Modifier.widthIn(max = 560.dp), corner = 40.dp, padding = 28.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(tr("Enter the code"), style = MaterialTheme.typography.headlineMedium)
                Text(tr("Guests: the code on the TV. Hosts: the code in the Mac's Pads screen."), color = Show.muted)
                OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6); error = null }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.Center, color = Show.cream))
                error?.let { Text(tr(it), color = Show.brick) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftButton(tr("Cancel"), modifier = Modifier.weight(1f), height = 60.dp, onClick = dismiss)
                    BigButton(if (busy) "…" else tr("Join"), modifier = Modifier.weight(1f), height = 60.dp, enabled = code.length == 6 && !busy) { join() }
                }
            }
        }
    }
}

// MARK: Queue

private val clock = DateFormat.getTimeInstance(DateFormat.SHORT)

@Composable
private fun QueueRow(vm: PadViewModel, i: Int, e: QueueEntry, compact: Boolean, lifted: Boolean) {
    val start = e.estimatedStart?.let { clock.format(Date(it.toLong())) }
    val first = i == 0
    val color = if (lifted) Show.butter else if (first) Show.mint else Show.raised
    val ink = if (lifted || first) Show.ink else Show.cream
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(vm, e.song, if (compact) 52 else 60, 16)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(e.song.title, color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(e.singers.joinToString(" & ") { it.name }.ifEmpty { e.song.artist }, start).joinToString(" · "), color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Faces(e.singers, 34)
    }
}

/** The queue as a list: hold a song to drag it to a new place, swipe it left to remove it (with a confirmation). */
@Composable
fun QueueList(vm: PadViewModel, compact: Boolean, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(0.dp), header: LazyListScope.() -> Unit = {}, footer: LazyListScope.() -> Unit = {}) {
    val saved by vm.saved.collectAsState()
    val shown = vm.watch { it.queue }
    val queue by rememberUpdatedState(shown)
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableIntStateOf(1) }
    val haptics = LocalHapticFeedback.current
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.roundToPx() }
    val from by remember { derivedStateOf { queue.indexOfFirst { it.id == dragId } } }
    val to by remember { derivedStateOf { if (dragId == null) -1 else (from + (dragDy / rowH).roundToInt()).coerceIn(0, (queue.size - 1).coerceAtLeast(0)) } }
    val host = vm.canControlLive
    LazyColumn(modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        header()
        itemsIndexed(shown, key = { _, e -> e.id }) { i, e ->
            val dragging = dragId == e.id
            val shift = when {
                dragId == null || dragging -> 0f
                from < to && i in (from + 1)..to -> -rowH.toFloat()
                from > to && i in to until from -> rowH.toFloat()
                else -> 0f
            }
            val moved = animateFloatAsState(shift, label = "shift")
            Box(
                Modifier.then(if (dragId == null) Modifier.animateItem() else Modifier).zIndex(if (dragging) 1f else 0f)
                    .onSizeChanged { rowH = it.height + gap }
                    .graphicsLayer {
                        translationY = if (dragging) dragDy else if (dragId == null) 0f else moved.value
                        val k = if (dragging) 1.04f else 1f
                        scaleX = k; scaleY = k; rotationZ = if (dragging) -1.5f else 0f
                    }
                    .then(if (host) Modifier.pointerInput(e.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = e.id; dragDy = 0f; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragEnd = { if (from >= 0 && to != from) vm.move(e.id, to); dragId = null; dragDy = 0f },
                            onDragCancel = { dragId = null; dragDy = 0f },
                        ) { change, d -> change.consume(); val was = to; dragDy += d.y; if (to != was) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                    } else Modifier),
            ) {
                SwipeToRemove(vm, e, host || e.addedBy == saved?.padID) { QueueRow(vm, i, e, compact, dragging) }
            }
        }
        footer()
    }
}

@Composable
private fun SwipeToRemove(vm: PadViewModel, e: QueueEntry, canRemove: Boolean, content: @Composable () -> Unit) {
    var asking by remember(e.id) { mutableStateOf(false) }
    if (asking) {
        Block(Modifier.fillMaxWidth(), Show.brick, 24.dp, 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${tr("Remove")} “${e.song.title}” ?", maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(tr("Keep"), modifier = Modifier.weight(1f), height = 48.dp) { asking = false }
                    BigButton(tr("Remove"), modifier = Modifier.weight(1f), height = 48.dp, color = Show.cream) { asking = false; vm.remove(e.id) }
                }
            }
        }
        return
    }
    if (!canRemove) { content(); return }
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(swipe, enableDismissFromStartToEnd = false, onDismiss = { asking = true; scope.launch { swipe.snapTo(SwipeToDismissBoxValue.Settled) } }, backgroundContent = {
        if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) Row(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(Show.brick).padding(horizontal = 20.dp), Arrangement.End, Alignment.CenterVertically) {
            Text(tr("Remove"), color = Show.ink, fontWeight = FontWeight.ExtraBold); Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.Delete, null, tint = Show.ink)
        }
    }) { content() }
}

// MARK: For you

/** Ideas for the current singer, alone or with someone. */
@Composable
fun ForYouScreen(vm: PadViewModel, back: () -> Unit) {
    val me by vm.singerId.collectAsState()
    val singers = vm.watch { it.singers }
    val queued = vm.watch { st -> st.queue.map { it.song.id }.toSet() }
    var ideas by remember { mutableStateOf(emptyList<Suggestion>()) }
    var wishes by remember { mutableStateOf(emptyList<SongSummary>()) }
    var partner by remember { mutableStateOf<Long?>(null) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(me) { wishes = me?.let { runCatching { vm.client?.wishes(it) }.getOrNull() } ?: emptyList() }
    LaunchedEffect(me, partner) {
        val m = me; val p = partner
        ideas = runCatching { if (m != null && p != null) vm.client?.duetSuggestions(m, p) else vm.client?.suggestions(m) }.getOrNull() ?: emptyList()
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.ArrowBack, tr("Back"), onClick = back)
            Text(tr("For you"), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.headlineMedium)
        }
        if (me != null) Row(Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Duet with"), color = Show.muted)
            Chip(tr("Nobody"), partner == null) { partner = null }
            singers.filter { it.id != me }.take(8).forEach { s -> Chip(s.name, partner == s.id, color = hexColor(s.colorHex), leading = { if (partner != s.id) Face(s, 28) }) { partner = s.id } }
        }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(180.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (wishes.isNotEmpty() && partner == null) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                BigButton(tr("Queue the next one"), Icons.Rounded.Favorite, height = 56.dp) { scope.launch { me?.let { m -> runCatching { vm.client?.queueNextWish(m) }.getOrNull()?.songs?.firstOrNull()?.let { vm.showToast("${it.title} ✓") } } } }
            }
            items(ideas.size, key = { ideas[it].song.id }) { i -> val s = ideas[i]; SongCard(vm, s.song, trHost(s.reason), s.song.id in queued) { song = s.song } }
        }
    }
    song?.let { SongSheet(vm, it) { song = null } }
}
