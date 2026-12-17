package com.example.sosrescue

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

/**
 * Watchdog foreground service — runs forever, restarts
 * ShakeService and checks AccessibilityService every 5 minutes.
 * This is the ONLY reliable way to keep services alive on all Android phones.
 */
class WatchdogService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val CHANNEL_ID = "watchdog_channel"

    companion object {
        fun start(context: Context) {
            context.startForegroundService(Intent(context, WatchdogService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(4001, buildNotification())
        startWatchdog()
        return START_STICKY
    }

    private fun startWatchdog() {
        scope.launch {
            while (isActive) {
                delay(5 * 60 * 1000L) // check every 5 minutes

                // 1. Restart ShakeService if not running
                try {
                    ShakeService.start(applicationContext)
                } catch (e: Exception) { }

                // 2. Check if accessibility service is enabled
                val accessEnabled = try {
                    val s = android.provider.Settings.Secure.getString(
                        contentResolver,
                        android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                    ) ?: ""
                    s.contains("sosrescue", ignoreCase = true)
                } catch (e: Exception) { false }

                if (!accessEnabled) {
                    // Notify user to re-enable
                    showReEnableNotif()
                }
            }
        }
    }

    private fun showReEnableNotif() {
        try {
            val pi = PendingIntent.getActivity(
                this, 0,
                Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                },
                PendingIntent.FLAG_IMMUTABLE
            )
            getSystemService(NotificationManager::class.java).notify(7777,
                NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle("⚠️ SOS Volume trigger stopped!")
                    .setContentText("Tap to re-enable Accessibility Service")
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build()
            )
        } catch (e: Exception) { }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Restart self if task removed
        val restart = PendingIntent.getService(
            this, 1,
            Intent(this, WatchdogService::class.java),
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1000L, restart)
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        // Restart self immediately when destroyed
        try {
            val restart = PendingIntent.getService(
                this, 1,
                Intent(this, WatchdogService::class.java),
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1000L, restart)
        } catch (e: Exception) { }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "SOS Watchdog",
                NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false); setSound(null, null); enableVibration(false)
            }
        )
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SOS Rescue — Always Ready")
            .setContentText("Vol+×3 or Shake anytime for emergency SOS")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .build()
}