package io.github.yohann69.sing.ui

import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import io.github.yohann69.sing.tr

import androidx.compose.animation.AnimatedContent
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import io.github.yohann69.sing.protocol.micPresets
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.net.Endpoint
import io.github.yohann69.sing.protocol.CatalogTrack
import io.github.yohann69.sing.protocol.LyricLine
import io.github.yohann69.sing.protocol.PlaybackState
import io.github.yohann69.sing.protocol.QueueEntry
import io.github.yohann69.sing.protocol.Readiness
import io.github.yohann69.sing.protocol.SearchResponse
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.protocol.SongSummary
import io.github.yohann69.sing.protocol.StatsResponse
import io.github.yohann69.sing.protocol.Suggestion
import io.github.yohann69.sing.protocol.TVDisplaySettings
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

private val glass = Color.White.copy(alpha = 0.08f)

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = glass, contentColor = Ember.text),
    ) { Box(Modifier.padding(18.dp)) { content() } }
}

fun durationText(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Artwork(vm: PadViewModel, song: SongSummary?, size: Int, radius: Int = 12) {
    val shape = RoundedCornerShape(radius.dp)
    val url = song?.takeIf { it.hasArtwork }?.let { vm.client?.artworkUrl(it.id) }
    if (url != null) {
        AsyncImage(url, null, Modifier.size(size.dp).clip(shape), contentScale = ContentScale.Crop)
    } else {
        val c = song?.palette?.map(::hexColor) ?: listOf(Ember.blobs[0], Ember.blobs[1])
        Box(Modifier.size(size.dp).clip(shape).background(Brush.linearGradient(c.take(2))))
    }
}

@Composable
fun SingerDot(s: Singer, size: Int = 12) = Box(Modifier.size(size.dp).clip(CircleShape).background(hexColor(s.colorHex)))

// MARK: Connect

@Composable
fun ConnectScreen(vm: PadViewModel, onScan: () -> Unit) {
    val found by vm.discovery.found.collectAsState()
    var target by remember { mutableStateOf<Endpoint?>(null) }
    var manual by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.discovery.start() }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Spacer(Modifier.height(40.dp))
                Text(tr("Sing!"), fontSize = 64.sp, fontWeight = FontWeight.Black, color = Ember.accentSoft)
                Text(tr("Join the karaoke Mac on this Wi‑Fi"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
            }
            if (found.isEmpty()) item { GlassCard(Modifier.fillMaxWidth().width(520.dp)) { Text(tr("Looking for Sing! Macs…")) } }
            items(found) { ep ->
                GlassCard(Modifier.fillMaxWidth().clickable { target = ep }) {
                    Column { Text(ep.name, style = MaterialTheme.typography.titleMedium); Text(ep.host, style = MaterialTheme.typography.bodySmall) }
                }
            }
            item {
                Button(onScan, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.QrCodeScanner, null); Spacer(Modifier.width(8.dp)); Text(tr("Scan the TV code")) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(manual, { manual = it }, Modifier.weight(1f), label = { Text(tr("Mac address")) }, singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton({ manual.split(":").let { target = Endpoint(it[0], it[0], it.getOrNull(1)?.toIntOrNull() ?: 47800) } }, enabled = manual.isNotBlank()) { Text(tr("Next")) }
                }
            }
        }
    }
    target?.let { ep -> CodeDialog(ep, vm) { target = null } }
}

@Composable
fun CodeDialog(ep: Endpoint, vm: PadViewModel, dismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Enter the code")) },
        text = {
            Column {
                Text(tr("Guests: the code on the TV. Hosts: the code in the Mac's Pads screen."))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = MaterialTheme.typography.headlineMedium)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button({ busy = true; vm.pair(ep, code) { e -> busy = false; if (e == null) dismiss() else error = e } }, enabled = code.length == 6 && !busy) {
                Text("Join ${ep.name}")
            }
        },
        dismissButton = { TextButton(dismiss) { Text(tr("Cancel")) } },
    )
}

// MARK: Singer picker

@Composable
fun SingerPicker(vm: PadViewModel, dismiss: () -> Unit) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Who's singing?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.singers.forEach { s ->
                        FilterChip(me == s.id, { vm.choose(s); if (s.prefs?.hasPIN != true || vm.isHost) dismiss() }, { Text(s.name + if (s.prefs?.hasPIN == true) " 🔒" else "") }, leadingIcon = { SingerDot(s) })
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(tr("New singer")) }, singleLine = true)
            }
        },
        confirmButton = { Button({ vm.createSinger(name.trim()) { if (it == null) dismiss() } }, enabled = name.isNotBlank()) { Text(tr("Create")) } },
        dismissButton = { TextButton(dismiss) { Text(tr("Close")) } },
    )
}

/** Sung words in white, the current word filling from left to right, upcoming words dimmed. */
fun karaoke(line: LyricLine, t: Double, voice: Color? = null) = buildAnnotatedString {
    val sung = voice ?: Color.White
    val dim = sung.copy(alpha = if (voice != null) 0.45f else 0.38f)
    line.segments.forEach { s ->
        val p = ((t - s.start) / (s.end - s.start).coerceAtLeast(0.01)).coerceIn(0.0, 1.0).toFloat()
        val style = when {
            p >= 1f -> SpanStyle(color = sung)
            p <= 0f -> SpanStyle(color = dim)
            else -> SpanStyle(brush = Brush.horizontalGradient(0f to sung, p to sung, (p + 0.08f).coerceAtMost(1f) to dim, 1f to dim))
        }
        withStyle(style) { append(s.text) }
        if (s.endsWord) append(" ")
    }
}

@Composable
fun QueueRow(vm: PadViewModel, i: Int, e: QueueEntry, compact: Boolean = false) {
    val start = e.estimatedStart?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it.toLong())) }
    ListItem(
        headlineContent = { Text(e.song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text(e.singers.joinToString(" & ") { it.name }.ifEmpty { e.song.artist } + if (compact && start != null) " · $start" else "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Text("${i + 1}", Modifier.width(if (compact) 18.dp else 24.dp)); Artwork(vm, e.song, if (compact) 40 else 48, 8) } },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!compact && start != null) Text(start, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
                if (vm.canControlLive) Icon(Icons.Rounded.DragIndicator, tr("Hold to move"), tint = Ember.text.copy(alpha = 0.4f))
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** The queue as a list: hold a song to drag it to a new place, swipe it left to remove it (with a confirmation). */
@Composable
fun QueueList(vm: PadViewModel, compact: Boolean, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(0.dp), header: LazyListScope.() -> Unit = {}, footer: LazyListScope.() -> Unit = {}) {
    val state by vm.state.collectAsState()
    val saved by vm.saved.collectAsState()
    val queue by rememberUpdatedState(state.queue)
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableIntStateOf(1) }
    val haptics = LocalHapticFeedback.current
    fun target(): Int {
        val from = queue.indexOfFirst { it.id == dragId }
        return (from + (dragDy / rowH).roundToInt()).coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    }
    LazyColumn(modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        header()
        itemsIndexed(queue, key = { _, e -> e.id }) { i, e ->
            val dragging = dragId == e.id
            val from = queue.indexOfFirst { it.id == dragId }
            val to = if (dragId != null) target() else -1
            val shift = when {
                dragId == null || dragging -> 0f
                from < to && i in (from + 1)..to -> -(rowH.toFloat())
                from > to && i in to until from -> rowH.toFloat()
                else -> 0f
            }
            val moved by animateFloatAsState(shift, label = "shift")
            Box(
                Modifier.zIndex(if (dragging) 1f else 0f)
                    .onSizeChanged { rowH = it.height + 6 }
                    .graphicsLayer {
                        translationY = if (dragging) dragDy else moved
                        val k = if (dragging) 1.03f else 1f
                        scaleX = k; scaleY = k
                        shadowElevation = if (dragging) 24f else 0f
                    }
                    .then(if (vm.canControlLive) Modifier.pointerInput(e.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = e.id; dragDy = 0f; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragEnd = {
                                val t = target(); val f = queue.indexOfFirst { it.id == e.id }
                                if (f >= 0 && t != f) vm.move(e.id, t)
                                dragId = null; dragDy = 0f
                            },
                            onDragCancel = { dragId = null; dragDy = 0f },
                        ) { change, d -> change.consume(); dragDy += d.y }
                    } else Modifier),
            ) {
                SwipeToRemove(vm, e, vm.canControlLive || e.addedBy == saved?.padID, dragging) { QueueRow(vm, i, e, compact) }
            }
        }
        footer()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToRemove(vm: PadViewModel, e: QueueEntry, canRemove: Boolean, lifted: Boolean, content: @Composable () -> Unit) {
    var asking by remember(e.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val surface = Modifier.clip(shape).background(if (lifted) Color(0xFF3A2A22) else Color(0xFF221914))
    if (asking) {
        Row(surface.fillMaxWidth().background(MaterialTheme.colorScheme.error.copy(alpha = 0.35f)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Delete, null)
            Text("${tr("Remove")} “${e.song.title}”?", Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            TextButton({ asking = false }) { Text(tr("Keep")) }
            Button({ asking = false; vm.remove(e.id) }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(tr("Remove")) }
        }
        return
    }
    if (!canRemove) { Box(surface) { content() }; return }
    val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { v -> if (v == SwipeToDismissBoxValue.EndToStart) asking = true; false })
    SwipeToDismissBox(swipe, enableDismissFromStartToEnd = false, backgroundContent = {
        val pulling = swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart
        Box(Modifier.fillMaxSize().clip(shape).background(if (pulling) MaterialTheme.colorScheme.error.copy(alpha = 0.55f) else Color.Transparent).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
            if (pulling) Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Remove"), fontWeight = FontWeight.Bold); Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.Delete, null) }
        }
    }) { Box(surface) { content() } }
}

// MARK: For you, stats, settings

@Composable
fun ForYouScreen(vm: PadViewModel) {
    val me by vm.singerId.collectAsState()
    val state by vm.state.collectAsState()
    var items by remember { mutableStateOf(emptyList<Suggestion>()) }
    var wishes by remember { mutableStateOf(emptyList<SongSummary>()) }
    var partner by remember { mutableStateOf<Long?>(null) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(me, partner) {
        val m = me
        val p = partner
        items = runCatching { if (m != null && p != null) vm.client?.duetSuggestions(m, p) else vm.client?.suggestions(m) }.getOrNull() ?: emptyList()
        wishes = m?.let { runCatching { vm.client?.wishes(it) }.getOrNull() } ?: emptyList()
    }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
            if (wishes.isNotEmpty()) {
                item { Text(tr("Want to sing"), style = MaterialTheme.typography.titleMedium, color = Ember.accentSoft) }
                items(wishes) { s -> QuickSongRow(vm, s, tr("On your list")) { song = s } }
                item { TextButton({ scope.launch { me?.let { m -> runCatching { vm.client?.queueNextWish(m) }.getOrNull()?.songs?.firstOrNull()?.let { vm.showToast("${it.title} is in the queue") } } } }) { Text(tr("Queue the next one")) } }
            }
            if (me != null) item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                    Text(tr("Duet with"), Modifier.align(Alignment.CenterVertically))
                    FilterChip(partner == null, { partner = null }, { Text(tr("Nobody")) })
                    state.singers.filter { it.id != me }.take(6).forEach { s -> FilterChip(partner == s.id, { partner = s.id }, { Text(s.name) }) }
                }
            }
            items(items) { s -> QuickSongRow(vm, s.song, s.reason) { song = s.song } }
        }
    }
    song?.let { SongSheet(vm, it) { song = null } }
}

@Composable
fun StatsScreen(vm: PadViewModel) {
    var period by remember { mutableStateOf("tonight") }
    var data by remember { mutableStateOf<StatsResponse?>(null) }
    LaunchedEffect(period) { data = runCatching { vm.client?.stats(period) }.getOrNull() }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                val live by vm.state.collectAsState()
                var recap by remember { mutableStateOf<io.github.yohann69.sing.protocol.PartyRecap?>(null) }
                LaunchedEffect(Unit) { recap = runCatching { vm.client?.recap() }.getOrNull() }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    live.leaderboard?.takeIf { it.isNotEmpty() }?.let { b -> Ranked("Tonight's top scores", b.map { it.name to it.count }) }
                    (live.recap ?: recap)?.let { r ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column {
                                Text(r.name ?: "Last party", style = MaterialTheme.typography.titleMedium)
                                Text("${r.songs} songs · ${r.minutes} minutes · ${r.singers} singers", fontWeight = FontWeight.Bold)
                                r.highlights.forEach { Text(it) }
                                r.reelURL?.let { url -> val ctx = androidx.compose.ui.platform.LocalContext.current; TextButton({ shareLink(ctx, url) }) { Text(tr("Share the night's highlights")) } }
                            }
                        }
                    }
                }
            }
            item { RecordingsSection(vm) }
            item {
                val options = listOf("tonight" to "Tonight", "year" to "This year", "allTime" to "All time")
                SingleChoiceSegmentedButtonRow {
                    options.forEachIndexed { i, (k, l) -> SegmentedButton(period == k, { period = k }, SegmentedButtonDefaults.itemShape(i, options.size)) { Text(l) } }
                }
            }
            data?.let { d ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("${d.totalPlays}" to "songs", "${d.totalMinutes}" to "minutes", "${d.topSingers.size}" to "singers").forEach { (v, l) ->
                            GlassCard(Modifier.weight(1f)) { Column { Text(v, fontSize = 30.sp, fontWeight = FontWeight.Black); Text(l) } }
                        }
                    }
                }
                item { Ranked("Top songs", d.topSongs.map { "${it.song.title} · ${it.song.artist}" to it.count }) }
                item { Ranked("Top singers", d.topSingers.map { it.name to it.count }) }
                item { Ranked("Top artists", d.topArtists.map { it.name to it.count }) }
            }
        }
    }
}

@Composable
fun Ranked(title: String, rows: List<Pair<String, Int>>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (rows.isEmpty()) Text(tr("Nothing yet"), color = Ember.text.copy(alpha = 0.6f))
            rows.take(8).forEachIndexed { i, (n, c) ->
                Row { Text("${i + 1}", Modifier.width(24.dp)); Text(n, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("$c", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

fun voiceColor(l: io.github.yohann69.sing.protocol.Lyrics, line: LyricLine, on: Boolean): Color? =
    if (!on) null else l.voiceIndex(line)?.let { Color(io.github.yohann69.sing.protocol.voicePalette[it % io.github.yohann69.sing.protocol.voicePalette.size]) }

/** Three dots that breathe and fill across a pause in the singing. */
@Composable
fun PauseDots(progress: Double, size: Int = 14) {
    // Like Apple Music: the dots grow in, fill one by one while breathing, swell, then shrink away
    // just before the next line. Everything follows the song's progress, so nothing pops.
    val breathe by androidx.compose.animation.core.rememberInfiniteTransition(label = "pause").animateFloat(
        0.93f, 1.07f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1200), androidx.compose.animation.core.RepeatMode.Reverse), label = "breathe")
    fun ease(x: Double) = (x * x * (3 - 2 * x)).toFloat()
    val enter = ease((progress / 0.06).coerceIn(0.0, 1.0))
    val swell = ease(((progress - 0.88) / 0.06).coerceIn(0.0, 1.0))
    val leave = ease(((progress - 0.94) / 0.06).coerceIn(0.0, 1.0))
    val group = (0.6f + 0.4f * enter) * (1f + 0.14f * swell) * (1f - 0.85f * leave)
    val fillPart = (progress / 0.9).coerceAtMost(1.0)
    Row(horizontalArrangement = Arrangement.spacedBy((size * 0.85).dp), modifier = Modifier.padding(vertical = 14.dp).graphicsLayer { scaleX = group; scaleY = group; alpha = enter * (1f - leave) }) {
        for (i in 0 until 3) {
            val fill = (fillPart * 3 - i).coerceIn(0.0, 1.0).toFloat()
            val sc = (0.82f + 0.18f * fill) * breathe
            Box(Modifier.size(size.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(Color.White.copy(alpha = 0.22f + 0.73f * fill)))
        }
    }
}
