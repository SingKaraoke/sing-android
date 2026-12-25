package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.protocol.*
import io.github.yohann69.sing.say
import io.github.yohann69.sing.watch
import kotlinx.coroutines.delay
import kotlin.math.ceil

// MARK: Names

val ShowKind.title get() = when (this) { ShowKind.relay -> say("Le Relais"); ShowKind.battle -> say("Battle"); ShowKind.blind -> say("Blind test"); ShowKind.evening -> say("Le Grand Show") }
val ShowKind.rule get() = when (this) {
    ShowKind.relay -> say("Une chanson passe de voix en voix, par surprise. Ne casse pas la chaîne.")
    ShowKind.battle -> say("Tout le monde chante en même temps, chacun à son micro. Le classement bouge en direct.")
    ShowKind.blind -> say("Reconnais la chanson avant les autres. Un téléphone suffit pour jouer.")
    ShowKind.evening -> say("Toute la soirée en équipes : les jeux s'enchaînent, un seul tableau, une finale.")
}
val ShowKind.icon: ImageVector get() = when (this) { ShowKind.relay -> Icons.Rounded.SwapHoriz; ShowKind.battle -> Icons.Rounded.SportsKabaddi; ShowKind.blind -> Icons.Rounded.Hearing; ShowKind.evening -> Icons.Rounded.TheaterComedy }
val ShowKind.color: Color get() = when (this) { ShowKind.relay -> Show.tangerine; ShowKind.battle -> Show.butter; ShowKind.blind -> Show.lilac; ShowKind.evening -> Show.mint }

val ShowSegmentKind.title get() = when (this) { ShowSegmentKind.battle -> say("Battle"); ShowSegmentKind.relay -> say("Le Relais"); ShowSegmentKind.blind -> say("Blind test"); ShowSegmentKind.ensemble -> say("La Suite !"); ShowSegmentKind.solo -> say("Solo") }
val ShowSegmentKind.rule get() = when (this) {
    ShowSegmentKind.battle -> say("Tous ensemble sur la même chanson : 10 000 points à prendre.")
    ShowSegmentKind.relay -> say("Ton écran s'allume trois secondes avant ton tour.")
    ShowSegmentKind.blind -> say("Réponds vite : les points fondent.")
    ShowSegmentKind.ensemble -> say("Chantez la suite des paroles, chacun en secret.")
    ShowSegmentKind.solo -> say("Un chanteur, son équipe derrière lui.")
}
val ShowSegmentKind.icon: ImageVector get() = when (this) { ShowSegmentKind.battle -> ShowKind.battle.icon; ShowSegmentKind.relay -> ShowKind.relay.icon; ShowSegmentKind.blind -> ShowKind.blind.icon; ShowSegmentKind.ensemble -> Icons.Rounded.Quiz; ShowSegmentKind.solo -> Icons.Rounded.Mic }
val ShowSegmentKind.color: Color get() = when (this) { ShowSegmentKind.battle -> Show.butter; ShowSegmentKind.relay -> Show.tangerine; ShowSegmentKind.blind -> Show.lilac; ShowSegmentKind.ensemble -> Show.cream; ShowSegmentKind.solo -> Show.mint }

val BlindKind.title get() = when (this) { BlindKind.layers -> say("Couche par couche"); BlindKind.riff -> say("Le riff"); BlindKind.intro -> say("L'intro"); BlindKind.helium -> say("Voix de souris"); BlindKind.missingWords -> say("Mots manquants") }
val BlindKind.icon: ImageVector get() = when (this) { BlindKind.layers -> Icons.Rounded.Layers; BlindKind.riff -> Icons.Rounded.MusicNote; BlindKind.intro -> Icons.Rounded.HourglassTop; BlindKind.helium -> Icons.Rounded.KeyboardDoubleArrowUp; BlindKind.missingWords -> Icons.Rounded.TextFields }

/** The four answers keep their colour and letter on every screen. */
private val answerColors = listOf(Show.butter, Show.mint, Show.lilac, Show.tangerine)
private val letters = listOf("A", "B", "C", "D")
private val layerNames get() = listOf(say("Batterie") to Icons.Rounded.Album, say("Basse") to Icons.Rounded.GraphicEq, say("Instruments") to Icons.Rounded.Piano, say("Voix") to Icons.Rounded.Mic)

// MARK: Model

/** Everything the show's screens draw, read from the view model or made up for the screenshot tests. */
data class ShowUi(
    val show: ShowState? = null,
    val settings: ShowSettings = ShowSettings(),
    val singers: List<Singer> = emptyList(),
    val mySinger: Long? = null,
    val myPadID: String? = null,
    val canControl: Boolean = true,
    val isHost: Boolean = true,
    val resumable: Boolean = false,
    val library: ShowLibrary? = null,
    val lyrics: Lyrics? = null,
    val scores: ShowScores? = null,
    val micOn: Boolean = false,
) {
    /** The players this device holds; several when it is passed from hand to hand. */
    val mine: List<ShowPlayer> get() = show?.players.orEmpty().filter { it.padID != null && it.padID == myPadID }
}

class ShowAct(
    val send: (String) -> Unit = {},
    val position: () -> Double = { 0.0 },
    val search: suspend (String) -> List<SongSummary> = { emptyList() },
    val artwork: (Long) -> String? = { null },
    val toggleMic: () -> Unit = {},
    /** Now, on the Mac's clock. */
    val now: () -> Double = { System.currentTimeMillis().toDouble() + Clock.offsetMs },
)

/** What a right answer is worth now; it runs down by itself between two states. */
fun ShowState.blindValue(now: Double, s: ShowSettings): Int {
    val b = blind ?: return 0
    val end = timerEndsAt
    if (b.layer != null || phase != ShowPhase.question || paused || end == null) return b.value
    val k = (1 - (end - now) / 1000 / s.answerSeconds).coerceIn(0.0, 1.0)
    return Math.round((1000 - 800 * k) / 10).toInt() * 10
}

/** A value read again a few times a second, only by what shows it. */
@Composable
private fun <T> ticking(every: Long = 100, read: () -> T): T {
    val now by rememberUpdatedState(read)
    var v by remember { mutableStateOf(read()) }
    LaunchedEffect(Unit) { while (true) { v = now(); delay(every) } }
    return v
}

// MARK: Main

@Composable
fun ShowMain(vm: PadViewModel) {
    val show = vm.watch { it.show }
    val singers = vm.watch { it.singers }
    val rules = vm.watch { it.settings.show }
    val resumable = vm.watch { it.showResumable == true }
    val me by vm.singerId.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val scores by vm.showScores.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    var library by remember { mutableStateOf<ShowLibrary?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val idle = show == null || show.phase == ShowPhase.gameOver
    LaunchedEffect(idle) { if (idle) library = vm.showLibrary() }
    val ui = ShowUi(show, rules, singers, me, vm.myPadID, vm.canControlLive, vm.isHost, resumable, library, lyrics, scores, micOn)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val askMic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.showMicOn() }
    fun mic() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.showMicOn()
        else askMic.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    // This singer's place is taken without asking, and the mic goes on once per game that is sung.
    LaunchedEffect(show?.gameID, show?.phase, me) {
        val s = show ?: return@LaunchedEffect
        if (s.phase == ShowPhase.lobby || s.phase == ShowPhase.scoreboard) s.players.firstOrNull { it.singerID == me && it.padID == null }?.let { vm.quiz(ClientMessage.showJoin(playerID = it.id)) }
    }
    LaunchedEffect(show?.gameID, ui.mine.isNotEmpty()) { if (show != null && show.kind != ShowKind.blind && show.phase != ShowPhase.gameOver && ui.mine.isNotEmpty()) mic() }
    val act = remember(vm) {
        ShowAct(send = { vm.quiz(it) }, position = vm::songSeconds, artwork = { vm.client?.artworkUrl(it) },
            search = { q -> runCatching { vm.client?.search(q, readyOnly = true)?.songs }.getOrNull().orEmpty() }, toggleMic = { if (vm.phoneMicOn.value) vm.togglePhoneMic() else mic() })
    }
    val nav = listOf(NavItem("game", say("Jouer"), Icons.Rounded.TheaterComedy, Show.mint), NavItem("settings", say("Réglages"), Icons.Rounded.Settings, Show.cream))
    ShowBackdrop(corner = Offset(0f, 1f))
    ShowFrame(vm, AppMode.show, nav, if (settings) "settings" else "game", { settings = it == "settings" }, { picking = true }) {
        ShowScreens(ui, act)
        AnimatedVisibility(settings, enter = slideInVertically(spring(0.85f, 400f)) { it / 6 } + fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            BackHandler { settings = false }
            SingTheme(Room.Settings) { Box(Modifier.fillMaxSize().background(Show.night)) { SettingsScreen(vm, showFirst = true, close = { settings = false }, openPanel = null) } }
        }
    }
    RelayTakeover(ui, act)
    if (picking) SingerPicker(vm) { picking = false }
}

/** The game on this device, whatever its phase. */
@Composable
fun ShowScreens(ui: ShowUi, act: ShowAct, startKind: ShowKind? = null) {
    var homeAfter by rememberSaveable { mutableStateOf<String?>(null) }
    val s = ui.show?.takeIf { !it.suspended && it.phase != ShowPhase.suspended && !(it.phase == ShowPhase.gameOver && homeAfter == it.gameID) }
    val key = when {
        s == null -> "home"
        s.phase == ShowPhase.question || s.phase == ShowPhase.buzzed -> "question"
        s.phase == ShowPhase.title || s.phase == ShowPhase.countdown -> "title"
        s.phase == ShowPhase.singOffer || s.phase == ShowPhase.singNext -> "sing"
        else -> s.phase.name
    }
    val wide = isWide
    AnimatedContent(key, Modifier.fillMaxSize().padding(if (wide) 24.dp else 16.dp), transitionSpec = { (fadeIn(tween(220)) + slideInVertically(spring(0.8f, 340f)) { it / 14 }) togetherWith fadeOut(tween(130)) }, label = "show") { k ->
        if (k == "home" || s == null) { ShowHome(ui, act, wide, startKind); return@AnimatedContent }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (k) {
                    "lobby" -> Lobby(ui, act, s, wide)
                    "title" -> Title(ui, act, s, wide)
                    "singing" -> Singing(ui, act, s, wide)
                    "question" -> Question(ui, act, s, wide)
                    "reveal" -> Reveal(ui, act, s, wide)
                    "sing" -> SingNext(ui, act, s)
                    "scoreboard" -> Scoreboard(ui, act, s, wide)
                    "ceremony" -> Ceremony(s, wide)
                    "gameOver" -> Podium(s, s.evening?.board ?: s.board, s.kind.title, wide)
                    else -> Podium(s, if (s.segment == ShowSegmentKind.solo) s.ranking.filter { it.id in s.singers } else s.board, s.segment.title, wide)
                }
            }
            if (s.phase == ShowPhase.gameOver) BigButton(say("Rejouer"), Icons.Rounded.Replay, Modifier.fillMaxWidth(), color = Show.mint) { homeAfter = s.gameID }
            else if (ui.canControl) HostBar(ui, act, s)
        }
    }
}

// MARK: Pieces

@Composable
private fun ShowFace(p: ShowPlayer, size: Dp, modifier: Modifier = Modifier) = Face(p.name, p.emoji, hexColor(p.colorHex), size, modifier, p.singerID ?: p.id.hashCode().toLong())

@Composable
private fun Countdown(end: Double?, act: ShowAct, color: Color = Show.butter, size: Int = 60) {
    if (end == null) return
    Text("${ticking(200) { ceil((end - act.now()) / 1000).toInt().coerceAtLeast(0) }}", style = QType.display.copy(fontSize = size.sp, lineHeight = (size * 1.05f).sp, color = color))
}

@Composable
private fun RankRow(r: ShowRank, top: Int, big: Boolean, me: Boolean = false) {
    val c = hexColor(r.colorHex)
    val w by animateFloatAsState((r.points.toFloat() / top.coerceAtLeast(1)).coerceIn(0f, 1f), spring(0.8f, 200f), label = "bar")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (me) Show.raised else Show.panel).padding(horizontal = 18.dp, vertical = if (big) 14.dp else 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${r.place}", Modifier.width(38.dp), style = (if (big) QType.title else QType.subtitle).copy(color = c))
            Text(say(r.name), Modifier.weight(1f), style = if (big) QType.subtitle else QType.body.copy(color = Show.cream), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(points(r.points), style = if (big) QType.title else QType.subtitle)
        }
        FlatBar({ w }, Modifier.padding(top = 6.dp), 10.dp, c)
    }
}

@Composable
private fun Ranking(list: List<ShowRank>, top: Int, mine: Set<String>, modifier: Modifier = Modifier, big: Int = 0) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) { list.forEachIndexed { i, r -> key(r.id) { RankRow(r, top, i < big, r.id in mine) } } }

/** What a host can always do, and the programme's own buttons in the scoreboard. */
@Composable
private fun HostBar(ui: ShowUi, act: ShowAct, s: ShowState) {
    var ending by remember { mutableStateOf(false) }
    fun go(c: ShowCommand) = act.send(ClientMessage.showControl(c))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val waits = s.phase in listOf(ShowPhase.title, ShowPhase.results, ShowPhase.scoreboard, ShowPhase.ceremony, ShowPhase.reveal)
        if (s.phase == ShowPhase.lobby) BigButton(say("Commencer"), Icons.Rounded.PlayArrow, Modifier.weight(1f), color = Show.tangerine) { go(ShowCommand.start) }
        else if (waits) BigButton(say("Suivant"), Icons.Rounded.SkipNext, Modifier.weight(1f), color = s.segment.color) { go(ShowCommand.next) }
        else if (ui.isHost && s.phase == ShowPhase.buzzed && s.blind?.aloud == true) {
            BigButton(say("Juste"), Icons.Rounded.Check, Modifier.weight(1f), color = Show.right) { act.send(ClientMessage.showJudge(true)) }
            BigButton(say("Faux"), Icons.Rounded.Close, Modifier.weight(1f), color = Show.wrong) { act.send(ClientMessage.showJudge(false)) }
        } else Spacer(Modifier.weight(1f))
        if (ui.isHost && s.phase != ShowPhase.lobby) {
            RoundButton(if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (s.paused) say("Reprendre") else say("Pause"), size = 60.dp) { go(if (s.paused) ShowCommand.resume else ShowCommand.pause) }
            if (!waits) RoundButton(Icons.Rounded.SkipNext, say("Passer"), size = 60.dp) { go(ShowCommand.skip) }
            if (s.phase != ShowPhase.scoreboard && s.phase != ShowPhase.ceremony) RoundButton(Icons.Rounded.Replay, say("Recommencer"), size = 60.dp) { go(ShowCommand.replay) }
        }
        if (ui.isHost) RoundButton(Icons.Rounded.Stop, say("Terminer"), size = 60.dp) { ending = true }
    }
    if (ending) AskDialog(say("Terminer la partie ?"), null, say("Terminer"), Icons.Rounded.Stop, Show.brick, { ending = false }) { go(ShowCommand.end) }
}

// MARK: Home

@Composable
private fun ShowHome(ui: ShowUi, act: ShowAct, wide: Boolean, startKind: ShowKind?) {
    var kind by rememberSaveable { mutableStateOf(startKind) }
    BackHandler(kind != null) { kind = null }
    AnimatedContent(kind, transitionSpec = { (fadeIn(tween(220)) + slideInHorizontally(spring(0.85f, 280f)) { if (targetState != null) it / 6 else -it / 6 }) togetherWith fadeOut(tween(130)) }, label = "home") { k ->
        if (k != null) Setup(ui, act, k, wide) { kind = null } else Kinds(ui, act, wide) { kind = it }
    }
}

@Composable
private fun Kinds(ui: ShowUi, act: ShowAct, wide: Boolean, pick: (ShowKind) -> Unit) {
    val card = @Composable { k: ShowKind, m: Modifier ->
        Box(m.press(depth = 0.98f) { pick(k) }.clip(RoundedCornerShape(44.dp)).background(k.color).drawBehind {
            if (wide) arches(true, Offset(size.width, size.height * 1.05f), 0.5f, listOf(Show.cream, k.color, Show.ink, k.color))
        }.padding(if (wide) 28.dp else 20.dp)) {
            Column(Modifier.align(Alignment.TopStart)) {
                Box(Modifier.size(if (wide) 72.dp else 52.dp).background(Show.ink, Forms.cookie12), contentAlignment = Alignment.Center) { Icon(k.icon, null, Modifier.size(if (wide) 38.dp else 28.dp), tint = k.color) }
                Text(k.title, Modifier.padding(top = 14.dp), style = (if (wide) QType.headline else QType.title).copy(color = Show.ink), maxLines = 1)
                Text(k.rule, Modifier.widthIn(max = 420.dp).padding(top = 4.dp), style = QType.body.copy(color = Show.ink))
            }
        }
    }
    Column(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.verticalScroll(rememberScrollState())), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(say("Le Grand Show"), style = if (wide) QType.display.copy(fontSize = 58.sp, lineHeight = 64.sp) else QType.headline)
        if (ui.resumable) Glass(Modifier.fillMaxWidth(), Show.cream, 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(say("Une partie est en pause"), Modifier.weight(1f).padding(horizontal = 12.dp), style = QType.subtitle.copy(color = Show.ink))
                BigButton(say("Reprendre"), Icons.Rounded.PlayArrow, height = 60.dp, color = Show.tangerine, enabled = ui.canControl) { act.send(ClientMessage.showResume()) }
            }
        }
        if (wide) ShowKind.entries.chunked(2).forEach { two -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) { two.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) } } }
        else ShowKind.entries.forEach { card(it, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Setup(ui: ShowUi, act: ShowAct, kind: ShowKind, wide: Boolean, back: () -> Unit) {
    var picked by rememberSaveable { mutableStateOf(listOfNotNull(ui.mySinger?.takeIf { m -> ui.singers.any { it.id == m } })) }
    var count by rememberSaveable { mutableIntStateOf(if (kind == ShowKind.evening) 2 else 0) }
    var teamOf by remember { mutableStateOf(mapOf<Long, String>()) }
    var elimination by rememberSaveable { mutableStateOf(ui.settings.relayElimination) }
    var kinds by remember { mutableStateOf(BlindKind.entries.filter { it.name in ui.settings.blindKinds }.ifEmpty { BlindKind.entries }.toSet()) }
    var answer by rememberSaveable { mutableStateOf(ui.settings.blindAnswer) }
    var questions by rememberSaveable { mutableIntStateOf(ui.settings.blindQuestions) }
    var minutes by rememberSaveable { mutableIntStateOf(ui.settings.eveningMinutes) }
    var song by remember { mutableStateOf<SongSummary?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SongSummary>()) }
    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250); results = act.search(query).filter { it.readiness == Readiness.ready && (it.lyricsKind ?: LyricsKind.plain) >= LyricsKind.line }.take(4)
    }
    val teams = ShowTeam.presets.take(count)
    val need = when { kind == ShowKind.blind -> 1; kind == ShowKind.relay && elimination -> 3; else -> 2 }
    val ready = ui.canControl && picked.size >= need && (kind != ShowKind.blind || kinds.isNotEmpty())
    // Off, on, then each team in turn.
    fun tap(id: Long) {
        if (id !in picked) { if (picked.size < 20) picked = picked + id; return }
        val i = teams.indexOfFirst { it.id == teamOf[id] } + 1
        if (i < teams.size) teamOf = teamOf + (id to teams[i].id) else { teamOf = teamOf - id; picked = picked - id }
    }
    fun start() {
        val people = picked.mapNotNull { id -> ui.singers.firstOrNull { it.id == id } }.map { s ->
            ShowPlayer(java.util.UUID.randomUUID().toString(), s.name, s.emoji, s.colorHex, s.id, if (s.id == ui.mySinger) ui.myPadID else null, teamID = teamOf[s.id]?.takeIf { t -> teams.any { it.id == t } })
        }
        act.send(ClientMessage.showStart(ShowSetup(kind, people, teams, songID = song?.id?.takeIf { kind == ShowKind.relay || kind == ShowKind.battle }, elimination = elimination.takeIf { kind == ShowKind.relay },
            blindKinds = BlindKind.entries.filter { it in kinds }.takeIf { kind == ShowKind.blind }, questions = questions.takeIf { kind == ShowKind.blind },
            answer = answer.takeIf { kind == ShowKind.blind || kind == ShowKind.evening }, minutes = minutes.takeIf { kind == ShowKind.evening })))
    }
    val who = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(say("Qui joue ?"), Modifier.weight(1f), style = QType.title)
                Text("${picked.size}", style = QType.number.copy(color = if (picked.size >= need) Show.right else Show.muted))
            }
            Segments((if (kind == ShowKind.evening) (2..4) else listOf(0) + (2..4)).map { n -> n to if (n == 0) say("Sans équipe") else "$n" }, count, Modifier.fillMaxWidth(), color = kind.color) { n -> count = n; teamOf = teamOf.filterValues { t -> ShowTeam.presets.take(n).any { it.id == t } } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ui.singers.filter { it.isGuest != true || it.id == ui.mySinger }.forEach { x ->
                    val on = x.id in picked
                    val team = teams.firstOrNull { it.id == teamOf[x.id] }
                    Chip(x.name, on, color = team?.let { hexColor(it.colorHex) } ?: Show.cream, leading = { Face(x, 32) },
                        trailing = if (on && count > 0) ({ Icon(if (team == null) Icons.Rounded.Casino else Icons.Rounded.Flag, null, Modifier.size(20.dp)) }) else null) { tap(x.id) }
                }
            }
            if (count > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(say("Touchez encore un joueur pour choisir son équipe ; les autres sont tirés au sort."), Modifier.weight(1f).padding(end = 12.dp), style = QType.body.copy(fontSize = 17.sp))
                SoftButton(say("Tout au hasard"), Icons.Rounded.Casino) { teamOf = emptyMap() }
            }
        }
    }
    val rules = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (kind == ShowKind.relay) ToggleRow(say("Élimination"), elimination, detail = say("Le moins juste sort, les deux derniers finissent face à face."), icon = Icons.Rounded.PersonRemove) { elimination = it }
            if (kind == ShowKind.relay || kind == ShowKind.battle) {
                Text(say("Chanson"), style = QType.subtitle)
                song?.let { x -> Chip("${x.title} · ${x.artist}", true, Icons.Rounded.Close, color = kind.color) { song = null } } ?: OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text(say("Au hasard, ou cherchez ici")) }, singleLine = true, shape = RoundedCornerShape(28.dp))
                results.forEach { x -> ItemRow(x.title, detail = x.artist, color = Show.raised, onClick = { song = x; query = "" }) }
            }
            if (kind == ShowKind.blind) {
                Text(say("Les questions"), style = QType.subtitle)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlindKind.entries.forEach { k -> Chip(k.title + (ui.library?.let { " · ${it.ready[k.name] ?: 0}" } ?: ""), k in kinds, k.icon) { kinds = if (k in kinds) kinds - k else kinds + k } }
                }
                Segments(listOf(BlindAnswerMode.choices to say("Quatre choix"), BlindAnswerMode.buzzer to say("Buzzer")), answer, Modifier.fillMaxWidth(), color = kind.color) { answer = it }
                Text(say("$questions questions"), style = QType.body)
                ShowSlider(questions.toFloat(), range = 3f..30f, step = 1f, live = false, color = kind.color, label = say("$questions questions"), onMove = { questions = it.toInt() }) { questions = it.toInt() }
            }
            if (kind == ShowKind.evening) {
                Text(say("Durée"), style = QType.subtitle)
                Segments((listOf(30, 60, 90) + minutes).distinct().sorted().map { it to say("$it min") }, minutes, Modifier.fillMaxWidth(), color = kind.color) { minutes = it }
                Text(say("Le programme se compose tout seul ; vous pouvez le changer entre deux épreuves."), style = QType.body)
            }
            Text(if (kind == ShowKind.blind) say("Les téléphones peuvent rejoindre avec le QR code de la TV, sans rien installer.") else say("Pour chanter, chacun allume le micro de sa tablette dans l'application. Un navigateur ne peut que regarder."), style = QType.body.copy(fontSize = 17.sp))
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, say("Retour"), size = 60.dp, onClick = back)
            Box(Modifier.padding(horizontal = 18.dp).size(if (wide) 80.dp else 56.dp).background(kind.color, Forms.cookie12), contentAlignment = Alignment.Center) { Icon(kind.icon, null, Modifier.size(if (wide) 42.dp else 30.dp), tint = Show.ink) }
            Column { Text(kind.title, style = if (wide) QType.headline else QType.title, maxLines = 1); if (wide) Text(kind.rule, style = QType.body, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Glass(Modifier.weight(1.2f).fillMaxHeight()) { who(Modifier.verticalScroll(rememberScrollState())) }
            Glass(Modifier.weight(1f).fillMaxHeight()) { rules(Modifier.verticalScroll(rememberScrollState())) }
        } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) { Glass(padding = 18.dp) { who(Modifier) }; Glass(padding = 18.dp) { rules(Modifier) } }
        BigButton(when { !ui.canControl -> say("Seul un hôte peut lancer une partie."); picked.size < need -> say("Choisissez au moins $need joueurs."); else -> say("C'est parti") }, if (ready) Icons.Rounded.PlayArrow else null, Modifier.fillMaxWidth(), 72.dp, kind.color, ready, ::start)
    }
}

// MARK: Lobby and title

@Composable
private fun Lobby(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.kind.title, style = if (wide) QType.headline else QType.title)
                Text(if (ui.mine.isEmpty()) say("Touchez votre nom pour prendre votre place") else if (s.teams.isEmpty()) say("Votre place est prise") else say("Touchez encore votre nom pour changer d'équipe."), style = QType.body)
            }
            Countdown(s.timerEndsAt, act, s.kind.color, if (wide) 84 else 56)
        }
        (s.teams.ifEmpty { listOf(null) }).forEach { t ->
            Glass(Modifier.fillMaxWidth(), t?.let { hexColor(it.colorHex) } ?: s.kind.color, 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    t?.let { Text(say(it.name), style = QType.title.copy(color = Show.ink)) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        (t?.let { s.members(it.id) } ?: s.players).forEach { p ->
                            val mine = p.padID != null && p.padID == ui.myPadID
                            Row(Modifier.press {
                                if (!mine) act.send(ClientMessage.showJoin(playerID = p.id))
                                else s.teams.indexOfFirst { it.id == p.teamID }.takeIf { it >= 0 }?.let { i -> act.send(ClientMessage.showTeam(p.id, s.teams[(i + 1) % s.teams.size].id)) }
                            }.clip(RoundedCornerShape(50)).background(if (mine) Show.ink else Show.panel).padding(end = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ShowFace(p, 56.dp)
                                Text(p.name, style = QType.subtitle)
                                if (s.kind != ShowKind.blind) Icon(if (p.id in s.micless) Icons.Rounded.MicOff else Icons.Rounded.Mic, null, Modifier.size(24.dp), tint = if (p.id in s.micless) Show.muted else Show.mint)
                                if (mine) Icon(Icons.Rounded.Check, null, Modifier.size(26.dp), tint = Show.mint) else if (p.padID == null) Text(say("libre"), style = QType.body.copy(fontSize = 17.sp))
                            }
                        }
                    }
                }
            }
        }
        if (ui.mine.isEmpty() && ui.mySinger != null && s.players.none { it.singerID == ui.mySinger }) BigButton(say("Je joue aussi"), Icons.Rounded.PersonAdd, color = Show.mint) { act.send(ClientMessage.showJoin(singerID = ui.mySinger)) }
        if (s.kind != ShowKind.blind && ui.mine.isNotEmpty()) MicButton(ui, act)
    }
}

@Composable
private fun MicButton(ui: ShowUi, act: ShowAct) =
    if (ui.micOn) SoftButton(say("Micro allumé"), Icons.Rounded.Mic, height = 60.dp, tint = Show.mint, onClick = act.toggleMic) else BigButton(say("Allumer mon micro"), Icons.Rounded.MicOff, height = 60.dp, color = Show.butter, onClick = act.toggleMic)

@Composable
private fun Title(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    val first = (s.relay?.next ?: s.relay?.current)?.playerIDs?.firstOrNull()?.let(s::player)?.takeIf { s.phase == ShowPhase.countdown }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(48.dp)).background(s.segment.color).drawBehind { arches(true, Offset(size.width, size.height), 0.7f, listOf(Show.cream, Show.night, s.segment.color)) }.padding(if (wide) 48.dp else 26.dp)) {
        Column(Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (s.evening?.let { e -> e.segments.getOrNull(e.index)?.finale } == true) Text(say("La finale compte double"), Modifier.clip(RoundedCornerShape(50)).background(Show.ink).padding(horizontal = 22.dp, vertical = 10.dp), style = QType.subtitle.copy(color = Show.butter))
            Text(s.segment.title, style = QType.display.copy(color = Show.ink, fontSize = if (wide) 96.sp else 48.sp, lineHeight = if (wide) 104.sp else 54.sp))
            Text(s.segment.rule, Modifier.widthIn(max = 620.dp), style = QType.subtitle.copy(color = Show.ink))
            s.song?.let { Text("${it.title} · ${it.artist}", Modifier.widthIn(max = 620.dp), style = QType.title.copy(color = Show.ink)) }
            s.singers.mapNotNull(s::player).forEach { p -> Row(verticalAlignment = Alignment.CenterVertically) { ShowFace(p, 72.dp, Modifier.border(4.dp, Show.ink, Forms.of(p.singerID ?: p.id.hashCode().toLong()))); Text(p.name, Modifier.padding(start = 16.dp), style = QType.headline.copy(color = Show.ink)) } }
            first?.let { Text(if (it.padID == ui.myPadID) say("À toi, ${it.name}") else say("${it.name} commence"), style = QType.headline.copy(color = Show.ink)) }
        }
        if (s.phase == ShowPhase.countdown) Box(Modifier.align(Alignment.BottomEnd)) { Countdown(s.timerEndsAt, act, Show.cream, if (wide) 150 else 84) }
    }
}

// MARK: Singing

@Composable
private fun Singing(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    val scores = ui.scores ?: ShowScores(s.ranking, s.teamRanking)
    val mine = ui.mine.map { it.id }.toSet()
    val words = @Composable { m: Modifier ->
        Box(m) {
            val l = ui.lyrics
            if (l != null && l.lines.isNotEmpty()) LyricsStage(l, act.position, if (wide) 50.sp else 32.sp, voices = s.battle?.voices?.isNotEmpty() == true)
            else Loading(Modifier.align(Alignment.Center))
        }
    }
    val side = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (s.segment) {
                ShowSegmentKind.relay -> RelaySide(s, act)
                ShowSegmentKind.battle -> {
                    scores.ranking.firstOrNull { it.id in mine }?.let { r ->
                        Glass(Modifier.fillMaxWidth(), hexColor(r.colorHex), 18.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (r.place == 1) say("1er sur ${scores.ranking.size}") else say("${r.place}e sur ${scores.ranking.size}"), Modifier.weight(1f), style = QType.title.copy(color = Show.ink))
                                Text(points(r.points), style = QType.number.copy(color = Show.ink))
                            }
                        }
                    }
                    if (scores.teamRanking.isNotEmpty()) Ranking(scores.teamRanking, 10_000, emptySet(), big = 4)
                    Ranking(scores.ranking.take(if (wide) 8 else 3), 10_000, mine)
                }
                else -> s.singers.mapNotNull(s::player).forEach { p ->
                    Glass(Modifier.fillMaxWidth(), hexColor(p.colorHex), 20.dp) {
                        Column { Text(p.name, style = QType.headline.copy(color = Show.ink)); s.team(p.teamID)?.let { Text(say("pour ${say(it.name)}"), style = QType.subtitle.copy(color = Show.ink)) } }
                    }
                }
            }
            if (ui.mine.isNotEmpty() && s.segment != ShowSegmentKind.blind) {
                if (ui.mine.any { it.id in s.battle?.silent.orEmpty() }) Text(say("Sans micro"), style = QType.subtitle.copy(color = Show.brick))
                MicButton(ui, act)
            } else if (ui.mine.isEmpty()) Text(say("Vous regardez"), style = QType.body)
        }
    }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) { words(Modifier.weight(1f).fillMaxHeight()); side(Modifier.width(400.dp).fillMaxHeight().verticalScroll(rememberScrollState())) }
    else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) { side(Modifier.fillMaxWidth()); words(Modifier.weight(1f).fillMaxWidth()) }
}

@Composable
private fun RelaySide(s: ShowState, act: ShowAct) {
    val r = s.relay ?: return
    // The turn changes on the beat, without waiting for the next state.
    val left = r.next?.let { n -> ticking { n.startMs / 1000.0 - act.position() } }
    val now = if (r.next != null && (left ?: 1.0) <= 0) r.next else r.current
    val on = now?.playerIDs?.firstOrNull()?.let(s::player)
    Glass(Modifier.fillMaxWidth(), if (now?.kind == "solo" && on != null) hexColor(on.colorHex) else Show.butter, 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Mic, null, Modifier.size(44.dp), tint = Show.ink)
            Text(when { now == null -> say("Ça commence"); now.kind == "duel" -> say("Le duel !"); now.kind == "all" -> say("Tous ensemble !"); else -> on?.name ?: "" }, Modifier.padding(start = 14.dp), style = QType.headline.copy(color = Show.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (left != null && left > 0) r.next?.let { n ->
        val p = n.playerIDs.firstOrNull()?.let(s::player)
        Glass(Modifier.fillMaxWidth(), Show.panel, 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (n.kind == "solo" && p != null) ShowFace(p, 60.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(say("Ensuite"), style = QType.body); Text(if (n.kind == "solo") p?.name ?: "" else if (n.kind == "duel") say("Le duel !") else say("Tous ensemble !"), style = QType.title, maxLines = 1) }
                Text("${ceil(left).toInt()}", style = QType.display.copy(color = Show.butter))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Glass(Modifier.weight(1f), Show.panel, 16.dp) { Column { Text("${r.chain}", style = QType.headline.copy(color = Show.score)); Text(say("Chaîne · record ${r.bestChain}"), style = QType.body.copy(fontSize = 17.sp)) } }
        Glass(Modifier.weight(1f), Show.panel, 16.dp) {
            Column {
                if (r.elimination) { Text("${s.players.size - r.out.size}", style = QType.headline); Text(say("en jeu"), style = QType.body.copy(fontSize = 17.sp)) }
                else { Row { repeat(r.maxLives.coerceAtMost(9)) { i -> Icon(Icons.Rounded.Favorite, null, Modifier.size(if (r.maxLives > 4) 22.dp else 34.dp), tint = if (i < r.lives) Show.brick else Show.raised) } }; Text(say("Vies"), Modifier.padding(top = 10.dp), style = QType.body.copy(fontSize = 17.sp)) }
            }
        }
    }
    r.last?.let { l -> Text(if (l.passed) say("Tenu ! +${l.points}") else if (r.elimination) say("Raté") else say("Raté : une vie en moins"), style = QType.subtitle.copy(color = if (l.passed) Show.right else Show.wrong)) }
}

/** "À toi dans 3, 2, 1": the whole device takes the player's colour, over anything else. */
@Composable
fun RelayTakeover(ui: ShowUi, act: ShowAct) {
    val s = ui.show?.takeIf { it.phase == ShowPhase.singing && !it.paused } ?: return
    val next = s.relay?.next?.takeIf { it.kind == "solo" } ?: return
    val p = s.player(next.playerIDs.firstOrNull())?.takeIf { it.padID != null && it.padID == ui.myPadID } ?: return
    val left = ticking(50) { next.startMs / 1000.0 - act.position() }
    if (left <= -0.4 || left > ui.settings.relayAnnounceSeconds + 0.05) return
    val handed = ui.mine.size > 1 || s.sharedMic
    val haptic = LocalHapticFeedback.current
    val n = ceil(left).toInt().coerceAtLeast(0)
    LaunchedEffect(next.index, n) { haptic.performHapticFeedback(if (n == 0) HapticFeedbackType.Confirm else HapticFeedbackType.LongPress) }
    val wide = isWide
    Box(Modifier.fillMaxSize().background(hexColor(p.colorHex)).drawBehind { arches(true, Offset(size.width / 2, size.height * 1.1f), 0.55f, listOf(Show.cream, Show.night, Show.butter)) }, contentAlignment = Alignment.TopCenter) {
        Column(Modifier.safeDrawingPadding().padding(top = if (wide) 60.dp else 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (handed) Text(say("Passez le micro à"), style = QType.title.copy(color = Show.ink))
            Text(if (n > 0) (if (handed) p.name else say("À toi, ${p.name}")) else say("Chante !"), style = QType.display.copy(color = Show.ink, fontSize = if (wide) 100.sp else 52.sp, lineHeight = if (wide) 108.sp else 58.sp, textAlign = TextAlign.Center))
            if (n > 0) Text("$n", style = QType.display.copy(color = Show.ink, fontSize = if (wide) 320.sp else 220.sp, lineHeight = if (wide) 330.sp else 230.sp))
        }
    }
}

// MARK: Blind test

@Composable
private fun Question(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    val b = s.blind ?: return
    val mine = ui.mine
    // My answer stays here until the reveal: the Mac only says who has answered.
    var chosen by remember(b.index) { mutableStateOf(mapOf<String, Int>()) }
    val answering = mine.firstOrNull { it.id !in b.answered && it.id !in b.lockedOut } ?: mine.firstOrNull()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).background(Show.lilac, Forms.cookie), contentAlignment = Alignment.Center) { Icon(b.kind.icon, null, Modifier.size(34.dp), tint = Show.ink) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) { Text(b.kind.title, style = if (wide) QType.title else QType.subtitle, maxLines = 2); Text("${b.index + 1} / ${b.total}", style = QType.body) }
            if (s.phase == ShowPhase.buzzed) Countdown(s.timerEndsAt, act, Show.butter, 72) else Text("${ticking { s.blindValue(act.now(), ui.settings) }}", style = QType.display.copy(color = Show.score, fontSize = if (wide) 72.sp else 48.sp))
        }
        if (b.kind == BlindKind.layers) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            layerNames.forEachIndexed { i, (name, icon) ->
                val on = i <= (b.layer ?: 0)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (on) answerColors[i] else Show.panel).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, Modifier.size(30.dp), tint = if (on) Show.ink else Show.muted)
                    if (wide) Text(name, style = QType.body.copy(color = if (on) Show.ink else Show.muted, fontSize = 17.sp), maxLines = 1)
                }
            }
        }
        b.line?.let { Text(it, Modifier.fillMaxWidth(), style = (if (wide) QType.headline else QType.title).copy(textAlign = TextAlign.Center)); b.lineSong?.let { x -> Text(x, Modifier.fillMaxWidth(), style = QType.body.copy(color = Show.butter, textAlign = TextAlign.Center)) } }
        val buzzer = s.player(b.buzzed)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                mine.isEmpty() -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(say("Vous regardez"), style = QType.title)
                    if (ui.mySinger != null) BigButton(say("Je joue aussi"), Icons.Rounded.PersonAdd, color = Show.mint) { act.send(ClientMessage.showJoin(singerID = ui.mySinger)) }
                }
                buzzer != null -> {
                    val own = mine.any { it.id == buzzer.id }
                    if (own && !b.aloud) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(say("Ta réponse ?"), style = QType.title.copy(color = hexColor(buzzer.colorHex))); Choices(b, null, false, wide, Modifier.weight(1f)) { act.send(ClientMessage.showAnswer(it, buzzer.id, b.index)) } }
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) { ShowFace(buzzer, 140.dp); Text(if (own) say("Dis-le à voix haute !") else say("${buzzer.name} a buzzé"), Modifier.padding(top = 16.dp), style = QType.headline.copy(textAlign = TextAlign.Center)) }
                }
                b.mode == BlindAnswerMode.buzzer -> Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { mine.forEach { p -> Buzzer(p, p.id in b.lockedOut, mine.size > 1, b.index, Modifier.weight(1f)) { act.send(ClientMessage.showBuzz(act.now().toLong(), p.id, b.index)) } } }
                answering != null -> {
                    val done = answering.id in b.answered
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (mine.size > 1) Text(say("Réponse de ${answering.name}"), style = QType.title.copy(color = hexColor(answering.colorHex)))
                        Choices(b, chosen[answering.id], done || answering.id in chosen, wide, Modifier.weight(1f)) { chosen = chosen + (answering.id to it); act.send(ClientMessage.showAnswer(it, answering.id, b.index)) }
                        if (done && mine.size == 1) Text(say("Réponse enregistrée"), Modifier.fillMaxWidth(), style = QType.subtitle.copy(color = Show.mint, textAlign = TextAlign.Center))
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(b: ShowBlindState, picked: Int?, locked: Boolean, wide: Boolean, modifier: Modifier, onPick: (Int) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        b.choices.orEmpty().chunked(if (wide) 2 else 1).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { c ->
                    val right = b.correct?.let { it == c.id }
                    val dim = (locked && picked != c.id && b.correct == null) || right == false
                    Row(Modifier.weight(1f).fillMaxHeight().alpha(if (dim) 0.3f else 1f).press(!locked) { onPick(c.id) }.clip(RoundedCornerShape(36.dp)).background(answerColors[c.id % 4])
                        .then(if (picked == c.id) Modifier.border(6.dp, Show.cream, RoundedCornerShape(36.dp)) else Modifier).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).background(Show.ink, CircleShape), contentAlignment = Alignment.Center) { Text(if (right == true) "✓" else letters[c.id % 4], style = QType.title.copy(color = answerColors[c.id % 4])) }
                        Column(Modifier.padding(start = 18.dp)) {
                            Text(c.title, style = (if (wide) QType.title else QType.subtitle).copy(color = Show.ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            c.detail?.let { Text(it, style = QType.body.copy(color = Show.ink), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
        }
    }
}

/** One big button. It buzzes as the finger lands: every millisecond counts. */
@Composable
private fun Buzzer(p: ShowPlayer, out: Boolean, named: Boolean, question: Int, modifier: Modifier, onBuzz: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var down by remember { mutableStateOf(false) }
    val k = animateFloatAsState(if (down) 0.9f else 1f, spring(0.4f, 900f), label = "buzz")
    val buzz by rememberUpdatedState(onBuzz)
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(1f, matchHeightConstraintsFirst = isWide).graphicsLayer { scaleX = k.value; scaleY = k.value }.background(if (out) Show.raised else hexColor(p.colorHex), Forms.cookie12)
            .semantics { contentDescription = say("Buzz !"); onClick { if (!out) buzz(); true } }
            .pointerInput(out, question) { if (!out) awaitEachGesture { awaitFirstDown(); down = true; buzz(); haptic.performHapticFeedback(HapticFeedbackType.Confirm); do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }); down = false } }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (out) say("Raté") else say("Buzz !"), style = QType.display.copy(color = if (out) Show.muted else Show.ink))
                if (named) Text(p.name, style = QType.title.copy(color = if (out) Show.muted else Show.ink))
            }
        }
    }
}

@Composable
private fun Reveal(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    val b = s.blind ?: return
    val mine = ui.mine
    val answer = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            mine.forEach { p ->
                val won = b.gained?.get(p.id)
                Glass(Modifier.fillMaxWidth(), if (won != null) Show.right else Show.brick, 18.dp) {
                    Text(if (won != null) say("${p.name} : +$won") else say("${p.name} : raté"), style = QType.title.copy(color = Show.ink))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                b.song?.takeIf { it.hasArtwork }?.let { x -> coil3.compose.AsyncImage(act.artwork(x.id), null, Modifier.padding(end = 20.dp).size(if (wide) 180.dp else 110.dp).clip(RoundedCornerShape(32.dp))) }
                Column {
                    Text(say("C'était"), style = QType.subtitle.copy(color = Show.butter))
                    Text(b.answer ?: "", style = if (wide) QType.headline else QType.title, maxLines = 3)
                    b.song?.let { Text(if (b.kind == BlindKind.missingWords) "${it.title} · ${it.artist}" else it.artist, style = QType.subtitle.copy(color = Show.muted)) }
                }
            }
            if (wide) Choices(b, null, true, true, Modifier.weight(1f)) {}
        }
    }
    val board = @Composable { m: Modifier -> Ranking(s.board.take(6), s.board.firstOrNull()?.points ?: 1, mine.map { it.id }.toSet(), m, big = 1) }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) { answer(Modifier.weight(1f).fillMaxHeight()); board(Modifier.width(400.dp)) }
    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) { answer(Modifier.fillMaxWidth()); board(Modifier.fillMaxWidth()) }
}

@Composable
private fun SingNext(ui: ShowUi, act: ShowAct, s: ShowState) {
    val b = s.blind ?: return
    val p = s.player(b.singer) ?: return
    val own = p.padID != null && p.padID == ui.myPadID
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        ShowFace(p, 120.dp)
        if (s.phase == ShowPhase.singOffer) {
            Text(if (own) say("Chante la suite pour doubler tes points ?") else say("${p.name} peut doubler ses points"), style = QType.headline.copy(textAlign = TextAlign.Center))
            if (own) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SoftButton(say("Je garde mes points"), height = 72.dp) { act.send(ClientMessage.showSing(false, p.id)) }
                BigButton(say("Je chante"), Icons.Rounded.Mic, height = 72.dp, color = Show.mint) { if (!ui.micOn) act.toggleMic(); act.send(ClientMessage.showSing(true, p.id)) }
            }
        } else {
            b.line?.let { Text("« $it »", style = QType.title.copy(color = Show.muted, textAlign = TextAlign.Center)) }
            val e = b.expected
            Text(e ?: b.words?.takeIf { it.isNotEmpty() }?.joinToString(" ") ?: say("Et ensuite ?"), style = QType.headline.copy(textAlign = TextAlign.Center, color = when { e == null -> Show.butter; b.doubled == true -> Show.right; else -> Show.wrong }))
            if (e != null) Text(if (b.doubled == true) say("Points doublés !") else say("Pas tout à fait : les points restent."), style = QType.title)
        }
        Countdown(s.timerEndsAt, act)
    }
}

// MARK: Results

@Composable
private fun Podium(s: ShowState, board: List<ShowRank>, title: String, wide: Boolean) {
    val first = board.filter { it.place == 1 }
    val rise = remember(s.phaseStartedAt) { Animatable(0f) }
    LaunchedEffect(s.phaseStartedAt) { rise.animateTo(1f, spring(0.7f, 60f)) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = QType.subtitle.copy(color = Show.butter))
        Text(when { first.isEmpty() || first[0].points <= 0 -> say("Partie terminée"); first.size > 1 -> say("Égalité !"); else -> say("${say(first[0].name)} : victoire !") }, style = (if (wide) QType.headline else QType.title).copy(textAlign = TextAlign.Center))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            val top = board.take(3)
            (if (top.size == 3) listOf(top[1], top[0], top[2]) else top.reversed()).forEach { r ->
                Column(Modifier.weight(1f, fill = false).widthIn(max = 300.dp).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    val p = s.player(r.id)
                    if (p != null) ShowFace(p, if (wide) 92.dp else 60.dp) else Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) { s.members(r.id).take(4).forEach { ShowFace(it, if (wide) 62.dp else 40.dp) } }
                    Text(say(r.name), Modifier.padding(vertical = 8.dp), style = if (wide) QType.subtitle else QType.body.copy(color = Show.cream), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Column(Modifier.fillMaxWidth().fillMaxHeight(listOf(0.95f, 0.7f, 0.52f)[(r.place - 1).coerceIn(0, 2)] * rise.value.coerceIn(0.05f, 1f)).clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)).background(hexColor(r.colorHex)).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${r.place}", style = QType.display.copy(color = Show.ink))
                        Text(points((r.points * rise.value.coerceIn(0f, 1f)).toInt()), style = QType.title.copy(color = Show.ink), maxLines = 1)
                    }
                }
            }
        }
        if (board.size > 3) Ranking(board.drop(3).take(if (wide) 4 else 3), board[0].points, emptySet(), Modifier.widthIn(max = 720.dp))
        s.relay?.takeIf { s.segment == ShowSegmentKind.relay }?.let { Text(say("Plus longue chaîne : ${it.bestChain}"), style = QType.subtitle.copy(color = Show.butter)) }
    }
}

@Composable
private fun Scoreboard(ui: ShowUi, act: ShowAct, s: ShowState, wide: Boolean) {
    val e = s.evening ?: return
    var changing by remember { mutableStateOf<ShowSegment?>(null) }
    var adding by remember { mutableStateOf(false) }
    val board = @Composable { m: Modifier ->
        Column(m, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(say("Le tableau"), Modifier.weight(1f), style = QType.headline); Countdown(s.timerEndsAt, act, size = 54) }
            e.board.forEach { r ->
                Glass(Modifier.fillMaxWidth(), hexColor(r.colorHex), 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${r.place}", Modifier.width(52.dp), style = QType.headline.copy(color = Show.ink))
                        Column(Modifier.weight(1f)) { Text(say(r.name), style = (if (wide) QType.title else QType.subtitle.copy(fontSize = 19.sp)).copy(color = Show.ink), maxLines = 2); Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) { s.members(r.id).take(8).forEach { ShowFace(it, 34.dp) } } }
                        e.gained[r.id]?.takeIf { it > 0 }?.let { Text("+$it", Modifier.padding(end = 14.dp), style = QType.subtitle.copy(color = Show.ink)) }
                        Text("${r.points}", style = QType.display.copy(color = Show.ink, fontSize = if (wide) 60.sp else 44.sp))
                    }
                }
            }
        }
    }
    val list = @Composable { m: Modifier ->
        Glass(m, padding = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(say("Le programme"), Modifier.weight(1f), style = QType.title)
                    if (ui.isHost) RoundButton(Icons.Rounded.Add, say("Ajouter"), size = 52.dp) { adding = true }
                }
                e.segments.forEachIndexed { i, g ->
                    val now = i == e.index
                    Row(Modifier.fillMaxWidth().alpha(if (g.done) 0.4f else 1f).then(if (ui.isHost && !g.done) Modifier.press { changing = g } else Modifier).clip(RoundedCornerShape(24.dp)).background(if (now) g.kind.color else Color.Transparent).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).background(if (now) Show.ink else g.kind.color, Forms.cookie), contentAlignment = Alignment.Center) { Icon(if (g.done) (if (g.skipped) Icons.Rounded.SkipNext else Icons.Rounded.Check) else g.kind.icon, null, Modifier.size(24.dp), tint = if (now) g.kind.color else Show.ink) }
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(g.kind.title, style = QType.subtitle.copy(color = if (now) Show.ink else Show.cream), maxLines = 1)
                            s.team(g.teamID)?.let { Text(say(it.name), style = QType.body.copy(fontSize = 16.sp, color = if (now) Show.ink else hexColor(it.colorHex))) }
                        }
                        if (g.finale) Text("×2", style = QType.title.copy(color = if (now) Show.ink else Show.butter))
                    }
                }
            }
        }
    }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) { board(Modifier.weight(1f)); list(Modifier.width(440.dp).fillMaxHeight().verticalScroll(rememberScrollState())) }
    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) { board(Modifier.fillMaxWidth()); list(Modifier.fillMaxWidth()) }
    changing?.let { g -> SegmentDialog(g.kind.title, { changing = null }, {
        val i = e.segments.indexOfFirst { it.id == g.id }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(say("Monter"), Icons.Rounded.KeyboardArrowUp, enabled = i > e.index) { act.send(ClientMessage.showProgram("move", g.id, i - 1)); changing = null }
            SoftButton(say("Descendre"), Icons.Rounded.KeyboardArrowDown, enabled = i < e.segments.size - 1) { act.send(ClientMessage.showProgram("move", g.id, i + 1)); changing = null }
            SoftButton(say("Retirer"), Icons.Rounded.Delete, tint = Show.brick) { act.send(ClientMessage.showProgram("remove", g.id)); changing = null }
        }
        Text(say("Remplacer par"), style = QType.body)
    }) { act.send(ClientMessage.showProgram("replace", g.id, kind = it)); changing = null } }
    if (adding) SegmentDialog(say("Ajouter"), { adding = false }) { act.send(ClientMessage.showProgram("add", kind = it)); adding = false }
}

@Composable
private fun SegmentDialog(title: String, dismiss: () -> Unit, extra: @Composable () -> Unit = {}, pick: (ShowSegmentKind) -> Unit) = androidx.compose.ui.window.Dialog(dismiss) {
    HideSystemBars()
    Block(Modifier.widthIn(max = 620.dp), corner = 40.dp, padding = 24.dp) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = QType.title)
            extra()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { ShowSegmentKind.entries.forEach { k -> Chip(k.title, false, k.icon) { pick(k) } } }
        }
    }
}

@Composable
private fun Ceremony(s: ShowState, wide: Boolean) {
    val t = s.evening?.trophies.orEmpty()
    val names = mapOf("singer" to say("Plus belle voix"), "chain" to say("Plus longue chaîne"), "fastest" to say("Oreille la plus rapide"))
    val card = @Composable { x: ShowTrophy, i: Int, m: Modifier ->
        val pop = remember { Animatable(0f) }
        LaunchedEffect(Unit) { delay(400L + 700L * i); pop.animateTo(1f, spring(0.5f, 240f)) }
        Column(m.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }.clip(RoundedCornerShape(48.dp)).background(hexColor(x.colorHex)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            Icon(when (x.kind) { "singer" -> Icons.Rounded.Mic; "chain" -> Icons.Rounded.Link; else -> Icons.Rounded.Bolt }, null, Modifier.size(64.dp), tint = Show.ink)
            Text(names[x.kind] ?: "", style = QType.subtitle.copy(color = Show.ink, textAlign = TextAlign.Center))
            Text(x.name.ifEmpty { say("Toute la salle") }, style = QType.headline.copy(color = Show.ink, textAlign = TextAlign.Center), maxLines = 2)
            Text(when (x.kind) { "singer" -> say("${x.value} % de justesse"); "chain" -> say("${x.value} passages d'affilée"); else -> say("${String.format(java.util.Locale.getDefault(), "%.1f", x.value / 1000.0)} secondes") }, style = QType.body.copy(color = Show.ink))
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(say("Les trophées de la soirée"), style = (if (wide) QType.headline else QType.title).copy(textAlign = TextAlign.Center))
        if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) { t.forEachIndexed { i, x -> card(x, i, Modifier.weight(1f).fillMaxHeight()) } }
        else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { t.forEachIndexed { i, x -> card(x, i, Modifier.weight(1f).fillMaxWidth()) } }
    }
}
