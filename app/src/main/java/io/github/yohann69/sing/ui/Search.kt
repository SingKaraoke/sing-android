package io.github.yohann69.sing.ui

import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.CatalogTrack
import io.github.yohann69.sing.protocol.Readiness
import io.github.yohann69.sing.protocol.SearchResponse
import io.github.yohann69.sing.protocol.SongSummary
import io.github.yohann69.sing.protocol.Suggestion
import io.github.yohann69.sing.tr
import kotlinx.coroutines.delay

private enum class SearchMode(val label: String) { Songs("Title or artist"), Lyrics("Lyric line"), Ask("✨ Ask") }

/** Search like a music app: suggestions before typing, one tap to queue, filters that scroll. */
@Composable
fun SearchPage(vm: PadViewModel) {
    var q by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(SearchMode.Songs) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var duet by rememberSaveable { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var decade by rememberSaveable { mutableStateOf<Int?>(null) }
    var hum by remember { mutableStateOf<List<SongSummary>?>(null) }
    var loading by remember { mutableStateOf(false) }
    val me by vm.singerId.collectAsState()
    val ratings by vm.ratings.collectAsState()
    val wishes by vm.wishes.collectAsState()
    val state by vm.state.collectAsState()
    var result by remember { mutableStateOf(SearchResponse(emptyList(), 0)) }
    var suggestions by remember { mutableStateOf(emptyList<Suggestion>()) }
    var wishList by remember { mutableStateOf(emptyList<SongSummary>()) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    var track by remember { mutableStateOf<CatalogTrack?>(null) }
    val focus = LocalFocusManager.current
    val filtering = favorites || ready || duet || decade != null
    LaunchedEffect(q, mode, ready, duet, favorites, decade, ratings.size) {
        delay(250)
        if (q.isBlank() && !filtering) { result = SearchResponse(emptyList(), 0); return@LaunchedEffect }
        loading = true
        val c = vm.client
        result = runCatching {
            when {
                mode == SearchMode.Lyrics && q.isNotBlank() -> c?.searchLines(q)
                mode == SearchMode.Ask && q.isNotBlank() -> c?.ask(q)
                else -> c?.search(q, ready, duet, if (favorites) me else null, decade)
            }
        }.getOrNull() ?: result
        loading = false
    }
    LaunchedEffect(me, wishes.size) {
        suggestions = runCatching { vm.client?.suggestions(me) }.getOrNull() ?: emptyList()
        wishList = me?.let { m -> runCatching { vm.client?.wishes(m) }.getOrNull() } ?: emptyList()
    }
    val idle = q.isBlank() && !filtering && hum == null
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            full {
                Column(Modifier.padding(top = 12.dp)) {
                    AnimatedVisibility(idle) {
                        Text(state.singers.firstOrNull { it.id == me }?.let { "${tr("What do we sing,")} ${it.name}?" } ?: tr("What do we sing?"), fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 12.dp))
                    }
                    OutlinedTextField(
                        q, { q = it; hum = null }, Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        textStyle = MaterialTheme.typography.titleLarge,
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(28.dp)) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Rounded.Close, tr("Clear search")) }
                                else HumButton(vm) { hum = it }
                            }
                        },
                        placeholder = { Text(tr(when (mode) { SearchMode.Songs -> "Any song or artist, or hum it"; SearchMode.Lyrics -> "A few words you remember"; SearchMode.Ask -> "Ask: upbeat 80s duets…" }), style = MaterialTheme.typography.titleLarge) },
                        singleLine = true, shape = RoundedCornerShape(32.dp),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White.copy(alpha = 0.06f), focusedContainerColor = Color.White.copy(alpha = 0.09f), unfocusedBorderColor = Color.Transparent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchMode.entries.forEach { m -> FilterChip(mode == m, { mode = m }, { Text(tr(m.label)) }) }
                        VerticalDivider(Modifier.height(32.dp).align(Alignment.CenterVertically))
                        FilterChip(favorites, { favorites = !favorites }, { Text(tr("Favorites")) }, leadingIcon = { Icon(Icons.Rounded.Favorite, null, Modifier.size(16.dp)) })
                        FilterChip(ready, { ready = !ready }, { Text(tr("Ready now")) })
                        FilterChip(duet, { duet = !duet }, { Text(tr("Duets")) })
                        listOf(1970, 1980, 1990, 2000, 2010, 2020).forEach { d -> FilterChip(decade == d, { decade = if (decade == d) null else d }, { Text("%02d".format(d % 100) + "s") }) }
                    }
                }
            }
            val h = hum
            if (h != null && q.isBlank()) {
                full { Section(tr("Sounds like")) }
                if (h.isEmpty()) full { Text(tr("No match. Hum the chorus a bit longer."), color = Ember.text.copy(alpha = 0.7f)) }
                items(h, key = { "h${it.id}" }) { s -> SongCard(vm, s, s.artist) { song = s } }
            } else if (idle) {
                if (wishList.isNotEmpty()) {
                    full { Section(tr("Want to sing")) }
                    full { Carousel(wishList.map { it to tr("On your list") }, vm) { song = it } }
                }
                full { Section(state.singers.firstOrNull { it.id == me }?.let { "${tr("For")} ${it.name}" } ?: tr("For you")) }
                if (suggestions.isEmpty()) full { Text(tr("Sing a few songs and suggestions show up here."), color = Ember.text.copy(alpha = 0.7f)) }
                else {
                    full { Carousel(suggestions.take(12).map { it.song to it.reason }, vm) { song = it } }
                    if (suggestions.size > 12) {
                        full { Section(tr("More ideas")) }
                        items(suggestions.drop(12), key = { "s${it.song.id}" }) { s -> SongCard(vm, s.song, s.reason) { song = s.song } }
                    }
                }
            } else {
                if (result.songs.isNotEmpty()) full { Section(if (filtering && q.isBlank()) "${tr("Songs")} · ${result.total}" else "${tr("In the library")} · ${result.songs.size}") }
                items(result.songs, key = { "r${it.id}" }) { s -> SongCard(vm, s, s.artist) { song = s } }
                if (result.catalog.isNotEmpty()) {
                    full { Section(tr("Not in the library yet")) }
                    items(result.catalog, key = { "c${it.title}${it.artist}" }) { t -> CatalogCard(t) { track = t } }
                }
                if (result.songs.isEmpty() && result.catalog.isEmpty() && !loading) full { Text("${tr("Nothing found for")} “$q”", color = Ember.text.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 16.dp)) }
            }
        }
    }
    song?.let { SongSheet(vm, it) { song = null } }
    track?.let { t ->
        AlertDialog({ track = null }, title = { Text(t.title) }, text = { Text("${t.artist}\n\n${tr("This song is not on the Mac yet. Request it and the host sees it in the queue.")}") },
            confirmButton = { Button({ vm.request(t); track = null }) { Text(tr("Request this song")) } }, dismissButton = { TextButton({ track = null }) { Text(tr("Cancel")) } })
    }
}

@Composable
private fun Section(t: String) = Text(t, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ember.accentSoft, modifier = Modifier.padding(top = 10.dp))

private fun LazyGridScope.full(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Carousel(songs: List<Pair<SongSummary, String>>, vm: PadViewModel, open: (SongSummary) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(songs, key = { it.first.id }) { (s, why) -> SongCard(vm, s, why, Modifier.width(190.dp)) { open(s) } }
    }
}

/** Artwork first: a square cover with a one-tap add button, then the title and why it's here. */
@Composable
fun SongCard(vm: PadViewModel, s: SongSummary, detail: String, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val state by vm.state.collectAsState()
    val ratings by vm.ratings.collectAsState()
    val me by vm.singerId.collectAsState()
    val queued = state.queue.any { it.song.id == s.id }
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.06f)).clickable(onClick = onOpen).padding(10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            ArtworkFill(vm, s, Modifier.fillMaxSize(), 16)
            val status = when (s.readiness) { Readiness.ready -> null; Readiness.processing -> "${((state.preparing(s.id) ?: 0.0) * 100).toInt()}%"; else -> tr("Not ready") }
            Row(Modifier.align(Alignment.TopStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                status?.let { Badge(it) }
                if (s.isDuet) Badge("👥")
                if (ratings[s.id]?.favorite == true) Badge("♥")
            }
            FilledIconButton(
                { if (me == null) vm.showToast("Pick who you are first") else vm.enqueue(s, listOf(me!!), false) },
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (queued) Color(0xFF2E7D4F) else Ember.accent),
            ) { Icon(if (queued) Icons.Rounded.PlaylistAddCheck else Icons.Rounded.Add, tr("Add to queue"), tint = Color.White) }
        }
        Text(s.title, Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOf(detail, durationText(s.durationMs)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Badge(t: String) = Text(t, Modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)

@Composable
private fun CatalogCard(t: CatalogTrack, onOpen: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.04f)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp)).clickable(onClick = onOpen).padding(10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            AsyncImage(t.artworkURL, null, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).alpha(0.75f), contentScale = ContentScale.Crop)
            FilledTonalButton(onOpen, Modifier.align(Alignment.BottomEnd).padding(8.dp)) { Text(tr("Request")) }
        }
        Text(t.title, Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.artist, style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A song row with a one-tap add button: queues it for the current singer without opening anything. */
@Composable
fun QuickSongRow(vm: PadViewModel, s: SongSummary, detail: String, onOpen: () -> Unit) {
    val state by vm.state.collectAsState()
    val ratings by vm.ratings.collectAsState()
    val me by vm.singerId.collectAsState()
    val queued = state.queue.any { it.song.id == s.id }
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold)
                if (ratings[s.id]?.favorite == true) Icon(Icons.Rounded.Favorite, null, Modifier.padding(start = 6.dp).size(14.dp), tint = Color(0xFFFF6B9A))
                if (s.isDuet) Icon(Icons.Rounded.People, null, Modifier.padding(start = 6.dp).size(14.dp), tint = Ember.text.copy(alpha = 0.6f))
            }
        },
        supportingContent = {
            val status = when (s.readiness) { Readiness.ready -> null; Readiness.processing -> "${tr("Preparing")} ${((state.preparing(s.id) ?: 0.0) * 100).toInt()}%"; else -> tr("Not ready") }
            Text(listOfNotNull(detail, durationText(s.durationMs), status).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = { Artwork(vm, s, 52, 10) },
        trailingContent = {
            FilledTonalIconButton({
                if (me == null) vm.showToast("Pick who you are first") else vm.enqueue(s, listOf(me!!), false)
            }) { Icon(if (queued) Icons.Rounded.PlaylistAddCheck else Icons.Rounded.Add, tr("Add to queue")) }
        },
        modifier = Modifier.clickable(onClick = onOpen), colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** Song details as a bottom sheet: who sings, play next, ratings, smart key. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SongSheet(vm: PadViewModel, s: SongSummary, dismiss: () -> Unit) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    val wishes by vm.wishes.collectAsState()
    var picked by remember { mutableStateOf(setOfNotNull(me)) }
    var editing by remember { mutableStateOf(false) }
    var battle by remember { mutableStateOf(false) }
    if (editing) SongSettingsDialog(vm, s.id) { editing = false }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(0xFF1A120E), contentColor = Ember.text) {
        HideSystemBars()
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(vm, s, 88, 18)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${s.artist} · ${durationText(s.durationMs)}", color = Ember.text.copy(alpha = 0.75f))
                }
            }
            RatingRow(vm, s.id)
            var key by remember { mutableStateOf<io.github.yohann69.sing.protocol.SmartKey?>(null) }
            LaunchedEffect(s.id, me) { key = me?.let { m -> runCatching { vm.client?.smartKey(s.id, m) }.getOrNull() } }
            key?.takeIf { it.semitones != 0 }?.let { Text("🎯 ${it.reason}", style = MaterialTheme.typography.bodySmall) }
            Text(tr(if (s.isDuet) "Duet: pick two singers" else "Who sings?"), fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.singers.forEach { x -> FilterChip(x.id in picked, { picked = if (x.id in picked) picked - x.id else picked + x.id }, { Text(x.name) }, leadingIcon = { SingerDot(x) }) }
            }
            if (picked.size >= 2) Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Battle: take turns, best score wins"), Modifier.weight(1f)); Switch(battle, { battle = it }) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ vm.enqueue(s, picked.toList(), false, battle); dismiss() }, Modifier.weight(1f).height(52.dp)) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("Add to queue")) }
                if (vm.canControlLive) FilledTonalButton({ vm.enqueue(s, picked.toList(), true); dismiss() }, Modifier.weight(1f).height(52.dp)) { Icon(Icons.Rounded.SkipNext, null); Spacer(Modifier.width(6.dp)); Text(tr("Play next")) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ vm.toggleWish(s.id) }) { Text(tr(if (s.id in wishes) "On my list ✓" else "Want to sing")) }
                if (vm.isHost) TextButton({ editing = true }) { Text(tr("Song settings")) }
                TextButton({ vm.reportBadLyrics(s.id) }) { Text(tr("Wrong lyrics?")) }
            }
        }
    }
}
