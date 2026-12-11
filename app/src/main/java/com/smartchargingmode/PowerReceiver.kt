package com.smartchargingmode

import android.app.Notification
import android.app.KeyguardManager
import android.os.PowerManager
import android.provider.Settings
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

// Explicitly enabled by the user while the activity is visible. No wake lock or boot receiver.
class ChargingMonitorService : Service() {
    companion object {
        val running = mutableStateOf(false)
        private const val MONITOR_ID = 18
        private const val CHARGE_ID = 17
        private const val STOP = "com.smartchargingmode.STOP_MONITOR"
    }

    private val manager by lazy { getSystemService(NotificationManager::class.java) }
    private var registered = false
    private var lastPlugged: Boolean? = null
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) sample(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (registered) return START_NOT_STICKY
        manager.createNotificationChannel(NotificationChannel("monitor", "Background battery monitor", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel("charging", "Charging dashboard", NotificationManager.IMPORTANCE_DEFAULT))
        val initial = notification(false)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(MONITOR_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(MONITOR_ID, initial)
        }
        running.value = true
        val sticky = ContextCompat.registerReceiver(this, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
        sticky?.let { sample(it) }
        return START_NOT_STICKY
    }

    private fun open(plugged: Boolean): PendingIntent {
        val intent = if (plugged) Intent(this, ChargingScreenActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        else Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, if (plugged) 17 else 18, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun notification(plugged: Boolean): Notification {
        val stop = PendingIntent.getService(this, 19, Intent(this, ChargingMonitorService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("SmartChargingMode monitoring")
            .setContentText(if (plugged) "Power connected • tap for dashboard" else "Waiting for charger • tap for battery overview")
            .setContentIntent(open(plugged)).setOnlyAlertOnce(true).setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stop).build()
    }

    private fun sample(intent: Intent) {
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val raw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        if (raw != Int.MIN_VALUE) {
            val prefs = getSharedPreferences("dashboard", MODE_PRIVATE)
            val old = TemperatureRange(
                if (prefs.contains("min")) prefs.getFloat("min", 0f) else null,
                if (prefs.contains("max")) prefs.getFloat("max", 0f) else null
            )
            val next = old.record(raw / 10f)
            if (next != old) prefs.edit().putFloat("min", next.low!!).putFloat("max", next.high!!).apply()
        }
        if (lastPlugged != plugged) {
            val newlyConnected = lastPlugged == false && plugged
            lastPlugged = plugged
            if (newlyConnected) launchLockScreenIfAllowed()
            try {
                manager.notify(MONITOR_ID, notification(plugged))
                if (plugged) {
                    manager.notify(CHARGE_ID, NotificationCompat.Builder(this, "charging")
                        .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                        .setContentTitle("Power connected")
                        .setContentText("Tap to open your charging dashboard")
                        .setContentIntent(open(true)).setAutoCancel(true).build())
                } else manager.cancel(CHARGE_ID)
            } catch (_: SecurityException) { /* Notifications may be disabled. */ }
        }
    }

    private fun launchLockScreenIfAllowed() {
        val prefs = getSharedPreferences("dashboard", MODE_PRIVATE)
        if (!prefs.getBoolean("autoLockScreen", false) || !Settings.canDrawOverlays(this)) return
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        if (!locked && interactive) return // Never interrupt active use of an unlocked phone.
        try {
            startActivity(Intent(this, ChargingScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } catch (_: RuntimeException) { /* Notification remains the fallback if OEM blocks launch. */ }
    }

    override fun onDestroy() {
        if (registered) unregisterReceiver(receiver)
        registered = false
        running.value = false
        manager.cancel(CHARGE_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
