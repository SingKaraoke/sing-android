package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PlayedSong
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.protocol.SongRequest
import io.github.yohann69.sing.protocol.SongSummary
import io.github.yohann69.sing.tr
import java.text.DateFormat
import java.util.Date

fun grade(total: Int) = when { total >= 95 -> "S"; total >= 85 -> "A"; total >= 70 -> "B"; total >= 55 -> "C"; else -> "D" }

/** Tonight at a glance: who is here, what was sung, what guests asked for and what everyone wants to sing.
 *  On a phone the stage has no up-next column, so the queue opens this page. */
@Composable
fun TonightPage(vm: PadViewModel, wide: Boolean, addSinger: () -> Unit) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var history by remember { mutableStateOf(emptyList<PlayedSong>()) }
    var historyKnown by remember { mutableStateOf(true) }
    var wishes by remember { mutableStateOf(emptyMap<Long, List<SongSummary>>()) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    LaunchedEffect(state.result?.entryID, state.nowPlaying.entry?.id) {
        runCatching { vm.client?.stats("tonight") }.getOrNull()?.let { historyKnown = it.history != null; history = it.history.orEmpty() }
    }
    val present = remember(state.singers, state.queue, history, me) {
        val ids = (state.queue.flatMap { it.singers.map(Singer::id) } + history.flatMap { it.singers.map(Singer::id) } + listOfNotNull(me) +
            listOfNotNull(state.nowPlaying.entry).flatMap { it.singers.map(Singer::id) }).toSet()
        state.singers.sortedByDescending { it.id in ids }
    }
    LaunchedEffect(present.map { it.id }) {
        wishes = present.take(8).associate { s -> s.id to (runCatching { vm.client?.wishes(s.id) }.getOrNull() ?: emptyList()) }.filterValues { it.isNotEmpty() }
    }
    val sections: LazyListScope.() -> Unit = {
        item { Heading(tr("Who's here"), Icons.Rounded.Groups) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(present, key = { it.id }) { s ->
                    val next = state.queue.indexOfFirst { e -> e.singers.any { it.id == s.id } }
                    WhoCard(vm, s, s.id == me, history.count { h -> h.singers.any { it.id == s.id } }, state.queue.getOrNull(next)?.song?.title, if (next >= 0) next + 1 else null, wishes[s.id].orEmpty().isNotEmpty())
                }
                item { AddCard(addSinger) }
            }
        }
        if (state.requests.isNotEmpty()) {
            item { Heading(tr("Requests"), Icons.Rounded.Inbox) }
            items(state.requests, key = { "q" + it.id }) { r -> RequestRow(vm, r) }
        }
        item { Heading(tr("Sung tonight"), Icons.Rounded.History) }
        if (history.isEmpty()) item { Text(tr(if (historyKnown) "Nothing sung yet tonight." else "Update Sing on the Mac to see the songs sung tonight."), color = Ember.text.copy(alpha = 0.6f)) }
        itemsIndexed(history, key = { i, h -> "h$i-${h.song.id}-${h.startedAt}" }) { _, h -> HistoryRow(vm, h) { song = h.song } }
        if (wishes.isNotEmpty()) {
            item { Heading(tr("Want to sing"), Icons.Rounded.Favorite) }
            present.forEach { s ->
                val list = wishes[s.id] ?: return@forEach
                item(key = "w${s.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Face(s, 28)
                            Text(s.name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp).weight(1f))
                            if (vm.canControlLive || s.id == me) TextButton({ vm.queueWishOf(s) }) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text(tr("Queue the next one")) }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list, key = { it.id }) { w -> SongCard(vm, w, w.artist, Modifier.width(150.dp)) { song = w } }
                        }
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        BlobBackground(state.nowPlaying.entry?.song?.palette)
        val mod = Modifier.fillMaxSize().widthIn(max = 1100.dp).align(Alignment.TopCenter)
        val pad = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)
        if (wide) LazyColumn(mod, contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp), content = sections)
        else QueueList(vm, compact = false, mod, pad, header = {
            item {
                val minutes = state.queue.sumOf { it.song.durationMs } / 60000
                Heading(if (state.queue.isEmpty()) tr("The queue is empty") else "${tr("Up next")} · ${state.queue.size} · ~$minutes min", Icons.Rounded.QueueMusic)
                if (state.queue.isNotEmpty()) Text(tr("Hold a song to move it, swipe it left to remove it."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 6.dp))
            }
        }, footer = sections)
    }
    song?.let { SongSheet(vm, it) { song = null } }
}

@Composable
private fun Heading(t: String, icon: ImageVector) {
    Row(Modifier.padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = Ember.accentSoft)
        Text(t, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
fun Face(s: Singer, size: Int) {
    val c = hexColor(s.colorHex)
    Box(Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) {
        Text(s.emoji ?: s.name.take(1).uppercase(), fontSize = (size * 0.48).sp, fontWeight = FontWeight.Black, color = Color(0xFF1A120E))
    }
}

@Composable
private fun WhoCard(vm: PadViewModel, s: Singer, mine: Boolean, sung: Int, next: String?, place: Int?, hasWishes: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val c = hexColor(s.colorHex)
    Box {
        Column(
            Modifier.width(200.dp).clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(c.copy(alpha = 0.25f), Color.White.copy(alpha = 0.04f))))
                .border(if (mine) 2.dp else 1.dp, if (mine) c else Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp)).clickable { menu = true }.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Face(s, 48)
                Spacer(Modifier.weight(1f))
                place?.let { Text("#$it", fontWeight = FontWeight.Black, fontSize = 22.sp, color = c) }
            }
            Text(s.name + if (mine) "  · ${tr("me")}" else "", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$sung ${tr(if (sung == 1) "song tonight" else "songs tonight")}", style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.75f))
            Text(next?.let { "${tr("Next:")} $it" } ?: tr("Nothing queued"), style = MaterialTheme.typography.bodySmall, color = if (next != null) Ember.text else Ember.text.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(menu, { menu = false }) {
            if (!mine) DropdownMenuItem({ Text("${tr("This is me:")} ${s.name}") }, { menu = false; vm.choose(s) }, leadingIcon = { Icon(Icons.Rounded.Person, null) })
            if (hasWishes) DropdownMenuItem({ Text(tr("Queue their next wish")) }, { menu = false; vm.queueWishOf(s) }, leadingIcon = { Icon(Icons.Rounded.Add, null) })
            if (mine && !hasWishes) DropdownMenuItem({ Text(tr("That's you")) }, { menu = false }, enabled = false)
        }
    }
}

@Composable
private fun AddCard(onClick: () -> Unit) {
    Column(
        Modifier.width(160.dp).height(145.dp).clip(RoundedCornerShape(22.dp)).border(2.dp, Ember.accentSoft.copy(alpha = 0.5f), RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.PersonAdd, null, Modifier.size(36.dp), tint = Ember.accentSoft)
        Text(tr("Add a singer"), fontWeight = FontWeight.Bold, color = Ember.accentSoft, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun HistoryRow(vm: PadViewModel, h: PlayedSong, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.05f)).clickable(onClick = open).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(vm, h.song, 52, 10)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(h.song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                h.singers.forEach { s -> Text(s.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = hexColor(s.colorHex)) }
                Text("· " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(h.startedAt.toLong())), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
            }
        }
        h.score?.let { sc ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(grade(sc), fontWeight = FontWeight.Black, fontSize = 22.sp, color = Ember.accentSoft)
                Text("$sc", style = MaterialTheme.typography.labelSmall)
            }
        }
        h.recordingID?.let { id -> if (vm.canControlLive) FilledTonalIconButton({ vm.replay(id) }) { Icon(Icons.Rounded.PlayArrow, tr("Replay on the TV")) } }
    }
}

@Composable
private fun RequestRow(vm: PadViewModel, r: SongRequest) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.05f)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        coil3.compose.AsyncImage(r.track.artworkURL, null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(r.track.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(r.track.artist, r.singers.joinToString { it.name }.takeIf { it.isNotEmpty() }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f), maxLines = 1)
        }
        AssistChip({ vm.request(r.track) }, { Text("${r.votes}") }, leadingIcon = { Icon(Icons.Rounded.Favorite, tr("Me too"), Modifier.size(16.dp)) })
        if (vm.isHost) IconButton({ vm.dismissRequest(r.id) }) { Icon(Icons.Rounded.Close, tr("Dismiss")) }
    }
}
