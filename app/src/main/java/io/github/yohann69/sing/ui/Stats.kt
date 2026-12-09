package io.github.yohann69.sing.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PartyRecap
import io.github.yohann69.sing.protocol.RankedName
import io.github.yohann69.sing.protocol.RankedSong
import io.github.yohann69.sing.protocol.StatsResponse
import io.github.yohann69.sing.tr
import kotlin.math.roundToInt

private val periods = listOf("tonight" to "Tonight", "year" to "This year", "allTime" to "All time")
private val barColors = listOf(Color(0xFFFF9A57), Color(0xFFF2C94C), Color(0xFF6FCF97), Color(0xFF56CCF2), Color(0xFFBB6BD9), Color(0xFFEB5757))

/** 0 → 1 once per [key], after [delayMs]; drives every count-up and growing bar. */
@Composable
private fun grow(key: Any?, delayMs: Int = 0): Float {
    val a = remember(key) { Animatable(0f) }
    LaunchedEffect(a) { a.animateTo(1f, tween(1100, delayMs, FastOutSlowInEasing)) }
    return a.value
}

@Composable
fun StatsScreen(vm: PadViewModel) {
    var period by remember { mutableStateOf("tonight") }
    var data by remember { mutableStateOf<StatsResponse?>(null) }
    var recap by remember { mutableStateOf<PartyRecap?>(null) }
    val live by vm.state.collectAsState()
    LaunchedEffect(period) { data = null; data = runCatching { vm.client?.stats(period) }.getOrNull() }
    LaunchedEffect(Unit) { recap = runCatching { vm.client?.recap() }.getOrNull() }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(null)
        LazyVerticalGrid(GridCells.Adaptive(380.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            full {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Stats"), fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.08f)).padding(4.dp)) {
                        periods.forEach { (k, l) ->
                            Text(tr(l), Modifier.clip(RoundedCornerShape(20.dp)).background(if (period == k) Ember.accent else Color.Transparent).clickable { period = k }.padding(horizontal = 18.dp, vertical = 10.dp),
                                fontWeight = if (period == k) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
            val d = data
            full {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Hero(Icons.Rounded.MusicNote, d?.totalPlays, tr("songs sung"), barColors[0], period, 0)
                    Hero(Icons.Rounded.Timer, d?.totalMinutes, tr("minutes on stage"), barColors[1], period, 120)
                    Hero(Icons.Rounded.LibraryMusic, d?.distinctSongs, tr("different songs"), barColors[2], period, 240)
                    Hero(Icons.Rounded.Groups, d?.topSingers?.size, tr("singers"), barColors[3], period, 360)
                }
            }
            if (period == "tonight") live.leaderboard?.takeIf { it.isNotEmpty() }?.let { b -> full { Podium(b, period) } }
            if (period == "tonight") (live.recap ?: recap)?.let { r -> full { RecapCard(r) } }
            if (d == null) full { Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { if (vm.connected.collectAsState().value) CircularProgressIndicator() else Text(tr("Reconnecting…"), color = Ember.text.copy(alpha = 0.6f)) } }
            else {
                item { SingerCards(d.topSingers, period) }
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
private fun RowScope.Hero(icon: ImageVector, value: Int?, label: String, tint: Color, key: Any, delayMs: Int) {
    val g = grow(key to value, delayMs)
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(tint.copy(alpha = 0.32f), tint.copy(alpha = 0.06f)))).padding(18.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Text(value?.let { "${(it * g).roundToInt()}" } ?: "–", fontSize = 44.sp, fontWeight = FontWeight.Black, lineHeight = 48.sp)
        Text(label, color = Ember.text.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Card(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.07f)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Ember.accentSoft, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
        content()
    }
}

@Composable
private fun Bar(fraction: Float, color: Color, height: Int = 10) {
    Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(height.dp)).background(Color.White.copy(alpha = 0.08f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(height.dp)).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color))))
    }
}

@Composable
private fun Empty() = Text(tr("Nothing yet"), color = Ember.text.copy(alpha = 0.6f))

/** Tonight's best scores as a podium that rises. */
@Composable
private fun Podium(board: List<RankedName>, key: Any) {
    val g = grow(key to board)
    Card(tr("Tonight's top scores"), Icons.Rounded.EmojiEvents) {
        val order = listOfNotNull(board.getOrNull(1)?.let { it to 2 }, board.getOrNull(0)?.let { it to 1 }, board.getOrNull(2)?.let { it to 3 })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            order.forEach { (r, place) ->
                val c = r.colorHex?.let { hexColor(it) } ?: barColors[place - 1]
                Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(r.name, c, if (place == 1) 64 else 52)
                    Text(r.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${(r.count * g).roundToInt()}", fontSize = 26.sp, fontWeight = FontWeight.Black, color = c)
                    Box(Modifier.fillMaxWidth().height(((when (place) { 1 -> 110; 2 -> 80; else -> 60 }) * g).dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(Brush.verticalGradient(listOf(c.copy(alpha = 0.8f), c.copy(alpha = 0.15f)))), contentAlignment = Alignment.TopCenter) {
                        Text(listOf("🥇", "🥈", "🥉")[place - 1], fontSize = 28.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        board.drop(3).take(5).forEachIndexed { i, r -> Row { Text("${i + 4}", Modifier.width(28.dp)); Text(r.name, Modifier.weight(1f)); Text("${r.count}", fontWeight = FontWeight.Bold) } }
    }
}

@Composable
private fun Avatar(name: String, color: Color, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.5f)))), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), fontSize = (size * 0.45).sp, fontWeight = FontWeight.Black, color = Color.White)
    }
}

@Composable
private fun SingerCards(singers: List<RankedName>, key: Any) {
    Card(tr("Top singers"), Icons.Rounded.Person) {
        if (singers.isEmpty()) Empty()
        val max = singers.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        singers.take(6).forEachIndexed { i, s ->
            val g = grow(key to s, i * 90)
            val c = s.colorHex?.let { hexColor(it) } ?: barColors[i % barColors.size]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(s.name, c, 40)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row { Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1); Text("${(s.count * g).roundToInt()} ${tr("songs")}", color = Ember.text.copy(alpha = 0.7f)) }
                    Bar(s.count.toFloat() / max * g, c)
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
                Artwork(vm, s.song, 44, 10)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row {
                        Text("${s.song.title} · ${s.song.artist}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("×${s.count}", fontWeight = FontWeight.Bold)
                    }
                    Bar(s.count.toFloat() / max * g, barColors[i % barColors.size], 8)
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
                Bar(r.count.toFloat() / max * g, r.colorHex?.let { hexColor(it) } ?: barColors[i % barColors.size], 8)
            }
        }
    }
}

/** Vertical columns, for decades or a trend over time. */
@Composable
private fun Decades(rows: List<RankedName>, key: Any, title: String = tr("Decades")) {
    Card(title, Icons.Rounded.BarChart) {
        val max = rows.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            rows.take(12).forEachIndexed { i, r ->
                val g = grow(key to r, i * 70)
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text("${r.count}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.78f * r.count / max * g + 0.01f).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(Brush.verticalGradient(listOf(barColors[i % barColors.size], barColors[i % barColors.size].copy(alpha = 0.3f)))))
                    Text(r.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun RecapCard(r: PartyRecap) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Ember.accent.copy(alpha = 0.45f), Color(0xFF7B2FF7).copy(alpha = 0.3f)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(r.name ?: tr("Last party"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("${r.songs} ${tr("songs")} · ${r.minutes} ${tr("minutes")} · ${r.singers} ${tr("singers")}", fontWeight = FontWeight.Bold)
        r.highlights.forEach { Text("✨ $it") }
        r.reelURL?.let { url -> FilledTonalButton({ shareLink(ctx, url) }) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(8.dp)); Text(tr("Share the night's highlights")) } }
    }
}
