package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.LyricLine
import io.github.yohann69.sing.protocol.PerformanceResult
import io.github.yohann69.sing.protocol.PlaybackState
import io.github.yohann69.sing.protocol.SingerScore
import io.github.yohann69.sing.protocol.voicePalette
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import io.github.yohann69.sing.watchPlaying
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Seconds into the song right now, for the lyrics to read inside each frame. */
fun PadViewModel.songSeconds(): Double = state.value.nowPlaying.estimatedPositionMs() / 1000.0

/** Home: the song being sung, big lyrics, the transport dock, and one-tap shortcuts into the live panel. */
@Composable
fun StageScreen(vm: PadViewModel, wide: Boolean, visible: () -> Boolean, search: () -> Unit, openPanel: (LiveTab) -> Unit) {
    var prompter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (prompter) TeleprompterDialog(vm) { prompter = false }
    val on by remember { derivedStateOf(visible) }
    var dragged by remember { mutableFloatStateOf(0f) }
    val playing = vm.watch { it.nowPlaying.entry != null }
    val gap = if (wide) 20.dp else 12.dp
    Row(Modifier.fillMaxSize().pointerInput(Unit) {
        detectVerticalDragGestures(onDragStart = { dragged = 0f }, onDragEnd = { if (dragged < -120f) openPanel(LiveTab.Sound) }) { _, dy -> dragged += dy }
    }.padding(gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!playing) IdleStage(vm, Modifier.weight(1f), search)
            else {
                SongHeader(vm, wide) { prompter = true }
                PartPicker(vm)
                Box(Modifier.weight(1f).fillMaxWidth().pinchLyrics(vm), contentAlignment = Alignment.Center) { StageLyrics(vm, wide, on && !prompter) }
            }
            Dock(vm, wide, playing, openPanel)
        }
        if (wide) UpNext(vm, search)
    }
}

/** Nobody sings: the set in full colour, and one thing to do. */
@Composable
private fun IdleStage(vm: PadViewModel, modifier: Modifier, search: () -> Unit) {
    // Songs wait but nothing plays: back from the quiz, or Sing! was reopened on the Mac.
    val first = vm.watch { it.queue.firstOrNull() }.takeIf { vm.canControlLive }
    var checking by remember { mutableStateOf(false) }
    if (checking) SoundCheckDialog(vm) { checking = false }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(Show.night).drawBehind { arches(true, Offset(size.width, size.height), if (size.width > size.height) 0.72f else 0.5f) }) {
        Column(Modifier.align(Alignment.TopStart).padding(if (isWide) 28.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val title = if (isWide) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall
            if (first != null) {
                Text(tr("Everyone ready?"), style = title)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Artwork(vm, first.song, 72, 20)
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(first.song.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(first.singers.joinToString(" & ") { it.name }.ifEmpty { first.song.artist }, style = MaterialTheme.typography.bodyLarge, color = Show.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                BigButton(tr("Let's go!"), Icons.Rounded.PlayArrow, height = 88.dp, color = Show.butter) { vm.transport("play") }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftButton(tr("Find a song"), Icons.Rounded.Search, onClick = search)
                    if (vm.isHost) SoftButton(tr("Sound check"), Icons.Rounded.GraphicEq) { checking = true }
                }
            } else {
                Text(tr("Whose turn is it?"), style = title)
                Text(tr("Pick a song and the stage is yours."), style = MaterialTheme.typography.bodyLarge, color = Show.muted)
                BigButton(tr("Find a song"), Icons.Rounded.Search, height = 72.dp, color = Show.butter, onClick = search)
                if (vm.isHost) SoftButton(tr("Sound check"), Icons.Rounded.GraphicEq) { checking = true }
            }
        }
    }
}

@Composable
private fun UpNext(vm: PadViewModel, search: () -> Unit) {
    val count = vm.watch { it.queue.size }
    Block(Modifier.width(380.dp).fillMaxHeight(), corner = 36.dp, padding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Up next"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (count > 0) Box(Modifier.size(44.dp).background(Show.butter, Forms.cookie), contentAlignment = Alignment.Center) { Text("$count", color = Show.ink, fontFamily = FlexWide, fontWeight = FontWeight.Black, fontSize = 17.sp) }
            }
            if (count == 0) Text(tr("Nobody is queued. Be the first!"), color = Show.muted)
            QueueList(vm, compact = true, Modifier.weight(1f))
            SoftButton(tr("Add a song"), Icons.Rounded.Add, Modifier.fillMaxWidth(), height = 60.dp, tint = Show.butter, onClick = search)
        }
    }
}

@Composable
private fun SongHeader(vm: PadViewModel, wide: Boolean, teleprompter: () -> Unit) {
    val np = vm.watchPlaying()
    val e = np.entry ?: return
    val preparing = vm.watch(e.song.id) { it.preparing(e.song.id) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Artwork(vm, e.song, if (wide) 92 else 64, 24)
        Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            Text(e.song.title, style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val c = when (np.state) { PlaybackState.playing -> Show.mint; PlaybackState.finished -> Show.butter; else -> Show.cream }
                Text(tr(stageLabel(np.state)), Modifier.clip(RoundedCornerShape(50)).background(c).padding(horizontal = 12.dp, vertical = 4.dp), color = Show.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                if (wide) Text(e.song.artist, style = MaterialTheme.typography.bodyLarge, color = Show.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                e.singers.take(3).forEach { s -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Face(s, 32); if (wide) Text(s.name, style = MaterialTheme.typography.labelLarge) } }
            }
        }
        MyLineBadge(vm, Modifier.padding(end = 10.dp))
        RoundButton(Icons.Rounded.Fullscreen, tr("Teleprompter"), onClick = teleprompter)
    }
    if (np.state == PlaybackState.preparing) FlatBar({ (preparing ?: 0.0).toFloat() }, color = Show.butter)
}

@Composable
private fun StageLyrics(vm: PadViewModel, wide: Boolean, visible: Boolean) {
    val lyrics by vm.lyrics.collectAsState()
    val np = vm.watchPlaying()
    val r = vm.watch { st -> st.result?.takeIf { st.nowPlaying.state == PlaybackState.finished } }
    val saved by vm.saved.collectAsState()
    val me by vm.singerId.collectAsState()
    if (r != null) {
        val mine = myScore(r, saved?.padID, me)
        if (mine != null) MyResult(r, mine) else SharedResult(vm, r)
        return
    }
    val onlyMine by vm.onlyMyPart.collectAsState()
    vm.partChoice.collectAsState().value
    val names = vm.watch { it.settings.tv.showSingerNames }
    val myVoice = vm.myVoice()
    val k by vm.lyricScale.collectAsState()
    val l = lyrics
    val size = ((if (wide) 54f else 34f) * k).sp
    fun other(line: LyricLine): Boolean {
        val agent = line.agent ?: return false
        return onlyMine && myVoice != null && agent != myVoice && l?.agents?.firstOrNull { it.id == agent }?.isGroup != true
    }
    if (!visible) return
    if (l != null && l.lines.isNotEmpty()) LyricsStage(l, vm::songSeconds, size, voices = names || myVoice != null || np.entry?.battle == true, faded = ::other)
    else Text(np.currentLine ?: "♪", style = LyricStyle.copy(fontSize = size, lineHeight = size * 1.2f), modifier = Modifier.fillMaxWidth())
}

/** In a duet: which part this device sings, and whether the other part's lines are shown. */
@Composable
private fun PartPicker(vm: PadViewModel) {
    val lyrics by vm.lyrics.collectAsState()
    val on = vm.watch { it.nowPlaying.entry != null && it.nowPlaying.state != PlaybackState.finished }
    vm.partChoice.collectAsState().value
    val onlyMine by vm.onlyMyPart.collectAsState()
    val l = lyrics ?: return
    if (l.voices.size < 2 || !on) return
    val mine = vm.myVoice()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("I sing"), style = MaterialTheme.typography.labelLarge, color = Show.muted)
        l.voices.forEachIndexed { i, v ->
            val c = Color(voicePalette[i % voicePalette.size])
            val name = l.agents.firstOrNull { it.id == v }?.name ?: "${tr("Voice")} ${i + 1}"
            Chip(name, mine == v, color = c, leading = { if (mine != v) Box(Modifier.size(16.dp).clip(CircleShape).background(c)) else Icon(Icons.Rounded.Check, null, Modifier.size(20.dp)) }) { vm.choosePart(v) }
        }
        Chip(tr("Only my lines"), onlyMine && mine != null, Icons.Rounded.FilterList, color = Show.cream, enabled = mine != null) { vm.setOnlyMyPart(!onlyMine) }
    }
}

@Composable
private fun SharedResult(vm: PadViewModel, r: PerformanceResult) {
    Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(r.total?.toString() ?: "♪", style = MaterialTheme.typography.displayLarge, color = Show.score)
        Text(trHost(r.title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(trHost(r.comment), color = Show.muted, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.categories.forEachIndexed { i, c -> Pip("${tr(c.name)} ${c.value}", Show.blocks[i % 4]) } }
        r.perSinger?.takeIf { it.size > 1 }?.let { parts -> Text(parts.joinToString("  ·  ") { "${it.name} ${it.count}" }, fontWeight = FontWeight.Bold) }
        r.applause?.let { Text("👏 $it", fontWeight = FontWeight.Bold) }
        r.recordingID?.let { id -> RecordingPlayButton(vm, id, r.shareURL) }
    }
}

/** A small flat label. */
@Composable
fun Pip(text: String, color: Color, modifier: Modifier = Modifier) =
    Text(text, modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 14.dp, vertical = 6.dp), color = Show.ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** This device's own result after a song: its score in detail, then everyone's grade. */
@Composable
private fun MyResult(r: PerformanceResult, mine: SingerScore) {
    val tint = mine.colorHex?.let { hexColor(it) } ?: Show.score
    Row(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(220.dp).background(tint, Forms.cookie12), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${mine.total}", color = Show.ink, style = MaterialTheme.typography.displayLarge)
                    Text("${tr("Grade")} ${mine.grade}", color = Show.ink, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(trHost(mine.title), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(trHost(mine.comment), color = Show.muted, textAlign = TextAlign.Center)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            mine.categories.forEachIndexed { i, c ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row { Text(tr(c.name), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text("${c.value}", style = MaterialTheme.typography.titleMedium) }
                    FlatBar({ c.value / 100f }, color = Show.blocks[i % 4])
                    if (c.note.isNotBlank()) Text(trHost(c.note), style = MaterialTheme.typography.bodySmall, color = Show.muted)
                }
            }
            val others = r.details.orEmpty().filter { it.id != mine.id }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                r.total?.let { Pip("${tr("Together")} $it", Show.cream) }
                others.forEach { o -> Pip("${o.name} ${o.grade}", o.colorHex?.let { hexColor(it) } ?: Show.cream) }
            }
        }
    }
}

/** Transport, progress and the four live settings, always in the same place. */
@Composable
private fun Dock(vm: PadViewModel, wide: Boolean, playing: Boolean, open: (LiveTab) -> Unit) {
    val host = vm.canControlLive
    Block(Modifier.fillMaxWidth(), corner = 40.dp, padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (playing) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (host) {
                    val going = vm.watch { it.nowPlaying.state == PlaybackState.playing }
                    RoundButton(Icons.Rounded.Replay, tr("Restart")) { vm.transport("restart") }
                    PlayCookie(going, if (wide) 88.dp else 72.dp, label = tr("Play or pause")) { vm.playOrPause() }
                    RoundButton(Icons.Rounded.SkipNext, tr("Next song")) { vm.transport("skip") }
                }
                SongProgress(vm, Modifier.weight(1f).padding(horizontal = 8.dp))
            }
            QuickTiles(vm, open)
        }
    }
}

@Composable
private fun SongProgress(vm: PadViewModel, modifier: Modifier) {
    val dur = vm.watch { it.nowPlaying.entry?.song?.durationMs }?.coerceAtLeast(1) ?: return
    val going = vm.watch { it.nowPlaying.state == PlaybackState.playing }
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(going, dur) { while (true) { pos = vm.state.value.nowPlaying.estimatedPositionMs().coerceIn(0, dur); delay(250) } }
    val seconds by remember { derivedStateOf { pos / 1000 } }
    Column(modifier) {
        // The song jumps when the finger lets go, not at every step of the drag.
        if (vm.canControlLive) ShowSlider(pos.toFloat() / dur, Modifier.fillMaxWidth(), height = 40.dp, label = tr("Position in the song"), live = false) { v -> pos = (v * dur).toLong(); vm.seek(pos) }
        else FlatBar({ pos.toFloat() / dur }, height = 16.dp)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(durationText(seconds * 1000), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text("-" + durationText(dur - seconds * 1000), style = MaterialTheme.typography.labelLarge, color = Show.muted)
        }
    }
}

/** Live values at a glance; each tile opens its tab of the live panel, in the same colour. */
@Composable
private fun QuickTiles(vm: PadViewModel, open: (LiveTab) -> Unit) {
    val np = vm.watchPlaying()
    val preset = vm.watch { presetName(it.settings.playback) }
    val wide = isWide
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveTab.entries.forEach { t ->
            val value = when (t) {
                LiveTab.Sound -> "${(np.guideVocal * 100).roundToInt()} %"
                LiveTab.Effects -> tr(preset)
                LiveTab.Sync -> if (np.lyricOffsetMs == 0) "0 ms" else "%+d ms".format(np.lyricOffsetMs)
                LiveTab.Key -> if (np.keyShift == 0) tr("Original") else "%+d".format(np.keyShift)
            }
            Tile(t.icon, tr(if (t == LiveTab.Sound) "Guide" else t.label), value, t.color, wide) { open(t) }
        }
    }
}

@Composable
private fun RowScope.Tile(icon: ImageVector, label: String, value: String, color: Color, wide: Boolean, onClick: () -> Unit) {
    val m = Modifier.weight(1f).press(onClick = onClick).clip(RoundedCornerShape(26.dp)).background(color)
    if (wide) Row(m.height(72.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(28.dp), tint = Show.ink)
        Column(Modifier.padding(start = 12.dp)) {
            Text(label, color = Show.ink.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(value, color = Show.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else Column(m.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(24.dp), tint = Show.ink)
        Text(value, color = Show.ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun stageLabel(s: PlaybackState) = when (s) {
    PlaybackState.idle -> "Waiting for a song"
    PlaybackState.preparing -> "Preparing"
    PlaybackState.countdown -> "Get ready"
    PlaybackState.playing -> "Now singing"
    PlaybackState.paused -> "Paused"
    PlaybackState.finished -> "Bravo!"
}

/** Compact player shown on the search and tonight pages. */
@Composable
fun MiniPlayer(vm: PadViewModel, onOpen: () -> Unit) {
    val np = vm.watchPlaying()
    val e = np.entry ?: return
    Row(
        Modifier.fillMaxWidth().padding(start = if (isWide) 28.dp else 16.dp, end = if (isWide) 28.dp else 16.dp, bottom = 16.dp).press(depth = 0.98f, onClick = onOpen).clip(RoundedCornerShape(32.dp)).background(Show.tangerine).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(vm, e.song, 56, 22)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(e.song.title, color = Show.ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(np.currentLine ?: e.song.artist, color = Show.ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (vm.canControlLive) {
            PlayCookie(np.state == PlaybackState.playing, 56.dp, Show.cream, label = tr("Play or pause")) { vm.playOrPause() }
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Rounded.SkipNext, tr("Next song"), color = Show.ink) { vm.transport("skip") }
        }
    }
}
