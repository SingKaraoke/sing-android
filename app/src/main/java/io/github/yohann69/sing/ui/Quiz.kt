package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.say
import io.github.yohann69.sing.protocol.*
import io.github.yohann69.sing.watch

val AppMode.title get() = when (this) { AppMode.quiz -> say("La Suite !"); AppMode.show -> say("Le Grand Show"); AppMode.karaoke -> say("Karaoké") }
val AppMode.icon: ImageVector get() = when (this) { AppMode.quiz -> Icons.Rounded.Quiz; AppMode.show -> Icons.Rounded.TheaterComedy; AppMode.karaoke -> Icons.Rounded.Mic }
val AppMode.color: Color get() = when (this) { AppMode.quiz -> Show.lilac; AppMode.show -> Show.mint; AppMode.karaoke -> Show.tangerine }

val QuizFormat.title get() = when (this) {
    QuizFormat.match -> say("Le Match")
    QuizFormat.parcours -> say("Le Parcours")
    QuizFormat.duel -> say("Le Duel")
    QuizFormat.ensemble -> say("Tous ensemble")
    QuizFormat.entrainement -> say("Entraînement")
}
val QuizFormat.subtitle get() = when (this) {
    QuizFormat.match -> say("Le tenant du titre contre un challenger : les thèmes, la chanson commune, puis la finale.")
    QuizFormat.parcours -> say("Seul ou en équipe : des niveaux de plus en plus durs, deux thèmes à chaque fois, puis quitte ou double.")
    QuizFormat.duel -> say("Deux joueurs sur la même chanson, chacun son tour, un mot de plus à chaque manche.")
    QuizFormat.ensemble -> say("Tout le monde répond en secret sur sa tablette, puis on révèle.")
    QuizFormat.entrainement -> say("Sans points, jokers illimités, la chanson de votre choix.")
}
val QuizFormat.icon: ImageVector get() = when (this) {
    QuizFormat.match -> Icons.Rounded.EmojiEvents
    QuizFormat.parcours -> Icons.Rounded.Stairs
    QuizFormat.duel -> Icons.Rounded.People
    QuizFormat.ensemble -> Icons.Rounded.Groups
    QuizFormat.entrainement -> Icons.Rounded.SelfImprovement
}
val QuizJokerKind.title get() = when (this) {
    QuizJokerKind.deuxMots -> say("Deux mots")
    QuizJokerKind.initiales -> say("Initiales")
    QuizJokerKind.reecoute -> say("Réécoute")
}
val QuizJokerKind.icon: ImageVector get() = when (this) {
    QuizJokerKind.deuxMots -> Icons.Rounded.PostAdd
    QuizJokerKind.initiales -> Icons.Rounded.TextFields
    QuizJokerKind.reecoute -> Icons.Rounded.Replay
}
val QuizPhase.title get() = when (this) {
    QuizPhase.intro -> say("Générique")
    QuizPhase.board -> say("Choix du thème")
    QuizPhase.songChoice -> say("Choix de la chanson")
    QuizPhase.roundIntro -> say("La suite du match")
    QuizPhase.songReveal -> say("La chanson")
    QuizPhase.playing -> say("Ça chante")
    QuizPhase.approach -> say("Ça approche")
    QuizPhase.stopped, QuizPhase.answering -> say("À vous de chanter")
    QuizPhase.locked -> say("Réponse validée")
    QuizPhase.suspense -> say("Suspense")
    QuizPhase.reveal -> say("Révélation")
    QuizPhase.outcome -> say("Résultat")
    QuizPhase.playOut -> say("La suite")
    QuizPhase.finaleOffer -> say("Je m'arrête ou je continue ?")
    QuizPhase.duelNext -> say("Manche suivante")
    QuizPhase.gameOver -> say("Fin de partie")
    QuizPhase.suspended -> say("En pause")
}
val QuizMatchStage.title get() = when (this) {
    QuizMatchStage.themes -> say("Les thèmes")
    QuizMatchStage.common -> say("La chanson commune")
    QuizMatchStage.finale -> say("La finale")
}

/** Whether slot i shows its verdict: every revealed word, the last one included, until the next round. */
fun slotFlipped(q: QuizState, playerID: String?, i: Int): Boolean = playerID?.let { q.verdicts?.get(it) } != null && i < q.revealedCount

fun points(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(n)

/** Each game keeps its colour from the menu to the results. */
val QuizFormat.color: Color get() = when (this) {
    QuizFormat.match -> Show.butter
    QuizFormat.parcours -> Show.tangerine
    QuizFormat.duel -> Show.lilac
    QuizFormat.ensemble -> Show.mint
    QuizFormat.entrainement -> Show.cream
}

fun themeIcon(symbol: String): ImageVector = when {
    "globe" in symbol -> Icons.Rounded.Public
    "flame" in symbol -> Icons.Rounded.LocalFireDepartment
    "heart" in symbol -> Icons.Rounded.Favorite
    "calendar" in symbol || "clock" in symbol -> Icons.Rounded.CalendarMonth
    "person" in symbol -> Icons.Rounded.Person
    "guitar" in symbol || "music" in symbol -> Icons.Rounded.MusicNote
    "sparkles" in symbol || "star" in symbol -> Icons.Rounded.Star
    "dance" in symbol -> Icons.Rounded.Nightlife
    "moon" in symbol -> Icons.Rounded.DarkMode
    "palette" in symbol -> Icons.Rounded.Palette
    "shuffle" in symbol -> Icons.Rounded.Shuffle
    else -> Icons.Rounded.AutoAwesome
}

// MARK: Mode

/** Shown on every device until someone picks a mode: two huge doors. */
@Composable
fun ModePickerScreen(vm: PadViewModel) {
    val connected by vm.connected.collectAsState()
    val ok = vm.canControlLive && connected
    val wide = isWide
    ShowBackdrop()
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(if (wide) 40.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(say("Ce soir, on joue à quoi ?"), Modifier.weight(1f), style = if (wide) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineLarge)
            if (wide) Text(if (vm.canControlLive) say("Le choix vaut pour tous les écrans.") else say("L'hôte choisit le mode."), color = Show.muted)
        }
        val door = @Composable { m: AppMode, mod: Modifier ->
            val quiz = m == AppMode.quiz
            val c = m.color
            Box(mod.press(ok, depth = 0.98f) { vm.setMode(m) }.clip(RoundedCornerShape(56.dp)).background(if (ok) c else Show.raised).drawBehind {
                arches(true, Offset(size.width * (if (quiz) 0f else 1f), size.height), 0.62f, if (quiz) listOf(Show.butter, Show.night, Show.mint, Show.cream) else listOf(Show.cream, Show.butter, Show.night, Show.lilac))
            }.padding(if (wide) 40.dp else 24.dp)) {
                Column(Modifier.align(Alignment.TopStart), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(m.icon, null, Modifier.size(if (wide) 72.dp else 44.dp), tint = Show.ink)
                    Text(m.title, color = Show.ink, style = if (wide) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge, maxLines = 2)
                    Text(when (m) { AppMode.quiz -> say("Le quiz : chantez la suite des paroles"); AppMode.show -> say("Relais, battle, blind test : la soirée en équipes"); AppMode.karaoke -> say("Toute la bibliothèque, paroles synchronisées") }, color = Show.ink, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) { AppMode.entries.forEach { door(it, Modifier.weight(1f).fillMaxHeight()) } }
        else AppMode.entries.forEach { door(it, Modifier.weight(1f).fillMaxWidth()) }
    }
}

// MARK: Main

/** Quiz mode: reads the view model into [QuizUi] and hands it to the stage (see QuizScreens.kt). */
@Composable
fun QuizMain(vm: PadViewModel) {
    val quiz = vm.watch { it.quiz }
    val singers = vm.watch { it.singers }
    val quizSettings = vm.watch { it.settings.quiz }
    val resumable = vm.watch { it.quizResumable == true }
    val connected by vm.connected.collectAsState()
    val me by vm.singerId.collectAsState()
    val transcripts by vm.quizTranscripts.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var stats by remember { mutableStateOf<QuizStats?>(null) }
    val q = quiz?.takeIf { !it.suspended && it.phase != QuizPhase.suspended }
    val answering = q?.let { vm.answering(it) }
    LaunchedEffect(q == null, q?.phase == QuizPhase.gameOver) { stats = vm.quizStats() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val askMic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        val now = vm.state.value.quiz
        val id = now?.let { vm.answering(it) }
        if (ok && now != null && id != null) vm.quizMicOn(now, id)
    }
    LaunchedEffect(q?.gameID, answering) {
        if (q == null || answering == null || q.recognition?.typingOnly == true || q.player(answering)?.micSourceID != null) return@LaunchedEffect
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.quizMicOn(q, answering)
        else askMic.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    val ui = QuizUi(
        quiz = quiz, me = answering, myPlayers = q?.let { vm.myQuizPlayers(it) }.orEmpty(), singers = singers, mySinger = me,
        connected = connected, canControl = vm.canControlLive, isHost = vm.isHost, myPadID = vm.myPadID, settings = quizSettings,
        resumable = resumable, transcripts = transcripts, micOn = micOn, stats = stats,
    )
    val act = remember(vm) {
        QuizAct(
            send = { vm.quiz(it) }, setMode = { vm.setMode(it) }, micLevel = { vm.phoneMicLevel },
            search = { query -> runCatching { vm.client?.search(query, readyOnly = true)?.songs }.getOrNull().orEmpty() },
            artwork = { id -> vm.client?.artworkUrl(id) }, pickSinger = { picking = true }, micOff = { vm.quizMicOff() },
        )
    }
    val nav = listOf(NavItem("game", say("Jouer"), Icons.Rounded.SportsEsports, Show.lilac), NavItem("settings", say("Réglages"), Icons.Rounded.Settings, Show.cream))
    ShowBackdrop(corner = Offset(0f, 1f))
    ShowFrame(vm, AppMode.quiz, nav, if (settings) "settings" else "game", { settings = it == "settings" }, { picking = true }) {
        QuizStage(ui, act)
        androidx.compose.animation.AnimatedVisibility(settings, enter = slideInVertically(spring(0.85f, 400f)) { it / 6 } + fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            BackHandler { settings = false }
            SingTheme(Room.Settings) { Box(Modifier.fillMaxSize().background(Show.night)) { SettingsScreen(vm, quizFirst = true, close = { settings = false }, openPanel = null) } }
        }
    }
    QuizShows(ui)
    if (picking) SingerPicker(vm) { picking = false }
}
