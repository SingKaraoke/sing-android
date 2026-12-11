package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.graphics.Shadow
import kotlin.math.roundToInt
import kotlin.math.abs

/** "La Suite !": a warm stage at night, aubergine and ink with amber light. */
object QuizLook {
    val base = Color(0xFF120914)
    val plum = Color(0xFF3A1440)
    val wine = Color(0xFF5C1E3E)
    val gold = Color(0xFFFFC145)
    val amber = Color(0xFFF2A541)
    val right = Color(0xFF7BE07B)
    val wrong = Color(0xFFFF7A45)
    val glass = Color.White.copy(alpha = 0.08f)
}

val AppMode.title get() = if (this == AppMode.quiz) "La Suite !" else "Karaoké"
val AppMode.icon: ImageVector get() = if (this == AppMode.quiz) Icons.Rounded.Quiz else Icons.Rounded.Mic

val QuizFormat.title get() = when (this) {
    QuizFormat.match -> "Le Match"
    QuizFormat.parcours -> "Le Parcours"
    QuizFormat.duel -> "Le Duel"
    QuizFormat.ensemble -> "Tous ensemble"
    QuizFormat.entrainement -> "Entraînement"
}
val QuizFormat.subtitle get() = when (this) {
    QuizFormat.match -> "Le tenant du titre contre un challenger : les thèmes, la chanson commune, puis la finale."
    QuizFormat.parcours -> "Seul ou en équipe : des niveaux de plus en plus durs, deux thèmes à chaque fois, puis quitte ou double."
    QuizFormat.duel -> "Deux joueurs sur la même chanson, chacun son tour, un mot de plus à chaque manche."
    QuizFormat.ensemble -> "Tout le monde répond en secret sur sa tablette, puis on révèle."
    QuizFormat.entrainement -> "Sans points, jokers illimités, la chanson de votre choix."
}
val QuizFormat.icon: ImageVector get() = when (this) {
    QuizFormat.match -> Icons.Rounded.EmojiEvents
    QuizFormat.parcours -> Icons.Rounded.Stairs
    QuizFormat.duel -> Icons.Rounded.People
    QuizFormat.ensemble -> Icons.Rounded.Groups
    QuizFormat.entrainement -> Icons.Rounded.SelfImprovement
}
val QuizJokerKind.title get() = when (this) {
    QuizJokerKind.deuxMots -> "Deux mots"
    QuizJokerKind.initiales -> "Initiales"
    QuizJokerKind.reecoute -> "Réécoute"
}
val QuizJokerKind.icon: ImageVector get() = when (this) {
    QuizJokerKind.deuxMots -> Icons.Rounded.PostAdd
    QuizJokerKind.initiales -> Icons.Rounded.TextFields
    QuizJokerKind.reecoute -> Icons.Rounded.Replay
}
val QuizPhase.title get() = when (this) {
    QuizPhase.intro -> "Générique"
    QuizPhase.board -> "Choix du thème"
    QuizPhase.songChoice -> "Choix de la chanson"
    QuizPhase.roundIntro -> "La suite du match"
    QuizPhase.songReveal -> "La chanson"
    QuizPhase.playing -> "Ça chante"
    QuizPhase.approach -> "Ça approche"
    QuizPhase.stopped, QuizPhase.answering -> "À vous de chanter"
    QuizPhase.locked -> "Réponse validée"
    QuizPhase.suspense -> "Suspense"
    QuizPhase.reveal -> "Révélation"
    QuizPhase.outcome -> "Résultat"
    QuizPhase.playOut -> "La suite"
    QuizPhase.finaleOffer -> "Je m'arrête ou je continue ?"
    QuizPhase.duelNext -> "Manche suivante"
    QuizPhase.gameOver -> "Fin de partie"
    QuizPhase.suspended -> "En pause"
}
val QuizMatchStage.title get() = when (this) {
    QuizMatchStage.themes -> "Les thèmes"
    QuizMatchStage.common -> "La chanson commune"
    QuizMatchStage.finale -> "La finale"
}

/** Whether slot i shows its verdict: every revealed word, the last one included, until the next round. */
fun slotFlipped(q: QuizState, playerID: String?, i: Int): Boolean = playerID?.let { q.verdicts?.get(it) } != null && i < q.revealedCount

fun points(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(n)

/** Aubergine light with slow warm beams. */
@Composable
fun QuizBackdrop(modifier: Modifier = Modifier, beams: Boolean = true) {
    val t by rememberInfiniteTransition(label = "beams").animateFloat(0f, 6.2832f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "t")
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(QuizLook.plum, QuizLook.base, Color(0xFF2B160C))))) {
        if (beams) Canvas(Modifier.fillMaxSize().blur(30.dp)) {
            for (i in 0 until 3) {
                val a = sin(t + i * 2.1f) * 0.3f
                val ox = size.width * (0.2f + 0.3f * i)
                val len = size.height * 1.2f
                val tipX = ox + sin(a) * len
                val spread = size.width * 0.12f
                val path = Path().apply { moveTo(ox, -20f); lineTo(tipX - spread, len); lineTo(tipX + spread, len); close() }
                drawPath(path, Brush.verticalGradient(listOf(QuizLook.amber.copy(alpha = 0.16f), Color.Transparent)))
            }
        }
    }
}

@Composable
fun QuizWordmark(size: Int) {
    Text(buildAnnotatedString {
        append("La Suite ")
        withStyle(SpanStyle(color = QuizLook.gold)) { append("!") }
    }, fontSize = size.sp, fontWeight = FontWeight.Black, color = Color.White)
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

@Composable
fun ModeChip(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val current = state.effectiveMode ?: AppMode.karaoke
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f)).clickable { open = true }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(current.icon, null, Modifier.size(18.dp), tint = if (current == AppMode.quiz) QuizLook.gold else Ember.accentSoft)
            Spacer(Modifier.width(6.dp))
            Text(current.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        DropdownMenu(open, { open = false }) {
            AppMode.entries.forEach { m ->
                DropdownMenuItem({ Text(m.title) }, { open = false; vm.setMode(m) }, leadingIcon = { Icon(m.icon, null) }, enabled = m != current && vm.canControlLive)
            }
        }
    }
}

/** Shown on every device until someone picks a mode. */
@Composable
fun ModePickerScreen(vm: PadViewModel) {
    val connected by vm.connected.collectAsState()
    Box(Modifier.fillMaxSize()) {
        QuizBackdrop()
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Ce soir, on joue à quoi ?", fontSize = 32.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                AppMode.entries.forEach { m ->
                    Column(Modifier.width(300.dp).clip(RoundedCornerShape(32.dp)).background(QuizLook.glass).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(32.dp))
                        .alpha(if (connected) 1f else 0.45f)
                        .clickable(enabled = vm.canControlLive && connected) { vm.setMode(m) }.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(m.icon, null, Modifier.size(56.dp), tint = if (m == AppMode.quiz) QuizLook.gold else Color.White)
                        Spacer(Modifier.height(12.dp))
                        if (m == AppMode.quiz) QuizWordmark(36) else Text(m.title, fontSize = 36.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text(if (m == AppMode.quiz) "Chantez la suite : le quiz des paroles" else "Toute la bibliothèque, paroles synchronisées",
                            color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (!connected) ReconnectingPill()
            else Text(if (vm.canControlLive) "Le premier choix s'applique à tous les écrans." else "L'hôte choisit le mode.", color = Color.White.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun ReconnectingPill(modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.WifiOff, null, Modifier.size(18.dp), tint = Color.White)
        Text("Reconnexion au Mac…", color = Color.White, fontWeight = FontWeight.Bold)
    }
}

// MARK: Main

/** Quiz mode: reads the view model into [QuizUi] and hands it to the stage (see QuizScreens.kt). */
@Composable
fun QuizMain(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val connected by vm.connected.collectAsState()
    val me by vm.singerId.collectAsState()
    val transcripts by vm.quizTranscripts.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var stats by remember { mutableStateOf<QuizStats?>(null) }
    val q = state.quiz?.takeIf { !it.suspended && it.phase != QuizPhase.suspended }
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
        quiz = state.quiz, me = answering, myPlayers = q?.let { vm.myQuizPlayers(it) }.orEmpty(), singers = state.singers, mySinger = me,
        connected = connected, canControl = vm.canControlLive, isHost = vm.isHost, myPadID = vm.myPadID, settings = state.settings.quiz,
        resumable = state.quizResumable == true, transcripts = transcripts, micOn = micOn, stats = stats,
    )
    val act = remember(vm) {
        QuizAct(
            send = { vm.quiz(it) }, setMode = { vm.setMode(it) }, micLevel = { vm.phoneMicLevel },
            search = { query -> runCatching { vm.client?.search(query, readyOnly = true)?.songs }.getOrNull().orEmpty() },
            artwork = { id -> vm.client?.artworkUrl(id) }, openSettings = { settings = true }, pickSinger = { picking = true }, micOff = { vm.quizMicOff() },
        )
    }
    QuizStage(ui, act)
    if (picking) SingerPicker(vm) { picking = false }
    if (settings) {
        BackHandler { settings = false }
        Column(Modifier.fillMaxSize().background(Ember.background).safeDrawingPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                IconButton({ settings = false }) { Icon(Icons.Rounded.Close, "Fermer") }
                Text("Réglages", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f)) { SettingsScreen(vm, quizFirst = true) { } }
        }
    }
}
