@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)

package io.github.yohann69.sing.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.github.yohann69.sing.protocol.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin

// MARK: Model

/** Everything the quiz screens show, read from the view model (or made up for the screenshot tests). */
data class QuizUi(
    val quiz: QuizState? = null,
    /** The player answering on this tablet now. */
    val me: String? = null,
    val myPlayers: List<String> = emptyList(),
    val singers: List<Singer> = emptyList(),
    val mySinger: Long? = null,
    val connected: Boolean = true,
    val canControl: Boolean = true,
    val isHost: Boolean = true,
    val myPadID: String? = null,
    val settings: QuizSettings = QuizSettings(),
    val resumable: Boolean = false,
    val transcripts: Map<String, QuizTranscript> = emptyMap(),
    val micOn: Boolean = false,
    val stats: QuizStats? = null,
)

/** What the screens can do. */
class QuizAct(
    val send: (String) -> Unit = {},
    val setMode: (AppMode) -> Unit = {},
    val micLevel: () -> Float = { 0f },
    val search: suspend (String) -> List<SongSummary> = { emptyList() },
    val artwork: (Long) -> String? = { null },
    val openSettings: () -> Unit = {},
    val pickSinger: () -> Unit = {},
    val micOff: () -> Unit = {},
)

enum class HomeStep { formats, players }

/** One line that says how each game is played. */
val QuizFormat.rule get() = when (this) {
    QuizFormat.match -> "Le tenant du titre contre un challenger"
    QuizFormat.parcours -> "Cinq niveaux, puis quitte ou double"
    QuizFormat.duel -> "Chacun son tour, un mot de plus"
    QuizFormat.ensemble -> "Tout le monde répond en secret, puis on révèle"
    QuizFormat.entrainement -> "Sans points, jokers illimités, votre chanson"
}

private val warm = listOf(Color(0xFFFFC145), Color(0xFFFF8A3D), Color(0xFF9BE564), Color(0xFFFFE45C), Color(0xFF4FD08A), Color(0xFFF2A541))

private fun QuizState.playerColor(id: String?) = player(id)?.let { hexColor(it.colorHex) }

// MARK: Root

/**
 * "La Suite !" on a landscape tablet: a living stage behind, the game on the left (8 columns), the scores and the
 * context on the right (4 columns). The win and the final score take the whole screen, so does the isolation booth.
 */
@Composable
fun QuizStage(ui: QuizUi, act: QuizAct, startStep: HomeStep = HomeStep.formats, startFormat: QuizFormat = QuizFormat.match, endShown: Boolean = false) {
    var homeAfter by rememberSaveable { mutableStateOf<String?>(null) }
    var endSeen by rememberSaveable { mutableStateOf<String?>(if (endShown) ui.quiz?.gameID else null) }
    var peek by remember { mutableStateOf<String?>(null) }
    val q = ui.quiz?.takeIf { !it.suspended && it.phase != QuizPhase.suspended }
    val haze = rememberHazeState()
    val isolated = q != null && ui.myPlayers.any { q.isIsolated(it) } && ui.myPlayers.none { it in q.currentPlayerIDs } && peek != q.gameID
    val screen = when {
        q == null -> "home"
        q.phase == QuizPhase.gameOver && homeAfter == q.gameID -> "home"
        q.phase == QuizPhase.gameOver -> "post"
        else -> "game"
    }
    val glow = q?.playerColor(q.currentPlayerIDs.firstOrNull())?.takeIf { screen == "game" } ?: QuizLook.amber
    CompositionLocalProvider(LocalHaze provides haze) {
        Box(Modifier.fillMaxSize().background(QuizLook.base)) {
            StageBackdrop(Modifier.hazeSource(haze), glow, ui.settings.spotlights)
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val wide = maxWidth >= 900.dp
                Column(Modifier.fillMaxSize().padding(horizontal = if (wide) QSpace.margin else 16.dp).padding(top = 20.dp, bottom = if (wide) 32.dp else 12.dp)) {
                    TopBar(ui, act, q)
                    Spacer(Modifier.height(24.dp))
                    AnimatedContent(screen, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
                        (fadeIn(tween(450)) + scaleIn(spring(0.8f, 300f), 0.94f)) togetherWith (fadeOut(tween(250)) + scaleOut(tween(250), 1.04f))
                    }, label = "screen") { s ->
                        when {
                            s == "home" || q == null -> QuizHome(ui, act, wide, startStep, startFormat)
                            s == "post" -> Results(ui, act, q, wide) { homeAfter = q.gameID }
                            else -> Panes(wide, main = { GameMain(ui, act, q) }, side = { Rail(ui, act, q) })
                        }
                    }
                }
            }
            AnimatedVisibility(isolated, enter = fadeIn(tween(500)), exit = fadeOut(tween(400))) {
                if (q != null) Booth(ui, act, q, ui.myPlayers.first { q.isIsolated(it) }) { peek = q.gameID }
            }
            if (q != null && (q.phase == QuizPhase.outcome || (q.phase == QuizPhase.gameOver && homeAfter != q.gameID && endSeen != q.gameID))) {
                val age = frameAge(q.phaseStartedAt)
                if (q.phase == QuizPhase.outcome) OutcomeShow(q, age)
                else if (age < 10) GameOverShow(q, age) { endSeen = q.gameID }
            }
        }
    }
}

/** The 8 + 4 column split on a tablet; two swiped pages on a phone. */
@Composable
private fun Panes(wide: Boolean, main: @Composable () -> Unit, side: @Composable () -> Unit) {
    if (wide) Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) { main() }
        Spacer(Modifier.width(QSpace.gutter))
        Box(Modifier.width(QSpace.rail).fillMaxHeight()) { side() }
    } else {
        val pager = rememberPagerState { 2 }
        HorizontalPager(pager, Modifier.fillMaxSize()) { page -> Box(Modifier.fillMaxSize()) { if (page == 0) main() else side() } }
    }
}

// MARK: Top bar

@Composable
private fun TopBar(ui: QuizUi, act: QuizAct, q: QuizState?) {
    Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        var open by remember { mutableStateOf(false) }
        Box {
            Row(Modifier.height(64.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).border(1.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                .clickable(enabled = ui.canControl) { open = true }.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Quiz, null, Modifier.size(30.dp), tint = QuizLook.gold)
                Spacer(Modifier.width(12.dp))
                Text(buildAnnotatedString { append("La Suite "); withStyle(SpanStyle(color = QuizLook.gold)) { append("!") } }, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
                if (ui.canControl) Icon(Icons.Rounded.ExpandMore, null, Modifier.padding(start = 6.dp).size(28.dp), tint = Color.White.copy(alpha = 0.6f))
            }
            DropdownMenu(open, { open = false }, containerColor = Color(0xFF241128)) {
                DropdownMenuItem({ Text("Passer en Karaoké", fontSize = 22.sp, color = Color.White) }, { open = false; act.setMode(AppMode.karaoke) },
                    leadingIcon = { Icon(Icons.Rounded.Mic, null, tint = QuizLook.gold) }, modifier = Modifier.height(64.dp))
            }
        }
        q?.let {
            Spacer(Modifier.width(16.dp))
            Row(Modifier.height(52.dp).clip(RoundedCornerShape(50)).background(QuizLook.gold.copy(alpha = 0.16f)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(it.format.icon, null, Modifier.size(26.dp), tint = QuizLook.gold)
                Spacer(Modifier.width(10.dp))
                Text(listOfNotNull(it.format.title, it.stage?.title).joinToString(" · "), color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = 22.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
        if (!ui.connected) Row(Modifier.padding(end = 16.dp).height(52.dp).clip(RoundedCornerShape(50)).background(QuizLook.wrong.copy(alpha = 0.9f)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WifiOff, null, Modifier.size(24.dp), tint = Color.Black)
            Text("  Reconnexion au Mac…", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        RoundControl(Icons.Rounded.Settings, null, onClick = act.openSettings)
        Spacer(Modifier.width(14.dp))
        val singer = ui.singers.firstOrNull { it.id == ui.mySinger }
        Row(Modifier.height(64.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).border(1.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
            .clickable(onClick = act.pickSinger).padding(start = 8.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (singer != null) { Avatar(singer.name, singer.emoji, hexColor(singer.colorHex), 48.dp); Spacer(Modifier.width(12.dp)); Text(singer.name, fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1) }
            else { Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(28.dp), tint = Color.White) }; Text("Qui joue ?", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White) }
        }
    }
}

// MARK: Home

@Composable
private fun QuizHome(ui: QuizUi, act: QuizAct, wide: Boolean, startStep: HomeStep, startFormat: QuizFormat) {
    var step by rememberSaveable { mutableStateOf(startStep) }
    var format by rememberSaveable { mutableStateOf(startFormat) }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        AnimatedContent(step, Modifier.fillMaxSize(), transitionSpec = {
            if (targetState == HomeStep.players) (fadeIn(tween(400)) + slideInHorizontally(spring(0.85f, 260f)) { it / 5 }) togetherWith fadeOut(tween(250))
            else (fadeIn(tween(400)) + slideInHorizontally(spring(0.85f, 260f)) { -it / 5 }) togetherWith fadeOut(tween(250))
        }, label = "home") { s ->
            val scope = this
            when (s) {
                HomeStep.formats -> FormatsScreen(ui, act, wide, format, this@SharedTransitionLayout, scope) { format = it; step = HomeStep.players }
                HomeStep.players -> PlayersScreen(ui, act, wide, format, this@SharedTransitionLayout, scope) { step = HomeStep.formats }
            }
        }
    }
}

@Composable
private fun FormatIcon(f: QuizFormat, size: Dp, modifier: Modifier = Modifier) =
    Box(modifier.size(size).shadow(18.dp, RoundedCornerShape(size * 0.28f), spotColor = QuizLook.gold).clip(RoundedCornerShape(size * 0.28f)).background(GoldBrush), contentAlignment = Alignment.Center) {
        Icon(f.icon, null, Modifier.size(size * 0.55f), tint = Color(0xFF1B0D05))
    }

/** The big animated wordmark: "La / Suite !" with a light sweeping over it. */
@Composable
private fun Wordmark(size: Float) {
    val t by rememberInfiniteTransition(label = "wm").animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "s")
    val sway by rememberInfiniteTransition(label = "sway").animateFloat(-1f, 1f, infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r")
    val sheen = Brush.linearGradient(listOf(Color.White, Color.White, Color(0xFFFFF1C9), Color.White, Color.White),
        start = Offset(-600f + 1800f * t, 0f), end = Offset(-200f + 1800f * t, 400f))
    Column(Modifier.graphicsLayer { rotationY = sway * 6f; rotationX = sway * -2f; cameraDistance = 30f * density }) {
        Text("La", style = TextStyle(brush = sheen, fontSize = (size * 0.7f).sp, lineHeight = (size * 0.72f).sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp,
            shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 8f), 24f)))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Suite", style = TextStyle(brush = sheen, fontSize = size.sp, lineHeight = (size * 0.98f).sp, fontWeight = FontWeight.Black, letterSpacing = (-4).sp,
                shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 8f), 24f)))
            val pop by rememberInfiniteTransition(label = "bang").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
            Text(" !", Modifier.graphicsLayer { scaleX = pop; scaleY = pop; rotationZ = 8f * (pop - 1f) * 10f }, style = glowStyle(TextStyle(fontSize = (size * 1.05f).sp, lineHeight = (size * 0.98f).sp, fontWeight = FontWeight.Black)))
        }
    }
}

@Composable
private fun FormatsScreen(ui: QuizUi, act: QuizAct, wide: Boolean, current: QuizFormat, shared: SharedTransitionScope, anim: AnimatedVisibilityScope, pick: (QuizFormat) -> Unit) = with(shared) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        Column(Modifier.weight(5f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Eyebrow("Le quiz des paroles")
                Spacer(Modifier.height(10.dp))
                Wordmark(if (wide) 132f else 80f)
                Spacer(Modifier.height(18.dp))
                Text("Chantez la suite des paroles.\nUn mot de travers, et c'est perdu.", style = QType.subtitle.copy(fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f)))
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (ui.resumable) Glass(Modifier.fillMaxWidth(), tint = QuizLook.gold, strength = 1.6f, padding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PauseCircle, null, Modifier.size(44.dp), tint = QuizLook.gold)
                        Text("Une partie est en pause", Modifier.weight(1f).padding(start = 14.dp), style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Black))
                        GoldPill("Reprendre", Icons.Rounded.PlayArrow, height = 64.dp, enabled = ui.canControl) { act.send(ClientMessage.quizResume()) }
                    }
                }
                ui.stats?.takeIf { it.games > 0 }?.let { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigStat("${s.games}", "parties", Modifier.weight(1f))
                        BigStat("${(s.wordAccuracy * 100).roundToInt()} %", "mots justes", Modifier.weight(1f))
                        BigStat(s.holderName ?: "${s.bestScore}", if (s.holderName != null) "tenant" else "record", Modifier.weight(1f))
                    }
                }
            }
        }
        Column(Modifier.weight(7f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Eyebrow("Choisissez un jeu")
            QuizFormat.playable.forEachIndexed { i, f ->
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(80L * i); appear.animateTo(1f, spring(0.7f, 220f)) }
                val on = f == current
                Row(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = appear.value; translationX = (1 - appear.value) * 120f }
                    .clip(RoundedCornerShape(QSpace.corner)).clickable { pick(f) }) {
                    Glass(Modifier.fillMaxSize(), tint = if (on) QuizLook.gold else Color.White, strength = if (on) 1.5f else 1f, padding = 0.dp) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            FormatIcon(f, 84.dp, Modifier.sharedElement(rememberSharedContentState("icon-$f"), anim))
                            Column(Modifier.weight(1f).padding(horizontal = 24.dp)) {
                                Text(f.title, Modifier.sharedBounds(rememberSharedContentState("title-$f"), anim), style = QType.title, maxLines = 1)
                                Text(f.rule, style = QType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(Modifier.size(64.dp).clip(CircleShape).background(if (on) GoldBrush else SolidColor(Color.White.copy(alpha = 0.1f))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.ArrowForward, null, Modifier.size(32.dp), tint = if (on) Color(0xFF1B0D05) else Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier = Modifier) =
    Glass(modifier, padding = 20.dp) {
        Column {
            Text(value, style = QType.number.copy(fontSize = 40.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = QType.body.copy(fontSize = 20.sp), maxLines = 1)
        }
    }

@Composable
private fun PlayersScreen(ui: QuizUi, act: QuizAct, wide: Boolean, format: QuizFormat, shared: SharedTransitionScope, anim: AnimatedVisibilityScope, back: () -> Unit) = with(shared) {
    val holders = ui.stats?.holderSingerIDs.orEmpty()
    var picked by remember(format) {
        mutableStateOf(when {
            format == QuizFormat.match && holders.size == 1 && ui.singers.any { it.id == holders[0] } -> (holders + listOfNotNull(ui.mySinger)).distinct().take(2)
            else -> listOfNotNull(ui.mySinger)
        })
    }
    var team by rememberSaveable { mutableStateOf(false) }
    var strictness by remember { mutableStateOf<QuizStrictness?>(null) }
    var timer by rememberSaveable { mutableIntStateOf(0) }
    var finale by rememberSaveable { mutableStateOf(true) }
    var rounds by rememberSaveable { mutableIntStateOf(ui.settings.partyRounds) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SongSummary>()) }
    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        results = runCatching { act.search(query) }.getOrDefault(emptyList()).filter { (it.lyricsKind ?: LyricsKind.plain) >= LyricsKind.word }
    }
    val two = format == QuizFormat.match || format == QuizFormat.duel
    val maxPlayers = when (format) { QuizFormat.match, QuizFormat.duel -> 2; QuizFormat.ensemble -> 8; QuizFormat.parcours, QuizFormat.entrainement -> 1 }
    val canStart = ui.canControl && picked.isNotEmpty() && (!two || picked.size == 2)
    fun start() {
        val singers = picked.mapNotNull { id -> ui.singers.firstOrNull { it.id == id } }
        val pad = ui.myPadID
        val players = if (team && format == QuizFormat.ensemble && singers.size > 1)
            listOf(QuizPlayer(java.util.UUID.randomUUID().toString(), singers.joinToString(" & ") { it.name }, singers[0].emoji, singers[0].colorHex, singers.map { it.id }, pad))
        else singers.map { s -> QuizPlayer(java.util.UUID.randomUUID().toString(), s.name, s.emoji, s.colorHex, listOf(s.id), if (singers.size == 1 || s.id == ui.mySinger) pad else null) }
        act.send(ClientMessage.quizStart(QuizSetup(format, players, songID = if (format == QuizFormat.entrainement) song?.id else null, strictness = strictness,
            answerSeconds = timer.takeIf { it > 0 }?.toDouble(), finale = if (format == QuizFormat.match || format == QuizFormat.parcours) finale else null,
            partyRounds = if (format == QuizFormat.ensemble) rounds else null)))
    }
    Panes(wide, main = {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundControl(Icons.AutoMirrored.Rounded.ArrowBack, null, onClick = back)
                Spacer(Modifier.width(24.dp))
                FormatIcon(format, 96.dp, Modifier.sharedElement(rememberSharedContentState("icon-$format"), anim))
                Column(Modifier.padding(start = 24.dp)) {
                    Text(format.title, Modifier.sharedBounds(rememberSharedContentState("title-$format"), anim), style = QType.headline, maxLines = 1)
                    Text(format.rule, style = QType.body)
                }
            }
            Spacer(Modifier.height(40.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(when (format) { QuizFormat.match -> "Le tenant du titre, puis le challenger"; QuizFormat.duel -> "Les deux duellistes"; QuizFormat.ensemble -> "Jusqu'à huit joueurs"; else -> "Le joueur" })
                    Text("Qui joue ?", style = QType.title)
                }
                Text("${picked.size} / $maxPlayers", style = QType.number.copy(color = if (canStart) QuizLook.right else Color.White.copy(alpha = 0.6f)))
            }
            if (format == QuizFormat.match) ui.stats?.holderName?.let { h ->
                Text("$h défend le titre · ${ui.stats.holderWins ?: 0} victoire${if ((ui.stats.holderWins ?: 0) > 1) "s" else ""} · cagnotte ${points(ui.stats.holderCagnotte ?: 0)} pts", style = QType.body)
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp, start = 6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    ui.singers.filter { it.isGuest != true || it.id == ui.mySinger }.forEach { s ->
                        val order = picked.indexOf(s.id)
                        val role = when {
                            order < 0 -> null
                            format == QuizFormat.match -> if (order == 0) "Tenant" else "Challenger"
                            format == QuizFormat.duel -> "Joueur ${order + 1}"
                            else -> "Joue"
                        }
                        PlayerToken(s, role, format == QuizFormat.match && s.id in holders) {
                            picked = if (order >= 0) picked - s.id else (picked + s.id).takeLast(maxPlayers)
                        }
                    }
                    AddToken(act.pickSinger)
                }
                if (format == QuizFormat.ensemble && picked.size > 1) {
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StageSwitch(team) { team = it }
                        Text("  Une seule équipe sur cette tablette", style = QType.body.copy(color = Color.White))
                    }
                }
                if (format == QuizFormat.entrainement) {
                    Spacer(Modifier.height(28.dp))
                    Eyebrow("La chanson (vide = au hasard)")
                    Spacer(Modifier.height(12.dp))
                    Glass(Modifier.fillMaxWidth(), padding = 0.dp, corner = 40.dp) {
                        Row(Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(32.dp), tint = QuizLook.gold)
                            Spacer(Modifier.width(16.dp))
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Text(song?.let { "${it.title} · ${it.artist}" } ?: "Chercher un titre ou un artiste", style = QType.subtitle.copy(color = Color.White.copy(alpha = if (song != null) 1f else 0.45f)))
                                BasicTextField(query, { query = it }, Modifier.fillMaxWidth(), textStyle = QType.subtitle, singleLine = true, cursorBrush = SolidColor(QuizLook.gold))
                            }
                        }
                    }
                    results.take(5).forEach { s ->
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.07f)).clickable { song = s; query = "" }.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, null, Modifier.size(28.dp), tint = QuizLook.gold)
                            Text("  ${s.title}", style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Black), maxLines = 1)
                            Text("  ${s.artist}", style = QType.body, maxLines = 1)
                        }
                    }
                }
            }
        }
    }, side = {
        Glass(Modifier.fillMaxSize(), padding = 28.dp) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Eyebrow("La partie")
                    Text("Juge", style = QType.subtitle)
                    Segments(listOf<Pair<QuizStrictness?, String>>(null to "Auto", QuizStrictness.strict to "Strict", QuizStrictness.fair to "Juste", QuizStrictness.lenient to "Souple"), strictness) { strictness = it }
                    Text("Temps pour répondre", style = QType.subtitle)
                    Segments(listOf(0 to "∞", 15 to "15 s", 30 to "30 s", 60 to "60 s"), timer) { timer = it }
                    if (format == QuizFormat.match || format == QuizFormat.parcours) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (format == QuizFormat.match) "Finale pour le gagnant" else "Quitte ou double", Modifier.weight(1f), style = QType.subtitle)
                        StageSwitch(finale) { finale = it }
                    }
                    if (format == QuizFormat.ensemble) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Manches", Modifier.weight(1f), style = QType.subtitle)
                        RoundControl(Icons.Rounded.Remove, null) { rounds = (rounds - 1).coerceAtLeast(3) }
                        Text("$rounds", Modifier.width(64.dp), style = QType.number.copy(fontSize = 36.sp), textAlign = TextAlign.Center)
                        RoundControl(Icons.Rounded.Add, null) { rounds = (rounds + 1).coerceAtMost(20) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(30.dp), tint = QuizLook.gold)
                        Text("  Voix d'origine ${(ui.settings.originalVoice * 100).roundToInt()} %", style = QType.body.copy(color = Color.White))
                    }
                    Text(when (format) {
                        QuizFormat.entrainement -> "Jokers illimités"
                        QuizFormat.match -> "Réécoute dans les thèmes, joker Initiales en finale"
                        else -> "Jokers : ${ui.settings.jokers.deuxMots} Deux mots, ${ui.settings.jokers.initiales} Initiales, ${ui.settings.jokers.reecoute} Réécoute"
                    }, style = QType.body.copy(fontSize = 20.sp))
                }
                Spacer(Modifier.height(16.dp))
                if (!canStart) Text(when {
                    !ui.canControl -> "Seul un hôte peut lancer la partie."
                    format == QuizFormat.match -> "Choisissez le tenant et un challenger."
                    two -> "Choisissez deux joueurs."
                    else -> "Choisissez un joueur."
                }, style = QType.body.copy(color = QuizLook.gold, fontWeight = FontWeight.Bold, fontSize = 20.sp), modifier = Modifier.padding(bottom = 12.dp))
                GoldPill("Commencer", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), height = 104.dp, enabled = canStart) { start() }
            }
        }
    })
}

@Composable
private fun PlayerToken(s: Singer, role: String?, holder: Boolean, toggle: () -> Unit) {
    val on = role != null
    val c = hexColor(s.colorHex)
    val scale by animateFloatAsState(if (on) 1.06f else 1f, spring(0.5f, 400f), label = "tok")
    Column(Modifier.width(176.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(RoundedCornerShape(36.dp))
        .background(if (on) Brush.verticalGradient(listOf(c.copy(alpha = 0.38f), c.copy(alpha = 0.08f))) else SolidColor(Color.White.copy(alpha = 0.05f)))
        .border(if (on) 3.dp else 1.5.dp, if (on) c else Color.White.copy(alpha = 0.12f), RoundedCornerShape(36.dp))
        .clickable(onClick = toggle).padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Avatar(s.name, s.emoji, c, 112.dp, Modifier.alpha(if (on) 1f else 0.75f))
            if (holder) Box(Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp).size(44.dp).clip(CircleShape).background(GoldBrush), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.EmojiEvents, "Tenant du titre", Modifier.size(26.dp), tint = Color(0xFF1B0D05))
            }
            if (on) Box(Modifier.align(Alignment.BottomEnd).size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, Modifier.size(28.dp), tint = Color(0xFF1B0D05))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(s.name, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
        Text(role ?: "Toucher", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (on) c else Color.White.copy(alpha = 0.45f))
    }
}

@Composable
private fun AddToken(onClick: () -> Unit) =
    Column(Modifier.width(176.dp).clip(RoundedCornerShape(36.dp)).border(2.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(36.dp)).clickable(onClick = onClick).padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(112.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(48.dp), tint = Color.White.copy(alpha = 0.7f)) }
        Spacer(Modifier.height(14.dp))
        Text("Ajouter", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = 0.8f))
        Text("un joueur", fontSize = 20.sp, color = Color.White.copy(alpha = 0.45f))
    }

// MARK: Game, main stage

private fun QuizPhase.screen() = when (this) {
    QuizPhase.intro -> "intro"
    QuizPhase.board -> "board"
    QuizPhase.songChoice -> "songs"
    QuizPhase.roundIntro, QuizPhase.duelNext -> "card"
    QuizPhase.songReveal -> "song"
    QuizPhase.playing, QuizPhase.approach, QuizPhase.playOut -> "lyrics"
    QuizPhase.stopped, QuizPhase.answering, QuizPhase.locked, QuizPhase.suspense, QuizPhase.reveal, QuizPhase.outcome -> "answer"
    QuizPhase.finaleOffer -> "finale"
    else -> "card"
}

/** Whether this tablet decides for the player on stage (their own tablet, or the host's when nobody claimed them). */
private fun QuizUi.decides(q: QuizState) = me != null || q.currentPlayerIDs.any { it in myPlayers } || (isHost && q.currentPlayerIDs.none { q.player(it)?.padID != null })

@Composable
private fun GameMain(ui: QuizUi, act: QuizAct, q: QuizState) {
    AnimatedContent(q.phase.screen(), Modifier.fillMaxSize(), transitionSpec = {
        (fadeIn(tween(420)) + slideInVertically(spring(0.85f, 240f)) { it / 10 } + scaleIn(spring(0.85f, 240f), 0.97f)) togetherWith
            (fadeOut(tween(220)) + slideOutVertically(tween(260)) { -it / 14 })
    }, label = "step") { s ->
        Box(Modifier.fillMaxSize()) {
            when (s) {
                "intro" -> IntroCard(ui, q)
                "board" -> ThemeBoard(ui, act, q)
                "songs" -> SongChoice(ui, act, q)
                "card" -> RoundCard(q)
                "song" -> SongReveal(ui, act, q)
                "lyrics" -> LyricsStage(ui, act, q)
                "answer" -> if (q.format == QuizFormat.ensemble && ui.me == null) EnsembleBoard(q) else AnswerStage(ui, act, q, ui.me)
                "finale" -> FinaleOffer(ui, act, q)
            }
        }
    }
}

/** A headline block: eyebrow, the big line, one short hint. */
@Composable
private fun Header(eyebrow: String, title: String, hint: String? = null, color: Color = Color.White, big: Boolean = true) {
    Column {
        Eyebrow(eyebrow)
        Spacer(Modifier.height(6.dp))
        Text(title, style = (if (big) QType.headline else QType.title).copy(color = color), maxLines = 2, overflow = TextOverflow.Ellipsis)
        hint?.let { Spacer(Modifier.height(8.dp)); Text(it, style = QType.body, maxLines = 2) }
    }
}

/** A player in the spotlight: their avatar in a ring of their colour, glowing. */
@Composable
private fun Spotlight(p: QuizPlayer?, size: Dp) {
    val c = p?.let { hexColor(it.colorHex) } ?: QuizLook.gold
    val pulse by rememberInfiniteTransition(label = "spot").animateFloat(0.9f, 1.1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    Box(Modifier.size(size * 1.6f), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = pulse; scaleY = pulse }.background(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), c.copy(alpha = 0.12f), Color.Transparent))))
        if (p != null) Avatar(p.name, p.emoji, c, size, ring = true) else Icon(Icons.Rounded.Groups, null, Modifier.size(size * 0.7f), tint = c)
    }
}

@Composable
private fun IntroCard(ui: QuizUi, q: QuizState) {
    val p = q.player(ui.me ?: q.currentPlayerIDs.firstOrNull())
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Spotlight(if (q.format == QuizFormat.ensemble) null else p, 200.dp)
        Spacer(Modifier.width(40.dp))
        Column(Modifier.weight(1f)) {
            Eyebrow("C'est parti")
            Text(q.format.title, style = glowStyle(QType.display))
            Spacer(Modifier.height(12.dp))
            Text(if (ui.me != null) "À vous, ${p?.name.orEmpty()} !" else q.players.joinToString(if (q.players.size == 2) " contre " else ", ") { it.name }, style = QType.title)
            Spacer(Modifier.height(10.dp))
            Text(q.format.subtitle, style = QType.body)
        }
    }
}

@Composable
private fun RoundCard(q: QuizState) {
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val c = p?.let { hexColor(it.colorHex) } ?: Color.White
    val (eyebrow, title, hint) = when {
        q.phase == QuizPhase.duelNext -> Triple("Le Duel · manche suivante", "À ${p?.name.orEmpty()} de chanter", q.duelWords?.let { "$it mots à trouver" })
        q.stage == QuizMatchStage.finale -> Triple("La finale", "${p?.name.orEmpty()} joue la finale", "Cinq paliers dans la même chanson, jusqu'à 20 000 points.")
        q.stage == QuizMatchStage.common -> Triple("La chanson commune", "${p?.name.orEmpty()} chante", "Chaque mot juste à la suite rapporte 1 point. Au premier faux, le tour s'arrête.")
        else -> Triple(q.phase.title, p?.let { "À ${it.name}" } ?: q.format.title, null)
    }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Spotlight(p, 220.dp)
        Spacer(Modifier.width(40.dp))
        Column(Modifier.weight(1f)) {
            Eyebrow(eyebrow)
            Spacer(Modifier.height(8.dp))
            Text(title, style = QType.display.copy(color = c, fontSize = 76.sp, lineHeight = 82.sp))
            hint?.let { Spacer(Modifier.height(14.dp)); Text(it, style = QType.subtitle.copy(fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.8f))) }
            q.isolatedIDs?.mapNotNull { q.player(it)?.name }?.takeIf { it.isNotEmpty() && q.stage == QuizMatchStage.common }?.let {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Headphones, null, Modifier.size(32.dp), tint = QuizLook.gold)
                    Text("  ${it.joinToString(", ")} est dans la cabine", style = QType.body.copy(color = QuizLook.gold, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun ThemeBoard(ui: QuizUi, act: QuizAct, q: QuizState) {
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val c = p?.let { hexColor(it.colorHex) } ?: QuizLook.gold
    val mine = ui.decides(q)
    Column(Modifier.fillMaxSize()) {
        Header(if (q.format == QuizFormat.parcours) "Niveau ${q.levelIndex + 1} sur ${q.levels.size} · ${q.currentLevel ?: ""} points" else "Choix du thème",
            if (mine) "${p?.name ?: "À vous"}, choisissez" else "${p?.name.orEmpty()} choisit…",
            if (q.isMatch) "Plus il y a de points, plus il manque de mots. Tout juste ou rien." else null)
        Spacer(Modifier.height(28.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            q.themes.forEachIndexed { i, t ->
                val chosen = q.chosenThemeID == t.id
                val appear = remember(t.id) { Animatable(0f) }
                LaunchedEffect(t.id) { delay(i * 90L); appear.animateTo(1f, spring(0.62f, 200f)) }
                val dim = q.chosenThemeID != null && !chosen
                val lift by animateFloatAsState(if (chosen) 1.05f else 1f, spring(0.5f, 300f), label = "lift")
                val hue = warm[i % warm.size]
                val shape = RoundedCornerShape(36.dp)
                Column(Modifier.weight(1f).fillMaxHeight()
                    .graphicsLayer { alpha = appear.value * (if (dim) 0.35f else 1f); translationY = (1 - appear.value) * 140f; rotationX = (1 - appear.value) * 30f; scaleX = lift; scaleY = lift; cameraDistance = 20f * density }
                    .then(if (chosen) Modifier.shadow(36.dp, shape, spotColor = c) else Modifier)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(lerp(Color(0xFF1C0C20), hue, 0.5f), Color(0xFF1C0C20))))
                    .then(if (dim) Modifier.background(c.copy(alpha = 0.18f)) else Modifier)
                    .border(if (chosen) 5.dp else 1.5.dp, if (chosen) c else Color.White.copy(alpha = 0.18f), shape)
                    .clickable(enabled = mine && q.chosenThemeID == null) { act.send(ClientMessage.quizChooseTheme(t.id)) }
                    .padding(horizontal = 16.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                    val pts = t.points ?: q.currentLevel.takeIf { !q.practice }
                    if (pts != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$pts", style = glowStyle(TextStyle(fontSize = if (q.themes.size > 3) 76.sp else 110.sp, lineHeight = if (q.themes.size > 3) 78.sp else 112.sp, fontWeight = FontWeight.Black), hue))
                        Text("points", style = QType.label.copy(color = Color.White.copy(alpha = 0.7f)))
                    } else Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(96.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Icon(themeIcon(t.symbol), null, Modifier.size(52.dp), tint = Color.White)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { val tileW = maxWidth; Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val longest = t.name.split(" ").maxOf { it.length }.coerceAtLeast(4)
                        val fit = (tileW.value / (longest * 0.6f)).coerceIn(20f, if (q.themes.size > 3) 28f else 38f)
                        Text(t.name, style = QType.subtitle.copy(fontSize = fit.sp, lineHeight = (fit * 1.15f).sp, fontWeight = FontWeight.Black),
                            textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val words = t.points?.let { matchThemeWords[it] }
                        Spacer(Modifier.height(10.dp))
                        Text(when {
                            words != null -> if (words.first == words.last) "${words.first} mots" else "${words.first}–${words.last} mots"
                            t.count > 0 -> "${t.count} chansons"
                            else -> " "
                        }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = 14.dp, vertical = 6.dp))
                    } }
                }
            }
        }
    }
}

/** A song's cover: its artwork, or its colours with a disc when it has none. */
@Composable
private fun Cover(song: QuizSong, act: QuizAct, modifier: Modifier, index: Int = 0) {
    val colors = song.palette?.map { hexColor(it) }?.takeIf { it.size >= 2 } ?: listOf(warm[(index * 2) % warm.size], Color(0xFF3A1440))
    Box(modifier.background(Brush.linearGradient(colors)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Album, null, Modifier.fillMaxSize(0.45f), tint = Color.White.copy(alpha = 0.25f))
        val url = song.takeIf { it.hasArtwork }?.let { act.artwork(it.id) }
        if (url != null) coil3.compose.AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun SongChoice(ui: QuizUi, act: QuizAct, q: QuizState) {
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val theme = q.themes.firstOrNull { it.id == q.chosenThemeID }
    val mine = ui.decides(q)
    Column(Modifier.fillMaxSize()) {
        Header(theme?.let { listOfNotNull(it.name, it.points?.let { p -> "$p points" }).joinToString(" · ") } ?: if (q.stage == QuizMatchStage.finale) "La finale" else "Choix de la chanson",
            if (mine) "Laquelle chantez-vous ?" else "${p?.name.orEmpty()} choisit sa chanson…", "L'autre ne sera pas jouée.")
        Spacer(Modifier.height(28.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            q.songChoices.orEmpty().forEachIndexed { i, song ->
                val appear = remember(song.id) { Animatable(0f) }
                LaunchedEffect(song.id) { delay(i * 140L); appear.animateTo(1f, spring(0.65f, 180f)) }
                val shape = RoundedCornerShape(40.dp)
                Box(Modifier.weight(1f).fillMaxHeight()
                    .graphicsLayer { alpha = appear.value; rotationY = (1 - appear.value) * (if (i == 0) 40f else -40f); cameraDistance = 18f * density }
                    .clip(shape).clickable(enabled = mine) { act.send(ClientMessage.quizChooseSong(song.id)) }) {
                    Cover(song, act, Modifier.fillMaxSize(), i)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
                    Column(Modifier.align(Alignment.BottomStart).padding(32.dp)) {
                        Text(song.title, style = QType.headline.copy(fontSize = 48.sp, lineHeight = 52.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(song.artist, song.year?.toString()).joinToString(" · "), style = QType.subtitle.copy(color = Color.White.copy(alpha = 0.85f)), maxLines = 1)
                        if (mine) { Spacer(Modifier.height(18.dp)); GhostPill("Je chante celle-ci", Icons.Rounded.Mic, height = 64.dp) { act.send(ClientMessage.quizChooseSong(song.id)) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongReveal(ui: QuizUi, act: QuizAct, q: QuizState) {
    val s = q.song ?: return
    val t = frameAge(q.phaseStartedAt)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Cover(s, act, Modifier.fillMaxWidth(0.42f).aspectRatio(1f).flipIn(t, 0.05).clip(RoundedCornerShape(40.dp)))
            Spacer(Modifier.width(48.dp))
            Column(Modifier.weight(1f).flipIn(t, 0.35)) {
                Eyebrow("La chanson")
                Spacer(Modifier.height(8.dp))
                Text(s.title, style = QType.display.copy(fontSize = 64.sp, lineHeight = 68.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Text(listOfNotNull(s.artist, s.year?.toString()).joinToString(" · "), style = QType.title.copy(color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(20.dp))
                LevelBadge(q)
            }
        }
        Spacer(Modifier.height(24.dp))
        VoiceBar(ui, act, q)
    }
}

@Composable
private fun LevelBadge(q: QuizState) {
    val text = when {
        q.stage == QuizMatchStage.finale -> if (q.doubleStep) "Quitte ou double" else "Palier ${minOf((q.finaleStep ?: 0) + 1, 5)} · ${points(q.finaleStake ?: 0)} pts"
        q.stage == QuizMatchStage.common -> "Chanson commune · ligne ${(q.segment ?: 0) + 1}"
        q.format == QuizFormat.parcours && q.inFinale -> "Quitte ou double"
        q.format == QuizFormat.duel -> "${q.duelWords ?: q.blank?.wordCount ?: 0} mots"
        !q.practice && q.currentLevel != null -> "${q.currentLevel} points"
        else -> return
    }
    Row(Modifier.height(52.dp).clip(RoundedCornerShape(50)).background(GoldBrush).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, null, Modifier.size(26.dp), tint = Color(0xFF1B0D05))
        Text("  $text", color = Color(0xFF1B0D05), fontWeight = FontWeight.Black, fontSize = 22.sp)
    }
}

/** The song playing: lyrics scroll like Apple Music; the voice bar sits at the bottom; the slots rise for the blank. */
@Composable
private fun LyricsStage(ui: QuizUi, act: QuizAct, q: QuizState) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { now = System.currentTimeMillis() } }
    val t = q.clock?.positionSeconds(now) ?: 0.0
    val lines = q.lines.orEmpty()
    val approach = q.phase == QuizPhase.approach
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            q.song?.let { s ->
                Cover(s, act, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)))
                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                    Text(s.title, style = QType.subtitle.copy(fontWeight = FontWeight.Black), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.artist, style = QType.body, maxLines = 1)
                }
            }
            LevelBadge(q)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (lines.isNotEmpty()) LyricsScroll(lines, t, Modifier.fillMaxSize(), style = LyricStyle.copy(fontSize = 50.sp, lineHeight = 60.sp, fontWeight = FontWeight.Black),
                anchor = if (approach) 0.32f else 0.42f, before = 2, after = if (approach) 0 else 4)
            else Text("♪", Modifier.align(Alignment.Center), style = QType.display)
        }
        AnimatedContent(approach && q.blank != null, transitionSpec = { (fadeIn() + slideInVertically { it }) togetherWith (fadeOut() + slideOutVertically { it }) }, label = "bottom") { a ->
            if (a) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val pulse by rememberInfiniteTransition(label = "p").animateFloat(0.85f, 1.1f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "a")
                Text(if (ui.me != null) "À vous !" else "Ça arrive…", Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }, style = glowStyle(QType.headline))
                Spacer(Modifier.height(16.dp))
                q.blank?.let { SlotGrid(q, it, null, editable = false, height = 96.dp) {} }
            } else VoiceBar(ui, act, q)
        }
    }
}

/** "Voix d'origine": how loud the original singers are until just before the blank; replay for the host. */
@Composable
private fun VoiceBar(ui: QuizUi, act: QuizAct, q: QuizState) {
    val server = (q.voiceVolume ?: ui.settings.originalVoice).toFloat()
    var local by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(q.voiceVolume) { local = null }
    val v = local ?: server
    fun send(x: Float) { local = x; act.send(ClientMessage.quizVoice((x * 20).roundToInt() / 20.0)) }
    Glass(Modifier.fillMaxWidth(), padding = 0.dp, corner = 48.dp) {
        Row(Modifier.fillMaxWidth().height(104.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundControl(if (v < 0.02f) Icons.Rounded.VoiceOverOff else Icons.Rounded.RecordVoiceOver, null, active = v < 0.02f, color = QuizLook.gold) { send(if (v < 0.02f) 0.6f else 0f) }
            Column(Modifier.padding(start = 18.dp)) {
                Text("Voix", style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Black), maxLines = 1)
                Text("d'origine", style = QType.body.copy(fontSize = 20.sp, color = Color.White.copy(alpha = 0.6f)), maxLines = 1)
            }
            StageSlider(v, Modifier.weight(1f).padding(horizontal = 12.dp), { local = it }) { local?.let(::send) }
            Text("${(v * 100).roundToInt()} %", Modifier.width(110.dp), style = QType.number.copy(fontSize = 36.sp, color = QuizLook.gold), textAlign = TextAlign.End)
            if (ui.isHost) { Spacer(Modifier.width(18.dp)); RoundControl(Icons.Rounded.Replay, null) { act.send(ClientMessage.quizControl(QuizCommand.replay)) } }
        }
    }
}

/** The glass tiles of the missing words, as wide as the stage allows, six to a row. */
@Composable
private fun SlotGrid(q: QuizState, blank: QuizBlank, playerID: String?, editable: Boolean, height: Dp = 116.dp, editing: Int? = null, own: List<String>? = null, edit: (Int) -> Unit) {
    val words = own ?: playerID?.let { q.guesses[it]?.words }.orEmpty()
    val verdicts = playerID?.let { q.verdicts?.get(it) }
    val locked = playerID?.let { q.guesses[it]?.locked } == true
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = minOf(blank.wordCount, 6).coerceAtLeast(1)
        val gap = 16.dp
        val w = min((maxWidth - gap * (perRow - 1)) / perRow, 280.dp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(18.dp), maxItemsInEachRow = perRow) {
            repeat(blank.wordCount) { i ->
                val hint = blank.hints.firstOrNull { it.index == i }
                val word = if (hint?.kind == "word") hint.text else words.getOrNull(i).orEmpty()
                val flipped = slotFlipped(q, playerID, i)
                val right = verdicts?.getOrNull(i) == true
                val flip by animateFloatAsState(if (flipped) 180f else 0f, spring(0.6f, 120f), label = "flip")
                val back = flip > 90f
                val ok = if (right) QuizLook.right else QuizLook.wrong
                val shape = RoundedCornerShape(28.dp)
                val isEditing = editing == i
                Column(Modifier.width(w), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(height)
                        .graphicsLayer { rotationX = if (back) flip - 180f else flip; cameraDistance = 14f * density }
                        .then(if (back) Modifier.shadow(20.dp, shape, spotColor = ok) else Modifier)
                        .clip(shape)
                        .background(when {
                            back -> Brush.verticalGradient(listOf(ok, lerp(ok, Color.Black, 0.18f)))
                            isEditing -> Brush.verticalGradient(listOf(QuizLook.gold.copy(alpha = 0.35f), QuizLook.gold.copy(alpha = 0.12f)))
                            word.isNotEmpty() -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.08f)))
                            else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.03f)))
                        })
                        .border(if (isEditing) 4.dp else 2.dp, when {
                            back -> ok; isEditing -> QuizLook.gold; locked || hint?.kind == "word" -> QuizLook.gold.copy(alpha = 0.8f); else -> Color.White.copy(alpha = 0.22f)
                        }, shape)
                        .clickable(enabled = editable && hint?.kind != "word") { edit(i) },
                        contentAlignment = Alignment.Center) {
                        val shown = word.ifEmpty { if (hint?.kind == "initial") "${hint.text}…" else "" }
                        val letters = blank.letterCounts.getOrNull(i) ?: 4
                        if (shown.isEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(letters.coerceAtMost(10)) { Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f))) }
                            }
                        } else {
                            val size = (w.value / maxOf(shown.length, 4) * 1.55f).coerceIn(22f, 40f)
                            Text(shown, color = if (back) Color(0xFF10200E) else if (hint?.kind == "word") QuizLook.gold else Color.White,
                                fontSize = size.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
                        }
                        if (editable && !back) Icon(Icons.Rounded.Edit, null, Modifier.align(Alignment.TopEnd).padding(10.dp).size(22.dp), tint = Color.White.copy(alpha = 0.35f))
                    }
                    Spacer(Modifier.height(6.dp))
                    when {
                        flipped && !right -> q.expectedWords?.getOrNull(i)?.let { Text(it, color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = 24.sp, maxLines = 1) }
                        verdicts == null -> Text("${blank.letterCounts.getOrNull(i) ?: ""} lettres".trim(), color = Color.White.copy(alpha = 0.4f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The answer: the line before, the tiles (live transcript, tap to correct), the mic, re-sing, erase and the big hold-to-lock. */
@Composable
private fun AnswerStage(ui: QuizUi, act: QuizAct, q: QuizState, me: String?) {
    val blank = q.blank ?: return
    val shown = me ?: q.currentPlayerIDs.firstOrNull()
    val g = shown?.let { q.guesses[it] }
    val live = me?.let { ui.transcripts[it]?.words }
    val words = if (me != null && q.format == QuizFormat.ensemble && q.verdicts == null) live else if (me != null && g?.words.isNullOrEmpty()) live else g?.words
    val open = me != null && q.phase.isAnswering && g?.locked != true
    var editing by remember { mutableStateOf<Int?>(null) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(open) { if (!open) editing = null }
    fun commit(i: Int, advance: Boolean = true) {
        if (me == null) return
        act.send(ClientMessage.quizEditWord(i, text.trim(), me))
        if (advance && i + 1 < blank.wordCount) { editing = i + 1; text = words?.getOrNull(i + 1).orEmpty() } else editing = null
    }
    val who = q.player(shown)
    val revealing = q.verdicts != null
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Header(when { revealing -> "Révélation"; g?.locked == true -> "Réponse validée"; me != null -> "À vous"; else -> "${who?.name.orEmpty()} répond" },
                        when {
                            revealing -> "Mot à mot…"
                            g?.locked == true -> if (me != null) "On attend la révélation" else "${who?.name.orEmpty()} a validé"
                            me == null -> "${who?.name.orEmpty()} chante la suite"
                            q.recognition?.typingOnly == true -> "Écrivez la suite"
                            else -> "Chantez la suite !"
                        }, color = if (revealing) Color.White else who?.let { hexColor(it.colorHex) } ?: Color.White)
                }
                if (open && q.recognition?.typingOnly != true) MicRing(ui, act, q, me!!)
            }
            Spacer(Modifier.height(20.dp))
            q.lines?.lastOrNull()?.let { line ->
                Text("« ${line.text} »", Modifier.fillMaxWidth(), style = QType.subtitle.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.7f)),
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                SlotGrid(q, blank, shown, editable = open, height = if (blank.wordCount <= 6) 132.dp else 104.dp, editing = editing, own = words) { i ->
                    editing?.let { if (it != i) commit(it, advance = false) }
                    editing = i; text = words?.getOrNull(i).orEmpty()
                }
            }
            if (me != null && !revealing && (q.phase.isAnswering || q.phase == QuizPhase.locked)) {
                AnimatedContent(editing, transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith fadeOut() }, label = "bar") { e ->
                    if (e != null) EditBar(e, blank.wordCount, text, { text = it }, { commit(e) }) { editing = null }
                    else Row(Modifier.fillMaxWidth().height(160.dp), verticalAlignment = Alignment.CenterVertically) {
                        GhostPill("Rechanter", Icons.Rounded.Mic, enabled = open) { act.send(ClientMessage.quizResing(me)) }
                        Spacer(Modifier.width(16.dp))
                        GhostPill("Effacer", Icons.Rounded.Backspace, enabled = open) { act.send(ClientMessage.quizGuess(List(blank.wordCount) { "" }, me)) }
                        Spacer(Modifier.weight(1f))
                        Text(if (g?.locked == true) "Validé" else if (ui.settings.holdToLock) "Maintenez\npour valider" else "Touchez\npour valider", Modifier.padding(end = 24.dp),
                            style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Black), textAlign = TextAlign.End)
                        HoldRing(160.dp, ui.settings.holdToLock, g?.locked == true, onDone = { act.send(ClientMessage.quizLock(me)) }) {
                            Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, Modifier.size(64.dp), tint = if (g?.locked == true) QuizLook.gold else Color(0xFF1B0D05))
                        }
                    }
                }
            }
        }
        // Points for this round, bursting in the corner.
        val pts = shown?.let { q.roundPoints?.get(it) }
        if (revealing && pts != null && pts > 0 && q.revealedCount >= blank.wordCount) {
            val age = frameAge(q.phaseStartedAt)
            val pop = ScoreShow.pop(age, 0.2).toFloat()
            Text("+${points(pts)}", Modifier.align(Alignment.TopEnd).graphicsLayer { scaleX = pop; scaleY = pop; rotationZ = -8f },
                style = glowStyle(TextStyle(fontSize = 96.sp, fontWeight = FontWeight.Black)))
        }
    }
}

/** The mic: a ring that swells with the voice, green while the Mac listens. */
@Composable
private fun MicRing(ui: QuizUi, act: QuizAct, q: QuizState, me: String) {
    var level by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(ui.micOn) { while (true) { level = if (ui.micOn) act.micLevel() else 0f; delay(50) } }
    val smooth by animateFloatAsState(level, tween(90), label = "lvl")
    val listening = q.listening[me] == true
    val c = if (listening) QuizLook.right else QuizLook.gold
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(when { !ui.micOn -> "Micro coupé"; listening -> "J'écoute…"; else -> "Chantez" }, style = QType.subtitle.copy(color = c), modifier = Modifier.padding(end = 18.dp))
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(c.copy(alpha = 0.18f + 0.3f * smooth), radius = size.minDimension / 2 * (0.75f + 0.25f * smooth))
                drawArc(c, -90f, 360f * smooth.coerceIn(0f, 1f), false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                    topLeft = Offset(6.dp.toPx(), 6.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()))
            }
            Box(Modifier.size(72.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                Icon(if (ui.micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, Modifier.size(40.dp), tint = Color(0xFF10200E))
            }
        }
    }
}

/** Correcting one word: a big field across the bottom. */
@Composable
private fun EditBar(i: Int, count: Int, text: String, change: (String) -> Unit, ok: () -> Unit, close: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(i) { focus.requestFocus() }
    Glass(Modifier.fillMaxWidth().height(160.dp), tint = QuizLook.gold, strength = 1.4f, corner = 48.dp, padding = 0.dp) {
        Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                Eyebrow("Mot ${i + 1} sur $count")
                Text("Corrigez-le", style = QType.body.copy(color = Color.White))
            }
            Spacer(Modifier.width(28.dp))
            BasicTextField(text, change, Modifier.weight(1f).focusRequester(focus).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.3f)).padding(horizontal = 32.dp, vertical = 18.dp),
                textStyle = QType.headline.copy(fontSize = 48.sp, textAlign = TextAlign.Center), singleLine = true, cursorBrush = SolidColor(QuizLook.gold),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { ok() }))
            Spacer(Modifier.width(20.dp))
            GoldPill("OK", Icons.Rounded.Check, height = 96.dp, onClick = ok)
            Spacer(Modifier.width(14.dp))
            RoundControl(Icons.Rounded.Close, null, size = 72.dp, onClick = close)
        }
    }
}

/** Tous ensemble, seen from a tablet that does not answer: everyone's row, then the reveal. */
@Composable
private fun EnsembleBoard(q: QuizState) {
    val revealing = q.verdicts != null
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header(if (revealing) "Révélation" else "Tout le monde répond", if (revealing) "Mot à mot…" else "Réponses secrètes")
        q.expectedWords?.let { e ->
            Text(e.mapIndexed { i, w -> if (i < q.revealedCount) w else "•••" }.joinToString("  "), style = glowStyle(QType.title))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            q.players.forEach { p ->
                val c = hexColor(p.colorHex)
                val g = q.guesses[p.id]
                Glass(Modifier.fillMaxWidth(), tint = c, strength = 1.3f, padding = 0.dp) {
                    Row(Modifier.fillMaxWidth().height(if (q.players.size > 4) 88.dp else 112.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.name, p.emoji, c, 72.dp)
                        Text(p.name, Modifier.width(200.dp).padding(start = 18.dp), style = QType.subtitle.copy(fontWeight = FontWeight.Black), maxLines = 1)
                        if (revealing) {
                            val v = q.verdicts?.get(p.id).orEmpty()
                            Text(buildAnnotatedString {
                                g?.words.orEmpty().forEachIndexed { i, w ->
                                    withStyle(SpanStyle(color = if (i >= q.revealedCount) Color.White else if (v.getOrNull(i) == true) QuizLook.right else QuizLook.wrong)) { append(w.ifEmpty { "—" }) }
                                    append("  ")
                                }
                            }, Modifier.weight(1f), fontWeight = FontWeight.Black, fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Spacer(Modifier.weight(1f))
                            Text(if (g?.locked == true) "Validé" else "Réfléchit…", style = QType.body.copy(color = if (g?.locked == true) QuizLook.gold else Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Black))
                            Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.MoreHoriz, null, Modifier.padding(start = 12.dp).size(36.dp), tint = if (g?.locked == true) QuizLook.gold else Color.White.copy(alpha = 0.6f))
                        }
                        q.roundPoints?.get(p.id)?.takeIf { it != 0 && revealing }?.let { Text(if (it > 0) "+$it" else "$it", style = QType.number.copy(fontSize = 36.sp, color = QuizLook.gold)) }
                    }
                }
            }
        }
    }
}

/** Finale: stop with what is safe, or go on. Two huge halves; the ladder glows on the right. */
@Composable
private fun FinaleOffer(ui: QuizUi, act: QuizAct, q: QuizState) {
    val parcours = q.format == QuizFormat.parcours
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val score = q.scores[p?.id] ?: 0
    val secured = if (parcours) score else q.finaleSecured ?: 0
    val stake = q.finaleStake ?: 0
    val double = parcours || q.doubleStep
    val mine = ui.decides(q)
    Column(Modifier.fillMaxSize()) {
        Header(if (parcours) "Le Parcours" else "La finale", if (!mine) "${p?.name.orEmpty()} décide…" else if (double) "Quitte ou double ?" else "Je m'arrête ou je continue ?",
            when {
                parcours -> "$score points en jeu : juste, ils doublent ; une erreur, ils sont divisés par deux."
                double -> "Un dernier blanc : juste, la cagnotte double. Une erreur : la finale ne rapporte rien."
                else -> "Une erreur au palier suivant : vous gardez ${points(secured)} pts."
            })
        Spacer(Modifier.height(32.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            FinaleButton(Modifier.weight(1f), "Je m'arrête", "Je garde ${points(secured)} pts", Icons.Rounded.PanTool,
                Brush.verticalGradient(listOf(Color(0xFF3F8F4A), Color(0xFF173A1E))), QuizLook.right, mine) { act.send(ClientMessage.quizFinale(false)) }
            FinaleButton(Modifier.weight(1f), if (double) "Quitte ou double" else "Je continue",
                when { parcours -> "${points(score * 2)} ou ${points(score / 2)}"; double -> "${points(stake)} ou 0"; else -> "Palier à ${points(stake)} pts" },
                Icons.Rounded.LocalFireDepartment, Brush.verticalGradient(listOf(Color(0xFFFFB13D), Color(0xFFD8461C))), QuizLook.gold, mine, hot = true) { act.send(ClientMessage.quizFinale(true)) }
        }
        val initials = q.jokersLeft[p?.id]?.initiales ?: 0
        if (!parcours && initials > 0) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                JokerToken(QuizJokerKind.initiales, initials, enabled = false, size = 64.dp) {}
                Text("  Joker Initiales : la première lettre de chaque mot, une fois dans la finale", style = QType.body.copy(color = Color.White))
            }
        }
    }
}

@Composable
private fun FinaleButton(modifier: Modifier, title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, fill: Brush, glow: Color, enabled: Boolean, hot: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(44.dp)
    val pulse by rememberInfiniteTransition(label = "fb").animateFloat(1f, if (hot) 1.025f else 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "p")
    Column(modifier.fillMaxHeight().graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = if (enabled) 1f else 0.6f }
        .clip(shape).background(fill).border(3.dp, Color.White.copy(alpha = 0.3f), shape)
        .clickable(enabled = enabled, onClick = onClick).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, Modifier.size(96.dp), tint = Color.White)
        Spacer(Modifier.height(20.dp))
        Text(title, style = QType.headline.copy(fontSize = 52.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(sub, style = QType.subtitle.copy(color = Color.White.copy(alpha = 0.9f)), textAlign = TextAlign.Center)
    }
}

// MARK: Rail

private fun voiceInRail(q: QuizState) = q.phase in listOf(QuizPhase.intro, QuizPhase.board, QuizPhase.songChoice, QuizPhase.roundIntro, QuizPhase.duelNext)

@Composable
private fun Rail(ui: QuizUi, act: QuizAct, q: QuizState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ScoreBoard(ui, q)
        if (q.stage == QuizMatchStage.finale || (q.format == QuizFormat.parcours && q.inFinale)) FinaleLadder(q)
        else if (q.format == QuizFormat.parcours && !q.practice) LevelsLadder(q)
        if (voiceInRail(q)) VoiceCard(ui, act, q)
        ui.me?.let { Jokers(act, q, it) }
        val free = q.players.filter { it.padID == null }
        if (ui.me == null && ui.myPlayers.isEmpty() && free.isNotEmpty()) Glass(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Vous jouez ?", style = QType.subtitle.copy(fontWeight = FontWeight.Black))
                free.forEach { p ->
                    val c = hexColor(p.colorHex)
                    Row(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(50)).background(c).clickable { act.send(ClientMessage.quizClaim(p.id)) }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.name, p.emoji, c, 56.dp)
                        Text("  C'est moi : ${p.name}", color = Color(0xFF1B0D05), fontWeight = FontWeight.Black, fontSize = 22.sp, maxLines = 1)
                    }
                }
            }
        }
        if (ui.isHost) HostTools(act, q)
    }
}

@Composable
private fun ScoreBoard(ui: QuizUi, q: QuizState) {
    Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Les scores", modifier = Modifier.weight(1f))
                if (q.format == QuizFormat.ensemble) Text("Manche ${q.round + 1}", style = QType.body.copy(fontSize = 20.sp))
            }
            val list = if (q.isMatch) q.matchPlayers else q.players
            val best = list.maxOfOrNull { q.scores[it.id] ?: 0 } ?: 0
            list.forEach { p ->
                val c = hexColor(p.colorHex)
                val active = p.id in q.currentPlayerIDs && q.format != QuizFormat.ensemble
                val score by animateIntAsState(q.scores[p.id] ?: 0, tween(900), label = "score")
                val shape = RoundedCornerShape(28.dp)
                Row(Modifier.fillMaxWidth().height(if (list.size > 4) 72.dp else 92.dp).clip(shape)
                    .background(Brush.horizontalGradient(listOf(c.copy(alpha = if (active) 0.55f else 0.16f), c.copy(alpha = if (active) 0.12f else 0.04f))))
                    .border(if (active || p.id == ui.me) 3.dp else 0.dp, if (active || p.id == ui.me) c else Color.Transparent, shape).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Avatar(p.name, p.emoji, c, if (list.size > 4) 52.dp else 64.dp)
                        if ((q.isMatch && p.id == q.holderID) || (q.format == QuizFormat.duel && q.champion?.playerID == p.id))
                            Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(30.dp).clip(CircleShape).background(GoldBrush), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(18.dp), tint = Color(0xFF1B0D05))
                            }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(p.name, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val status = when {
                            q.isIsolated(p.id) -> "dans la cabine"
                            q.guesses[p.id]?.locked == true -> "a validé"
                            active -> "sur scène"
                            else -> null
                        }
                        status?.let { Text(it, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c) }
                    }
                    if (!q.practice) Text(points(score), style = QType.number.copy(fontSize = if (score >= 1000) 34.sp else 44.sp, color = if (score == best && best > 0) QuizLook.gold else Color.White))
                }
            }
            if (q.stage == QuizMatchStage.finale) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cagnotte", Modifier.weight(1f), style = QType.subtitle)
                Text("${points(q.finaleSecured ?: 0)} pts", style = glowStyle(QType.title))
            }
            q.event?.takeIf { System.currentTimeMillis() + Clock.offsetMs - it.at < 5000 }?.let { e ->
                Text(e.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(QuizLook.gold.copy(alpha = 0.18f)).padding(horizontal = 18.dp, vertical = 12.dp),
                    style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Bold))
            }
        }
    }
}

/** The finale's five steps, a glowing vertical ladder. */
@Composable
private fun FinaleLadder(q: QuizState) {
    val values = if (q.format == QuizFormat.parcours) listOf(q.scores[q.currentPlayerIDs.firstOrNull()] ?: 0) else q.finaleValues.orEmpty()
    val step = q.finaleStep ?: 0
    val secured = q.finaleSecured ?: 0
    val glow by rememberInfiniteTransition(label = "lad").animateFloat(0.5f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "g")
    Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column {
            Eyebrow("Les paliers")
            Spacer(Modifier.height(12.dp))
            values.withIndex().reversed().forEach { (i, v) ->
                val done = secured >= v && i < step
                val now = i == step
                Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(56.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(4.dp).fillMaxHeight().background(if (done) QuizLook.right else Color.White.copy(alpha = 0.15f)))
                        Box(Modifier.size(if (now) 44.dp else 32.dp).graphicsLayer { if (now) { scaleX = 0.9f + 0.1f * glow; scaleY = scaleX } }
                            .shadow(if (now) 20.dp else 0.dp, CircleShape, spotColor = QuizLook.gold).clip(CircleShape)
                            .background(when { done -> SolidColor(QuizLook.right); now -> GoldBrush; else -> SolidColor(Color(0xFF2A1630)) })
                            .border(2.dp, if (now) Color.White else Color.White.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
                            if (done) Icon(Icons.Rounded.Check, null, Modifier.size(22.dp), tint = Color(0xFF10200E))
                        }
                    }
                    Text(points(v), Modifier.padding(start = 14.dp), style = if (now) glowStyle(QType.title) else QType.title.copy(color = Color.White.copy(alpha = if (done) 1f else 0.5f), fontSize = 30.sp))
                }
            }
        }
    }
}

@Composable
private fun LevelsLadder(q: QuizState) {
    Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("Les niveaux")
            q.ladder.withIndex().reversed().forEach { (i, r) ->
                val now = i == q.levelIndex && !q.inFinale
                Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(50)).background(if (now) QuizLook.gold.copy(alpha = 0.22f) else Color.Transparent).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.level}", Modifier.width(56.dp), style = QType.subtitle.copy(color = if (now) QuizLook.gold else Color.White, fontWeight = FontWeight.Black))
                    Text(r.theme.orEmpty(), Modifier.weight(1f), style = QType.body.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    when (r.right) {
                        true -> Icon(Icons.Rounded.CheckCircle, null, Modifier.size(30.dp), tint = QuizLook.right)
                        false -> Icon(Icons.Rounded.Cancel, null, Modifier.size(30.dp), tint = QuizLook.wrong)
                        null -> Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(30.dp), tint = Color.White.copy(alpha = 0.3f))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceCard(ui: QuizUi, act: QuizAct, q: QuizState) {
    val server = (q.voiceVolume ?: ui.settings.originalVoice).toFloat()
    var local by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(q.voiceVolume) { local = null }
    val v = local ?: server
    fun send(x: Float) { local = x; act.send(ClientMessage.quizVoice((x * 20).roundToInt() / 20.0)) }
    Glass(Modifier.fillMaxWidth(), tint = QuizLook.gold, strength = 1.2f, padding = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(32.dp), tint = QuizLook.gold)
                Text("  Voix d'origine", Modifier.weight(1f), style = QType.subtitle.copy(fontWeight = FontWeight.Black))
                Text("${(v * 100).roundToInt()} %", style = QType.number.copy(fontSize = 34.sp, color = QuizLook.gold))
            }
            StageSlider(v, Modifier.fillMaxWidth(), { local = it }) { local?.let(::send) }
            Segments(listOf(0f to "Sans", 0.3f to "Douce", 0.6f to "Moy.", 1f to "Forte"), listOf(0f, 0.3f, 0.6f, 1f).minBy { kotlin.math.abs(it - v) }) { send(it) }
        }
    }
}

@Composable
private fun JokerToken(k: QuizJokerKind, n: Int, enabled: Boolean, size: Dp = 96.dp, onClick: () -> Unit) {
    Box(Modifier.size(size).graphicsLayer { alpha = if (n > 0) 1f else 0.35f }.shadow(if (enabled) 18.dp else 0.dp, CircleShape, spotColor = QuizLook.gold).clip(CircleShape)
        .background(if (enabled) GoldBrush else SolidColor(Color.White.copy(alpha = 0.12f))).border(2.dp, QuizLook.gold.copy(alpha = 0.6f), CircleShape)
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(k.icon, k.title, Modifier.size(size * 0.45f), tint = if (enabled) Color(0xFF1B0D05) else QuizLook.gold)
        Box(Modifier.align(Alignment.BottomEnd).size(size * 0.36f).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Text(if (n >= QuizJokerCounts.UNLIMITED) "∞" else "$n", color = Color(0xFF1B0D05), fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
    }
}

@Composable
private fun Jokers(act: QuizAct, q: QuizState, me: String) {
    if (q.blank == null || q.phase in listOf(QuizPhase.board, QuizPhase.intro, QuizPhase.finaleOffer, QuizPhase.songChoice, QuizPhase.roundIntro)) return
    val g = q.guesses[me]
    val open = q.phase.isAnswering && g?.locked != true
    val left = q.jokersLeft[me] ?: QuizJokerCounts.none
    val kinds = QuizJokerKind.entries.filter { k -> !q.isMatch || left[k] > 0 || (q.stage == QuizMatchStage.finale && k == QuizJokerKind.initiales) || (q.stage == QuizMatchStage.themes && k == QuizJokerKind.reecoute) }
    if (kinds.isEmpty()) return
    Glass(Modifier.fillMaxWidth(), padding = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Eyebrow("Jokers")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                kinds.forEach { k ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        JokerToken(k, left[k], left[k] > 0 && open) { act.send(ClientMessage.quizJoker(k, me)) }
                        Spacer(Modifier.height(8.dp))
                        Text(k.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HostTools(act: QuizAct, q: QuizState) {
    Glass(Modifier.fillMaxWidth(), padding = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Eyebrow("Hôte", Color.White.copy(alpha = 0.7f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RoundControl(if (q.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (q.paused) "Reprendre" else "Pause", active = q.paused, color = QuizLook.gold) {
                    act.send(ClientMessage.quizControl(if (q.paused) QuizCommand.resume else QuizCommand.pause))
                }
                RoundControl(Icons.Rounded.SkipNext, "Suivant") { act.send(ClientMessage.quizControl(QuizCommand.next)) }
                RoundControl(Icons.Rounded.FastForward, "Passer") { act.send(ClientMessage.quizControl(QuizCommand.skip)) }
                RoundControl(Icons.Rounded.Stop, "Fin", color = QuizLook.wrong) { act.send(ClientMessage.quizControl(QuizCommand.end)) }
            }
            if (q.phase.isAnswering) GhostPill("Tout valider", Icons.Rounded.Lock, Modifier.fillMaxWidth(), height = 64.dp) { act.send(ClientMessage.quizLock()) }
            if (q.verdicts != null) {
                Text("Arbitre : touchez un mot pour changer son verdict", style = QType.body.copy(fontSize = 20.sp))
                val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
                ids.forEach { id ->
                    Text(q.player(id)?.name.orEmpty(), style = QType.body.copy(color = Color.White, fontWeight = FontWeight.Black))
                    val v = q.verdicts[id].orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.guesses[id]?.words.orEmpty().forEachIndexed { i, w ->
                            val ok = v.getOrNull(i) == true
                            Text(w.ifEmpty { "—" }, Modifier.height(56.dp).clip(RoundedCornerShape(50)).background(if (ok) QuizLook.right else QuizLook.wrong)
                                .clickable { act.send(ClientMessage.quizOverride(id, i, !ok)) }.padding(horizontal = 18.dp, vertical = 12.dp), color = Color.Black, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}

// MARK: Isolation

/** The booth: the waiting player sees and hears nothing of the shared song. */
@Composable
private fun Booth(ui: QuizUi, act: QuizAct, q: QuizState, playerID: String, peek: () -> Unit) {
    LaunchedEffect(q.gameID, playerID) { act.micOff() }
    val t by rememberInfiniteTransition(label = "booth").animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "t")
    val p = q.player(playerID)
    val c = p?.let { hexColor(it.colorHex) } ?: QuizLook.gold
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1E0F24), Color(0xFF07030A)))).clickable(remember { MutableInteractionSource() }, null) {}) {
        Row(Modifier.fillMaxSize().safeDrawingPadding().padding(QSpace.margin), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(420.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    for (k in 0 until 3) {
                        val f = (t + k / 3f) % 1f
                        drawCircle(c.copy(alpha = (1 - f) * 0.35f), radius = size.minDimension / 2 * (0.35f + 0.65f * f), style = Stroke(3.dp.toPx()))
                    }
                }
                Box(Modifier.size(200.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.copy(alpha = 0.45f), c.copy(alpha = 0.08f)))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Headphones, null, Modifier.size(110.dp), tint = Color.White)
                }
            }
            Spacer(Modifier.width(40.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow("${p?.name.orEmpty()} · dans la cabine", c)
                Spacer(Modifier.height(10.dp))
                Text("Ne regardez pas", style = QType.display)
                Spacer(Modifier.height(16.dp))
                Text("Mettez le casque et détournez les yeux : vous chanterez la même chanson juste après. Le son et les paroles sont cachés.",
                    style = QType.subtitle.copy(fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.75f)))
                Spacer(Modifier.height(40.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    q.currentPlayerIDs.mapNotNull { q.player(it) }.filter { it.padID == null || it.padID == ui.myPadID }.firstOrNull()?.let { other ->
                        GoldPill("${other.name} prend la tablette", Icons.Rounded.Mic) { act.send(ClientMessage.quizClaim(other.id)) }
                        Spacer(Modifier.width(28.dp))
                    }
                    HoldRing(120.dp, hold = true, done = false, color = Color.White, millis = 1200, onDone = peek) {
                        Icon(Icons.Rounded.Visibility, null, Modifier.size(44.dp), tint = Color(0xFF1B0D05))
                    }
                    Text("  Maintenir pour revenir", style = QType.body.copy(color = Color.White.copy(alpha = 0.7f)))
                }
            }
        }
    }
}

// MARK: Results

@Composable
private fun Results(ui: QuizUi, act: QuizAct, q: QuizState, wide: Boolean, newGame: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(q.gameID) { delay(250); shown = true }
    val ranked = q.players.sortedByDescending { q.scores[it.id] ?: 0 }
    val lead = ranked.firstOrNull()
    Panes(wide, main = {
        Column(Modifier.fillMaxSize()) {
            Header("Résultats · ${q.format.title}", q.title ?: lead?.let { if (q.practice) "Bien chanté, ${it.name} !" else "${it.name} gagne !" } ?: "Partie terminée",
                color = lead?.let { hexColor(it.colorHex) } ?: Color.White)
            Spacer(Modifier.height(24.dp))
            // The podium: second, first, third.
            val order = listOfNotNull(ranked.getOrNull(1), ranked.getOrNull(0), ranked.getOrNull(2))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
                order.forEach { p ->
                    val place = ranked.indexOf(p)
                    val c = hexColor(p.colorHex)
                    val rise by animateFloatAsState(if (shown) 1f else 0f, spring(0.6f, 90f), label = "rise")
                    val score by animateIntAsState(if (shown) q.scores[p.id] ?: 0 else 0, tween(1800, delayMillis = 300 + place * 200), label = "s")
                    val block = when (place) { 0 -> 300.dp; 1 -> 210.dp; else -> 150.dp }
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (place == 0) Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(72.dp).graphicsLayer { alpha = rise }, tint = QuizLook.gold)
                        Avatar(p.name, p.emoji, c, if (place == 0) 120.dp else 96.dp, ring = place == 0)
                        Spacer(Modifier.height(10.dp))
                        Text(p.name, style = QType.title.copy(fontSize = 30.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!q.practice) Text(points(score), style = if (place == 0) glowStyle(QType.headline) else QType.headline.copy(fontSize = 44.sp))
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(block * rise).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(Brush.verticalGradient(listOf(c.copy(alpha = 0.85f), c.copy(alpha = 0.15f)))), contentAlignment = Alignment.TopCenter) {
                            Text("${place + 1}", Modifier.padding(top = 12.dp), style = QType.display.copy(color = Color.White.copy(alpha = 0.85f), fontSize = 72.sp))
                        }
                    }
                }
            }
        }
    }, side = {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (q.isMatch || q.format == QuizFormat.duel) q.champion?.let { c ->
                    Glass(Modifier.fillMaxWidth(), tint = QuizLook.gold, strength = 1.5f, padding = 22.dp) {
                        Column {
                            Eyebrow("Tenant du titre")
                            Text(c.name, style = QType.title)
                            Text("${c.streak} victoire${if (c.streak > 1) "s" else ""} · cagnotte ${points(c.cagnotte ?: 0)} pts", style = QType.body.copy(color = Color.White))
                            if (q.stage == QuizMatchStage.finale) Text("Finale : ${points(q.finaleSecured ?: 0)} pts gagnés", style = QType.body.copy(color = QuizLook.gold, fontWeight = FontWeight.Black))
                        }
                    }
                }
                Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Eyebrow("Classement")
                        ranked.forEachIndexed { i, p ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${i + 1}", Modifier.width(40.dp), style = QType.subtitle.copy(color = QuizLook.gold, fontWeight = FontWeight.Black))
                                Avatar(p.name, p.emoji, hexColor(p.colorHex), 44.dp)
                                Text(p.name, Modifier.weight(1f).padding(start = 12.dp), style = QType.subtitle, maxLines = 1)
                                if (!q.practice) Text(points(q.scores[p.id] ?: 0), style = QType.subtitle.copy(fontWeight = FontWeight.Black))
                            }
                        }
                    }
                }
                ui.stats?.let { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigStat("${(s.wordAccuracy * 100).roundToInt()} %", "mots justes", Modifier.weight(1f))
                        BigStat("${(s.roundAccuracy * 100).roundToInt()} %", "manches", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigStat("${s.longestStreak}", "meilleure série", Modifier.weight(1f))
                        BigStat(s.averageSecondsToLock?.let { "%.1f s".format(it) } ?: "${s.jokersUsed}", if (s.averageSecondsToLock != null) "pour valider" else "jokers", Modifier.weight(1f))
                    }
                }
                if (q.challengeAvailable == true && ui.isHost)
                    GhostPill("Défier ${q.champion?.name.orEmpty()} en duel", Icons.Rounded.People, Modifier.fillMaxWidth(), color = QuizLook.wrong) { act.send(ClientMessage.quizControl(QuizCommand.next)) }
            }
            GoldPill("Nouvelle partie", Icons.Rounded.Replay, Modifier.fillMaxWidth(), height = 104.dp, onClick = newGame)
            if (ui.canControl) GhostPill("Retour au karaoké", Icons.Rounded.Mic, Modifier.fillMaxWidth()) { act.setMode(AppMode.karaoke) }
        }
    })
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
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.35f), Color.Transparent), center, size.maxDimension * 0.42f)) })
        Column(Modifier.fillMaxWidth().padding(QSpace.margin), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Text(head, Modifier.flipIn(t), style = if (win) glowStyle(QType.display.copy(fontSize = 110.sp, lineHeight = 116.sp), dark = true) else QType.display, textAlign = TextAlign.Center)
            val a = ScoreShow.appear(t, 0.5).toFloat()
            Box(Modifier.fillMaxWidth().graphicsLayer { alpha = a; translationY = (1 - a) * 40f }) {
                if (q.blank != null && q.format != QuizFormat.ensemble) q.currentPlayerIDs.firstOrNull()?.let { SlotGrid(q, q.blank, it, editable = false, height = 112.dp) {} }
                else q.expectedWords?.let { Text(it.joinToString(" "), Modifier.fillMaxWidth(), style = QType.title, textAlign = TextAlign.Center) }
            }
            val b = ScoreShow.appear(t, 1.0).toFloat()
            Row(Modifier.graphicsLayer { alpha = b; scaleX = 0.8f + 0.2f * b; scaleY = scaleX }, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (q.stage == QuizMatchStage.finale) Text("Cagnotte ${points(q.finaleSecured ?: 0)} pts", style = glowStyle(QType.title, dark = true))
                q.roundPoints?.forEach { (id, p) ->
                    if (p != 0) q.player(id)?.let { pl ->
                        Text("${pl.name}  ${if (p > 0) "+${points(p)}" else "$p"}", color = Color(0xFF1B0D05), fontWeight = FontWeight.Black, fontSize = 40.sp,
                            modifier = Modifier.shadow(20.dp, RoundedCornerShape(50), spotColor = hexColor(pl.colorHex)).clip(RoundedCornerShape(50))
                                .background(if (p > 0) hexColor(pl.colorHex) else QuizLook.wrong).padding(horizontal = 32.dp, vertical = 14.dp))
                    }
                }
            }
        }
    }
}

/** The final score over the whole screen, before the results. Tap to skip. */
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
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.4f), Color.Transparent), center, size.maxDimension * 0.4f)) })
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("La Suite ! · ${q.format.title}")
            Text(when { lead != null -> if (winners.size > 1) winners.joinToString(" & ") { it.name } else lead.name; q.players.size > 1 && top > 0 -> "Égalité !"; else -> "Partie terminée" },
                Modifier.flipIn(t, 0.3), style = QType.display.copy(color = lead?.let { hexColor(it.colorHex) } ?: Color.White, shadow = Shadow(Color.Black, Offset(0f, 6f), 30f)))
            if (finale) Text("points gagnés pour la cagnotte", style = QType.subtitle)
            if (!q.practice) Text(points(count), Modifier.flipIn(t, 0.7), style = glowStyle(TextStyle(fontSize = 200.sp, lineHeight = 200.sp, fontWeight = FontWeight.Black), dark = true))
            q.title?.let { Text(it, style = glowStyle(QType.title, dark = true)) }
            Spacer(Modifier.height(16.dp))
            Text("Touchez pour voir les résultats", style = QType.body.copy(color = Color.White.copy(alpha = 0.6f * ScoreShow.appear(t, 3.0).toFloat())))
        }
    }
}
