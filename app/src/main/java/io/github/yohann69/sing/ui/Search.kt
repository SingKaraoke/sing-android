package io.github.yohann69.sing.ui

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
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                q, { q = it; hum = null }, Modifier.fillMaxWidth().padding(top = 8.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Rounded.Close, tr("Clear search")) }
                        else HumButton(vm) { hum = it }
                    }
                },
                placeholder = { Text(tr(when (mode) { SearchMode.Songs -> "Any song or artist, or hum it"; SearchMode.Lyrics -> "A few words you remember"; SearchMode.Ask -> "Ask: upbeat 80s duets…" })) },
                singleLine = true, shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchMode.entries.forEach { m -> FilterChip(mode == m, { mode = m }, { Text(tr(m.label)) }) }
                VerticalDivider(Modifier.height(32.dp).align(Alignment.CenterVertically))
                FilterChip(favorites, { favorites = !favorites }, { Text(tr("Favorites")) }, leadingIcon = { Icon(Icons.Rounded.Favorite, null, Modifier.size(16.dp)) })
                FilterChip(ready, { ready = !ready }, { Text(tr("Ready now")) })
                FilterChip(duet, { duet = !duet }, { Text(tr("Duets")) })
                listOf(1970, 1980, 1990, 2000, 2010, 2020).forEach { d -> FilterChip(decade == d, { decade = if (decade == d) null else d }, { Text("%02d".format(d % 100) + "s") }) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                val h = hum
                if (h != null && q.isBlank()) {
                    item { Section(tr("Sounds like")) }
                    if (h.isEmpty()) item { Text(tr("No match. Hum the chorus a bit longer."), color = Ember.text.copy(alpha = 0.7f)) }
                    items(h, key = { "h${it.id}" }) { s -> QuickSongRow(vm, s, s.artist, { song = s }) }
                } else if (q.isBlank() && !filtering) {
                    if (wishList.isNotEmpty()) {
                        item { Section(tr("Want to sing")) }
                        items(wishList, key = { "w${it.id}" }) { s -> QuickSongRow(vm, s, tr("On your list"), { song = s }) }
                    }
                    item { Section(state.singers.firstOrNull { it.id == me }?.let { "${tr("For")} ${it.name}" } ?: tr("For you")) }
                    if (suggestions.isEmpty()) item { Text(tr("Sing a few songs and suggestions show up here."), color = Ember.text.copy(alpha = 0.7f)) }
                    items(suggestions, key = { "s${it.song.id}" }) { s -> QuickSongRow(vm, s.song, s.reason, { song = s.song }) }
                } else {
                    if (result.songs.isNotEmpty()) item { Section(if (filtering && q.isBlank()) tr("Songs") else tr("In the library")) }
                    items(result.songs, key = { "r${it.id}" }) { s -> QuickSongRow(vm, s, s.artist, { song = s }) }
                    if (result.catalog.isNotEmpty()) item { Section(tr("Not in the library yet")) }
                    items(result.catalog, key = { "c${it.id}" }) { t ->
                        ListItem(
                            headlineContent = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(t.artist, maxLines = 1) },
                            leadingContent = { AsyncImage(t.artworkURL, null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) },
                            trailingContent = { FilledTonalButton({ track = t }) { Text(tr("Request")) } },
                            modifier = Modifier.clickable { track = t }, colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                    if (result.songs.isEmpty() && result.catalog.isEmpty() && !loading) item { Text("${tr("Nothing found for")} “$q”", color = Ember.text.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 16.dp)) }
                }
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
private fun Section(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, color = Ember.accentSoft, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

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
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(0xFF1A120E)) {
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
                if (vm.isHost) FilledTonalButton({ vm.enqueue(s, picked.toList(), true); dismiss() }, Modifier.weight(1f).height(52.dp)) { Icon(Icons.Rounded.SkipNext, null); Spacer(Modifier.width(6.dp)); Text(tr("Play next")) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ vm.toggleWish(s.id) }) { Text(tr(if (s.id in wishes) "On my list ✓" else "Want to sing")) }
                if (vm.isHost) TextButton({ editing = true }) { Text(tr("Song settings")) }
                TextButton({ vm.reportBadLyrics(s.id) }) { Text(tr("Wrong lyrics?")) }
            }
        }
    }
}
