package com.konjed.ray.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import com.konjed.ray.ui.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.rememberCoroutineScope
import com.konjed.ray.ui.TAB_ALL
import com.konjed.ray.ui.TAB_MANUAL
import com.konjed.ray.ui.theme.ThemePrefs
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.konjed.ray.core.Status
import com.konjed.ray.core.Traffic
import com.konjed.ray.data.Profile
import com.konjed.ray.ui.AppViewModel
import com.konjed.ray.ui.Check
import com.konjed.ray.ui.FieldOptions
import com.konjed.ray.ui.Haptics
import com.konjed.ray.ui.components.BirdMood
import com.konjed.ray.ui.components.Cockatiel
import com.konjed.ray.ui.components.KonjedBird
import com.konjed.ray.data.Bytes
import com.konjed.ray.data.Usage
import com.konjed.ray.core.VpnState
import com.konjed.ray.core.formatBytes
import com.konjed.ray.ui.components.Flag
import com.konjed.ray.ui.components.Flags
import com.konjed.ray.ui.Exit
import com.konjed.ray.ui.components.Dot
import com.konjed.ray.ui.components.GlowBadge
import com.konjed.ray.ui.components.SpeedChart
import com.konjed.ray.ui.components.Spinner
import com.konjed.ray.ui.components.splitFlag
import com.konjed.ray.ui.rememberHaptics
import com.konjed.ray.ui.theme.Grotesk
import com.konjed.ray.ui.theme.LabelStyle
import com.konjed.ray.ui.theme.LocalPalette
import com.konjed.ray.ui.theme.Mono
import com.konjed.ray.ui.theme.TABULAR
import kotlinx.coroutines.delay

data class MainActions(
    val onToggleConnection: () -> Unit,
    val onAdd: () -> Unit,
    val onAppearance: () -> Unit,
    val onSettings: () -> Unit,
    val onEdit: (Profile) -> Unit,
    val onShare: (Profile) -> Unit,
    val onDelete: (Profile, Int) -> Unit,
    /** Long-press on a subscription tab. */
    val onSubscription: (com.konjed.ray.data.Subscription) -> Unit = {},
    /** Tapping the cockatiel logo. */
    val onLogo: () -> Unit = {},
    val onJson: (Profile) -> Unit = {},
)

@Composable
fun MainScreen(vm: AppViewModel, a: MainActions) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val status by vm.status.collectAsState()
    val store by vm.store.collectAsState()
    val delays by vm.delays.collectAsState()
    val since by vm.connectedSince.collectAsState()
    val check by vm.check.collectAsState()
    val ready by vm.ready.collectAsState()
    val exit by vm.exit.collectAsState()
    val blocked by vm.blockedReason.collectAsState()
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedId = store.selectedId ?: store.profiles.firstOrNull()?.id
    val active = store.profiles.firstOrNull { it.id == selectedId }

    // haptics for results that arrive later
    LaunchedEffect(check) { when (check) { is Check.Ok -> h.success(); is Check.Failed -> h.error(); else -> {} } }
    // a success buzz the moment the VPN's public IP comes back
    LaunchedEffect(exit) { if (exit is Exit.Known) h.success() }

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding()) {
        Header(when (conn(status, ready)) { Conn.Connecting -> BirdMood.Busy; Conn.Connected -> BirdMood.Happy; else -> BirdMood.Idle }, vm.coreVersion, h, a)
        StatsCard(vm, h, since, status == Status.Connected, expanded) { h.tick(); expanded = !expanded }
        val twoRows by ThemePrefs.twoRows.collectAsState()
        val size by ThemePrefs.size.collectAsState()
        val subNames = remember(store.subs) { store.subs.associate { it.id to it.name } }
        var tab by rememberSaveable { mutableStateOf(TAB_ALL) }
        if (tab != TAB_ALL && tab != TAB_MANUAL && store.subs.none { it.id == tab }) tab = TAB_ALL
        val hasManual = store.profiles.any { it.subId == null }
        if (tab == TAB_MANUAL && (!hasManual || store.subs.isEmpty())) tab = TAB_ALL
        val tabs = buildList {
            add(Triple(TAB_ALL, t("All"), store.profiles.size))
            if (store.subs.isNotEmpty() && hasManual) add(Triple(TAB_MANUAL, t("Manual"), store.profiles.count { it.subId == null }))
            store.subs.forEach { sub -> add(Triple(sub.id, sub.name, store.profiles.count { it.subId == sub.id })) }
        }
        TabStrip(tabs, tab, h, onLong = { id -> store.subs.firstOrNull { it.id == id }?.let { h.heavy(); a.onSubscription(it) } }) { tab = it }
        val shown = remember(store, tab) { vm.profilesFor(tab) }
        var refreshing by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val isSubTab = store.subs.any { it.id == tab }
        PullBox(refreshing, onRefresh = {
            h.tick(); refreshing = true
            scope.launch { vm.pullRefresh(tab); refreshing = false; h.success() }
        }, modifier = Modifier.weight(1f).fillMaxWidth(), isSub = isSubTab, h = h) {
            if (shown.isEmpty()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    KonjedBird(Modifier.width(212.dp), onTap = { h.tap() })
                    Spacer(Modifier.height(14.dp))
                    Text(if (tab == TAB_ALL) t("No servers yet") else t("Nothing here"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (tab == TAB_ALL) t("Tap + to paste a link, scan a QR code or add one manually.") else t("Pull down to update this list."),
                        color = p.muted, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(if (twoRows) 2 else 1), Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 10.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(if (size == 0) 3.dp else 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    gridItems(shown, key = { it.id }) { prof ->
                        val sel = prof.id == selectedId
                        val live = sel && status == Status.Connected && ready
                        val hops = remember(prof, store.profiles) { if (prof.isChain) prof.chain.orEmpty().mapNotNull { id -> store.profiles.firstOrNull { it.id == id } } else emptyList() }
                        val onPick = { h.tick(); vm.select(prof) }
                        val onShare = { h.tap(); a.onShare(prof) }
                        val onEdit = { h.tap(); a.onEdit(prof) }
                        val onDelete = { a.onDelete(prof, store.profiles.indexOfFirst { it.id == prof.id }) }
                        SwipeRow(Modifier.animateItem(), h, onDelete = onDelete, onJson = { a.onJson(prof) }) {
                            if (twoRows) {
                                ServerCard(prof, hops, sel, live, delays[prof.id], size, h, Modifier, onPick, onShare, onEdit,
                                    onTest = { h.tap(); vm.testOne(prof) }, onDelete = { h.heavy(); onDelete() })
                            } else {
                                ServerRow(prof, hops, sel, live, delays[prof.id], size, prof.subId?.let { subNames[it] },
                                    onPick = onPick, onShare = onShare, onEdit = onEdit, onDelete = onDelete)
                            }
                        }
                    }
                }
            }
        }
        BottomCard(status, ready, exit, blocked, check, h, onCheck = { h.tap(); vm.runCheck() }, onToggle = { h.heavy(); a.onToggleConnection() })
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun TabStrip(tabs: List<Triple<String, String, Int>>, current: String, h: Haptics, onLong: (String) -> Unit, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val listState = rememberLazyListState()
    LazyRow(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(tabs, key = { it.first }) { (id, label, count) ->
            val on = id == current
            val bg by animateColorAsState(if (on) p.ink else p.card, tween(220), label = "tabbg")
            val fg by animateColorAsState(if (on) p.onInk else p.ink, tween(220), label = "tabfg")
            Row(Modifier.height(36.dp).clip(RoundedCornerShape(50)).background(bg).border(1.dp, if (on) p.ink else p.line, RoundedCornerShape(50))
                .combinedClickable(onClick = { if (!on) { h.tick(); onPick(id) } }, onLongClick = { onLong(id) }).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, color = fg, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                Text("$count", color = if (on) p.accent else p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = TABULAR))
            }
        }
    }
    LaunchedEffect(current) {
        val i = tabs.indexOfFirst { it.first == current }
        if (i >= 0) listState.animateScrollToItem(i.coerceAtLeast(0))
    }
}

/**
 * Pull down on the list to test the servers (and update a subscription first): an ink circle with the accent
 * spinner, in the app's style, and a little label under it that says what letting go will do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PullBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier, isSub: Boolean = false, h: Haptics? = null,
                    content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val state = rememberPullToRefreshState()
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier, state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(state = state, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter),
                containerColor = p.ink, color = p.accent)
            val f = state.distanceFraction
            val armed = f >= 1f
            LaunchedEffect(armed) { if (armed && !refreshing) h?.tick() }
            if (f > 0.02f || refreshing) {
                val label = when {
                    refreshing -> if (isSub) t("Updating and testing…") else t("Testing servers…")
                    armed -> if (isSub) t("Release to update and test") else t("Release to test servers")
                    else -> if (isSub) t("Pull down to update and test") else t("Pull down to test servers")
                }
                val bg by animateColorAsState(if (armed || refreshing) p.ink else p.card, tween(180), label = "pullbg")
                val fg by animateColorAsState(if (armed || refreshing) p.onInk else p.ink, tween(180), label = "pullfg")
                val threshold = PullToRefreshDefaults.PositionalThreshold
                Text(label, color = fg, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .graphicsLayer {
                            translationY = f * threshold.toPx() + 8.dp.toPx()
                            alpha = (f * 1.6f).coerceIn(0f, 1f)
                            val sc = if (armed) 1f else 0.92f + 0.08f * f.coerceIn(0f, 1f)
                            scaleX = sc; scaleY = sc
                        }
                        .clip(RoundedCornerShape(50)).background(bg).border(1.dp, if (armed || refreshing) p.ink else p.line, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp))
            }
        }) { content() }
}

@Composable
private fun SquareButton(icon: ImageVector, desc: String, h: Haptics, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(13.dp))
        .clickable { h.tap(); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = p.ink, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun Header(mood: BirdMood, version: String, h: Haptics, a: MainActions) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(17.dp)).background(p.ink)
            .clickable(onClickLabel = t("Say hello")) { h.tap(); a.onLogo() }.testTag("logo"), contentAlignment = Alignment.Center) {
            Cockatiel(p.accent, Modifier.size(58.dp), mood = mood)
        }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = t("Say hello")) { h.tap(); a.onLogo() }
            .padding(start = 2.dp, top = 2.dp, bottom = 2.dp).testTag("appName")) {
            Text("Konjed Ray", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.3).sp)
            Text("Xray $version", fontSize = 12.sp, color = p.muted)
        }
        SquareButton(Icons.Rounded.Add, t("Add configuration"), h, a.onAdd)
        SquareButton(Icons.Rounded.Palette, t("Appearance"), h, a.onAppearance)
        SquareButton(Icons.Rounded.Tune, t("Settings"), h, a.onSettings)
    }
}

private fun splitSpeed(bps: Long): Pair<String, String> = when {
    bps < 1024 * 1024 -> "%.1f".format(bps / 1024.0) to "KB/s"
    else -> "%.1f".format(bps / 1048576.0) to "MB/s"
}

@Composable
private fun StatsCard(vm: AppViewModel, h: Haptics, since: Long, on: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    val tr by vm.traffic.collectAsState() // read here, so a fast update only redraws this card
    val step by VpnState.stepMs.collectAsState()
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(on) { while (on) { now.longValue = System.currentTimeMillis(); delay(1000) } }
    val secs = if (on && since > 0) ((now.longValue - since) / 1000).coerceIn(0, 359999) else 0
    val timer = "%02d:%02d:%02d".format(secs / 3600, secs / 60 % 60, secs % 60)
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(300), label = "chev")
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp).fillMaxWidth().clip(shape).background(p.card).border(1.dp, p.line, shape)
        .clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val (u, uu) = splitSpeed(if (on) tr.upSpeed else 0)
            val (d, du) = splitSpeed(if (on) tr.downSpeed else 0)
            Stat(Icons.Rounded.ArrowUpward, p.ink, t("UPLOAD"), u, uu, Modifier.weight(1f))
            Stat(Icons.Rounded.ArrowDownward, p.upload, t("DOWNLOAD"), d, du, Modifier.weight(1.1f))
            Stat(Icons.Rounded.Schedule, p.muted, t("TIME"), timer, "", Modifier.weight(0.95f))
            Box(Modifier.size(30.dp).clip(CircleShape).background(p.soft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ExpandMore, if (expanded) "Collapse" else "Expand", Modifier.size(20.dp).rotate(chevron))
            }
        }
        AnimatedVisibility(expanded,
            enter = expandVertically(tween(420, easing = FastOutSlowInEasing)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(360, easing = FastOutSlowInEasing)) + fadeOut(tween(220))) {
            val maxV = niceMax(tr.history.maxOfOrNull { maxOf(it.first, it.second) } ?: 0)
            Column(Modifier.padding(top = 10.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.soft))
                Row(Modifier.padding(top = 10.dp).height(104.dp)) {
                    Column(Modifier.width(34.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                        Text(axis(maxV), fontSize = 10.sp, color = p.muted); Text(axis(maxV / 2), fontSize = 10.sp, color = p.muted); Text("0", fontSize = 10.sp, color = p.muted)
                    }
                    Spacer(Modifier.width(8.dp))
                    SpeedChart(tr.history, maxV.toFloat(), Modifier.weight(1f).fillMaxSize(), points = 60_000 / step)
                }
                Row(Modifier.padding(top = 6.dp, start = 42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend(p.ink, t("Download")); Legend(p.upload, t("Upload"))
                    Text(if (maxV >= 1048576) t("MB/s · last 60 s") else t("KB/s · last 60 s"), fontSize = 12.sp, color = p.muted,
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                UsagePanel(on)
                SpeedStepPicker(step, h)
            }
        }
    }
}

/** Traffic used: this session, today, this month and in total. */
@Composable
private fun UsagePanel(on: Boolean) {
    val use by Usage.view.collectAsState()
    LaunchedEffect(Unit) { while (true) { Usage.refresh(); delay(60_000) } }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UsageTile(if (on) t("THIS SESSION") else t("LAST SESSION"), use.session, Modifier.weight(1f))
            UsageTile(t("TODAY"), use.today, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UsageTile(t("THIS MONTH"), use.month, Modifier.weight(1f))
            UsageTile(t("TOTAL"), use.total, Modifier.weight(1f))
        }
    }
}

@Composable
private fun UsageTile(label: String, b: Bytes, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(11.dp)).background(p.bg).padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, fontSize = 9.5.sp, letterSpacing = 0.4.sp, color = p.muted, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Ltr { Text(formatBytes(b.sum), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, style = TextStyle(fontFeatureSettings = TABULAR)) }
        Ltr { Text("↑ ${formatBytes(b.up)}  ↓ ${formatBytes(b.down)}", fontSize = 10.5.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = TABULAR)) }
    }
}

/** How often the upload and download speeds update. */
@Composable
private fun SpeedStepPicker(step: Int, h: Haptics) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t("Update speeds every"), fontSize = 12.sp, color = p.muted, modifier = Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(50)).background(p.soft).padding(3.dp)) {
            Usage.speedChoices.forEach { ms ->
                val sel = ms == step
                val bg by animateColorAsState(if (sel) p.ink else p.ink.copy(alpha = 0f), tween(200), label = "stepbg")
                val fg by animateColorAsState(if (sel) p.onInk else p.ink, tween(200), label = "stepfg")
                Box(Modifier.height(30.dp).clip(RoundedCornerShape(50)).background(bg).clickable { if (!sel) { h.tick(); Usage.setSpeedStep(ms) } }
                    .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(when (ms) { 1000 -> t("1 s"); 500 -> t("0.5 s"); else -> t("0.25 s") }, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

private fun niceMax(v: Long): Long {
    val kb = 1024L
    val steps = listOf(50, 100, 250, 500, 1000, 2500, 5000, 10000, 25000, 50000, 100000).map { it * kb }
    return steps.firstOrNull { it >= v } ?: v
}
private fun axis(v: Long) = if (v >= 1048576) "%.0f".format(v / 1048576.0) else "${v / 1024}"

@Composable
private fun Legend(c: Color, label: String) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(14.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(c))
        Text(label, fontSize = 12.sp, color = p.muted)
    }
}

@Composable
private fun Stat(icon: ImageVector, iconTint: Color, label: String, value: String, unit: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(p.soft), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(12.dp))
            }
            Text(label, style = LabelStyle.copy(fontSize = 10.sp, letterSpacing = 0.4.sp), color = p.muted, maxLines = 1, softWrap = false)
        }
        Ltr { Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1,
                style = TextStyle(fontFeatureSettings = TABULAR))
            if (unit.isNotEmpty()) Text(" $unit", fontSize = 11.sp, color = p.muted, maxLines = 1, modifier = Modifier.padding(bottom = 1.dp))
        } }
    }
}

@Composable
private fun SwipeRow(modifier: Modifier, h: Haptics, onDelete: () -> Unit, onJson: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.targetValue) { if (state.targetValue != SwipeToDismissBoxValue.Settled) h.threshold() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val left = if (rtl) SwipeToDismissBoxValue.StartToEnd else SwipeToDismissBoxValue.EndToStart
    LaunchedEffect(state.settledValue) {
        when (state.settledValue) {
            SwipeToDismissBoxValue.Settled -> Unit
            left -> {
                h.tap()
                onJson()
                state.reset()
            }
            else -> {
                h.heavy()
                // Undo can reuse this item's saved state. Clear the swipe before removal.
                state.snapTo(SwipeToDismissBoxValue.Settled)
                onDelete()
            }
        }
    }
    SwipeToDismissBox(state, modifier = modifier, backgroundContent = {
        val direction = state.dismissDirection
        if (direction == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
        val deleting = direction != left
        val start = direction == SwipeToDismissBoxValue.StartToEnd
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
            .background(if (deleting) Color(0xFFB32B36) else Color(0xFF3057A4)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (start) Arrangement.Start else Arrangement.End) {
            Icon(if (deleting) Icons.Rounded.DeleteOutline else Icons.Rounded.Code, null, tint = Color.White)
            Spacer(Modifier.width(6.dp))
            Text(if (deleting) t("Delete") else t("Edit JSON"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
        }
    }) { content() }
}

/** Row sizes for Compact / Medium / Large. */
private data class RowSize(val height: Int, val flag: Int, val name: Float, val icon: Int, val iconBox: Int, val lines: Int)
private val rowSizes = listOf(RowSize(56, 28, 14f, 19, 28, 2), RowSize(70, 34, 15f, 21, 30, 2), RowSize(88, 42, 16.5f, 23, 32, 3))

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ServerRow(prof: Profile, hops: List<Profile>, selected: Boolean, live: Boolean, delay: Long?, size: Int, subName: String?,
                      onPick: () -> Unit, onShare: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val p = LocalPalette.current
    var menu by remember { mutableStateOf(false) }
    val detail = remember(prof) { endpointDetail(prof) }
    val z = rowSizes[size.coerceIn(0, 2)]
    val bg by animateColorAsState(if (selected) p.ink else p.card, tween(250), label = "rowbg")
    val fg by animateColorAsState(if (selected) p.onInk else p.ink, tween(250), label = "rowfg")
    val sub = if (selected) p.inkSub else p.muted
    val shape = RoundedCornerShape(16.dp)
    val ctx = LocalContext.current
    val (_, rest) = splitFlag(prof.name)
    val cc = remember(prof.name, hops) { Flags.countryFor(ctx, (hops.lastOrNull() ?: prof).name) }
    val h by animateDpAsState(z.height.dp, tween(300, easing = FastOutSlowInEasing), label = "rowh")
    val flag by animateDpAsState(z.flag.dp, tween(300, easing = FastOutSlowInEasing), label = "rowf")
    Row(Modifier.fillMaxWidth().heightIn(min = h).clip(shape).background(bg).border(1.dp, if (selected) p.ink else p.line, shape)
        .padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = h).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onPick, onLongClick = { menu = true })
            .padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(flag + 6.dp).clip(CircleShape).background(if (selected) p.accent else Color.Transparent), contentAlignment = Alignment.Center) {
                Flag(cc, flag)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(rest.ifBlank { prof.name }, color = fg, fontWeight = FontWeight.SemiBold, fontSize = z.name.sp, lineHeight = (z.name + 3).sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    AnimatedVisibility(live, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        Row(Modifier.clip(RoundedCornerShape(50)).border(1.dp, p.live, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Dot(p.live, 5.dp); Text(t("ACTIVE"), color = p.live, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(protoOf(prof), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp, color = sub, maxLines = 1)
                    if (prof.isChain) {
                        Spacer(Modifier.width(6.dp)); ChainFlags(hops, sub)
                    } else Text(" · " + (prof.address.ifBlank { t("custom JSON") }), fontSize = if (size == 0) 11.sp else 12.sp, lineHeight = 14.sp, color = sub,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                EndpointLine(detail, sub)
                DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = p.card) {
                    DropdownMenuItem(text = { Text(t("Delete"), color = p.badText) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = p.badText) },
                        onClick = { menu = false; onDelete() })
                }
                if (z.lines >= 3) Text(subName ?: t("Manual"), fontSize = 11.5.sp, color = sub.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
        DelayMark(delay, fg)
        Box(Modifier.width(z.iconBox.dp).height(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onShare), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.IosShare, t("Share %s", prof.name), tint = fg, modifier = Modifier.size(z.icon.dp))
        }
        Spacer(Modifier.width(1.dp))
        Box(Modifier.width(z.iconBox.dp).height(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onEdit), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Edit, t("Edit %s", prof.name), tint = fg, modifier = Modifier.size(z.icon.dp))
        }
    }
}

@Composable
private fun EndpointLine(detail: String, tint: Color) {
    if (detail.isNotEmpty()) Text(detail, fontFamily = Mono, fontSize = 11.sp,
        lineHeight = 14.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

internal fun endpointDetail(profile: Profile): String {
    if (profile.isChain) return ""
    val root = runCatching { Json.parseToJsonElement(profile.customConfig ?: profile.outbound) as? JsonObject }.getOrNull()
    val outbound = if (profile.isCustom) {
        val entries = (root?.get("outbounds") as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
        entries.firstOrNull { (it["tag"] as? JsonPrimitive)?.content == "proxy" }
            ?: entries.firstOrNull { (it["protocol"] as? JsonPrimitive)?.content !in listOf("freedom", "blackhole", "dns") }
    } else root
    val settings = outbound?.get("settings") as? JsonObject
    val server = ((settings?.get("vnext") as? JsonArray)?.firstOrNull() as? JsonObject)
        ?: ((settings?.get("servers") as? JsonArray)?.firstOrNull() as? JsonObject) ?: settings
    val port = (server?.get("port") as? JsonPrimitive)?.content?.toIntOrNull()
        ?: profile.port.takeUnless { profile.isCustom }
    val stream = outbound?.get("streamSettings") as? JsonObject
    val security = (stream?.get("security") as? JsonPrimitive)?.content?.uppercase()
    return listOfNotNull(port?.takeIf { it in 1..65535 }?.toString(),
        security?.takeIf { it == "TLS" || it == "REALITY" }).joinToString(" · ")
}

private fun protoOf(prof: Profile): String =
    (FieldOptions.protoLabel[prof.protocol] ?: prof.protocol.uppercase()) + if (prof.isCustom && prof.protocol != "custom") " · JSON" else ""

/** The servers of a chain as little flags: 🇳🇱 › 🇩🇪 › 🇫🇮 */
@Composable
private fun ChainFlags(hops: List<Profile>, tint: Color) {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        hops.forEachIndexed { i, hop ->
            if (i > 0) Text(if (com.konjed.ray.ui.I18n.rtl) "‹" else "›", color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 2.dp))
            val cc = remember(hop.name) { Flags.countryFor(ctx, hop.name) }
            Flag(cc, 15.dp)
        }
        if (hops.isEmpty()) Text("broken chain", color = tint, fontSize = 12.sp)
    }
}

/** A server in the two-per-row layout. Long-press for Test / Edit / Share / Delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ServerCard(prof: Profile, hops: List<Profile>, selected: Boolean, live: Boolean, delay: Long?, size: Int, h: Haptics, modifier: Modifier,
                       onPick: () -> Unit, onShare: () -> Unit, onEdit: () -> Unit, onTest: () -> Unit, onDelete: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val bg by animateColorAsState(if (selected) p.ink else p.card, tween(250), label = "cardbg")
    val fg by animateColorAsState(if (selected) p.onInk else p.ink, tween(250), label = "cardfg")
    val sub = if (selected) p.inkSub else p.muted
    val shape = RoundedCornerShape(16.dp)
    val (_, rest) = splitFlag(prof.name)
    val cc = remember(prof.name, hops) { Flags.countryFor(ctx, (hops.lastOrNull() ?: prof).name) }
    var menu by remember { mutableStateOf(false) }
    val detail = remember(prof) { endpointDetail(prof) }
    val cardH by animateDpAsState(listOf(116, 132, 150)[size.coerceIn(0, 2)].dp, tween(300, easing = FastOutSlowInEasing), label = "cardh")
    val flagSz = listOf(26, 30, 38)[size.coerceIn(0, 2)].dp
    val nameSz = listOf(13f, 14f, 15.5f)[size.coerceIn(0, 2)].sp
    Box(modifier) {
        Column(Modifier.fillMaxWidth().heightIn(min = cardH).clip(shape).background(bg).border(1.dp, if (selected) p.ink else p.line, shape)
            .combinedClickable(onClick = onPick, onLongClick = { h.heavy(); menu = true })
            .padding(start = 12.dp, end = 4.dp, top = if (size == 0) 4.dp else 6.dp, bottom = 2.dp)) {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(flagSz + 6.dp).clip(CircleShape).background(if (selected) p.accent else Color.Transparent), contentAlignment = Alignment.Center) {
                    Flag(cc, flagSz)
                }
                Spacer(Modifier.weight(1f))
                if (live) Row(Modifier.clip(RoundedCornerShape(50)).border(1.dp, p.live, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Dot(p.live, 5.dp); Text(t("ACTIVE"), color = p.live, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                } else DelayMark(delay, fg)
            }
            Spacer(Modifier.height(if (size == 0) 2.dp else 4.dp))
            Text(rest.ifBlank { prof.name }, color = fg, fontWeight = FontWeight.SemiBold, fontSize = nameSz, lineHeight = 17.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp, end = 8.dp)) {
                Text(protoOf(prof), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp, color = sub, maxLines = 1)
                if (prof.isChain) { Spacer(Modifier.width(6.dp)); ChainFlags(hops, sub) }
                else if (prof.address.isNotBlank()) Text(" · " + prof.address, fontSize = 11.sp, lineHeight = 14.sp,
                    color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            EndpointLine(detail, sub)
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (live) DelayMark(delay, fg)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onShare), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.IosShare, t("Share %s", prof.name), tint = fg, modifier = Modifier.size(19.dp))
                }
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onEdit), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Edit, t("Edit %s", prof.name), tint = fg, modifier = Modifier.size(19.dp))
                }
            }
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = p.card, shape = RoundedCornerShape(14.dp)) {
            DropdownMenuItem(text = { Text(t("Test")) }, leadingIcon = { Icon(Icons.Rounded.Speed, null) }, onClick = { menu = false; onTest() })
            DropdownMenuItem(text = { Text(t("Edit")) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
            DropdownMenuItem(text = { Text(t("Share")) }, leadingIcon = { Icon(Icons.Rounded.IosShare, null) }, onClick = { menu = false; onShare() })
            DropdownMenuItem(text = { Text(t("Delete"), color = p.badText) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = p.badText) },
                onClick = { menu = false; onDelete() })
        }
    }
}

/** Numbers with units (142 ms, 0.0 KB/s) read left to right in every language. */
@Composable
private fun Ltr(content: @Composable () -> Unit) =
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr, content = content)

@Composable
private fun DelayMark(ms: Long?, fg: Color) = Ltr {
    val p = LocalPalette.current
    Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        when (ms) {
            -2L -> Spinner(p.line, fg, size = 12.dp, stroke = 2.dp)
            else -> {
                val c = when { ms == null -> p.muted; ms < 0 -> p.bad; ms < 300 -> p.good; ms < 800 -> p.mid; else -> p.bad }
                Dot(c, 6.dp)
                Text(when { ms == null -> t("— ms"); ms < 0 -> "timeout"; else -> "$ms ms" }, color = fg.copy(alpha = 0.8f),
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(fontFeatureSettings = TABULAR))
            }
        }
    }
}

/** What the connection card shows. "Connected" only once the VPN's IP has come back. */
private enum class Conn { Off, Connecting, Connected, Blocked }

private fun conn(status: Status, ready: Boolean) = when (status) {
    Status.Disconnected, Status.Disconnecting -> Conn.Off
    Status.Connecting -> Conn.Connecting
    Status.Connected -> if (ready) Conn.Connected else Conn.Connecting
    Status.Blocked -> Conn.Blocked
}

/** One shared, soft transition for everything in the card: fade + a small slide, and the size eases along. */
private fun <S> AnimatedContentTransitionScope<S>.soft(): ContentTransform =
    (fadeIn(tween(240, delayMillis = 70)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
        (fadeOut(tween(150)) + slideOutVertically(tween(220)) { -it / 5 }) using
        SizeTransform(clip = false) { _, _ -> tween(320, easing = FastOutSlowInEasing) }

@Composable
private fun BottomCard(status: Status, ready: Boolean, exit: Exit, blocked: String?, check: Check, h: Haptics, onCheck: () -> Unit, onToggle: () -> Unit) {
    val p = LocalPalette.current
    val c = conn(status, ready)
    val shape = RoundedCornerShape(22.dp)
    val known = exit as? Exit.Known
    val canOpen = c == Conn.Connected && known != null
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(canOpen) { if (!canOpen) open = false }
    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp).fillMaxWidth().clip(shape).background(p.card).border(1.dp, p.line, shape)
        .animateContentSize(tween(320, easing = FastOutSlowInEasing))
        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
        // slim handle: swipe up for where your IP appears to be, swipe down to close
        val handleColor by animateColorAsState(if (canOpen) p.line else p.soft, tween(300), label = "handle")
        val handleW by animateDpAsState(if (canOpen) 32.dp else 24.dp, tween(300), label = "handlew")
        var drag by remember { mutableStateOf(0f) }
        Box(Modifier.fillMaxWidth().height(16.dp).testTag("ipHandle")
            .pointerInput(canOpen) {
                if (canOpen) detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = { if (drag < -18f && !open) { open = true; h.tick() } else if (drag > 18f && open) { open = false; h.tick() } },
                ) { _, dy -> drag += dy }
            }
            .clickable(enabled = canOpen, indication = null, interactionSource = remember { MutableInteractionSource() }) { h.tick(); open = !open },
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(handleW).height(4.dp).clip(RoundedCornerShape(4.dp)).background(handleColor))
        }
        AnimatedVisibility(open && known != null,
            enter = expandVertically(tween(380, easing = FastOutSlowInEasing)) + fadeIn(tween(260, 80)),
            exit = shrinkVertically(tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(160))) {
            if (known != null) GeoPanel(known, h)
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = c == Conn.Connected, onClick = onCheck)
            .padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("YOUR IP"), style = LabelStyle.copy(fontSize = 10.sp), color = p.muted)
                val ipKey: Any = when (c) { Conn.Connected -> exit; else -> c }
                AnimatedContent(ipKey, transitionSpec = { soft() }, label = "ip") { k ->
                    when {
                        k == Conn.Blocked -> Text(t("Blocked"), color = p.badText, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        k is Exit.Known -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (k.country != null) Flag(k.country, 18.dp)
                            Text(k.ip, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = if (k.ip.length > 18) 12.sp else 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        k is Exit.Failed -> Text(t("Couldn't find it"), color = p.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        k == Conn.Connecting || k is Exit -> Text(t("Finding…"), color = p.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        else -> Text(t("Connect to get a new IP"), color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            val stateKey: Any = when (c) { Conn.Connected -> check; else -> c }
            AnimatedContent(stateKey, transitionSpec = { soft() }, contentAlignment = Alignment.CenterEnd, label = "check") { st ->
                when (st) {
                    Conn.Off -> Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Dot(p.muted, 7.dp); Text(t("Not connected"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
                        }
                        Text(t("tap Connect below"), fontSize = 11.sp, color = p.muted)
                    }
                    Conn.Connecting -> Text(t("Connecting…"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
                    Conn.Blocked -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 160.dp)) {
                            Text(t("Kill switch on"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.badText)
                            Text(blocked ?: t("Pick another server"), fontSize = 11.sp, color = p.muted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        GlowBadge(p.bad, ok = false, size = 40.dp)
                    }
                    Check.Idle -> Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Dot(p.good, 7.dp); Text(t("Connected"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.okText)
                        }
                        Text(t("tap to check connection"), fontSize = 11.sp, color = p.muted)
                    }
                    Check.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t("Checking…"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Spinner(p.soft, p.ink, size = 22.dp) }
                    }
                    is Check.Ok -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Ltr { Row(verticalAlignment = Alignment.Bottom) {
                                Text("${st.ms}", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 17.sp, style = TextStyle(fontFeatureSettings = TABULAR))
                                Text(" ms", fontSize = 11.sp, color = p.muted, modifier = Modifier.padding(bottom = 2.dp))
                            } }
                            Text(t("Connection OK"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.okText)
                        }
                        GlowBadge(p.good, ok = true, size = 40.dp)
                    }
                    is Check.Failed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 150.dp)) {
                            Text(t("Check failed"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.badText)
                            Text(st.reason, fontSize = 11.sp, color = p.muted, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        GlowBadge(p.bad, ok = false, size = 40.dp)
                    }
                    else -> Spacer(Modifier)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        ConnectButton(c, status == Status.Disconnecting, onToggle)
    }
}

/** Where your VPN IP appears to be: a compact card of tiles instead of raw JSON. */
@Composable
private fun GeoPanel(k: Exit.Known, h: Haptics) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val g = k.geo
    Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Flag(k.country, 30.dp)
            Column(Modifier.weight(1f)) {
                Text(k.ip, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val place = listOfNotNull(g?.city, g?.country).joinToString(", ")
                if (place.isNotEmpty()) Text(place, fontSize = 11.5.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).clickable {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(k.ip)); h.success()
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ContentCopy, t("Copy IP"), tint = p.muted, modifier = Modifier.size(18.dp))
            }
        }
        if (g != null) {
            val tiles = listOfNotNull(
                listOfNotNull(g.region?.let { r -> g.regionCode?.let { "$r ($it)" } ?: r }, g.postal).joinToString(" · ").takeIf { it.isNotEmpty() }
                    ?.let { Triple(Icons.Rounded.Place, t("LOCATION"), it) },
                listOfNotNull(g.isp ?: g.org, g.asn?.let { "AS$it" }).joinToString(" · ").takeIf { it.isNotEmpty() }
                    ?.let { Triple(Icons.Rounded.Business, t("PROVIDER"), it) },
                g.timezone?.let { Triple(Icons.Rounded.Schedule, t("TIME ZONE"), it) },
                if (g.lat != null && g.lon != null) Triple(Icons.Rounded.Public, t("COORDINATES"),
                    "\u2066%.2f° %s, %.2f° %s\u2069".format(java.util.Locale.US, kotlin.math.abs(g.lat), if (g.lat >= 0) "N" else "S", kotlin.math.abs(g.lon), if (g.lon >= 0) "E" else "W")) else null,
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (icon, label, value) ->
                        val isMap = label == t("COORDINATES")
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(p.bg)
                            .clickable(enabled = isMap) {
                                h.tap()
                                runCatching {
                                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("geo:${g.lat},${g.lon}?q=${g.lat},${g.lon}")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }.padding(horizontal = 9.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(icon, null, tint = p.muted, modifier = Modifier.size(11.dp))
                                Text(label, fontSize = 9.5.sp, letterSpacing = 0.4.sp, color = p.muted, fontWeight = FontWeight.SemiBold)
                            }
                            Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** A thin power symbol, used for both Connect (accent) and Disconnect (red), always the same size. */
@Composable
private fun PowerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = 2.dp.toPx()
        val c = center; val r = size.minDimension * 0.38f
        drawArc(color, -60f, 300f, false, topLeft = Offset(c.x - r, c.y - r + 1.dp.toPx()), size = Size(r * 2, r * 2),
            style = Stroke(w, cap = StrokeCap.Round))
        drawLine(color, Offset(c.x, size.height * 0.1f), Offset(c.x, c.y), w, StrokeCap.Round)
    }
}

@Composable
private fun ConnectButton(c: Conn, stopping: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val on = c == Conn.Connected || c == Conn.Blocked
    val shape = RoundedCornerShape(17.dp)
    val bg by animateColorAsState(if (on) p.card else p.ink, tween(380), label = "cbg")
    val fg by animateColorAsState(if (on) p.ink else p.onInk, tween(380), label = "cfg")
    val border by animateColorAsState(if (on) p.ink else p.ink.copy(alpha = 0f), tween(380), label = "cbd")
    Row(Modifier.fillMaxWidth().height(51.dp).clip(shape).background(bg).border(BorderStroke(1.5.dp, border), shape)
        .clickable(enabled = !stopping, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        AnimatedContent(if (stopping) "stop" else c.name, transitionSpec = { soft() }, label = "btn") { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (s) {
                    "Connecting", "stop" -> {
                        Spinner(p.inkMuted, p.accent, size = 18.dp)
                        Text(if (s == "stop") t("Stopping…") else t("Connecting…"), color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    "Connected", "Blocked" -> {
                        PowerGlyph(Color(0xFFE03434))
                        Text(t("Disconnect"), color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    else -> {
                        PowerGlyph(p.accent)
                        Text(t("Connect"), color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
