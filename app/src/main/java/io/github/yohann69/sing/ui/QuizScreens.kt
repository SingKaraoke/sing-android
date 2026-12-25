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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import io.github.yohann69.sing.say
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
    val pickSinger: () -> Unit = {},
    val micOff: () -> Unit = {},
)

enum class HomeStep { formats, players }

/** One line that says how each game is played. */
val QuizFormat.rule get() = when (this) {
    QuizFormat.match -> say("Le tenant du titre contre un challenger")
    QuizFormat.parcours -> say("Cinq niveaux, puis quitte ou double")
    QuizFormat.duel -> say("Chacun son tour, un mot de plus")
    QuizFormat.ensemble -> say("Tout le monde répond en secret, puis on révèle")
    QuizFormat.entrainement -> say("Sans points, jokers illimités, votre chanson")
}

private val hues = listOf(Show.butter, Show.tangerine, Show.mint, Show.lilac, Show.cream)

private fun QuizState.playerColor(id: String?) = player(id)?.let { hexColor(it.colorHex) }

// MARK: Root

/**
 * "La Suite !": the game on the left, the scores and the context on the right. The isolation booth takes the whole
 * place; the full-screen shows are drawn over the frame by [QuizShows].
 */
@Composable
fun QuizStage(ui: QuizUi, act: QuizAct, startStep: HomeStep = HomeStep.formats, startFormat: QuizFormat = QuizFormat.match) {
    var homeAfter by rememberSaveable { mutableStateOf<String?>(null) }
    var peek by remember { mutableStateOf<String?>(null) }
    val q = ui.quiz?.takeIf { !it.suspended && it.phase != QuizPhase.suspended }
    val isolated = q != null && ui.myPlayers.any { q.isIsolated(it) } && ui.myPlayers.none { it in q.currentPlayerIDs } && peek != q.gameID
    val screen = when {
        q == null -> "home"
        q.phase == QuizPhase.gameOver && homeAfter == q.gameID -> "home"
        q.phase == QuizPhase.gameOver -> "post"
        else -> "game"
    }
    val wide = isWide
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(screen, Modifier.fillMaxSize().padding(if (wide) PaddingValues(start = QSpace.margin, end = QSpace.margin, top = 24.dp, bottom = 24.dp) else PaddingValues(16.dp)), transitionSpec = {
            (fadeIn(tween(240)) + slideInVertically(spring(0.8f, 320f)) { it / 14 }) togetherWith fadeOut(tween(140))
        }, label = "screen") { s ->
            when {
                s == "home" || q == null -> QuizHome(ui, act, wide, startStep, startFormat)
                s == "post" -> Results(ui, act, q, wide) { homeAfter = q.gameID }
                else -> Panes(wide, main = { GameMain(ui, act, q) }, side = { Rail(ui, act, q) })
            }
        }
        AnimatedVisibility(isolated, enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
            if (q != null) Booth(ui, act, q, ui.myPlayers.firstOrNull { q.isIsolated(it) } ?: return@AnimatedVisibility) { peek = q.gameID }
        }
    }
}

/** The round's result and the final score, over everything. */
@Composable
fun QuizShows(ui: QuizUi) {
    var seen by rememberSaveable { mutableStateOf<String?>(null) }
    val q = ui.quiz?.takeIf { !it.suspended } ?: return
    if (q.phase == QuizPhase.outcome) key(q.phaseStartedAt) { OutcomeShow(q) }
    else if (q.phase == QuizPhase.gameOver && seen != q.gameID) {
        val t = rememberAge(q.phaseStartedAt)
        val on by remember(q.gameID) { derivedStateOf { t.value < 10 } }
        if (on) GameOverShow(q, t) { seen = q.gameID }
    }
}

/** Two columns on a tablet; two swiped pages on a phone. */
@Composable
private fun Panes(wide: Boolean, main: @Composable () -> Unit, side: @Composable () -> Unit) {
    if (wide) Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) { main() }
        Spacer(Modifier.width(QSpace.gutter))
        Box(Modifier.width(QSpace.rail).fillMaxHeight()) { side() }
    } else {
        val pager = rememberPagerState { 2 }
        HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 16.dp) { page -> Box(Modifier.fillMaxSize()) { if (page == 0) main() else side() } }
    }
}

// MARK: Home

@Composable
private fun QuizHome(ui: QuizUi, act: QuizAct, wide: Boolean, startStep: HomeStep, startFormat: QuizFormat) {
    var step by rememberSaveable { mutableStateOf(startStep) }
    var format by rememberSaveable { mutableStateOf(startFormat) }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        AnimatedContent(step, Modifier.fillMaxSize(), transitionSpec = {
            if (targetState == HomeStep.players) (fadeIn(tween(240)) + slideInHorizontally(spring(0.85f, 260f)) { it / 5 }) togetherWith fadeOut(tween(140))
            else (fadeIn(tween(240)) + slideInHorizontally(spring(0.85f, 260f)) { -it / 5 }) togetherWith fadeOut(tween(140))
        }, label = "home") { s ->
            val scope = this
            when (s) {
                HomeStep.formats -> FormatsScreen(ui, act, wide, this@SharedTransitionLayout, scope) { format = it; step = HomeStep.players }
                HomeStep.players -> PlayersScreen(ui, act, wide, format, this@SharedTransitionLayout, scope) { step = HomeStep.formats }
            }
        }
    }
}

private val QuizFormat.form get() = when (this) {
    QuizFormat.match -> Forms.cookie12
    QuizFormat.parcours -> Forms.gem
    QuizFormat.duel -> Forms.clover
    QuizFormat.ensemble -> Forms.flower
    QuizFormat.entrainement -> Forms.cookie
}

@Composable
private fun FormatIcon(f: QuizFormat, size: Dp, modifier: Modifier = Modifier, on: Boolean = false) =
    Box(modifier.size(size).background(if (on) Show.ink else f.color, f.form), contentAlignment = Alignment.Center) { Icon(f.icon, null, Modifier.size(size * 0.5f), tint = if (on) f.color else Show.ink) }

@Composable
private fun FormatsScreen(ui: QuizUi, act: QuizAct, wide: Boolean, shared: SharedTransitionScope, anim: AnimatedVisibilityScope, pick: (QuizFormat) -> Unit) = with(shared) {
    val cards = @Composable { m: Modifier, each: @Composable ColumnScope.(Int, QuizFormat) -> Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            QuizFormat.playable.forEachIndexed { i, f ->
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(45L * i); appear.animateTo(1f, spring(0.65f, 320f)) }
                Row(each(i, f).fillMaxWidth().graphicsLayer { alpha = appear.value.coerceIn(0f, 1f); translationX = (1 - appear.value) * 160f }
                    .press(depth = 0.98f) { pick(f) }.clip(RoundedCornerShape(40.dp)).background(f.color).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    FormatIcon(f, if (wide) 88.dp else 64.dp, Modifier.sharedElement(rememberSharedContentState("icon-$f"), anim), on = true)
                    Column(Modifier.weight(1f).padding(horizontal = 22.dp)) {
                        Text(f.title, Modifier.sharedBounds(rememberSharedContentState("title-$f"), anim), style = (if (wide) QType.title else QType.subtitle).copy(color = Show.ink), maxLines = 1)
                        Text(f.rule, style = QType.body.copy(color = Show.ink.copy(alpha = 0.8f)), maxLines = if (wide) 1 else 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (wide) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(36.dp), tint = Show.ink)
                }
            }
        }
    }
    val paused = @Composable {
        if (ui.resumable) Glass(Modifier.fillMaxWidth(), Show.cream, 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PauseCircle, null, Modifier.size(44.dp), tint = Show.ink)
                Text(say("Une partie est en pause"), Modifier.weight(1f).padding(horizontal = 12.dp), style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.Bold))
                BigButton(say("Reprendre"), Icons.Rounded.PlayArrow, height = 60.dp, color = Show.tangerine, enabled = ui.canControl) { act.send(ClientMessage.quizResume()) }
            }
        }
    }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Box(Modifier.weight(5f).fillMaxHeight().clip(RoundedCornerShape(48.dp)).background(Show.deep).drawBehind { arches(true, Offset(size.width * 0.5f, size.height * 1.08f), 0.62f) }.padding(32.dp)) {
            Column {
                Text(say("La Suite !"), style = QType.display.copy(fontSize = 62.sp, lineHeight = 70.sp), maxLines = 1, softWrap = false)
                Text(say("Chantez la suite des paroles.\nUn mot de travers, et c'est perdu."), style = QType.body.copy(fontSize = 23.sp, lineHeight = 31.sp, color = Show.cream))
            }
            Column(Modifier.align(Alignment.BottomCenter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                paused()
                ui.stats?.takeIf { it.games > 0 }?.let { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BigStat("${s.games}", say("parties"), Modifier.weight(1f))
                        BigStat("${(s.wordAccuracy * 100).roundToInt()} %", say("mots justes"), Modifier.weight(1f))
                        BigStat(s.holderName ?: "${s.bestScore}", if (s.holderName != null) say("tenant") else say("record"), Modifier.weight(1f))
                    }
                }
            }
        }
        cards(Modifier.weight(7f).fillMaxHeight()) { _, _ -> Modifier.weight(1f) }
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(say("La Suite !"), style = QType.headline)
        paused()
        cards(Modifier.fillMaxWidth()) { _, _ -> Modifier.height(116.dp) }
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier = Modifier, color: Color = Show.night) = Glass(modifier, color, 16.dp, 28.dp) {
    Column {
        Text(value, style = QType.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = QType.body.copy(fontSize = 18.sp), maxLines = 1)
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
    // A new game starts from the quiz settings, "no limit" included.
    var timer by rememberSaveable { mutableIntStateOf(ui.settings.answerSeconds.roundToInt()) }
    var finale by rememberSaveable { mutableStateOf(ui.settings.finale) }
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
            answerSeconds = timer.toDouble(), finale = if (format == QuizFormat.match || format == QuizFormat.parcours) finale else null,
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
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(when (format) { QuizFormat.match -> say("Le tenant du titre, puis le challenger"); QuizFormat.duel -> say("Les deux duellistes"); QuizFormat.ensemble -> say("Jusqu'à huit joueurs"); else -> say("Le joueur") })
                    Text(say("Qui joue ?"), style = QType.title)
                }
                Text("${picked.size} / $maxPlayers", style = QType.number.copy(color = if (canStart) Show.right else Show.muted))
            }
            if (format == QuizFormat.match) ui.stats?.holderName?.let { h ->
                Text(say("$h défend le titre · ${ui.stats.holderWins ?: 0} victoire${if ((ui.stats.holderWins ?: 0) > 1) "s" else ""} · cagnotte ${points(ui.stats.holderCagnotte ?: 0)} pts"), style = QType.body)
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp, start = 6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    ui.singers.filter { it.isGuest != true || it.id == ui.mySinger }.forEach { s ->
                        val order = picked.indexOf(s.id)
                        val role = when {
                            order < 0 -> null
                            format == QuizFormat.match -> if (order == 0) say("Tenant") else say("Challenger")
                            format == QuizFormat.duel -> say("Joueur ${order + 1}")
                            else -> say("Joue")
                        }
                        PlayerToken(s, role, format == QuizFormat.match && s.id in holders) {
                            picked = when {
                                order >= 0 -> picked - s.id
                                // The title holder stays: a third pick replaces the challenger.
                                format == QuizFormat.match && picked.size == 2 && picked[0] in holders -> listOf(picked[0], s.id)
                                else -> (picked + s.id).takeLast(maxPlayers)
                            }
                        }
                    }
                    AddToken(act.pickSinger)
                }
                if ((two || format == QuizFormat.ensemble) && picked.size > 1 && !team) {
                    Spacer(Modifier.height(20.dp))
                    Text(if (two) say("Une seule tablette ? Passez-la au joueur dont c'est le tour. Sinon, il touche « C'est moi » sur la sienne.") else say("Chaque joueur répond sur sa propre tablette : sur les autres, touchez « C'est moi » une fois la partie lancée."), style = QType.body)
                }
                if (format == QuizFormat.ensemble && picked.size > 1) {
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ToggleRow(say("Une seule équipe sur cette tablette"), team, Modifier.widthIn(max = 560.dp), icon = Icons.Rounded.Groups) { team = it }
                    }
                }
                if (format == QuizFormat.entrainement) {
                    Spacer(Modifier.height(28.dp))
                    Eyebrow(say("La chanson (vide = au hasard)"))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(50)).background(Show.cream).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(30.dp), tint = Show.ink)
                        Spacer(Modifier.width(16.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text(song?.let { "${it.title} · ${it.artist}" } ?: say("Chercher un titre ou un artiste"), style = QType.subtitle.copy(color = Show.ink.copy(alpha = if (song != null) 1f else 0.55f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicTextField(query, { query = it }, Modifier.fillMaxWidth(), textStyle = QType.subtitle.copy(color = Show.ink), singleLine = true, cursorBrush = SolidColor(Show.ink))
                        }
                    }
                    results.take(5).forEach { s ->
                        Spacer(Modifier.height(10.dp))
                        ItemRow(s.title, detail = s.artist, color = Show.panel, leading = { Icon(Icons.Rounded.MusicNote, null, Modifier.size(28.dp), tint = accent) }, onClick = { song = s; query = "" })
                    }
                }
            }
        }
    }, side = {
        Glass(Modifier.fillMaxSize(), padding = 24.dp) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(say("Juge"), style = QType.subtitle)
                    Segments(listOf<Pair<QuizStrictness?, String>>(null to say("Auto"), QuizStrictness.strict to say("Strict"), QuizStrictness.fair to say("Juste"), QuizStrictness.lenient to say("Souple")), strictness) { strictness = it }
                    Text(say("Temps pour répondre"), style = QType.subtitle)
                    Segments((listOf(0, 15, 30, 60) + timer).distinct().sorted().map { it to if (it == 0) "∞" else "$it s" }, timer) { timer = it }
                    if (format == QuizFormat.match || format == QuizFormat.parcours) ToggleRow(if (format == QuizFormat.match) say("Finale pour le gagnant") else say("Quitte ou double"), finale) { finale = it }
                    if (format == QuizFormat.ensemble) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(say("Manches"), Modifier.weight(1f), style = QType.subtitle)
                        RoundControl(Icons.Rounded.Remove, null) { rounds = (rounds - 1).coerceAtLeast(3) }
                        Text("$rounds", Modifier.width(64.dp), style = QType.number.copy(fontSize = 36.sp), textAlign = TextAlign.Center)
                        RoundControl(Icons.Rounded.Add, null) { rounds = (rounds + 1).coerceAtMost(20) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(30.dp), tint = accent)
                        Text(say("  Voix d'origine ${(ui.settings.originalVoice * 100).roundToInt()} %"), style = QType.body.copy(color = Show.cream))
                    }
                    Text(when (format) {
                        QuizFormat.entrainement -> say("Jokers illimités")
                        QuizFormat.match -> say("Réécoute dans les thèmes, joker Initiales en finale")
                        else -> say("Jokers : ${ui.settings.jokers.deuxMots} Deux mots, ${ui.settings.jokers.initiales} Initiales, ${ui.settings.jokers.reecoute} Réécoute")
                    }, style = QType.body.copy(fontSize = 20.sp))
                }
                Spacer(Modifier.height(16.dp))
                if (!canStart) Text(when {
                    !ui.canControl -> say("Seul un hôte peut lancer la partie.")
                    format == QuizFormat.match -> say("Choisissez le tenant et un challenger.")
                    two -> say("Choisissez deux joueurs.")
                    else -> say("Choisissez un joueur.")
                }, style = QType.body.copy(color = Show.butter, fontWeight = FontWeight.Bold), modifier = Modifier.padding(bottom = 12.dp))
                BigButton(say("Commencer"), Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), height = 92.dp, color = format.color, enabled = canStart) { start() }
            }
        }
    })
}

@Composable
private fun PlayerToken(s: Singer, role: String?, holder: Boolean, toggle: () -> Unit) {
    val on = role != null
    val c = hexColor(s.colorHex)
    Column(Modifier.width(172.dp).press(onClick = toggle).clip(RoundedCornerShape(36.dp)).background(if (on) c else Show.panel).padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(Modifier.size(104.dp).background(if (on) Show.cream else c, Forms.of(s.id)), contentAlignment = Alignment.Center) { Text(s.emoji ?: s.name.take(1).uppercase(), fontSize = 46.sp, fontFamily = FlexWide, fontWeight = FontWeight.Black, color = Show.ink) }
            if (holder) Box(Modifier.align(Alignment.TopEnd).offset(10.dp, (-8).dp).size(44.dp).background(Show.butter, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.EmojiEvents, say("Tenant du titre"), Modifier.size(24.dp), tint = Show.ink) }
        }
        Spacer(Modifier.height(12.dp))
        Text(s.name, style = QType.subtitle.copy(color = if (on) Show.ink else Show.cream), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
        Text(role ?: " ", style = QType.body.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Show.ink))
    }
}

@Composable
private fun AddToken(onClick: () -> Unit) =
    Column(Modifier.width(172.dp).press(onClick = onClick).clip(RoundedCornerShape(36.dp)).background(Show.raised).padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(104.dp).background(accent, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(46.dp), tint = Show.ink) }
        Spacer(Modifier.height(12.dp))
        Text(say("Ajouter"), style = QType.subtitle)
        Text(" ", style = QType.body.copy(fontSize = 18.sp))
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
        (fadeIn(tween(220)) + slideInVertically(spring(0.8f, 320f)) { it / 12 }) togetherWith fadeOut(tween(130))
    }, label = "step") { s ->
        Box(Modifier.fillMaxSize()) {
            when (s) {
                "intro" -> IntroCard(ui, q)
                "board" -> ThemeBoard(ui, act, q)
                "songs" -> SongChoice(ui, act, q)
                "card" -> RoundCard(q)
                "song" -> SongReveal(ui, act, q)
                "lyrics" -> SongStage(ui, act, q)
                "answer" -> if (q.format == QuizFormat.ensemble && ui.me == null) EnsembleBoard(q) else AnswerStage(ui, act, q, ui.me)
                "finale" -> FinaleOffer(ui, act, q)
            }
        }
    }
}

/** A headline block: eyebrow, the big line, one short hint. */
@Composable
private fun Header(eyebrow: String, title: String, hint: String? = null, color: Color = Show.cream, big: Boolean = true) {
    Column {
        Eyebrow(eyebrow)
        Spacer(Modifier.height(6.dp))
        Text(title, style = (if (big && isWide) QType.headline else QType.title.copy(fontSize = 28.sp, lineHeight = 32.sp)).copy(color = color), maxLines = 2, overflow = TextOverflow.Ellipsis)
        hint?.let { Spacer(Modifier.height(8.dp)); Text(it, style = QType.body, maxLines = 2) }
    }
}

/** A player in the spotlight: their own shape, huge, in front of the arches. */
@Composable
private fun Spotlight(p: QuizPlayer?, format: QuizFormat, size: Dp) {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.45f, 220f)) }
    Box(Modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = (1 - pop.value) * -40f }) { if (p != null) PlayerFace(p, size) else FormatIcon(format, size) }
}

@Composable
private fun PlayerFace(p: QuizPlayer, size: Dp, modifier: Modifier = Modifier, color: Color = hexColor(p.colorHex)) =
    Face(p.name, p.emoji, color, size, modifier, p.singerIDs.firstOrNull() ?: p.id.hashCode().toLong())

/** A full card for the moments between two rounds: one colour, one name, one line. */
@Composable
private fun Announce(color: Color, player: QuizPlayer?, q: QuizState, eyebrow: String, title: String, hint: String?, extra: (@Composable () -> Unit)? = null) {
    val wide = isWide
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(56.dp)).background(color).drawBehind {
        arches(true, Offset(0f, size.height), 0.86f, listOf(Show.cream, Show.butter, Show.tangerine, Show.lilac, Show.mint).filter { it != color }.take(4) + Show.night)
    }.padding(if (wide) 48.dp else 24.dp)) {
        Box(Modifier.align(Alignment.BottomStart)) { Spotlight(player, q.format, if (wide) 260.dp else 140.dp) }
        Column(Modifier.align(Alignment.TopEnd).fillMaxWidth(if (wide) 0.66f else 1f)) {
            Text(eyebrow, style = QType.subtitle.copy(color = Show.ink))
            Spacer(Modifier.height(8.dp))
            Text(title, style = (if (wide) QType.display.copy(fontSize = 72.sp, lineHeight = 78.sp) else QType.headline).copy(color = Show.ink), maxLines = 3, overflow = TextOverflow.Ellipsis)
            hint?.let { Spacer(Modifier.height(14.dp)); Text(it, style = QType.body.copy(fontSize = 24.sp, lineHeight = 32.sp, color = Show.ink)) }
            extra?.invoke()
        }
    }
}

@Composable
private fun IntroCard(ui: QuizUi, q: QuizState) {
    val p = q.player(ui.me ?: q.currentPlayerIDs.firstOrNull())
    Announce(q.format.color, p.takeIf { q.format != QuizFormat.ensemble }, q, if (ui.me != null) say("C'est parti, à vous ${p?.name.orEmpty()} !") else q.players.joinToString(if (q.players.size == 2) say(" contre ") else ", ") { it.name }, q.format.title, q.format.subtitle)
}

@Composable
private fun RoundCard(q: QuizState) {
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val (eyebrow, title, hint) = when {
        q.phase == QuizPhase.duelNext -> Triple(say("Le Duel · manche suivante"), say("À ${p?.name.orEmpty()} de chanter"), q.duelWords?.let { say("$it mots à trouver") })
        q.stage == QuizMatchStage.finale -> Triple(say("La finale"), say("${p?.name.orEmpty()} joue la finale"), say("Cinq paliers dans la même chanson, jusqu'à 20 000 points."))
        q.stage == QuizMatchStage.common -> Triple(say("La chanson commune"), say("${p?.name.orEmpty()} chante"), say("Chaque mot juste à la suite rapporte 1 point. Au premier faux, le tour s'arrête."))
        else -> Triple(q.phase.title, p?.let { say("À ${it.name}") } ?: q.format.title, null)
    }
    Announce(q.format.color, p, q, eyebrow, title, hint) {
        q.isolatedIDs?.mapNotNull { q.player(it)?.name }?.takeIf { it.isNotEmpty() && q.stage == QuizMatchStage.common }?.let {
            Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Headphones, null, Modifier.size(32.dp), tint = Show.ink)
                Text(say("  ${it.joinToString(", ")} est dans la cabine"), style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun ThemeBoard(ui: QuizUi, act: QuizAct, q: QuizState) {
    val p = q.player(q.currentPlayerIDs.firstOrNull())
    val mine = ui.decides(q)
    Column(Modifier.fillMaxSize()) {
        Header(if (q.format == QuizFormat.parcours) say("Niveau ${q.levelIndex + 1} sur ${q.levels.size} · ${q.currentLevel ?: ""} points") else say("Choix du thème"),
            if (mine) say("${p?.name ?: "À vous"}, choisissez") else say("${p?.name.orEmpty()} choisit…"),
            if (q.isMatch) say("Plus il y a de points, plus il manque de mots. Tout juste ou rien.") else null)
        Spacer(Modifier.height(28.dp))
        if (!isWide) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            q.themes.forEachIndexed { i, t ->
                val out = q.chosenThemeID != null && q.chosenThemeID != t.id
                val ink = if (out) Show.muted else Show.ink
                Row(Modifier.fillMaxWidth().weight(1f).press(mine && q.chosenThemeID == null) { act.send(ClientMessage.quizChooseTheme(t.id)) }.clip(RoundedCornerShape(32.dp)).background(if (out) Show.panel else hues[i % hues.size]).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(themeIcon(t.symbol), null, Modifier.size(32.dp), tint = ink)
                    Text(say(t.name), Modifier.weight(1f).padding(horizontal = 16.dp), style = QType.subtitle.copy(fontSize = 20.sp, color = ink), maxLines = 2)
                    (t.points ?: q.currentLevel.takeIf { !q.practice })?.let { Text("$it", style = QType.headline.copy(fontSize = 36.sp, color = ink)) }
                }
            }
        } else Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            q.themes.forEachIndexed { i, t ->
                val chosen = q.chosenThemeID == t.id
                val appear = remember(t.id) { Animatable(0f) }
                LaunchedEffect(t.id) { delay(i * 55L); appear.animateTo(1f, spring(0.6f, 260f)) }
                val out = q.chosenThemeID != null && !chosen
                val lift by animateFloatAsState(if (chosen) 1.04f else if (out) 0.94f else 1f, spring(0.5f, 300f), label = "lift")
                val hue = hues[i % hues.size]
                Column(Modifier.weight(1f).fillMaxHeight()
                    .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f); translationY = (1 - appear.value) * 220f; scaleX = lift; scaleY = lift }
                    .press(mine && q.chosenThemeID == null) { act.send(ClientMessage.quizChooseTheme(t.id)) }
                    .clip(RoundedCornerShape(44.dp)).background(if (out) Show.panel else hue)
                    .padding(horizontal = 14.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                    val ink = if (out) Show.muted else Show.ink
                    val pts = t.points ?: q.currentLevel.takeIf { !q.practice }
                    if (pts != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$pts", style = QType.display.copy(fontSize = if (q.themes.size > 3) 64.sp else 110.sp, lineHeight = if (q.themes.size > 3) 68.sp else 116.sp, color = ink))
                        Text("points", style = QType.body.copy(color = ink, fontWeight = FontWeight.Bold))
                    } else Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(104.dp).background(if (out) Show.raised else Show.ink, Forms.cookie), contentAlignment = Alignment.Center) {
                        Icon(themeIcon(t.symbol), null, Modifier.size(52.dp), tint = if (out) Show.muted else hue)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { val tileW = maxWidth; Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val longest = say(t.name).split(" ").maxOf { it.length }.coerceAtLeast(4)
                        val fit = (tileW.value / (longest * 0.6f)).coerceIn(17f, if (q.themes.size > 3) 27f else 40f)
                        Text(say(t.name), style = QType.subtitle.copy(fontFamily = Flex, fontSize = fit.sp, lineHeight = (fit * 1.15f).sp, color = ink),
                            textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val words = t.points?.let { matchThemeWords[it] }
                        Spacer(Modifier.height(10.dp))
                        Text(when {
                            words != null -> if (words.first == words.last) say("${words.first} mots") else say("${words.first}–${words.last} mots")
                            t.count > 0 -> say("${t.count} chansons")
                            else -> " "
                        }, style = QType.body.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink), maxLines = 1)
                    } }
                }
            }
        }
    }
}

/** A song's cover: its artwork, or a flat record. */
@Composable
private fun Cover(song: QuizSong, act: QuizAct, modifier: Modifier, index: Int = 0) {
    Box(modifier.background(hues[(index + 1) % hues.size]), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Album, null, Modifier.fillMaxSize(0.6f), tint = Show.ink)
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
        Header(theme?.let { listOfNotNull(say(it.name), it.points?.let { p -> say("$p points") }).joinToString(" · ") } ?: if (q.stage == QuizMatchStage.finale) say("La finale") else say("Choix de la chanson"),
            if (mine) say("Laquelle chantez-vous ?") else say("${p?.name.orEmpty()} choisit sa chanson…"), say("L'autre ne sera pas jouée."))
        Spacer(Modifier.height(28.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            q.songChoices.orEmpty().forEachIndexed { i, song ->
                val appear = remember(song.id) { Animatable(0f) }
                LaunchedEffect(song.id) { delay(i * 80L); appear.animateTo(1f, spring(0.6f, 240f)) }
                Column(Modifier.weight(1f).fillMaxHeight()
                    .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f); translationY = (1 - appear.value) * 200f; rotationZ = (1 - appear.value) * (if (i == 0) -8f else 8f) }
                    .press(mine, depth = 0.98f) { act.send(ClientMessage.quizChooseSong(song.id)) }.clip(RoundedCornerShape(44.dp)).background(hues[i % hues.size])) {
                    Cover(song, act, Modifier.fillMaxWidth().weight(1f), i)
                    Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(song.title, style = QType.title.copy(color = Show.ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(song.artist, song.year?.toString()).joinToString(" · "), style = QType.body.copy(color = Show.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (mine) Box(Modifier.size(80.dp).background(Show.ink, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Mic, null, Modifier.size(40.dp), tint = hues[i % hues.size]) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongReveal(ui: QuizUi, act: QuizAct, q: QuizState) {
    val s = q.song ?: return
    val t = rememberAge(q.phaseStartedAt)
    Column(Modifier.fillMaxSize()) {
        if (!isWide) Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            Cover(s, act, Modifier.fillMaxWidth(0.7f).aspectRatio(1f).flipIn(t, 0.05).clip(RoundedCornerShape(40.dp)))
            Text(s.title, style = QType.title, textAlign = TextAlign.Center)
            Text(s.artist, style = QType.body)
            LevelBadge(q)
        } else Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Cover(s, act, Modifier.fillMaxWidth(0.42f).aspectRatio(1f).flipIn(t, 0.05).clip(RoundedCornerShape(40.dp)))
            Spacer(Modifier.width(48.dp))
            Column(Modifier.weight(1f).flipIn(t, 0.35)) {
                Eyebrow(say("La chanson"))
                Spacer(Modifier.height(8.dp))
                Text(s.title, style = QType.display.copy(fontSize = 64.sp, lineHeight = 68.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Text(listOfNotNull(s.artist, s.year?.toString()).joinToString(" · "), style = QType.subtitle.copy(color = Show.muted))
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
        q.stage == QuizMatchStage.finale -> if (q.doubleStep) say("Quitte ou double") else say("Palier ${minOf((q.finaleStep ?: 0) + 1, 5)} · ${points(q.finaleStake ?: 0)} pts")
        q.stage == QuizMatchStage.common -> say("Chanson commune · ligne ${(q.segment ?: 0) + 1}")
        q.format == QuizFormat.parcours && q.inFinale -> say("Quitte ou double")
        q.format == QuizFormat.duel -> say("${q.duelWords ?: q.blank?.wordCount ?: 0} mots")
        !q.practice && q.currentLevel != null -> say("${q.currentLevel} points")
        else -> return
    }
    Row(Modifier.height(52.dp).clip(RoundedCornerShape(50)).background(Show.score).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, null, Modifier.size(26.dp), tint = Show.ink)
        Text("  $text", style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.ExtraBold), maxLines = 1)
    }
}

/** The song playing: lyrics scroll like Apple Music; the voice bar sits at the bottom; the slots rise for the blank. */
@Composable
private fun SongStage(ui: QuizUi, act: QuizAct, q: QuizState) {
    val clock by rememberUpdatedState(q.clock)
    val lyrics = remember(q.lines) { Lyrics(LyricsKind.word, "quiz", lines = q.lines.orEmpty()) }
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
            if (lyrics.lines.isNotEmpty()) LyricsStage(lyrics, { clock?.positionSeconds() ?: 0.0 }, if (isWide) 54.sp else 34.sp, anchor = if (approach) 0.32f else 0.38f, before = 2, after = if (approach) 0 else 4, voices = false)
            else Text("♪", Modifier.align(Alignment.Center), style = QType.display)
        }
        AnimatedContent(approach && q.blank != null, transitionSpec = { (fadeIn() + slideInVertically { it }) togetherWith (fadeOut() + slideOutVertically { it }) }, label = "bottom") { a ->
            if (a) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val pulse = rememberInfiniteTransition(label = "p").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a")
                Text(if (ui.me != null) say("À vous !") else say("Ça arrive…"), Modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }.clip(RoundedCornerShape(50)).background(Show.butter).padding(horizontal = 36.dp, vertical = 10.dp), style = QType.headline.copy(color = Show.ink))
                Spacer(Modifier.height(16.dp))
                q.blank?.let { SlotGrid(q, it, null, editable = false, height = 96.dp) {} }
            } else VoiceBar(ui, act, q)
        }
    }
}

/** "Voix d'origine": how loud the original singers are until just before the blank; replay for the host. */
@Composable
private fun VoiceBar(ui: QuizUi, act: QuizAct, q: QuizState) {
    val v = (q.voiceVolume ?: ui.settings.originalVoice).toFloat()
    var shown by remember { mutableFloatStateOf(v) }
    LaunchedEffect(v) { shown = v }
    fun send(x: Float) = act.send(ClientMessage.quizVoice((x * 20).roundToInt() / 20.0))
    Glass(Modifier.fillMaxWidth(), padding = 14.dp, corner = 44.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundControl(if (shown < 0.02f) Icons.Rounded.VoiceOverOff else Icons.Rounded.RecordVoiceOver, null, color = if (shown < 0.02f) Show.raised else accent) { send(if (shown < 0.02f) 0.6f else 0f) }
            if (isWide) Text(say("Voix d'origine"), Modifier.padding(horizontal = 16.dp), style = QType.body.copy(color = Show.cream, fontWeight = FontWeight.Bold), maxLines = 1) else Spacer(Modifier.width(10.dp))
            ShowSlider(v, Modifier.weight(1f), height = 56.dp, step = 0.05f, label = say("Voix d'origine"), onMove = { shown = it }) { send(it) }
            Text("${(shown * 100).roundToInt()} %", Modifier.width(if (isWide) 104.dp else 72.dp), style = if (isWide) QType.subtitle else QType.body.copy(color = Show.cream), textAlign = TextAlign.End, maxLines = 1)
            if (ui.isHost) { Spacer(Modifier.width(14.dp)); RoundControl(Icons.Rounded.Replay, null) { act.send(ClientMessage.quizControl(QuizCommand.replay)) } }
        }
    }
}

/** The tiles of the missing words, as wide as the stage allows, six to a row. */
@Composable
private fun SlotGrid(q: QuizState, blank: QuizBlank, playerID: String?, editable: Boolean, height: Dp = 116.dp, editing: Int? = null, own: List<String>? = null, edit: (Int) -> Unit) {
    val words = own ?: playerID?.let { q.guesses[it]?.words }.orEmpty()
    val verdicts = playerID?.let { q.verdicts?.get(it) }
    val locked = playerID?.let { q.guesses[it]?.locked } == true
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = minOf(blank.wordCount, if (maxWidth > 560.dp) 6 else 3).coerceAtLeast(1)
        val gap = if (maxWidth > 560.dp) 16.dp else 10.dp
        val w = min((maxWidth - gap * (perRow - 1)) / perRow - 1.dp, 280.dp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(18.dp), maxItemsInEachRow = perRow) {
            repeat(blank.wordCount) { i ->
                val hint = blank.hints.firstOrNull { it.index == i && (it.playerID == null || it.playerID == playerID) }
                val word = if (hint?.kind == "word") hint.text else words.getOrNull(i).orEmpty()
                val flipped = slotFlipped(q, playerID, i)
                val right = verdicts?.getOrNull(i) == true
                val flip by animateFloatAsState(if (flipped) 180f else 0f, spring(0.6f, 160f), label = "flip")
                val back = flip > 90f
                val shape = RoundedCornerShape(30.dp)
                val isEditing = editing == i
                val fill = when { back -> if (right) Show.right else Show.wrong; isEditing -> Show.butter; hint?.kind == "word" -> Show.lilac; word.isNotEmpty() -> Show.cream; else -> Show.panel }
                Column(Modifier.width(w), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(height)
                        .graphicsLayer { rotationX = if (back) flip - 180f else flip; cameraDistance = 14f * density }
                        .clip(shape).background(fill)
                        .then(if (word.isEmpty() && !isEditing && !back) Modifier.border(3.dp, Show.line, shape) else Modifier)
                        .clickable(enabled = editable && hint?.kind != "word") { edit(i) },
                        contentAlignment = Alignment.Center) {
                        val shown = word.ifEmpty { if (hint?.kind == "initial") "${hint.text}…" else "" }
                        val letters = blank.letterCounts.getOrNull(i) ?: 4
                        if (shown.isEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(letters.coerceAtMost(10)) { Box(Modifier.size(10.dp).clip(CircleShape).background(Show.muted)) }
                            }
                        } else {
                            val size = (w.value / maxOf(shown.length, 4) * 1.42f).coerceIn(18f, 40f)
                            Text(shown, color = if (fill == Show.panel) Show.lilac else Show.ink,
                                fontSize = size.sp, fontFamily = Flex, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp))
                        }
                        if (editable && !back) Icon(Icons.Rounded.Edit, null, Modifier.align(Alignment.TopEnd).padding(10.dp).size(22.dp), tint = if (fill == Show.panel) Show.muted else Show.ink.copy(alpha = 0.5f))
                    }
                    Spacer(Modifier.height(6.dp))
                    when {
                        flipped && !right -> q.expectedWords?.getOrNull(i)?.let { Text(it, style = QType.subtitle.copy(color = Show.butter), maxLines = 1) }
                        verdicts == null -> Text(say("${blank.letterCounts.getOrNull(i) ?: ""} lettres").trim(), style = QType.body.copy(fontSize = 18.sp))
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
                    Header(when { revealing -> say("Révélation"); g?.locked == true -> say("Réponse validée"); me != null -> say("À vous"); else -> say("${who?.name.orEmpty()} répond") },
                        when {
                            revealing -> say("Mot à mot…")
                            g?.locked == true -> if (me != null) say("On attend la révélation") else say("${who?.name.orEmpty()} a validé")
                            me == null -> say("${who?.name.orEmpty()} chante la suite")
                            q.recognition?.typingOnly == true -> say("Écrivez la suite")
                            else -> say("Chantez la suite !")
                        }, color = if (revealing) Show.cream else who?.let { hexColor(it.colorHex) } ?: Show.cream)
                }
                if (open && q.recognition?.typingOnly != true) MicRing(ui, act, q, me!!)
            }
            Spacer(Modifier.height(20.dp))
            q.lines?.lastOrNull()?.let { line ->
                Text("« ${line.text} »", Modifier.fillMaxWidth(), style = QType.body.copy(fontSize = 26.sp, lineHeight = 34.sp, fontStyle = FontStyle.Italic),
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                SlotGrid(q, blank, shown, editable = open, height = if (blank.wordCount <= 6) 132.dp else 104.dp, editing = editing, own = words) { i ->
                    editing?.let { if (it != i) commit(it, advance = false) }
                    editing = i; text = words?.getOrNull(i).orEmpty()
                }
            }
            // Nobody has taken this player yet: whoever holds this tablet can.
            who?.takeIf { me == null && !revealing && it.padID == null && q.phase.isAnswering && (q.format != QuizFormat.ensemble) }?.let { p ->
                BigButton(say("C'est moi : ${p.name}"), Icons.Rounded.PanTool, Modifier.fillMaxWidth(), height = 92.dp, color = hexColor(p.colorHex)) { act.send(ClientMessage.quizClaim(p.id)) }
            }
            if (me != null && !revealing && (q.phase.isAnswering || q.phase == QuizPhase.locked)) {
                AnimatedContent(editing, transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith fadeOut() }, label = "bar") { e ->
                    if (e != null) EditBar(e, blank.wordCount, text, { text = it }, { commit(e) }) { editing = null }
                    else Row(Modifier.fillMaxWidth().height(160.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoftButton(if (isWide) say("Rechanter") else "", Icons.Rounded.Mic, height = 72.dp, enabled = open) { act.send(ClientMessage.quizResing(me)) }
                        Spacer(Modifier.width(16.dp))
                        SoftButton(if (isWide) say("Effacer") else "", Icons.Rounded.Backspace, height = 72.dp, enabled = open) { act.send(ClientMessage.quizGuess(List(blank.wordCount) { "" }, me)) }
                        Spacer(Modifier.weight(1f))
                        if (isWide) Text(if (g?.locked == true) say("Validé") else if (ui.settings.holdToLock) say("Maintenez\npour valider") else say("Touchez\npour valider"), Modifier.padding(end = 24.dp),
                            style = QType.body.copy(color = Show.cream, fontWeight = FontWeight.Bold), textAlign = TextAlign.End)
                        HoldRing(if (isWide) 156.dp else 116.dp, ui.settings.holdToLock, g?.locked == true, color = Show.mint, onDone = { act.send(ClientMessage.quizLock(me)) }) {
                            Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, Modifier.size(64.dp), tint = if (g?.locked == true) Show.mint else Show.ink)
                        }
                    }
                }
            }
        }
        // Points for this round, bursting in the corner.
        val pts = shown?.let { q.roundPoints?.get(it) }
        if (revealing && pts != null && pts > 0 && q.revealedCount >= blank.wordCount) {
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.4f, 260f)) }
            Box(Modifier.align(Alignment.TopEnd).size(168.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = -10f }.background(Show.score, Forms.burst), contentAlignment = Alignment.Center) {
                Text("+${points(pts)}", style = QType.headline.copy(fontSize = if (pts >= 1000) 30.sp else 44.sp, color = Show.ink))
            }
        }
    }
}

/** The mic: a cookie that swells with the voice, mint while the Mac listens. */
@Composable
private fun MicRing(ui: QuizUi, act: QuizAct, q: QuizState, me: String) {
    var level by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(ui.micOn) { while (true) withFrameNanos { val n = if (ui.micOn) act.micLevel() else 0f; level += (n - level) * 0.35f } }
    val listening = q.listening[me] == true
    val c = if (!ui.micOn) Show.brick else if (listening) Show.mint else Show.butter
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isWide) Text(when { !ui.micOn -> say("Micro coupé"); listening -> say("J'écoute…"); else -> say("Chantez") }, style = QType.subtitle.copy(color = c), modifier = Modifier.padding(end = 18.dp))
        Box(Modifier.size(if (isWide) 120.dp else 84.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { val k = 0.62f + 0.38f * level.coerceIn(0f, 1f); scaleX = k; scaleY = k; rotationZ = level * 60f }.background(c, Forms.cookie12))
            Icon(if (ui.micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, Modifier.size(40.dp), tint = Show.ink)
        }
    }
}

/** Correcting one word: a big field across the bottom. */
@Composable
private fun EditBar(i: Int, count: Int, text: String, change: (String) -> Unit, ok: () -> Unit, close: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(i) { focus.requestFocus() }
    Glass(Modifier.fillMaxWidth().height(156.dp), Show.butter, 0.dp, 48.dp) {
        Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(say("Mot ${i + 1} sur $count"), style = QType.subtitle.copy(color = Show.ink))
                Text(say("Corrigez-le"), style = QType.body.copy(color = Show.ink))
            }
            Spacer(Modifier.width(28.dp))
            BasicTextField(text, change, Modifier.weight(1f).focusRequester(focus).clip(RoundedCornerShape(50)).background(Show.cream).padding(horizontal = 32.dp, vertical = 16.dp),
                textStyle = QType.headline.copy(fontSize = 42.sp, textAlign = TextAlign.Center, color = Show.ink), singleLine = true, cursorBrush = SolidColor(Show.ink),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { ok() }))
            Spacer(Modifier.width(20.dp))
            BigButton("OK", Icons.Rounded.Check, height = 84.dp, color = Show.mint, onClick = ok)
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
        Header(if (revealing) say("Révélation") else say("Tout le monde répond"), if (revealing) say("Mot à mot…") else say("Réponses secrètes"))
        q.expectedWords?.let { e ->
            Text(e.mapIndexed { i, w -> if (i < q.revealedCount) w else "•••" }.joinToString("  "), Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Show.butter).padding(horizontal = 24.dp, vertical = 14.dp), style = QType.title.copy(color = Show.ink))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            q.players.forEach { p ->
                val g = q.guesses[p.id]
                Glass(Modifier.fillMaxWidth(), padding = 0.dp) {
                    Row(Modifier.fillMaxWidth().height(if (q.players.size > 4) 88.dp else 112.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayerFace(p, 72.dp)
                        Text(p.name, Modifier.width(150.dp).padding(start = 16.dp), style = QType.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (revealing) {
                            val v = q.verdicts?.get(p.id).orEmpty()
                            Text(buildAnnotatedString {
                                g?.words.orEmpty().forEachIndexed { i, w ->
                                    withStyle(SpanStyle(color = if (i >= q.revealedCount) Show.cream else if (v.getOrNull(i) == true) Show.right else Show.wrong)) { append(w.ifEmpty { "—" }) }
                                    append("  ")
                                }
                            }, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Spacer(Modifier.weight(1f))
                            Text(if (g?.locked == true) say("Validé") else say("Réfléchit…"), style = QType.body.copy(color = if (g?.locked == true) Show.mint else Show.muted, fontWeight = FontWeight.Bold))
                            Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.MoreHoriz, null, Modifier.padding(start = 12.dp).size(36.dp), tint = if (g?.locked == true) Show.mint else Show.muted)
                        }
                        q.roundPoints?.get(p.id)?.takeIf { it != 0 && revealing }?.let { Text(if (it > 0) "+$it" else "$it", style = QType.title.copy(color = Show.score)) }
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
        Header(if (parcours) say("Le Parcours") else say("La finale"), if (!mine) say("${p?.name.orEmpty()} décide…") else if (double) say("Quitte ou double ?") else say("Je m'arrête ou je continue ?"),
            when {
                parcours -> say("$score points en jeu : juste, ils doublent ; une erreur, ils sont divisés par deux.")
                double -> say("Un dernier blanc : juste, la cagnotte double. Une erreur : la finale ne rapporte rien.")
                else -> say("Une erreur au palier suivant : vous gardez ${points(secured)} pts.")
            })
        Spacer(Modifier.height(32.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            FinaleButton(Modifier.weight(1f), say("Je m'arrête"), say("Je garde ${points(secured)} pts"), Icons.Rounded.PanTool, Show.mint, mine) { act.send(ClientMessage.quizFinale(false)) }
            FinaleButton(Modifier.weight(1f), if (double) say("Quitte ou double") else say("Je continue"),
                when { parcours -> say("${points(score * 2)} ou ${points(score / 2)}"); double -> say("${points(stake)} ou 0"); else -> say("Palier à ${points(stake)} pts") },
                Icons.Rounded.LocalFireDepartment, Show.tangerine, mine) { act.send(ClientMessage.quizFinale(true)) }
        }
        val initials = q.jokersLeft[p?.id]?.initiales ?: 0
        if (!parcours && initials > 0) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                JokerToken(QuizJokerKind.initiales, initials, enabled = false, size = 64.dp) {}
                Text(say("  Joker Initiales : la première lettre de chaque mot, une fois dans la finale"), style = QType.body.copy(color = Show.cream))
            }
        }
    }
}

@Composable
private fun FinaleButton(modifier: Modifier, title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().press(enabled, depth = 0.97f, onClick = onClick).clip(RoundedCornerShape(52.dp)).background(color).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(160.dp).background(Show.ink, Forms.cookie12), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(80.dp), tint = color) }
        Spacer(Modifier.height(24.dp))
        Text(title, style = QType.headline.copy(fontSize = 40.sp, lineHeight = 46.sp, color = Show.ink), textAlign = TextAlign.Center)
        Text(sub, Modifier.padding(top = 8.dp), style = QType.subtitle.copy(color = Show.ink), textAlign = TextAlign.Center)
    }
}

// MARK: Rail

private fun voiceInRail(q: QuizState) = q.phase in listOf(QuizPhase.intro, QuizPhase.board, QuizPhase.songChoice, QuizPhase.roundIntro, QuizPhase.duelNext)

@Composable
private fun Rail(ui: QuizUi, act: QuizAct, q: QuizState) {
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(36.dp)).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScoreBoard(ui, q)
        if (q.stage == QuizMatchStage.finale || (q.format == QuizFormat.parcours && q.inFinale)) FinaleLadder(q)
        else if (q.format == QuizFormat.parcours && !q.practice) LevelsLadder(q)
        if (voiceInRail(q)) VoiceCard(ui, act, q)
        ui.me?.let { Jokers(act, q, it) }
        val free = q.players.filter { it.padID == null }
        // In turns, one tablet can serve both players; in the party game everyone answers at once, on their own.
        if (ui.me == null && (ui.myPlayers.isEmpty() || q.format != QuizFormat.ensemble) && free.isNotEmpty()) Glass(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(say("Vous jouez ?"), style = QType.subtitle)
                free.forEach { p -> BigButton(say("C'est moi : ${p.name}"), null, Modifier.fillMaxWidth(), color = hexColor(p.colorHex)) { act.send(ClientMessage.quizClaim(p.id)) } }
            }
        }
        if (ui.isHost) HostTools(act, q)
    }
}

@Composable
private fun ScoreBoard(ui: QuizUi, q: QuizState) {
    Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                FormatIcon(q.format, 48.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(q.format.title, style = QType.subtitle, maxLines = 1)
                    (q.stage?.title ?: if (q.format == QuizFormat.ensemble) say("Manche ${q.round + 1}") else null)?.let { Text(it, style = QType.body.copy(fontSize = 18.sp, lineHeight = 22.sp), maxLines = 1) }
                }
            }
            val list = if (q.isMatch) q.matchPlayers else q.players
            val many = list.size > 4
            list.forEach { p ->
                val c = hexColor(p.colorHex)
                val active = p.id in q.currentPlayerIDs && q.format != QuizFormat.ensemble || p.id == ui.me
                val ink = if (active) Show.ink else Show.cream
                val score by animateIntAsState(q.scores[p.id] ?: 0, tween(700), label = "score")
                Row(Modifier.fillMaxWidth().height(if (many) 68.dp else 88.dp).clip(RoundedCornerShape(30.dp)).background(if (active) c else Show.raised).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        PlayerFace(p, if (many) 48.dp else 60.dp, color = if (active) Show.cream else c)
                        if ((q.isMatch && p.id == q.holderID) || (q.format == QuizFormat.duel && q.holdsTitle(p)))
                            Box(Modifier.align(Alignment.TopEnd).offset(8.dp, (-6).dp).size(30.dp).background(if (active) Show.ink else Show.butter, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(17.dp), tint = if (active) Show.butter else Show.ink) }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(p.name, style = QType.subtitle.copy(color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when {
                            q.isIsolated(p.id) -> say("dans la cabine")
                            q.guesses[p.id]?.locked == true -> say("a validé")
                            active -> say("sur scène")
                            else -> null
                        }?.let { Text(it, style = QType.body.copy(fontSize = 18.sp, lineHeight = 22.sp, color = ink.copy(alpha = 0.8f))) }
                    }
                    if (!q.practice) Text(points(score), style = QType.number.copy(fontSize = if (score >= 1000) 26.sp else 38.sp, color = ink))
                }
            }
            if (q.stage == QuizMatchStage.finale) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Show.score).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(say("Cagnotte"), Modifier.weight(1f), style = QType.subtitle.copy(color = Show.ink))
                Text("${points(q.finaleSecured ?: 0)} pts", style = QType.subtitle.copy(color = Show.ink))
            }
            var fresh by remember(q.event) { mutableStateOf(q.event != null && System.currentTimeMillis() + Clock.offsetMs - q.event.at < 5000) }
            LaunchedEffect(q.event) { if (fresh) { delay(5000); fresh = false } }
            if (fresh) q.event?.let { Text(say(it.text), Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Show.cream).padding(horizontal = 18.dp, vertical = 12.dp), style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.Bold)) }
        }
    }
}

/** The finale's five steps: each wider than the one below, like the arches. */
@Composable
private fun FinaleLadder(q: QuizState) {
    val values = if (q.format == QuizFormat.parcours) listOf(q.scores[q.currentPlayerIDs.firstOrNull()] ?: 0) else q.finaleValues.orEmpty()
    val step = q.finaleStep ?: 0
    val secured = q.finaleSecured ?: 0
    Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            values.withIndex().reversed().forEach { (i, v) ->
                val done = secured >= v && i < step
                val now = i == step
                Row(Modifier.fillMaxWidth(0.56f + 0.44f * (i + 1) / values.size).height(56.dp).clip(RoundedCornerShape(28.dp)).background(if (now) Show.butter else if (done) Show.mint else Show.raised).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(points(v), Modifier.weight(1f), style = QType.subtitle.copy(color = if (now || done) Show.ink else Show.cream), maxLines = 1)
                    if (done) Icon(Icons.Rounded.Check, null, Modifier.size(26.dp), tint = Show.ink) else if (now) Icon(Icons.Rounded.Star, null, Modifier.size(26.dp), tint = Show.ink)
                }
            }
        }
    }
}

@Composable
private fun LevelsLadder(q: QuizState) {
    Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.ladder.withIndex().reversed().forEach { (i, r) ->
                val now = i == q.levelIndex && !q.inFinale
                val c = when { r.right == true -> Show.mint; r.right == false -> Show.brick; now -> Show.butter; else -> Show.raised }
                val ink = if (c == Show.raised) Show.cream else Show.ink
                Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(c).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.level}", Modifier.width(56.dp), style = QType.subtitle.copy(color = ink))
                    Text(r.theme.orEmpty(), Modifier.weight(1f), style = QType.body.copy(fontSize = 18.sp, color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    when { r.right == true -> Icons.Rounded.Check; r.right == false -> Icons.Rounded.Close; now -> Icons.Rounded.Star; else -> null }?.let { Icon(it, null, Modifier.size(26.dp), tint = ink) }
                }
            }
        }
    }
}

@Composable
private fun VoiceCard(ui: QuizUi, act: QuizAct, q: QuizState) {
    val v = (q.voiceVolume ?: ui.settings.originalVoice).toFloat()
    var shown by remember { mutableFloatStateOf(v) }
    LaunchedEffect(v) { shown = v }
    Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row { Text(say("Voix d'origine"), Modifier.weight(1f), style = QType.subtitle, maxLines = 1); Text("${(shown * 100).roundToInt()} %", style = QType.subtitle) }
            ShowSlider(v, height = 56.dp, step = 0.05f, label = say("Voix d'origine"), onMove = { shown = it }) { act.send(ClientMessage.quizVoice((it * 20).roundToInt() / 20.0)) }
        }
    }
}

@Composable
private fun JokerToken(k: QuizJokerKind, n: Int, enabled: Boolean, size: Dp = 92.dp, onClick: () -> Unit) {
    val c = when (k) { QuizJokerKind.deuxMots -> Show.mint; QuizJokerKind.initiales -> Show.lilac; QuizJokerKind.reecoute -> Show.butter }
    Box(Modifier.size(size).press(enabled, depth = 0.84f, onClick = onClick)) {
        Box(Modifier.fillMaxSize().background(if (n > 0) c else Show.raised, Forms.clover), contentAlignment = Alignment.Center) { Icon(k.icon, k.title, Modifier.size(size * 0.42f).alpha(if (enabled || n == 0) 1f else 0.6f), tint = if (n > 0) Show.ink else Show.muted) }
        Box(Modifier.align(Alignment.BottomEnd).size(size * 0.36f).clip(CircleShape).background(Show.cream), contentAlignment = Alignment.Center) {
            Text(if (n >= QuizJokerCounts.UNLIMITED) "∞" else "$n", color = Show.ink, fontWeight = FontWeight.Black, fontSize = 18.sp)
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
            Text(say("Jokers"), style = QType.subtitle)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                kinds.forEach { k ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        JokerToken(k, left[k], left[k] > 0 && open) { act.send(ClientMessage.quizJoker(k, me)) }
                        Spacer(Modifier.height(8.dp))
                        Text(k.title, style = QType.body.copy(fontSize = 18.sp, color = Show.cream), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HostTools(act: QuizAct, q: QuizState) {
    var ending by remember { mutableStateOf(false) }
    if (ending) AskDialog(say("Finir la partie ?"), say("Les scores s'arrêtent là."), say("Finir"), Icons.Rounded.Stop, Show.brick, { ending = false }) { act.send(ClientMessage.quizControl(QuizCommand.end)) }
    Glass(Modifier.fillMaxWidth(), padding = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RoundControl(if (q.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (q.paused) say("Reprendre") else say("Pause"), color = if (q.paused) Show.butter else Show.raised) {
                    act.send(ClientMessage.quizControl(if (q.paused) QuizCommand.resume else QuizCommand.pause))
                }
                RoundControl(Icons.Rounded.SkipNext, say("Suivant")) { act.send(ClientMessage.quizControl(QuizCommand.next)) }
                RoundControl(Icons.Rounded.FastForward, say("Passer")) { act.send(ClientMessage.quizControl(QuizCommand.skip)) }
                RoundControl(Icons.Rounded.Stop, say("Fin"), color = Show.brick) { ending = true }
            }
            if (q.phase.isAnswering) SoftButton(say("Tout valider"), Icons.Rounded.Lock, Modifier.fillMaxWidth(), height = 60.dp) { act.send(ClientMessage.quizLock()) }
            if (q.verdicts != null) {
                Text(say("Arbitre : touchez un mot pour changer son verdict"), style = QType.body.copy(fontSize = 20.sp))
                val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
                ids.forEach { id ->
                    Text(q.player(id)?.name.orEmpty(), style = QType.body.copy(color = Show.cream, fontWeight = FontWeight.Bold))
                    val v = q.verdicts[id].orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.guesses[id]?.words.orEmpty().forEachIndexed { i, w ->
                            val ok = v.getOrNull(i) == true
                            Text(w.ifEmpty { "—" }, Modifier.height(56.dp).clip(RoundedCornerShape(50)).background(if (ok) Show.right else Show.wrong)
                                .clickable { act.send(ClientMessage.quizOverride(id, i, !ok)) }.padding(horizontal = 18.dp, vertical = 12.dp), color = Show.ink, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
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
    val p = q.player(playerID)
    val c = p?.let { hexColor(it.colorHex) } ?: Show.lilac
    Box(Modifier.fillMaxSize().background(Show.night).clickable(remember { MutableInteractionSource() }, null) {}.padding(24.dp)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(56.dp)).background(c).drawBehind { arches(true, Offset(size.width, size.height), 0.8f, listOf(Show.cream, Show.night, Show.butter, Show.lilac).filter { it != c }) }.padding(if (isWide) 48.dp else 24.dp)) {
            Column(Modifier.fillMaxWidth(if (isWide) 0.62f else 1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Headphones, null, Modifier.size(56.dp), tint = Show.ink)
                    Text(say("  ${p?.name.orEmpty()}, dans la cabine"), style = QType.subtitle.copy(color = Show.ink))
                }
                Text(say("Ne regardez pas"), style = (if (isWide) QType.display else QType.headline).copy(color = Show.ink))
                Text(say("Mettez le casque et détournez les yeux : vous chanterez la même chanson juste après. Le son et les paroles sont cachés."), style = QType.body.copy(fontSize = 24.sp, lineHeight = 32.sp, color = Show.ink))
                Spacer(Modifier.weight(1f))
                q.currentPlayerIDs.mapNotNull { q.player(it) }.firstOrNull { it.padID == null || it.padID == ui.myPadID }?.let { other ->
                    BigButton(say("${other.name} prend la tablette"), Icons.Rounded.Mic, height = 84.dp, color = Show.ink) { act.send(ClientMessage.quizClaim(other.id)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HoldRing(104.dp, hold = true, done = false, color = Show.cream, millis = 1200, onDone = peek) { Icon(Icons.Rounded.Visibility, null, Modifier.size(40.dp), tint = Show.ink) }
                    Text(say("  Maintenir pour revenir"), style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.Bold))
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
    val ranked = q.ranking
    val winners = q.winnerIDs.orEmpty()
    val lead = ranked.firstOrNull()?.takeIf { q.practice || it.id in winners }
    Panes(wide, main = {
        Column(Modifier.fillMaxSize()) {
            Header(say("Résultats · ${q.format.title}"), q.title?.let(::say) ?: (if (winners.size > 1) say("Égalité !") else null) ?: lead?.let { if (q.practice) say("Bien chanté, ${it.name} !") else say("${it.name} gagne !") } ?: say("Partie terminée"),
                color = lead?.let { hexColor(it.colorHex) } ?: Show.cream)
            Spacer(Modifier.height(16.dp))
            // The podium: second, first, third.
            val order = listOfNotNull(ranked.getOrNull(1), ranked.getOrNull(0), ranked.getOrNull(2))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
                order.forEach { p ->
                    val place = ranked.indexOf(p)
                    val c = hexColor(p.colorHex)
                    val rise by animateFloatAsState(if (shown) 1f else 0f, spring(0.55f, 140f), label = "rise")
                    val score by animateIntAsState(if (shown) q.scores[p.id] ?: 0 else 0, tween(1100, delayMillis = 150 + place * 120), label = "s")
                    val block = when (place) { 0 -> 0.46f; 1 -> 0.32f; else -> 0.22f }
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        PlayerFace(p, if (place == 0) 136.dp else 100.dp)
                        Text(p.name, Modifier.padding(top = 10.dp), style = QType.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!q.practice) Text(points(score), style = QType.headline.copy(color = Show.score, fontSize = if (score >= 1000) 36.sp else 50.sp), maxLines = 1)
                        Box(Modifier.padding(top = 10.dp).fillMaxWidth().fillMaxHeight(block).graphicsLayer { scaleY = rise; transformOrigin = TransformOrigin(0.5f, 1f) }.clip(RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp)).background(c), contentAlignment = Alignment.TopCenter) {
                            Text("${place + 1}", Modifier.padding(top = 8.dp), style = QType.display.copy(color = Show.ink))
                        }
                    }
                }
            }
        }
    }, side = {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (q.isMatch || q.format == QuizFormat.duel) q.champion?.let { c ->
                    Glass(Modifier.fillMaxWidth(), Show.butter, 22.dp) {
                        Column {
                            Text(say("Tenant du titre"), style = QType.body.copy(color = Show.ink))
                            Text(c.name, style = QType.title.copy(color = Show.ink))
                            Text(say("${c.streak} victoire${if (c.streak > 1) "s" else ""} · cagnotte ${points(c.cagnotte ?: 0)} pts"), style = QType.body.copy(color = Show.ink))
                            if (q.stage == QuizMatchStage.finale) Text(say("Finale : ${points(q.finaleSecured ?: 0)} pts gagnés"), style = QType.body.copy(color = Show.ink, fontWeight = FontWeight.Bold))
                        }
                    }
                }
                Glass(Modifier.fillMaxWidth(), padding = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(say("Classement"), style = QType.subtitle)
                        ranked.forEachIndexed { i, p ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${i + 1}", Modifier.width(36.dp), style = QType.subtitle.copy(color = Show.muted))
                                PlayerFace(p, 48.dp)
                                Text(p.name, Modifier.weight(1f).padding(start = 12.dp), style = QType.subtitle, maxLines = 1)
                                if (!q.practice) Text(points(q.scores[p.id] ?: 0), style = QType.subtitle)
                            }
                        }
                    }
                }
                ui.stats?.let { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigStat("${(s.wordAccuracy * 100).roundToInt()} %", say("mots justes"), Modifier.weight(1f), Show.panel)
                        BigStat("${(s.roundAccuracy * 100).roundToInt()} %", "manches", Modifier.weight(1f), Show.panel)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigStat("${s.longestStreak}", say("meilleure série"), Modifier.weight(1f), Show.panel)
                        BigStat(s.averageSecondsToLock?.let { "%.1f s".format(it) } ?: "${s.jokersUsed}", if (s.averageSecondsToLock != null) say("pour valider") else "jokers", Modifier.weight(1f), Show.panel)
                    }
                }
                if (q.challengeAvailable == true && ui.isHost)
                    SoftButton(say("Défier ${q.champion?.name.orEmpty()} en duel"), Icons.Rounded.People, Modifier.fillMaxWidth(), height = 64.dp) { act.send(ClientMessage.quizControl(QuizCommand.next)) }
            }
            BigButton(say("Nouvelle partie"), Icons.Rounded.Replay, Modifier.fillMaxWidth(), height = 88.dp, onClick = newGame)
            if (ui.canControl) SoftButton(say("Retour au karaoké"), Icons.Rounded.Mic, Modifier.fillMaxWidth(), height = 60.dp) { act.setMode(AppMode.karaoke) }
        }
    })
}

// MARK: Full-screen shows

/** The round's result over the whole screen: the set in full colour for a win, a calm one otherwise. */
@Composable
private fun OutcomeShow(q: QuizState) {
    val t = rememberAge(q.phaseStartedAt)
    val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
    val bell = q.bellRang == true
    val winners = ids.filter { id -> bell || q.verdicts?.get(id)?.let { v -> v.isNotEmpty() && v.all { it } } == true }
    val win = winners.isNotEmpty()
    val who = q.player(q.currentPlayerIDs.firstOrNull())?.name.orEmpty()
    val colors = winners.mapNotNull { q.player(it) }.map { hexColor(it.colorHex) }
    val head = when {
        bell -> say("$who passe devant !")
        q.stage == QuizMatchStage.common -> if (win) say("Ligne juste !") else say("Arrêt sur ce mot")
        q.stage == QuizMatchStage.finale -> if (win) say("Palier franchi !") else say("La finale s'arrête là")
        q.format == QuizFormat.parcours && q.inFinale -> if (win) say("Légende !") else say("Divisé par deux…")
        else -> if (win) (if (q.format == QuizFormat.ensemble) say("Bravo !") else say("C'est la suite !")) else say("Pas tout à fait…")
    }
    val wide = isWide
    Box(Modifier.fillMaxSize().background(Show.night).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        if (win) {
            QuizCelebration({ t.value }, colors)
            ScoreShowEffects({ t.value + 1.2 }, "${q.gameID}-${q.round}", if (q.stage == QuizMatchStage.finale || q.inFinale) ScoreShow.Tier.Legend else ScoreShow.Tier.Fireworks, colors + festive, true, { Offset(0.5f, 0.4f) }, paperOnly = true)
        }
        Column(Modifier.fillMaxWidth().padding(QSpace.margin), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Text(head, Modifier.flipIn(t).clip(RoundedCornerShape(64.dp)).background(if (win) Show.butter else Show.raised).padding(horizontal = 44.dp, vertical = 18.dp),
                style = QType.display.copy(fontSize = if (wide) 84.sp else 40.sp, lineHeight = if (wide) 92.sp else 46.sp, color = if (win) Show.ink else Show.cream), textAlign = TextAlign.Center)
            Box(Modifier.fillMaxWidth().graphicsLayer { val a = ScoreShow.appear(t.value, 0.35, 0.4).toFloat(); alpha = a; translationY = (1 - a) * 60f }) {
                if (q.blank != null && q.format != QuizFormat.ensemble) q.currentPlayerIDs.firstOrNull()?.let { SlotGrid(q, q.blank, it, editable = false, height = 112.dp) {} }
                else q.expectedWords?.let { Text(it.joinToString(" "), Modifier.fillMaxWidth(), style = QType.title, textAlign = TextAlign.Center) }
            }
            Row(Modifier.graphicsLayer { val b = ScoreShow.pop(t.value, 0.7).toFloat(); alpha = b.coerceIn(0f, 1f); scaleX = b; scaleY = b }, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (q.stage == QuizMatchStage.finale) Text(say("Cagnotte ${points(q.finaleSecured ?: 0)} pts"), Modifier.clip(RoundedCornerShape(50)).background(Show.score).padding(horizontal = 32.dp, vertical = 14.dp), style = QType.title.copy(color = Show.ink))
                q.roundPoints?.forEach { (id, p) ->
                    if (p != 0) q.player(id)?.let { pl ->
                        Text("${pl.name}  ${if (p > 0) "+${points(p)}" else "$p"}", Modifier.clip(RoundedCornerShape(50)).background(if (p > 0) hexColor(pl.colorHex) else Show.wrong).padding(horizontal = 32.dp, vertical = 14.dp), style = QType.title.copy(color = Show.ink))
                    }
                }
            }
        }
    }
}

/** The final score over the whole screen, before the results. Tap to skip. */
@Composable
private fun GameOverShow(q: QuizState, t: State<Double>, skip: () -> Unit) {
    val winners = q.winnerIDs.orEmpty().mapNotNull { q.player(it) }
    val top = q.players.maxOfOrNull { q.scores[it.id] ?: 0 } ?: 0
    val lead = winners.firstOrNull() ?: q.players.filter { (q.scores[it.id] ?: 0) == top }.singleOrNull()?.takeIf { top > 0 }
    val finale = q.isMatch && q.stage == QuizMatchStage.finale
    val total = if (finale) q.finaleSecured ?: 0 else lead?.let { q.scores[it.id] ?: 0 } ?: 0
    val count by remember(total) { derivedStateOf { (total * ScoreShow.easeOut((t.value - 0.6) / 1.6)).roundToInt() } }
    val colors = winners.map { hexColor(it.colorHex) }
    val c = lead?.let { hexColor(it.colorHex) } ?: Show.lilac
    val wide = isWide
    Box(Modifier.fillMaxSize().background(Show.night).clickable(remember { MutableInteractionSource() }, null) { skip() }, contentAlignment = Alignment.Center) {
        QuizCelebration({ t.value }, colors)
        if (!q.practice && total > 0) ScoreShowEffects({ t.value }, q.gameID, if (q.title != null) ScoreShow.Tier.Legend else ScoreShow.Tier.Fireworks, colors + festive, true, { Offset(0.5f, 0.42f) }, paperOnly = true)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(if (wide) 440.dp else 260.dp).flipIn(t, 0.2).background(c, Forms.cookie12), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (lead != null) Box(Modifier.size(if (wide) 104.dp else 64.dp).clip(CircleShape).background(Show.cream), contentAlignment = Alignment.Center) { Text(lead.emoji ?: lead.name.take(1), fontSize = if (wide) 50.sp else 30.sp, fontWeight = FontWeight.Black, color = Show.ink) }
                    if (!q.practice) Text(points(count), style = QType.display.copy(fontSize = (if (total >= 1000) 76 else 130).let { if (wide) it else it / 2 }.sp, lineHeight = (if (total >= 1000) 84 else 138).let { if (wide) it else it / 2 }.sp, color = Show.ink))
                }
            }
            Text(when { lead != null -> if (winners.size > 1) winners.joinToString(" & ") { it.name } else lead.name; q.players.size > 1 && top > 0 -> say("Égalité !"); else -> say("Partie terminée") }, Modifier.clip(RoundedCornerShape(50)).background(Show.cream).padding(horizontal = 40.dp, vertical = 10.dp), style = QType.headline.copy(color = Show.ink), textAlign = TextAlign.Center)
            if (finale) Text(say("points gagnés pour la cagnotte"), Modifier.clip(RoundedCornerShape(50)).background(Show.night).padding(horizontal = 24.dp, vertical = 8.dp), style = QType.body.copy(color = Show.cream))
            q.title?.let { Text(say(it), Modifier.clip(RoundedCornerShape(50)).background(Show.butter).padding(horizontal = 28.dp, vertical = 10.dp), style = QType.title.copy(color = Show.ink)) }
            Text(say("Touchez pour voir les résultats"), Modifier.graphicsLayer { alpha = ScoreShow.appear(t.value, 2.0).toFloat() }.clip(RoundedCornerShape(50)).background(Show.night).padding(horizontal = 24.dp, vertical = 8.dp), style = QType.body)
        }
    }
}
