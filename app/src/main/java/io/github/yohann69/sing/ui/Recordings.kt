package io.github.yohann69.sing.ui

import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.RecordingInfo
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** One MediaPlayer for the screen; tapping another recording stops the current one. */
class RecordingPlayer {
    private var player: MediaPlayer? = null
    var playingId by mutableStateOf<Long?>(null)
        private set

    fun toggle(id: Long, url: String) {
        if (playingId == id) return stop()
        stop()
        playingId = id
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            setDataSource(url)
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stop() }
            setOnErrorListener { _, _, _ -> stop(); true }
            prepareAsync()
        }
    }

    fun stop() {
        player?.runCatching { stop(); release() }
        player = null
        playingId = null
    }
}

fun shareLink(ctx: android.content.Context, url: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url), tr("Share the recording")))
}

@Composable
fun RecordingPlayButton(vm: PadViewModel, id: Long, share: String?) {
    val player = remember { RecordingPlayer() }
    val ctx = LocalContext.current
    DisposableEffect(Unit) { onDispose { player.stop() } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SoftButton(tr(if (player.playingId == id) "Stop" else "Listen back"), if (player.playingId == id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow) { vm.client?.let { player.toggle(id, it.recordingAudioUrl(id)) } }
        share?.let { SoftButton(tr("Share"), Icons.Rounded.Share) { shareLink(ctx, it) } }
    }
}

@Composable
fun RecordingsSection(vm: PadViewModel) {
    val me by vm.singerId.collectAsState()
    val last = vm.watch { it.result?.recordingID }
    var items by remember { mutableStateOf(emptyList<RecordingInfo>()) }
    var deleting by remember { mutableStateOf<RecordingInfo?>(null) }
    val player = remember { RecordingPlayer() }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    suspend fun load() { items = runCatching { vm.client?.recordings(if (vm.isHost) null else me) }.getOrNull() ?: emptyList() }
    LaunchedEffect(me, last) { if (me != null || vm.isHost) load() }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    PanelCard(tr(if (vm.isHost) "Recordings" else "My recordings")) {
        if (items.isEmpty()) Text(tr("Nothing recorded yet. The host can turn recording on in the party settings."), color = Show.muted)
        items.take(20).forEach { r ->
            ItemRow(r.songTitle, detail = listOfNotNull(r.singers.joinToString(" & ") { it.name }.ifEmpty { null }, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(r.recordedAt.toLong())), r.score?.let { "$it " + tr("pts") }).joinToString(" · "),
                leading = { RoundButton(if (player.playingId == r.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, tr("Play"), color = accent) { vm.client?.let { player.toggle(r.id, it.recordingAudioUrl(r.id)) } } }) {
                // Kept recordings are not erased after a month.
                RoundButton(if (r.kept) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, tr(if (r.kept) "Kept: tap to let it expire" else "Keep"), size = 48.dp, color = if (r.kept) Show.butter else Show.raised) {
                    scope.launch {
                        runCatching { vm.client?.keepRecording(r.id, !r.kept) }.onSuccess { vm.showToast(if (r.kept) "This recording may be erased after a while" else "Kept: it will not be erased") }
                        load()
                    }
                }
                Spacer(Modifier.width(8.dp))
                RoundButton(Icons.Rounded.Share, tr("Share"), size = 48.dp) { vm.client?.let { shareLink(ctx, it.shareUrl(r)) } }
                if (vm.isHost) {
                    Spacer(Modifier.width(8.dp))
                    RoundButton(Icons.Rounded.Tv, tr("Replay on the TV"), size = 48.dp) { vm.replay(r.id) }
                    Spacer(Modifier.width(8.dp))
                    RoundButton(Icons.Rounded.Delete, tr("Delete"), size = 48.dp) { deleting = r }
                }
            }
        }
    }
    deleting?.let { r -> AskDialog("${tr("Delete")} “${r.songTitle}” ?", null, tr("Delete"), Icons.Rounded.Delete, Show.brick, { deleting = null }) { scope.launch { runCatching { vm.client?.deleteRecording(r.id) }; load() } } }
}
