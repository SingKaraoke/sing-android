package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.trHost
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.say
import io.github.yohann69.sing.protocol.TVDisplaySettings
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsPage(val title: String, val detail: String, val icon: ImageVector, val hostOnly: Boolean) {
    Me("Me", "Singer, profile, translation, phone mic", Icons.Rounded.Person, false),
    Sound("Sound and effects", "Mixer, mic effects, sync, key", Icons.Rounded.GraphicEq, true),
    Lyrics("Lyrics on the TV", "Lines shown, size, font, translation", Icons.Rounded.Subtitles, true),
    Score("Pitch and score", "Pitch guide, live score, results", Icons.Rounded.EmojiEvents, true),
    Party("Playback and queue", "Countdown, auto play, rotation, recording", Icons.Rounded.QueueMusic, true),
    Theme("Theme and TV extras", "Colors, song info, QR code", Icons.Rounded.Palette, true),
    Quiz("La Suite !", "Quiz des paroles : niveaux, jokers, juge, spectacle", Icons.Rounded.Quiz, true),
    Show("Le Grand Show", "Relais, battle, blind test, soirée en équipes", Icons.Rounded.TheaterComedy, true),
    Owner("Owner area", "Storage, devices, processing, privacy", Icons.Rounded.Lock, true),
}

/** Settings grouped by topic; live tweaks stay in the stage's swipe-up panel. On a wide screen the topics stay on the left. */
@Composable
fun SettingsScreen(vm: PadViewModel, quizFirst: Boolean = false, showFirst: Boolean = false, close: () -> Unit, openPanel: ((LiveTab) -> Unit)?) {
    var page by rememberSaveable { mutableStateOf(if (quizFirst) SettingsPage.Quiz else if (showFirst) SettingsPage.Show else null) }
    if (isWide) {
        val shown = page ?: SettingsPage.Me
        Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 20.dp)) {
            PageTitle(tr("Settings"), close)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SettingsHome(vm, openPanel, shown, Modifier.width(380.dp)) { page = it }
                Block(Modifier.weight(1f).fillMaxHeight().padding(bottom = 20.dp), corner = 40.dp, padding = 0.dp) {
                    Column {
                        Text(tr(shown.title), Modifier.padding(start = 28.dp, top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
                        key(shown) { SettingsPageContent(vm, shown, openPanel, PaddingValues(start = 28.dp, end = 28.dp, bottom = 28.dp)) }
                    }
                }
            }
        }
    } else {
        BackHandler(page != null) { page = null }
        val p = page
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            PageTitle(trHost(p?.title ?: "Settings"), if (p == null) close else ({ page = null }))
            if (p == null) SettingsHome(vm, openPanel, null, Modifier) { page = it } else SettingsPageContent(vm, p, openPanel, PaddingValues(bottom = 24.dp))
        }
    }
}

@Composable
private fun SettingsPageContent(vm: PadViewModel, p: SettingsPage, openPanel: ((LiveTab) -> Unit)?, padding: PaddingValues) {
    if (p == SettingsPage.Owner) { OwnerPanel(vm, padding); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (p) {
            SettingsPage.Me -> meSection(vm)
            SettingsPage.Sound -> soundSection(vm, openPanel)
            SettingsPage.Lyrics -> lyricsSection(vm)
            SettingsPage.Score -> scoreSection(vm)
            SettingsPage.Party -> partySection(vm)
            SettingsPage.Theme -> themeSection(vm)
            SettingsPage.Quiz -> quizSection(vm)
            SettingsPage.Show -> showSection(vm)
            SettingsPage.Owner -> {}
        }
    }
}

@Composable
private fun SettingsHome(vm: PadViewModel, openPanel: ((LiveTab) -> Unit)?, selected: SettingsPage?, modifier: Modifier, open: (SettingsPage) -> Unit) {
    val saved by vm.saved.collectAsState()
    val connected by vm.connected.collectAsState()
    var leaving by remember { mutableStateOf(false) }
    var profiles by remember { mutableStateOf(emptyList<io.github.yohann69.sing.protocol.SettingsProfile>()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(vm.isHost) { if (vm.isHost) profiles = runCatching { vm.client?.settingsProfiles() }.getOrNull() ?: emptyList() }
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SettingsPage.entries.filter { !it.hostOnly || vm.isHost || (vm.canControlLive && it in listOf(SettingsPage.Sound, SettingsPage.Party)) }, key = { it.name }) { p ->
            val on = p == selected
            ItemRow(trHost(p.title), detail = trHost(p.detail), color = if (on) Show.blocks[p.ordinal % Show.blocks.size] else Show.panel,
                leading = { Box(Modifier.size(44.dp).background(if (on) Show.ink else Show.blocks[p.ordinal % Show.blocks.size], Forms.cookie), contentAlignment = Alignment.Center) { Icon(p.icon, null, Modifier.size(24.dp), tint = if (on) Show.cream else Show.ink) } },
                onClick = { open(p) })
        }
        if (openPanel != null) item {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveTab.entries.forEach { t ->
                    Column(Modifier.weight(1f).press { openPanel(t) }.clip(RoundedCornerShape(24.dp)).background(t.color).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.icon, null, tint = Show.ink); Text(tr(t.label), color = Show.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
        if (vm.isHost && profiles.isNotEmpty()) item {
            Text(tr("Quick settings"), Modifier.padding(top = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { pr -> Chip(pr.name, false) { scope.launch { runCatching { vm.client?.applySettingsProfile(pr.name) }.onSuccess { vm.showToast("${pr.name} ✓") } } } }
            }
        }
        item {
            ItemRow(saved?.endpoint?.name ?: "Mac", detail = "${tr(if (vm.isHost) "Host" else "Guest")} · ${tr(if (connected) "Connected" else "Reconnecting…")}", color = Show.panel,
                leading = { Icon(if (connected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, Modifier.size(28.dp), tint = if (connected) Show.mint else Show.brick) }) { RoundButton(Icons.Rounded.Logout, tr("Disconnect"), size = 48.dp) { leaving = true } }
        }
        if (!vm.isHost) item { Text(tr("Only host pads can change the TV display and party settings."), style = MaterialTheme.typography.bodySmall, color = Show.muted) }
    }
    if (leaving) AskDialog("${tr("Disconnect")} ?", saved?.endpoint?.name, tr("Disconnect"), Icons.Rounded.Logout, Show.brick, { leaving = false }) { vm.disconnect(leaving = true) }
}

private fun LazyListScope.meSection(vm: PadViewModel) {
    item {
        val singers = vm.watch { it.singers }
        val me by vm.singerId.collectAsState()
        var picking by remember { mutableStateOf(false) }
        var profile by remember { mutableStateOf(false) }
        if (picking) SingerPicker(vm) { picking = false }
        if (profile) ProfileDialog(vm) { profile = false }
        Column {
            Row2(tr("Singer"), singers.firstOrNull { it.id == me }?.name ?: tr("Not chosen")) { picking = true }
            if (me != null) Row2(tr("My profile"), tr("Privacy, mic effect, key, PIN, my year")) { profile = true }
        }
    }
    item {
        val micOn by vm.phoneMicOn.collectAsState()
        ToggleRow(tr("Use this device as a mic"), micOn, icon = Icons.Rounded.Mic, onChange = rememberMicToggle(vm))
    }
    item {
        val lang by vm.language.collectAsState()
        val languages by vm.languages.collectAsState()
        LaunchedEffect(Unit) { vm.loadLanguages() }
        LanguagePicker(tr("Translate lyrics on this device"), lang, languages) { vm.setLanguage(it) }
    }
    item { AppLanguage(Modifier.padding(vertical = 8.dp)) }
}

/** The app's own language on this device: system, French or English. */
@Composable
fun AppLanguage(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("App language"), style = MaterialTheme.typography.titleSmall)
        Segments(io.github.yohann69.sing.Tr.choices.map { (k, l) -> k to if (k == "system") tr(l) else l }, io.github.yohann69.sing.Tr.language, Modifier.fillMaxWidth()) { io.github.yohann69.sing.Tr.set(ctx, it) }
    }
}

private fun LazyListScope.soundSection(vm: PadViewModel, openPanel: ((LiveTab) -> Unit)?) {
    if (openPanel != null) item {
        Text(tr("Volumes, effects, sync and key are in the live panel: swipe up on the stage."), Modifier.padding(vertical = 8.dp), color = Show.muted)
        BigButton(tr("Live settings"), Icons.Rounded.Tune, height = 60.dp) { openPanel(LiveTab.Sound) }
    }
    item { Header(tr("Next songs")) }
    item {
        val settings = vm.watch { it.settings }
        SliderRow(tr("Default guide vocal (%)"), settings.playback.defaultGuideVocal * 100, 0.0..100.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(defaultGuideVocal = v / 100)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        ToggleRow(tr("Turn mics down when feedback howls"), settings.playback.feedbackProtection) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(feedbackProtection = v)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        ToggleRow(tr("Even out loudness between songs"), settings.playback.normalizeLoudness) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(normalizeLoudness = v)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        SliderRow(tr("Crossfade between songs (s)"), settings.playback.crossfadeSeconds, 0.0..8.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(crossfadeSeconds = v.roundToInt().toDouble())) } }
    }
}

private fun LazyListScope.tvToggle(vm: PadViewModel, label: String, get: (TVDisplaySettings) -> Boolean, set: TVDisplaySettings.(Boolean) -> TVDisplaySettings) = item {
    val settings = vm.watch { it.settings }
    ToggleRow(tr(label), get(settings.tv)) { v -> vm.updateSettings { it.copy(tv = it.tv.set(v)) } }
}

private fun LazyListScope.lyricsSection(vm: PadViewModel) {
    tvToggle(vm, "Previous line", { it.showPreviousLine }) { copy(showPreviousLine = it) }
    tvToggle(vm, "Next line", { it.showNextLine }) { copy(showNextLine = it) }
    item {
        val settings = vm.watch { it.settings }
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Lines around"), Modifier.align(Alignment.CenterVertically))
            (1..3).forEach { n -> Chip("$n", settings.tv.contextLines == n) { vm.updateSettings { it.copy(tv = it.tv.copy(contextLines = n)) } } }
        }
    }
    tvToggle(vm, "Backing vocals", { it.showBackingVocals }) { copy(showBackingVocals = it) }
    tvToggle(vm, "One color per singer in duets", { it.showSingerNames }) { copy(showSingerNames = it) }
    tvToggle(vm, "Countdown dots", { it.showCountdown }) { copy(showCountdown = it) }
    tvToggle(vm, "Word fill on line-synced lyrics", { it.estimatedWordWipe }) { copy(estimatedWordWipe = it) }
    tvToggle(vm, "Latin spelling under other scripts", { it.showRomanization }) { copy(showRomanization = it) }
    tvToggle(vm, "Translation line (on-device AI)", { it.showTranslation }) { copy(showTranslation = it) }
    item {
        val settings = vm.watch { it.settings }
        val languages by vm.languages.collectAsState()
        LaunchedEffect(Unit) { vm.loadLanguages() }
        if (settings.tv.showTranslation) LanguagePicker(tr("Translate the TV into"), settings.tv.translationLanguage, languages) { c -> vm.updateSettings { it.copy(tv = it.tv.copy(translationLanguage = c)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        SliderRow(tr("Lyric size"), settings.tv.lyricSize, 56.0..150.0) { v -> vm.updateSettings { it.copy(tv = it.tv.copy(lyricSize = v)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        Row(Modifier.padding(vertical = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("default" to "SF Pro", "rounded" to "Rounded", "serif" to "Serif", "mono" to "Mono").forEach { (k, l) -> Chip(tr(l), settings.tv.lyricFont == k) { vm.updateSettings { it.copy(tv = it.tv.copy(lyricFont = k)) } } }
        }
    }
}

private fun LazyListScope.scoreSection(vm: PadViewModel) {
    tvToggle(vm, "Pitch guide", { it.showPitchGuide }) { copy(showPitchGuide = it) }
    item {
        val settings = vm.watch { it.settings }
        val d = settings.playback.roundTripLatencyMs
                SliderRow(tr("Voice delay (ms)"), d, 0.0..600.0) { v -> vm.setVoiceDelay(v.roundToInt().toDouble()) }
    }
    tvToggle(vm, "Live score", { it.showLiveScore }) { copy(showLiveScore = it) }
    tvToggle(vm, "Score reveal", { it.showScoreReveal }) { copy(showScoreReveal = it) }
    tvToggle(vm, "Score details", { it.showScoreDetails }) { copy(showScoreDetails = it) }
    tvToggle(vm, "Confetti", { it.showConfetti }) { copy(showConfetti = it) }
    tvToggle(vm, "Immersive score show on the TV and tablets", { it.immersiveReveal }) { copy(immersiveReveal = it) }
    tvToggle(vm, "Tonight's leaderboard between songs", { it.showLeaderboard }) { copy(showLeaderboard = it) }
    tvToggle(vm, "Applause meter", { it.showApplause }) { copy(showApplause = it) }
    tvToggle(vm, "Just for fun: no numbers at all", { it.justForFun }) { copy(justForFun = it) }
    item {
        val settings = vm.watch { it.settings }
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Scoring"), Modifier.align(Alignment.CenterVertically))
            listOf("easy" to "Easy", "normal" to "Normal", "hard" to "Hard").forEach { (k, l) ->
                Chip(tr(l), settings.playback.difficulty == k) { vm.updateSettings { it.copy(playback = it.playback.copy(difficulty = k)) } }
            }
        }
    }
    item {
        val settings = vm.watch { it.settings }
        SliderRow(tr("Results stay on screen (s)"), settings.tv.resultSeconds, 7.0..30.0) { v -> vm.updateSettings { it.copy(tv = it.tv.copy(resultSeconds = v)) } }
    }
    item {
        val settings = vm.watch { it.settings }
        ToggleRow(tr("Jingle and music for the results"), settings.playback.resultsMusic) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(resultsMusic = v)) } }
        if (settings.playback.resultsMusic) SliderRow(tr("Results music volume (%)"), settings.playback.resultsMusicVolume * 100, 0.0..100.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(resultsMusicVolume = v / 100)) } }
    }
}

private fun LazyListScope.partySection(vm: PadViewModel) {
    item {
        val settings = vm.watch { it.settings }
        val pb = settings.playback
        val q = settings.queue
        Column {
            ToggleRow(tr("Countdown before each song"), pb.countdownBetweenSongs) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(countdownBetweenSongs = v)) } }
            ToggleRow(tr("Play the next song automatically"), pb.autoAdvance) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(autoAdvance = v)) } }
            ToggleRow(tr("Play the original when stems are not ready"), pb.playOriginalWhenNotReady) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(playOriginalWhenNotReady = v)) } }
            ToggleRow(tr("A ready song goes before one still being prepared"), q.readyFirst) { v -> vm.updateSettings { it.copy(queue = it.queue.copy(readyFirst = v)) } }
            ToggleRow(tr("Singers take turns in the queue"), q.fairRotation) { v -> vm.updateSettings { it.copy(queue = it.queue.copy(fairRotation = v)) } }
            ToggleRow(tr("Queue a crowd favourite when the queue runs dry"), q.autoFill) { v -> vm.updateSettings { it.copy(queue = it.queue.copy(autoFill = v)) } }
            ToggleRow(tr("Record every performance"), pb.recordPerformances) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(recordPerformances = v)) } }
        }
    }
}

private fun LazyListScope.themeSection(vm: PadViewModel) {
    item {
        val settings = vm.watch { it.settings }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ember" to "Ember", "aurora" to "Aurora", "studio" to "Studio").forEach { (k, l) ->
                Chip(tr(l), settings.theme.preset == k) { vm.updateSettings { it.copy(theme = it.theme.copy(preset = k)) } }
            }
        }
    }
    tvToggle(vm, "Song info", { it.showSongInfo }) { copy(showSongInfo = it) }
    tvToggle(vm, "Up next", { it.showUpNext }) { copy(showUpNext = it) }
    tvToggle(vm, "Progress line", { it.showProgress }) { copy(showProgress = it) }
    tvToggle(vm, "Join QR code when idle", { it.showJoinQR }) { copy(showJoinQR = it) }
    tvToggle(vm, "Fun facts when idle", { it.showFunStats }) { copy(showFunStats = it) }
    tvToggle(vm, "Host pairing code in a corner", { it.showHostCode }) { copy(showHostCode = it) }
}

private fun LazyListScope.showSection(vm: PadViewModel) {
    item {
        val s = vm.watch { it.settings.show }
        fun set(change: (io.github.yohann69.sing.protocol.ShowSettings) -> io.github.yohann69.sing.protocol.ShowSettings) = vm.updateSettings { it.copy(show = change(it.show)) }
        @Composable fun n(label: (Int) -> String, v: Int, range: ClosedFloatingPointRange<Double>, step: Int = 1, put: (Int) -> Unit) =
            SliderRow(label(v), v.toDouble(), range) { x -> put((x / step).roundToInt() * step) }
        fun at(l: List<Int>, i: Int, v: Int) = List(4) { k -> if (k == i) v else l.getOrElse(k) { 0 } }
        Column {
            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("easy" to say("Facile"), "normal" to say("Normale"), "hard" to say("Difficile")).forEach { (k, l) -> Chip(l, s.difficulty == k) { set { it.copy(difficulty = k) } } }
            }
            n({ say("Prendre sa place : $it s") }, s.joinSeconds.toInt(), 0.0..120.0, 5) { v -> set { it.copy(joinSeconds = v.toDouble()) } }
            n({ say("Résultats à l'écran : $it s") }, s.resultSeconds.toInt(), 4.0..60.0) { v -> set { it.copy(resultSeconds = v.toDouble()) } }
            n({ say("Titre de chaque épreuve : $it s") }, s.titleSeconds.toInt(), 2.0..20.0) { v -> set { it.copy(titleSeconds = v.toDouble()) } }
            n({ say("Volume des sons du show : $it %") }, (s.soundsVolume * 100).roundToInt(), 0.0..100.0, 5) { v -> set { it.copy(soundsVolume = v / 100.0) } }
            Header(say("Le Relais"))
            n({ if (it > 1) say("Au moins $it lignes par passage") else say("Au moins $it ligne par passage") }, s.relayMinLines, 1.0..6.0) { v -> set { it.copy(relayMinLines = v, relayMaxLines = maxOf(v, it.relayMaxLines)) } }
            n({ if (it > 1) say("Au plus $it lignes par passage") else say("Au plus $it ligne par passage") }, s.relayMaxLines, 1.0..8.0) { v -> set { it.copy(relayMaxLines = v, relayMinLines = minOf(v, it.relayMinLines)) } }
            n({ say("Prévenir $it s avant") }, s.relayAnnounceSeconds.toInt(), 1.0..8.0) { v -> set { it.copy(relayAnnounceSeconds = v.toDouble()) } }
            n({ say("Micro ouvert $it ms autour du passage") }, s.relayGateMs, 0.0..1000.0, 50) { v -> set { it.copy(relayGateMs = v) } }
            n({ if (it > 1) say("$it vies") else say("$it vie") }, s.relayLives, 1.0..9.0) { v -> set { it.copy(relayLives = v) } }
            ToggleRow(say("Élimination : le moins juste sort à chaque tour"), s.relayElimination) { v -> set { it.copy(relayElimination = v) } }
            Header(say("Blind test"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                io.github.yohann69.sing.protocol.BlindKind.entries.forEach { k ->
                    val on = k.name in s.blindKinds
                    // At least one kind stays on.
                    Chip(k.title, on, k.icon) { val next = if (on) s.blindKinds - k.name else s.blindKinds + k.name; if (next.isNotEmpty()) set { it.copy(blindKinds = next) } }
                }
            }
            n({ say("$it questions") }, s.blindQuestions, 3.0..30.0) { v -> set { it.copy(blindQuestions = v) } }
            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(io.github.yohann69.sing.protocol.BlindAnswerMode.choices to say("Quatre choix"), io.github.yohann69.sing.protocol.BlindAnswerMode.buzzer to say("Buzzer")).forEach { (k, l) -> Chip(l, s.blindAnswer == k) { set { it.copy(blindAnswer = k) } } }
            }
            ToggleRow(say("Après un buzz, répondre à voix haute : l'hôte juge"), s.buzzerAloud) { v -> set { it.copy(buzzerAloud = v) } }
            n({ say("$it s pour répondre") }, s.answerSeconds.toInt(), 5.0..60.0, 5) { v -> set { it.copy(answerSeconds = v.toDouble()) } }
            n({ say("$it s après un buzz") }, s.buzzSeconds.toInt(), 3.0..30.0) { v -> set { it.copy(buzzSeconds = v.toDouble()) } }
            n({ say("Une couche toutes les $it s") }, s.layerSeconds.toInt(), 2.0..15.0) { v -> set { it.copy(layerSeconds = v.toDouble()) } }
            repeat(4) { i -> n({ say("Couche ${i + 1} : $it points") }, s.layerPoints.getOrElse(i) { 0 }, 0.0..2000.0, 100) { v -> set { it.copy(layerPoints = at(it.layerPoints, i, v)) } } }
            n({ say("Riff de $it s") }, s.riffSeconds.toInt(), 2.0..6.0) { v -> set { it.copy(riffSeconds = v.toDouble()) } }
            n({ say("Intro de $it s") }, s.introSeconds.toInt(), 3.0..20.0) { v -> set { it.copy(introSeconds = v.toDouble()) } }
            n({ say("Voix de souris : +$it demi-tons") }, s.heliumSemitones, 4.0..12.0) { v -> set { it.copy(heliumSemitones = v) } }
            n({ say("Musique derrière la voix de souris : $it %") }, (s.heliumBacking * 100).roundToInt(), 0.0..100.0, 5) { v -> set { it.copy(heliumBacking = v / 100.0) } }
            n({ if (it > 1) say("Jusqu'à $it mots manquants") else say("Jusqu'à $it mot manquant") }, s.missingWordsMax, 1.0..3.0) { v -> set { it.copy(missingWordsMax = v) } }
            n({ say("Bonus de série : $it points") }, s.streakBonus, 0.0..500.0, 50) { v -> set { it.copy(streakBonus = v) } }
            ToggleRow(say("Chanter la suite pour doubler"), s.singToDouble) { v -> set { it.copy(singToDouble = v) } }
            Header(say("La soirée en équipes"))
            n({ say("$it minutes") }, s.eveningMinutes, 30.0..180.0, 15) { v -> set { it.copy(eveningMinutes = v) } }
            repeat(4) { i -> n({ say("Place ${i + 1} : $it points de show") }, s.rankPoints.getOrElse(i) { 0 }, 0.0..50.0) { v -> set { it.copy(rankPoints = at(it.rankPoints, i, v)) } } }
            ToggleRow(say("La finale compte double"), s.finaleDouble) { v -> set { it.copy(finaleDouble = v) } }
            n({ say("Blind test de la soirée : $it questions") }, s.eveningQuestions, 1.0..20.0) { v -> set { it.copy(eveningQuestions = v) } }
            n({ say("La Suite ! : $it manches") }, s.ensembleRounds, 1.0..10.0) { v -> set { it.copy(ensembleRounds = v) } }
        }
    }
}

private fun LazyListScope.quizSection(vm: PadViewModel) {
    item {
        val settings = vm.watch { it.settings }
        val q = settings.quiz
        fun set(change: (io.github.yohann69.sing.protocol.QuizSettings) -> io.github.yohann69.sing.protocol.QuizSettings) = vm.updateSettings { it.copy(quiz = change(it.quiz)) }
        Column {
            if (vm.isHost) ToggleRow(say("Demander le mode à l'ouverture"), settings.system.askModeAtLaunch) { v -> vm.updateSettings { it.copy(system = it.system.copy(askModeAtLaunch = v)) } }
            ToggleRow(say("Passer au quiz après la chanson en cours"), q.switchAfterSong) { v -> set { it.copy(switchAfterSong = v) } }
            Header(say("Parties"))
            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(listOf(10, 20, 30) to say("10 à 30"), listOf(10, 20, 30, 40, 50) to say("10 à 50")).forEach { (lv, label) ->
                    Chip(label, q.levels == lv) { set { it.copy(levels = lv) } }
                }
            }
            ToggleRow(say("Finale pour le gagnant du Match"), q.finale) { v -> set { it.copy(finale = v) } }
            ToggleRow(say("Quitte ou double après le dernier palier"), q.doubleOrNothing) { v -> set { it.copy(doubleOrNothing = v) } }
            ToggleRow(say("Défi du tenant du titre après un Parcours"), q.championChallenge) { v -> set { it.copy(championChallenge = v) } }
            SliderRow(say("Voix d'origine avant le blanc : ${(q.originalVoice * 100).roundToInt()} %"), q.originalVoice, 0.0..1.0) { v -> set { it.copy(originalVoice = (v * 20).roundToInt() / 20.0) } }
            ToggleRow(say("Points partiels (mots justes)"), q.partialPoints) { v -> set { it.copy(partialPoints = v) } }
            SliderRow(say("Manches de Tous ensemble"), q.partyRounds.toDouble(), 3.0..20.0) { v -> set { it.copy(partyRounds = v.roundToInt()) } }
            Header(say("Réponses"))
            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                io.github.yohann69.sing.protocol.QuizStrictness.entries.forEach { st ->
                    Chip(strictnessLabel(st), q.strictness == st) { set { it.copy(strictness = st) } }
                }
            }
            SliderRow(say("Temps pour répondre (s, 0 = illimité)"), q.answerSeconds, 0.0..60.0) { v -> set { it.copy(answerSeconds = (v / 5).roundToInt() * 5.0) } }
            ToggleRow(say("Valider en maintenant le bouton"), q.holdToLock) { v -> set { it.copy(holdToLock = v) } }
            ToggleRow(say("Montrer le nombre de lettres"), q.showLetterCount) { v -> set { it.copy(showLetterCount = v) } }
            ToggleRow(say("Montrer la réponse en direct sur la TV"), q.showLiveGuessOnTV) { v -> set { it.copy(showLiveGuessOnTV = v) } }
            SliderRow(say("Joker Deux mots"), q.jokers.deuxMots.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(deuxMots = v.roundToInt())) } }
            SliderRow(say("Joker Initiales"), q.jokers.initiales.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(initiales = v.roundToInt())) } }
            SliderRow(say("Joker Réécoute"), q.jokers.reecoute.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(reecoute = v.roundToInt())) } }
            Header(say("Spectacle"))
            ToggleRow(say("Révélation mot par mot, avec suspense"), q.revealPace == io.github.yohann69.sing.protocol.QuizRevealPace.suspense) { v ->
                set { it.copy(revealPace = if (v) io.github.yohann69.sing.protocol.QuizRevealPace.suspense else io.github.yohann69.sing.protocol.QuizRevealPace.quick) }
            }
            ToggleRow(say("Arrêt façon bande magnétique"), q.tapeStop) { v -> set { it.copy(tapeStop = v) } }
            ToggleRow(say("Projecteurs sur la TV"), q.spotlights) { v -> set { it.copy(spotlights = v) } }
            SliderRow(say("Musique avant le blanc (s)"), q.leadInSeconds, 20.0..60.0) { v -> set { it.copy(leadInSeconds = v.roundToInt().toDouble()) } }
            SliderRow(say("La suite après la réponse (s)"), q.playOutSeconds, 10.0..30.0) { v -> set { it.copy(playOutSeconds = v.roundToInt().toDouble()) } }
            SliderRow(say("Volume des sons du quiz (%)"), q.soundsVolume * 100, 0.0..100.0) { v -> set { it.copy(soundsVolume = v / 100) } }
            SliderRow(say("Ne pas reprendre une chanson avant (jours)"), q.avoidRepeatsDays, 0.0..90.0) { v -> set { it.copy(avoidRepeatsDays = v.roundToInt().toDouble()) } }
        }
    }
}

fun strictnessLabel(s: io.github.yohann69.sing.protocol.QuizStrictness) = when (s) {
    io.github.yohann69.sing.protocol.QuizStrictness.strict -> say("Stricte")
    io.github.yohann69.sing.protocol.QuizStrictness.fair -> say("Juste")
    io.github.yohann69.sing.protocol.QuizStrictness.lenient -> say("Indulgente")
}

@Composable private fun Header(t: String) = Text(t, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))

@Composable
private fun Row2(title: String, value: String, onClick: () -> Unit) = ItemRow(title, detail = value, onClick = onClick) { Icon(Icons.Rounded.ChevronRight, null, tint = Show.muted) }

@Composable
private fun SliderRow(label: String, value: Double, range: ClosedFloatingPointRange<Double>, onChange: (Double) -> Unit) =
    Box(Modifier.padding(vertical = 8.dp)) { SliderBlock(label, null, value, range.start.toFloat()..range.endInclusive.toFloat(), 0f, true, { if (range.endInclusive == 1.0) "" else "$it" }, live = false, onChange = onChange) }

@Composable
private fun LanguagePicker(label: String, value: String?, options: List<io.github.yohann69.sing.net.SingClient.Language>, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row2(label, options.firstOrNull { it.code == value }?.name ?: tr("Off")) { open = true }
    if (open) ModalBottomSheet({ open = false }, containerColor = Show.night, contentColor = Show.cream) {
        HideSystemBars()
        LazyColumn(Modifier.heightIn(max = 560.dp), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(label, style = MaterialTheme.typography.headlineSmall) }
            items(listOf<Pair<String?, String>>(null to tr("Off")) + options.map { it.code to it.name }) { (code, name) ->
                ItemRow(name, color = if (code == value) accent else Show.panel, onClick = { onPick(code); open = false })
            }
        }
    }
}
