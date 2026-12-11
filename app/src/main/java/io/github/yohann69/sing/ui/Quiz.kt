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

/**
 * Quiz mode, made for a landscape tablet: the game and its one next action on the left, the scores and context on
 * the right. On a phone the two panes are swiped pages. Wins and the final score take the whole screen.
 */
@Composable
fun QuizMain(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val connected by vm.connected.collectAsState()
    val me by vm.singerId.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var homeAfter by rememberSaveable { mutableStateOf<String?>(null) }
    var endSeen by rememberSaveable { mutableStateOf<String?>(null) }
    val wide = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val q = state.quiz?.takeIf { !it.suspended && it.phase != QuizPhase.suspended }
    val answering = q?.let { vm.answering(it) }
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

    Box(Modifier.fillMaxSize()) {
        QuizBackdrop(beams = state.settings.quiz.spotlights)
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ModeChip(vm)
                Spacer(Modifier.width(14.dp))
                QuizWordmark(24)
                q?.let {
                    Spacer(Modifier.width(14.dp))
                    Pill(it.format.title, it.format.icon)
                }
                Spacer(Modifier.weight(1f))
                if (!connected) ReconnectingPill(Modifier.padding(end = 8.dp))
                IconButton({ settings = true }, Modifier.size(52.dp)) { Icon(Icons.Rounded.Settings, "Réglages", tint = Color.White) }
                val singer = state.singers.firstOrNull { it.id == me }
                Row(Modifier.height(48.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).clickable { picking = true }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (singer != null) { SingerDot(singer, 16); Spacer(Modifier.width(8.dp)); Text(singer.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, color = Color.White) }
                    else { Icon(Icons.Rounded.PersonAdd, null, tint = Color.White); Spacer(Modifier.width(6.dp)); Text("Qui joue ?", color = Color.White) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                val screen = when {
                    q == null -> "home"
                    q.phase == QuizPhase.gameOver && homeAfter == q.gameID -> "home"
                    q.phase == QuizPhase.gameOver -> "post"
                    vm.myQuizPlayers(q).let { mine -> mine.any { q.isIsolated(it) } && mine.none { it in q.currentPlayerIDs } } -> "isolated"
                    else -> "game"
                }
                AnimatedContent(screen, Modifier.fillMaxSize(), transitionSpec = {
                    (fadeIn(tween(420)) + slideInHorizontally(tween(420)) { it / 6 }) togetherWith (fadeOut(tween(260)) + slideOutHorizontally(tween(260)) { -it / 8 })
                }, label = "quiz") { s ->
                    when {
                        s == "home" || q == null -> QuizHome(vm, wide)
                        s == "post" -> QuizPostGame(vm, q, wide) { homeAfter = q.gameID }
                        s == "isolated" -> IsolatedScreen(vm, q, vm.myQuizPlayers(q).first { q.isIsolated(it) })
                        else -> Panes(wide, main = { GameMain(vm, q, answering) }, side = { SideRail(vm, q, answering) })
                    }
                }
            }
        }
        // Wins and the final score, full screen over everything.
        if (q != null && (q.phase == QuizPhase.outcome || (q.phase == QuizPhase.gameOver && homeAfter != q.gameID && endSeen != q.gameID))) {
            val age = frameAge(q.phaseStartedAt)
            if (q.phase == QuizPhase.outcome) OutcomeShow(q, age)
            else if (age < 10) GameOverShow(q, age) { endSeen = q.gameID }
        }
    }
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

/** Game and action on the left, context on the right; two swiped pages on a phone. */
@Composable
private fun Panes(wide: Boolean, main: @Composable () -> Unit, side: @Composable () -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight()) { main() }
            Box(Modifier.width(360.dp).fillMaxHeight()) { side() }
        }
    } else {
        val pager = rememberPagerState { 2 }
        val scope = rememberCoroutineScope()
        BackHandler(pager.currentPage == 1) { scope.launch { pager.animateScrollToPage(0) } }
        Column(Modifier.fillMaxSize()) {
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page -> Box(Modifier.fillMaxSize()) { if (page == 0) main() else side() } }
            Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.Center) {
                repeat(2) { i -> Box(Modifier.padding(3.dp).size(if (pager.currentPage == i) 10.dp else 7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (pager.currentPage == i) 0.9f else 0.35f))) }
            }
        }
    }
}

// MARK: Building blocks

private val Card = RoundedCornerShape(28.dp)

@Composable
private fun Pill(text: String, icon: ImageVector? = null, tint: Color = QuizLook.gold) =
    Row(Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, null, Modifier.size(16.dp), tint = tint); Spacer(Modifier.width(6.dp)) }
        Text(text, color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }

/** The step's eyebrow, its title and one short hint: what is happening and what to do. */
@Composable
private fun StepHeader(eyebrow: String, title: String, hint: String? = null, color: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(eyebrow.uppercase(), color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black, color = color, textAlign = TextAlign.Center)
        hint?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Color.White.copy(alpha = 0.72f), textAlign = TextAlign.Center, fontSize = 17.sp) }
    }
}

@Composable
private fun Glass(modifier: Modifier = Modifier, tint: Color = QuizLook.glass, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(Card).background(tint).border(1.dp, Color.White.copy(alpha = 0.08f), Card).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

/** The one obvious next action of a step: big, gold, at thumb height. */
@Composable
private fun PrimaryButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().height(72.dp), enabled = enabled, shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black, QuizLook.gold.copy(alpha = 0.25f), Color.White.copy(alpha = 0.5f))) {
        Icon(icon, null, Modifier.size(28.dp)); Spacer(Modifier.width(10.dp)); Text(text, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }

@Composable
private fun BigTile(modifier: Modifier, selected: Boolean = false, color: Color = QuizLook.gold, enabled: Boolean = true, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.04f else 1f, spring(dampingRatio = 0.6f), label = "tile")
    Column(modifier.scale(scale).clip(Card)
        .background(if (selected) Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0.15f))) else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.White.copy(alpha = 0.04f))))
        .border(if (selected) 3.dp else 1.dp, if (selected) color else Color.White.copy(alpha = 0.12f), Card)
        .clickable(enabled = enabled, onClick = onClick).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content)
}

// MARK: Home

@Composable
private fun QuizHome(vm: PadViewModel, wide: Boolean) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var format by rememberSaveable { mutableStateOf(QuizFormat.match) }
    var picked by remember { mutableStateOf(listOfNotNull(me)) }
    var team by rememberSaveable { mutableStateOf(false) }
    var strictness by remember { mutableStateOf<QuizStrictness?>(null) }
    var timer by rememberSaveable { mutableIntStateOf(0) }
    var finale by rememberSaveable { mutableStateOf(true) }
    var rounds by rememberSaveable { mutableIntStateOf(8) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SongSummary>()) }
    var stats by remember { mutableStateOf<QuizStats?>(null) }
    LaunchedEffect(Unit) {
        stats = vm.quizStats()
        val holder = stats?.holderSingerIDs.orEmpty().filter { id -> state.singers.any { it.id == id } }
        if (format == QuizFormat.match && holder.size == 1 && (picked.isEmpty() || picked == listOfNotNull(me))) picked = (holder + listOfNotNull(me)).distinct()
    }
    LaunchedEffect(me) { if (picked.isEmpty() && me != null) picked = listOf(me!!) }
    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        results = runCatching { vm.client?.search(query, readyOnly = true)?.songs }.getOrNull().orEmpty().filter { (it.lyricsKind ?: LyricsKind.plain) >= LyricsKind.word }
    }
    val two = format == QuizFormat.match || format == QuizFormat.duel
    val maxPlayers = when (format) { QuizFormat.match, QuizFormat.duel -> 2; QuizFormat.ensemble -> 8; QuizFormat.parcours, QuizFormat.entrainement -> 1 }
    fun trim() { if (picked.size > maxPlayers) picked = picked.takeLast(maxPlayers) }
    val canStart = vm.canControlLive && picked.isNotEmpty() && (!two || picked.size == 2)
    fun start() {
        val singers = picked.mapNotNull { id -> state.singers.firstOrNull { it.id == id } }
        val pad = vm.myPadID
        val players = if (team && format == QuizFormat.ensemble && singers.size > 1)
            listOf(QuizPlayer(java.util.UUID.randomUUID().toString(), singers.joinToString(" & ") { it.name }, singers[0].emoji, singers[0].colorHex, singers.map { it.id }, pad))
        else singers.map { s -> QuizPlayer(java.util.UUID.randomUUID().toString(), s.name, s.emoji, s.colorHex, listOf(s.id), if (singers.size == 1 || s.id == me) pad else null) }
        vm.quiz(ClientMessage.quizStart(QuizSetup(format, players, songID = if (format == QuizFormat.entrainement) song?.id else null, strictness = strictness,
            answerSeconds = timer.takeIf { it > 0 }?.toDouble(), finale = if (format == QuizFormat.match || format == QuizFormat.parcours) finale else null,
            partyRounds = if (format == QuizFormat.ensemble) rounds else null)))
    }

    val left: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (state.quizResumable == true) Glass(tint = QuizLook.gold.copy(alpha = 0.18f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PauseCircle, null, tint = QuizLook.gold, modifier = Modifier.size(32.dp))
                    Text("Une partie est en pause", Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                    Button({ vm.quiz(ClientMessage.quizResume()) }, Modifier.height(52.dp), enabled = vm.canControlLive, colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black)) { Text("Reprendre", fontWeight = FontWeight.Black) }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("1 · LE JEU", color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("À quoi joue-t-on ?", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                }
                Text("Glissez pour voir les ${QuizFormat.playable.size} jeux", color = Color.White.copy(alpha = 0.55f))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(end = 40.dp)) {
                items(QuizFormat.playable) { f ->
                    BigTile(Modifier.width(250.dp).height(210.dp), selected = format == f, onClick = { format = f; trim() }) {
                        Icon(f.icon, null, Modifier.size(44.dp), tint = QuizLook.gold)
                        Spacer(Modifier.height(8.dp))
                        Text(f.title, fontWeight = FontWeight.Black, fontSize = 22.sp, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(f.subtitle, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 4)
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("2 · LES JOUEURS", color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text(when (format) { QuizFormat.match -> "Le tenant du titre et le challenger"; QuizFormat.duel -> "Les deux duellistes"; QuizFormat.ensemble -> "Qui joue ?"; else -> "Qui joue ?" },
                        fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White)
                }
                Text("${picked.size} / $maxPlayers", color = if (picked.size == maxPlayers || (!two && picked.isNotEmpty())) QuizLook.right else Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
            if (format == QuizFormat.match) {
                val s = stats
                Text(if (s?.holderName == null) "Pas encore de tenant du titre : le premier choisi défend le titre."
                    else "👑 ${s.holderName}, ${s.holderWins ?: 0} victoire${if ((s.holderWins ?: 0) > 1) "s" else ""} · cagnotte ${points(s.holderCagnotte ?: 0)} pts",
                    color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.singers.filter { it.isGuest != true || it.id == me }.forEach { s ->
                    val on = s.id in picked
                    val order = picked.indexOf(s.id)
                    Row(Modifier.height(64.dp).clip(RoundedCornerShape(50)).background(if (on) hexColor(s.colorHex).copy(alpha = 0.38f) else QuizLook.glass)
                        .border(2.dp, if (on) hexColor(s.colorHex) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                        .clickable { picked = if (on) picked - s.id else (picked + s.id).takeLast(maxPlayers) }.padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (on) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(24.dp), tint = Color.White) else SingerDot(s, 16)
                        Text("  " + listOfNotNull(s.emoji, s.name).joinToString(" "), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        if (format == QuizFormat.match && stats?.holderSingerIDs?.contains(s.id) == true) Text(" 👑", fontSize = 18.sp)
                        if (on && two) Text(if (order == 0) "  · ${if (format == QuizFormat.match) "tenant" else "joueur 1"}" else "  · ${if (format == QuizFormat.match) "challenger" else "joueur 2"}",
                            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                    }
                }
            }
            if (format == QuizFormat.ensemble && picked.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(team, { team = it }); Text("  Jouer en une seule équipe sur cette tablette", color = Color.White)
            }
            if (format != QuizFormat.parcours && format != QuizFormat.entrainement)
                Text("Chaque joueur répond sur sa propre tablette : sur les autres, touchez « C'est moi » une fois la partie lancée. Une seule tablette ? Elle passe de main en main.",
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
            if (format == QuizFormat.entrainement) {
                Text("3 · LA CHANSON", color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Chercher une chanson (vide = au hasard)") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) })
                song?.let { Pill("${it.title} · ${it.artist}", Icons.Rounded.CheckCircle) }
                results.take(6).forEach { s ->
                    Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp)).background(QuizLook.glass).clickable { song = s; query = "" }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, tint = QuizLook.gold); Text("  ${s.title}", color = Color.White, fontWeight = FontWeight.Bold); Text("  ${s.artist}", color = Color.White.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Glass(tint = QuizLook.gold.copy(alpha = 0.12f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(format.icon, null, Modifier.size(36.dp), tint = QuizLook.gold)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(format.title, fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Text(picked.mapNotNull { id -> state.singers.firstOrNull { it.id == id }?.name }.joinToString(if (two) " contre " else ", ").ifEmpty { "Choisissez les joueurs" },
                            color = Color.White.copy(alpha = 0.8f), maxLines = 2)
                    }
                }
            }
            PrimaryButton("Commencer", Icons.Rounded.PlayArrow, enabled = canStart) { start() }
            if (vm.canControlLive && !canStart) Text(when { format == QuizFormat.match -> "Choisissez le tenant du titre et un challenger."; two -> "Choisissez deux joueurs."; else -> "Choisissez un joueur." },
                color = QuizLook.gold, fontWeight = FontWeight.Bold)
            if (!vm.canControlLive) Text("Seul un hôte peut lancer une partie.", color = Color.White.copy(alpha = 0.7f))
            Glass {
                Text("Options", fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(strictness == null, { strictness = null }, { Text("Juge par défaut") })
                    QuizStrictness.entries.forEach { s -> FilterChip(strictness == s, { strictness = s }, { Text(strictnessLabel(s)) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { s -> FilterChip(timer == s, { timer = s }, { Text(if (s == 0) "Temps illimité" else "$s s") }) }
                }
                if (format == QuizFormat.match) Row(verticalAlignment = Alignment.CenterVertically) { Text("Finale pour le gagnant", Modifier.weight(1f), color = Color.White); Switch(finale, { finale = it }) }
                if (format == QuizFormat.parcours) Row(verticalAlignment = Alignment.CenterVertically) { Text("Quitte ou double à la fin", Modifier.weight(1f), color = Color.White); Switch(finale, { finale = it }) }
                if (format == QuizFormat.ensemble) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$rounds manches", Modifier.weight(1f), color = Color.White)
                    IconButton({ rounds = (rounds - 1).coerceAtLeast(3) }) { Icon(Icons.Rounded.RemoveCircle, "Moins", tint = Color.White) }
                    IconButton({ rounds = (rounds + 1).coerceAtMost(20) }) { Icon(Icons.Rounded.AddCircle, "Plus", tint = Color.White) }
                }
                val j = state.settings.quiz.jokers
                val rp = state.settings.quiz.replaysPerSong
                Text(when (format) {
                    QuizFormat.entrainement -> "Jokers illimités"
                    QuizFormat.match -> "Thèmes : $rp réécoute${if (rp > 1) "s" else ""} par chanson · finale : 1 joker Initiales"
                    else -> "Jokers : ${j.deuxMots} Deux mots, ${j.initiales} Initiales, ${j.reecoute} Réécoute"
                }, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                Text("Voix d'origine au départ : ${(state.settings.quiz.originalVoice * 100).toInt()} % (réglable à chaque chanson)", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            }
            stats?.takeIf { it.games > 0 }?.let { s ->
                Glass {
                    Text("Vos statistiques", fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
                    StatLine("Parties", "${s.games}")
                    StatLine("Meilleur score", s.bestScorer?.let { "${s.bestScore} ($it)" } ?: "${s.bestScore}")
                    StatLine("Mots justes", "${(s.wordAccuracy * 100).toInt()} %")
                    StatLine("Plus longue série", s.streakHolder?.let { "${s.longestStreak} ($it)" } ?: "${s.longestStreak}")
                    s.favouriteThemes.firstOrNull()?.let { StatLine("Thème favori", it.name) }
                    s.holderName?.let { StatLine("Tenant du titre", "$it · ${s.holderWins ?: 0} vict.") }
                    s.cagnottes?.firstOrNull()?.let { StatLine("Plus grosse cagnotte", "${it.name} · ${points(it.count)}") }
                }
            }
        }
    }
    Panes(wide, left, right)
}

@Composable
private fun StatLine(label: String, value: String) = Row {
    Text(label, Modifier.weight(1f), color = Color.White.copy(alpha = 0.7f))
    Text(value, fontWeight = FontWeight.Bold, color = Color.White)
}

// MARK: Game, left pane

private fun QuizPhase.screen() = when (this) {
    QuizPhase.intro -> "intro"
    QuizPhase.board -> "board"
    QuizPhase.songChoice -> "songs"
    QuizPhase.roundIntro, QuizPhase.duelNext -> "card"
    QuizPhase.songReveal -> "reveal"
    QuizPhase.playing, QuizPhase.approach, QuizPhase.playOut -> "lyrics"
    QuizPhase.stopped, QuizPhase.answering, QuizPhase.locked, QuizPhase.suspense, QuizPhase.reveal -> "answer"
    QuizPhase.outcome -> "outcome"
    QuizPhase.finaleOffer -> "finale"
    else -> "card"
}

@Composable
private fun GameMain(vm: PadViewModel, q: QuizState, playerID: String?) {
    AnimatedContent(q.phase.screen(), Modifier.fillMaxSize(), transitionSpec = {
        (fadeIn(tween(380)) + scaleIn(tween(380), initialScale = 0.96f)) togetherWith fadeOut(tween(220))
    }, label = "step") { screen ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val who = q.player(q.currentPlayerIDs.firstOrNull())
            val mine = playerID != null
            when (screen) {
                "intro" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    QuizWordmark(72)
                    Spacer(Modifier.height(10.dp))
                    Text(if (mine) "C'est à vous, ${q.player(playerID)?.name.orEmpty()} !" else q.format.title, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text(q.format.subtitle, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 560.dp))
                }
                "board" -> ThemeBoard(vm, q, mine || (vm.isHost && q.currentPlayerIDs.none { id -> q.player(id)?.padID != null }))
                "songs" -> SongChoice(vm, q, mine || (vm.isHost && q.currentPlayerIDs.none { id -> q.player(id)?.padID != null }))
                "card" -> RoundCard(q)
                "reveal" -> SongCard(q)
                "lyrics" -> LyricsPane(q)
                "answer" -> if (playerID != null) AnswerPane(vm, q, playerID) else WatchAnswer(q)
                "outcome" -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(q.phase.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black) }
                "finale" -> if (mine || vm.isHost) FinaleChoice(vm, q) else StepHeader("La finale", "${who?.name.orEmpty()} décide…", "S'arrêter avec ce qui est sécurisé, ou tenter le palier suivant.")
            }
        }
    }
}

@Composable
private fun ThemeBoard(vm: PadViewModel, q: QuizState, mine: Boolean) {
    val who = q.player(q.currentPlayerIDs.firstOrNull())?.name ?: "Le joueur"
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
        StepHeader(if (q.format == QuizFormat.parcours) "Niveau ${q.currentLevel ?: ""} · ${q.levelIndex + 1} sur ${q.levels.size}" else "Choix du thème",
            if (mine) "$who, touchez un thème" else "$who choisit un thème…",
            if (q.isMatch) "Plus le thème vaut de points, plus il manque de mots. Tout juste : les points ; une erreur : 0." else null)
        val many = q.themes.size > 3
        Row(Modifier.fillMaxWidth().heightIn(max = 340.dp).weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(if (many) 12.dp else 22.dp)) {
            q.themes.forEachIndexed { i, t ->
                val chosen = q.chosenThemeID == t.id
                val appear = remember(t.id) { Animatable(0f) }
                LaunchedEffect(t.id) { delay(i * 70L); appear.animateTo(1f, spring(dampingRatio = 0.65f)) }
                BigTile(Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = appear.value * (if (q.chosenThemeID != null && !chosen) 0.35f else 1f); translationY = (1 - appear.value) * 60f },
                    selected = chosen, enabled = mine && q.chosenThemeID == null, onClick = { vm.quiz(ClientMessage.quizChooseTheme(t.id)) }) {
                    t.points?.let { Text("$it", fontSize = if (many) 52.sp else 64.sp, fontWeight = FontWeight.Black, color = QuizLook.gold) }
                    Icon(themeIcon(t.symbol), null, Modifier.size(if (t.points == null) 64.dp else 34.dp), tint = QuizLook.gold)
                    Spacer(Modifier.height(10.dp))
                    Text(t.name, fontSize = if (many) 21.sp else 28.sp, lineHeight = if (many) 25.sp else 32.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, maxLines = 3)
                    t.points?.let { matchThemeWords[it] }?.let { w -> Spacer(Modifier.height(6.dp)); Pill(if (w.first == w.last) "${w.first} mots" else "${w.first} à ${w.last} mots", tint = Color.White) }
                    if (t.points == null) q.currentLevel?.takeIf { !q.practice }?.let { Spacer(Modifier.height(6.dp)); Pill("$it points") }
                }
            }
        }
    }
}

/** Two songs, titles shown: the player keeps one, the other is not played. */
@Composable
private fun SongChoice(vm: PadViewModel, q: QuizState, mine: Boolean) {
    val who = q.player(q.currentPlayerIDs.firstOrNull())?.name ?: "Le joueur"
    val theme = q.themes.firstOrNull { it.id == q.chosenThemeID }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
        StepHeader(theme?.let { "${it.name} · ${it.points ?: 0} points" } ?: if (q.stage == QuizMatchStage.finale) "La finale" else "Choix de la chanson",
            if (mine) "$who, laquelle chantez-vous ?" else "$who choisit sa chanson…", "L'autre ne sera pas jouée.")
        Row(Modifier.fillMaxWidth().heightIn(max = 300.dp).weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            q.songChoices.orEmpty().forEachIndexed { i, song ->
                val tint = festive[(i * 3) % festive.size]
                BigTile(Modifier.weight(1f).fillMaxHeight(), color = tint, enabled = mine, onClick = { vm.quiz(ClientMessage.quizChooseSong(song.id)) }) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(tint.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, Modifier.size(40.dp), tint = tint) }
                    Spacer(Modifier.height(14.dp))
                    Text(song.title, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(song.artist, song.year?.toString()).joinToString(" · "), color = Color.White.copy(alpha = 0.75f), maxLines = 1, fontSize = 18.sp)
                }
            }
        }
    }
}

/** Title card between parts: the shared song, a duel turn, the finale. */
@Composable
private fun RoundCard(q: QuizState) {
    val singer = q.player(q.currentPlayerIDs.firstOrNull())
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.widthIn(max = 720.dp)) {
        when {
            q.phase == QuizPhase.duelNext -> {
                StepHeader("Le Duel", "À ${singer?.name.orEmpty()} de chanter", q.duelWords?.let { "Prochaine manche : $it mots" }, singer?.let { hexColor(it.colorHex) } ?: Color.White)
            }
            q.stage == QuizMatchStage.finale -> {
                StepHeader("La finale", "${singer?.name.orEmpty()} joue la finale", "Cinq paliers dans la même chanson : 1 000, 2 000, 5 000, 10 000, 20 000 points.")
                q.title?.let { Pill(it, Icons.Rounded.EmojiEvents) }
            }
            q.stage == QuizMatchStage.common -> {
                StepHeader("La chanson commune", "${singer?.name.orEmpty()} chante", "Chaque mot juste à la suite rapporte 1 point. Au premier mot faux, le tour s'arrête.", singer?.let { hexColor(it.colorHex) } ?: Color.White)
                q.isolatedIDs?.mapNotNull { q.player(it)?.name }?.takeIf { it.isNotEmpty() }?.let { Pill("${it.joinToString(", ")} est isolé", Icons.Rounded.Headphones, Color.White) }
            }
            else -> StepHeader(q.phase.title, singer?.let { "À ${it.name}" } ?: q.format.title)
        }
    }
}

@Composable
private fun SongCard(q: QuizState) {
    val s = q.song ?: return
    val t = frameAge(q.phaseStartedAt)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.flipIn(t, 0.05)) {
        Text("LA CHANSON", color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Text(s.title, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
        Text(listOfNotNull(s.artist, s.year?.toString()).joinToString(" · "), color = Color.White.copy(alpha = 0.75f), fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Pill("Réglez la voix d'origine à droite avant que ça commence", Icons.Rounded.RecordVoiceOver, Color.White)
    }
}

/** The song playing: the lyrics scroll like Apple Music, then the slots appear for the blank. */
@Composable
private fun LyricsPane(q: QuizState) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { withFrameMillis { now = System.currentTimeMillis() } } }
    val t = q.clock?.positionSeconds(now) ?: 0.0
    val lines = q.lines.orEmpty()
    Column(Modifier.fillMaxSize().clip(Card).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 28.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            q.song?.let { Text(it.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 1); Text("  ${it.artist}", color = Color.White.copy(alpha = 0.6f), maxLines = 1, modifier = Modifier.weight(1f, false)) }
            Spacer(Modifier.weight(1f))
            LevelPill(q)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (lines.isNotEmpty()) LyricsScroll(lines, t, Modifier.fillMaxSize(), style = LyricStyle.copy(fontSize = 38.sp, lineHeight = 46.sp), anchor = if (q.phase == QuizPhase.approach) 0.3f else 0.4f,
                after = if (q.phase == QuizPhase.approach) 0 else 4)
            else Text("♪", Modifier.align(Alignment.Center), color = Color.White, fontSize = 48.sp)
        }
        AnimatedVisibility(q.phase == QuizPhase.approach && q.blank != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val pulse by rememberInfiniteTransition(label = "p").animateFloat(0.6f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "a")
                Text("À vous !", color = QuizLook.gold, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.alpha(pulse))
                Spacer(Modifier.height(10.dp))
                q.blank?.let { Slots(q, it, null, editable = false, big = 1.1f) {} }
            }
        }
    }
}

@Composable
private fun LevelPill(q: QuizState) = when {
    q.stage == QuizMatchStage.finale -> Pill(if (q.doubleStep) "Quitte ou double" else "Palier ${minOf((q.finaleStep ?: 0) + 1, 5)} · ${points(q.finaleStake ?: 0)}", Icons.Rounded.LocalFireDepartment)
    q.stage == QuizMatchStage.common -> Pill("Chanson commune · ligne ${(q.segment ?: 0) + 1}", Icons.Rounded.QueueMusic)
    q.format == QuizFormat.parcours && q.inFinale -> Pill("Quitte ou double", Icons.Rounded.LocalFireDepartment)
    q.format == QuizFormat.duel -> Pill("${q.duelWords ?: q.blank?.wordCount ?: 0} mots", Icons.Rounded.People)
    !q.practice && q.currentLevel != null -> Pill("${q.currentLevel} points", Icons.Rounded.Star)
    else -> Unit
}

/** Someone else answers: their slots (or every player's row in the party game). */
@Composable
private fun WatchAnswer(q: QuizState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
        val who = q.player(q.currentPlayerIDs.firstOrNull())
        StepHeader(q.phase.title, if (q.format == QuizFormat.ensemble) "Tout le monde répond…" else "${who?.name.orEmpty()} chante la suite", null)
        q.lines?.lastOrNull()?.let { Text(it.text, color = Color.White.copy(alpha = 0.7f), fontSize = 24.sp, textAlign = TextAlign.Center) }
        q.blank?.let { b -> if (q.format == QuizFormat.ensemble) EnsembleRows(q) else Slots(q, b, q.currentPlayerIDs.firstOrNull(), editable = false, big = 1.3f) {} }
    }
}

@Composable
private fun EnsembleRows(q: QuizState) {
    val revealing = q.verdicts != null
    q.expectedWords?.let { e ->
        Text(e.mapIndexed { i, w -> if (i < q.revealedCount) w else "•••" }.joinToString(" "), color = QuizLook.gold, fontSize = 26.sp, fontWeight = FontWeight.Black)
    }
    q.players.forEach { p ->
        val g = q.guesses[p.id]
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(50)).background(hexColor(p.colorHex).copy(alpha = 0.15f)).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(p.colorHex)))
            Text("  ${p.name}  ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (revealing) {
                val v = q.verdicts?.get(p.id).orEmpty()
                Text(buildAnnotatedString {
                    g?.words.orEmpty().forEachIndexed { i, w ->
                        withStyle(SpanStyle(color = if (i >= q.revealedCount) Color.White else if (v.getOrNull(i) == true) QuizLook.right else QuizLook.wrong)) { append(w.ifEmpty { "—" }) }
                        append(" ")
                    }
                }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            } else Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.MoreHoriz, null, tint = if (g?.locked == true) QuizLook.gold else Color.White.copy(alpha = 0.6f))
        }
    }
}

/** The glass capsules of the missing words; on the player's device a tap edits one. */
@Composable
private fun Slots(q: QuizState, blank: QuizBlank, playerID: String?, editable: Boolean, big: Float = 1f, editing: Int? = null, own: List<String>? = null, edit: (Int) -> Unit) {
    val words = own ?: playerID?.let { q.guesses[it]?.words }.orEmpty()
    val verdicts = playerID?.let { q.verdicts?.get(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(blank.wordCount) { i ->
            val hint = blank.hints.firstOrNull { it.index == i }
            val word = if (hint?.kind == "word") hint.text else words.getOrNull(i).orEmpty()
            val flipped = slotFlipped(q, playerID, i)
            val right = verdicts?.getOrNull(i) == true
            val flip by animateFloatAsState(if (flipped) 180f else 0f, tween(450), label = "flip")
            val letters = blank.letterCounts.getOrNull(i) ?: 4
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width((maxOf(letters, 3) * 16 * big + 40).dp).height((60 * big).dp).graphicsLayer { rotationX = if (flip > 90f) flip - 180f else flip; cameraDistance = 12f * density }
                    .clip(RoundedCornerShape(50)).background(if (flip > 90f) (if (right) QuizLook.right else QuizLook.wrong) else if (editing == i) QuizLook.gold.copy(alpha = 0.2f) else QuizLook.glass)
                    .border(if (editing == i) 4.dp else 2.dp, when { flip > 90f -> if (right) QuizLook.right else QuizLook.wrong; editing == i -> QuizLook.gold; q.guesses[playerID]?.locked == true || hint?.kind == "word" -> QuizLook.gold; else -> Color.White.copy(alpha = 0.3f) }, RoundedCornerShape(50))
                    .clickable(enabled = editable && hint?.kind != "word") { edit(i) },
                    contentAlignment = Alignment.Center) {
                    val shown = word.ifEmpty { if (hint?.kind == "initial") "${hint.text}…" else "" }
                    if (shown.isEmpty() && editable) Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.3f))
                    Text(shown, color = if (flip > 90f) Color.Black else if (hint?.kind == "word") QuizLook.right else Color.White.copy(alpha = if (word.isEmpty()) 0.5f else 1f),
                        fontSize = (24 * big).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
                }
                if (flipped && !right) q.expectedWords?.getOrNull(i)?.let { Text(it, color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = (18 * big).sp) }
                else if (verdicts == null) Text(blank.masks.getOrNull(i)?.replace('_', '•').orEmpty(), color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** The answer step: the line before, the slots (tap to edit), what the mic hears, then one big "Je valide". */
@Composable
private fun AnswerPane(vm: PadViewModel, q: QuizState, playerID: String) {
    val transcripts by vm.quizTranscripts.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    val g = q.guesses[playerID]
    val mine = if (q.format == QuizFormat.ensemble && q.verdicts == null) transcripts[playerID]?.words else g?.words
    val open = q.phase.isAnswering && g?.locked != true
    var editing by remember { mutableStateOf<Int?>(null) }
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val blank = q.blank ?: return
    LaunchedEffect(open) { if (!open) editing = null }
    fun commit(i: Int, advance: Boolean = true) {
        vm.quiz(ClientMessage.quizEditWord(i, text.trim(), playerID))
        if (advance && i + 1 < blank.wordCount) { editing = i + 1; text = mine?.getOrNull(i + 1).orEmpty() } else editing = null
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
            StepHeader(when { q.verdicts != null -> "Révélation"; g?.locked == true -> "Réponse validée"; else -> "À vous de chanter" },
                when { q.verdicts != null -> "Mot à mot…"; g?.locked == true -> "On attend la révélation"; q.recognition?.typingOnly == true -> "Écrivez la suite"; else -> "Chantez la suite !" })
            q.lines?.lastOrNull()?.let { Text(it.text, color = Color.White.copy(alpha = 0.7f), fontSize = 24.sp, textAlign = TextAlign.Center) }
            Slots(q, blank, playerID, editable = open, big = if (blank.wordCount <= 6) 1.4f else 1.1f, editing = editing, own = mine) { i ->
                editing?.let { if (it != i) commit(it, advance = false) }
                editing = i; text = mine?.getOrNull(i).orEmpty()
            }
            editing?.let { i ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Mot ${i + 1}/${blank.wordCount}", color = QuizLook.gold, fontWeight = FontWeight.Bold)
                    BasicTextField(text, { text = it }, Modifier.focusRequester(focus).widthIn(min = 260.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 22.dp, vertical = 14.dp),
                        textStyle = TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), singleLine = true, cursorBrush = SolidColor(QuizLook.gold),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { commit(i) }))
                    FilledIconButton({ commit(i) }, Modifier.size(56.dp), colors = IconButtonDefaults.filledIconButtonColors(QuizLook.gold, Color.Black)) { Icon(Icons.Rounded.Check, "OK") }
                    LaunchedEffect(i) { focus.requestFocus() }
                }
            }
            if (open && editing == null && q.recognition?.typingOnly != true) {
                var level by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(micOn) { while (true) { level = if (micOn) vm.phoneMicLevel else 0f; delay(50) } }
                Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, tint = if (q.listening[playerID] == true) QuizLook.right else Color.White)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(120.dp).height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.15f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0.03f, 1f)).background(Brush.horizontalGradient(listOf(QuizLook.right, QuizLook.gold))))
                    }
                    Spacer(Modifier.width(12.dp))
                    val heard = transcripts[playerID]?.words?.filter { it.isNotBlank() }.orEmpty()
                    Text(when { !micOn -> "Micro coupé : touchez une case pour écrire"; heard.isNotEmpty() -> "« ${heard.joinToString(" ")} »"; q.listening[playerID] == true -> "J'écoute…"; else -> "Chantez, j'écoute" },
                        color = Color.White.copy(alpha = 0.85f), fontStyle = if (heard.isNotEmpty()) FontStyle.Italic else FontStyle.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 420.dp))
                }
                Text("Un mot mal compris ? Touchez sa case pour le corriger.", color = Color.White.copy(alpha = 0.55f))
            }
        }
        if (q.verdicts == null && (q.phase.isAnswering || q.phase == QuizPhase.locked)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ vm.quiz(ClientMessage.quizResing(playerID)) }, Modifier.height(72.dp), enabled = open, shape = RoundedCornerShape(50)) {
                    Icon(Icons.Rounded.Mic, null); Text(" Rechanter", fontSize = 18.sp)
                }
                OutlinedButton({ vm.quiz(ClientMessage.quizGuess(List(blank.wordCount) { "" }, playerID)) }, Modifier.height(72.dp), enabled = open, shape = RoundedCornerShape(50)) {
                    Icon(Icons.Rounded.Backspace, null); Text(" Effacer", fontSize = 18.sp)
                }
                Box(Modifier.weight(1f)) { HoldToLock(vm.state.value.settings.quiz.holdToLock, g?.locked == true) { vm.quiz(ClientMessage.quizLock(playerID)) } }
            }
        }
    }
}

/** "Je valide": held for half a second with a filling bar when the setting asks for it, else a tap. */
@Composable
private fun HoldToLock(hold: Boolean, locked: Boolean, action: () -> Unit) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(50)).background(if (locked) QuizLook.gold.copy(alpha = 0.35f) else QuizLook.gold)
        .pointerInput(hold, locked) {
            if (locked) return@pointerInput
            detectTapGestures(onPress = {
                if (!hold) { action(); return@detectTapGestures }
                val job = scope.launch {
                    fill.animateTo(1f, tween(500, easing = LinearEasing))
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    action()
                }
                tryAwaitRelease()
                job.cancel()
                scope.launch { fill.animateTo(0f, tween(200)) }
            })
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).align(Alignment.CenterStart).background(Color.White.copy(alpha = 0.4f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.Verified, null, tint = Color.Black, modifier = Modifier.size(28.dp))
            Text(if (locked) "  Validé" else if (hold) "  Maintenez pour valider" else "  Je valide", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 22.sp)
        }
    }
}

/** Finale: stop with what is secured, or go on. Two big halves, the safe one on the left. */
@Composable
private fun FinaleChoice(vm: PadViewModel, q: QuizState) {
    val parcours = q.format == QuizFormat.parcours
    val score = q.scores[q.currentPlayerIDs.firstOrNull()] ?: 0
    val secured = if (parcours) score else q.finaleSecured ?: 0
    val stake = q.finaleStake ?: 0
    val double = parcours || q.doubleStep
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
        StepHeader(if (parcours) "Le Parcours" else "La finale", if (double) "Quitte ou double ?" else "Je m'arrête ou je continue ?",
            when {
                parcours -> "$score points en jeu : juste, ils doublent ; une erreur, ils sont divisés par deux."
                double -> "Un dernier blanc : juste, la cagnotte double. Une erreur : la finale ne rapporte rien."
                else -> "Une erreur au palier suivant : vous gardez ${points(secured)} pts."
            })
        Row(Modifier.fillMaxWidth().heightIn(max = 260.dp).weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            BigTile(Modifier.weight(1f).fillMaxHeight(), color = QuizLook.right, onClick = { vm.quiz(ClientMessage.quizFinale(false)) }) {
                Icon(Icons.Rounded.PanTool, null, Modifier.size(52.dp), tint = QuizLook.right)
                Text("Je m'arrête", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Je garde ${points(secured)} pts", color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp)
            }
            BigTile(Modifier.weight(1f).fillMaxHeight(), selected = true, color = QuizLook.wrong, onClick = { vm.quiz(ClientMessage.quizFinale(true)) }) {
                Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(52.dp), tint = QuizLook.gold)
                Text(if (double) "Quitte ou double" else "Je continue", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text(when { parcours -> "${points(score * 2)} ou ${points(score / 2)}"; double -> "${points(stake)} ou 0"; else -> "Palier à ${points(stake)} pts" }, color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp)
            }
        }
    }
}

/** Shared song: the player waiting for their turn sees and hears nothing of it. */
@Composable
private fun IsolatedScreen(vm: PadViewModel, q: QuizState, playerID: String) {
    LaunchedEffect(q.gameID, playerID) { vm.quizMicOff() }
    val pulse by rememberInfiniteTransition(label = "iso").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "s")
    Column(Modifier.fillMaxSize().clip(Card).background(Brush.radialGradient(listOf(Color(0xFF1C0F20), Color.Black))).padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(150.dp).scale(pulse).clip(CircleShape).background(QuizLook.gold.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Headphones, null, Modifier.size(84.dp), tint = QuizLook.gold)
        }
        Text("Vous êtes isolé", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
        Text("Ne regardez pas l'écran et ne écoutez pas : ${q.player(playerID)?.name.orEmpty()} chantera la même chanson juste après.", color = Color.White.copy(alpha = 0.8f), fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 640.dp))
        // One tablet for both players: the one who sings now takes it.
        q.currentPlayerIDs.mapNotNull { q.player(it) }.filter { it.padID == null || it.padID == vm.myPadID }.forEach { p ->
            Button({ vm.quiz(ClientMessage.quizClaim(p.id)) }, Modifier.height(64.dp), shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(hexColor(p.colorHex), Color.Black)) {
                Icon(Icons.Rounded.Mic, null); Text("  C'est à moi de chanter : ${p.name}", fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }
        if (vm.isHost) OutlinedButton({ vm.quiz(ClientMessage.quizControl(if (q.paused) QuizCommand.resume else QuizCommand.pause)) }, Modifier.height(56.dp)) { Text(if (q.paused) "Reprendre" else "Pause", color = Color.White) }
    }
}

// MARK: Side rail

@Composable
private fun SideRail(vm: PadViewModel, q: QuizState, playerID: String?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Scores(q, playerID)
        if (q.stage == QuizMatchStage.finale) FinaleLadder(q)
        if (q.format == QuizFormat.parcours && !q.practice) ParcoursLadder(q)
        if (voiceShown(q)) VoiceCard(vm, q)
        if (playerID != null) Jokers(vm, q, playerID)
        val free = q.players.filter { it.padID == null }
        if (playerID == null && free.isNotEmpty()) Glass {
            Text("Vous jouez ?", fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
            free.forEach { p ->
                Button({ vm.quiz(ClientMessage.quizClaim(p.id)) }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(hexColor(p.colorHex), Color.Black)) {
                    Text("C'est moi : ${p.name}", fontWeight = FontWeight.Black)
                }
            }
        }
        if (vm.isHost) HostTools(vm, q)
    }
}

@Composable
private fun Scores(q: QuizState, playerID: String?) = Glass {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(q.phase.title, color = QuizLook.gold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (q.stage != null) Text(q.stage.title, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
    }
    val list = if (q.isMatch) q.matchPlayers else q.players
    val best = list.maxOfOrNull { q.scores[it.id] ?: 0 } ?: 0
    list.forEach { p ->
        val active = p.id in q.currentPlayerIDs && q.format != QuizFormat.ensemble
        val score by animateIntAsState(q.scores[p.id] ?: 0, tween(700), label = "score")
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(hexColor(p.colorHex).copy(alpha = if (active) 0.32f else 0.1f))
            .border(if (p.id == playerID) 2.dp else 0.dp, if (p.id == playerID) hexColor(p.colorHex) else Color.Transparent, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(p.colorHex)))
            if ((q.isMatch && p.id == q.holderID) || (q.format == QuizFormat.duel && q.champion?.playerID == p.id)) Text(" 👑")
            Text("  ${p.name}", Modifier.weight(1f), color = Color.White, fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1)
            if (q.isIsolated(p.id)) Icon(Icons.Rounded.Headphones, "isolé", Modifier.padding(end = 6.dp).size(18.dp), tint = Color.White.copy(alpha = 0.7f))
            if (q.guesses[p.id]?.locked == true) Icon(Icons.Rounded.Lock, null, Modifier.padding(end = 6.dp).size(18.dp), tint = QuizLook.gold)
            if (!q.practice) Text("$score", color = if (score == best && best > 0) QuizLook.gold else Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
        }
    }
    if (q.stage == QuizMatchStage.finale) Text("Cagnotte : ${points(q.finaleSecured ?: 0)} pts", color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = 20.sp)
    q.event?.takeIf { System.currentTimeMillis() + Clock.offsetMs - it.at < 5000 }?.let { e ->
        Text("✨ ${e.text}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(QuizLook.glass).padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

@Composable
private fun FinaleLadder(q: QuizState) = Glass {
    Text("Les paliers", fontWeight = FontWeight.Black, color = Color.White)
    val step = q.finaleStep ?: 0
    val secured = q.finaleSecured ?: 0
    q.finaleValues.orEmpty().withIndex().reversed().forEach { (i, v) ->
        val done = secured >= v
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(if (i == step) QuizLook.gold.copy(alpha = 0.22f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(points(v), Modifier.weight(1f), color = if (i == step) QuizLook.gold else Color.White.copy(alpha = if (done) 1f else 0.6f), fontWeight = FontWeight.Black, fontSize = 18.sp)
            Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) QuizLook.right else Color.White.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun ParcoursLadder(q: QuizState) = Glass {
    Text("Les niveaux", fontWeight = FontWeight.Black, color = Color.White)
    q.ladder.withIndex().reversed().forEach { (i, r) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(if (i == q.levelIndex && !q.inFinale) QuizLook.gold.copy(alpha = 0.22f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${r.level}", Modifier.width(44.dp), color = if (i == q.levelIndex) QuizLook.gold else Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text(r.theme.orEmpty(), Modifier.weight(1f), color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            when (r.right) {
                true -> Icon(Icons.Rounded.CheckCircle, null, tint = QuizLook.right)
                false -> Icon(Icons.Rounded.Cancel, null, tint = QuizLook.wrong)
                null -> Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = Color.White.copy(alpha = 0.4f))
            }
        }
    }
}

private fun voiceShown(q: QuizState) = q.phase in listOf(QuizPhase.intro, QuizPhase.board, QuizPhase.songChoice, QuizPhase.roundIntro, QuizPhase.duelNext,
    QuizPhase.songReveal, QuizPhase.playing, QuizPhase.approach, QuizPhase.playOut)

/** How loud the original singers are before the blank: set at the start of each song, faded out before the missing words. */
@Composable
private fun VoiceCard(vm: PadViewModel, q: QuizState) {
    val state by vm.state.collectAsState()
    val server = (q.voiceVolume ?: state.settings.quiz.originalVoice).toFloat()
    var local by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(q.voiceVolume) { local = null }
    val v = local ?: server
    fun send(x: Float) { local = x; vm.quiz(ClientMessage.quizVoice((x * 20).roundToInt() / 20.0)) }
    Glass(tint = QuizLook.gold.copy(alpha = 0.1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.RecordVoiceOver, null, tint = QuizLook.gold)
            Text("  Voix d'origine", Modifier.weight(1f), fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
            Text("${(v * 100).roundToInt()} %", color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ send(0f) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.VolumeOff, "Couper", tint = Color.White) }
            Slider(v, { local = it }, Modifier.weight(1f), valueRange = 0f..1f, onValueChangeFinished = { local?.let(::send) },
                colors = SliderDefaults.colors(thumbColor = QuizLook.gold, activeTrackColor = QuizLook.gold))
            IconButton({ send(1f) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.VolumeUp, "Fort", tint = Color.White) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0f to "Sans", 0.3f to "Douce", 0.6f to "Moyenne", 1f to "Forte").forEach { (x, label) ->
                FilterChip(abs(v - x) < 0.03f, { send(x) }, { Text(label) })
            }
        }
        Text("Coupée juste avant les paroles manquantes, elle revient après.", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Jokers(vm: PadViewModel, q: QuizState, playerID: String) {
    if (q.blank == null || q.phase in listOf(QuizPhase.board, QuizPhase.intro, QuizPhase.finaleOffer, QuizPhase.songChoice, QuizPhase.roundIntro)) return
    val g = q.guesses[playerID]
    val open = q.phase.isAnswering && g?.locked != true
    val left = q.jokersLeft[playerID] ?: QuizJokerCounts.none
    // The match gives only some jokers (replays in the themes, initials in the finale): the others are not shown.
    val kinds = QuizJokerKind.entries.filter { k -> !q.isMatch || left[k] > 0 || (q.stage == QuizMatchStage.finale && k == QuizJokerKind.initiales) || (q.stage == QuizMatchStage.themes && k == QuizJokerKind.reecoute) }
    if (kinds.isEmpty()) return
    Glass {
        Text("Jokers", fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            kinds.forEach { k ->
                val n = left[k]
                val enabled = n > 0 && open
                Column(Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(20.dp)).background(if (enabled) QuizLook.gold.copy(alpha = 0.18f) else QuizLook.glass)
                    .clickable(enabled = enabled) { vm.quiz(ClientMessage.quizJoker(k, playerID)) }.graphicsLayer { alpha = if (enabled) 1f else 0.4f }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(k.icon, null, tint = QuizLook.gold, modifier = Modifier.size(28.dp))
                    Text(k.title, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(if (n >= QuizJokerCounts.UNLIMITED) "∞" else "×$n", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HostTools(vm: PadViewModel, q: QuizState) {
    var open by rememberSaveable { mutableStateOf(false) }
    Glass {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, null, tint = Color.White)
            Text("  Hôte", Modifier.weight(1f), fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
            HostButton(if (q.paused) "Reprendre" else "Pause", if (q.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, Modifier) { vm.quiz(ClientMessage.quizControl(if (q.paused) QuizCommand.resume else QuizCommand.pause)) }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Color.White, modifier = Modifier.padding(start = 8.dp))
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostButton("Suivant", Icons.Rounded.SkipNext, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.next)) }
                    HostButton("Rejouer", Icons.Rounded.Replay, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.replay)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostButton("Passer", Icons.Rounded.FastForward, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.skip)) }
                    if (q.phase.isAnswering) HostButton("Tout valider", Icons.Rounded.Lock, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizLock()) }
                }
                HostButton("Terminer la partie", Icons.Rounded.Stop, Modifier.fillMaxWidth(), danger = true) { vm.quiz(ClientMessage.quizControl(QuizCommand.end)) }
            }
        }
        if (q.verdicts != null) {
            Text("Arbitre : touchez un mot pour changer le verdict", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
            val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
            ids.forEach { id ->
                Text(q.player(id)?.name.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                val v = q.verdicts[id].orEmpty()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    q.guesses[id]?.words.orEmpty().forEachIndexed { i, w ->
                        val ok = v.getOrNull(i) == true
                        Text(w.ifEmpty { "—" }, Modifier.clip(RoundedCornerShape(50)).background(if (ok) QuizLook.right else QuizLook.wrong)
                            .clickable { vm.quiz(ClientMessage.quizOverride(id, i, !ok)) }.padding(horizontal = 14.dp, vertical = 8.dp), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HostButton(label: String, icon: ImageVector, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), colors = if (danger) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer) else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Icon(icon, null, Modifier.size(18.dp)); Text(" $label", maxLines = 1, style = MaterialTheme.typography.labelLarge)
    }

// MARK: Full-screen shows

/** The round's result over the whole screen: a colourful 3D show for a win, a calm one otherwise. */
@Composable
private fun OutcomeShow(q: QuizState, t: Double) {
    val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
    val bell = q.bellRang == true
    val winners = ids.filter { id -> bell || q.verdicts?.get(id)?.let { v -> v.isNotEmpty() && v.all { it } } == true }
    val win = winners.isNotEmpty()
    val who = q.player(q.currentPlayerIDs.firstOrNull())?.name.orEmpty()
    val colors = winners.mapNotNull { q.player(it) }.map { hexColor(it.colorHex) }
    val head = when {
        bell -> "$who passe devant !"
        q.stage == QuizMatchStage.common -> if (win) "Ligne juste !" else "Arrêt sur ce mot"
        q.stage == QuizMatchStage.finale -> if (win) "Palier franchi !" else "La finale s'arrête là"
        q.format == QuizFormat.parcours && q.inFinale -> if (win) "Légende !" else "Divisé par deux…"
        else -> if (win) (if (q.format == QuizFormat.ensemble) "Bravo !" else "C'est la suite !") else "Pas tout à fait…"
    }
    Box(Modifier.fillMaxSize().celebrationBackdrop(win).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        if (win) {
            QuizCelebration(t, colors)
            ScoreShowEffects(t + 1.2, "${q.gameID}-${q.round}", if (q.stage == QuizMatchStage.finale || q.inFinale) ScoreShow.Tier.Legend else ScoreShow.Tier.Fireworks, colors + festive, true, Offset(0.5f, 0.4f))
        } else QuizCelebration(t, listOf(QuizLook.wrong, QuizLook.plum), intensity = 0.35f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(40.dp)) {
            Text(head, fontSize = 76.sp, lineHeight = 84.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.flipIn(t),
                style = TextStyle(brush = if (win) Brush.verticalGradient(listOf(Color.White, QuizLook.gold, Color(0xFFFF7A2E))) else Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.8f))),
                    shadow = androidx.compose.ui.graphics.Shadow(if (win) QuizLook.gold.copy(alpha = 0.6f) else Color.Black, Offset(0f, 6f), 30f)))
            val a = ScoreShow.appear(t, 0.5).toFloat()
            Box(Modifier.graphicsLayer { alpha = a; translationY = (1 - a) * 40f }) {
                if (q.blank != null && q.format != QuizFormat.ensemble) q.currentPlayerIDs.firstOrNull()?.let { Slots(q, q.blank, it, editable = false, big = 1.2f) {} }
                else q.expectedWords?.let { Text(it.joinToString(" "), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center) }
            }
            val b = ScoreShow.appear(t, 1.0).toFloat()
            Row(Modifier.graphicsLayer { alpha = b; scaleX = 0.8f + 0.2f * b; scaleY = scaleX }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (q.stage == QuizMatchStage.finale) Pill("Cagnotte ${points(q.finaleSecured ?: 0)} pts", Icons.Rounded.Star)
                q.roundPoints?.forEach { (id, p) ->
                    if (p != 0) q.player(id)?.let { pl ->
                        Text("${pl.name} ${if (p > 0) "+$p" else "$p"}", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 26.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (p > 0) hexColor(pl.colorHex) else QuizLook.wrong).padding(horizontal = 20.dp, vertical = 10.dp))
                    }
                }
            }
        }
    }
}

/** The final score over the whole screen, before the results page. Tap to skip. */
@Composable
private fun GameOverShow(q: QuizState, t: Double, skip: () -> Unit) {
    val winners = q.winnerIDs.orEmpty().mapNotNull { q.player(it) }
    val top = q.players.maxOfOrNull { q.scores[it.id] ?: 0 } ?: 0
    val lead = winners.firstOrNull() ?: q.players.filter { (q.scores[it.id] ?: 0) == top }.singleOrNull()?.takeIf { top > 0 }
    val finale = q.isMatch && q.stage == QuizMatchStage.finale
    val total = if (finale) q.finaleSecured ?: 0 else lead?.let { q.scores[it.id] ?: 0 } ?: 0
    val count = (total * ScoreShow.easeOut((t - 0.8) / 2)).roundToInt()
    val colors = winners.map { hexColor(it.colorHex) }
    Box(Modifier.fillMaxSize().celebrationBackdrop(true).clickable(remember { MutableInteractionSource() }, null) { skip() }, contentAlignment = Alignment.Center) {
        QuizCelebration(t, colors)
        if (!q.practice && total > 0) ScoreShowEffects(t, q.gameID, if (q.title != null) ScoreShow.Tier.Legend else ScoreShow.Tier.Fireworks, colors + festive, true, Offset(0.5f, 0.42f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuizWordmark(44)
            Text(when { lead != null -> if (winners.size > 1) winners.joinToString(" & ") { it.name } else lead.name; q.players.size > 1 && top > 0 -> "Égalité !"; else -> "Partie terminée" },
                fontSize = 52.sp, fontWeight = FontWeight.Black, color = lead?.let { hexColor(it.colorHex) } ?: Color.White, modifier = Modifier.flipIn(t, 0.3))
            if (finale) Text("points gagnés pour la cagnotte", color = Color.White.copy(alpha = 0.8f), fontSize = 22.sp)
            if (!q.practice) Text("$count", fontSize = 150.sp, lineHeight = 150.sp, fontWeight = FontWeight.Black, modifier = Modifier.flipIn(t, 0.7),
                style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, QuizLook.gold, Color(0xFFFF7A2E))), shadow = androidx.compose.ui.graphics.Shadow(QuizLook.gold.copy(alpha = 0.5f), Offset(0f, 8f), 40f)))
            q.title?.let { Pill(it, Icons.Rounded.EmojiEvents) }
            Spacer(Modifier.height(12.dp))
            Text("Touchez pour voir les résultats", color = Color.White.copy(alpha = 0.55f * ScoreShow.appear(t, 3.0).toFloat()))
        }
    }
}

// MARK: After the game

@Composable
private fun QuizPostGame(vm: PadViewModel, q: QuizState, wide: Boolean, newGame: () -> Unit) {
    var stats by remember { mutableStateOf<QuizStats?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(q.gameID) { delay(300); shown = true; delay(1000); stats = vm.quizStats() }
    val ranked = q.players.sortedByDescending { q.scores[it.id] ?: 0 }
    val left: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("RÉSULTATS · ${q.format.title.uppercase()}", color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            q.title?.let { Text(it, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black) }
            ranked.forEachIndexed { i, p ->
                val score by animateIntAsState(if (shown) q.scores[p.id] ?: 0 else 0, tween(1600, delayMillis = i * 150), label = "score")
                val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(500, delayMillis = i * 150), label = "row")
                Row(Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha; translationX = (1 - alpha) * 80f }.clip(Card)
                    .background(Brush.horizontalGradient(listOf(hexColor(p.colorHex).copy(alpha = if (i == 0) 0.45f else 0.15f), Color.Transparent))).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (i == 0) "🏆" else "${i + 1}", color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Black, fontSize = 26.sp, modifier = Modifier.width(48.dp))
                    Box(Modifier.size(16.dp).clip(CircleShape).background(hexColor(p.colorHex)))
                    Text("  ${p.name}", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
                    if (!q.practice) Text("$score", color = Color.White, fontWeight = FontWeight.Black, fontSize = 40.sp)
                }
            }
            if (q.isMatch || q.format == QuizFormat.duel) q.champion?.let { c ->
                Glass(tint = QuizLook.gold.copy(alpha = 0.15f)) {
                    Text("👑 ${c.name} : tenant du titre, ${c.streak} victoire${if (c.streak > 1) "s" else ""}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    if (q.stage == QuizMatchStage.finale) Text("Finale : ${points(q.finaleSecured ?: 0)} pts gagnés", color = QuizLook.gold, fontWeight = FontWeight.Bold)
                    Text("Cagnotte : ${points(c.cagnotte ?: 0)} pts", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)
                }
            }
            if (q.challengeAvailable == true && vm.isHost) Glass(tint = QuizLook.wrong.copy(alpha = 0.15f)) {
                Text("Défier le tenant du titre ?", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text("Un duel contre ${q.champion?.name.orEmpty()} sur la même chanson.", color = Color.White.copy(alpha = 0.8f))
                Button({ vm.quiz(ClientMessage.quizControl(QuizCommand.next)) }, Modifier.height(56.dp), colors = ButtonDefaults.buttonColors(QuizLook.wrong, Color.Black)) { Text("Lancer le duel", fontWeight = FontWeight.Black) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { PrimaryButton("Nouvelle partie", Icons.Rounded.Replay) { newGame() } }
                if (vm.canControlLive) OutlinedButton({ vm.setMode(AppMode.karaoke) }, Modifier.height(72.dp), shape = RoundedCornerShape(50)) {
                    Icon(Icons.Rounded.Mic, null); Text("  Karaoké", fontSize = 18.sp)
                }
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Toutes vos parties", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
            val s = stats
            if (s == null) CircularProgressIndicator(color = QuizLook.gold) else {
                val tiles = buildList {
                    add("${(s.wordAccuracy * 100).toInt()} %" to "de mots justes")
                    add("${(s.roundAccuracy * 100).toInt()} %" to "de manches réussies")
                    add("${s.jokersUsed}" to "jokers utilisés")
                    s.averageSecondsToLock?.let { add("%.1f s".format(it) to "pour valider, en moyenne") }
                    add("${s.longestStreak}" to (s.streakHolder?.let { "plus longue série ($it)" } ?: "plus longue série"))
                }
                tiles.forEachIndexed { i, (v, l) ->
                    val a = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { delay(i * 100L); a.animateTo(1f, tween(400)) }
                    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationX = (1 - a.value) * 60f }.clip(RoundedCornerShape(20.dp))
                        .background(Brush.horizontalGradient(listOf(festive[i % festive.size].copy(alpha = 0.22f), QuizLook.glass))).padding(16.dp)) {
                        Text(v, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text(l, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    Panes(wide, left, right)
}
