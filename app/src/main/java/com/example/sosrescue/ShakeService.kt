package com.example.sosrescue

import android.app.*
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt

/**
 * Foreground service that keeps accelerometer running
 * even when screen is off — so shake works on locked screen.
 */
class ShakeService : Service() {

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private lateinit var wakeLock: android.os.PowerManager.WakeLock

    private var shakeCount    = 0
    private var lastShakeTime = 0L
    private var firstShakeTime = 0L   // time of the first shake in current sequence
    private var lastX = 0f; private var lastY = 0f; private var lastZ = 0f
    private var lastUpdate    = 0L

    // Higher threshold = needs a stronger, more deliberate shake
    // 800 is strong enough to avoid game vibrations/taps triggering it
    private val SHAKE_THRESHOLD = 800

    // Need 5 hard shakes (was 3) — harder to do accidentally while gaming
    private val SHAKE_REQUIRED  = 5

    // All 5 shakes must happen within 2 seconds — must be continuous, deliberate
    private val SHAKE_WINDOW_MS = 2000L

    // If no shake for 1.5s, reset the counter — broken pattern = not intentional
    private val SHAKE_RESET_MS  = 1500L

    // 5-second cancel window after shakes detected — user can cancel before SOS fires
    private val CANCEL_WINDOW_MS = 5000L

    private var cancelPending = false   // true when countdown is running
    private var cancelHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var cancelRunnable: Runnable? = null

    private val CHANNEL_ID      = "shake_service_channel"
    private val CANCEL_NOTIF_ID = 3002
    private val CANCEL_ACTION   = "com.example.sosrescue.CANCEL_SHAKE_SOS"

    companion object {
        fun start(context: Context) {
            context.startForegroundService(Intent(context, ShakeService::class.java))
        }
        fun stop(context: Context) {
            context.stopService(Intent(context, ShakeService::class.java))
        }
    }

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (LiveTrackingService.sosActive) return

            val now = System.currentTimeMillis()
            if (now - lastUpdate < 100) return
            val diffTime = now - lastUpdate
            lastUpdate = now

            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            val speed = sqrt(
                ((x - lastX) * (x - lastX) +
                        (y - lastY) * (y - lastY) +
                        (z - lastZ) * (z - lastZ)).toDouble()
            ) / diffTime * 10000

            lastX = x; lastY = y; lastZ = z

            if (speed > SHAKE_THRESHOLD) {
                val gap = now - lastShakeTime
                if (gap > 200L) {
                    // Reset counter if too much time passed since last shake
                    if (now - lastShakeTime > SHAKE_RESET_MS) {
                        shakeCount = 0
                        firstShakeTime = now
                    }

                    // Record first shake time to enforce the time window
                    if (shakeCount == 0) firstShakeTime = now

                    shakeCount++
                    lastShakeTime = now

                    // All shakes must happen within SHAKE_WINDOW_MS (2 seconds)
                    // This prevents slow/accidental shakes from building up
                    val withinWindow = (now - firstShakeTime) <= SHAKE_WINDOW_MS

                    if (shakeCount >= SHAKE_REQUIRED && withinWindow && !cancelPending) {
                        shakeCount = 0
                        startCancelCountdown()  // Show cancel window before firing SOS
                    } else if (!withinWindow) {
                        // Shakes were too spread out — reset and start fresh
                        shakeCount = 1
                        firstShakeTime = now
                    }
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        // PARTIAL_WAKE_LOCK keeps CPU + sensors alive with screen off
        val pm = getSystemService(android.os.PowerManager::class.java)
        wakeLock = pm.newWakeLock(
            android.os.PowerManager.PARTIAL_WAKE_LOCK,
            "SOSRescue::ShakeWakeLock"
        ).apply { acquire(24 * 60 * 60 * 1000L) } // 24 hours max

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(3001, buildNotification())

        // Register sensor with SENSOR_DELAY_NORMAL — works with screen off
        accelerometer?.let {
            sensorManager.registerListener(
                shakeListener,
                it,
                SensorManager.SENSOR_DELAY_NORMAL
            )
        }

        return START_STICKY // restart if killed
    }

    /**
     * Called when enough shakes are detected.
     * Shows a 5-second cancel notification before actually firing SOS.
     * If user taps "CANCEL" within 5 seconds → SOS is aborted.
     * If user does nothing → SOS fires automatically after 5 seconds.
     */
    private fun startCancelCountdown() {
        if (LiveTrackingService.sosActive) return
        cancelPending = true

        // Vibrate to alert user that SOS is about to fire
        try {
            val vib = getSystemService(android.os.Vibrator::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vib?.vibrate(android.os.VibrationEffect.createWaveform(
                    longArrayOf(0, 200, 100, 200), -1))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(longArrayOf(0, 200, 100, 200), -1)
            }
        } catch (e: Exception) { }

        // Show a high-priority notification with a CANCEL button
        showCancelNotification()

        android.widget.Toast.makeText(this,
            "Shake detected! SOS in 5 seconds... Tap notification to cancel",
            android.widget.Toast.LENGTH_LONG).show()

        // Schedule SOS to fire after 5 seconds
        cancelRunnable = Runnable {
            cancelPending = false
            dismissCancelNotification()
            triggerSos()  // Fire SOS if not cancelled
        }
        cancelHandler.postDelayed(cancelRunnable!!, CANCEL_WINDOW_MS)
    }

    /** Shows a notification with a CANCEL button during the 5-second window */
    private fun showCancelNotification() {
        val cancelIntent = Intent(CANCEL_ACTION).setPackage(packageName)
        val cancelPi = android.app.PendingIntent.getBroadcast(
            this, 0, cancelIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    android.app.PendingIntent.FLAG_IMMUTABLE
        )

        // Register cancel receiver dynamically
        val filter = android.content.IntentFilter(CANCEL_ACTION)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(cancelReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(cancelReceiver, filter)
        }

        val notif = androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SOS about to fire!")
            .setContentText("Shake detected — SOS sends in 5 seconds. Tap CANCEL to stop.")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,
                "CANCEL SOS", cancelPi)
            .build()

        getSystemService(NotificationManager::class.java).notify(CANCEL_NOTIF_ID, notif)
    }

    /** Dismiss the cancel notification */
    private fun dismissCancelNotification() {
        getSystemService(NotificationManager::class.java).cancel(CANCEL_NOTIF_ID)
        try { unregisterReceiver(cancelReceiver) } catch (_: Exception) { }
    }

    /** BroadcastReceiver that fires when user taps CANCEL on the notification */
    private val cancelReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
            // User cancelled — abort SOS
            cancelPending = false
            cancelRunnable?.let { cancelHandler.removeCallbacks(it) }
            cancelRunnable = null
            dismissCancelNotification()
            android.widget.Toast.makeText(context,
                "SOS Cancelled", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Actually fires the SOS — called after the 5-second cancel window expires */
    private fun triggerSos() {
        if (LiveTrackingService.sosActive) return

        // Strong vibration to confirm SOS is firing
        try {
            val vib = getSystemService(android.os.Vibrator::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vib?.vibrate(android.os.VibrationEffect.createWaveform(
                    longArrayOf(0, 300, 100, 300, 100, 500), -1))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(longArrayOf(0, 300, 100, 300, 100, 500), -1)
            }
        } catch (e: Exception) { }

        android.widget.Toast.makeText(this,
            "SOS Triggered via Shake!", android.widget.Toast.LENGTH_LONG).show()

        // Wake screen so user can see the SOS is active
        try {
            val pm = getSystemService(android.os.PowerManager::class.java)
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK or
                        android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        android.os.PowerManager.ON_AFTER_RELEASE,
                "SOSRescue::ShakeTriggerWake"
            )
            wl.acquire(15_000L)
        } catch (e: Exception) { }

        // Load last saved location so SMS has coordinates ready
        LocationState.loadSaved(this)
        getSharedPreferences("sos_state", Context.MODE_PRIVATE)
            .edit().putBoolean("sos_active", true).apply()

        // The tracking service sends the SOS and shares the live link once GPS is ready.
        LiveTrackingService.startTracking(this)

        // Open app over lock screen
        try {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
        } catch (e: Exception) { }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Restart if swiped away
        val restart = android.app.PendingIntent.getService(
            this, 2,
            Intent(this, ShakeService::class.java),
            android.app.PendingIntent.FLAG_ONE_SHOT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        getSystemService(android.app.AlarmManager::class.java)
            .set(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1000L, restart)
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(shakeListener)
        if (::wakeLock.isInitialized && wakeLock.isHeld) wakeLock.release()
        // Restart self after 1 second
        try {
            val restart = android.app.PendingIntent.getService(
                this, 2,
                Intent(this, ShakeService::class.java),
                android.app.PendingIntent.FLAG_ONE_SHOT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            getSystemService(android.app.AlarmManager::class.java)
                .set(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1000L, restart)
        } catch (e: Exception) { }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "SOS Shake Detection",
                NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
        )
    }

    private fun buildNotification(): android.app.Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SOS Rescue — Shake Active")
            .setContentText("Shake phone 5× to trigger SOS")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .build()
}
