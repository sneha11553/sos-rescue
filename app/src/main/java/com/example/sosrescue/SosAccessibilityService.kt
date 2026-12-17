package com.example.sosrescue

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.sqrt
import java.util.Locale

/**
 * This service:
 * 1. Auto-starts when Accessibility is enabled — NO app open needed
 * 2. Handles Volume+×3 for SOS
 * 3. Handles Shake×3 for SOS
 * 4. Keeps sensors alive with WakeLock
 * Works 100% without app ever being opened
 */
class SosAccessibilityService : AccessibilityService() {

    // ── Volume ────────────────────────────────────────────
    private var pressCount    = 0
    private var lastPressTime = 0L
    private val PRESS_WINDOW  = 1500L
    private val handler       = Handler(Looper.getMainLooper())
    private val resetRunnable = Runnable { pressCount = 0 }

    // ── Shake ─────────────────────────────────────────────
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var shakeCount    = 0
    private var lastShakeTime = 0L
    private var lastX = 0f; private var lastY = 0f; private var lastZ = 0f
    private var lastUpdate    = 0L
    private val SHAKE_THRESHOLD = 800   // higher = less sensitive
    private val SHAKE_REQUIRED  = 3
    private val SHAKE_RESET_MS  = 3000L

    // ── Voice SOS ─────────────────────────────────────────
    private var speechRecognizer: SpeechRecognizer? = null
    private var isVoiceListening = false
    private val voiceHandler = Handler(Looper.getMainLooper())
    private val VOICE_RESTART_DELAY = 2000L
    private val voiceTriggerWords = listOf(
        "help", "sos", "emergency", "danger", "save me",
        "help me", "call police", "bachao", "madad",
        "bachao mujhe", "koi hai", "please help"
    )

    // ── WakeLock — keeps CPU + sensors alive with screen off ──
    private var wakeLock: android.os.PowerManager.WakeLock? = null

    // ── Location — updated in background without app open ──
    private var locationManager: LocationManager? = null
    private val locationListener = LocationListener { loc ->
        // Update and save every time location changes
        LocationState.latitude  = loc.latitude
        LocationState.longitude = loc.longitude
        LocationState.isReady   = true
        LocationState.save(this)
    }

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (LiveTrackingService.sosActive) return
            val now = System.currentTimeMillis()
            if (now - lastUpdate < 80) return
            val diffTime = (now - lastUpdate).coerceAtLeast(1)
            lastUpdate = now
            val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
            val speed = sqrt(
                ((x-lastX)*(x-lastX) + (y-lastY)*(y-lastY) + (z-lastZ)*(z-lastZ)).toDouble()
            ) / diffTime * 10000
            lastX = x; lastY = y; lastZ = z
            if (speed > SHAKE_THRESHOLD) {
                val gap = now - lastShakeTime
                if (gap > 250L) {
                    if (gap > SHAKE_RESET_MS) shakeCount = 0
                    shakeCount++
                    lastShakeTime = now
                    if (shakeCount >= SHAKE_REQUIRED) {
                        shakeCount = 0
                        handler.post { triggerSos("Shake") }
                    }
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onServiceConnected() {
        // Configure service
        serviceInfo = AccessibilityServiceInfo().apply {
            flags        = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            eventTypes   = AccessibilityEvent.TYPES_ALL_MASK
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        }

        // Acquire PARTIAL_WAKE_LOCK — keeps CPU + sensors running with screen off
        try {
            val pm = getSystemService(android.os.PowerManager::class.java)
            wakeLock = pm.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK,
                "SOSRescue::AccessibilityWakeLock"
            ).apply { acquire(12 * 60 * 60 * 1000L) } // 12 hours
        } catch (e: Exception) { }

        // Register shake sensor
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let {
            sensorManager.registerListener(
                shakeListener, it,
                SensorManager.SENSOR_DELAY_NORMAL  // works with screen off
            )
        }

        // Start background GPS — works without app open
        startLocationUpdates()

        // Show silent persistent notification — prevents Android from killing service
        showPersistentNotification()

        // Start background voice keyword listener
        voiceHandler.postDelayed({ startVoiceListening() }, 3000L)

        // Also start WatchdogService and ShakeService as backup
        try { WatchdogService.start(this) } catch (e: Exception) { }
        try { ShakeService.start(this) } catch (e: Exception) { }
    }

    // ── Voice SOS listener ───────────────────────────────
    private fun startVoiceListening() {
        if (LiveTrackingService.sosActive) {
            voiceHandler.postDelayed({ startVoiceListening() }, 10_000L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) return

        destroySpeechRecognizer()

        try {
            // On API 31+ use on-device recognizer — it does NOT need a system UI dialog
            // and works reliably when the screen is locked. Fall back to the default
            // (cloud) recognizer on older devices which also works in many cases.
            speechRecognizer = if (
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                SpeechRecognizer.createSpeechRecognizer(this)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: android.os.Bundle?) { isVoiceListening = true }
                override fun onBeginningOfSpeech() {}
                override fun onEndOfSpeech() { isVoiceListening = false }
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onPartialResults(b: android.os.Bundle?) {}
                override fun onEvent(t: Int, b: android.os.Bundle?) {}

                override fun onResults(results: android.os.Bundle?) {
                    isVoiceListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull()?.lowercase(Locale.getDefault()) ?: ""
                    val triggered = voiceTriggerWords.any { heard.contains(it) }
                    if (triggered && !LiveTrackingService.sosActive) {
                        handler.post { triggerSos("Voice") }
                    } else {
                        voiceHandler.postDelayed({ startVoiceListening() }, VOICE_RESTART_DELAY)
                    }
                }

                override fun onError(error: Int) {
                    isVoiceListening = false
                    val delay = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 4000L
                        SpeechRecognizer.ERROR_AUDIO           -> 3000L
                        SpeechRecognizer.ERROR_NETWORK         -> 5000L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> 0L // don't retry if no permission
                        else -> VOICE_RESTART_DELAY
                    }
                    if (error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        voiceHandler.postDelayed({ startVoiceListening() }, delay)
                    }
                }
            })

            // Suppress recognition-start beep (mute STREAM_SYSTEM briefly)
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                am.adjustStreamVolume(android.media.AudioManager.STREAM_SYSTEM,
                    android.media.AudioManager.ADJUST_MUTE, 0)
                voiceHandler.postDelayed({
                    try {
                        am.adjustStreamVolume(android.media.AudioManager.STREAM_SYSTEM,
                            android.media.AudioManager.ADJUST_UNMUTE, 0)
                    } catch (_: Exception) {}
                }, 500L)
            } catch (_: Exception) {}

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                // Dictation mode keeps mic open longer without needing an activity
                putExtra("android.speech.extra.DICTATION_MODE", true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
                // Prefer on-device even when using the default recognizer
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            voiceHandler.postDelayed({ startVoiceListening() }, VOICE_RESTART_DELAY)
        }
    }

    private fun destroySpeechRecognizer() {
        try { speechRecognizer?.cancel() } catch (_: Exception) {}
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = null
        isVoiceListening = false
    }

    // ── Volume Button ×3 ──────────────────────────────────
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP) return false
        if (event.action  != KeyEvent.ACTION_DOWN)       return false
        if (event.repeatCount != 0)                      return false
        if (LiveTrackingService.sosActive)               return false

        val now = System.currentTimeMillis()
        if (now - lastPressTime > PRESS_WINDOW) pressCount = 0
        pressCount++
        lastPressTime = now

        handler.removeCallbacks(resetRunnable)
        handler.postDelayed(resetRunnable, PRESS_WINDOW)

        return when (pressCount) {
            1    -> { showToast("Vol+ 1/3"); true }
            2    -> { showToast("Vol+ 2/3"); true }
            3    -> {
                pressCount = 0
                handler.removeCallbacks(resetRunnable)
                triggerSos("Volume Button")
                true
            }
            else -> { pressCount = 0; false }
        }
    }

    // ── Trigger SOS ───────────────────────────────────────
    private fun triggerSos(trigger: String) {
        if (LiveTrackingService.sosActive) return

        // Vibrate — physical confirmation even with screen off
        try {
            val vib = getSystemService(android.os.Vibrator::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vib?.vibrate(android.os.VibrationEffect.createWaveform(
                    longArrayOf(0, 400, 200, 400, 200, 600), -1))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(longArrayOf(0, 400, 200, 400, 200, 600), -1)
            }
        } catch (e: Exception) { }

        showToast("🚨 SOS via $trigger!")

        // Wake screen
        try {
            val pm = getSystemService(android.os.PowerManager::class.java)
            @Suppress("DEPRECATION")
            pm.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK or
                        android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        android.os.PowerManager.ON_AFTER_RELEASE,
                "SOSRescue::TriggerWake"
            ).acquire(15_000L)
        } catch (e: Exception) { }

        // Load location + persist state
        LocationState.loadSaved(this)
        getSharedPreferences("sos_state", Context.MODE_PRIVATE)
            .edit().putBoolean("sos_active", true).apply()

        // Start service — service will send location once GPS ready
        LiveTrackingService.startTracking(this)

        // Open app over lock screen
        try {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
        } catch (e: Exception) { }
    }

    private fun startLocationUpdates() {
        try {
            val hasPerm = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasPerm) return

            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

            // Try GPS provider
            if (locationManager!!.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager!!.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    60_000L,   // every 60 seconds
                    10f,       // or 10 meters moved
                    locationListener,
                    Looper.getMainLooper()
                )
                // Get last known immediately
                locationManager!!.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                    LocationState.latitude  = it.latitude
                    LocationState.longitude = it.longitude
                    LocationState.isReady   = true
                    LocationState.save(this)
                }
            }

            // Also try Network provider as fallback (works indoors)
            if (locationManager!!.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager!!.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    60_000L,
                    10f,
                    locationListener,
                    Looper.getMainLooper()
                )
                locationManager!!.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)?.let {
                    if (!LocationState.isReady) {
                        LocationState.latitude  = it.latitude
                        LocationState.longitude = it.longitude
                        LocationState.isReady   = true
                        LocationState.save(this)
                    }
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun showPersistentNotification() {
        try {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm.createNotificationChannel(
                android.app.NotificationChannel(
                    "sos_accessibility", "SOS Rescue Active",
                    android.app.NotificationManager.IMPORTANCE_MIN
                ).apply { setShowBadge(false); setSound(null,null); enableVibration(false) }
            )
            val pi = android.app.PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                android.app.PendingIntent.FLAG_IMMUTABLE
            )
            nm.notify(8888,
                androidx.core.app.NotificationCompat.Builder(this, "sos_accessibility")
                    .setContentTitle("🛡️ SOS Rescue — Always Ready")
                    .setContentText("Vol+×3 or Shake 3× → Emergency SOS")
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MIN)
                    .setOngoing(true).setSilent(true)
                    .setContentIntent(pi).build()
            )
        } catch (e: Exception) { }
    }

    private fun showToast(msg: String) {
        try { android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show() }
        catch (e: Exception) { }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        try { sensorManager.unregisterListener(shakeListener) } catch (e: Exception) { }
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (e: Exception) { }
        try { locationManager?.removeUpdates(locationListener) } catch (e: Exception) { }
        voiceHandler.removeCallbacksAndMessages(null)
        destroySpeechRecognizer()
    }
}
