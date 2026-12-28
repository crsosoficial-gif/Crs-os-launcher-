package com.iliasmusic.crsos

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*

val widgetNames = mapOf("clock" to "Reloj", "calendar" to "Calendario", "weather" to "Clima", "music" to "Música")

fun widgetHeight(w: Widget) = if (w.size == "L") 300 else 144

@Composable
fun WidgetCard(w: Widget, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(
        modifier.height(widgetHeight(w).dp), shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (Store.state.prefs.highContrast) 1f else .75f)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center) {
            when (w.type) {
                "clock" -> Clock()
                "calendar" -> Today(w.size == "L", Modifier.clickable {
                    context.safeStart(android.content.Intent.makeMainSelectorActivity(
                        android.content.Intent.ACTION_MAIN, android.content.Intent.CATEGORY_APP_CALENDAR))
                })
                "weather" -> Weather()
                "music" -> Music()
            }
        }
    }
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), style = MaterialTheme.typography.displayMedium, maxLines = 1)
    Text(SimpleDateFormat("EEEE d", Locale("es")).format(now), maxLines = 1)
}

@Composable
private fun Today(month: Boolean, modifier: Modifier) {
    val cal = Calendar.getInstance()
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(SimpleDateFormat("MMMM yyyy", Locale("es")).format(cal.time), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        if (!month) Text("${cal.get(Calendar.DAY_OF_MONTH)}", style = MaterialTheme.typography.displayMedium)
        else {
            val today = cal.get(Calendar.DAY_OF_MONTH)
            val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val cells = List(offset) { "" } + (1..days).map { "$it" }
            (listOf("L", "M", "X", "J", "V", "S", "D") + cells).chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    repeat(7) { i ->
                        val d = week.getOrElse(i) { "" }
                        Text(d, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = if (d == "$today") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (d == "$today") FontWeight.Black else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

private fun fetchWeather(city: String): String {
    val name = URLEncoder.encode(city, "UTF-8")
    val geo = JSONObject(URL("https://geocoding-api.open-meteo.com/v1/search?count=1&language=es&name=$name").readText())
    val place = geo.getJSONArray("results").getJSONObject(0)
    val f = JSONObject(URL("https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}" +
        "&longitude=${place.getDouble("longitude")}&current=temperature_2m,weather_code").readText()).getJSONObject("current")
    val sky = when (f.getInt("weather_code")) {
        0 -> "Despejado"; 1, 2, 3 -> "Nubes"; 45, 48 -> "Niebla"
        in 51..67, in 80..82 -> "Lluvia"; in 71..77, 85, 86 -> "Nieve"; else -> "Tormenta"
    }
    return "${f.getDouble("temperature_2m").toInt()}°|$sky"
}

@Composable
private fun Weather() {
    val city = Store.state.prefs.city
    var data by remember(city) { mutableStateOf("—|Cargando") }
    LaunchedEffect(city) {
        while (true) {
            data = withContext(Dispatchers.IO) { runCatching { fetchWeather(city) }.getOrDefault("—|Sin conexión") }
            delay(30 * 60_000L)
        }
    }
    val (temp, sky) = data.split("|")
    Text(city, fontWeight = FontWeight.Bold, maxLines = 1)
    Text(temp, style = MaterialTheme.typography.displayMedium)
    Text("$sky · Open-Meteo", style = MaterialTheme.typography.bodySmall, maxLines = 1)
}

@Composable
private fun Music() {
    val audio = LocalContext.current.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    fun key(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
    Text("Música", fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        TextButton({ key(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) { Text("Anterior") }
        Button({ key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) { Text("▶ / ❚❚") }
        TextButton({ key(KeyEvent.KEYCODE_MEDIA_NEXT) }) { Text("Siguiente") }
    }
}
