package os.nexora

import android.app.ActivityOptions
import android.appwidget.*
import android.content.*
import android.net.Uri
import android.provider.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

private val Squircle = RoundedCornerShape(34)

/** Accueil. [pos] va de -1 (centre de contrôle) à 0 (accueil) puis 1 (toutes les apps) et suit le doigt. */
@Composable fun Home(a: HomeActivity) {
    val app = a.nexora; val prefs = app.prefs; val scope = rememberCoroutineScope(); val pos = remember { Animatable(0f) }; val haptic = LocalHapticFeedback.current; val focus = LocalFocusManager.current
    var search by remember { mutableStateOf(false) }; var menu by remember { mutableStateOf<AppInfo?>(null) }; var picker by remember { mutableStateOf(false) }; val pages = rememberPagerState { 2 }
    val energy by animateFloatAsState(if (a.ai.open) 1f else 0f, tween(500), label = "énergie"); val enter = remember { Animatable(0f) }
    fun go(to: Float) { if (to != 1f) { search = false; focus.clearFocus() }; if (to == -1f) a.sys.refresh(); scope.launch { pos.animateTo(to, Nx.spring()) } }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(900, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    LaunchedEffect(a.homePress) { if (a.homePress > 0) { menu = null; picker = false; if (a.ai.open) a.ai.hide(); if (pos.value != 0f) go(0f) else pages.animateScrollToPage(0) } }
    BackHandler { when { menu != null -> menu = null; picker -> picker = false; a.ai.open -> a.ai.hide(); pos.value != 0f -> go(0f); else -> scope.launch { pages.animateScrollToPage(0) } } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = constraints.maxHeight.toFloat()
        if (prefs.living) LivingWallpaper({ energy }, { pages.currentPage + pages.currentPageOffsetFraction }, pos.value == 0f || a.ai.open)
        val drag = Modifier.draggable(rememberDraggableState { d -> val lo = if (pos.value > 0f) 0f else -1f; val hi = if (pos.value < 0f) 0f else 1f; scope.launch { pos.snapTo((pos.value - d / (h * .55f)).coerceIn(lo, hi)) } }, Orientation.Vertical, onDragStopped = { v ->
            val target = when { v < -900 -> if (pos.value < 0) 0f else 1f; v > 900 -> if (pos.value > 0) 0f else -1f; pos.value > .35f -> 1f; pos.value < -.35f -> -1f; else -> 0f }; if (target != 0f) haptic.performHapticFeedback(HapticFeedbackType.LongPress); go(target) })
        val away = max(abs(pos.value), energy)
        Column(Modifier.fillMaxSize().then(drag).graphicsLayer { val k = 1 - away * .08f; scaleX = k; scaleY = k; alpha = (1 - away * 1.25f).coerceIn(0f, 1f) }.then(if (away > .02f) Modifier.blur((away * 18).dp) else Modifier).then(if (pos.targetValue != 0f || a.ai.open) Modifier.clearAndSetSemantics { } else Modifier).pointerInput(Unit) { detectTapGestures(onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); a.sys.go(Intent(a, SettingsActivity::class.java)) }) }.safeDrawingPadding()) {
            HorizontalPager(pages, Modifier.weight(1f)) { p -> if (p == 0) FirstPage(a, enter.value, { search = true; go(1f) }) { menu = it } else WidgetPage(a) { picker = true } }
            Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 10.dp), Arrangement.spacedBy(6.dp)) { repeat(2) { i -> Box(Modifier.size(if (pages.currentPage == i) 20.dp else 5.dp, 5.dp).background(if (pages.currentPage == i) Color.White else Color(0x80FFFFFF), CircleShape)) } }
            Dock(a) { menu = it }
        }
        if (pos.value > 0f) Drawer(a, pos.value, search, drag, { go(0f) }) { menu = it }
        if (pos.value < 0f) Panel(a, -pos.value, drag) { go(0f) }
        if (energy > .01f) AiScreen(a.ai, energy)
        menu?.let { AppMenu(a, it) { menu = null } }
        if (picker) WidgetPicker(a) { picker = false }
    }
}

@Composable private fun FirstPage(a: HomeActivity, enter: Float, onSearch: () -> Unit, onMenu: (AppInfo) -> Unit) = Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    fun Modifier.rise(i: Int) = graphicsLayer { val t = ((enter * 1.5f) - i * .08f).coerceIn(0f, 1f); translationY = (1 - t) * 90; alpha = t; scaleX = .9f + .1f * t; scaleY = scaleX }
    Row(Modifier.padding(top = 8.dp).weight(.42f, false).heightIn(max = 230.dp).fillMaxHeight(), Arrangement.spacedBy(12.dp)) { DateTile(a, Modifier.weight(1f).rise(0)); ClockTile(a, Modifier.weight(1f).rise(1)) }
    Spacer(Modifier.height(12.dp)); BatteryTile(a, Modifier.rise(2)); Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().rise(3).height(54.dp).press("Rechercher", onClick = onSearch).glass(CircleShape).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { Glyph(Ic.SEARCH, 21.dp, Nx.Sky); T("Rechercher", 17, 450, Nx.Soft, Modifier.padding(start = 12.dp)) }
    Spacer(Modifier.weight(.05f)); HomeGrid(a, Modifier.weight(.45f).rise(4), onMenu)
}
@Composable private fun now(): Date { var d by remember { mutableStateOf(Date()) }; LaunchedEffect(Unit) { while (true) { delay(1000 - System.currentTimeMillis() % 1000); d = Date() } }; return d }
private fun Date.f(p: String) = SimpleDateFormat(p, Locale.FRANCE).format(this).replaceFirstChar { it.uppercase() }

@Composable private fun DateTile(a: HomeActivity, m: Modifier) { val d = now()
    Column(m.fillMaxHeight().press("Ouvrir le calendrier") { a.sys.go(Intent(Intent.ACTION_VIEW, ContentUris.appendId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time"), d.time).build())) }.glass().padding(18.dp, 14.dp)) {
        T(d.f("EEEE"), 16, 500, Nx.Soft); Box(Modifier.weight(1f), Alignment.CenterStart) { T(d.f("d"), 86, 200, spacing = -.07) }; T(d.f("MMMM yyyy"), 14, 450, Nx.Soft, lines = 1) } }
@Composable private fun ClockTile(a: HomeActivity, m: Modifier) { val d = now(); val s = d.f("s").toFloat() / 60
    Box(m.fillMaxHeight().press("Ouvrir l’horloge") { a.sys.go(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }.glass(), Alignment.Center) {
        Canvas(Modifier.padding(16.dp).fillMaxSize()) { val w = 3.dp.toPx(); val r = size.minDimension / 2 - w; drawCircle(Color(0x24FFFFFF), r, style = Stroke(w)); drawArc(Color.White, -90f, s * 360, false, center - Offset(r, r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round)) }; T(d.f("HH:mm"), 34, 400, spacing = -.05) } }
@Composable private fun BatteryTile(a: HomeActivity, m: Modifier) { val s = a.sys; val f by animateFloatAsState(s.battery / 100f, tween(900), label = "batterie")
    Row(m.fillMaxWidth().height(64.dp).press("Batterie") { s.go(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }.glass().drawBehind { drawRect(Brush.horizontalGradient(listOf(Color(0x661F5BFF), Color(0xCC1F5BFF)), 0f, size.width * f.coerceAtLeast(.01f)), size = Size(size.width * f, size.height)) }.padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        T(if (s.charging) "En charge" else "Batterie", 16, 550); T("${s.battery} %", 22, 400) } }

@Composable fun AppIcon(app: AppInfo, size: Dp, label: Boolean = true, badge: Boolean = false, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box { Image(app.icon, null, Modifier.size(size).shadow(8.dp, Squircle).clip(Squircle).border(1.dp, Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color(0x2E8CB9FF))), Squircle)); if (badge) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-3).dp).size(13.dp).background(Nx.Electric, CircleShape).border(2.dp, Color.White, CircleShape)) }
    if (label) T(app.label.removePrefix("NEXORA "), 13, 500, modifier = Modifier.padding(top = 6.dp), align = TextAlign.Center, lines = 1)
}
@Composable fun Modifier.launches(a: HomeActivity, app: AppInfo, onLong: (() -> Unit)?): Modifier { val v = LocalView.current; var r by remember { mutableStateOf(Rect.Zero) }
    return semantics(true) { contentDescription = app.label }.onGloballyPositioned { r = it.boundsInRoot() }.press("Ouvrir", onLong) { a.open(app, v, r) } }

/** Grille de l'accueil : appui long pour le menu, puis glisser pour ranger. */
@Composable private fun HomeGrid(a: HomeActivity, m: Modifier, onMenu: (AppInfo) -> Unit) {
    val prefs = a.nexora.prefs; val list = prefs.home.orEmpty().mapNotNull(a.nexora.apps::find); val noted = Notifications.items.mapTo(HashSet()) { it.pkg }
    BoxWithConstraints(m.fillMaxWidth()) {
        val cw = constraints.maxWidth / 4f; val rows = max(2, (list.size + 3) / 4).coerceAtMost(max(1, (constraints.maxHeight / with(LocalDensity.current) { 88.dp.toPx() }).toInt())); val ch = min(constraints.maxHeight / rows.toFloat(), with(LocalDensity.current) { 108.dp.toPx() }); val haptic = LocalHapticFeedback.current; var held by remember { mutableStateOf<String?>(null) }; var off by remember { mutableStateOf(Offset.Zero) }; val cur by rememberUpdatedState(list)
        list.take(rows * 4).forEachIndexed { i, app -> key(app.key) {
            val top = constraints.maxHeight - rows * ch; val to = Offset(i % 4 * cw, i / 4 * ch); val at by animateOffsetAsState(to, Nx.spring(), label = "place"); val mine = held == app.key
            val launch = rememberLauncher(a, app); val slop = LocalViewConfiguration.current.touchSlop; var down by remember { mutableStateOf(false) }; val s by animateFloatAsState(if (mine) 1.14f else if (down) .93f else 1f, spring(.45f, 500f), label = "appui")
            Box(Modifier.size(with(LocalDensity.current) { cw.toDp() }, with(LocalDensity.current) { ch.toDp() }).graphicsLayer { val p = if (mine) off else at; translationX = p.x; translationY = p.y + top; scaleX = s; scaleY = s }.onGloballyPositioned { launch.bounds = it.boundsInRoot() }
                .semantics(true) { contentDescription = app.label; role = Role.Button; onClick("Ouvrir") { launch.go(); true }; onLongClick("Options") { onMenu(app); true } }
                .pointerInput(app.key, cw, ch) { awaitEachGesture {
                    // Un seul geste décide : toucher ouvre, appui long propose le menu, appui long puis glisser range.
                    val first = awaitFirstDown(); down = true; var up = false; var lost = false
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { while (true) { val e = awaitPointerEvent().changes.first(); if (e.isConsumed || (e.position - first.position).getDistance() > slop) { lost = true; break }; if (!e.pressed) { e.consume(); up = true; break } } }
                    down = false; if (lost) return@awaitEachGesture; if (up) { launch.go(); return@awaitEachGesture }
                    fun slot(i: Int) = Offset(i % 4 * cw, i / 4 * ch)
                    var moved = false; off = slot(cur.indexOfFirst { it.key == app.key }); val start = off; held = app.key; haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    try { while (true) {
                        val e = awaitPointerEvent().changes.first(); val d = e.positionChange(); e.consume(); if (!e.pressed) break
                        off += d; if ((off - start).getDistance() > slop * 2) moved = true
                        val from = cur.indexOfFirst { it.key == app.key }; val to2 = (((off.y + ch / 2) / ch).toInt() * 4 + ((off.x + cw / 2) / cw).toInt().coerceIn(0, 3)).coerceIn(0, cur.lastIndex)
                        if (moved && from >= 0 && to2 != from) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); prefs.putHome(cur.map { it.key }.toMutableList().apply { add(to2, removeAt(from)) }) }
                    } } finally { held = null }
                    if (!moved) onMenu(app)
                } }, Alignment.Center) { AppIcon(app, 58.dp, badge = app.pkg in noted) } } }
    }
}
private class Launch(val go0: (Rect) -> Unit) { var bounds = Rect.Zero; fun go() = go0(bounds) }
@Composable private fun rememberLauncher(a: HomeActivity, app: AppInfo): Launch { val v = LocalView.current; return remember(app) { Launch { r -> a.open(app, v, r) } } }
private fun HomeActivity.open(app: AppInfo, v: android.view.View, r: Rect) { if (!nexora.apps.launch(app, ActivityOptions.makeClipRevealAnimation(v, r.left.toInt(), r.top.toInt(), r.width.toInt(), r.height.toInt()).toBundle())) sys.say("Impossible d’ouvrir ${app.label}") }
@Composable private fun Dock(a: HomeActivity, onMenu: (AppInfo) -> Unit) = Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp).fillMaxWidth().glass(RoundedCornerShape(36.dp)).padding(8.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
    val l = a.nexora.prefs.dock.orEmpty().mapNotNull(a.nexora.apps::find); val half = (l.size + 1) / 2
    @Composable fun one(x: AppInfo) = AppIcon(x, 56.dp, false, modifier = Modifier.launches(a, x) { onMenu(x) })
    l.take(half).forEach { one(it) }; Box(Modifier.semantics { contentDescription = "NEXORA AI" }.press("Parler à NEXORA AI") { a.ai.show(true) }) { Orb(62.dp) }
    l.drop(half).forEach { one(it) }
}

@Composable private fun Drawer(a: HomeActivity, p: Float, focusSearch: Boolean, drag: Modifier, close: () -> Unit, onMenu: (AppInfo) -> Unit) {
    var q by remember { mutableStateOf("") }; val fr = remember { FocusRequester() }; val all = a.nexora.apps.all; val l = remember(q, all) { plain(q).let { k -> all.filter { k in plain(it.label) }.sortedBy { !plain(it.label).startsWith(k) } } }
    LaunchedEffect(focusSearch) { if (focusSearch) { delay(250); runCatching { fr.requestFocus() } } }; val grid = rememberLazyGridState()
    // En haut de la liste, continuer à tirer vers le bas referme le tiroir.
    val nested = remember { object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection { var pull = 0f; override fun onPostScroll(c: Offset, r: Offset, s: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset { if (r.y > 0) { pull += r.y; if (pull > 160) { pull = 0f; close() } } else pull = 0f; return Offset.Zero } } }
    Column(Modifier.fillMaxSize().graphicsLayer { translationY = (1 - p) * size.height * .5f; alpha = (p * 1.6f).coerceIn(0f, 1f) }.background(Brush.verticalGradient(listOf(Color(0xB8030926), Color(0xE601030E)))).then(drag).safeDrawingPadding().padding(horizontal = 14.dp)) {
        T("Apps", 38, 600, modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 10.dp), spacing = -.05)
        if (l.isEmpty()) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(if (all.isEmpty()) "Chargement des apps" else "Aucune app « $q »", 17, 500, Nx.Soft); if (q.isNotBlank()) Pill("Chercher sur le web", Modifier.padding(top = 18.dp), true) { a.sys.go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))) } }
        else LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f).nestedScroll(nested), grid, contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) { items(l.size, { l[it].key }) { i -> AppIcon(l[i], 58.dp, modifier = Modifier.animateItem().launches(a, l[i]) { onMenu(l[i]) }) } }
        Field(q, "Rechercher une app", Modifier.padding(vertical = 10.dp).focusRequester(fr), action = ImeAction.Search, onDone = { l.firstOrNull()?.takeIf { q.isNotBlank() }?.let { a.nexora.apps.launch(it) } }) { q = it }
    }
}

@Composable private fun Panel(a: HomeActivity, p: Float, drag: Modifier, close: () -> Unit) { val s = a.sys; val d = now()
    Column(Modifier.fillMaxSize().graphicsLayer { translationY = -(1 - p) * size.height * .4f; alpha = (p * 1.6f).coerceIn(0f, 1f) }.background(Brush.verticalGradient(listOf(Color(0xC7030926), Color(0xE601030E)))).then(drag).safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { T(d.f("HH:mm"), 54, 300, spacing = -.07); T(d.f("EEE d MMM"), 15, 500, Nx.Soft, Modifier.padding(start = 12.dp).weight(1f)); Box(Modifier.size(50.dp).semantics { contentDescription = "Réglages" }.press { s.go(Intent(a, SettingsActivity::class.java)) }.glass(CircleShape), Alignment.Center) { Glyph(Ic.GEAR) } }
        Row(Modifier.height(292.dp), Arrangement.spacedBy(12.dp)) {
            VSlider(Ic.SUN, "Luminosité", s.brightness, Modifier.weight(1f)) { s.changeBrightness(it) }; VSlider(Ic.VOL, "Volume", s.volume, Modifier.weight(1f)) { s.changeVolume(it) }
            Column(Modifier.weight(2.4f), Arrangement.spacedBy(12.dp)) {
                @Composable fun RowScope.tile(g: String, n: String, on: Boolean, f: () -> Unit) = Column(Modifier.weight(1f).fillMaxHeight().press(onClick = f).glass(RoundedCornerShape(28.dp), on).semantics { selected = on }.padding(11.dp, 12.dp), Arrangement.SpaceBetween) { Glyph(g, 24.dp); T(n, 13, 600, lines = 1) }
                Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) { tile(Ic.WIFI, "Internet", false) { s.go(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }; tile(Ic.BT, "Bluetooth", false) { s.go(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }
                Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) { tile(Ic.TORCH, "Lampe", s.torch) { s.setTorch(!s.torch) }; tile(Ic.MOON, "Silence", s.dnd) { s.toggleDnd() } }
                Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) { tile(Ic.DATA, "Réseau", false) { s.go(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }; tile(Ic.PHONE, "Écran", false) { s.go(Intent(Settings.ACTION_DISPLAY_SETTINGS)) } }
            }
        }
        Column(Modifier.weight(1f).padding(top = 12.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            val notes = Notifications.items
            if (!Notifications.allowed(a)) Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(18.dp)) { T("Tes notifications ici", 17, 600); T("Android demande ton accord pour les afficher.", 14, 450, Nx.Soft, Modifier.padding(top = 2.dp, bottom = 12.dp)); Pill("Autoriser", primary = true) { s.go(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
            else if (notes.isEmpty()) T("Aucune notification", 16, 500, Nx.Soft, Modifier.fillMaxWidth().padding(24.dp), TextAlign.Center)
            notes.forEach { n -> key(n.key) { Row(Modifier.fillMaxWidth().press("Ouvrir") { runCatching { n.open?.send() }; close() }.glass(RoundedCornerShape(30.dp)).padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                a.nexora.apps.all.find { it.pkg == n.pkg }?.let { AppIcon(it, 40.dp, false, modifier = Modifier.padding(end = 12.dp)) }; Column(Modifier.weight(1f)) { T(n.title, 16, 600, lines = 1); T(n.text, 14, 450, Nx.Soft, lines = 2) }
                if (n.clearable) Box(Modifier.size(44.dp).semantics { contentDescription = "Effacer" }.press { Notifications.dismiss(n.key) }, Alignment.Center) { Glyph(Ic.CLOSE, 18.dp, Nx.Soft) } } } }
            if (notes.any { it.clearable }) Pill("Tout effacer", Modifier.align(Alignment.CenterHorizontally)) { Notifications.clear() }
        }
        Box(Modifier.fillMaxWidth().height(36.dp).clickable(onClickLabel = "Fermer", onClick = close), Alignment.Center) { Box(Modifier.size(44.dp, 5.dp).background(Color(0x80FFFFFF), CircleShape)) }
    }
}
@Composable private fun VSlider(g: String, name: String, v: Float, m: Modifier, set: (Float) -> Unit) { val f by animateFloatAsState(v, spring(.8f, 900f), label = name); val s by rememberUpdatedState(set)
    Box(m.fillMaxHeight().glass(RoundedCornerShape(34.dp)).semantics { contentDescription = name; progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f); setProgress { set(it); true } }
        .pointerInput(Unit) {
            awaitEachGesture {
                val at = { y: Float -> s((1 - y / size.height).coerceIn(0f, 1f)) }
                val d = awaitFirstDown(); d.consume(); at(d.position.y)
                while (true) { val e = awaitPointerEvent().changes.first(); if (!e.pressed) break; e.consume(); at(e.position.y) }
            }
        }
        .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.White, Color(0xFFA9CCFF))), Offset(0f, size.height * (1 - f)), Size(size.width, size.height * f)) }) { Glyph(g, 26.dp, if (v > .16f) Nx.Electric else Color.White, Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)) } }

@Composable private fun AiScreen(ai: Assistant, p: Float) { var t by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = p }.background(Brush.verticalGradient(listOf(Color(0xD101040E), Color(0x80030E42), Color(0xDB020828)))).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = "Fermer") { ai.hide() }.safeDrawingPadding().padding(20.dp), Arrangement.Bottom, Alignment.CenterHorizontally) {
        if (ai.heard.isNotEmpty()) T(ai.heard, 18, 500, Nx.Sky, align = TextAlign.Center)
        T(ai.answer.ifEmpty { if (ai.listening) "Je t’écoute" else "Que veux-tu faire ?" }, 30, 600, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp).semantics { liveRegion = LiveRegionMode.Polite }, align = TextAlign.Center, spacing = -.04)
        if (ai.heard.isEmpty() && ai.answer.isEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Allume la lampe", "Minuteur 5 minutes", "Ouvre l’appareil photo", "Quelle heure est-il ?").forEach { Pill(it) { ai.ask(it) } } }
        val pulse by rememberInfiniteTransition(label = "voix").animateFloat(1f, if (ai.listening) 1.1f else 1.02f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "voix")
        Orb(132.dp, if (ai.listening) 1f else 0f, Modifier.padding(vertical = 34.dp).graphicsLayer { val k = pulse * (.6f + .4f * p); scaleX = k; scaleY = k })
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Field(t, "Écris ou parle", Modifier.weight(1f), action = ImeAction.Send, onDone = { ai.ask(t); t = "" }) { t = it }; Box(Modifier.size(56.dp).semantics { contentDescription = "Parler" }.press { ai.listen() }.glass(CircleShape, ai.listening), Alignment.Center) { Glyph(Ic.MIC) } }
    } }

@Composable private fun Sheet(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) { val e = remember { Animatable(0f) }; LaunchedEffect(Unit) { e.animateTo(1f, Nx.spring()) }
    Box(Modifier.fillMaxSize().background(Color(0xFF01030D).copy(alpha = (.7f * e.value).coerceIn(0f, 1f))).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = "Fermer", onClick = close).safeDrawingPadding().padding(14.dp), Alignment.BottomCenter) {
        Column(Modifier.graphicsLayer { translationY = (1 - e.value) * 500 }.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(Color(0xF20B1538)).border(1.dp, Color(0x4096BEFF), RoundedCornerShape(36.dp)).pointerInput(Unit) { detectTapGestures { } }.padding(vertical = 14.dp), content = content) } }
@Composable private fun AppMenu(a: HomeActivity, x: AppInfo, close: () -> Unit) = Sheet(close) { val p = a.nexora.prefs; val h = p.home.orEmpty(); val d = p.dock.orEmpty(); fun end(f: () -> Unit) { f(); close() }
    Row(Modifier.padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { AppIcon(x, 52.dp, false); T(x.label, 24, 600, modifier = Modifier.padding(start = 14.dp), spacing = -.03) }
    if (x.key in h) Item("Retirer de l’accueil", onClick = { end { p.putHome(h - x.key) } }) {} else Item("Ajouter à l’accueil", onClick = { end { p.putHome(h + x.key) } }) {}
    if (x.key in d) Item("Retirer du dock", onClick = { end { p.putDock(d - x.key) } }) {} else if (d.size < 4) Item("Ajouter au dock", onClick = { end { p.putDock(d + x.key) } }) {}
    Item("Infos de l’app", onClick = { end { a.nexora.apps.details(x) } }) {}
    if (x.pkg != a.packageName) Item("Désinstaller", onClick = { end { a.sys.go(Intent(Intent.ACTION_DELETE, Uri.parse("package:${x.pkg}"))) } }) {}
}

@Composable private fun WidgetPage(a: HomeActivity, add: () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp), Arrangement.spacedBy(12.dp)) {
    if (a.widgetIds.isEmpty()) Column(Modifier.fillMaxWidth().padding(top = 60.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) { T("Tes widgets", 34, 600, spacing = -.05); T("Ajoute ceux de tes apps : musique, météo, agenda.", 16, 450, Nx.Soft, Modifier.padding(top = 4.dp), TextAlign.Center) }
    a.widgetIds.forEach { id -> key(id) { a.widgets.getAppWidgetInfo(id)?.let { info -> val dens = LocalDensity.current; val hh = with(dens) { info.minHeight.toDp() }.coerceIn(80.dp, 360.dp)
        BoxWithConstraints(Modifier.fillMaxWidth()) { val w = maxWidth; AndroidView({ c -> a.widgetHost.createView(c.applicationContext, id, info).apply { updateAppWidgetSize(null, w.value.toInt(), hh.value.toInt(), w.value.toInt(), hh.value.toInt()) } }, Modifier.fillMaxWidth().height(hh).clip(RoundedCornerShape(28.dp)))
            Box(Modifier.align(Alignment.TopEnd).size(44.dp).semantics { contentDescription = "Retirer le widget" }.press { a.dropWidget(id) }, Alignment.Center) { Box(Modifier.size(28.dp).background(Color(0xCC02040D), CircleShape), Alignment.Center) { Glyph(Ic.CLOSE, 14.dp) } } } } } }
    Pill("Ajouter un widget", Modifier.align(Alignment.CenterHorizontally), a.widgetIds.isEmpty(), onClick = add)
}
@Composable private fun WidgetPicker(a: HomeActivity, close: () -> Unit) = Sheet(close) { val l = remember { a.widgets.installedProviders.sortedBy { it.loadLabel(a.packageManager) } }
    T("Choisis un widget", 26, 600, modifier = Modifier.padding(20.dp, 8.dp), spacing = -.04); if (l.isEmpty()) T("Aucune app n’en propose.", 16, 450, Nx.Soft, Modifier.padding(20.dp, 8.dp))
    Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) { l.forEach { w -> Item(w.loadLabel(a.packageManager), a.nexora.apps.all.find { it.pkg == w.provider.packageName }?.label, { close(); a.addWidget(w) }) { Glyph(Ic.PLUS, 20.dp, Nx.Sky) } } } }
