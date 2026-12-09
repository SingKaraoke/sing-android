package io.github.yohann69.sing.ui

import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Brush
import androidx.activity.compose.BackHandler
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

private enum class SearchMode(val label: String) { Songs("Title or artist"), Lyrics("Lyrics"), Ask("✨ Ask") }

private val sorts = listOf("relevance" to "Relevance", "mostSung" to "Most sung", "alpha" to "A to Z", "recent" to "Recently added", "duration" to "Shortest first")
private val shelfTitles = mapOf(
    "forYou" to "For you", "wishes" to "Want to sing", "tonight" to "Hits tonight", "mostSung" to "Most sung ever", "year" to "Most sung this year",
    "favorites" to "Your favourites", "everyoneFavorites" to "Everyone's favourites", "duets" to "Duets", "recent" to "Just added",
    "ready" to "Ready to sing", "neverSung" to "Never sung yet",
)
private val shelfOrder = listOf("wishes", "forYou", "tonight", "mostSung", "favorites", "everyoneFavorites", "duets", "recent", "year", "ready", "neverSung")
private val tileColors = listOf(0xFFFF7A45, 0xFF7B61FF, 0xFF1FB58F, 0xFFE8456B, 0xFF3D8BFF, 0xFFF2B33D, 0xFF9B51E0, 0xFF00A3C4)

/** Search like a music app: shelves and tiles before typing, compact filters, one tap to queue. */
@Composable
fun SearchPage(vm: PadViewModel) {
    var q by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(SearchMode.Songs) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var duet by rememberSaveable { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var decade by rememberSaveable { mutableStateOf<Int?>(null) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf("relevance") }
    var seeAll by rememberSaveable { mutableStateOf<String?>(null) }
    var hum by remember { mutableStateOf<List<SongSummary>?>(null) }
    var loading by remember { mutableStateOf(false) }
    val me by vm.singerId.collectAsState()
    val ratings by vm.ratings.collectAsState()
    val wishes by vm.wishes.collectAsState()
    val state by vm.state.collectAsState()
    var result by remember { mutableStateOf(SearchResponse(emptyList(), 0)) }
    var suggestions by remember { mutableStateOf(emptyList<Suggestion>()) }
    var browse by remember { mutableStateOf(io.github.yohann69.sing.protocol.BrowseResponse()) }
    var wishList by remember { mutableStateOf(emptyList<SongSummary>()) }
    var full by remember { mutableStateOf(emptyList<SongSummary>()) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    var track by remember { mutableStateOf<CatalogTrack?>(null) }
    val focus = LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun hideKeyboard() { focus.clearFocus(); keyboard?.hide() }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(grid.isScrollInProgress) { if (grid.isScrollInProgress) hideKeyboard() }
    LaunchedEffect(song) { if (song != null) hideKeyboard() }
    val filtering = favorites || ready || duet || decade != null || genre != null || sort != "relevance"
    LaunchedEffect(q, mode, ready, duet, favorites, decade, genre, sort, ratings.size) {
        delay(250)
        if (q.isBlank() && !filtering) { result = SearchResponse(emptyList(), 0); return@LaunchedEffect }
        loading = true
        val c = vm.client
        result = runCatching {
            when {
                mode == SearchMode.Lyrics && q.isNotBlank() -> c?.searchLines(q)
                mode == SearchMode.Ask && q.isNotBlank() -> c?.ask(q)
                else -> c?.search(q, ready, duet, if (favorites) me else null, decade, genre, sort.takeIf { it != "relevance" })
            }
        }.getOrNull() ?: result
        loading = false
    }
    LaunchedEffect(me, wishes.size) {
        suggestions = runCatching { vm.client?.suggestions(me) }.getOrNull() ?: emptyList()
        wishList = me?.let { m -> runCatching { vm.client?.wishes(m) }.getOrNull() } ?: emptyList()
        browse = runCatching { vm.client?.browse(me) }.getOrNull() ?: browse
    }
    LaunchedEffect(seeAll, me) {
        val k = seeAll ?: return@LaunchedEffect
        full = when (k) {
            "forYou" -> suggestions.map { it.song }
            "wishes" -> wishList
            else -> runCatching { vm.client?.browse(me, k, 200)?.shelves?.firstOrNull()?.songs }.getOrNull() ?: browse.shelves.firstOrNull { it.kind == k }?.songs.orEmpty()
        }
    }
    val shelves: Map<String, List<Pair<SongSummary, String>>> = buildMap {
        if (wishList.isNotEmpty()) put("wishes", wishList.map { it to tr("On your list") })
        if (suggestions.isNotEmpty()) put("forYou", suggestions.take(20).map { it.song to it.reason })
        browse.shelves.forEach { sh -> if (sh.kind != "wishes" && sh.songs.isNotEmpty()) put(sh.kind, sh.songs.map { it to (if (sh.kind == "mostSung" || sh.kind == "tonight" || sh.kind == "year") "${it.playCount}× · ${it.artist}" else it.artist) }) }
    }
    val idle = q.isBlank() && !filtering && hum == null
    BackHandler(seeAll != null) { seeAll = null }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SearchPill(q, { q = it; hum = null; seeAll = null }, tr(when (mode) { SearchMode.Songs -> "Song or artist"; SearchMode.Lyrics -> "A few words you remember"; SearchMode.Ask -> "Ask: upbeat 80s duets…" }), loading, Modifier.weight(1f)) { hideKeyboard() }
                    ModeSwitch(mode) { mode = it }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(tr("Favorites"), favorites, Icons.Rounded.Favorite) { favorites = !favorites }
                    Pill(tr("Ready now"), ready, Icons.Rounded.CheckCircle) { ready = !ready }
                    Pill(tr("Duets"), duet, Icons.Rounded.People) { duet = !duet }
                    MenuPill(decade?.let { "${it}s" } ?: tr("Decade"), decade != null, Icons.Rounded.CalendarMonth,
                        listOf<Pair<String, () -> Unit>>(tr("Any") to { decade = null }) + (browse.decades.map { it.name.toIntOrNull() ?: 0 }.filter { it > 0 }.ifEmpty { listOf(1970, 1980, 1990, 2000, 2010, 2020) }).map { d -> "${d}s" to { decade = d } })
                    if (browse.genres.isNotEmpty()) MenuPill(genre ?: tr("Genre"), genre != null, Icons.Rounded.Category,
                        listOf<Pair<String, () -> Unit>>(tr("Any") to { genre = null }) + browse.genres.map { g -> g.name to { genre = g.name } })
                    MenuPill(tr(sorts.first { it.first == sort }.second), sort != "relevance", Icons.Rounded.Sort, sorts.map { (k, l) -> tr(l) to { sort = k } })
                    Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.15f)))
                    HumPill(vm) { hum = it; q = ""; seeAll = null }
                    if (filtering) Pill(tr("Clear filters"), false, Icons.Rounded.Close) { favorites = false; ready = false; duet = false; decade = null; genre = null; sort = "relevance" }
                }
            }
            LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.fillMaxWidth().weight(1f), state = grid, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val h = hum
                val all = seeAll
                if (h != null && q.isBlank()) {
                    full { Section(tr("Sounds like")) }
                    if (h.isEmpty()) full { Text(tr("No match. Hum the chorus a bit longer."), color = Ember.text.copy(alpha = 0.7f)) }
                    items(h, key = { "h${it.id}" }) { s -> SongCard(vm, s, s.artist) { song = s } }
                } else if (idle && all != null) {
                    full {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ seeAll = null }) { Icon(Icons.Rounded.ArrowBack, tr("Back")) }
                            Text(tr(shelfTitles[all] ?: all), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        }
                    }
                    items(full, key = { "a${it.id}" }) { s -> SongCard(vm, s, s.artist) { song = s } }
                } else if (idle) {
                    full {
                        Text(state.singers.firstOrNull { it.id == me }?.let { "${tr("What do we sing,")} ${it.name}?" } ?: tr("What do we sing?"), fontSize = 28.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (shelves.isEmpty()) full { Text(tr("Sing a few songs and suggestions show up here."), color = Ember.text.copy(alpha = 0.7f)) }
                    shelfOrder.forEach { k ->
                        val list = shelves[k] ?: return@forEach
                        full { ShelfHeader(if (k == "forYou") state.singers.firstOrNull { it.id == me }?.let { "${tr("For")} ${it.name}" } ?: tr("For you") else tr(shelfTitles[k] ?: k)) { seeAll = k } }
                        full { Carousel(list, vm) { song = it } }
                    }
                    if (browse.genres.isNotEmpty()) {
                        full { ShelfHeader(tr("Genres"), null) }
                        full { TileRow(browse.genres.map { it.name to it.count }) { genre = it } }
                    }
                    if (browse.decades.isNotEmpty()) {
                        full { ShelfHeader(tr("Decades"), null) }
                        full { TileRow(browse.decades.map { "${it.name}s" to it.count }) { decade = it.removeSuffix("s").toIntOrNull() } }
                    }
                } else {
                    if (result.songs.isNotEmpty()) full { Section(if (q.isBlank()) "${tr("Songs")} · ${result.songs.size}" else "${tr("In the library")} · ${result.songs.size}") }
                    items(result.songs, key = { "r${it.id}" }) { s -> SongCard(vm, s, s.artist) { song = s } }
                    if (result.catalog.isNotEmpty()) {
                        full { Section(tr("Not in the library yet")) }
                        items(result.catalog, key = { "c${it.title}${it.artist}" }) { t -> CatalogCard(t) { track = t } }
                    }
                    if (result.songs.isEmpty() && result.catalog.isEmpty() && !loading) full { Text(if (q.isBlank()) tr("No song matches these filters") else "${tr("Nothing found for")} “$q”", color = Ember.text.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 16.dp)) }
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
private fun SearchPill(q: String, onChange: (String) -> Unit, hint: String, loading: Boolean, modifier: Modifier, done: () -> Unit) {
    Row(modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.09f)).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = Ember.text.copy(alpha = 0.7f))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (q.isEmpty()) Text(hint, color = Ember.text.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.foundation.text.BasicTextField(
                q, onChange, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ember.text),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Ember.accentSoft),
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { done() }),
            )
        }
        if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        if (q.isNotEmpty()) IconButton({ onChange("") }, Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, tr("Clear search"), Modifier.size(18.dp)) }
    }
}

@Composable
private fun ModeSwitch(mode: SearchMode, onPick: (SearchMode) -> Unit) {
    Row(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.07f)).padding(3.dp)) {
        SearchMode.entries.forEach { m ->
            val on = m == mode
            Box(Modifier.fillMaxHeight().clip(RoundedCornerShape(17.dp)).background(if (on) Ember.accent else Color.Transparent).clickable { onPick(m) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(tr(m.label), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) Color.White else Ember.text.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun Pill(label: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector?, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(if (on) Ember.accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (on) Ember.accentSoft.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(17.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Icon(it, null, Modifier.size(15.dp), tint = if (on) Ember.accentSoft else Ember.text.copy(alpha = 0.6f)) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Ember.text else Ember.text.copy(alpha = 0.8f), maxLines = 1)
        trailing?.invoke()
    }
}

@Composable
private fun MenuPill(label: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, options: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Pill(label, on, icon, trailing = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp), tint = Ember.text.copy(alpha = 0.6f)) }) { open = true }
        DropdownMenu(open, { open = false }) {
            options.forEach { (l, pick) -> DropdownMenuItem({ Text(l) }, { pick(); open = false }) }
        }
    }
}

/** Records eight seconds of humming and asks the Mac which song's melody it matches. */
@Composable
private fun HumPill(vm: PadViewModel, onResult: (List<SongSummary>) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var left by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    val phoneMic by vm.phoneMicOn.collectAsState()
    fun start() {
        val file = java.io.File(ctx.cacheDir, "hum.m4a")
        val rec = runCatching {
            (if (android.os.Build.VERSION.SDK_INT >= 31) android.media.MediaRecorder(ctx) else @Suppress("DEPRECATION") android.media.MediaRecorder()).apply {
                setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        }.getOrElse { vm.showToast("The microphone is busy"); return }
        scope.launch {
            for (s in 8 downTo 1) { left = s; delay(1000) }
            left = 0
            runCatching { rec.stop() }; rec.release()
            searching = true
            vm.humSearch(file) { searching = false; onResult(it) }
        }
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) start() else vm.showToast("Allow the microphone to hum a song")
    }
    val label = when { left > 0 -> "${tr("Humming…")} $left"; searching -> tr("Listening…"); else -> tr("Hum a tune") }
    Pill(label, left > 0 || searching, if (left > 0) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote) {
        if (left > 0 || searching) return@Pill
        if (phoneMic) { vm.showToast("Turn off singing into this tablet to hum a song"); return@Pill }
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) ask.launch(android.Manifest.permission.RECORD_AUDIO)
        else start()
    }
}

@Composable
private fun ShelfHeader(title: String, onAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        onAll?.let { TextButton(it) { Text(tr("See all")); Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp)) } }
    }
}

@Composable
private fun TileRow(tiles: List<Pair<String, Int>>, pick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(tiles.size) { i ->
            val (name, n) = tiles[i]
            val c = Color(tileColors[i % tileColors.size])
            Column(
                Modifier.size(170.dp, 96.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.45f)))).clickable { pick(name) }.padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(name, fontWeight = FontWeight.Black, fontSize = 20.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("$n ${tr("songs")}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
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
                if (s.isDuet) Badge(tr("Duet"))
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
