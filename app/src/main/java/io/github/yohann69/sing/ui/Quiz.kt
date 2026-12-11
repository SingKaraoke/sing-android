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
import androidx.compose.foundation.lazy.grid.items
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
    QuizFormat.parcours -> "Le Parcours"
    QuizFormat.duel -> "Le Duel"
    QuizFormat.ensemble -> "Tous ensemble"
    QuizFormat.entrainement -> "Entraînement"
}
val QuizFormat.subtitle get() = when (this) {
    QuizFormat.parcours -> "Un joueur ou une équipe, des niveaux de plus en plus durs, deux thèmes à chaque fois."
    QuizFormat.duel -> "Deux joueurs sur la même chanson, des blancs de plus en plus longs."
    QuizFormat.ensemble -> "Tout le monde répond en secret sur sa tablette, puis on révèle."
    QuizFormat.entrainement -> "Sans points, jokers illimités, la chanson de votre choix."
}
val QuizFormat.icon: ImageVector get() = when (this) {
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
    QuizPhase.songReveal -> "La chanson"
    QuizPhase.playing -> "Ça chante"
    QuizPhase.approach -> "Ça approche"
    QuizPhase.stopped, QuizPhase.answering -> "À vous de chanter"
    QuizPhase.locked -> "Réponse validée"
    QuizPhase.suspense -> "Suspense"
    QuizPhase.reveal -> "Révélation"
    QuizPhase.outcome -> "Résultat"
    QuizPhase.playOut -> "La suite"
    QuizPhase.finaleOffer -> "Quitte ou double ?"
    QuizPhase.duelNext -> "Manche suivante"
    QuizPhase.gameOver -> "Fin de partie"
    QuizPhase.suspended -> "En pause"
}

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

/** Quiz mode: on a wide screen the game and its side column sit next to each other; on a phone they are two swiped pages. */
@Composable
fun QuizMain(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val connected by vm.connected.collectAsState()
    val me by vm.singerId.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var homeAfter by rememberSaveable { mutableStateOf<String?>(null) }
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
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ModeChip(vm)
                Spacer(Modifier.weight(1f))
                QuizWordmark(22)
                Spacer(Modifier.weight(1f))
                if (!connected) ReconnectingPill(Modifier.padding(end = 8.dp))
                IconButton({ settings = true }) { Icon(Icons.Rounded.Settings, "Réglages", tint = Color.White) }
                val singer = state.singers.firstOrNull { it.id == me }
                Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f)).clickable { picking = true }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (singer != null) { SingerDot(singer, 14); Spacer(Modifier.width(6.dp)); Text(singer.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = Color.White) }
                    else Icon(Icons.Rounded.PersonAdd, "Qui joue ?", tint = Color.White)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                when {
                    q == null -> QuizHome(vm, wide)
                    q.phase == QuizPhase.gameOver && homeAfter == q.gameID -> QuizHome(vm, wide)
                    q.phase == QuizPhase.gameOver -> QuizPostGame(vm, q, wide) { homeAfter = q.gameID }
                    else -> TwoPanes(wide,
                        main = { if (answering != null) PupitreMain(vm, q, answering) else SpectatorMain(vm, q) },
                        side = { SideColumn(vm, q, answering) })
                }
            }
        }
    }
    if (q != null && state.settings.tv.immersiveReveal) QuizCelebration(vm, q)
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

@Composable
private fun TwoPanes(wide: Boolean, main: @Composable () -> Unit, side: @Composable () -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight()) { main() }
            Box(Modifier.width(320.dp).fillMaxHeight()) { side() }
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

// MARK: Home

@Composable
private fun QuizHome(vm: PadViewModel, wide: Boolean) {
    val state by vm.state.collectAsState()
    val me by vm.singerId.collectAsState()
    var format by rememberSaveable { mutableStateOf(QuizFormat.parcours) }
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
    LaunchedEffect(Unit) { stats = vm.quizStats() }
    LaunchedEffect(me) { if (picked.isEmpty() && me != null) picked = listOf(me!!) }
    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        results = runCatching { vm.client?.search(query, readyOnly = true)?.songs }.getOrNull().orEmpty().filter { (it.lyricsKind ?: LyricsKind.plain) >= LyricsKind.word }
    }
    val maxPlayers = when (format) { QuizFormat.parcours -> if (team) 8 else 1; QuizFormat.duel -> 2; QuizFormat.ensemble -> 8; QuizFormat.entrainement -> 1 }
    fun trim() { if (picked.size > maxPlayers) picked = picked.takeLast(maxPlayers) }
    val canStart = vm.canControlLive && picked.isNotEmpty() && (format != QuizFormat.duel || picked.size == 2)
    fun start() {
        val singers = picked.mapNotNull { id -> state.singers.firstOrNull { it.id == id } }
        val pad = vm.myPadID
        val players = if (team && format == QuizFormat.parcours && singers.size > 1)
            listOf(QuizPlayer(java.util.UUID.randomUUID().toString(), singers.joinToString(" & ") { it.name }, singers[0].emoji, singers[0].colorHex, singers.map { it.id }, pad))
        else singers.map { s -> QuizPlayer(java.util.UUID.randomUUID().toString(), s.name, s.emoji, s.colorHex, listOf(s.id), if (singers.size == 1 || s.id == me) pad else null) }
        vm.quiz(ClientMessage.quizStart(QuizSetup(format, players, songID = if (format == QuizFormat.entrainement) song?.id else null, strictness = strictness,
            answerSeconds = timer.takeIf { it > 0 }?.toDouble(), finale = if (format == QuizFormat.parcours) finale else null, partyRounds = if (format == QuizFormat.ensemble) rounds else null)))
    }

    val left: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (state.quizResumable == true) GlassRow(QuizLook.gold.copy(alpha = 0.18f)) {
                Icon(Icons.Rounded.PauseCircle, null, tint = QuizLook.gold)
                Text("Une partie est en pause", Modifier.weight(1f).padding(start = 10.dp), fontWeight = FontWeight.Bold, color = Color.White)
                Button({ vm.quiz(ClientMessage.quizResume()) }, enabled = vm.canControlLive, colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black)) { Text("Reprendre") }
            }
            Text("Nouvelle partie", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White)
            LazyVerticalGrid(GridCells.Adaptive(220.dp), Modifier.heightIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), userScrollEnabled = false) {
                items(QuizFormat.entries) { f ->
                    Column(Modifier.clip(RoundedCornerShape(24.dp)).background(if (format == f) QuizLook.gold.copy(alpha = 0.25f) else QuizLook.glass)
                        .border(1.5.dp, if (format == f) QuizLook.gold else Color.Transparent, RoundedCornerShape(24.dp)).clickable { format = f; trim() }.padding(16.dp).heightIn(min = 120.dp)) {
                        Icon(f.icon, null, tint = QuizLook.gold)
                        Text(f.title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                        Text(f.subtitle, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when { format == QuizFormat.duel -> "Les deux joueurs"; format == QuizFormat.ensemble -> "Les joueurs"; team -> "L'équipe"; else -> "Le joueur" }, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                if (format == QuizFormat.parcours) { Text("En équipe", color = Color.White); Spacer(Modifier.width(6.dp)); Switch(team, { team = it; trim() }) }
                Text("  ${picked.size}/$maxPlayers", color = Color.White.copy(alpha = 0.7f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.singers.filter { it.isGuest != true || it.id == me }.forEach { s ->
                    val on = s.id in picked
                    Row(Modifier.height(56.dp).clip(RoundedCornerShape(50)).background(if (on) hexColor(s.colorHex).copy(alpha = 0.35f) else QuizLook.glass)
                        .border(2.dp, if (on) hexColor(s.colorHex) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                        .clickable { picked = if (on) picked - s.id else (picked + s.id).takeLast(maxPlayers) }.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (on) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Color.White) else SingerDot(s, 14)
                        Text("  " + listOfNotNull(s.emoji, s.name).joinToString(" "), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
            if (format == QuizFormat.duel || format == QuizFormat.ensemble)
                Text("Chaque joueur répond sur sa propre tablette : sur les autres, touchez « C'est moi » une fois la partie lancée.", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            if (format == QuizFormat.entrainement) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Chercher une chanson (vide = au hasard)") }, singleLine = true)
                song?.let { Text("✓ ${it.title} · ${it.artist}", color = QuizLook.gold, fontWeight = FontWeight.Bold) }
                results.take(6).forEach { s ->
                    Text("${s.title} · ${s.artist}", Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { song = s; query = "" }.padding(10.dp), color = Color.White)
                }
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(QuizLook.glass).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Options", fontWeight = FontWeight.Bold, color = Color.White)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(strictness == null, { strictness = null }, { Text("Juge par défaut") })
                    QuizStrictness.entries.forEach { s -> FilterChip(strictness == s, { strictness = s }, { Text(strictnessLabel(s)) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 60).forEach { s -> FilterChip(timer == s, { timer = s }, { Text(if (s == 0) "Temps illimité" else "$s s") }) }
                }
                if (format == QuizFormat.parcours) Row(verticalAlignment = Alignment.CenterVertically) { Text("Quitte ou double", Modifier.weight(1f), color = Color.White); Switch(finale, { finale = it }) }
                if (format == QuizFormat.ensemble) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$rounds manches", Modifier.weight(1f), color = Color.White)
                    IconButton({ rounds = (rounds - 1).coerceAtLeast(3) }) { Icon(Icons.Rounded.Remove, "Moins", tint = Color.White) }
                    IconButton({ rounds = (rounds + 1).coerceAtMost(20) }) { Icon(Icons.Rounded.Add, "Plus", tint = Color.White) }
                }
                val j = state.settings.quiz.jokers
                Text(if (format == QuizFormat.entrainement) "Jokers illimités" else "Jokers : ${j.deuxMots} Deux mots, ${j.initiales} Initiales, ${j.reecoute} Réécoute", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
            }
            Button(::start, Modifier.fillMaxWidth().height(60.dp), enabled = canStart, colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black)) {
                Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Commencer", fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            if (vm.canControlLive && !canStart) Text(if (format == QuizFormat.duel) "Choisissez deux joueurs pour le duel." else "Choisissez au moins un joueur à gauche.",
                color = QuizLook.gold, style = MaterialTheme.typography.bodyMedium)
            if (!vm.canControlLive) Text("Seul un hôte peut lancer une partie.", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            stats?.takeIf { it.games > 0 }?.let { s ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(QuizLook.glass).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Vos statistiques", fontWeight = FontWeight.Bold, color = Color.White)
                    StatLine("Parties", "${s.games}")
                    StatLine("Meilleur score", s.bestScorer?.let { "${s.bestScore} ($it)" } ?: "${s.bestScore}")
                    StatLine("Mots justes", "${(s.wordAccuracy * 100).toInt()} %")
                    StatLine("Plus longue série", s.streakHolder?.let { "${s.longestStreak} ($it)" } ?: "${s.longestStreak}")
                    s.favouriteThemes.firstOrNull()?.let { StatLine("Thème favori", it.name) }
                }
            }
        }
    }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.width(340.dp)) { right() }
    } else TwoPanes(false, left, right)
}

@Composable
private fun StatLine(label: String, value: String) = Row {
    Text(label, Modifier.weight(1f), color = Color.White.copy(alpha = 0.7f))
    Text(value, fontWeight = FontWeight.Bold, color = Color.White)
}

@Composable
private fun GlassRow(tint: Color = QuizLook.glass, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tint).padding(14.dp), verticalAlignment = Alignment.CenterVertically, content = content)

// MARK: Pupitre

@Composable
private fun PupitreMain(vm: PadViewModel, q: QuizState, playerID: String) {
    AnimatedContent(q.phase.screen(), Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) }, label = "pupitre") { screen ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (screen) {
                "intro" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    QuizWordmark(56)
                    Text("C'est à vous, ${q.player(playerID)?.name ?: ""} !", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                "board" -> ThemeChoice(vm, q, mine = true)
                "answer" -> AnswerPane(vm, q, playerID)
                "finale" -> FinaleButtons(vm, q)
                else -> MiniStage(q)
            }
        }
    }
}

private fun QuizPhase.screen() = when (this) {
    QuizPhase.intro -> "intro"
    QuizPhase.board -> "board"
    QuizPhase.stopped, QuizPhase.answering, QuizPhase.locked, QuizPhase.suspense, QuizPhase.reveal -> "answer"
    QuizPhase.finaleOffer -> "finale"
    else -> "stage"
}

@Composable
private fun SpectatorMain(vm: PadViewModel, q: QuizState) {
    if (q.phase == QuizPhase.board) ThemeChoice(vm, q, mine = vm.isHost) else MiniStage(q)
}

@Composable
private fun ThemeChoice(vm: PadViewModel, q: QuizState, mine: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (q.format == QuizFormat.parcours && !q.practice) q.currentLevel?.let { Text("Pour $it points", color = QuizLook.gold, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        Text(if (mine) "Choisissez un thème" else "Le joueur choisit un thème…", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
        Spacer(Modifier.height(20.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            q.themes.forEach { t ->
                val chosen = q.chosenThemeID == t.id
                val scale by animateFloatAsState(if (chosen) 1.05f else if (q.chosenThemeID != null) 0.92f else 1f, label = "card")
                Column(Modifier.width(260.dp).scale(scale).graphicsLayer { alpha = if (q.chosenThemeID != null && !chosen) 0.4f else 1f }
                    .clip(RoundedCornerShape(32.dp)).background(if (chosen) QuizLook.gold.copy(alpha = 0.3f) else QuizLook.glass)
                    .border(2.dp, if (chosen) QuizLook.gold else Color.White.copy(alpha = 0.1f), RoundedCornerShape(32.dp))
                    .clickable(enabled = mine && q.chosenThemeID == null) { vm.quiz(ClientMessage.quizChooseTheme(t.id)) }.padding(28.dp).heightIn(min = 180.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(themeIcon(t.symbol), null, Modifier.size(44.dp), tint = QuizLook.gold)
                    Spacer(Modifier.height(10.dp))
                    Text(t.name, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The lyrics, slots and scores as the TV shows them, drawn for this screen. */
@Composable
private fun MiniStage(q: QuizState) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { withFrameMillis { now = System.currentTimeMillis() } } }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.25f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(q.phase.title.uppercase(), color = QuizLook.gold, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        q.song?.let {
            Text(it.title, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
            Text(listOfNotNull(it.artist, it.year?.toString()).joinToString(" · "), color = Color.White.copy(alpha = 0.7f))
        }
        Spacer(Modifier.height(20.dp))
        val lines = q.lines.orEmpty()
        val t = q.clock?.positionSeconds(now) ?: 0.0
        if (lines.isNotEmpty() && q.phase in listOf(QuizPhase.playing, QuizPhase.approach, QuizPhase.playOut)) {
            val i = lines.indexOfLast { it.start <= t + 0.25 }.coerceAtLeast(0)
            lines.getOrNull(i - 1)?.let { Text(it.text, color = Color.White.copy(alpha = 0.4f), fontSize = 18.sp, textAlign = TextAlign.Center) }
            Text(karaoke(lines[i], t), fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (q.phase == QuizPhase.approach) {
                Spacer(Modifier.height(16.dp))
                Text("À vous !", color = QuizLook.gold, fontSize = 26.sp, fontWeight = FontWeight.Black)
                q.blank?.let { Slots(q, it, null, editable = false) {} }
            } else lines.getOrNull(i + 1)?.let { Text(it.text, color = Color.White.copy(alpha = 0.5f), fontSize = 18.sp, textAlign = TextAlign.Center) }
        } else if (q.phase == QuizPhase.outcome) {
            val ids = if (q.format == QuizFormat.ensemble) q.players.map { it.id } else q.currentPlayerIDs
            val win = ids.any { id -> q.verdicts?.get(id)?.let { v -> v.isNotEmpty() && v.all { it } } == true }
            Text(if (win) "C'est la suite !" else "Pas tout à fait…", fontSize = 34.sp, fontWeight = FontWeight.Black, color = if (win) QuizLook.gold else Color.White)
            q.expectedWords?.let { Text(it.joinToString(" "), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center) }
            q.roundPoints?.forEach { (id, p) -> if (p != 0) Text("${q.player(id)?.name} ${if (p > 0) "+$p" else "$p"}", color = if (p > 0) QuizLook.gold else QuizLook.wrong, fontWeight = FontWeight.Bold, fontSize = 22.sp) }
        } else if (q.blank != null && q.phase in listOf(QuizPhase.stopped, QuizPhase.answering, QuizPhase.locked, QuizPhase.suspense, QuizPhase.reveal)) {
            if (q.format == QuizFormat.ensemble) EnsembleRows(q) else q.currentPlayerIDs.firstOrNull()?.let { Slots(q, q.blank, it, editable = false) {} }
        } else if (q.phase == QuizPhase.duelNext) {
            q.duelWords?.let { Text("Prochaine manche : $it mots", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White) }
        }
        Spacer(Modifier.height(20.dp))
        Scoreboard(q)
        q.event?.takeIf { now + Clock.offsetMs - it.at < 4000 }?.let { e ->
            Spacer(Modifier.height(12.dp))
            Text("✨ ${e.text}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(QuizLook.glass).padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun EnsembleRows(q: QuizState) {
    val revealing = q.verdicts != null
    q.expectedWords?.let { e ->
        Text(e.mapIndexed { i, w -> if (i < q.revealedCount) w else "•••" }.joinToString(" "), color = QuizLook.gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
    }
    q.players.forEach { p ->
        val g = q.guesses[p.id]
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(hexColor(p.colorHex)))
            Text(" ${p.name}  ", color = Color.White, fontWeight = FontWeight.Bold)
            if (revealing) {
                val v = q.verdicts?.get(p.id).orEmpty()
                Text(buildAnnotatedString {
                    g?.words.orEmpty().forEachIndexed { i, w ->
                        withStyle(SpanStyle(color = if (i >= q.revealedCount) Color.White else if (v.getOrNull(i) == true) QuizLook.right else QuizLook.wrong)) { append(w.ifEmpty { "—" }) }
                        append(" ")
                    }
                }, fontWeight = FontWeight.Bold)
            } else Icon(if (g?.locked == true) Icons.Rounded.Lock else Icons.Rounded.MoreHoriz, null, tint = if (g?.locked == true) QuizLook.gold else Color.White.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun Scoreboard(q: QuizState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        q.players.forEach { p ->
            val active = p.id in q.currentPlayerIDs && q.format != QuizFormat.ensemble
            Row(Modifier.clip(RoundedCornerShape(50)).background(hexColor(p.colorHex).copy(alpha = if (active) 0.3f else 0.1f)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(hexColor(p.colorHex)))
                Text("  ${p.name}", color = Color.White, fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold)
                if (!q.practice) Text("  ${q.scores[p.id] ?: 0}", color = Color.White)
            }
        }
        q.champion?.takeIf { q.format == QuizFormat.duel && it.streak > 0 }?.let { Text("👑 ${it.streak}", color = QuizLook.gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp)) }
    }
}

/** The glass capsules of the missing words; on the player's device a tap edits one. */
@Composable
private fun Slots(q: QuizState, blank: QuizBlank, playerID: String?, editable: Boolean, big: Float = 1f, editing: Int? = null, own: List<String>? = null, edit: (Int) -> Unit) {
    val words = own ?: playerID?.let { q.guesses[it]?.words }.orEmpty()
    val verdicts = playerID?.let { q.verdicts?.get(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(blank.wordCount) { i ->
            val hint = blank.hints.firstOrNull { it.index == i }
            val word = if (hint?.kind == "word") hint.text else words.getOrNull(i).orEmpty()
            val flipped = verdicts != null && i < q.revealedCount
            val right = verdicts?.getOrNull(i) == true
            val flip by animateFloatAsState(if (flipped) 180f else 0f, tween(450), label = "flip")
            val letters = blank.letterCounts.getOrNull(i) ?: 4
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width((maxOf(letters, 3) * 15 * big + 34).dp).height((52 * big).dp).graphicsLayer { rotationX = if (flip > 90f) flip - 180f else flip; cameraDistance = 12f * density }
                    .clip(RoundedCornerShape(50)).background(if (flip > 90f) (if (right) QuizLook.right else QuizLook.wrong) else QuizLook.glass)
                    .border(if (editing == i) 4.dp else 2.dp, when { flip > 90f -> if (right) QuizLook.right else QuizLook.wrong; editing == i -> QuizLook.gold; q.guesses[playerID]?.locked == true || hint?.kind == "word" -> QuizLook.gold; else -> Color.White.copy(alpha = 0.3f) }, RoundedCornerShape(50))
                    .clickable(enabled = editable && hint?.kind != "word") { edit(i) },
                    contentAlignment = Alignment.Center) {
                    val shown = word.ifEmpty { if (hint?.kind == "initial") "${hint.text}…" else "" }
                    Text(shown, color = if (flip > 90f) Color.Black else if (hint?.kind == "word") QuizLook.right else Color.White.copy(alpha = if (word.isEmpty()) 0.5f else 1f),
                        fontSize = (22 * big).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp))
                }
                if (flipped && !right) q.expectedWords?.getOrNull(i)?.let { Text(it, color = QuizLook.gold, fontWeight = FontWeight.Black) }
                else if (verdicts == null) Text(blank.masks.getOrNull(i)?.replace('_', '•').orEmpty(), color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AnswerPane(vm: PadViewModel, q: QuizState, playerID: String) {
    val transcripts by vm.quizTranscripts.collectAsState()
    val micOn by vm.phoneMicOn.collectAsState()
    val g = q.guesses[playerID]
    // In the party game the shared state hides every answer; this tablet gets its own player's words privately.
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        q.lines?.lastOrNull()?.let { Text(it.text, color = Color.White.copy(alpha = 0.75f), fontSize = 28.sp, textAlign = TextAlign.Center) }
        Slots(q, blank, playerID, editable = open, big = if (blank.wordCount <= 6) 1.35f else 1.1f, editing = editing, own = mine) { i ->
            editing?.let { if (it != i) commit(it, advance = false) }
            editing = i; text = mine?.getOrNull(i).orEmpty()
        }
        editing?.let { i ->
            Text("Mot ${i + 1} sur ${blank.wordCount}", color = QuizLook.gold, fontWeight = FontWeight.Bold)
            BasicTextField(text, { text = it }, Modifier.focusRequester(focus).widthIn(min = 220.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 20.dp, vertical = 12.dp),
                textStyle = TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), singleLine = true, cursorBrush = SolidColor(QuizLook.gold),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { commit(i) }))
            LaunchedEffect(i) { focus.requestFocus() }
        }
        if (open && editing == null) Text("Un mot mal compris ? Touchez sa case pour le corriger, puis « Je valide ».", color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
        when {
            q.verdicts == null && (g?.locked == true || q.phase == QuizPhase.locked) -> Text("🔒 Réponse validée", color = QuizLook.gold, fontWeight = FontWeight.Black, fontSize = 20.sp)
            open -> GlassRow {
                if (q.recognition?.typingOnly == true) Text("Touchez une case pour écrire", color = Color.White)
                else {
                    var level by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(micOn) { while (true) { level = if (micOn) vm.phoneMicLevel else 0f; delay(66) } }
                    Box(Modifier.width(100.dp).height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.15f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0.03f, 1f)).background(Brush.horizontalGradient(listOf(QuizLook.right, QuizLook.gold))))
                    }
                    Text(if (q.listening[playerID] == true) "  J'écoute…" else "  Chantez la suite !", color = Color.White, fontWeight = FontWeight.Bold)
                    if (!micOn) Text("  (micro coupé : touchez une case pour écrire)", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                    transcripts[playerID]?.words?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { Text("  « ${it.joinToString(" ")} »", color = Color.White.copy(alpha = 0.75f), fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

@Composable
private fun FinaleButtons(vm: PadViewModel, q: QuizState) {
    val score = q.scores[q.currentPlayerIDs.firstOrNull()] ?: 0
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(16.dp)) {
        Text("Quitte ou double ?", fontSize = 36.sp, fontWeight = FontWeight.Black, color = QuizLook.gold)
        Text("Une dernière chanson, le blanc le plus long. Juste : ${score * 2} points et le titre de Légende. Faux : ${score / 2} points.", color = Color.White, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedButton({ vm.quiz(ClientMessage.quizFinale(false)) }, Modifier.height(60.dp)) { Text("Je m'arrête ($score)", fontWeight = FontWeight.Bold) }
            Button({ vm.quiz(ClientMessage.quizFinale(true)) }, Modifier.height(60.dp), colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black)) { Text("Quitte ou double", fontWeight = FontWeight.Black) }
        }
    }
}

// MARK: Side column

@Composable
private fun SideColumn(vm: PadViewModel, q: QuizState, playerID: String?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (playerID != null) PlayerTools(vm, q, playerID)
        else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(QuizLook.glass).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${q.format.title} · ${q.phase.title}", fontWeight = FontWeight.Bold, color = Color.White)
                q.players.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(hexColor(p.colorHex)))
                        Text("  ${p.name}", Modifier.weight(1f), color = Color.White, fontWeight = if (p.id in q.currentPlayerIDs) FontWeight.Black else FontWeight.Normal)
                        if (q.guesses[p.id]?.locked == true) Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp), tint = QuizLook.gold)
                        if (!q.practice) Text(" ${q.scores[p.id] ?: 0}", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            val free = q.players.filter { it.padID == null }
            if (free.isNotEmpty()) {
                Text("Vous jouez ?", fontWeight = FontWeight.Bold, color = Color.White)
                free.forEach { p ->
                    Button({ vm.quiz(ClientMessage.quizClaim(p.id)) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(hexColor(p.colorHex), Color.Black)) { Text("C'est moi : ${p.name}", fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (vm.isHost) HostTools(vm, q)
    }
}

@Composable
private fun PlayerTools(vm: PadViewModel, q: QuizState, playerID: String) {
    val p = q.player(playerID) ?: return
    val g = q.guesses[playerID]
    val open = q.phase.isAnswering && g?.locked != true
    GlassRow(hexColor(p.colorHex).copy(alpha = 0.2f)) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(p.colorHex)))
        Text("  ${p.name}", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
        if (!q.practice) Text("${q.scores[p.id] ?: 0}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
    }
    if (q.blank == null || q.phase in listOf(QuizPhase.board, QuizPhase.intro, QuizPhase.finaleOffer)) return
    val left = q.jokersLeft[playerID] ?: QuizJokerCounts.none
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuizJokerKind.entries.forEach { k ->
            val n = left[k]
            val enabled = n > 0 && open
            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(QuizLook.glass).clickable(enabled = enabled) { vm.quiz(ClientMessage.quizJoker(k, playerID)) }
                .graphicsLayer { alpha = if (enabled) 1f else 0.35f }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(k.icon, null, tint = QuizLook.gold)
                Text(k.title, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(if (n >= QuizJokerCounts.UNLIMITED) "∞" else "×$n", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ vm.quiz(ClientMessage.quizResing(playerID)) }, Modifier.weight(1f), enabled = open) { Icon(Icons.Rounded.Mic, null); Text(" Rechanter") }
        OutlinedButton({ vm.quiz(ClientMessage.quizGuess(List(q.blank.wordCount) { "" }, playerID)) }, Modifier.weight(1f), enabled = open) { Icon(Icons.Rounded.Backspace, null); Text(" Effacer") }
    }
    if (q.phase.isAnswering || q.phase == QuizPhase.locked) HoldToLock(vm.state.value.settings.quiz.holdToLock, g?.locked == true) { vm.quiz(ClientMessage.quizLock(playerID)) }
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
        Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).align(Alignment.CenterStart).background(Color.White.copy(alpha = 0.35f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.Verified, null, tint = Color.Black)
            Text(if (locked) "  Validé" else "  Je valide", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 22.sp)
        }
    }
}

@Composable
private fun HostTools(vm: PadViewModel, q: QuizState) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(QuizLook.glass).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Hôte", fontWeight = FontWeight.Bold, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HostButton(if (q.paused) "Reprendre" else "Pause", if (q.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(if (q.paused) QuizCommand.resume else QuizCommand.pause)) }
            HostButton("Suivant", Icons.Rounded.SkipNext, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.next)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HostButton("Rejouer", Icons.Rounded.Replay, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.replay)) }
            HostButton("Passer", Icons.Rounded.FastForward, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizControl(QuizCommand.skip)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (q.phase.isAnswering) HostButton("Tout valider", Icons.Rounded.Lock, Modifier.weight(1f)) { vm.quiz(ClientMessage.quizLock()) }
            HostButton("Terminer", Icons.Rounded.Stop, Modifier.weight(1f), danger = true) { vm.quiz(ClientMessage.quizControl(QuizCommand.end)) }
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
                            .clickable { vm.quiz(ClientMessage.quizOverride(id, i, !ok)) }.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HostButton(label: String, icon: ImageVector, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier, colors = if (danger) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer) else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
        Icon(icon, null, Modifier.size(18.dp)); Text(" $label", maxLines = 1, style = MaterialTheme.typography.labelLarge)
    }

// MARK: After the game

@Composable
private fun QuizPostGame(vm: PadViewModel, q: QuizState, wide: Boolean, newGame: () -> Unit) {
    var stats by remember { mutableStateOf<QuizStats?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(q.gameID) { delay(300); shown = true; delay(1000); stats = vm.quizStats() }
    val ranked = q.players.sortedByDescending { q.scores[it.id] ?: 0 }
    val left: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QuizWordmark(40)
            q.title?.let { Text(it, color = QuizLook.gold, fontSize = 30.sp, fontWeight = FontWeight.Black) }
            ranked.forEachIndexed { i, p ->
                val score by animateIntAsState(if (shown) q.scores[p.id] ?: 0 else 0, tween(1600, delayMillis = i * 150), label = "score")
                val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(500, delayMillis = i * 150), label = "row")
                GlassRow(hexColor(p.colorHex).copy(alpha = if (i == 0) 0.25f else 0.08f)) {
                    Text("${i + 1}", color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.width(30.dp).graphicsLayer { this.alpha = alpha })
                    Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(p.colorHex)))
                    Text("  ${p.name}", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    if (!q.practice) Text("$score", color = Color.White, fontWeight = FontWeight.Black, fontSize = 32.sp)
                }
            }
            if (q.format == QuizFormat.parcours) GlassRow {
                q.ladder.forEach { r ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(when (r.right) { true -> Icons.Rounded.CheckCircle; false -> Icons.Rounded.Cancel; null -> Icons.Rounded.RadioButtonUnchecked }, null,
                            tint = when (r.right) { true -> QuizLook.right; false -> QuizLook.wrong; null -> Color.White.copy(alpha = 0.4f) })
                        Text("${r.level}", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        r.theme?.let { Text(it, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(newGame, Modifier.height(60.dp), colors = ButtonDefaults.buttonColors(QuizLook.gold, Color.Black)) {
                    Icon(Icons.Rounded.Replay, null); Text("  Nouvelle partie", fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
                if (q.challengeAvailable == true && vm.canControlLive) OutlinedButton({ vm.quiz(ClientMessage.quizControl(QuizCommand.next)) }, Modifier.height(60.dp)) {
                    Icon(Icons.Rounded.EmojiEvents, null); Text("  Défier le tenant du titre", fontSize = 18.sp)
                }
                if (vm.canControlLive) OutlinedButton({ vm.setMode(AppMode.karaoke) }, Modifier.height(60.dp)) {
                    Icon(Icons.Rounded.Mic, null); Text("  Revenir au karaoké", fontSize = 18.sp)
                }
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Toutes vos parties", color = Color.White, fontWeight = FontWeight.Bold)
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
                    val a by animateFloatAsState(1f, tween(400, delayMillis = i * 100), label = "tile")
                    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = a; translationX = (1 - a) * 60f }.clip(RoundedCornerShape(18.dp)).background(QuizLook.glass).padding(14.dp)) {
                        Text(v, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text(l, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.width(320.dp)) { right() }
    } else TwoPanes(false, left, right)
}
