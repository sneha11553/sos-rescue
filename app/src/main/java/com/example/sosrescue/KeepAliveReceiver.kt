package com.example.sosrescue

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Runs on BOOT_COMPLETED and periodically to check
 * if Accessibility Service is still enabled.
 * If not — shows a notification asking user to re-enable.
 */
class KeepAliveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_UNLOCKED,
            "com.htc.intent.action.QUICKBOOT_POWERON",
            "com.example.sosrescue.KEEPALIVE" -> {
                checkAccessibilityService(context)
                // Restart all background services on boot
                WatchdogService.start(context)
                ShakeService.start(context)
                // Restart Medical ID lock screen notification if it was enabled
                if (MedicalIdLockScreenService.isEnabled(context)) {
                    MedicalIdLockScreenService.enable(context)
                }
            }
        }
    }

    private fun checkAccessibilityService(context: Context) {
        val isEnabled = try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            enabled.contains("sosrescue", ignoreCase = true)
        } catch (e: Exception) { false }

        if (!isEnabled) {
            // Show notification to re-enable
            showReEnableNotification(context)
        }
    }

    private fun showReEnableNotification(context: Context) {
        try {
            val nm = context.getSystemService(android.app.NotificationManager::class.java)

            // Create channel
            val channel = android.app.NotificationChannel(
                "sos_keepalive",
                "SOS Rescue Alert",
                android.app.NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)

            val pi = android.app.PendingIntent.getActivity(
                context, 0,
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                },
                android.app.PendingIntent.FLAG_IMMUTABLE
            )

            val notif = androidx.core.app.NotificationCompat.Builder(context, "sos_keepalive")
                .setContentTitle("⚠️ SOS Rescue — Action Needed")
                .setContentText("Volume & Shake SOS stopped. Tap to re-enable.")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()

            nm.notify(7777, notif)
        } catch (e: Exception) { e.printStackTrace() }
    }
}