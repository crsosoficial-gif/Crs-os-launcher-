@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.iliasmusic.crsos

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun Library(apps: List<App>, onLong: (String) -> Unit) {
    val context = LocalContext.current
    val groups = remember(apps) { apps.groupBy { it.category }.toSortedMap() }
    LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.fillMaxSize().padding(12.dp)) {
        groups.forEach { (name, list) ->
            item(span = { GridItemSpan(maxLineSpan) }) { Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp)) }
            items(list, key = { it.key }) { a ->
                Tile(a.label, true, { launch(context, a, it) }, { onLong(a.key) }) { AppIcon(a, Store.state.prefs.iconSize) }
            }
        }
    }
}

@Composable
fun Overlay(kind: String, apps: List<App>, close: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background.copy(alpha = .97f)) {
        Column(Modifier.safeDrawingPadding().imePadding().padding(20.dp)) {
            TextButton(close) { Text("Cerrar") }
            when (kind) {
                "search" -> Search(apps)
                "notes" -> NoteCenter()
                "controls" -> Controls()
            }
        }
    }
}

@Composable
private fun Search(apps: List<App>) {
    val context = LocalContext.current
    var q by remember { mutableStateOf("") }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Buscar apps o en la web") }, singleLine = true)
    val found = apps.filter { it.label.contains(q.trim(), true) }.sortedBy { !it.label.startsWith(q.trim(), true) }
    LazyColumn {
        if (q.isNotBlank()) item {
            ListItem({ Text("Buscar «$q» en la web") }, Modifier.clickable {
                context.safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=${Uri.encode(q)}")))
            })
        }
        items(found, key = { it.key }) { a ->
            ListItem({ Text(a.label) }, Modifier.clickable { launch(context, a) }, leadingContent = { AppIcon(a, 40) })
        }
    }
}

@Composable
private fun NoteCenter() {
    val context = LocalContext.current
    val notes by Notifications.list
    Text("Notificaciones", style = MaterialTheme.typography.headlineMedium)
    val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?.contains(context.packageName) == true
    if (!enabled) {
        Text("Para mostrar tus avisos, CRS OS necesita acceso a las notificaciones. Se leen solo en este dispositivo.")
        Button({ context.safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Conceder acceso") }
    } else if (notes.isEmpty()) Text("No hay notificaciones")
    LazyColumn {
        items(notes, key = { it.key }) { n ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { runCatching { n.open?.send() } }) {
                Column(Modifier.padding(14.dp)) {
                    Text(n.title.ifEmpty { n.pkg }, style = MaterialTheme.typography.titleMedium)
                    Text(n.text, maxLines = 3)
                    if (n.clearable) TextButton({ Notifications.service?.cancelNotification(n.key) }) { Text("Descartar") }
                }
            }
        }
    }
}

private var torchOn = false

@Composable
private fun Controls() {
    val context = LocalContext.current
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var torch by remember { mutableStateOf(torchOn) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Accesos rápidos", style = MaterialTheme.typography.headlineMedium)
        Text("Volumen multimedia")
        Slider(volume, {
            volume = it
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0) }
        }, valueRange = 0f..audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                runCatching {
                    val cm = context.getSystemService(CameraManager::class.java)
                    val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                    cm.setTorchMode(id, !torch); torch = !torch; torchOn = torch
                }
            }) { Text(if (torch) "Apagar linterna" else "Linterna") }
            listOf(
                "Wi-Fi" to Settings.ACTION_WIFI_SETTINGS, "Bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
                "Pantalla y brillo" to Settings.ACTION_DISPLAY_SETTINGS, "Batería" to Settings.ACTION_BATTERY_SAVER_SETTINGS
            ).forEach { (n, a) -> FilledTonalButton({ context.safeStart(Intent(a)) }) { Text(n) } }
            FilledTonalButton({ context.safeStart(Intent(context, SettingsActivity::class.java)) }) { Text("Ajustes CRS OS") }
        }
        Text("Modo")
        Choice("", listOf("light" to "Claro", "dark" to "Oscuro", "system" to "Sistema", "schedule" to "Horario"), Store.state.prefs.mode) { v ->
            Store.prefs { it.copy(mode = v) }
        }
    }
}

@Composable
fun FolderDialog(f: Folder, byKey: Map<String, App>, close: () -> Unit, onLong: (String) -> Unit) {
    val context = LocalContext.current
    var name by remember(f.id) { mutableStateOf(f.name) }
    val reduce = Store.state.prefs.reduceMotion
    var shown by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { shown = true }
    AlertDialog(close, confirmButton = { TextButton(close) { Text("Cerrar") } },
        title = {
            TextField(name, { v ->
                name = v
                Store.update { s -> s.copy(folders = s.folders.map { if (it.id == f.id) it.copy(name = v) else it }) }
            }, singleLine = true)
        },
        text = {
            androidx.compose.animation.AnimatedVisibility(shown,
                enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn()) {
                LazyVerticalGrid(GridCells.Fixed(Store.state.prefs.folderColumns), Modifier.heightIn(max = 360.dp)) {
                    items(f.apps.mapNotNull { byKey[it] }, key = { it.key }) { a ->
                        Tile(a.label, true, { launch(context, a) }, { onLong(a.key) }) { AppIcon(a, 48) }
                    }
                }
            }
        })
}

@Composable
private fun Action(text: String, run: () -> Unit) {
    ListItem({ Text(text) }, Modifier.clickable(onClick = run))
}

private fun move(list: List<String>, key: String, to: Int): List<String> =
    list.toMutableList().apply { if (remove(key)) add(to.coerceIn(0, size), key) }

/** Saca una app del inicio, el dock y las carpetas; borra carpetas vacías. */
private fun detach(s: State, key: String): State {
    val folders = s.folders.map { it.copy(apps = it.apps - key) }
    val empty = folders.filter { it.apps.isEmpty() }.map { "folder:${it.id}" }.toSet()
    return s.copy(items = s.items.filter { it != key && it !in empty }, dock = s.dock - key,
        folders = folders.filter { it.apps.isNotEmpty() })
}

@Composable
fun ItemMenu(key: String, app: App?, close: () -> Unit) {
    val s = Store.state
    val context = LocalContext.current
    fun edit(f: (State) -> State) { Store.update(f); close() }
    ModalBottomSheet(close) {
        LazyColumn {
            item { Text(app?.label ?: "Carpeta", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge) }
            val i = s.items.indexOf(key)
            if (i >= 0) {
                item { Action("Mover antes") { edit { it.copy(items = move(it.items, key, i - 1)) } } }
                item { Action("Mover después") { edit { it.copy(items = move(it.items, key, i + 1)) } } }
                item { Action("Mover al principio") { edit { it.copy(items = move(it.items, key, 0)) } } }
            }
            if (key.startsWith("folder:")) item {
                Action("Deshacer carpeta") {
                    edit { st ->
                        val f = st.folders.first { "folder:${it.id}" == key }
                        st.copy(items = st.items.flatMap { if (it == key) f.apps else listOf(it) }, folders = st.folders - f)
                    }
                }
            }
            if (app != null) {
                if (key in s.dock) {
                    item { Action("Quitar del dock") { edit { it.copy(dock = it.dock - key, items = it.items + key) } } }
                    val d = s.dock.indexOf(key)
                    item { Action("Mover a la izquierda en el dock") { edit { it.copy(dock = move(it.dock, key, d - 1)) } } }
                } else if (s.dock.size < s.prefs.dockSize) {
                    item { Action("Añadir al dock") { edit { detach(it, key).let { c -> c.copy(dock = c.dock + key) } } } }
                }
                if (key !in s.items) item { Action("Añadir al inicio") { edit { detach(it, key).let { c -> c.copy(items = c.items + key) } } } }
                else item { Action("Quitar del inicio") { edit { it.copy(items = it.items - key) } } }
                item {
                    Action("Crear carpeta con esta app") {
                        edit { st ->
                            val id = System.currentTimeMillis().toString()
                            val at = st.items.indexOf(key)
                            val c = detach(st, key)
                            c.copy(folders = c.folders + Folder(id, "Carpeta", listOf(key)),
                                items = c.items.toMutableList().apply { add(if (at < 0) size else at.coerceAtMost(size), "folder:$id") })
                        }
                    }
                }
                items(s.folders.filter { key !in it.apps }, key = { it.id }) { f ->
                    Action("Mover a «${f.name}»") {
                        edit { st -> detach(st, key).let { c -> c.copy(folders = c.folders.map { if (it.id == f.id) it.copy(apps = it.apps + key) else it }) } }
                    }
                }
                item { Action("Ocultar app") { edit { it.copy(hidden = it.hidden + key) } } }
                if (!key.startsWith("crs:")) {
                    item { Action("Abrir en pantalla dividida") { launch(context, app, adjacent = true); close() } }
                    item { Action("Información de la app") { appInfo(context, app.pkg); close() } }
                    item { Action("Desinstalar") { uninstall(context, app.pkg); close() } }
                }
            }
        }
    }
}

@Composable
fun HomeMenu(close: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(close) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            WidgetEditor()
            Action("Ajustes CRS OS") { context.safeStart(Intent(context, SettingsActivity::class.java)); close() }
            Action("Elegir launcher predeterminado") { requestHomeRole(context); close() }
        }
    }
}

@Composable
fun WidgetEditor() {
    val s = Store.state
    Text("Widgets", style = MaterialTheme.typography.titleLarge)
    s.widgets.forEachIndexed { i, w ->
        Text(widgetNames[w.type] ?: w.type)
        Choice("", listOf("S" to "Pequeño", "M" to "Mediano", "L" to "Grande"), w.size) { v ->
            Store.update { it.copy(widgets = it.widgets.mapIndexed { j, x -> if (j == i) x.copy(size = v) else x }) }
        }
        Row {
            TextButton({ Store.update { it.copy(widgets = it.widgets.toMutableList().apply { if (i > 0) add(i - 1, removeAt(i)) }) } }) { Text("Subir") }
            TextButton({ Store.update { it.copy(widgets = it.widgets.filterIndexed { j, _ -> j != i }) } }) { Text("Quitar") }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        widgetNames.forEach { (type, name) ->
            OutlinedButton({ Store.update { it.copy(widgets = it.widgets + Widget(type, "S")) } }) { Text("+ $name") }
        }
    }
}
