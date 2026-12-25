package io.github.yohann69.sing.ui

import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.watch
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableIntStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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

private enum class SearchMode(val label: String) { Songs("Title"), Lyrics("Lyrics"), Ask("Ask") }

private val sorts = listOf("relevance" to "Relevance", "mostSung" to "Most sung", "alpha" to "A to Z", "recent" to "Recently added", "duration" to "Shortest first")
private val shelfTitles = mapOf(
    "forYou" to "For you", "wishes" to "Want to sing", "tonight" to "Hits tonight", "mostSung" to "Most sung ever", "year" to "Most sung this year",
    "favorites" to "Your favourites", "everyoneFavorites" to "Everyone's favourites", "duets" to "Duets", "recent" to "Just added",
    "ready" to "Ready to sing", "neverSung" to "Never sung yet",
)
private val shelfOrder = listOf("wishes", "forYou", "tonight", "mostSung", "favorites", "everyoneFavorites", "duets", "recent", "year", "ready", "neverSung")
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
    val singer = vm.watch(me) { st -> st.singers.firstOrNull { it.id == me }?.name }
    val queued = vm.watch { st -> st.queue.map { it.song.id }.toSet() }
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
    var typed by remember { mutableStateOf("") }
    LaunchedEffect(q, mode, ready, duet, favorites, decade, genre, sort, ratings.size) {
        if (q != typed) { typed = q; delay(if (mode == SearchMode.Ask) 500 else 140) }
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
    val connected by vm.connected.collectAsState()
    LaunchedEffect(me, wishes.size, connected) {
        if (!connected) return@LaunchedEffect
        launch { suggestions = runCatching { vm.client?.suggestions(me) }.getOrNull() ?: emptyList() }
        launch { wishList = me?.let { m -> runCatching { vm.client?.wishes(m) }.getOrNull() } ?: emptyList() }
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
    val shelves: Map<String, List<Pair<SongSummary, String>>> = remember(wishList, suggestions, browse) {
        buildMap {
            if (wishList.isNotEmpty()) put("wishes", wishList.map { it to it.artist })
            if (suggestions.isNotEmpty()) put("forYou", suggestions.take(20).map { it.song to trHost(it.reason) })
            browse.shelves.forEach { sh -> if (sh.kind != "wishes" && sh.songs.isNotEmpty()) put(sh.kind, sh.songs.map { it to (if (sh.kind == "mostSung" || sh.kind == "tonight" || sh.kind == "year") "${it.playCount}× · ${it.artist}" else it.artist) }) }
        }
    }
    val idle = q.isBlank() && !filtering && hum == null
    BackHandler(seeAll != null) { seeAll = null }
    val wide = isWide
    val side = if (wide) 28.dp else 16.dp
    Column(Modifier.fillMaxSize().padding(top = if (wide) 20.dp else 4.dp)) {
        Column(Modifier.padding(horizontal = side)) {
            val field = @Composable { m: Modifier -> SearchPill(q, { q = it; hum = null; seeAll = null }, tr(when (mode) { SearchMode.Songs -> "Song or artist"; SearchMode.Lyrics -> "A few words you remember"; SearchMode.Ask -> "Ask: upbeat 80s duets…" }), loading, m) { hideKeyboard() } }
            val modes = SearchMode.entries.map { it to tr(it.label) }
            if (wide) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                field(Modifier.weight(1f)); Segments(modes, mode, Modifier.width(440.dp), height = 64.dp) { mode = it }
            } else { field(Modifier.fillMaxWidth()); Spacer(Modifier.height(10.dp)); Segments(modes, mode, Modifier.fillMaxWidth(), height = 48.dp) { mode = it } }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                HumPill(vm) { hum = it; q = ""; seeAll = null }
                Chip(tr("Favorites"), favorites, Icons.Rounded.Favorite) { favorites = !favorites }
                Chip(tr("Ready now"), ready, Icons.Rounded.CheckCircle) { ready = !ready }
                Chip(tr("Duets"), duet, Icons.Rounded.People) { duet = !duet }
                MenuPill(decade?.let { "$it" } ?: tr("Decade"), decade != null, Icons.Rounded.CalendarMonth,
                    listOf<Pair<String, () -> Unit>>(tr("Any") to { decade = null }) + (browse.decades.map { it.name.toIntOrNull() ?: 0 }.filter { it > 0 }.ifEmpty { listOf(1970, 1980, 1990, 2000, 2010, 2020) }).map { d -> "$d" to { decade = d } })
                if (browse.genres.isNotEmpty()) MenuPill(genre ?: tr("Genre"), genre != null, Icons.Rounded.Category,
                    listOf<Pair<String, () -> Unit>>(tr("Any") to { genre = null }) + browse.genres.map { g -> g.name to { genre = g.name } })
                MenuPill(tr(sorts.first { it.first == sort }.second), sort != "relevance", Icons.Rounded.Sort, sorts.map { (k, l) -> tr(l) to { sort = k } })
                if (filtering) Chip(tr("Clear filters"), false, Icons.Rounded.Close) { favorites = false; ready = false; duet = false; decade = null; genre = null; sort = "relevance" }
            }
        }
        if (idle && seeAll == "forYou") { Box(Modifier.weight(1f).padding(horizontal = side)) { ForYouScreen(vm) { seeAll = null } } }
        else LazyVerticalGrid(GridCells.Adaptive(if (wide) 184.dp else 150.dp), Modifier.fillMaxWidth().weight(1f), state = grid, contentPadding = PaddingValues(start = side, end = side, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val h = hum
            val all = seeAll
            fun cards(prefix: String, list: List<SongSummary>) = items(list, key = { "$prefix${it.id}" }, contentType = { "song" }) { s -> SongCard(vm, s, s.artist, s.id in queued) { song = s } }
            if (h != null && q.isBlank()) {
                full { Heading(tr("Sounds like"), Icons.Rounded.MusicNote) }
                if (h.isEmpty()) full { Text(tr("No match. Hum the chorus a bit longer."), color = Show.muted) }
                cards("h", h)
            } else if (idle && all != null) {
                full {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoundButton(Icons.Rounded.ArrowBack, tr("Back")) { seeAll = null }
                        Text(tr(shelfTitles[all] ?: all), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.headlineMedium)
                    }
                }
                cards("a", full)
            } else if (idle) {
                full { Text(singer?.let { "${tr("What do we sing,")} $it ?" } ?: tr("What do we sing?"), style = MaterialTheme.typography.displaySmall) }
                if (shelves.isEmpty()) full { Text(tr("Sing a few songs and suggestions show up here."), color = Show.muted) }
                shelfOrder.forEachIndexed { n, k ->
                    val list = shelves[k] ?: return@forEachIndexed
                    full(k) { ShelfHeader(tr(shelfTitles[k] ?: k), Show.blocks[n % 4]) { seeAll = k } }
                    full("$k-row") { Carousel(list, vm, queued) { song = it } }
                    if (n == 1 && browse.genres.isNotEmpty()) full("genres") { TileRow(browse.genres.map { it.name to it.count }) { genre = it } }
                }
                if (browse.decades.isNotEmpty()) {
                    full("decades") { ShelfHeader(tr("Decades"), Show.lilac, null) }
                    full("decades-row") { TileRow(browse.decades.map { it.name to it.count }) { decade = it.toIntOrNull() } }
                }
            } else {
                if (result.songs.isNotEmpty()) full { Heading(if (q.isBlank()) "${tr("Songs")} · ${result.songs.size}" else "${tr("In the library")} · ${result.songs.size}", Icons.Rounded.LibraryMusic) }
                cards("r", result.songs)
                if (result.catalog.isNotEmpty()) {
                    full { Heading(tr("Not in the library yet"), Icons.Rounded.CloudDownload) }
                    items(result.catalog, key = { "c${it.title}${it.artist}" }) { t -> CatalogCard(t) { track = t } }
                }
                if (result.songs.isEmpty() && result.catalog.isEmpty() && !loading) full { Text(if (q.isBlank()) tr("No song matches these filters") else "${tr("Nothing found for")} “$q”", color = Show.muted, modifier = Modifier.padding(vertical = 16.dp)) }
            }
        }
    }
    song?.let { SongSheet(vm, it) { song = null } }
    track?.let { t -> AskDialog(t.title, "${t.artist}\n\n${tr("This song is not on the Mac yet. Request it and the host sees it in the queue.")}", tr("Request"), Icons.Rounded.Favorite, accent, { track = null }) { vm.request(t) } }
}

@Composable
private fun SearchPill(q: String, onChange: (String) -> Unit, hint: String, loading: Boolean, modifier: Modifier, done: () -> Unit) {
    Row(modifier.height(64.dp).clip(RoundedCornerShape(32.dp)).background(Show.cream).padding(start = 22.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, Modifier.size(26.dp), tint = Show.ink)
        Box(Modifier.weight(1f).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            if (q.isEmpty()) Text(hint, color = Show.ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.foundation.text.BasicTextField(
                q, onChange, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = Show.ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Show.ink),
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { done() }),
            )
        }
        if (loading) Loading(size = 34.dp, color = Show.ink)
        if (q.isNotEmpty()) RoundButton(Icons.Rounded.Close, tr("Clear search"), size = 48.dp, color = Show.ink) { onChange("") }
    }
}

@Composable
private fun MenuPill(label: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, options: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Chip(label, on, icon, trailing = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp)) }) { open = true }
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(24.dp), containerColor = Show.raised) {
            options.forEach { (l, pick) -> DropdownMenuItem({ Text(l, style = MaterialTheme.typography.bodyLarge) }, { pick(); open = false }) }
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
    Chip(label, left > 0 || searching, if (left > 0) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote) {
        if (left > 0 || searching) return@Chip
        if (phoneMic) { vm.showToast("Turn off singing into this tablet to hum a song"); return@Chip }
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) ask.launch(android.Manifest.permission.RECORD_AUDIO)
        else start()
    }
}

@Composable
private fun ShelfHeader(title: String, color: Color, onAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).background(color, Forms.cookie))
        Text(title, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        onAll?.let { SoftButton(tr("See all"), height = 44.dp, onClick = it) }
    }
}

@Composable
private fun TileRow(tiles: List<Pair<String, Int>>, pick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(tiles.size) { i ->
            val (name, n) = tiles[i]
            Box(Modifier.size(196.dp, 104.dp).press { pick(name) }.clip(RoundedCornerShape(28.dp)).background(Show.blocks[i % Show.blocks.size]).drawBehind {
                val at = Offset(size.width, size.height); val r = size.height * 0.85f
                for (k in 0 until 3) drawCircle(Show.ink.copy(alpha = 0.10f), r * (1 - k * 0.3f), at)
            }.padding(16.dp)) {
                Text(name, Modifier.align(Alignment.TopStart), color = Show.ink, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("$n ${tr("songs")}", Modifier.align(Alignment.BottomStart), style = MaterialTheme.typography.labelMedium, color = Show.ink.copy(alpha = 0.8f))
            }
        }
    }
}

private fun LazyGridScope.full(key: Any? = null, content: @Composable () -> Unit) = item(key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Carousel(songs: List<Pair<SongSummary, String>>, vm: PadViewModel, queued: Set<Long>, open: (SongSummary) -> Unit) {
    val w = if (isWide) 200.dp else 156.dp
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(songs, key = { it.first.id }, contentType = { "song" }) { (s, why) -> SongCard(vm, s, why, s.id in queued, Modifier.width(w)) { open(s) } }
    }
}

/** Artwork first: a square cover with a one-tap add button, then the title and why it's here. */
@Composable
fun SongCard(vm: PadViewModel, s: SongSummary, detail: String, queued: Boolean, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val me by vm.singerId.collectAsState()
    val ratings by vm.ratings.collectAsState()
    val favorite by remember(s.id) { derivedStateOf { ratings[s.id]?.favorite == true } }
    Column(modifier.press(depth = 0.97f, onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            ArtworkFill(vm, s, Modifier.fillMaxSize(), 28)
            Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (s.readiness == Readiness.processing) { val p = vm.watch(s.id) { ((it.preparing(s.id) ?: 0.0) * 100).toInt() }; Badge("$p %", Show.butter) }
                else if (s.readiness != Readiness.ready) Badge(tr("Not ready"), Show.cream)
                if (s.isDuet) Badge(tr("Duet"), Show.lilac)
                if (favorite) Badge("♥", Show.tangerine)
            }
            val turn = animateFloatAsState(if (queued) 1f else 0f, androidx.compose.animation.core.spring(0.5f, 300f), label = "add")
            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(60.dp).press(depth = 0.8f) { if (me == null) vm.showToast("Pick who you are first") else vm.enqueue(s, listOf(me!!), false) }
                .graphicsLayer { rotationZ = turn.value * 180f }.background(if (queued) Show.mint else Show.butter, Forms.cookie), contentAlignment = Alignment.Center) {
                Icon(if (queued) Icons.Rounded.Check else Icons.Rounded.Add, tr("Add to queue"), Modifier.size(32.dp).graphicsLayer { rotationZ = -turn.value * 180f }, tint = Show.ink)
            }
        }
        Text(s.title, Modifier.padding(top = 10.dp, start = 4.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, color = Show.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Badge(t: String, color: Color) = Text(t, Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Show.ink)

@Composable
private fun CatalogCard(t: CatalogTrack, onOpen: () -> Unit) {
    Column(Modifier.press(depth = 0.97f, onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(Show.raised)) {
            AsyncImage(t.artworkURL, null, Modifier.fillMaxSize().alpha(0.7f), contentScale = ContentScale.Crop)
            Pip(tr("Request"), Show.cream, Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
        Text(t.title, Modifier.padding(top = 10.dp, start = 4.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.artist, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, color = Show.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Song details: who sings, play next, ratings, smart key. Two columns on a tablet. */
@Composable
fun SongSheet(vm: PadViewModel, s: SongSummary, dismiss: () -> Unit) {
    val singers = vm.watch { it.singers }
    val me by vm.singerId.collectAsState()
    val wishes by vm.wishes.collectAsState()
    var picked by remember { mutableStateOf(setOfNotNull(me)) }
    var editing by remember { mutableStateOf(false) }
    var battle by remember { mutableStateOf(false) }
    var together by remember { mutableStateOf(false) }
    if (editing) SongSettingsDialog(vm, s.id) { editing = false }
    var correcting by remember { mutableStateOf(false) }
    if (correcting) SongInfoDialog(vm, s, { correcting = false }) { dismiss() }
    var key by remember { mutableStateOf<io.github.yohann69.sing.protocol.SmartKey?>(null) }
    LaunchedEffect(s.id, me) { key = me?.let { m -> runCatching { vm.client?.smartKey(s.id, m) }.getOrNull() } }
    val wide = isWide
    ModalBottomSheet(dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 1080.dp, containerColor = Show.night, contentColor = Show.cream) {
        HideSystemBars()
        val about = @Composable { m: Modifier ->
            Column(m, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(vm, s, if (wide) 150 else 96, 32)
                    Column(Modifier.padding(start = 20.dp)) {
                        Text(s.title, style = MaterialTheme.typography.headlineMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text("${s.artist} · ${durationText(s.durationMs)}", color = Show.muted)
                    }
                }
                RatingRow(vm, s.id)
                key?.takeIf { it.semitones != 0 }?.let { ItemRow(trHost(it.reason), color = Show.panel, leading = { Icon(Icons.Rounded.AutoAwesome, null, tint = accent) }) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr(if (s.id in wishes) "On my list ✓" else "Want to sing"), s.id in wishes, Icons.Rounded.Bookmark) { vm.toggleWish(s.id) }
                    if (vm.isHost) Chip(tr("Song settings"), false, Icons.Rounded.Tune) { editing = true }
                    if (vm.isHost) Chip(tr("Correct or remove"), false, Icons.Rounded.Edit) { correcting = true }
                    Chip(tr("Wrong lyrics?"), false, Icons.Rounded.Flag) { vm.reportBadLyrics(s.id) }
                }
            }
        }
        val who = @Composable { m: Modifier ->
            Column(m, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(tr(if (s.isDuet) "Duet: pick two singers" else "Who sings?"), style = MaterialTheme.typography.headlineSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    singers.forEach { x -> Chip(x.name, x.id in picked, color = hexColor(x.colorHex), leading = { if (x.id in picked) Icon(Icons.Rounded.Check, null, Modifier.size(22.dp)) else Face(x, 28) }) { picked = if (x.id in picked) picked - x.id else picked + x.id } }
                }
                if (picked.size >= 2) ToggleRow(tr("Battle: take turns, best score wins"), battle, icon = Icons.Rounded.EmojiEvents) { battle = it; if (it) together = false }
                if (picked.size >= 2) ToggleRow(tr("Live battle: everyone sings together, each on their own mic"), together, icon = Icons.Rounded.BarChart) { together = it; if (it) battle = false }
                BigButton(tr("Add to queue"), Icons.Rounded.Add, Modifier.fillMaxWidth(), height = 76.dp) { vm.enqueue(s, picked.toList(), false, battle, together); dismiss() }
                if (vm.canControlLive) SoftButton(tr("Play next"), Icons.Rounded.SkipNext, Modifier.fillMaxWidth(), height = 60.dp) { vm.enqueue(s, picked.toList(), true, battle, together); dismiss() }
            }
        }
        if (wide) Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 36.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) { about(Modifier.weight(1f)); who(Modifier.weight(1f)) }
        else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) { about(Modifier.fillMaxWidth()); who(Modifier.fillMaxWidth()) }
    }
}
