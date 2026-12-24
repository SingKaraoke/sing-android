package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PlaybackSettings
import io.github.yohann69.sing.protocol.SingerPrefs
import io.github.yohann69.sing.protocol.YearInKaraoke
import io.github.yohann69.sing.protocol.micPresets
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import io.github.yohann69.sing.watchPlaying
import kotlinx.coroutines.launch

/** Asks for a profile's PIN, wherever it was picked. */
@Composable
fun PinDialog(vm: PadViewModel) {
    val s by vm.pinFor.collectAsState()
    val singer = s ?: return
    var pin by remember(singer.id) { mutableStateOf("") }
    androidx.compose.ui.window.Dialog({ vm.cancelPin() }) {
        HideSystemBars()
        Block(Modifier.widthIn(max = 480.dp), corner = 40.dp, padding = 28.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Face(singer, 96)
                Text("${tr("PIN for")} ${singer.name}", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                PinField(pin, "") { pin = it }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftButton(tr("Cancel"), modifier = Modifier.weight(1f), height = 60.dp) { vm.cancelPin() }
                    BigButton(tr("Unlock"), modifier = Modifier.weight(1f), height = 60.dp, color = hexColor(singer.colorHex), enabled = pin.length >= 4) { vm.unlock(pin); pin = "" }
                }
            }
        }
    }
}

@Composable
fun PinField(pin: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) =
    OutlinedTextField(pin, { onChange(it.filter(Char::isDigit).take(6)) }, modifier, label = if (label.isEmpty()) null else ({ Text(label) }), singleLine = true, shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.headlineSmall, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))

private fun noteName(m: Double): String {
    val names = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
    val n = Math.round(m).toInt()
    return names[((n % 12) + 12) % 12] + (n / 12 - 1)
}

@Composable
fun YearCard(y: YearInKaraoke) = Block(Modifier.fillMaxWidth(), Show.butter) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${y.year} in karaoke", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${y.songs} songs · ${y.minutes} minutes · ${y.nights} nights", fontWeight = FontWeight.SemiBold)
        y.topSong?.let { Text("${tr("Most sung:")} $it") }
        y.topArtist?.let { Text("${tr("Favourite artist:")} $it") }
        if (y.bestScore != null && y.bestScoreSong != null) Text("${tr("Best score:")} ${y.bestScore} · ${y.bestScoreSong}")
        y.favoriteDuetPartner?.let { Text("${tr("Favourite duet partner:")} $it") }
    }
}

/** The current singer's own profile: privacy, sound, PIN and their year. */
@Composable
fun ProfileDialog(vm: PadViewModel, dismiss: () -> Unit) {
    val me by vm.singerId.collectAsState()
    val singer = vm.watch(me) { st -> st.singers.firstOrNull { it.id == me } }
    if (singer == null) { LaunchedEffect(Unit) { dismiss() }; return }
    var p by remember { mutableStateOf(singer.prefs ?: SingerPrefs()) }
    var year by remember { mutableStateOf<YearInKaraoke?>(null) }
    var pin by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(singer.id) { year = runCatching { vm.client?.singerStats(singer.id) }.getOrNull()?.year }
    fun save(n: SingerPrefs) { p = n; scope.launch { runCatching { vm.client?.updateSingerPrefs(singer.id, n) }.onFailure { vm.showToast(it.message ?: "") } } }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideSystemBars()
        Box(Modifier.fillMaxSize()) {
            ShowBackdrop()
            LazyVerticalStaggeredGrid(StaggeredGridCells.Adaptive(420.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(28.dp), verticalItemSpacing = 16.dp, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Face(singer, 88)
                        Text(singer.name, Modifier.weight(1f).padding(start = 20.dp), style = MaterialTheme.typography.displaySmall)
                        RoundButton(Icons.Rounded.Close, tr("Close"), size = 64.dp, onClick = dismiss)
                    }
                }
                year?.let { y -> item { YearCard(y) } }
                item {
                    PanelCard(tr("Privacy")) {
                        ToggleRow(tr("Hide my score"), p.hideScore) { save(p.copy(hideScore = it)) }
                        ToggleRow(tr("Leave me out of leaderboards"), p.hideFromLeaderboard) { save(p.copy(hideFromLeaderboard = it)) }
                        ToggleRow(tr("Leave me out of the stats"), p.hideStats) { save(p.copy(hideStats = it)) }
                    }
                }
                item {
                    PanelCard(tr("My mic effect")) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Chip(tr("Party setting"), p.micPreset == null) { save(p.copy(micPreset = null)) }
                            micPresets.forEach { (k, l) -> Chip(tr(l), p.micPreset == k) { save(p.copy(micPreset = k)) } }
                        }
                    }
                }
                item {
                    PanelCard(tr("Key for my songs: ").trim(' ', ':')) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoundButton(Icons.Rounded.Remove, tr("Lower"), size = 64.dp) { save(p.copy(keyOffset = (p.keyOffset - 1).coerceAtLeast(-6))) }
                            Text(if (p.keyOffset == 0) tr("Original") else "%+d".format(p.keyOffset), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                            RoundButton(Icons.Rounded.Add, tr("Higher"), size = 64.dp) { save(p.copy(keyOffset = (p.keyOffset + 1).coerceAtMost(6))) }
                        }
                        if (p.rangeLow != null && p.rangeHigh != null) Text("${tr("Comfortable range:")} ${noteName(p.rangeLow!!)} – ${noteName(p.rangeHigh!!)}", color = Show.muted)
                    }
                }
                item {
                    PanelCard(tr("Profile PIN")) {
                        PinField(pin, tr(if (p.hasPIN) "PIN set, type a new one" else "Add a PIN")) { pin = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BigButton(tr(if (p.hasPIN) "Change PIN" else "Set PIN"), height = 56.dp, enabled = pin.length >= 4) { val n = pin; scope.launch { runCatching { vm.client?.setSingerPIN(singer.id, n) }.onSuccess { p = p.copy(hasPIN = true) }.onFailure { vm.showToast(it.message ?: "") } }; pin = "" }
                            if (p.hasPIN) SoftButton(tr("Remove PIN"), height = 56.dp, tint = Show.brick) { scope.launch { runCatching { vm.client?.setSingerPIN(singer.id, null) }.onSuccess { p = p.copy(hasPIN = false) } } }
                        }
                    }
                }
            }
        }
    }
}

/** Mic inputs: per-mic volume, which mic each singer uses, pitch correction. */
@Composable
fun MicSection(vm: PadViewModel, p: PlaybackSettings) {
    val meters by vm.meters.collectAsState()
    val channels = meters.size.coerceAtLeast(1)
    if (channels < 2) return
    ToggleRow(tr("Separate volume per mic"), p.separateMics) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(separateMics = v)) } }
    if (p.separateMics) for (c in 0 until channels.coerceAtMost(4)) SliderBlock("${tr("Mic")} ${c + 1}", null, p.micChannelGains.getOrElse(c) { 1.0 }, 0f..1.5f, 0f, true, { "$it %" }, scale = 100f) { v ->
        vm.updateSettings { s -> s.copy(playback = s.playback.copy(micChannelGains = List(4) { i -> if (i == c) v else s.playback.micChannelGains.getOrElse(i) { 1.0 } })) }
    }
    for (slot in 0 until channels.coerceAtMost(4)) {
        Text(if (slot == 0) tr("First singer") else "${tr("Singer")} ${slot + 1}", style = MaterialTheme.typography.titleSmall)
        Segments((0 until channels.coerceAtMost(4)).map { it to "${tr("Mic")} ${it + 1}" }, p.micSlots.getOrElse(slot) { slot }, Modifier.fillMaxWidth()) { c ->
            vm.updateSettings { s -> s.copy(playback = s.playback.copy(micSlots = List(4) { i -> if (i == slot) c else s.playback.micSlots.getOrElse(i) { i } })) }
        }
    }
}

/** Big synced lyrics for whoever holds this device while they sing. */
@Composable
fun TeleprompterDialog(vm: PadViewModel, dismiss: () -> Unit) {
    val lyrics by vm.lyrics.collectAsState()
    val np = vm.watchPlaying()
    val names = vm.watch { it.settings.tv.showSingerNames }
    val k by vm.lyricScale.collectAsState()
    val size = ((if (isWide) 84f else 44f) * k).sp
    // A phone stays upright, except to read the lyrics in big.
    val activity = androidx.activity.compose.LocalActivity.current
    val phone = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp < 600
    DisposableEffect(activity) {
        if (phone) activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        onDispose { if (phone && activity?.isChangingConfigurations == false) activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideSystemBars()
        Box(Modifier.fillMaxSize().background(Show.night).pinchLyrics(vm)) {
            val l = lyrics
            if (l != null && l.lines.isNotEmpty()) LyricsStage(l, vm::songSeconds, size, Modifier.padding(horizontal = if (isWide) 64.dp else 20.dp), voices = names, after = 3)
            else Text(np.currentLine ?: "♪", style = LyricStyle.copy(fontSize = size, lineHeight = size * 1.2f), textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(32.dp))
            RoundButton(Icons.Rounded.Close, tr("Close"), Modifier.align(Alignment.TopEnd).padding(24.dp), size = 64.dp, onClick = dismiss)
        }
    }
}
