@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.iliasmusic.crsos

import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun AppIcon(app: App, size: Int) {
    val shape = RoundedCornerShape(percent = Store.state.prefs.iconRadius)
    if (app.icon != null) Image(app.icon, null, Modifier.size(size.dp).clip(shape))
    else Box(
        Modifier.size(size.dp).clip(shape).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF8E44EC)))),
        contentAlignment = Alignment.Center
    ) { Text(app.label.removePrefix("CRS ").take(2), color = Color.White, style = MaterialTheme.typography.titleLarge) }
}

/** Celda pulsable con efecto de escala; devuelve su posición para animar la apertura. */
@Composable
fun Tile(label: String, showLabel: Boolean, onClick: (Rect) -> Unit, onLong: () -> Unit,
         modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val p = Store.state.prefs
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !p.reduceMotion) .88f else 1f, label = "press")
    var bounds by remember { mutableStateOf(Rect()) }
    Column(
        modifier.scale(scale)
            .onGloballyPositioned { val b = it.boundsInWindow(); bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()) }
            .combinedClickable(source, null, onClick = { onClick(bounds) }, onLongClick = onLong, onLongClickLabel = "Opciones")
            .semantics { contentDescription = label }
            .padding(if (p.largeTouch) 10.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        if (showLabel) Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun Home(apps: List<App>, homePresses: Int) {
    val s = Store.state
    val p = s.prefs
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val tablet = p.device == "tablet" || (p.device == "auto" && config.smallestScreenWidthDp >= 600)
    val sidePanel = tablet && config.screenWidthDp > config.screenHeightDp
    val byKey = remember(apps) { apps.associateBy { it.key } }
    var overlay by remember { mutableStateOf("") }          // search, notes, controls
    var openFolder by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var homeMenu by remember { mutableStateOf(false) }
    val visible = s.items.filter { it.startsWith("folder:") || (it in byKey && it !in s.hidden) }
    val motion = if (p.reduceMotion) 0 else (250 / p.animSpeed).toInt()

    @Composable
    fun Item(key: String, label: Boolean = p.labels) {
        if (key.startsWith("folder:")) {
            val f = s.folders.firstOrNull { "folder:${it.id}" == key } ?: return
            Tile(f.name, label, { openFolder = f.id }, { menuFor = key }) {
                FlowRow(
                    Modifier.size(p.iconSize.dp).clip(RoundedCornerShape(percent = p.iconRadius))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = .6f)).padding(5.dp),
                    maxItemsInEachRow = 3
                ) { f.apps.take(9).mapNotNull { byKey[it] }.forEach { Box(Modifier.padding(1.dp)) { AppIcon(it, (p.iconSize - 16) / 3) } } }
            }
        } else byKey[key]?.let { a ->
            Tile(a.label, label, { launch(context, a, it) }, { menuFor = key }) { AppIcon(a, p.iconSize) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Wallpaper()
        val width = maxWidth
        val cellHeight = p.iconSize + 8 + (if (p.labels) (22 * p.textScale).toInt() else 0) + (if (p.largeTouch) 20 else 12)
        val reserved = 190 + p.iconSize + (if (p.navButtons) 48 else 0)
        val available = (maxHeight.value.toInt() - reserved).coerceAtLeast(cellHeight)
        val columns = if (tablet) p.columns.coerceAtLeast(5) else p.columns.coerceAtMost(if (config.screenWidthDp < 600) 5 else 8)
        val rows = minOf(p.rows, available / cellHeight).coerceAtLeast(1)
        val widgetRows = if (sidePanel) 0 else {
            var half = 0; var total = 0
            s.widgets.forEach { if (it.size == "S") { if (half++ % 2 == 0) total += 156 } else { total += widgetHeight(it) + 12; half = 0 } }
            minOf(total, available * 6 / 10)
        }
        val firstCount = columns * minOf(p.rows, (available - widgetRows) / cellHeight).coerceAtLeast(1)
        val pages = listOf(visible.take(firstCount)) + visible.drop(firstCount).chunked(columns * rows)
        val pager = rememberPagerState { pages.size + 1 }   // la última es la biblioteca

        LaunchedEffect(homePresses) { overlay = ""; openFolder = null; menuFor = null; pager.scrollToPage(0) }
        BackHandler { if (overlay.isNotEmpty() || openFolder != null) { overlay = ""; openFolder = null } }

        Row(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (sidePanel) Column(
                Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) { s.widgets.forEach { WidgetCard(it, Modifier.fillMaxWidth()) } }

            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { homeMenu = true }) }
                    .pointerInput(Unit) {
                        var total = 0f; var x = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f; x = it.x },
                            onDragEnd = {
                                if (total > 120) overlay = if (x > size.width / 2) "controls" else "notes"
                                else if (total < -120) overlay = "search"
                            }
                        ) { _, dy -> total += dy }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (p.navButtons) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), Arrangement.SpaceBetween) {
                    TextButton({ overlay = "notes" }) { Text("Avisos") }
                    TextButton({ homeMenu = true }) { Text("Editar") }
                    TextButton({ overlay = "controls" }) { Text("Controles") }
                }
                HorizontalPager(pager, Modifier.weight(1f)) { page ->
                    if (page == pages.size) Library(apps.filter { it.key !in s.hidden }, { menuFor = it })
                    else Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                        if (page == 0 && !sidePanel && widgetRows > 0) FlowRow(
                            Modifier.fillMaxWidth().heightIn(max = widgetRows.dp).verticalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                            maxItemsInEachRow = 2
                        ) {
                            s.widgets.forEach { w ->
                                WidgetCard(w, if (w.size == "S") Modifier.width((width - 36.dp) / 2) else Modifier.fillMaxWidth())
                            }
                        }
                        pages[page].chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth().height(cellHeight.dp)) {
                                row.forEach { key -> Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { Item(key) } }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pages.size + 1) { i ->
                        Box(Modifier.size(7.dp).clip(CircleShape).background(
                            MaterialTheme.colorScheme.onBackground.copy(alpha = if (i == pager.currentPage) .9f else .3f)))
                    }
                }
                FilledTonalButton({ overlay = "search" }) { Text("Buscar") }
                Row(
                    Modifier.padding(12.dp).then(if (tablet) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
                        .animateContentSize(tween(motion))
                        .clip(RoundedCornerShape(30.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = if (p.highContrast) 1f else p.dockAlpha))
                        .padding(10.dp),
                    horizontalArrangement = if (tablet) Arrangement.spacedBy(20.dp) else Arrangement.SpaceEvenly
                ) {
                    s.dock.filter { it in byKey && it !in s.hidden }.take(if (tablet) p.dockSize else minOf(p.dockSize, 5))
                        .forEach { Item(it, false) }
                }
            }
        }

        AnimatedVisibility(overlay.isNotEmpty(), enter = fadeIn(tween(motion)) + slideInVertically(tween(motion)) { -it / 8 },
            exit = fadeOut(tween(motion))) {
            Overlay(overlay, apps.filter { it.key !in s.hidden }) { overlay = "" }
        }
    }

    s.folders.firstOrNull { it.id == openFolder }?.let { f -> FolderDialog(f, byKey, { openFolder = null }, { menuFor = it }) }
    menuFor?.let { key -> ItemMenu(key, byKey[key]) { menuFor = null } }
    if (homeMenu) HomeMenu { homeMenu = false }
}
