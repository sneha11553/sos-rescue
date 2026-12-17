package com.example.sosrescue

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class MedicalIdLockScreenService : Service() {

    companion object {
        const val CHANNEL_ID  = "medical_id_lockscreen_channel"
        const val NOTIF_ID    = 2001
        const val PREF_KEY    = "medical_id_lockscreen_enabled"

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                .getBoolean(PREF_KEY, false)

        fun enable(context: Context) {
            context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                .edit().putBoolean(PREF_KEY, true).apply()
            val intent = Intent(context, MedicalIdLockScreenService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                context.startForegroundService(intent)
            else
                context.startService(intent)
        }

        fun disable(context: Context) {
            context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                .edit().putBoolean(PREF_KEY, false).apply()
            context.stopService(Intent(context, MedicalIdLockScreenService::class.java))
        }

        fun refresh(context: Context) {
            if (isEnabled(context)) {
                disable(context)
                enable(context)
            }
        }

        private fun buildLines(notes: EmergencyNotes): List<Pair<String, String>> {
            return buildList {
                if (notes.name.isNotBlank())        add("Name"         to notes.name)
                if (notes.age.isNotBlank())         add("Age"          to notes.age)
                if (notes.bloodGroup.isNotBlank())  add("Blood Group"  to notes.bloodGroup)
                if (notes.allergies.isNotBlank())   add("Allergies"    to notes.allergies)
                if (notes.medications.isNotBlank()) add("Medications"  to notes.medications)
                if (notes.conditions.isNotBlank())  add("Conditions"   to notes.conditions)
                if (notes.doctorName.isNotBlank())  add("Doctor"       to notes.doctorName)
                if (notes.doctorPhone.isNotBlank()) add("Doctor Phone" to notes.doctorPhone)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // FIX 1: Delete old channel first so updated lockscreenVisibility takes effect.
        // Android ignores channel property updates after first creation — must delete and recreate.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                .deleteNotificationChannel(CHANNEL_ID)
        }
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notes = loadEmergencyNotes(this)
        startForeground(NOTIF_ID, buildNotification(notes))
        return START_STICKY
    }

    private fun buildNotification(notes: EmergencyNotes): Notification {
        val lines = buildLines(notes)

        val tapIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (lines.isEmpty())
            "No medical info saved. Tap to add."
        else
            lines.take(2).joinToString("  |  ") { "${it.first}: ${it.second}" }

        val expandedText = if (lines.isEmpty())
            "No medical information saved yet.\nTap to open app and fill in your Medical ID."
        else
            lines.joinToString("\n") { "${it.first}:  ${it.second}" }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_myplaces)
            .setContentTitle("MEDICAL ID - Emergency Info")
            .setContentText(contentText)
            .setColor(0xFFFF1744.toInt())
            .setColorized(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)        // FIX 2: MAX not HIGH
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // FIX 3: show on lock screen
            .setOngoing(true)
            .setContentIntent(tapIntent)
            .setFullScreenIntent(tapIntent, false)               // FIX 4: forces lock screen display
            .setShowWhen(false)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(expandedText)
                    .setBigContentTitle("MEDICAL ID - For Emergency Responders")
                    .setSummaryText("Swipe down to see full info")
            )

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Medical ID Lock Screen",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description          = "Shows Medical ID on lock screen for emergency responders"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC  // FIX 5: set on channel too
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
}