package io.github.yohann69.sing.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PlaybackState
import io.github.yohann69.sing.tr
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Home: the song being sung, big lyrics, transport, and one-tap shortcuts into the live panel. */
@Composable
fun StageScreen(vm: PadViewModel, wide: Boolean, openPanel: (LiveTab) -> Unit) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    var prompter by remember { mutableStateOf(false) }
    if (prompter) TeleprompterDialog(vm) { prompter = false }
    var dragged by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = { if (dragged < -120f) openPanel(LiveTab.Sync) },
        ) { _, dy -> dragged += dy }
    }) {
        BlobBackground(np.entry?.song?.palette)
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SongHeader(vm) { prompter = true }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { StageLyrics(vm) }
                SongProgress(vm)
                if (vm.canControlLive) Transport(vm)
                QuickTiles(vm, openPanel)
                Row(Modifier.fillMaxWidth().clickable { openPanel(LiveTab.Sync) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Ember.text.copy(alpha = 0.6f))
                    Text(tr("Swipe up for live settings"), style = MaterialTheme.typography.labelMedium, color = Ember.text.copy(alpha = 0.6f))
                }
            }
            if (wide) GlassCard(Modifier.width(400.dp).fillMaxHeight()) {
                Column {
                    Text(tr("Up next"), style = MaterialTheme.typography.titleMedium)
                    if (state.queue.isEmpty()) Text(tr("Nobody is queued. Be the first!"), color = Ember.text.copy(alpha = 0.7f))
                    LazyColumn { itemsIndexed(state.queue) { i, e -> QueueRow(vm, i, e, compact = true) } }
                }
            }
        }
    }
}

@Composable
private fun SongHeader(vm: PadViewModel, teleprompter: () -> Unit) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    Row(verticalAlignment = Alignment.CenterVertically) {
        Artwork(vm, np.entry?.song, 64, 14)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(tr(stageLabel(np.state)).uppercase(), style = MaterialTheme.typography.labelSmall, color = Ember.text.copy(alpha = 0.7f))
            Text(np.entry?.song?.title ?: tr("Nothing playing"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(np.entry?.song?.artist ?: tr("Swipe right to search and queue a song"), style = MaterialTheme.typography.bodyMedium, color = Ember.text.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                np.entry?.singers?.forEach { s -> Spacer(Modifier.width(8.dp)); SingerDot(s, 10); Spacer(Modifier.width(4.dp)); Text(s.name, style = MaterialTheme.typography.labelLarge) }
            }
        }
        IconButton(teleprompter) { Icon(Icons.Rounded.Fullscreen, tr("Teleprompter")) }
    }
    if (np.state == PlaybackState.preparing) np.entry?.song?.let { s ->
        LinearProgressIndicator({ (state.preparing(s.id) ?: 0.0).toFloat() }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun StageLyrics(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val np = state.nowPlaying
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(33) } }
    val pos = np.estimatedPositionMs(now) / 1000.0
    val r = state.result?.takeIf { np.state == PlaybackState.finished }
    if (r != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(r.total?.toString() ?: "♪", fontSize = 72.sp, fontWeight = FontWeight.Black)
            Text(r.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(r.comment, color = Ember.text.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            Text(r.categories.joinToString("  ·  ") { "${it.name} ${it.value}" }, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            r.perSinger?.takeIf { it.size > 1 }?.let { parts -> Text(parts.joinToString("  ·  ") { "${it.name} ${it.count}" }, fontWeight = FontWeight.SemiBold) }
            r.applause?.let { Text("👏 $it", fontWeight = FontWeight.SemiBold) }
            r.recordingID?.let { id -> RecordingPlayButton(vm, id, r.shareURL) }
        }
        return
    }
    if (np.entry == null) {
        Text(tr("Swipe right to find a song, left to see the queue"), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = Ember.text.copy(alpha = 0.7f))
        return
    }
    val big = LyricStyle.copy(fontSize = 32.sp, lineHeight = 40.sp, textAlign = TextAlign.Center)
    val small = LyricStyle.copy(fontSize = 20.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val l = lyrics
        val i = l?.lineIndex(pos + 0.15)
        val pause = l?.breakProgress(pos)
        if (pause != null) PauseDots(pause, 20)
        else AnimatedContent(i, transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) }, label = "line") { idx ->
            Text(
                if (l != null && idx != null) karaoke(l.lines[idx], pos, voiceColor(l, l.lines[idx], state.settings.tv.showSingerNames))
                else androidx.compose.ui.text.buildAnnotatedString { append(np.currentLine ?: "♪") },
                style = big, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (pause == null && i != null) {
            l?.lines?.getOrNull(i)?.romanization?.let { Text(it, style = small, color = Ember.text.copy(alpha = 0.75f)) }
            l?.lines?.getOrNull(i)?.translation?.let { Text(it, style = small.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = Ember.accentSoft) }
        }
        val next = (i?.let { idx -> l?.lines?.getOrNull(idx + 1)?.takeIf { !l.hasBreak(idx + 1) } } ?: l?.lines?.firstOrNull()?.takeIf { i == null && !l.hasBreak(0) })?.takeIf { pause == null }
        next?.let { Text(it.text, style = small, color = Ember.text.copy(alpha = 0.5f)) }
    }
}

@Composable
private fun SongProgress(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    val song = np.entry?.song ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val pos = np.estimatedPositionMs(now)
    val dur = song.durationMs.coerceAtLeast(1)
    Column {
        LinearProgressIndicator({ (pos.toFloat() / dur).coerceIn(0f, 1f) }, Modifier.fillMaxWidth(), color = Color.White, trackColor = Color.White.copy(alpha = 0.15f))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(durationText(pos.coerceIn(0L, dur)), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("-" + durationText((dur - pos).coerceAtLeast(0L)), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Transport(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton({ vm.transport("restart") }, Modifier.size(56.dp)) { Icon(Icons.Rounded.Replay, tr("Restart")) }
        FilledIconButton({ vm.transport("pause") }, Modifier.size(76.dp)) {
            Icon(if (state.nowPlaying.state == PlaybackState.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, tr("Play or pause"), Modifier.size(40.dp))
        }
        FilledTonalIconButton({ vm.transport("skip") }, Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, tr("Next song")) }
    }
}

/** Live values at a glance; each tile opens its tab of the live panel. */
@Composable
private fun QuickTiles(vm: PadViewModel, open: (LiveTab) -> Unit) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    val p = state.settings.playback
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile(Icons.Rounded.Timer, tr("Sync"), if (np.lyricOffsetMs == 0) "0 ms" else "%+d ms".format(np.lyricOffsetMs)) { open(LiveTab.Sync) }
        Tile(Icons.Rounded.AutoAwesome, tr("Effects"), tr(presetName(p))) { open(LiveTab.Effects) }
        Tile(Icons.Rounded.MusicNote, tr("Key"), if (np.keyShift == 0) "0" else "%+d".format(np.keyShift)) { open(LiveTab.Key) }
        Tile(Icons.Rounded.GraphicEq, tr("Guide"), "${(np.guideVocal * 100).roundToInt()}%") { open(LiveTab.Sound) }
    }
}

@Composable
private fun RowScope.Tile(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.1f)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Ember.accentSoft)
        Text(value, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Ember.text.copy(alpha = 0.65f), maxLines = 1)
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

/** Compact player shown on the search and queue pages. */
@Composable
fun MiniPlayer(vm: PadViewModel, onOpen: () -> Unit) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF2B1F1A)).clickable(onClick = onOpen).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(vm, np.entry?.song, 40, 10)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(np.entry?.song?.title ?: tr("Nothing playing"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(np.currentLine ?: np.entry?.song?.artist ?: tr("Queue a song"), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (vm.canControlLive && np.entry != null) {
            IconButton({ vm.transport("pause") }) { Icon(if (np.state == PlaybackState.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, tr("Play or pause")) }
            IconButton({ vm.transport("skip") }) { Icon(Icons.Rounded.SkipNext, tr("Next song")) }
        }
    }
}
