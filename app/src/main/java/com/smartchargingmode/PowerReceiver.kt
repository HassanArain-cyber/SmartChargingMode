package com.smartchargingmode

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Power broadcasts are exempt from the manifest implicit broadcast restrictions. */
class PowerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (intent.action == Intent.ACTION_POWER_DISCONNECTED) {
            manager.cancel(17)
            return
        }
        if (intent.action != Intent.ACTION_POWER_CONNECTED) return
        manager.createNotificationChannel(NotificationChannel("charging", "Charging dashboard", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Open the charging dashboard when power is connected"
        })
        val open = Intent(context, MainActivity::class.java).putExtra("charging_dashboard", true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, 17, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, "charging")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Power connected")
            .setContentText("Tap to open your charging dashboard")
            .setContentIntent(pending).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(context).notify(17, notification) } catch (_: SecurityException) { /* Notification permission denied. */ }
    }
}
