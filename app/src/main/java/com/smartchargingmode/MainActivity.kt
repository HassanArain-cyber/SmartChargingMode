package com.smartchargingmode

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.sqrt

private val ink = Color(0xFFEAF2FF)
private val mint = Color(0xFF83F1C6)
private val panel = Color(0xDD202C3B)
internal val backgrounds = listOf(0xFF101626, 0xFF163D39, 0xFF302442, 0xFF3A2930)
internal val foregrounds = listOf(0xFFEAF2FF, 0xFF83F1C6, 0xFFFFD89A, 0xFFFFBAD0)
private val durations = listOf("30 seconds" to 30, "50 seconds" to 50, "1 minute" to 60, "2 minutes" to 120, "3 minutes" to 180, "Never" to -1)
internal val widgets = listOf("Temperature", "Voltage", "Current", "Estimated power", "Status", "Display")
internal fun format(v: Double, digits: Int = 1) = String.format(Locale.US, "%.${digits}f", v)

internal data class Reading(val percent: Int? = null, val temp: Float? = null, val voltage: Double? = null,
                           val current: Double? = null, val status: String = "Unknown", val plugged: Boolean = false, val averageCurrent: Boolean = false)

internal fun readBattery(context: Context): Reading {
    val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return Reading()
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val temp = if (i.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.div(10f) else null
    val mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
    val bm = context.getSystemService(BatteryManager::class.java)
    val microamps = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val averageMicroamps = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
    val status = when (i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
        else -> "Unknown"
    }
    val current = chooseCurrent(microamps, averageMicroamps, status == "Charging" || status == "Discharging")
    return Reading(batteryPercent(level, scale), temp,
        batteryVolts(mv), current.amps, status, i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0, current.average)
}

class MainActivity : ComponentActivity() {
    private var launchDashboard by mutableStateOf(false)
    private var foreground by mutableStateOf(false)
    override fun onStart() { super.onStart(); foreground = true }
    override fun onStop() { foreground = false; super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchDashboard = intent.getBooleanExtra("charging_dashboard", false)
        setContent { App(launchDashboard, foreground, onLaunchConsumed = { launchDashboard = false; intent.removeExtra("charging_dashboard") }, onExit = { finish() }) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchDashboard = intent.getBooleanExtra("charging_dashboard", false)
    }
}

@Composable
private fun App(openCharging: Boolean, foreground: Boolean, onLaunchConsumed: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    val activity = context as Activity
    val prefs = remember { context.getSharedPreferences("dashboard", Context.MODE_PRIVATE) }
    var reading by remember { mutableStateOf(readBattery(context)) }
    var minimum by remember { mutableStateOf(if (prefs.contains("min")) prefs.getFloat("min", 0f) else null) }
    var maximum by remember { mutableStateOf(if (prefs.contains("max")) prefs.getFloat("max", 0f) else null) }
    var dashboard by remember { mutableStateOf(false) }
    var fromNotification by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var autoLockScreen by remember { mutableStateOf(prefs.getBoolean("autoLockScreen", false)) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LaunchedEffect(foreground) { if (foreground) overlayGranted = Settings.canDrawOverlays(context) }
    val overlaySettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlayGranted = Settings.canDrawOverlays(context)
    }
    fun requestOverlayPermission() {
        try {
            overlaySettings.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)))
        } catch (_: RuntimeException) {
            android.widget.Toast.makeText(context, "Open Settings > Display over other apps and select SmartChargingMode", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val monitoring by ChargingMonitorService.running
    BackHandler(enabled = settings || dashboard) {
        if (settings) settings = false else { dashboard = false; fromNotification = false }
    }
    var bg by remember { mutableIntStateOf(prefs.getInt("bg", 0).coerceIn(0, backgrounds.lastIndex)) }
    var fg by remember { mutableIntStateOf(prefs.getInt("fg", 0).coerceIn(0, foregrounds.lastIndex)) }
    var size by remember { mutableFloatStateOf(prefs.getFloat("size", 1f).coerceIn(.8f, 1.4f)) }
    var batterySize by remember { mutableFloatStateOf(prefs.getFloat("batterySize", 1f).coerceIn(.65f, 1.4f)) }
    var duration by remember { mutableIntStateOf(prefs.getInt("duration", 30)) }
    var order by remember { mutableStateOf(prefs.getString("order", null)?.split('|')?.takeIf { it.size == widgets.size && it.toSet() == widgets.toSet() } ?: widgets) }
    var visible by remember { mutableStateOf(widgets.associateWith { prefs.getBoolean("show_$it", true) }) }
    var freeLayout by remember { mutableStateOf(prefs.getBoolean("freeLayout", false)) }
    var showBattery by remember { mutableStateOf(prefs.getBoolean("showBattery", true)) }
    var widgetOpacity by remember { mutableFloatStateOf(prefs.getFloat("widgetOpacity", .55f).coerceIn(.15f, .95f)) }
    var placements by remember {
        mutableStateOf(dashboardWidgetNames.associateWith { name ->
            parsePlacement(prefs.getString("placement_$name", null), defaultPlacement(name))
        })
    }
    var selectedWidget by remember { mutableStateOf(BATTERY_WIDGET) }
    var editingLayout by remember { mutableStateOf(false) }
    fun changePlacement(name: String, placement: WidgetPlacement) {
        val next = placement.sanitized()
        placements = placements + (name to next)
        prefs.edit().putString("placement_$name", next.encode()).apply()
    }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    val imageFile = remember { File(context.filesDir, "wallpaper") }
    val image = remember(wallpaperVersion) { decodeWallpaper(imageFile)?.asImageBitmap() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                // Copy to private storage; no persistent external URI grant is needed.
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val tmp = File(context.filesDir, "wallpaper.tmp")
                    tmp.outputStream().use { input.copyTo(it) }
                    if (tmp.renameTo(imageFile)) wallpaperVersion++
                }
            } catch (_: Exception) { android.widget.Toast.makeText(context, "Could not load image", android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(foreground) {
        if (!foreground) return@LaunchedEffect
        while (true) {
            val next = readBattery(context)
            reading = next
            val old = TemperatureRange(
                if (prefs.contains("min")) prefs.getFloat("min", 0f) else null,
                if (prefs.contains("max")) prefs.getFloat("max", 0f) else null
            )
            val range = old.record(next.temp)
            minimum = range.low; maximum = range.high
            if (range != old) prefs.edit().putFloat("min", range.low!!).putFloat("max", range.high!!).apply()
            delay(1000)
        }
    }
    LaunchedEffect(openCharging) {
        if (openCharging) {
            reading = readBattery(context)
            if (reading.plugged) { dashboard = true; fromNotification = true; settings = false }
            onLaunchConsumed()
        }
    }
    // The timer belongs to this dashboard session; backgrounding never extends the deadline.
    var awakeRequested by remember { mutableStateOf(false) }
    LaunchedEffect(dashboard, reading.plugged, duration) {
        awakeRequested = dashboard && reading.plugged
        if (awakeRequested && duration > 0) {
            delay(duration * 1000L)
            awakeRequested = false
        }
    }
    DisposableEffect(foreground, dashboard, reading.plugged, awakeRequested, settings) {
        if (foreground && dashboard && reading.plugged && awakeRequested && !settings)
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    var wasPlugged by remember { mutableStateOf(reading.plugged) }
    LaunchedEffect(reading.plugged) {
        if (!wasPlugged && reading.plugged && foreground && !settings) { dashboard = true; fromNotification = false }
        if (wasPlugged && !reading.plugged && dashboard) {
            dashboard = false
            if (fromNotification) { fromNotification = false; onExit() }
        }
        wasPlugged = reading.plugged
    }
    DisposableEffect(dashboard, fromNotification, settings, reading.plugged) {
        if (Build.VERSION.SDK_INT >= 27) activity.setShowWhenLocked(dashboard && fromNotification && !settings && reading.plugged)
        onDispose { if (Build.VERSION.SDK_INT >= 27) activity.setShowWhenLocked(false) }
    }
    val scroll = remember(dashboard, settings) { ScrollState(0) }
    val widgetValues = dashboardWidgetNames.associateWith { name ->
        when (name) {
            BATTERY_WIDGET -> reading.percent?.let { "$it%" } ?: "Unavailable"
            "Temperature" -> "${reading.temp?.let { format(it.toDouble()) + " °C" } ?: "Unavailable"}\nLow ${minimum?.let { format(it.toDouble()) + " °C" } ?: "—"}  ·  High ${maximum?.let { format(it.toDouble()) + " °C" } ?: "—"}"
                            "Voltage" -> reading.voltage?.let { "${format(it, 2)} V" } ?: "Unavailable"
                            "Current" -> reading.current?.let { "${format(it * 1000, 0)} mA" + if (reading.averageCurrent) " · average" else "" } ?: "Unavailable"
                            "Estimated power" -> batteryWatts(reading.voltage, reading.current)?.let { "${format(it, 2)} W · battery-side estimate" + if (reading.averageCurrent) " · average" else "" } ?: "Unavailable"
                            "Status" -> reading.status
                            else -> displayInfo(context)
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = mint, onPrimary = Color(0xFF082B23), background = Color(0xFF101626), onBackground = ink, surface = panel, onSurface = ink, onSurfaceVariant = Color(0xFFC3CDD9))) {
        CompositionLocalProvider(LocalContentColor provides ink) {
        Box(Modifier.fillMaxSize().background(if (dashboard) Color(backgrounds[bg]) else Color(0xFF101626))) {
            if (dashboard && image != null) {
                Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .48f)))
            }
            if (!dashboard || image == null) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(if (dashboard) backgrounds[bg] else 0xFF101626), Color(0xFF080D15)))))
            val textColor = if (dashboard) Color(foregrounds[fg]) else ink
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (dashboard) "CHARGING MODE" else "SMART CHARGING", color = mint, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                        Text(if (settings) "Personalize" else if (dashboard) "Charging station" else "Battery overview", color = textColor, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { settings = !settings }) { Text(if (settings) "Done" else "Customize") }
                }
                if (settings) {
                    Text("Make the charging screen yours", color = ink.copy(alpha = .7f))
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF202C3B), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Automatic lock-screen charging", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                Switch(checked = autoLockScreen, onCheckedChange = {
                                    autoLockScreen = it
                                    prefs.edit().putBoolean("autoLockScreen", it).apply()
                                    if (it && !overlayGranted) requestOverlayPermission()
                                })
                            }
                            Text("Show the charging screen automatically when you connect power with the phone locked or asleep. Requires background monitoring and Android's display-over-other-apps permission. Does not unlock your phone.", color = ink.copy(alpha = .8f), fontSize = 12.sp)
                            Text(if (overlayGranted) "Display permission: granted" else "Display permission: not granted", color = if (overlayGranted) mint else Color(0xFFFFD89A), fontSize = 12.sp)
                            if (!overlayGranted) OutlinedButton(onClick = { requestOverlayPermission() }) { Text("Grant display permission") }
                            Text(if (monitoring) "Background monitoring: running" else "Background monitoring: off — enable it in the overview", color = ink.copy(alpha = .85f), fontSize = 12.sp)
                        }
                    }
                    Text("Wallpaper", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { picker.launch("image/*") }) { Text("Choose image") }
                        OutlinedButton(onClick = { imageFile.delete(); wallpaperVersion++ }) { Text("Remove") }
                    }
                    Text("Background color", fontWeight = FontWeight.Bold)
                    Row { backgrounds.forEachIndexed { index, c -> ColorChoice(Color(c), index == bg) { bg = index; prefs.edit().putInt("bg", index).apply() } } }
                    Text("Text color", fontWeight = FontWeight.Bold)
                    Row { foregrounds.forEachIndexed { index, c -> ColorChoice(Color(c), index == fg) { fg = index; prefs.edit().putInt("fg", index).apply() } } }
                    Text("Widget text size: ${format(size.toDouble(), 1)}×", fontWeight = FontWeight.Bold)
                    Slider(value = size, onValueChange = { size = it; prefs.edit().putFloat("size", it).apply() }, valueRange = .8f..1.4f)
                    Text("Battery percentage size", fontWeight = FontWeight.Bold)
                    Slider(value = batterySize, onValueChange = { batterySize = it; prefs.edit().putFloat("batterySize", it).apply() }, valueRange = .65f..1.4f)
                    Text("Keep screen awake while charging", fontWeight = FontWeight.Bold)
                    durations.forEach { (label, seconds) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = duration == seconds, onClick = { duration = seconds; prefs.edit().putInt("duration", seconds).apply() })
                            Text(label)
                        }
                    }
                    Text("Dashboard layout", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (freeLayout) "Free placement" else "Compact dashboard", Modifier.weight(1f))
                        Switch(checked = freeLayout, onCheckedChange = {
                            freeLayout = it; prefs.edit().putBoolean("freeLayout", it).apply()
                            if (!it) editingLayout = false
                        })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Show battery percentage", Modifier.weight(1f))
                        Switch(checked = showBattery, onCheckedChange = { showBattery = it; prefs.edit().putBoolean("showBattery", it).apply() })
                    }
                    if (freeLayout) {
                        Text("Widget background opacity")
                        Slider(value = widgetOpacity, onValueChange = { widgetOpacity = it; prefs.edit().putFloat("widgetOpacity", it).apply() }, valueRange = .15f..0.95f)
                        OutlinedButton(onClick = { editingLayout = !editingLayout }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (editingLayout) "Close layout editor" else "Edit widget positions and sizes")
                        }
                        if (editingLayout) {
                            PlacementControls(dashboardWidgetNames, selectedWidget, placements.getValue(selectedWidget),
                                onSelect = { selectedWidget = it },
                                onChange = { changePlacement(selectedWidget, it) },
                                onReset = {
                                    placements = dashboardWidgetNames.associateWith { defaultPlacement(it) }
                                    val edit = prefs.edit()
                                    dashboardWidgetNames.forEach { edit.remove("placement_$it") }
                                    edit.apply()
                                })
                            Text("Preview includes all widgets. Hidden widgets are omitted on the charging dashboard.", fontSize = 12.sp)
                            FreeWidgetCanvas(dashboardWidgetNames, widgetValues, placements,
                                Color(foregrounds[fg]), mint, Color(backgrounds[bg]), widgetOpacity,
                                editing = true, selected = selectedWidget, onSelect = { selectedWidget = it }, onChange = ::changePlacement)
                        }
                    }
                    Text(if (freeLayout) "Widget visibility" else "Widgets · toggle visibility and reorder", fontWeight = FontWeight.Bold)
                    order.forEachIndexed { index, name ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = visible[name] == true, onCheckedChange = { visible = visible + (name to it); prefs.edit().putBoolean("show_$name", it).apply() })
                            Text(name, Modifier.weight(1f).padding(start = 10.dp))
                            TextButton(enabled = index > 0, onClick = { val list = order.toMutableList(); java.util.Collections.swap(list, index, index - 1); order = list; prefs.edit().putString("order", list.joinToString("|")).apply() }) { Text("↑") }
                            TextButton(enabled = index < order.lastIndex, onClick = { val list = order.toMutableList(); java.util.Collections.swap(list, index, index + 1); order = list; prefs.edit().putString("order", list.joinToString("|")).apply() }) { Text("↓") }
                        }
                    }
                    OutlinedButton(onClick = { minimum = null; maximum = null; prefs.edit().remove("min").remove("max").apply() }) { Text("Reset temperature history") }
                    Text("History is recorded while this app is open or background monitoring is running. Reset starts a new history.", color = ink.copy(alpha = .65f), fontSize = 12.sp)
                } else {
                    Spacer(Modifier.height(8.dp))
                    if (dashboard && freeLayout) {
                        val names = dashboardWidgetNames.filter { if (it == BATTERY_WIDGET) showBattery else visible[it] == true }
                        FreeWidgetCanvas(names, widgetValues, placements, textColor, mint, Color.Transparent, widgetOpacity)
                    } else {
                        PremiumDashboard(reading.percent, reading.status, reading.plugged,
                            if (dashboard) order.filter { visible[it] == true } else widgets,
                            widgetValues, !dashboard || showBattery, textColor, mint,
                            if (dashboard) batterySize else 1f, if (dashboard) size else 1f,
                            if (dashboard) widgetOpacity else .40f)
                    }
                    Button(onClick = { dashboard = !dashboard; fromNotification = false }, modifier = Modifier.fillMaxWidth()) { Text(if (dashboard) "Return to overview" else "Open charging dashboard") }
                    if (!dashboard) {
                        OutlinedButton(onClick = { settings = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (autoLockScreen && overlayGranted) "Automatic charging screen: enabled" else "Set up automatic charging screen")
                        }
                        OutlinedButton(onClick = {
                            val service = Intent(context, ChargingMonitorService::class.java)
                            if (monitoring) context.stopService(service) else {
                                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                try {
                                    ContextCompat.startForegroundService(context, service)
                                } catch (_: IllegalStateException) {
                                    android.widget.Toast.makeText(context, "Open the app and try enabling monitoring again", android.widget.Toast.LENGTH_SHORT).show()
                                } catch (_: SecurityException) {
                                    android.widget.Toast.makeText(context, "Background monitoring is unavailable", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (monitoring) "Stop background monitoring" else "Enable background monitoring")
                        }
                        Text(if (monitoring) "Monitoring is active until stopped. Allow notifications for charging alerts." else "Optional: monitor temperature and charger connections when the app is closed. Uses an ongoing notification.", color = ink.copy(alpha = .7f), fontSize = 12.sp)
                    }
                    if (reading.current == null) Text("Current sensor unavailable or reporting zero during active charging/discharging. Power cannot be estimated.", color = textColor.copy(alpha = .7f), fontSize = 12.sp)
                    Text("Power is an estimate at the battery, not USB input. Measurements depend on your device.", color = textColor.copy(alpha = .65f), fontSize = 12.sp)
                }
            }
        }
        }
    }
}

@Composable private fun ColorChoice(color: Color, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(4.dp)) {
        Box(Modifier.size(38.dp).background(color, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { if (selected) Text("✓", color = if (color.red + color.green + color.blue > 1.5f) Color.Black else Color.White) }
    }
}

@Suppress("DEPRECATION")
internal fun displayInfo(context: Context): String {
    val metrics = android.util.DisplayMetrics()
    (context as Activity).windowManager.defaultDisplay.getRealMetrics(metrics)
    val widthIn = if (metrics.xdpi > 0) metrics.widthPixels / metrics.xdpi else 0f
    val heightIn = if (metrics.ydpi > 0) metrics.heightPixels / metrics.ydpi else 0f
    val diagonal = if (widthIn > 0 && heightIn > 0) " · ~${format(sqrt((widthIn * widthIn + heightIn * heightIn).toDouble()))} in diagonal" else ""
    return "${metrics.widthPixels} × ${metrics.heightPixels} px\n${metrics.densityDpi} dpi$diagonal\nPhysical size is approximate"
}

internal fun decodeWallpaper(file: File): android.graphics.Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
    return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}
