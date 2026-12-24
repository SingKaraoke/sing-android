package io.github.yohann69.sing.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PartyRecap
import io.github.yohann69.sing.protocol.RankedName
import io.github.yohann69.sing.protocol.RankedSong
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.protocol.StatsResponse
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt

private val periods = listOf("tonight" to "Tonight", "year" to "This year", "allTime" to "All time")
private val barColors = Show.blocks

/** 0 → 1 once per [key], after [delayMs]; read it while drawing or laying out. */
@Composable
private fun grow(key: Any?, delayMs: Int = 0): State<Float> {
    val a = remember(key) { Animatable(0f) }
    LaunchedEffect(a) { a.animateTo(1f, tween(900, delayMs, FastOutSlowInEasing)) }
    return a.asState()
}

/** Counts up to [value] with [g]. */
@Composable
private fun Count(value: Int, g: State<Float>, style: androidx.compose.ui.text.TextStyle, color: Color = Color.Unspecified, prefix: String = "") {
    val n by remember(value) { derivedStateOf { (value * g.value).roundToInt() } }
    Text("$prefix$n", style = style, color = color, maxLines = 1)
}

@Composable
fun StatsScreen(vm: PadViewModel, close: () -> Unit) {
    var period by remember { mutableStateOf("tonight") }
    var data by remember { mutableStateOf<StatsResponse?>(null) }
    var recap by remember { mutableStateOf<PartyRecap?>(null) }
    val people = vm.watch { it.singers }
    val board = vm.watch { it.leaderboard }
    val liveRecap = vm.watch { it.recap }
    LaunchedEffect(period) { data = runCatching { vm.client?.stats(period) }.getOrNull() }
    LaunchedEffect(Unit) { recap = runCatching { vm.client?.recap() }.getOrNull() }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Adaptive(380.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(if (isWide) 28.dp else 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            full {
                if (isWide) PageTitle(tr("Stats"), close) { Segments(periods.map { (k, l) -> k to tr(l) }, period, Modifier.width(480.dp), height = 60.dp) { period = it } }
                else Column { PageTitle(tr("Stats"), close); Segments(periods.map { (k, l) -> k to tr(l) }, period, Modifier.fillMaxWidth()) { period = it } }
            }
            val d = data
            full {
                val heroes = listOf(Triple(Icons.Rounded.MusicNote, d?.totalPlays, tr("songs sung")), Triple(Icons.Rounded.Timer, d?.totalMinutes, tr("minutes on stage")),
                    Triple(Icons.Rounded.LibraryMusic, d?.distinctSongs, tr("different songs")), Triple(Icons.Rounded.Groups, d?.topSingers?.size, tr("singers")))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    heroes.chunked(if (isWide) 4 else 2).forEachIndexed { r, line -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { line.forEachIndexed { i, (icon, v, l) -> val n = r * 2 + i; Hero(icon, v, l, barColors[n], period, n * 90) } } }
                }
            }
            if (period == "tonight") board?.takeIf { it.isNotEmpty() }?.let { b -> full { Podium(b, period, people) } }
            if (period == "tonight") (liveRecap ?: recap)?.let { r -> full { RecapCard(r) } }
            if (d == null) full { Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { if (vm.connected.collectAsState().value) Loading(color = Show.butter) else Text(tr("Reconnecting…"), color = Show.muted) } }
            else {
                item { SingerCards(d.topSingers, period, people) }
                item { SongBars(vm, d.topSongs, period) }
                item { NameBars(tr("Top artists"), Icons.Rounded.Mic, d.topArtists, period) }
                if (d.decades.isNotEmpty()) item { Decades(d.decades, period) }
                d.genres?.takeIf { it.isNotEmpty() }?.let { g -> item { NameBars(tr("Genres"), Icons.Rounded.Category, g, period) } }
                d.duetPairs?.takeIf { it.isNotEmpty() }?.let { g -> item { NameBars(tr("Best duos"), Icons.Rounded.People, g, period) } }
                d.scoreTrend?.takeIf { it.isNotEmpty() }?.let { g -> item { Decades(g, period, tr("Average score")) } }
                if (d.mostSkipped.isNotEmpty()) item { SongBars(vm, d.mostSkipped, period, tr("Most skipped")) }
            }
            full { RecordingsSection(vm) }
        }
    }
}

private fun LazyGridScope.full(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun RowScope.Hero(icon: ImageVector, value: Int?, label: String, color: Color, key: Any, delayMs: Int) {
    val g = grow(key to value, delayMs)
    Column(Modifier.weight(1f).clip(RoundedCornerShape(36.dp)).background(color).padding(20.dp)) {
        Icon(icon, null, tint = Show.ink, modifier = Modifier.size(32.dp))
        if (value != null) Count(value, g, MaterialTheme.typography.displayMedium, Show.ink) else Text("–", color = Show.ink, style = MaterialTheme.typography.displayMedium)
        Text(label, color = Show.ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Card(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) = Block(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 10.dp))
        }
        content()
    }
}

/** Stats only know names: find the person back, so they keep their face. */
@Composable
private fun Who(name: String, color: Color, size: Int, people: List<Singer>) =
    people.firstOrNull { it.name == name }?.let { Face(it, size) } ?: Face(name, null, color, size.dp)

@Composable
private fun Empty() = Text(tr("Nothing yet"), color = Show.muted)

/** Tonight's best scores as a podium that rises. */
@Composable
private fun Podium(board: List<RankedName>, key: Any, people: List<Singer>) {
    val g = grow(key to board)
    Card(tr("Tonight's top scores"), Icons.Rounded.EmojiEvents) {
        val order = listOfNotNull(board.getOrNull(1)?.let { it to 2 }, board.getOrNull(0)?.let { it to 1 }, board.getOrNull(2)?.let { it to 3 })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            order.forEach { (r, place) ->
                val c = r.colorHex?.let { hexColor(it) } ?: barColors[place - 1]
                Column(Modifier.widthIn(max = 190.dp).weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                    Who(r.name, c, if (place == 1) 88 else 68, people)
                    Text(r.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Count(r.count, g, MaterialTheme.typography.headlineMedium, Show.score)
                    val h = when (place) { 1 -> 130.dp; 2 -> 92.dp; else -> 64.dp }
                    Box(Modifier.fillMaxWidth().height(h).graphicsLayer { scaleY = g.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c), contentAlignment = Alignment.TopCenter) {
                        Text("$place", Modifier.padding(top = 6.dp), color = Show.ink, style = MaterialTheme.typography.displaySmall)
                    }
                }
            }
        }
        board.drop(3).take(5).forEachIndexed { i, r -> Row { Text("${i + 4}", Modifier.width(28.dp)); Text(r.name, Modifier.weight(1f)); Text("${r.count}", fontWeight = FontWeight.Bold) } }
    }
}

@Composable
private fun SingerCards(singers: List<RankedName>, key: Any, people: List<Singer>) {
    Card(tr("Top singers"), Icons.Rounded.Person) {
        if (singers.isEmpty()) Empty()
        val max = singers.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        singers.take(6).forEachIndexed { i, s ->
            val g = grow(key to s, i * 90)
            val c = s.colorHex?.let { hexColor(it) } ?: barColors[i % barColors.size]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Who(s.name, c, 48, people)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row { Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1); Count(s.count, g, MaterialTheme.typography.titleMedium) }
                    FlatBar({ s.count.toFloat() / max * g.value }, color = c)
                }
            }
        }
    }
}

@Composable
private fun SongBars(vm: PadViewModel, songs: List<RankedSong>, key: Any, title: String = tr("Top songs")) {
    Card(title, Icons.Rounded.QueueMusic) {
        if (songs.isEmpty()) Empty()
        val max = songs.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        songs.take(6).forEachIndexed { i, s ->
            val g = grow(key to s.song.id, i * 90)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(vm, s.song, 52, 16)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row {
                        Text("${s.song.title} · ${s.song.artist}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("×${s.count}", fontWeight = FontWeight.Bold)
                    }
                    FlatBar({ s.count.toFloat() / max * g.value }, color = barColors[i % barColors.size])
                }
            }
        }
    }
}

@Composable
private fun NameBars(title: String, icon: ImageVector, rows: List<RankedName>, key: Any) {
    Card(title, icon) {
        if (rows.isEmpty()) Empty()
        val max = rows.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        rows.take(7).forEachIndexed { i, r ->
            val g = grow(key to r, i * 80)
            Column {
                Row { Text(r.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${r.count}", fontWeight = FontWeight.Bold) }
                FlatBar({ r.count.toFloat() / max * g.value }, color = r.colorHex?.let { hexColor(it) } ?: barColors[i % barColors.size])
            }
        }
    }
}

/** Vertical columns, for decades or a trend over time. */
@Composable
private fun Decades(rows: List<RankedName>, key: Any, title: String = tr("Decades")) {
    Card(title, Icons.Rounded.BarChart) {
        val max = rows.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            rows.take(12).forEachIndexed { i, r ->
                val g = grow(key to r, i * 70)
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text("${r.count}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().fillMaxHeight(0.74f * r.count / max + 0.02f).graphicsLayer { scaleY = g.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }.clip(RoundedCornerShape(16.dp)).background(barColors[i % barColors.size]))
                    Text(r.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun RecapCard(r: PartyRecap) {
    val ctx = LocalContext.current
    Block(Modifier.fillMaxWidth(), Show.lilac) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(r.name ?: tr("Last party"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("${r.songs} ${tr("songs")} · ${r.minutes} ${tr("minutes")} · ${r.singers} ${tr("singers")}", fontWeight = FontWeight.Bold)
        r.highlights.forEach { Text("✨ ${trHost(it)}") }
        r.reelURL?.let { url -> BigButton(tr("Share the night's highlights"), Icons.Rounded.Share, height = 56.dp, color = Show.cream) { shareLink(ctx, url) } }
    } }
}
