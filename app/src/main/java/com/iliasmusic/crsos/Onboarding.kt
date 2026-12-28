package com.iliasmusic.crsos

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

fun requestHomeRole(c: Context) {
    if (Build.VERSION.SDK_INT >= 29 && c is Activity) {
        val rm = c.getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            c.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1)
            return
        }
    }
    c.safeStart(Intent(Settings.ACTION_HOME_SETTINGS))
}

@Composable
fun Onboarding() {
    var step by remember { mutableIntStateOf(0) }
    val p = Store.state.prefs
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            if (step == 0) {
                Text("CRS OS", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Text("Easy. Secure. Reliable.")
                Button({ step = 1 }) { Text("Comenzar") }
            } else {
                Text("Configuración inicial", style = MaterialTheme.typography.headlineMedium)
                Choice("Dispositivo", listOf("auto" to "Automático", "phone" to "Teléfono", "tablet" to "Tablet"), p.device) { v ->
                    Store.prefs { it.copy(device = v, columns = if (v == "tablet") 6 else 4, rows = if (v == "tablet") 5 else 6,
                        dockSize = if (v == "tablet") 7 else 4) }
                }
                Choice("Modo", listOf("light" to "Claro", "dark" to "Oscuro", "system" to "Sistema"), p.mode) { v -> Store.prefs { it.copy(mode = v) } }
                Choice("Tema", themes.map { it.name to it.name }, p.theme) { n -> applyTheme(themes.first { it.name == n }) }
                Choice("Iconos", listOf("48" to "Pequeños", "58" to "Medianos", "70" to "Grandes"), "${p.iconSize}") { v ->
                    Store.prefs { it.copy(iconSize = v.toInt()) }
                }
                OutlinedButton({ requestHomeRole(context) }) { Text("Usar como pantalla de inicio") }
                Button({ Store.prefs { it.copy(onboarded = true) } }) { Text("Finalizar") }
            }
        }
    }
}
