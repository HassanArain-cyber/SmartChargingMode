package com.smartchargingmode

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

/** A separate, read-only charging surface. Never requests keyguard dismissal. */
class ChargingScreenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!readBattery(this).plugged) { finish(); return }
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        val prefs = getSharedPreferences("dashboard", Context.MODE_PRIVATE)
        val seconds = prefs.getInt("duration", 30)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            var reading by remember { mutableStateOf(readBattery(this)) }
            val wallpaper = remember { decodeWallpaper(File(filesDir, "wallpaper"))?.asImageBitmap() }
            val background = Color(backgrounds[prefs.getInt("bg", 0).coerceIn(0, backgrounds.lastIndex)])
            val foreground = Color(foregrounds[prefs.getInt("fg", 0).coerceIn(0, foregrounds.lastIndex)])
            val accent = Color(0xFF83F1C6)
            val free = prefs.getBoolean("freeLayout", false)
            val showBattery = prefs.getBoolean("showBattery", true)
            val opacity = prefs.getFloat("widgetOpacity", .55f).coerceIn(.15f, .95f)
            val names = remember {
                val saved = prefs.getString("order", null)?.split('|')?.takeIf { it.size == widgets.size && it.toSet() == widgets.toSet() } ?: widgets
                saved.filter { prefs.getBoolean("show_$it", true) }
            }
            val placements = remember { dashboardWidgetNames.associateWith { parsePlacement(prefs.getString("placement_$it", null), defaultPlacement(it)) } }
            var low by remember { mutableStateOf<Float?>(null) }
            var high by remember { mutableStateOf<Float?>(null) }
            LaunchedEffect(Unit) {
                while (true) {
                    reading = readBattery(this@ChargingScreenActivity)
                    if (!reading.plugged) { finish(); break }
                    low = if (prefs.contains("min")) prefs.getFloat("min", 0f) else null
                    high = if (prefs.contains("max")) prefs.getFloat("max", 0f) else null
                    delay(1000)
                }
            }
            LaunchedEffect(Unit) {
                if (seconds != -1) {
                    delay(seconds.coerceIn(1, 180) * 1000L)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    // Return to the actual lock screen; the OS controls display timeout.
                    finish()
                }
            }
            val values = dashboardWidgetNames.associateWith { name ->
                when (name) {
                    BATTERY_WIDGET -> reading.percent?.let { "$it%" } ?: "Unavailable"
                    "Temperature" -> "${reading.temp?.let { format(it.toDouble()) + " °C" } ?: "Unavailable"}\nLow ${low?.let { format(it.toDouble()) } ?: "—"}° · High ${high?.let { format(it.toDouble()) } ?: "—"}°"
                    "Voltage" -> reading.voltage?.let { "${format(it, 2)} V" } ?: "Unavailable"
                    "Current" -> reading.current?.let { "${format(it * 1000, 0)} mA" + if (reading.averageCurrent) " · average" else "" } ?: "Unavailable"
                    "Estimated power" -> batteryWatts(reading.voltage, reading.current)?.let { "${format(it, 2)} W · battery-side estimate" + if (reading.averageCurrent) " · average" else "" } ?: "Unavailable"
                    "Status" -> reading.status
                    else -> displayInfo(this)
                }
            }
            MaterialTheme(colorScheme = darkColorScheme(primary = accent, onPrimary = Color(0xFF062C23), background = background, onBackground = foreground, surface = Color(0xFF16202A), onSurface = foreground)) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(background, Color(0xFF05080D))))) {
                    if (wallpaper != null) {
                        Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .42f)))
                    }
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("SMART CHARGING MODE", color = accent, letterSpacing = 3.sp, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        if (free) FreeWidgetCanvas((if (showBattery) listOf(BATTERY_WIDGET) else emptyList()) + names, values, placements, foreground, accent, Color.Transparent, opacity)
                        else PremiumDashboard(reading.percent, reading.status, reading.plugged, names, values, showBattery, foreground, accent,
                            prefs.getFloat("batterySize", 1f).coerceIn(.65f, 1.4f), prefs.getFloat("size", 1f).coerceIn(.8f, 1.4f), opacity)
                        Text("Battery-side power estimate", color = foreground.copy(alpha = .7f), fontSize = 11.sp)
                        TextButton(onClick = { finish() }) { Text("Dismiss") }
                    }
                }
            }
        }
    }

    override fun onStop() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onStop()
        if (!isFinishing) finish()
    }
}
