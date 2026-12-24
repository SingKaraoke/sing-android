package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.yohann69.sing.watch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.DateFormat
import java.util.Date

/** Tonight at a glance: who is here, what was sung, what guests asked for and what everyone wants to sing.
 *  On a phone the stage has no up-next column, so the queue opens this page. */
@Composable
fun TonightPage(vm: PadViewModel, wide: Boolean, addSinger: () -> Unit) {
    val singers = vm.watch { it.singers }
    val queue = vm.watch { it.queue }
    val requests = vm.watch { it.requests }
    val now = vm.watch { it.nowPlaying.entry }
    val finished = vm.watch { it.result?.entryID }
    val me by vm.singerId.collectAsState()
    var history by remember { mutableStateOf(emptyList<PlayedSong>()) }
    var historyKnown by remember { mutableStateOf(true) }
    var wishes by remember { mutableStateOf(emptyMap<Long, List<SongSummary>>()) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    val connected by vm.connected.collectAsState()
    LaunchedEffect(finished, now?.id, connected) {
        runCatching { vm.client?.stats("tonight") }.getOrNull()?.let { historyKnown = it.history != null; history = it.history.orEmpty() }
    }
    val present = remember(singers, queue, now, history, me) {
        val ids = (queue.flatMap { it.singers.map(Singer::id) } + history.flatMap { it.singers.map(Singer::id) } + listOfNotNull(me) +
            listOfNotNull(now).flatMap { it.singers.map(Singer::id) }).toSet()
        singers.sortedByDescending { it.id in ids }
    }
    LaunchedEffect(present.map { it.id }.toSet(), connected) {
        wishes = coroutineScope { present.take(8).map { s -> async { s.id to (runCatching { vm.client?.wishes(s.id) }.getOrNull() ?: emptyList()) } }.awaitAll() }.toMap().filterValues { it.isNotEmpty() }
    }
    val queued = remember(queue) { queue.map { it.song.id }.toSet() }
    val partyOn = vm.watch { it.session != null }
    var ending by remember { mutableStateOf(false) }
    if (ending) AskDialog(tr("End the party?"), tr("The TV shows the evening's summary. The songs and scores are kept."), tr("End the party"), Icons.Rounded.Celebration, Show.tangerine, { ending = false }) { vm.endParty() }
    val sections: LazyListScope.() -> Unit = {
        item { Heading(tr("Who's here"), Icons.Rounded.Groups) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(present, key = { it.id }) { s ->
                    val next = queue.indexOfFirst { e -> e.singers.any { it.id == s.id } }
                    WhoCard(vm, s, s.id == me, history.count { h -> h.singers.any { it.id == s.id } }, queue.getOrNull(next)?.song?.title, if (next >= 0) next + 1 else null, wishes[s.id].orEmpty().isNotEmpty())
                }
                item { AddCard(addSinger) }
            }
        }
        if (requests.isNotEmpty()) {
            item { Heading(tr("Requests"), Icons.Rounded.Inbox) }
            items(requests, key = { "q" + it.id }) { r -> RequestRow(vm, r) }
        }
        item { Heading(tr("Sung tonight"), Icons.Rounded.History) }
        if (history.isEmpty()) item { Text(tr(if (historyKnown) "Nothing sung yet tonight." else "Update Sing on the Mac to see the songs sung tonight."), color = Show.muted) }
        itemsIndexed(history, key = { i, h -> "h$i-${h.song.id}-${h.startedAt}" }) { _, h -> HistoryRow(vm, h) { song = h.song } }
        if (wishes.isNotEmpty()) {
            item { Heading(tr("Want to sing"), Icons.Rounded.Favorite) }
            present.forEach { s ->
                val list = wishes[s.id] ?: return@forEach
                item(key = "w${s.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Face(s, 40)
                            Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            if (vm.canControlLive || s.id == me) SoftButton(tr("Queue the next one"), Icons.Rounded.Add, height = 44.dp) { vm.queueWishOf(s) }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list, key = { it.id }) { w -> SongCard(vm, w, w.artist, w.id in queued, Modifier.width(168.dp)) { song = w } }
                        }
                    }
                }
            }
        }
    }
    val end = @Composable { m: Modifier -> if (partyOn && vm.isHost) SoftButton(tr("End the party"), Icons.Rounded.Celebration, m, height = 56.dp, tint = Show.tangerine) { ending = true } }
    Box(Modifier.fillMaxSize()) {
        val mod = Modifier.fillMaxSize()
        val pad = PaddingValues(start = if (wide) 28.dp else 16.dp, end = if (wide) 28.dp else 16.dp, top = if (wide) 20.dp else 4.dp, bottom = 24.dp)
        if (wide) LazyColumn(mod, contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Tonight"), Modifier.weight(1f), style = MaterialTheme.typography.displaySmall)
                    end(Modifier)
                }
            }
            sections()
        }
        else QueueList(vm, compact = false, mod, pad, header = {
            item {
                val minutes = queue.sumOf { it.song.durationMs } / 60000
                Heading(if (queue.isEmpty()) tr("The queue is empty") else "${tr("Up next")} · ${queue.size} · ~$minutes min", Icons.Rounded.QueueMusic)
                if (queue.isNotEmpty()) Text(tr("Hold a song to move it, swipe it left to remove it."), style = MaterialTheme.typography.bodySmall, color = Show.muted, modifier = Modifier.padding(bottom = 6.dp))
            }
        }, footer = { sections(); item { end(Modifier.padding(top = 16.dp)) } })
    }
    song?.let { SongSheet(vm, it) { song = null } }
}

@Composable
private fun WhoCard(vm: PadViewModel, s: Singer, mine: Boolean, sung: Int, next: String?, place: Int?, hasWishes: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val c = hexColor(s.colorHex)
    Box {
        Column(Modifier.width(220.dp).height(196.dp).press { menu = true }.clip(RoundedCornerShape(36.dp)).background(if (mine) c else Show.panel).padding(18.dp)) {
            val ink = if (mine) Show.ink else Show.cream
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp).background(if (mine) Show.cream else c, Forms.of(s.id)), contentAlignment = Alignment.Center) { Text(s.emoji ?: s.name.take(1), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Show.ink) }
                Spacer(Modifier.weight(1f))
                place?.let { Text("n°$it", style = MaterialTheme.typography.headlineMedium, color = if (mine) ink else c) }
            }
            Spacer(Modifier.weight(1f))
            Text(s.name, color = ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$sung ${tr(if (sung == 1) "song tonight" else "songs tonight")}", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f))
            Text(next?.let { "${tr("Next:")} $it" } ?: tr("Nothing queued"), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = if (next != null) 1f else 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(24.dp), containerColor = Show.raised) {
            if (!mine) DropdownMenuItem({ Text("${tr("This is me:")} ${s.name}") }, { menu = false; vm.choose(s) }, leadingIcon = { Icon(Icons.Rounded.Person, null) })
            if (hasWishes) DropdownMenuItem({ Text(tr("Queue their next wish")) }, { menu = false; vm.queueWishOf(s) }, leadingIcon = { Icon(Icons.Rounded.Add, null) })
            if (mine && !hasWishes) DropdownMenuItem({ Text(tr("That's you")) }, { menu = false }, enabled = false)
        }
    }
}

@Composable
private fun AddCard(onClick: () -> Unit) {
    Column(Modifier.width(170.dp).height(196.dp).press(onClick = onClick).clip(RoundedCornerShape(36.dp)).background(Show.raised).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(84.dp).background(accent, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(40.dp), tint = Show.ink) }
        Text(tr("Add a singer"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun HistoryRow(vm: PadViewModel, h: PlayedSong, open: () -> Unit) =
    ItemRow(h.song.title, detail = (h.singers.map { it.name } + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(h.startedAt.toLong()))).joinToString(" · "), color = Show.panel,
        leading = { Artwork(vm, h.song, 60, 18) }, onClick = open) {
        Faces(h.singers, 40)
        h.score?.let { sc ->
            Spacer(Modifier.width(14.dp))
            Box(Modifier.size(60.dp).background(Show.score, Forms.cookie12), contentAlignment = Alignment.Center) { Text("$sc", color = Show.ink, style = MaterialTheme.typography.titleMedium) }
        }
        h.recordingID?.let { id -> if (vm.canControlLive) { Spacer(Modifier.width(12.dp)); RoundButton(Icons.Rounded.Tv, tr("Replay on the TV"), size = 48.dp) { vm.replay(id) } } }
    }

@Composable
private fun RequestRow(vm: PadViewModel, r: SongRequest) =
    ItemRow(r.track.title, detail = listOfNotNull(r.track.artist, r.singers.joinToString { it.name }.takeIf { it.isNotEmpty() }).joinToString(" · "), color = Show.panel,
        leading = { coil3.compose.AsyncImage(r.track.artworkURL, null, Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(Show.raised), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }) {
        Chip("${r.votes}", true, Icons.Rounded.Favorite, color = Show.tangerine) { vm.request(r.track) }
        if (vm.isHost) { Spacer(Modifier.width(8.dp)); RoundButton(Icons.Rounded.Close, tr("Dismiss"), size = 48.dp) { vm.dismissRequest(r.id) } }
    }
