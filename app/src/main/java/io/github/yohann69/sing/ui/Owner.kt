package io.github.yohann69.sing.ui

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.ClearCacheRequest
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun RatingRow(vm: PadViewModel, songId: Long) {
    val ratings by vm.ratings.collectAsState()
    val r = ratings[songId]
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Mark(if (r?.favorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, tr("Favorite"), r?.favorite == true, Show.tangerine) { vm.rate(songId) { it.copy(favorite = !it.favorite) } }
        Mark(Icons.Rounded.ThumbUp, tr("Like"), r?.value == 1, Show.mint) { vm.rate(songId) { it.copy(value = if (it.value == 1) 0 else 1) } }
        Mark(Icons.Rounded.ThumbDown, tr("Dislike"), r?.value == -1, Show.butter) { vm.rate(songId) { it.copy(value = if (it.value == -1) 0 else -1) } }
        Mark(Icons.Rounded.VisibilityOff, tr("Never suggest"), r?.neverSuggest == true, Show.lilac) { vm.rate(songId) { it.copy(neverSuggest = !it.neverSuggest) } }
    }
}

@Composable
private fun Mark(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, color: Color, onClick: () -> Unit) =
    Box(Modifier.size(60.dp).press(depth = 0.8f, onClick = onClick).clip(if (on) Forms.cookie else CircleShape).background(if (on) color else Show.raised), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(28.dp), tint = if (on) Show.ink else Show.cream)
    }

private val categoryColors = mapOf("stems" to Show.tangerine, "analysis" to Show.butter, "translations" to Show.lilac, "artwork" to Show.mint, "recordings" to Show.brick, "models" to Show.cream, "database" to Show.mint, "backups" to Show.muted)

/** The owner's part of the settings: storage, paired devices, limits; behind the owner PIN when the Mac has one. */
@Composable
fun OwnerPanel(vm: PadViewModel, padding: PaddingValues) {
    val overview by vm.owner.collectAsState()
    val locked by vm.ownerLocked.collectAsState()
    val settings = vm.watch { it.settings }
    val ctx = LocalContext.current
    fun size(b: Long) = Formatter.formatShortFileSize(ctx, b)
    var pin by remember { mutableStateOf("") }
    var unpair by remember { mutableStateOf<io.github.yohann69.sing.protocol.PadInfo?>(null) }
    var confirm by remember { mutableStateOf<ClearCacheRequest?>(null) }
    LaunchedEffect(Unit) { vm.loadOwner() }
    var audit by remember { mutableStateOf(emptyList<io.github.yohann69.sing.protocol.AuditEntry>()) }
    var models by remember { mutableStateOf(emptyList<io.github.yohann69.sing.protocol.ModelInfo>()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(overview) { if (overview != null) models = runCatching { vm.client?.models() }.getOrNull() ?: emptyList() }
    LaunchedEffect(overview) { if (overview != null) audit = runCatching { vm.client?.auditLog() }.getOrNull() ?: emptyList() }
    run {
        run {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (locked) {
                    item {
                        PanelCard {
                            PinField(pin, tr("Owner PIN")) { pin = it }
                            BigButton(tr("Unlock"), Icons.Rounded.LockOpen, enabled = pin.length >= 4) { vm.unlockOwner(pin); pin = "" }
                            Text(tr("Set on the Mac in Settings, Owner."), color = Show.muted)
                        }
                    }
                    return@LazyColumn
                }
                val o = overview ?: return@LazyColumn
                val st = o.storage
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row { Text(size(st.totalBytes), style = MaterialTheme.typography.displaySmall); Spacer(Modifier.width(8.dp)); Text(tr("used by Sing!"), Modifier.align(Alignment.Bottom)) }
                            Text("${size(st.diskFreeBytes)} ${tr("free on disk")}", color = if (st.lowDisk) Show.brick else Show.muted)
                            st.limitBytes?.let { FlatBar({ st.totalBytes.toFloat() / it }) }
                            if (st.lowDisk) Text(tr("The disk is almost full. Clear some cache below."), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                items(st.categories) { c ->
                    ItemRow(trHost(c.name), detail = "${size(c.bytes)} · ${c.items}", leading = { Box(Modifier.size(28.dp).background(categoryColors[c.id] ?: Show.muted, Forms.cookie)) }) {
                        if (c.clearable && c.bytes > 0) SoftButton(tr("Clear"), height = 44.dp) { confirm = ClearCacheRequest(category = c.id) }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton(tr("Not sung for 90 days"), Icons.Rounded.Delete) { confirm = ClearCacheRequest(notPlayedForDays = 90) }
                        SoftButton(tr("Every cache"), Icons.Rounded.Delete) { confirm = ClearCacheRequest() }
                    }
                }
                item { Heading(tr("Biggest songs")) }
                items(st.biggestSongs.take(10)) { s ->
                    ItemRow(s.title, detail = "${s.artist} · ${size(s.bytes)}") { RoundButton(Icons.Rounded.Delete, tr("Clear"), size = 48.dp) { confirm = ClearCacheRequest(songID = s.id) } }
                }
                item { Heading(tr("AI models")) }
                items(models) { m -> ItemRow(m.name, detail = "${trHost(m.task)} · ${size(m.bytes)}") { SoftButton(tr("Remove"), height = 44.dp, tint = Show.brick) { scope.launch { runCatching { vm.client?.removeModel(m.name) }; models = runCatching { vm.client?.models() }.getOrNull() ?: emptyList() } } } }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton(tr("Reinstall shipped models")) { scope.launch { runCatching { vm.client?.reinstallModels() }; models = runCatching { vm.client?.models() }.getOrNull() ?: emptyList() } }
                        SoftButton(tr("Check caches")) { scope.launch { runCatching { vm.client?.checkCaches() }; vm.showToast("Checking every song cache") } }
                    }
                }
                item { Heading(tr("Who can change what")) }
                listOf("tv" to "TV display", "playback" to "Playback and mics", "queue" to "Queue rules", "theme" to "Theme").forEach { (k, l) ->
                    item {
                        Text(tr(l), Modifier.padding(top = 8.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                        Segments(listOf("guests" to tr("Guests"), "hosts" to tr("Hosts"), "mac" to tr("Mac")), settings.locks[k] ?: "hosts", Modifier.fillMaxWidth()) { v -> vm.updateOwnerSettings { s -> s.copy(locks = s.locks + (k to v)) } }
                    }
                }
                item { Heading(tr("Activity")) }
                items(audit.take(40)) { e -> ItemRow("${e.who} ${e.action}", detail = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(e.at.toLong()))) }
                item { Heading(tr("Paired devices")) }
                items(o.pads) { p ->
                    ItemRow(p.name, detail = tr(if (p.role.name == "host") "Host" else "Guest") + if (p.connected) " · " + tr("connected") else "") { SoftButton(tr("Unpair"), height = 44.dp, tint = Show.brick) { unpair = p } }
                }
                val s = settings
                item { Heading(tr("Storage limits")) }
                item { Stepper(tr("Cache limit"), s.storage.limitGB, if (s.storage.limitGB == 0.0) tr("No limit") else "${s.storage.limitGB.toInt()} GB", 5.0) { v -> vm.updateOwnerSettings { it.copy(storage = it.storage.copy(limitGB = v)) } } }
                item { Stepper(tr("Stems limit"), s.storage.stemsLimitGB, if (s.storage.stemsLimitGB == 0.0) tr("No limit") else "${s.storage.stemsLimitGB.toInt()} GB", 5.0) { v -> vm.updateOwnerSettings { it.copy(storage = it.storage.copy(stemsLimitGB = v)) } } }
                item { ToggleRow(tr("Free space automatically"), s.storage.autoFree) { v -> vm.updateOwnerSettings { it.copy(storage = it.storage.copy(autoFree = v)) } } }
                item { Heading(tr("Processing")) }
                item { ToggleRow(tr("Process the whole library in the background"), s.system.processLibraryInBackground) { v -> vm.updateOwnerSettings { it.copy(system = it.system.copy(processLibraryInBackground = v)) } } }
                item { ToggleRow(tr("Pause processing while someone sings"), s.system.pauseProcessingWhileSinging) { v -> vm.updateOwnerSettings { it.copy(system = it.system.copy(pauseProcessingWhileSinging = v)) } } }
                item { Heading(tr("Privacy")) }
                item { ToggleRow(tr("Family mode"), s.privacy.familyMode) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(familyMode = v)) } } }
                item { ToggleRow(tr("Save history and stats"), s.privacy.keepHistory) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(keepHistory = v)) } } }
                item { ToggleRow(tr("Guests can see stats"), s.privacy.guestsSeeStats) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(guestsSeeStats = v)) } } }
                item { ToggleRow(tr("Guests can request songs"), s.privacy.guestsCanRequest) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(guestsCanRequest = v)) } } }
                item { ToggleRow(tr("Guests control the live show (volumes, effects, sync, key, queue)"), s.privacy.guestsControlLive) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(guestsControlLive = v)) } } }
                item { ToggleRow(tr("The Sing! app joins as host with the TV's QR code"), s.privacy.appsJoinAsHost) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(appsJoinAsHost = v)) } } }
                item { ToggleRow(tr("Guests can add themselves"), s.privacy.guestsCanCreateSingers) { v -> vm.updateOwnerSettings { it.copy(privacy = it.privacy.copy(guestsCanCreateSingers = v)) } } }
                item { Heading(tr("Network")) }
                item { Stepper(tr("Paired devices allowed"), s.network.maxPads.toDouble(), if (s.network.maxPads == 0) tr("No limit") else "${s.network.maxPads}", 1.0) { v -> vm.updateOwnerSettings { it.copy(network = it.network.copy(maxPads = v.toInt())) } } }
            }
        }
    }
    unpair?.let { p -> AskDialog("${tr("Unpair")} ${p.name} ?", null, tr("Unpair"), Icons.Rounded.LinkOff, Show.brick, { unpair = null }) { vm.unpair(p.id) } }
    confirm?.let { r -> AskDialog(tr("Clear this cache?"), tr("Songs are processed again the next time they are queued. Music files, history and favorites stay."), tr("Clear"), Icons.Rounded.Delete, Show.brick, { confirm = null }) { vm.clearCache(r) } }
}

@Composable
private fun Stepper(label: String, value: Double, display: String, step: Double, allowNegative: Boolean = false, onChange: (Double) -> Unit) =
    ItemRow(label, detail = display) {
        RoundButton(Icons.Rounded.Remove, "−", size = 52.dp) { onChange(if (allowNegative) value - step else (value - step).coerceAtLeast(0.0)) }
        Spacer(Modifier.width(8.dp))
        RoundButton(Icons.Rounded.Add, "+", size = 52.dp) { onChange(value + step) }
    }

@Composable
fun SongSettingsDialog(vm: PadViewModel, songId: Long, dismiss: () -> Unit) {
    var s by remember { mutableStateOf<io.github.yohann69.sing.protocol.SongSettings?>(null) }
    LaunchedEffect(songId) { s = runCatching { vm.client?.songSettings(songId) }.getOrNull() }
    AskDialog(tr("Song settings"), null, tr("Save"), Icons.Rounded.Tune, accent, dismiss, enabled = s != null, content = {
        val cur = s
        if (cur == null) Text(tr("Loading…")) else Column {
            Stepper(tr("Lyric timing"), cur.lyricOffsetMs.toDouble(), if (cur.lyricOffsetMs == 0) tr("As found") else "%+d ms".format(cur.lyricOffsetMs), 100.0, allowNegative = true) { s = cur.copy(lyricOffsetMs = it.toInt()) }
            Stepper(tr("Key"), cur.keyShift.toDouble(), if (cur.keyShift == 0) tr("Original") else "%+d".format(cur.keyShift), 1.0, allowNegative = true) { s = cur.copy(keyShift = it.toInt().coerceIn(-6, 6)) }
            Stepper(tr("Tempo"), cur.tempo, "${(cur.tempo * 100).roundToInt()} %", 0.05) { s = cur.copy(tempo = it.coerceIn(0.75, 1.25)) }
            ToggleRow(tr("Hide in family mode"), cur.hiddenInFamilyMode) { s = cur.copy(hiddenInFamilyMode = it) }
            ToggleRow(tr("Keep stems"), cur.pinned) { s = cur.copy(pinned = it) }
        }
    }) { s?.let { v -> vm.saveSongSettings(songId, v) } }
}

/** Corrects the title, artist, album, year or genre of a song, or takes it out of the library. */
@Composable
fun SongInfoDialog(vm: PadViewModel, song: io.github.yohann69.sing.protocol.SongSummary, dismiss: () -> Unit, gone: () -> Unit) {
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(song.artist) }
    var album by remember { mutableStateOf(song.album.orEmpty()) }
    var year by remember { mutableStateOf(song.year?.toString().orEmpty()) }
    var genre by remember { mutableStateOf(song.genre.orEmpty()) }
    var removing by remember { mutableStateOf(false) }
    if (removing) {
        AskDialog("${tr("Remove")} “${song.title}” ?", tr("It leaves the library and the queue. The music file and the history stay."), tr("Remove"), Icons.Rounded.Delete, Show.brick, dismiss) { vm.removeSong(song.id); gone() }
        return
    }
    AskDialog(tr("Correct this song"), null, tr("Save"), Icons.Rounded.Edit, accent, dismiss, enabled = title.isNotBlank() && artist.isNotBlank(), content = {
        InfoField(tr("Title"), title) { title = it }
        InfoField(tr("Artist"), artist) { artist = it }
        InfoField(tr("Album"), album) { album = it }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoField(tr("Year"), year, Modifier.weight(1f), number = true) { year = it.filter(Char::isDigit).take(4) }
            InfoField(tr("Genre"), genre, Modifier.weight(1f)) { genre = it }
        }
        SoftButton(tr("Remove from the library"), Icons.Rounded.Delete, Modifier.fillMaxWidth(), tint = Show.brick) { removing = true }
    }) { vm.editSong(song.id, io.github.yohann69.sing.protocol.SongInfo(title.trim(), artist.trim(), album.trim().ifEmpty { null }, year.toIntOrNull(), genre.trim().ifEmpty { null })) }
}

@Composable
private fun InfoField(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false, onChange: (String) -> Unit) =
    androidx.compose.material3.OutlinedTextField(value, onChange, modifier, label = { Text(label) }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (number) androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text))

/** Before the party: the speakers, the TV and every mic, in one go. */
@Composable
fun SoundCheckDialog(vm: PadViewModel, dismiss: () -> Unit) {
    var result by remember { mutableStateOf<io.github.yohann69.sing.protocol.SoundCheck?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun run() {
        running = true; problem = null; result = null
        scope.launch {
            runCatching { vm.client?.soundCheck() }.onSuccess { result = it }.onFailure { problem = (it as? io.github.yohann69.sing.net.ApiException)?.message ?: "Could not reach the Mac" }
            running = false
        }
    }
    val r = result
    AskDialog(tr("Sound check"), if (r == null) tr("First you hear the music, then everyone speaks into their mic.") else null, tr(if (r == null && problem == null) "Start" else "Again"), Icons.Rounded.GraphicEq, Show.mint, dismiss, enabled = !running, stay = true, content = {
        if (running) { Text(tr("Listen to the music, then speak into each mic…"), style = MaterialTheme.typography.titleMedium); FlatBar({ 1f }) }
        problem?.let { Text(trHost(it), color = Show.brick) }
        r?.let {
            CheckRow(it.musicVolume > 0.05, tr("Sound"), listOfNotNull(it.outputName, when {
                it.musicVolume <= 0.05 -> tr("The music volume is at zero.")
                it.outputKind == "airplay" -> tr("AirPlay always adds about two seconds: plug the speakers into the Mac instead.")
                it.outputKind == "bluetooth" -> tr("Bluetooth speakers add 150 to 300 ms: use a cable (jack, USB or HDMI) to sing live.")
                else -> null
            }).joinToString(" · "))
            CheckRow(it.tvOn, tr("TV"), tr(if (it.tvOn) "The TV window is open." else "The TV window is closed: open it on the Mac."))
            if (it.mics.isEmpty()) CheckRow(false, tr("Mics"), tr("No mic is on."))
            it.mics.forEach { m -> CheckRow(m.heard, m.name, if (m.heard) tr("Heard") else m.problem?.let(::trHost) ?: tr("Not heard: speak louder or turn it up.")) }
        }
    }) { run() }
}

@Composable
private fun CheckRow(ok: Boolean, title: String, detail: String) =
    ItemRow(title, detail = detail, leading = { Box(Modifier.size(44.dp).background(if (ok) Show.mint else Show.brick, Forms.cookie), contentAlignment = Alignment.Center) { Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh, null, tint = Show.ink) } })
