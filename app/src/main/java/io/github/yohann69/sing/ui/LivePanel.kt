package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.MicSource
import io.github.yohann69.sing.protocol.PlaybackSettings
import io.github.yohann69.sing.protocol.micPresets
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import io.github.yohann69.sing.watchPlaying
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The four live tabs; the colour is the same on the stage's tile and in the panel. */
enum class LiveTab(val label: String, val icon: ImageVector, val color: Color) {
    Sound("Sound", Icons.Rounded.GraphicEq, Show.tangerine),
    Effects("Effects", Icons.Rounded.AutoAwesome, Show.lilac),
    Sync("Sync", Icons.Rounded.Timer, Show.mint),
    Key("Key", Icons.Rounded.MusicNote, Show.butter),
}

/** Everything a singer tweaks mid-song, one swipe away from the stage. Two columns on a tablet. */
@Composable
fun LivePanel(vm: PadViewModel, start: LiveTab, dismiss: () -> Unit) {
    val pager = rememberPagerState(start.ordinal) { LiveTab.entries.size }
    val scope = rememberCoroutineScope()
    val tall = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.68f
    ModalBottomSheet(dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 1160.dp, containerColor = Show.night, contentColor = Show.cream) {
        HideSystemBars()
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveTab.entries.forEach { t ->
                    val on = pager.targetPage == t.ordinal
                    Row(Modifier.weight(1f).height(64.dp).press { scope.launch { pager.animateScrollToPage(t.ordinal) } }.clip(RoundedCornerShape(if (on) 22.dp else 32.dp)).background(if (on) t.color else Show.panel),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        val ink = if (on) Show.ink else Show.cream
                        Icon(t.icon, null, Modifier.size(24.dp), tint = ink)
                        Text(tr(t.label), Modifier.padding(start = 10.dp), color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }
            if (!vm.canControlLive) Text(tr("Only host pads can change these. Ask the host, or pair as host."), Modifier.padding(horizontal = 28.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = Show.muted)
            HorizontalPager(pager, Modifier.fillMaxWidth().height(tall), verticalAlignment = Alignment.Top) { page ->
                val t = LiveTab.entries[page]
                MaterialTheme(MaterialTheme.colorScheme.copy(primary = t.color, secondary = t.color)) {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp)) {
                        when (t) {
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
}

@Composable
private fun TwoColumns(left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    if (isWide) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp), content = left)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp), content = right)
    } else Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { left(); right() }
}

@Composable
fun PanelCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) = Block(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
        content()
    }
}

private fun PadViewModel.playback(change: (PlaybackSettings) -> PlaybackSettings) = updateSettings { it.copy(playback = change(it.playback)) }

@Composable
private fun SoundTab(vm: PadViewModel) {
    val sources = vm.watch { it.micSources.orEmpty() }
    val micOn by vm.phoneMicOn.collectAsState()
    val p = vm.watch { it.settings.playback }
    val np = vm.watchPlaying()
    val mic = vm.watch { it.mic?.copy(level = 0.0) }
    val host = vm.canControlLive
    val mine = sources.firstOrNull { it.id == vm.mySourceId }
    TwoColumns({
        PanelCard(tr("Mix")) {
            LiveSlider(tr("Guide vocal"), Icons.Rounded.RecordVoiceOver, np.guideVocal, host, tr("The original singer, quietly under your voice")) { vm.guideVocal(it) }
            LiveSlider(tr("Music"), Icons.Rounded.LibraryMusic, p.musicVolume, host) { v -> vm.playback { it.copy(musicVolume = v) } }
            LiveSlider(tr("All voices"), Icons.Rounded.VolumeUp, p.micGain, host) { v -> vm.playback { it.copy(micGain = v) } }
        }
        PanelCard {
            ToggleRow(tr("The Mac's mic"), p.micEnabled, detail = mic?.let { m -> m.message?.let(::trHost) ?: if (m.state == "running") "${tr("Live on")} ${m.deviceName ?: tr("the Mac's mic")}" else m.state }, icon = Icons.Rounded.Mic, enabled = host) { v -> vm.playback { it.copy(micEnabled = v) } }
            if (host) MicSection(vm, p)
        }
    }, {
        PanelCard(tr("My voice")) {
            PhoneMicSwitch(vm, micOn)
            if (micOn && mine != null) SourceRow(vm, mine, host, mineLabel = tr("This tablet"))
            else if (micOn) Text(tr("Connecting this tablet's mic…"), style = MaterialTheme.typography.bodySmall, color = Show.muted)
            if (micOn) MyLineBadge(vm)
        }
        if (micOn) MicDelayCard(vm)
        val others = sources.filter { it.id != vm.mySourceId }
        if (others.isNotEmpty()) PanelCard(tr("Other mics")) { others.forEach { SourceRow(vm, it, host) } }
    })
}

/** How late this tablet's voice comes out, stage by stage, and what to change when the speakers are the slow part. */
@Composable
private fun MicDelayCard(vm: PadViewModel) {
    val d by vm.micDelay.collectAsState()
    val beeping by vm.beeping.collectAsState()
    LaunchedEffect(Unit) { while (true) { vm.refreshMicDelay(); delay(2000) } }
    PanelCard(tr("Voice delay")) {
        val r = d
        if (r == null) {
            Text(tr("Measuring…"), style = MaterialTheme.typography.bodySmall, color = Show.muted)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${r.totalMs.roundToInt()} ms", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = delayColor(r.totalMs))
                Text(if (r.speakersMs != null) tr("measured with the beep") else tr("without the TV or speakers"), Modifier.padding(start = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = Show.muted)
            }
            val scale = maxOf(r.totalMs, 1.0)
            DelayRow(tr("Tablet mic"), r.captureMs, scale, Show.lilac)
            DelayRow(tr("Wi-Fi"), r.networkMs, scale, Show.mint)
            DelayRow(tr("Mac cushion"), r.bufferMs, scale, Show.butter)
            DelayRow(tr("Mac effects and output"), r.macMs, scale, Show.cream)
            DelayRow(r.outputName ?: tr("TV or speakers"), r.speakersMs, scale, Show.tangerine)
            delayTip(r)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Show.cream) }
        }
        SoftButton(if (beeping) tr("Listening for the beeps…") else tr("Measure with a beep"), Icons.Rounded.GraphicEq, Modifier.fillMaxWidth(), enabled = !beeping) { vm.beepTest() }
        Text(tr("Pause the music and keep the tablet in the room: the Mac plays four beeps and times them back through this tablet."), style = MaterialTheme.typography.bodySmall, color = Show.muted)
    }
}

@Composable
private fun DelayRow(label: String, ms: Double?, scale: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(190.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { FlatBar({ ((ms ?: 0.0) / scale).toFloat().coerceIn(0f, 1f) }, height = 8.dp, color = color) }
        Text(ms?.let { "${it.roundToInt()} ms" } ?: "?", Modifier.width(64.dp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
    }
}

private fun delayColor(ms: Double) = when { ms < 60 -> Show.mint; ms < 120 -> Show.butter; else -> Show.brick }

private fun delayTip(r: io.github.yohann69.sing.protocol.PhoneMicLatency): String? {
    val sp = r.speakersMs
    return when {
        r.outputKind == "airplay" -> tr("AirPlay always adds about two seconds: plug the speakers into the Mac instead.")
        r.outputKind == "bluetooth" -> tr("Bluetooth speakers add 150 to 300 ms: use a cable (jack, USB or HDMI) to sing live.")
        sp != null && sp > 50 && r.outputKind == "hdmi" -> tr("The TV adds {ms} ms. Turn on its Game mode (or Low latency), turn off its sound effects, or plug speakers or a soundbar straight into the Mac.").replace("{ms}", "${sp.roundToInt()}")
        sp != null && sp > 50 -> tr("The speakers add {ms} ms. A wired output with no sound processing is faster.").replace("{ms}", "${sp.roundToInt()}")
        (r.networkMs ?: 0.0) > 15 -> tr("The Wi-Fi is slow: use 5 GHz and keep the tablet near the router.")
        sp == null && r.outputKind == "hdmi" -> tr("The sound goes through the TV, which macOS cannot time: measure with a beep to see what it adds.")
        else -> null
    }
}

/** Turns this device's mic on or off, asking Android for the microphone the first time. */
@Composable
fun rememberMicToggle(vm: PadViewModel): (Boolean) -> Unit {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.togglePhoneMic() }
    return { on ->
        if (!on || androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.togglePhoneMic()
        else ask.launch(android.Manifest.permission.RECORD_AUDIO)
    }
}

@Composable
private fun PhoneMicSwitch(vm: PadViewModel, micOn: Boolean) =
    ToggleRow(tr("Sing into this tablet"), micOn, detail = tr("Your voice goes to the Mac and out of the speakers"), icon = Icons.Rounded.TabletAndroid, onChange = rememberMicToggle(vm))

/** One voice input: who it is, how loud it is right now, its own volume and mute. */
@Composable
private fun SourceRow(vm: PadViewModel, s: MicSource, enabled: Boolean, mineLabel: String? = null) {
    val levels = vm.sourceLevels.collectAsState()
    val tint = s.colorHex?.let(::hexColor) ?: accent
    var shown by remember { mutableFloatStateOf(s.gain.toFloat()) }
    LaunchedEffect(s.gain) { shown = s.gain.toFloat() }
    Column(Modifier.alpha(if (enabled) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(if (s.muted) Show.raised else tint, Forms.of(s.id.hashCode().toLong())), contentAlignment = Alignment.Center) { Icon(if (s.kind == "phone") Icons.Rounded.TabletAndroid else Icons.Rounded.Mic, null, Modifier.size(22.dp), tint = if (s.muted) Show.cream else Show.ink) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(mineLabel ?: s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FlatBar({ if (s.muted) 0f else levels.value[s.id] ?: 0f }, height = 6.dp, color = tint)
            }
            Text(if (s.muted) tr("Muted") else "${(shown * 100).roundToInt()} %", Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
            RoundButton(if (s.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, tr(if (s.muted) "Unmute" else "Mute"), size = 52.dp, color = if (s.muted) Show.brick else Show.raised, enabled = enabled) { vm.toggleMute(s.id) }
        }
        ShowSlider(s.gain.toFloat(), range = 0f..1.5f, color = tint, enabled = enabled && !s.muted, label = s.name, onMove = { shown = it }) { vm.setSourceGain(s.id, it.toDouble()) }
    }
}

private val presetIcons = mapOf("natural" to Icons.Rounded.Person, "studio" to Icons.Rounded.Mic, "hall" to Icons.Rounded.AccountBalance,
    "stadium" to Icons.Rounded.Stadium, "echo" to Icons.Rounded.SurroundSound, "radio" to Icons.Rounded.Radio)

@Composable
private fun EffectsTab(vm: PadViewModel) {
    val p = vm.watch { it.settings.playback }
    val host = vm.canControlLive
    fun set(change: (PlaybackSettings) -> PlaybackSettings) = vm.playback(change)
    TwoColumns({
        PanelCard(tr("Room")) {
            micPresets.chunked(3).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    line.forEach { (k, l) ->
                        val on = p.micPreset == k
                        Column(Modifier.weight(1f).press(host) { set { it.copy(micPreset = k) } }.clip(if (on) RoundedCornerShape(20.dp) else RoundedCornerShape(32.dp)).background(if (on) accent else Show.raised).alpha(if (host) 1f else 0.5f).padding(vertical = 16.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            val ink = if (on) Show.ink else Show.cream
                            Icon(presetIcons[k] ?: Icons.Rounded.Mic, null, Modifier.size(32.dp), tint = ink)
                            Text(tr(l), Modifier.padding(top = 6.dp), color = ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            LiveSlider(tr("Reverb"), Icons.Rounded.Waves, p.micReverb, host) { v -> set { it.copy(micReverb = v) } }
            LiveSlider(tr("Echo"), Icons.Rounded.SurroundSound, p.micEcho, host) { v -> set { it.copy(micEcho = v) } }
        }
    }, {
        PanelCard {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Voice effects"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                val any = p.autoTune > 0 || p.voicePitch != 0.0 || p.doubler > 0 || p.telephone > 0 || p.robot > 0 || p.pitchCorrection > 0
                if (any) SoftButton(tr("All off"), height = 44.dp, enabled = host) { set { it.copy(autoTune = 0.0, voicePitch = 0.0, doubler = 0.0, telephone = 0.0, robot = 0.0, pitchCorrection = 0.0) } }
            }
            Text(tr("Mix them as you like. The ones marked with a clock add a little delay to the voice."), style = MaterialTheme.typography.bodySmall, color = Show.muted)
            LiveSlider("${tr("Auto-tune")} ⏱", Icons.Rounded.AutoFixHigh, p.autoTune, host, tr("Snaps every note to the melody, the famous robotic pop sound.")) { v -> set { it.copy(autoTune = v) } }
            LiveSlider("${tr("Pitch correction")} ⏱", Icons.Rounded.Tune, p.pitchCorrection, host, tr("Gently pulls the voice to the right note.")) { v -> set { it.copy(pitchCorrection = v) } }
            SliderBlock("${tr("Voice pitch")} ⏱", Icons.Rounded.Height, p.voicePitch, -12f..12f, 1f, host, { if (it == 0) tr("Natural") else "%+d".format(it) }, tr("Higher or lower, in semitones: chipmunk up, giant down.")) { v -> set { it.copy(voicePitch = v) } }
            LiveSlider(tr("Doubler"), Icons.Rounded.People, p.doubler, host, tr("A second voice right behind yours, fuller and wider.")) { v -> set { it.copy(doubler = v) } }
            LiveSlider(tr("Telephone"), Icons.Rounded.Call, p.telephone, host, tr("A thin, old-phone sound.")) { v -> set { it.copy(telephone = v) } }
            LiveSlider(tr("Robot"), Icons.Rounded.SmartToy, p.robot, host, tr("A metallic robot voice.")) { v -> set { it.copy(robot = v) } }
        }
    })
}

@Composable
private fun SyncTab(vm: PadViewModel) {
    val np = vm.watchPlaying()
    val host = vm.canControlLive
    val delay = vm.watch { it.settings.playback.roundTripLatencyMs }
    TwoColumns({
        SyncCard(
            title = tr("Lyrics timing (this song)"),
            hint = tr("Lyrics show up too early? Tap Later. Too late? Tap Earlier. Saved for this song."),
            set = np.lyricOffsetMs != 0,
            display = if (np.lyricOffsetMs == 0) tr("As found") else "%+d ms".format(np.lyricOffsetMs),
            enabled = host && np.entry != null, steps = listOf(-100, -10, 10, 100), earlierLater = true, reset = { vm.setLyricOffset(0) },
        ) { d -> vm.setLyricOffset(vm.state.value.nowPlaying.lyricOffsetMs + d) }
    }, {
        SyncCard(
            title = tr("Voice and pitch guide"),
            hint = tr("Your pitch line lags behind the guide bars? Add delay. The Mac's clap test measures it for you."),
            set = delay > 0,
            display = if (delay <= 0.0) tr("Not set") else "${delay.roundToInt()} ms",
            enabled = host, steps = listOf(-50, -10, 10, 50), earlierLater = false, reset = { vm.setVoiceDelay(0.0) },
        ) { d -> vm.setVoiceDelay(vm.state.value.settings.playback.roundTripLatencyMs + d) }
    })
}

@Composable
private fun SyncCard(title: String, hint: String, set: Boolean, display: String, enabled: Boolean, steps: List<Int>, earlierLater: Boolean, reset: () -> Unit, nudge: (Int) -> Unit) {
    PanelCard {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (set) SoftButton(tr("Reset"), Icons.Rounded.Replay, height = 44.dp, enabled = enabled, onClick = reset)
        }
        Text(display, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = if (enabled) accent else Show.muted, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { steps.forEach { s -> SoftButton("%+d".format(s), modifier = Modifier.weight(1f), height = 64.dp, enabled = enabled) { nudge(s) } } }
        if (earlierLater) Row(Modifier.fillMaxWidth()) {
            Text("← " + tr("Earlier"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Show.muted)
            Text(tr("Later") + " →", style = MaterialTheme.typography.labelLarge, color = Show.muted)
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = Show.muted)
    }
}

@Composable
private fun Nudge(value: String, unit: String?, down: String, up: String, canDown: Boolean, canUp: Boolean, onDown: () -> Unit, onUp: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icons.Rounded.Remove, down, size = 72.dp, enabled = canDown, onClick = onDown)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = accent, style = MaterialTheme.typography.displaySmall, maxLines = 1)
            unit?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = Show.muted) }
        }
        RoundButton(Icons.Rounded.Add, up, size = 72.dp, enabled = canUp, onClick = onUp)
    }
}

@Composable
private fun KeyTab(vm: PadViewModel) {
    val me by vm.singerId.collectAsState()
    val np = vm.watchPlaying()
    val host = vm.canControlLive
    TwoColumns({
        PanelCard(tr("Key")) {
            Nudge(if (np.keyShift == 0) tr("Original") else "%+d".format(np.keyShift), tr("semitones"), tr("Lower"), tr("Higher"), host && np.keyShift > -6, host && np.keyShift < 6, { vm.setKey(np.keyShift - 1) }) { vm.setKey(np.keyShift + 1) }
            ShowSlider(np.keyShift.toFloat(), range = -6f..6f, step = 1f, enabled = host, label = tr("Key")) { vm.setKey(it.roundToInt()) }
            var smart by remember { mutableStateOf<io.github.yohann69.sing.protocol.SmartKey?>(null) }
            val song = np.entry?.song?.id
            LaunchedEffect(song, me) { smart = if (song != null && me != null) runCatching { vm.client?.smartKey(song, me!!) }.getOrNull() else null }
            smart?.takeIf { it.semitones != 0 && it.semitones != np.keyShift }?.let { k ->
                ItemRow("${tr("Try")} %+d".format(k.semitones), detail = trHost(k.reason), color = accent, leading = { Icon(Icons.Rounded.AutoAwesome, null) }, onClick = { if (host) vm.setKey(k.semitones) })
            }
        }
    }, {
        PanelCard(tr("Tempo")) {
            Nudge("${(np.tempo * 100).roundToInt()} %", null, tr("Slower"), tr("Faster"), host, host, { vm.setTempo(np.tempo - 0.05) }) { vm.setTempo(np.tempo + 0.05) }
            if (np.tempo != 1.0) SoftButton(tr("Back to normal speed"), modifier = Modifier.fillMaxWidth(), enabled = host) { vm.setTempo(1.0) }
        }
        PanelCard(tr("Practice")) {
            if (np.loopStartMs != null) BigButton(tr("Stop the loop"), Icons.Rounded.Stop, Modifier.fillMaxWidth(), enabled = host) { vm.stopLoop() }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton(tr("This line"), Icons.Rounded.Repeat, Modifier.weight(1f), height = 60.dp, enabled = host) { vm.loopLines(1) }
                SoftButton(tr("Next 4 lines"), Icons.Rounded.Repeat, Modifier.weight(1f), height = 60.dp, enabled = host) { vm.loopLines(4) }
            }
            Text(tr("A practice loop is not saved to the stats or recorded."), style = MaterialTheme.typography.bodySmall, color = Show.muted)
        }
    })
}

/** A labelled slider with its value, updated while the finger moves. */
@Composable
fun SliderBlock(label: String, icon: ImageVector?, value: Double, range: ClosedFloatingPointRange<Float>, step: Float, enabled: Boolean, text: (Int) -> String, hint: String? = null, scale: Float = 1f, live: Boolean = true, onChange: (Double) -> Unit) {
    var shown by remember { mutableFloatStateOf(value.toFloat()) }
    LaunchedEffect(value) { shown = value.toFloat() }
    Column(Modifier.alpha(if (enabled) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, null, Modifier.padding(end = 12.dp).size(24.dp), tint = accent) }
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(text((shown * scale).roundToInt()), style = MaterialTheme.typography.titleMedium)
        }
        ShowSlider(value.toFloat(), range = range, step = step, enabled = enabled, label = label, live = live, onMove = { shown = it }) { onChange(it.toDouble()) }
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Show.muted) }
    }
}

@Composable
fun LiveSlider(label: String, icon: ImageVector, value: Double, enabled: Boolean, hint: String? = null, onCommit: (Double) -> Unit) =
    SliderBlock(label, icon, value, 0f..1f, 0f, enabled, { "$it %" }, hint, 100f, onChange = onCommit)

fun presetName(p: PlaybackSettings) = micPresets.firstOrNull { it.first == p.micPreset }?.second ?: p.micPreset

/** This tablet's colour on the TV pitch guide while several mics sing, so the singer finds their own line. */
@Composable
fun MyLineBadge(vm: PadViewModel, modifier: Modifier = Modifier) {
    val micOn by vm.phoneMicOn.collectAsState()
    val score by vm.myLiveScore.collectAsState()
    val hex = vm.watch { st -> st.micSources?.firstOrNull { it.id == vm.mySourceId }?.colorHex }
    val fun0 = vm.watch { it.settings.tv.justForFun }
    if (!micOn || hex == null) return
    Row(modifier.clip(RoundedCornerShape(50)).background(hexColor(hex)).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(Show.ink))
        Text(tr("Your line on the TV pitch guide"), Modifier.padding(start = 8.dp), color = Show.ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (score != null && !fun0) Text("$score", Modifier.padding(start = 10.dp), color = Show.ink, style = MaterialTheme.typography.titleMedium)
    }
}
