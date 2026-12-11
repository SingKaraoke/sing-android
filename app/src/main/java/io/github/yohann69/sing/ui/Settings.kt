package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.TVDisplaySettings
import io.github.yohann69.sing.tr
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
    Owner("Owner area", "Storage, devices, processing, privacy", Icons.Rounded.Lock, true),
}

/** Settings grouped by topic; live tweaks stay in the stage's swipe-up panel. On a wide screen the topics stay on the left. */
@Composable
fun SettingsScreen(vm: PadViewModel, quizFirst: Boolean = false, openPanel: (LiveTab) -> Unit) {
    var page by remember { mutableStateOf<SettingsPage?>(if (quizFirst) SettingsPage.Quiz else null) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Ember.background)) {
        if (maxWidth >= 800.dp) {
            val shown = page ?: SettingsPage.Me
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(360.dp).fillMaxHeight()) { SettingsHome(vm, openPanel, shown) { page = it } }
                VerticalDivider(color = Color.White.copy(alpha = 0.08f))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (shown != SettingsPage.Owner) Text(tr(shown.title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 4.dp))
                    SettingsPageContent(vm, shown, openPanel, PaddingValues(start = 20.dp, end = 24.dp, bottom = 24.dp))
                }
            }
        } else {
            BackHandler(page != null) { page = null }
            val p = page
            if (p == null) SettingsHome(vm, openPanel, null) { page = it }
            else Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    IconButton({ page = null }) { Icon(Icons.Rounded.ArrowBack, tr("Back")) }
                    Text(tr(p.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                SettingsPageContent(vm, p, openPanel, PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp))
            }
        }
    }
}

@Composable
private fun SettingsPageContent(vm: PadViewModel, p: SettingsPage, openPanel: (LiveTab) -> Unit, padding: PaddingValues) {
    if (p == SettingsPage.Owner) { OwnerPanel(vm, null); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        when (p) {
            SettingsPage.Me -> meSection(vm)
            SettingsPage.Sound -> soundSection(vm, openPanel)
            SettingsPage.Lyrics -> lyricsSection(vm)
            SettingsPage.Score -> scoreSection(vm)
            SettingsPage.Party -> partySection(vm)
            SettingsPage.Theme -> themeSection(vm)
            SettingsPage.Quiz -> quizSection(vm)
            SettingsPage.Owner -> {}
        }
    }
}

@Composable
private fun SettingsHome(vm: PadViewModel, openPanel: (LiveTab) -> Unit, selected: SettingsPage?, open: (SettingsPage) -> Unit) {
    val saved by vm.saved.collectAsState()
    val connected by vm.connected.collectAsState()
    var profiles by remember { mutableStateOf(emptyList<io.github.yohann69.sing.protocol.SettingsProfile>()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(vm.isHost) { if (vm.isHost) profiles = runCatching { vm.client?.settingsProfiles() }.getOrNull() ?: emptyList() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (connected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, tint = if (connected) Color(0xFF7BE07B) else MaterialTheme.colorScheme.error)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(saved?.endpoint?.name ?: "Mac", fontWeight = FontWeight.Bold)
                        Text("${tr(if (vm.isHost) "Host" else "Guest")} · ${tr(if (connected) "Connected" else "Reconnecting…")}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton({ vm.disconnect() }) { Text(tr("Disconnect"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveTab.entries.forEach { t ->
                    Column(Modifier.widthIn(min = 72.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.07f)).clickable { openPanel(t) }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.icon, null, tint = Ember.accentSoft)
                        Text(tr(t.label), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (vm.isHost && profiles.isNotEmpty()) item {
            Text(tr("Quick settings"), style = MaterialTheme.typography.titleSmall, color = Ember.accentSoft)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { pr -> AssistChip({ scope.launch { runCatching { vm.client?.applySettingsProfile(pr.name) }; vm.showToast("${pr.name} settings on") } }, { Text(pr.name) }) }
            }
        }
        items(SettingsPage.entries.filter { !it.hostOnly || vm.isHost || (vm.canControlLive && it in listOf(SettingsPage.Sound, SettingsPage.Party)) }) { p ->
            ListItem(
                headlineContent = { Text(tr(p.title), fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(tr(p.detail)) },
                leadingContent = { Icon(p.icon, null, tint = Ember.accentSoft) },
                trailingContent = { if (selected == null) Icon(Icons.Rounded.ChevronRight, null) },
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { open(p) },
                colors = ListItemDefaults.colors(containerColor = if (p == selected) Ember.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.05f)),
            )
        }
        if (!vm.isHost) item { Text(tr("Only host pads can change the TV display and party settings."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f)) }
    }
}

private fun LazyListScope.meSection(vm: PadViewModel) {
    item {
        val state by vm.state.collectAsState()
        val me by vm.singerId.collectAsState()
        var picking by remember { mutableStateOf(false) }
        var profile by remember { mutableStateOf(false) }
        if (picking) SingerPicker(vm) { picking = false }
        if (profile) ProfileDialog(vm) { profile = false }
        PinDialog(vm)
        Column {
            Row2(tr("Singer"), state.singers.firstOrNull { it.id == me }?.name ?: tr("Not chosen")) { picking = true }
            if (me != null) Row2(tr("My profile"), tr("Privacy, mic effect, key, PIN, my year")) { profile = true }
        }
    }
    item {
        val micOn by vm.phoneMicOn.collectAsState()
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.togglePhoneMic() }
        Toggle(tr("Use this phone as a mic (experimental)"), micOn) {
            if (micOn || androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.togglePhoneMic()
            else ask.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    item {
        val lang by vm.language.collectAsState()
        val languages by vm.languages.collectAsState()
        LaunchedEffect(Unit) { vm.loadLanguages() }
        LanguagePicker(tr("Translate lyrics on this device"), lang, languages) { vm.setLanguage(it) }
    }
    item { AppLanguage(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
}

/** The app's own language on this device: system, French or English. */
@Composable
fun AppLanguage(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Language, null, tint = Ember.accentSoft)
        Text(tr("App language"), Modifier.padding(start = 12.dp).weight(1f, fill = false))
        Spacer(Modifier.width(16.dp))
        SingleChoiceSegmentedButtonRow {
            io.github.yohann69.sing.Tr.choices.forEachIndexed { i, (k, l) ->
                SegmentedButton(io.github.yohann69.sing.Tr.language == k, { io.github.yohann69.sing.Tr.set(ctx, k) }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(if (k == "system") tr(l) else l) }
            }
        }
    }
}

private fun LazyListScope.soundSection(vm: PadViewModel, openPanel: (LiveTab) -> Unit) {
    item {
        Text(tr("Volumes, effects, sync and key are in the live panel: swipe up on the stage."), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Ember.text.copy(alpha = 0.7f))
        Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveTab.entries.forEach { t -> AssistChip({ openPanel(t) }, { Text(tr(t.label)) }, leadingIcon = { Icon(t.icon, null) }) }
        }
    }
    item { Header(tr("Next songs")) }
    item {
        val state by vm.state.collectAsState()
        SliderRow(tr("Default guide vocal (%)"), state.settings.playback.defaultGuideVocal * 100, 0.0..100.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(defaultGuideVocal = v / 100)) } }
    }
    item {
        val state by vm.state.collectAsState()
        Toggle(tr("Turn mics down when feedback howls"), state.settings.playback.feedbackProtection) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(feedbackProtection = v)) } }
    }
    item {
        val state by vm.state.collectAsState()
        Toggle(tr("Even out loudness between songs"), state.settings.playback.normalizeLoudness) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(normalizeLoudness = v)) } }
    }
    item {
        val state by vm.state.collectAsState()
        SliderRow(tr("Crossfade between songs (s)"), state.settings.playback.crossfadeSeconds, 0.0..8.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(crossfadeSeconds = v.roundToInt().toDouble())) } }
    }
}

private fun LazyListScope.tvToggle(vm: PadViewModel, label: String, get: (TVDisplaySettings) -> Boolean, set: TVDisplaySettings.(Boolean) -> TVDisplaySettings) = item {
    val state by vm.state.collectAsState()
    Toggle(tr(label), get(state.settings.tv)) { v -> vm.updateSettings { it.copy(tv = it.tv.set(v)) } }
}

private fun LazyListScope.lyricsSection(vm: PadViewModel) {
    tvToggle(vm, "Previous line", { it.showPreviousLine }) { copy(showPreviousLine = it) }
    tvToggle(vm, "Next line", { it.showNextLine }) { copy(showNextLine = it) }
    item {
        val state by vm.state.collectAsState()
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Lines around"), Modifier.align(Alignment.CenterVertically))
            (1..3).forEach { n -> FilterChip(state.settings.tv.contextLines == n, { vm.updateSettings { it.copy(tv = it.tv.copy(contextLines = n)) } }, { Text("$n") }) }
        }
    }
    tvToggle(vm, "Backing vocals", { it.showBackingVocals }) { copy(showBackingVocals = it) }
    tvToggle(vm, "One color per singer in duets", { it.showSingerNames }) { copy(showSingerNames = it) }
    tvToggle(vm, "Countdown dots", { it.showCountdown }) { copy(showCountdown = it) }
    tvToggle(vm, "Word fill on line-synced lyrics", { it.estimatedWordWipe }) { copy(estimatedWordWipe = it) }
    tvToggle(vm, "Latin spelling under other scripts", { it.showRomanization }) { copy(showRomanization = it) }
    tvToggle(vm, "Translation line (on-device AI)", { it.showTranslation }) { copy(showTranslation = it) }
    item {
        val state by vm.state.collectAsState()
        val languages by vm.languages.collectAsState()
        LaunchedEffect(Unit) { vm.loadLanguages() }
        if (state.settings.tv.showTranslation) LanguagePicker(tr("Translate the TV into"), state.settings.tv.translationLanguage, languages) { c -> vm.updateSettings { it.copy(tv = it.tv.copy(translationLanguage = c)) } }
    }
    item {
        val state by vm.state.collectAsState()
        SliderRow(tr("Lyric size"), state.settings.tv.lyricSize, 56.0..150.0) { v -> vm.updateSettings { it.copy(tv = it.tv.copy(lyricSize = v)) } }
    }
    item {
        val state by vm.state.collectAsState()
        Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("default" to "SF Pro", "rounded" to "Rounded", "serif" to "Serif", "mono" to "Mono").forEach { (k, l) -> FilterChip(state.settings.tv.lyricFont == k, { vm.updateSettings { it.copy(tv = it.tv.copy(lyricFont = k)) } }, { Text(tr(l)) }) }
        }
    }
}

private fun LazyListScope.scoreSection(vm: PadViewModel) {
    tvToggle(vm, "Pitch guide", { it.showPitchGuide }) { copy(showPitchGuide = it) }
    item {
        val state by vm.state.collectAsState()
        val d = state.settings.playback.roundTripLatencyMs
        Row2(tr("Voice and pitch guide sync"), if (d <= 0.0) tr("Not set") else "${d.roundToInt()} ms") {}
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
        val state by vm.state.collectAsState()
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Scoring"), Modifier.align(Alignment.CenterVertically))
            listOf("easy" to "Easy", "normal" to "Normal", "hard" to "Hard").forEach { (k, l) ->
                FilterChip(state.settings.playback.difficulty == k, { vm.updateSettings { it.copy(playback = it.playback.copy(difficulty = k)) } }, { Text(tr(l)) })
            }
        }
    }
    item {
        val state by vm.state.collectAsState()
        SliderRow(tr("Results stay on screen (s)"), state.settings.tv.resultSeconds, 7.0..30.0) { v -> vm.updateSettings { it.copy(tv = it.tv.copy(resultSeconds = v)) } }
    }
    item {
        val state by vm.state.collectAsState()
        Toggle(tr("Jingle and music for the results"), state.settings.playback.resultsMusic) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(resultsMusic = v)) } }
        if (state.settings.playback.resultsMusic) SliderRow(tr("Results music volume (%)"), state.settings.playback.resultsMusicVolume * 100, 0.0..100.0) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(resultsMusicVolume = v / 100)) } }
    }
}

private fun LazyListScope.partySection(vm: PadViewModel) {
    item {
        val state by vm.state.collectAsState()
        val pb = state.settings.playback
        val q = state.settings.queue
        Column {
            Toggle(tr("Countdown before each song"), pb.countdownBetweenSongs) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(countdownBetweenSongs = v)) } }
            Toggle(tr("Play the next song automatically"), pb.autoAdvance) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(autoAdvance = v)) } }
            Toggle(tr("Play the original when stems are not ready"), pb.playOriginalWhenNotReady) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(playOriginalWhenNotReady = v)) } }
            Toggle(tr("Singers take turns in the queue"), q.fairRotation) { v -> vm.updateSettings { it.copy(queue = it.queue.copy(fairRotation = v)) } }
            Toggle(tr("Queue a crowd favourite when the queue runs dry"), q.autoFill) { v -> vm.updateSettings { it.copy(queue = it.queue.copy(autoFill = v)) } }
            Toggle(tr("Record every performance"), pb.recordPerformances) { v -> vm.updateSettings { it.copy(playback = it.playback.copy(recordPerformances = v)) } }
        }
    }
}

private fun LazyListScope.themeSection(vm: PadViewModel) {
    item {
        val state by vm.state.collectAsState()
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ember" to "Ember", "aurora" to "Aurora", "studio" to "Studio").forEach { (k, l) ->
                FilterChip(state.settings.theme.preset == k, { vm.updateSettings { it.copy(theme = it.theme.copy(preset = k)) } }, { Text(tr(l)) })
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

private fun LazyListScope.quizSection(vm: PadViewModel) {
    item {
        val state by vm.state.collectAsState()
        val q = state.settings.quiz
        fun set(change: (io.github.yohann69.sing.protocol.QuizSettings) -> io.github.yohann69.sing.protocol.QuizSettings) = vm.updateSettings { it.copy(quiz = change(it.quiz)) }
        Column {
            if (vm.isHost) Toggle("Demander le mode à l'ouverture", state.settings.system.askModeAtLaunch) { v -> vm.updateSettings { it.copy(system = it.system.copy(askModeAtLaunch = v)) } }
            Toggle("Passer au quiz après la chanson en cours", q.switchAfterSong) { v -> set { it.copy(switchAfterSong = v) } }
            Header("Parties")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(listOf(10, 20, 30) to "10 à 30", listOf(10, 20, 30, 40, 50) to "10 à 50").forEach { (lv, label) ->
                    FilterChip(q.levels == lv, { set { it.copy(levels = lv) } }, { Text(label) })
                }
            }
            Toggle("Finale pour le gagnant du Match", q.finale) { v -> set { it.copy(finale = v) } }
            Toggle("Quitte ou double après le dernier palier", q.doubleOrNothing) { v -> set { it.copy(doubleOrNothing = v) } }
            Toggle("Défi du tenant du titre après un Parcours", q.championChallenge) { v -> set { it.copy(championChallenge = v) } }
            SliderRow("Voix d'origine avant le blanc : ${(q.originalVoice * 100).roundToInt()} %", q.originalVoice, 0.0..1.0) { v -> set { it.copy(originalVoice = (v * 20).roundToInt() / 20.0) } }
            Toggle("Points partiels (mots justes)", q.partialPoints) { v -> set { it.copy(partialPoints = v) } }
            SliderRow("Manches de Tous ensemble", q.partyRounds.toDouble(), 3.0..20.0) { v -> set { it.copy(partyRounds = v.roundToInt()) } }
            Header("Réponses")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                io.github.yohann69.sing.protocol.QuizStrictness.entries.forEach { st ->
                    FilterChip(q.strictness == st, { set { it.copy(strictness = st) } }, { Text(strictnessLabel(st)) })
                }
            }
            SliderRow("Temps pour répondre (s, 0 = illimité)", q.answerSeconds, 0.0..60.0) { v -> set { it.copy(answerSeconds = (v / 5).roundToInt() * 5.0) } }
            Toggle("Valider en maintenant le bouton", q.holdToLock) { v -> set { it.copy(holdToLock = v) } }
            Toggle("Montrer le nombre de lettres", q.showLetterCount) { v -> set { it.copy(showLetterCount = v) } }
            Toggle("Montrer la réponse en direct sur la TV", q.showLiveGuessOnTV) { v -> set { it.copy(showLiveGuessOnTV = v) } }
            SliderRow("Joker Deux mots", q.jokers.deuxMots.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(deuxMots = v.roundToInt())) } }
            SliderRow("Joker Initiales", q.jokers.initiales.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(initiales = v.roundToInt())) } }
            SliderRow("Joker Réécoute", q.jokers.reecoute.toDouble(), 0.0..5.0) { v -> set { it.copy(jokers = it.jokers.copy(reecoute = v.roundToInt())) } }
            Header("Spectacle")
            Toggle("Révélation mot par mot, avec suspense", q.revealPace == io.github.yohann69.sing.protocol.QuizRevealPace.suspense) { v ->
                set { it.copy(revealPace = if (v) io.github.yohann69.sing.protocol.QuizRevealPace.suspense else io.github.yohann69.sing.protocol.QuizRevealPace.quick) }
            }
            Toggle("Arrêt façon bande magnétique", q.tapeStop) { v -> set { it.copy(tapeStop = v) } }
            Toggle("Projecteurs sur la TV", q.spotlights) { v -> set { it.copy(spotlights = v) } }
            SliderRow("Musique avant le blanc (s)", q.leadInSeconds, 20.0..60.0) { v -> set { it.copy(leadInSeconds = v.roundToInt().toDouble()) } }
            SliderRow("La suite après la réponse (s)", q.playOutSeconds, 10.0..30.0) { v -> set { it.copy(playOutSeconds = v.roundToInt().toDouble()) } }
            SliderRow("Volume des sons du quiz (%)", q.soundsVolume * 100, 0.0..100.0) { v -> set { it.copy(soundsVolume = v / 100) } }
            SliderRow("Ne pas reprendre une chanson avant (jours)", q.avoidRepeatsDays, 0.0..90.0) { v -> set { it.copy(avoidRepeatsDays = v.roundToInt().toDouble()) } }
        }
    }
}

fun strictnessLabel(s: io.github.yohann69.sing.protocol.QuizStrictness) = when (s) {
    io.github.yohann69.sing.protocol.QuizStrictness.strict -> "Stricte"
    io.github.yohann69.sing.protocol.QuizStrictness.fair -> "Juste"
    io.github.yohann69.sing.protocol.QuizStrictness.lenient -> "Indulgente"
}

@Composable private fun Header(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, color = Ember.accentSoft, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp))

@Composable
private fun Row2(title: String, value: String, onClick: () -> Unit) =
    ListItem({ Text(title) }, supportingContent = { Text(value) }, modifier = Modifier.clickable(onClick = onClick), colors = ListItemDefaults.colors(containerColor = Color.Transparent))

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    ListItem({ Text(label) }, trailingContent = { Switch(value, onChange) }, modifier = Modifier.clickable { onChange(!value) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))

@Composable
private fun SliderRow(label: String, value: Double, range: ClosedFloatingPointRange<Double>, onChange: (Double) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("$label: ${v.roundToInt()}")
        Slider(v, { v = it }, valueRange = range.start.toFloat()..range.endInclusive.toFloat(), onValueChangeFinished = { onChange(v.toDouble()) })
    }
}

@Composable
private fun LanguagePicker(label: String, value: String?, options: List<io.github.yohann69.sing.net.SingClient.Language>, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem({ Text(label) }, supportingContent = { Text(options.firstOrNull { it.code == value }?.name ?: tr("Off")) }, modifier = Modifier.clickable { open = true }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            LazyColumn(Modifier.height(420.dp)) {
                item { ListItem({ Text(tr("Off")) }, Modifier.clickable { onPick(null); open = false }) }
                items(options) { o -> ListItem({ Text(o.name) }, Modifier.clickable { onPick(o.code); open = false }) }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(tr("Close")) } },
    )
}
