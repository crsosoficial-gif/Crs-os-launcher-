@file:OptIn(ExperimentalLayoutApi::class)

package com.iliasmusic.crsos

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.json.JSONObject

data class ThemeSpec(val name: String, val accent: String, val light: List<String>, val dark: List<String>)

val themes = listOf(
    ThemeSpec("Aurora", "#3A7BFF", listOf("#A8D8FF", "#E7C6FF", "#FFD6C2"), listOf("#0B1D3A", "#31164F", "#101018")),
    ThemeSpec("Océano", "#008C95", listOf("#B8F2E6", "#AED9E0", "#E8F7FF"), listOf("#032B30", "#073B4C", "#020F14")),
    ThemeSpec("Atardecer", "#E8590C", listOf("#FFE3A3", "#FFB199", "#F6C1E0"), listOf("#3B1206", "#4A1231", "#140A12")),
    ThemeSpec("Grafito", "#5E6773", listOf("#ECEFF3", "#CDD3DB", "#F7F7F9"), listOf("#1B1D21", "#2C3036", "#0C0D0F"))
)

fun applyTheme(t: ThemeSpec) = Store.prefs {
    it.copy(theme = t.name, accent = t.accent, wallLight = t.light, wallDark = t.dark, wallImage = "")
}

/** Formato: {"name","accent","light":[colores],"dark":[colores]} */
private fun parseTheme(text: String): ThemeSpec {
    val j = JSONObject(text)
    fun colors(k: String) = j.getJSONArray(k).let { a ->
        require(a.length() >= 2); List(a.length()) { a.getString(it).also(android.graphics.Color::parseColor) }
    }
    val accent = j.getString("accent").also(android.graphics.Color::parseColor)
    return ThemeSpec(j.getString("name"), accent, colors("light"), colors("dark"))
}

@Composable
fun Choice(title: String, options: List<Pair<String, String>>, selected: String, pick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (v, label) -> FilterChip(v == selected, { pick(v) }, { Text(label) }) }
        }
    }
}

@Composable
private fun Range(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, set: (Float) -> Unit) {
    val shown = if (range.endInclusive <= 3f) "%.1f".format(value) else "${value.toInt()}"
    Column {
        Text("$title: $shown")
        Slider(value, set, Modifier.semantics { contentDescription = title }, valueRange = range, steps = steps)
    }
}

@Composable
private fun Toggle(title: String, value: Boolean, set: (Boolean) -> Unit) {
    ListItem({ Text(title) }, Modifier.clickable { set(!value) }, trailingContent = { Switch(value, set) })
}

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        setContent { CrsTheme { SettingsScreen() } }
    }
}

private val sections = listOf("Personalización", "Pantalla", "Accesibilidad", "Copia de seguridad", "Sistema")

@Composable
private fun SettingsScreen() {
    var section by remember { mutableStateOf<String?>(null) }
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 700
    BackHandler(section != null && !wide) { section = null }

    @Composable
    fun Menu(modifier: Modifier) = Column(modifier) {
        Text("Ajustes CRS OS", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineMedium)
        sections.forEach { n -> ListItem({ Text(n) }, Modifier.clickable { section = n }) }
    }

    @Composable
    fun Detail(name: String, modifier: Modifier) = key(name) {
        Column(modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!wide) TextButton({ section = null }) { Text("‹ Ajustes") }
            Text(name, style = MaterialTheme.typography.headlineMedium)
            when (name) {
                "Personalización" -> Personalization()
                "Pantalla" -> Display()
                "Accesibilidad" -> Accessibility()
                "Copia de seguridad" -> Backups()
                else -> SystemInfo()
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding()) {
            if (wide) Row {
                Menu(Modifier.width(280.dp))
                Detail(section ?: sections[0], Modifier.weight(1f))
            } else section?.let { Detail(it, Modifier.fillMaxSize()) } ?: Menu(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Personalization() {
    val p = Store.state.prefs
    val context = LocalContext.current
    val importTheme = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openInputStream(uri)!!.use { parseTheme(it.reader().readText()) } }
            .onSuccess(::applyTheme)
            .onFailure { Toast.makeText(context, "Tema no válido", Toast.LENGTH_LONG).show() }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        Store.prefs { it.copy(wallImage = uri.toString()) }
    }
    Choice("Modo", listOf("light" to "Claro", "dark" to "Oscuro", "system" to "Sistema", "schedule" to "Horario"), p.mode) { v -> Store.prefs { it.copy(mode = v) } }
    if (p.mode == "schedule") {
        Range("Oscuro desde (hora)", p.darkFrom.toFloat(), 0f..23f, 22) { v -> Store.prefs { it.copy(darkFrom = v.toInt()) } }
        Range("Hasta (hora)", p.darkTo.toFloat(), 0f..23f, 22) { v -> Store.prefs { it.copy(darkTo = v.toInt()) } }
    }
    Choice("Tema", themes.map { it.name to it.name }, p.theme) { n -> applyTheme(themes.first { it.name == n }) }
    OutlinedButton({ importTheme.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Importar tema (.json)") }
    Button({ pickImage.launch(arrayOf("image/*")) }) { Text("Elegir fondo de pantalla") }
    TextButton({ Store.prefs { it.copy(wallImage = "") } }) { Text("Volver al fondo dinámico") }
    Choice("Color de acento", listOf("#3A7BFF" to "Azul", "#8E44EC" to "Violeta", "#1E9E55" to "Verde", "#E8590C" to "Naranja", "#D6336C" to "Rosa"), p.accent) { v -> Store.prefs { it.copy(accent = v) } }
    Choice("Fuente", listOf("default" to "Sistema", "serif" to "Serif", "mono" to "Monoespaciada"), p.font) { v -> Store.prefs { it.copy(font = v) } }
    Range("Redondez de iconos", p.iconRadius.toFloat(), 0f..50f) { v -> Store.prefs { it.copy(iconRadius = v.toInt()) } }
    Range("Opacidad del dock", p.dockAlpha, 0f..1f) { v -> Store.prefs { it.copy(dockAlpha = v) } }
    Range("Velocidad de animación", p.animSpeed, 0.5f..2f) { v -> Store.prefs { it.copy(animSpeed = v) } }
}

@Composable
private fun Display() {
    val p = Store.state.prefs
    Choice("Dispositivo", listOf("auto" to "Automático", "phone" to "Teléfono", "tablet" to "Tablet"), p.device) { v -> Store.prefs { it.copy(device = v) } }
    Range("Tamaño de iconos", p.iconSize.toFloat(), 40f..88f) { v -> Store.prefs { it.copy(iconSize = v.toInt()) } }
    Range("Tamaño del texto", p.textScale, 0.8f..1.6f) { v -> Store.prefs { it.copy(textScale = v) } }
    Range("Columnas", p.columns.toFloat(), 3f..8f, 4) { v -> Store.prefs { it.copy(columns = v.toInt()) } }
    Range("Filas", p.rows.toFloat(), 3f..8f, 4) { v -> Store.prefs { it.copy(rows = v.toInt()) } }
    Range("Apps en el dock", p.dockSize.toFloat(), 3f..9f, 5) { v -> Store.prefs { it.copy(dockSize = v.toInt()) } }
    Range("Columnas en carpetas", p.folderColumns.toFloat(), 2f..5f, 2) { v -> Store.prefs { it.copy(folderColumns = v.toInt()) } }
    Toggle("Mostrar nombres", p.labels) { v -> Store.prefs { it.copy(labels = v) } }
    Choice("Orientación", listOf("auto" to "Automática", "portrait" to "Vertical", "landscape" to "Horizontal"), p.orientation) { v -> Store.prefs { it.copy(orientation = v) } }
    WidgetEditor()
    var city by remember { mutableStateOf(p.city) }
    OutlinedTextField(city, { city = it }, label = { Text("Ciudad del clima") }, singleLine = true)
    Button({ Store.prefs { it.copy(city = city.trim()) } }) { Text("Guardar ciudad") }
    val hidden = Store.state.hidden
    Text("Apps ocultas: ${hidden.size}", style = MaterialTheme.typography.titleMedium)
    hidden.forEach { key ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val name = if (key.startsWith("crs:")) "CRS " + key.removePrefix("crs:") else key.substringBefore('/')
            Text(name, Modifier.weight(1f))
            TextButton({ Store.update { it.copy(hidden = it.hidden - key) } }) { Text("Mostrar") }
        }
    }
}

@Composable
private fun Accessibility() {
    val p = Store.state.prefs
    val context = LocalContext.current
    Toggle("Texto grande", p.textScale >= 1.3f) { v -> Store.prefs { it.copy(textScale = if (v) 1.3f else 1f) } }
    Toggle("Alto contraste", p.highContrast) { v -> Store.prefs { it.copy(highContrast = v) } }
    Toggle("Reducir animaciones", p.reduceMotion) { v -> Store.prefs { it.copy(reduceMotion = v) } }
    Toggle("Áreas táctiles ampliadas", p.largeTouch) { v -> Store.prefs { it.copy(largeTouch = v) } }
    Toggle("Botones de navegación (sin gestos)", p.navButtons) { v -> Store.prefs { it.copy(navButtons = v) } }
    Button({ context.safeStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("TalkBack y ampliación") }
}

@Composable
private fun Backups() {
    val context = LocalContext.current
    var layout by remember { mutableStateOf(true) }
    var widgets by remember { mutableStateOf(true) }
    var prefs by remember { mutableStateOf(true) }
    var copies by remember { mutableStateOf(Store.backups(context)) }
    var pending by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf("") }
    fun toast(t: String) = Toast.makeText(context, t, Toast.LENGTH_LONG).show()

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(exporting.toByteArray()) } }
            .onSuccess { toast("Copia exportada") }.onFailure { toast("No se pudo exportar") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openInputStream(uri)!!.use { it.reader().readText() } }
            .onSuccess { pending = it }.onFailure { toast("No se pudo leer el archivo") }
    }

    Button({ Store.createBackup(context); copies = Store.backups(context) }) { Text("Crear copia de seguridad") }
    OutlinedButton({ import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Importar copia") }
    Text("Qué recuperar", style = MaterialTheme.typography.titleMedium)
    Toggle("Distribución y carpetas", layout) { layout = it }
    Toggle("Widgets", widgets) { widgets = it }
    Toggle("Preferencias y temas", prefs) { prefs = it }

    copies.forEach { file ->
        val text = remember(file) { runCatching { file.readText() }.getOrDefault("{}") }
        val info = remember(file) { runCatching { JSONObject(text).let { "${it.getString("date")} · v${it.getString("version")}" } }.getOrDefault(file.name) }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(info)
                FlowRow {
                    TextButton({ pending = text }) { Text("Restaurar") }
                    TextButton({ exporting = text; export.launch(file.name) }) { Text("Exportar") }
                    TextButton({ file.delete(); copies = Store.backups(context) }) { Text("Borrar") }
                }
            }
        }
    }

    pending?.let { text ->
        AlertDialog({ pending = null },
            title = { Text("¿Restaurar esta copia?") },
            text = { Text("Se sustituirán los elementos seleccionados.") },
            confirmButton = {
                TextButton({
                    runCatching { restore(Store.state, JSONObject(text), layout, widgets, prefs) }
                        .onSuccess { r -> Store.update { r }; toast("Configuración restaurada") }
                        .onFailure { toast("Copia no válida") }
                    pending = null
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton({ pending = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun SystemInfo() {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Text("CRS OS Launcher $VERSION\nDesarrollador: Ilias Music\nEasy. Secure. Reliable.")
    Text("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    Text("Actualizaciones: instala el APK de la versión nueva sobre esta.")
    OutlinedButton({ context.safeStart(Intent(Settings.ACTION_LOCALE_SETTINGS)) }) { Text("Idioma del sistema") }
    Button({ requestHomeRole(context) }) { Text("Launcher predeterminado") }
    TextButton({ confirm = true }) { Text("Reiniciar configuración del launcher") }
    if (confirm) AlertDialog({ confirm = false },
        title = { Text("¿Reiniciar CRS OS?") },
        text = { Text("Se borrarán la distribución y las preferencias. Las copias se conservan.") },
        confirmButton = { TextButton({ Store.update { State() }; confirm = false }) { Text("Reiniciar") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancelar") } })
}
