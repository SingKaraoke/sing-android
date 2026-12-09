package io.github.yohann69.sing.ui

import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.MicOff
import io.github.yohann69.sing.protocol.MicSource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.PlaybackSettings
import io.github.yohann69.sing.protocol.micPresets
import io.github.yohann69.sing.tr
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class LiveTab(val label: String, val icon: ImageVector) {
    Sound("Sound", Icons.Rounded.GraphicEq),
    Effects("Effects", Icons.Rounded.AutoAwesome),
    Sync("Sync", Icons.Rounded.Timer),
    Key("Key", Icons.Rounded.MusicNote),
}

/** Everything a singer tweaks mid-song, one swipe away from the stage. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePanel(vm: PadViewModel, start: LiveTab, dismiss: () -> Unit) {
    val pager = rememberPagerState(start.ordinal) { LiveTab.entries.size }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1A120E),
        contentColor = Ember.text,
    ) {
        HideSystemBars()
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveTab.entries.forEach { t ->
                    val on = pager.currentPage == t.ordinal
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                            .background(if (on) Ember.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                            .clickable { scope.launch { pager.animateScrollToPage(t.ordinal) } }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon, null, tint = if (on) Ember.accentSoft else Ember.text.copy(alpha = 0.8f))
                        Text(tr(t.label), style = MaterialTheme.typography.labelLarge, color = if (on) Ember.accentSoft else Ember.text)
                    }
                }
            }
            if (!vm.canControlLive) Text(tr("Only host pads can change these. Ask the host, or pair as host."),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
            HorizontalPager(pager, Modifier.fillMaxWidth().heightIn(min = 380.dp, max = 560.dp), verticalAlignment = Alignment.Top) { page ->
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (LiveTab.entries[page]) {
                        LiveTab.Sound -> SoundTab(vm)
                        LiveTab.Effects -> EffectsTab(vm)
                        LiveTab.Sync -> SyncTab(vm)
                        LiveTab.Key -> KeyTab(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundTab(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val levels by vm.sourceLevels.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    val p = state.settings.playback
    val np = state.nowPlaying
    val host = vm.canControlLive
    val sources = state.micSources.orEmpty()
    val mine = sources.firstOrNull { it.id == vm.mySourceId }
    PanelCard {
        Text(tr("My voice"), style = MaterialTheme.typography.titleMedium)
        if (micOn && mine != null) SourceRow(vm, mine, levels[mine.id] ?: 0f, host, mineLabel = tr("This tablet"))
        else if (micOn) Text(tr("Connecting this tablet's mic…"), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f))
        if (micOn) MyLineBadge(vm)
        PhoneMicSwitch(vm, micOn)
    }
    val others = sources.filter { it.id != vm.mySourceId }
    if (others.isNotEmpty()) PanelCard {
        Text(tr("Other mics"), style = MaterialTheme.typography.titleMedium)
        others.forEach { SourceRow(vm, it, levels[it.id] ?: 0f, host) }
    }
    PanelCard {
        Text(tr("Mix"), style = MaterialTheme.typography.titleMedium)
        LiveSlider(tr("All voices"), Icons.Rounded.VolumeUp, p.micGain, host) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(micGain = v)) } }
        LiveSlider(tr("Guide vocal"), Icons.Rounded.RecordVoiceOver, np.guideVocal, host, tr("The original singer, quietly under your voice")) { vm.guideVocal(it) }
        LiveSlider(tr("Music"), Icons.Rounded.LibraryMusic, p.musicVolume, host) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(musicVolume = v)) } }
    }
    PanelCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Mic, null)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(tr("The Mac's mic"), fontWeight = FontWeight.SemiBold)
                state.mic?.let { m -> Text(m.message ?: if (m.state == "running") "${tr("Live on")} ${m.deviceName ?: tr("the Mac's mic")}" else m.state, style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f)) }
            }
            Switch(p.micEnabled, { v -> vm.updateSettings { it.copy(playback = it.playback.copy(micEnabled = v)) } }, enabled = host)
        }
        if (host) MicSection(vm, p)
    }
}

@Composable
fun PanelCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun PhoneMicSwitch(vm: PadViewModel, micOn: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.togglePhoneMic() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.PhoneAndroid, null)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(tr("Sing into this tablet"), fontWeight = FontWeight.SemiBold)
            Text(tr("Your voice goes to the Mac and out of the speakers"), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
        }
        Switch(micOn, {
            if (micOn || androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.togglePhoneMic()
            else ask.launch(android.Manifest.permission.RECORD_AUDIO)
        })
    }
}

/** One voice input: who it is, how loud it is right now, its own volume and mute. */
@Composable
private fun SourceRow(vm: PadViewModel, s: MicSource, level: Float, enabled: Boolean, mineLabel: String? = null) {
    var v by remember(s.gain) { mutableFloatStateOf(s.gain.toFloat()) }
    val lit by animateFloatAsState(level.coerceIn(0f, 1f), label = "level")
    Column(Modifier.alpha(if (enabled) 1f else 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val tint = s.colorHex?.let(::hexColor) ?: Ember.accentSoft
            Icon(if (s.kind == "phone") Icons.Rounded.PhoneAndroid else Icons.Rounded.Mic, null, tint = if (s.muted) Ember.text.copy(alpha = 0.4f) else tint)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    s.colorHex?.let { Box(Modifier.padding(end = 6.dp).size(10.dp).clip(CircleShape).background(hexColor(it))) }
                    Text(mineLabel ?: s.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = s.colorHex?.let(::hexColor) ?: Color.Unspecified)
                }
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(if (s.muted) 0f else lit).fillMaxHeight().background(if (lit > 0.9f) Color(0xFFFF6B5B) else Color(0xFF7BE07B)))
                }
            }
            Text(if (s.muted) tr("Muted") else "${(v * 100).roundToInt()}%", Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.Bold, color = Ember.accentSoft)
            FilledTonalIconButton({ vm.toggleMute(s.id) }, enabled = enabled) { Icon(if (s.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, tr(if (s.muted) "Unmute" else "Mute")) }
        }
        Slider(v, { v = it }, valueRange = 0f..1.5f, enabled = enabled && !s.muted, onValueChangeFinished = { vm.setSourceGain(s.id, v.toDouble()) })
    }
}

@Composable
private fun EffectsTab(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val p = state.settings.playback
    val host = vm.canControlLive
    val icons = mapOf("natural" to Icons.Rounded.Person, "studio" to Icons.Rounded.Mic, "hall" to Icons.Rounded.AccountBalance,
        "stadium" to Icons.Rounded.Stadium, "echo" to Icons.Rounded.SurroundSound, "radio" to Icons.Rounded.Radio)
    fun set(change: (PlaybackSettings) -> PlaybackSettings) = vm.updateSettings { it.copy(playback = change(it.playback)) }
    Text(tr("Room"), style = MaterialTheme.typography.titleMedium)
    LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxWidth().heightIn(max = 240.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), userScrollEnabled = false) {
        items(micPresets) { (k, l) ->
            val on = p.micPreset == k
            Column(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (on) Ember.accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.07f))
                    .then(if (on) Modifier.border(2.dp, Ember.accentSoft, RoundedCornerShape(20.dp)) else Modifier)
                    .clickable(enabled = host) { set { it.copy(micPreset = k) } }
                    .padding(vertical = 16.dp).alpha(if (host) 1f else 0.5f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icons[k] ?: Icons.Rounded.Mic, null, Modifier.size(30.dp))
                Spacer(Modifier.height(6.dp))
                Text(tr(l), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
    LiveSlider(tr("Reverb"), Icons.Rounded.Waves, p.micReverb, host) { v -> set { it.copy(micReverb = v) } }
    LiveSlider(tr("Echo"), Icons.Rounded.SurroundSound, p.micEcho, host) { v -> set { it.copy(micEcho = v) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Voice effects"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        val any = p.autoTune > 0 || p.voicePitch != 0.0 || p.doubler > 0 || p.telephone > 0 || p.robot > 0 || p.pitchCorrection > 0
        if (any) TextButton({ set { it.copy(autoTune = 0.0, voicePitch = 0.0, doubler = 0.0, telephone = 0.0, robot = 0.0, pitchCorrection = 0.0) } }, enabled = host) { Text(tr("All off")) }
    }
    Text(tr("Mix them as you like. The ones marked with a clock add a little delay to the voice."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
    LiveSlider("${tr("Auto-tune")} ⏱", Icons.Rounded.AutoFixHigh, p.autoTune, host, tr("Snaps every note to the melody, the famous robotic pop sound.")) { v -> set { it.copy(autoTune = v) } }
    LiveSlider("${tr("Pitch correction")} ⏱", Icons.Rounded.Tune, p.pitchCorrection, host, tr("Gently pulls the voice to the right note.")) { v -> set { it.copy(pitchCorrection = v) } }
    VoicePitch(p.voicePitch, host) { v -> set { it.copy(voicePitch = v) } }
    LiveSlider(tr("Doubler"), Icons.Rounded.People, p.doubler, host, tr("A second voice right behind yours, fuller and wider.")) { v -> set { it.copy(doubler = v) } }
    LiveSlider(tr("Telephone"), Icons.Rounded.Call, p.telephone, host, tr("A thin, old-phone sound.")) { v -> set { it.copy(telephone = v) } }
    LiveSlider(tr("Robot"), Icons.Rounded.SmartToy, p.robot, host, tr("A metallic robot voice.")) { v -> set { it.copy(robot = v) } }
}

@Composable
private fun VoicePitch(value: Double, enabled: Boolean, onCommit: (Double) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.alpha(if (enabled) 1f else 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Height, null)
            Text("${tr("Voice pitch")} ⏱", Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
            Text(if (v.roundToInt() == 0) tr("Natural") else "%+d".format(v.roundToInt()), fontWeight = FontWeight.Bold, color = Ember.accentSoft)
        }
        Slider(v, { v = it.roundToInt().toFloat() }, valueRange = -12f..12f, steps = 23, enabled = enabled, onValueChangeFinished = { onCommit(v.toDouble()) })
        Text(tr("Higher or lower, in semitones: chipmunk up, giant down."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
    }
}

@Composable
private fun SyncTab(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val np = state.nowPlaying
    val host = vm.canControlLive
    SyncCard(
        title = tr("Lyrics timing (this song)"),
        hint = tr("Lyrics show up too early? Tap Later. Too late? Tap Earlier. Saved for this song."),
        value = np.lyricOffsetMs.toDouble(),
        display = if (np.lyricOffsetMs == 0) tr("As found") else "%+d ms".format(np.lyricOffsetMs),
        enabled = host && np.entry != null,
        steps = listOf(-100, -10, 10, 100),
        earlierLater = true,
        reset = { vm.setLyricOffset(0) },
    ) { d -> vm.setLyricOffset(np.lyricOffsetMs + d) }
    val delay = state.settings.playback.roundTripLatencyMs
    SyncCard(
        title = tr("Voice and pitch guide"),
        hint = tr("Your pitch line lags behind the guide bars? Add delay. The Mac's clap test measures it for you."),
        value = delay,
        display = if (delay <= 0.0) tr("Not set") else "${delay.roundToInt()} ms",
        enabled = host,
        steps = listOf(-50, -10, 10, 50),
        earlierLater = false,
        reset = { vm.setVoiceDelay(0.0) },
    ) { d -> vm.setVoiceDelay(delay + d) }
}

@Composable
private fun SyncCard(title: String, hint: String, value: Double, display: String, enabled: Boolean, steps: List<Int>, earlierLater: Boolean, reset: () -> Unit, nudge: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp).alpha(if (enabled) 1f else 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (value != 0.0) TextButton(reset, enabled = enabled) { Text(tr("Reset")) }
        }
        Text(display, fontSize = 34.sp, fontWeight = FontWeight.Black, color = Ember.accentSoft, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.forEach { s ->
                FilledTonalButton({ nudge(s) }, Modifier.weight(1f).height(52.dp), enabled = enabled, contentPadding = PaddingValues(0.dp)) {
                    Text("%+d".format(s), fontWeight = FontWeight.Bold)
                }
            }
        }
        if (earlierLater) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(tr("Earlier"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Ember.text.copy(alpha = 0.6f))
            Text(tr("Later"), style = MaterialTheme.typography.labelMedium, color = Ember.text.copy(alpha = 0.6f))
        }
        Text(hint, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.7f))
    }
}

@Composable
private fun KeyTab(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    val np = state.nowPlaying
    val host = vm.canControlLive
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)) {
        Text(tr("Key"), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            FilledTonalIconButton({ vm.setKey(np.keyShift - 1) }, Modifier.size(64.dp), enabled = host && np.keyShift > -6) { Icon(Icons.Rounded.Remove, tr("Lower")) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (np.keyShift == 0) tr("Original") else "%+d".format(np.keyShift), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Ember.accentSoft)
                Text(tr("semitones"), style = MaterialTheme.typography.labelMedium, color = Ember.text.copy(alpha = 0.6f))
            }
            FilledTonalIconButton({ vm.setKey(np.keyShift + 1) }, Modifier.size(64.dp), enabled = host && np.keyShift < 6) { Icon(Icons.Rounded.Add, tr("Higher")) }
        }
        Slider(np.keyShift.toFloat(), { vm.setKey(it.roundToInt()) }, valueRange = -6f..6f, steps = 11, enabled = host)
        var smart by remember { mutableStateOf<io.github.yohann69.sing.protocol.SmartKey?>(null) }
        val song = np.entry?.song?.id
        LaunchedEffect(song, me) { smart = if (song != null && me != null) runCatching { vm.client?.smartKey(song, me!!) }.getOrNull() else null }
        smart?.takeIf { it.semitones != 0 && it.semitones != np.keyShift }?.let { k ->
            AssistChip({ vm.setKey(k.semitones) }, { Text("${tr("Try")} %+d · ${k.reason}".format(k.semitones), maxLines = 2) }, enabled = host, leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) })
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)) {
        Text(tr("Tempo"), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            FilledTonalIconButton({ vm.setTempo(np.tempo - 0.05) }, Modifier.size(56.dp), enabled = host) { Icon(Icons.Rounded.Remove, tr("Slower")) }
            Text("${(np.tempo * 100).roundToInt()}%", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 28.sp, fontWeight = FontWeight.Black)
            FilledTonalIconButton({ vm.setTempo(np.tempo + 0.05) }, Modifier.size(56.dp), enabled = host) { Icon(Icons.Rounded.Add, tr("Faster")) }
        }
        if (np.tempo != 1.0) TextButton({ vm.setTempo(1.0) }, enabled = host) { Text(tr("Back to normal speed")) }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)) {
        Text(tr("Practice"), style = MaterialTheme.typography.titleMedium)
        if (np.loopStartMs != null) Button({ vm.stopLoop() }, enabled = host) { Icon(Icons.Rounded.Stop, null); Spacer(Modifier.width(6.dp)); Text(tr("Stop the loop")) }
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ vm.loopLines(1) }, enabled = host) { Icon(Icons.Rounded.Repeat, null); Spacer(Modifier.width(6.dp)); Text(tr("This line")) }
            OutlinedButton({ vm.loopLines(4) }, enabled = host) { Text(tr("Next 4 lines")) }
        }
        Text(tr("A practice loop is not saved to the stats or recorded."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f))
    }
}

@Composable
fun LiveSlider(label: String, icon: ImageVector, value: Double, enabled: Boolean, hint: String? = null, onCommit: (Double) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.alpha(if (enabled) 1f else 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Text(label, Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
            Text("${(v * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Ember.accentSoft)
        }
        Slider(v, { v = it }, enabled = enabled, onValueChangeFinished = { onCommit(v.toDouble()) })
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f)) }
    }
}

fun presetName(p: PlaybackSettings) = micPresets.firstOrNull { it.first == p.micPreset }?.second ?: p.micPreset

/** This tablet's colour on the TV pitch guide while several mics sing, so the singer finds their own line. */
@Composable
fun MyLineBadge(vm: PadViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    val score by vm.myLiveScore.collectAsState()
    val hex = state.micSources?.firstOrNull { it.id == vm.mySourceId }?.colorHex
    if (!micOn || hex == null) return
    val c = hexColor(hex)
    Row(
        modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.18f)).border(1.5.dp, c, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(c))
        Text(tr("Your line on the TV pitch guide"), Modifier.padding(start = 8.dp), color = c, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (score != null && !state.settings.tv.justForFun) Text("$score", Modifier.padding(start = 10.dp), color = c, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
    }
}
