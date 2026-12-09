package io.github.yohann69.sing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun App(vm: PadViewModel, scan: () -> Unit) {
    val saved by vm.saved.collectAsState()
    val toast by vm.toast.collectAsState()
    Box(Modifier.fillMaxSize().background(Ember.background)) {
        val state by vm.state.collectAsState()
        when {
            saved == null -> ConnectScreen(vm, scan)
            state.effectiveMode == null -> ModePickerScreen(vm)
            state.effectiveMode == io.github.yohann69.sing.protocol.AppMode.quiz -> QuizMain(vm)
            else -> Main(vm)
        }
        toast?.let {
            LaunchedEffect(it) { delay(2800); vm.clearToast() }
            Snackbar(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(16.dp)) { Text(tr(it)) }
        }
        val update by vm.update.collectAsState()
        update?.let { u ->
            Snackbar(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp).padding(bottom = 72.dp),
                action = { TextButton({ vm.dismissUpdate() }) { Text(tr("OK")) } }) { Text(u) }
        }
    }
}

private enum class Page(val label: String) { Search("Search"), Stage("Stage"), Tonight("Tonight") }
private enum class Sub(val label: String) { ForYou("For you"), Stats("Stats"), Settings("Settings") }

/** Three pages side by side, swiped like a music app: search on the left, the stage in the middle, tonight on the right. */
@Composable
fun Main(vm: PadViewModel) {
    val pager = rememberPagerState(Page.Stage.ordinal) { Page.entries.size }
    val scope = rememberCoroutineScope()
    var sub by rememberSaveable { mutableStateOf<Sub?>(null) }
    var panel by remember { mutableStateOf<LiveTab?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val me by vm.singerId.collectAsState()
    val state by vm.state.collectAsState()
    val connected by vm.connected.collectAsState()
    val wide = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    LaunchedEffect(state.singers, me) { if (state.singers.isNotEmpty() && state.singers.none { it.id == me }) picking = true }
    BackHandler(sub == null && pager.currentPage != Page.Stage.ordinal) { scope.launch { pager.animateScrollToPage(Page.Stage.ordinal) } }
    BackHandler(sub != null) { sub = null }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(pager.currentPage, pager.isScrollInProgress, panel, sub) { focus.clearFocus(); keyboard?.hide() }
    val goStage: () -> Unit = { scope.launch { pager.animateScrollToPage(Page.Stage.ordinal) } }

    Box(Modifier.fillMaxSize().background(Ember.background)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f)).padding(4.dp)) {
                    Page.entries.forEach { p ->
                        val on = pager.currentPage == p.ordinal
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) Ember.accent.copy(alpha = 0.32f) else Color.Transparent)
                                .clickable { scope.launch { pager.animateScrollToPage(p.ordinal) } }.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(when (p) { Page.Search -> Icons.Rounded.Search; Page.Stage -> Icons.Rounded.Mic; Page.Tonight -> Icons.Rounded.Celebration }, null, Modifier.size(18.dp), tint = if (on) Ember.accentSoft else Ember.text.copy(alpha = 0.75f))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(p.label) + if (p == Page.Tonight && !wide && state.queue.isNotEmpty()) " ${state.queue.size}" else "", fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
                if (!connected) Icon(Icons.Rounded.WifiOff, tr("Reconnecting…"), Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.error)
                if (wide) Box(Modifier.padding(start = 8.dp)) { ModeChip(vm) }
                val singer = state.singers.firstOrNull { it.id == me }
                Row(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f)).clickable { picking = true }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (singer != null) { SingerDot(singer, 14); Spacer(Modifier.width(6.dp)); Text(singer.name, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    else Icon(Icons.Rounded.PersonAdd, tr("Who's singing?"))
                }
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, tr("More")) }
                    DropdownMenu(menu, { menu = false }) {
                        if (vm.canControlLive) DropdownMenuItem({ Text("Passer à La Suite !") }, { menu = false; vm.setMode(io.github.yohann69.sing.protocol.AppMode.quiz) }, leadingIcon = { Icon(Icons.Rounded.Quiz, null) })
                        DropdownMenuItem({ Text(tr("Live settings")) }, { menu = false; panel = LiveTab.Sync }, leadingIcon = { Icon(Icons.Rounded.Tune, null) })
                        Sub.entries.forEach { s ->
                            DropdownMenuItem({ Text(tr(s.label)) }, { menu = false; sub = s }, leadingIcon = {
                                Icon(when (s) { Sub.ForYou -> Icons.Rounded.AutoAwesome; Sub.Stats -> Icons.Rounded.BarChart; Sub.Settings -> Icons.Rounded.Settings }, null)
                            })
                        }
                    }
                }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1, key = { it }) { page ->
                when (Page.entries[page]) {
                    Page.Search -> SearchPage(vm)
                    Page.Stage -> StageScreen(vm, wide) { panel = it }
                    Page.Tonight -> TonightPage(vm, wide) { adding = true }
                }
            }
            if (pager.currentPage != Page.Stage.ordinal) MiniPlayer(vm, goStage)
        }
        AnimatedVisibility(sub != null, enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            val s = sub ?: Sub.Settings
            Column(Modifier.fillMaxSize().background(Ember.background).safeDrawingPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    IconButton({ sub = null }) { Icon(Icons.Rounded.Close, tr("Close")) }
                    Text(tr(s.label), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.weight(1f)) {
                    when (s) {
                        Sub.ForYou -> ForYouScreen(vm)
                        Sub.Stats -> StatsScreen(vm)
                        Sub.Settings -> SettingsScreen(vm) { panel = it }
                    }
                }
            }
        }
    }
    panel?.let { LivePanel(vm, it) { panel = null } }
    if (picking) SingerPicker(vm) { picking = false }
    if (adding) SingerPicker(vm, create = true) { adding = false }
    ScoreShowOverlay(vm)
}
