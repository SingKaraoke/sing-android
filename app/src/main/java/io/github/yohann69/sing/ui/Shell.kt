package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.say
import io.github.yohann69.sing.protocol.AppMode
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.tr
import io.github.yohann69.sing.watch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun App(vm: PadViewModel, scan: () -> Unit) {
    val saved by vm.saved.collectAsState()
    val connected by vm.connected.collectAsState()
    val toast by vm.toast.collectAsState()
    val update by vm.update.collectAsState()
    val mode = vm.watch { it.effectiveMode }
    Box(Modifier.fillMaxSize().background(Show.night)) {
        val screen = when { saved == null -> "connect"; mode == null -> "mode"; else -> mode.name }
        AnimatedContent(screen, transitionSpec = { (fadeIn(tween(260)) + slideInVertically(spring(0.8f, 300f)) { it / 12 }) togetherWith fadeOut(tween(160)) }, label = "app") { s ->
            when (s) {
                "connect" -> SingTheme(Room.Stage) { ConnectScreen(vm, scan) }
                "mode" -> SingTheme(Room.Quiz) { ModePickerScreen(vm) }
                "quiz" -> SingTheme(Room.Quiz) { QuizMain(vm) }
                "show" -> SingTheme(Room.Games) { ShowMain(vm) }
                else -> Main(vm)
            }
        }
        // The Mac is given a moment before the banner: a short Wi-Fi hiccup should not flash.
        var lost by remember { mutableStateOf(false) }
        LaunchedEffect(connected, saved) { if (connected || saved == null) lost = false else { delay(1500); lost = true } }
        ToastPill(toast ?: if (lost) tr("Reconnecting…") else null, if (toast == null) Show.brick else Show.cream)
        LaunchedEffect(toast) { if (toast != null) { delay(2600); vm.clearToast() } }
        update?.let { u ->
            Block(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(20.dp), Show.cream, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(u, Modifier.widthIn(max = 640.dp).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    BigButton(tr("OK"), height = 48.dp, color = Show.tangerine) { vm.dismissUpdate() }
                }
            }
        }
        PinDialog(vm)
        val again by vm.again.collectAsState()
        again?.let { a ->
            AskDialog(tr("Already in the queue"), "${a.song.title} · n°${a.place}" + if (a.singers.isEmpty()) "" else " · ${a.singers}", tr("Add it again"), Icons.Rounded.QueueMusic, Show.butter, { vm.dismissAgain() }) { a.add() }
        }
    }
}

// MARK: Frame

data class NavItem(val id: String, val label: String, val icon: ImageVector, val color: Color)

/** The frame every mode lives in: on a tablet a rail with the mode, the places and who is singing; a bar at the bottom on a phone. */
@Composable
fun ShowFrame(vm: PadViewModel, mode: AppMode, items: List<NavItem>, selected: String?, onSelect: (String) -> Unit, pickSinger: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val me by vm.singerId.collectAsState()
    val singer = vm.watch(me) { st -> st.singers.firstOrNull { it.id == me } }
    var asking by remember { mutableStateOf<AppMode?>(null) }
    var choosing by remember { mutableStateOf(false) }
    if (isWide) Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.width(112.dp).fillMaxHeight().padding(start = 16.dp, top = 20.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ModeSwitch(mode, vm.canControlLive) { asking = it }
            Spacer(Modifier.weight(1f))
            items.forEach { NavButton(it, it.id == selected) { onSelect(it.id) } }
            Spacer(Modifier.weight(1f))
            MeButton(singer, pickSinger)
        }
        Box(Modifier.weight(1f).fillMaxHeight(), content = content)
    } else Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftButton(mode.title, mode.icon, enabled = vm.canControlLive) { choosing = true }
            Spacer(Modifier.weight(1f))
            if (singer != null) Face(singer, 48, Modifier.press(onClick = pickSinger)) else RoundButton(Icons.Rounded.PersonAdd, tr("Who's singing?"), size = 48.dp, onClick = pickSinger)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        Row(Modifier.fillMaxWidth().background(Show.deep).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEach { NavButton(it, it.id == selected, 60.dp) { onSelect(it.id) } }
        }
    }
    if (choosing) androidx.compose.ui.window.Dialog({ choosing = false }) {
        HideSystemBars()
        Block(corner = 40.dp, padding = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { AppMode.entries.forEach { m -> BigButton(m.title, m.icon, Modifier.fillMaxWidth(), 72.dp, m.color, m != mode) { choosing = false; vm.setMode(m) } } }
        }
    }
    asking?.let { m ->
        AskDialog(when (m) { AppMode.quiz -> say("Passer à La Suite !"); AppMode.show -> say("Passer au Grand Show"); AppMode.karaoke -> say("Passer au karaoké") }, say("Tous les écrans changent de mode."), say("On y va"), m.icon, m.color, { asking = null }) { vm.setMode(m) }
    }
}

@Composable
private fun ModeSwitch(mode: AppMode, enabled: Boolean, pick: (AppMode) -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(36.dp)).background(Show.deep).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppMode.entries.forEach { m ->
            val on = m == mode
            Column(Modifier.width(84.dp).press(enabled && !on) { pick(m) }.clip(RoundedCornerShape(30.dp)).background(if (on) m.color else Color.Transparent).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                val ink = if (on) Show.ink else Show.muted
                Icon(m.icon, null, Modifier.size(28.dp), tint = ink)
                Text(m.title, Modifier.padding(horizontal = 8.dp), color = ink, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun NavButton(item: NavItem, on: Boolean, size: Dp = 68.dp, onClick: () -> Unit) {
    val k = animateFloatAsState(if (on) 1f else 0f, spring(0.45f, 380f), label = "nav")
    val ink by animateColorAsState(if (on) Show.ink else Show.muted, label = "ink")
    Column(Modifier.width(size + 12.dp).press(depth = 0.9f, onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size * 0.88f), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { scaleX = k.value; scaleY = k.value; rotationZ = (1 - k.value) * -90f }.background(item.color, Forms.cookie))
            Icon(item.icon, null, Modifier.size(size * 0.42f), tint = ink)
        }
        Text(item.label, color = if (on) Show.cream else Show.muted, fontSize = 13.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun MeButton(singer: Singer?, onClick: () -> Unit) {
    Column(Modifier.press(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        if (singer != null) Face(singer, 68) else Box(Modifier.size(68.dp).background(Show.raised, Forms.cookie), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(30.dp)) }
        Text(singer?.name ?: tr("Who's singing?"), Modifier.width(92.dp).padding(top = 4.dp), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** A question with one clear answer, over the page. */
@Composable
fun AskDialog(title: String, text: String?, yes: String, icon: ImageVector, color: Color, dismiss: () -> Unit, content: (@Composable ColumnScope.() -> Unit)? = null, enabled: Boolean = true, stay: Boolean = false, onYes: () -> Unit) {
    androidx.compose.ui.window.Dialog(dismiss) {
        HideSystemBars()
        Block(Modifier.widthIn(max = 560.dp), corner = 40.dp, padding = 28.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Box(Modifier.size(84.dp).background(color, Forms.cookie), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(42.dp), tint = Show.ink) }
                Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                text?.let { Text(it, color = Show.muted, textAlign = TextAlign.Center) }
                content?.invoke(this)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftButton(tr(if (stay) "Close" else "Cancel"), modifier = Modifier.weight(1f), height = 60.dp, onClick = dismiss)
                    BigButton(yes, modifier = Modifier.weight(1f), height = 60.dp, color = color, enabled = enabled) { if (!stay) dismiss(); onYes() }
                }
            }
        }
    }
}

// MARK: Karaoke

private enum class Page(val label: String, val icon: ImageVector, val room: Room) {
    Search("Search", Icons.Rounded.Search, Room.Search), Stage("Stage", Icons.Rounded.Mic, Room.Stage), Tonight("Tonight", Icons.Rounded.Celebration, Room.Tonight)
}
private enum class Sub(val label: String, val icon: ImageVector, val room: Room) {
    Stats("Stats", Icons.Rounded.BarChart, Room.Stats), Settings("Settings", Icons.Rounded.Settings, Room.Settings)
}

/** Three pages side by side, swiped like a music app: search on the left, the stage in the middle, tonight on the right. */
@Composable
fun Main(vm: PadViewModel) {
    val pager = rememberPagerState(Page.Stage.ordinal) { Page.entries.size }
    val scope = rememberCoroutineScope()
    var sub by rememberSaveable { mutableStateOf<Sub?>(null) }
    var panel by remember { mutableStateOf<LiveTab?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val me by vm.singerId.collectAsState()
    val nobody = vm.watch(me) { st -> st.singers.isNotEmpty() && st.singers.none { it.id == me } }
    LaunchedEffect(nobody) { if (nobody) picking = true }
    fun go(p: Page) { sub = null; scope.launch { pager.animateScrollToPage(p.ordinal, animationSpec = spring(0.9f, 500f)) } }
    BackHandler(sub == null && pager.currentPage != Page.Stage.ordinal) { go(Page.Stage) }
    BackHandler(sub != null) { sub = null }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(pager.currentPage, pager.isScrollInProgress, panel, sub) { focus.clearFocus(); keyboard?.hide() }
    val wide = isWide
    val tr1 = Page.entries.map { NavItem(it.name, tr(it.label), it.icon, it.room.accent) } + Sub.entries.map { NavItem(it.name, tr(it.label), it.icon, it.room.accent) }
    val room = sub?.room ?: Page.entries[pager.targetPage].room

    SingTheme(room) {
        ShowBackdrop(shift = { (Page.Stage.ordinal - pager.currentPage - pager.currentPageOffsetFraction) * 0.12f })
        ShowFrame(vm, AppMode.karaoke, tr1, sub?.name ?: Page.entries[pager.targetPage].name, { id ->
            Page.entries.firstOrNull { it.name == id }?.let(::go) ?: run { sub = Sub.valueOf(id) }
        }, { picking = true }) {
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1, key = { it }) { page ->
                    val p = Page.entries[page]
                    SingTheme(p.room) {
                        when (p) {
                            Page.Search -> SearchPage(vm)
                            Page.Stage -> StageScreen(vm, wide, { pager.currentPage == Page.Stage.ordinal && sub == null || pager.isScrollInProgress }, { go(Page.Search) }) { panel = it }
                            Page.Tonight -> TonightPage(vm, wide) { adding = true }
                        }
                    }
                }
                AnimatedVisibility(pager.targetPage != Page.Stage.ordinal) { SingTheme(Room.Stage) { MiniPlayer(vm) { go(Page.Stage) } } }
            }
            AnimatedVisibility(sub != null, enter = slideInVertically(spring(0.85f, 400f)) { it / 6 } + fadeIn(tween(160)), exit = slideOutVertically(tween(200)) { it / 6 } + fadeOut(tween(160))) {
                var last by remember { mutableStateOf(sub ?: Sub.Settings) }
                LaunchedEffect(sub) { sub?.let { last = it } }
                Box(Modifier.fillMaxSize().background(Show.night)) {
                    when (sub ?: last) {
                        Sub.Stats -> StatsScreen(vm) { sub = null }
                        Sub.Settings -> SettingsScreen(vm, close = { sub = null }) { panel = it }
                    }
                }
            }
        }
    }
    panel?.let { SingTheme(Room.Stage) { LivePanel(vm, it) { panel = null } } }
    if (picking) SingTheme(Room.Tonight) { SingerPicker(vm) { picking = false } }
    if (adding) SingTheme(Room.Tonight) { SingerPicker(vm, create = true) { adding = false } }
    SingTheme(Room.Stage) { ScoreShowOverlay(vm) }
}
