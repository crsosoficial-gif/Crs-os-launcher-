package com.iliasmusic.crsos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val VERSION = "1.0"

data class Folder(val id: String, val name: String, val apps: List<String>)
data class Widget(val type: String, val size: String)

data class Prefs(
    val onboarded: Boolean = false,
    val device: String = "auto",          // auto, phone, tablet
    val mode: String = "system",          // light, dark, system, schedule
    val darkFrom: Int = 20,
    val darkTo: Int = 7,
    val theme: String = "Aurora",
    val accent: String = "#3A7BFF",
    val wallLight: List<String> = listOf("#A8D8FF", "#E7C6FF", "#FFD6C2"),
    val wallDark: List<String> = listOf("#0B1D3A", "#31164F", "#101018"),
    val wallImage: String = "",
    val font: String = "default",         // default, serif, mono
    val iconSize: Int = 58,
    val iconRadius: Int = 24,             // porcentaje
    val textScale: Float = 1f,
    val columns: Int = 4,
    val rows: Int = 6,
    val dockSize: Int = 4,
    val dockAlpha: Float = 0.35f,
    val labels: Boolean = true,
    val folderColumns: Int = 3,
    val orientation: String = "auto",     // auto, portrait, landscape
    val animSpeed: Float = 1f,
    val reduceMotion: Boolean = false,
    val highContrast: Boolean = false,
    val largeTouch: Boolean = false,
    val navButtons: Boolean = true,
    val city: String = "Ceuta"
)

data class State(
    val prefs: Prefs = Prefs(),
    val items: List<String> = emptyList(),   // claves de apps o "folder:id"
    val dock: List<String> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val known: Set<String> = emptySet(),
    val widgets: List<Widget> = listOf(Widget("clock", "S"), Widget("calendar", "S"), Widget("music", "M"))
)

private fun JSONArray.strings() = List(length()) { getString(it) }
private fun arr(c: Collection<Any>) = JSONArray().apply { c.forEach { put(it) } }

fun Prefs.toJson(): JSONObject = JSONObject()
    .put("onboarded", onboarded).put("device", device).put("mode", mode)
    .put("darkFrom", darkFrom).put("darkTo", darkTo).put("theme", theme).put("accent", accent)
    .put("wallLight", arr(wallLight)).put("wallDark", arr(wallDark)).put("wallImage", wallImage)
    .put("font", font).put("iconSize", iconSize).put("iconRadius", iconRadius)
    .put("textScale", textScale.toDouble()).put("columns", columns).put("rows", rows)
    .put("dockSize", dockSize).put("dockAlpha", dockAlpha.toDouble()).put("labels", labels)
    .put("folderColumns", folderColumns).put("orientation", orientation)
    .put("animSpeed", animSpeed.toDouble()).put("reduceMotion", reduceMotion)
    .put("highContrast", highContrast).put("largeTouch", largeTouch)
    .put("navButtons", navButtons).put("city", city)

fun prefsFrom(j: JSONObject): Prefs {
    val d = Prefs()
    fun list(k: String, def: List<String>) = j.optJSONArray(k)?.strings()?.takeIf { it.size >= 2 } ?: def
    return Prefs(
        j.optBoolean("onboarded", d.onboarded), j.optString("device", d.device), j.optString("mode", d.mode),
        j.optInt("darkFrom", d.darkFrom).coerceIn(0, 23), j.optInt("darkTo", d.darkTo).coerceIn(0, 23),
        j.optString("theme", d.theme), j.optString("accent", d.accent),
        list("wallLight", d.wallLight), list("wallDark", d.wallDark), j.optString("wallImage", ""),
        j.optString("font", d.font), j.optInt("iconSize", d.iconSize).coerceIn(40, 88),
        j.optInt("iconRadius", d.iconRadius).coerceIn(0, 50),
        j.optDouble("textScale", 1.0).toFloat().coerceIn(0.8f, 1.6f),
        j.optInt("columns", d.columns).coerceIn(3, 8), j.optInt("rows", d.rows).coerceIn(3, 8),
        j.optInt("dockSize", d.dockSize).coerceIn(3, 9),
        j.optDouble("dockAlpha", 0.35).toFloat().coerceIn(0f, 1f), j.optBoolean("labels", true),
        j.optInt("folderColumns", 3).coerceIn(2, 5), j.optString("orientation", d.orientation),
        j.optDouble("animSpeed", 1.0).toFloat().coerceIn(0.5f, 2f), j.optBoolean("reduceMotion"),
        j.optBoolean("highContrast"), j.optBoolean("largeTouch"), j.optBoolean("navButtons", true),
        j.optString("city", d.city)
    )
}

fun State.toJson(): JSONObject = JSONObject()
    .put("app", "CRS OS").put("version", VERSION)
    .put("date", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
    .put("layout", JSONObject()
        .put("items", arr(items)).put("dock", arr(dock)).put("hidden", arr(hidden)).put("known", arr(known))
        .put("folders", arr(folders.map { JSONObject().put("id", it.id).put("name", it.name).put("apps", arr(it.apps)) })))
    .put("widgets", arr(widgets.map { JSONObject().put("type", it.type).put("size", it.size) }))
    .put("prefs", prefs.toJson())

/** Aplica sobre [base] solo las secciones elegidas de una copia. */
fun restore(base: State, j: JSONObject, layout: Boolean, widgets: Boolean, prefs: Boolean): State {
    require(j.optString("app") == "CRS OS") { "El archivo no es una copia de CRS OS" }
    var s = base
    if (layout) j.getJSONObject("layout").let { l ->
        val f = l.getJSONArray("folders")
        s = s.copy(
            items = l.getJSONArray("items").strings(), dock = l.getJSONArray("dock").strings(),
            hidden = l.getJSONArray("hidden").strings().toSet(), known = l.getJSONArray("known").strings().toSet(),
            folders = List(f.length()) { i -> f.getJSONObject(i).let {
                Folder(it.getString("id"), it.getString("name"), it.getJSONArray("apps").strings()) } })
    }
    if (widgets) j.getJSONArray("widgets").let { w ->
        s = s.copy(widgets = List(w.length()) { i -> w.getJSONObject(i).let { Widget(it.getString("type"), it.getString("size")) } })
    }
    if (prefs) s = s.copy(prefs = prefsFrom(j.getJSONObject("prefs")).copy(onboarded = true))
    return s
}

object Store {
    var state by mutableStateOf(State())
        private set
    private var app: Context? = null

    fun init(c: Context) {
        if (app != null) return
        app = c.applicationContext
        val raw = c.getSharedPreferences("crs", Context.MODE_PRIVATE).getString("state", null) ?: return
        runCatching {
            val j = JSONObject(raw)
            state = restore(State(), j, true, true, true).let {
                it.copy(prefs = prefsFrom(j.getJSONObject("prefs")))
            }
        }
    }

    fun update(f: (State) -> State) {
        state = f(state)
        app?.getSharedPreferences("crs", Context.MODE_PRIVATE)?.edit()?.putString("state", state.toJson().toString())?.apply()
    }

    fun prefs(f: (Prefs) -> Prefs) = update { it.copy(prefs = f(it.prefs)) }

    fun backups(c: Context): List<File> =
        File(c.filesDir, "backups").listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun createBackup(c: Context) {
        val dir = File(c.filesDir, "backups").apply { mkdirs() }
        File(dir, "crsos-${System.currentTimeMillis()}.json").writeText(state.toJson().toString(2))
    }
}
