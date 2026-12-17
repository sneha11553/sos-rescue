package com.example.sosrescue

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.*

class LiveTrackingService : Service() {

    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var wakeLock: PowerManager.WakeLock
    @Volatile private var liveSessionId: String? = null
    @Volatile private var liveSessionStarting = false
    @Volatile private var liveLinkSent = false
    @Volatile private var sosAlertSent = false
    @Volatile private var fallbackLocationSent = false



    private val ioScope   = CoroutineScope(Dispatchers.IO   + SupervisorJob())
    private val mainScope = CoroutineScope(Dispatchers.Main + SupervisorJob())


    companion object {
        const val CHANNEL_ID       = "sos_tracking_channel"
        const val NOTIF_ID         = 1001
        const val ACTION_STOP      = "ACTION_STOP_SOS"
        const val SMS_ALARM_ACTION = "com.example.sosrescue.SMS_LOCATION_ALARM"

        @Volatile var sosActive        = false
        @Volatile var isRunning        = false
        @Volatile var pendingCallPhone = ""

        fun startTracking(context: Context) {
            sosActive        = true
            isRunning        = false
            pendingCallPhone = ""
            context.getSharedPreferences("sos_state", Context.MODE_PRIVATE)
                .edit().putBoolean("sos_active", true).apply()
            cancelSmsAlarm(context) // Clear any pending alarm from an older install.
            context.startForegroundService(Intent(context, LiveTrackingService::class.java))
        }

        fun stopTracking(context: Context) {
            sosActive        = false
            isRunning        = false
            pendingCallPhone = ""
            context.getSharedPreferences("sos_state", Context.MODE_PRIVATE)
                .edit().putBoolean("sos_active", false).apply()
            cancelSmsAlarm(context)
            context.startService(
                Intent(context, LiveTrackingService::class.java).apply { action = ACTION_STOP }
            )
        }

        fun cancelSmsAlarm(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(smsAlarmPendingIntent(context))
        }

        private fun smsAlarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(SMS_ALARM_ACTION).setPackage(context.packageName)
            return PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
        // Remove a pending five-minute alarm created by older app versions.
        cancelSmsAlarm(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !sosActive) {
            LiveLocationRepository.endSession(this, liveSessionId)
            liveSessionId = null
            sosActive = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (isRunning) return START_NOT_STICKY
        isRunning = true

        // Acquire partial wake lock — keeps CPU alive when screen is off
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SOS::WakeLock")
        wakeLock.acquire(60 * 60 * 1000L)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val hasFineLocation = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (hasFineLocation) {
                    startForeground(NOTIF_ID, buildNotification("SOS Active"),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                } else {
                    startForeground(NOTIF_ID, buildNotification("SOS Active"),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                }
            } else {
                startForeground(NOTIF_ID, buildNotification("SOS Active"))
            }
        } catch (_: Exception) {
            startForeground(NOTIF_ID, buildNotification("SOS Active"))
        }

        startLocationUpdates()
        startSmsSender()
        startAutoCall()   // place the call (no status tracking)
        return START_STICKY
    }

    // ── Location updates ──────────────────────────────────
    // Bound to a background HandlerThread so updates keep firing when screen is off
    private fun startLocationUpdates() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return
        try {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L)
                .setMinUpdateIntervalMillis(5_000L)
                .setWaitForAccurateLocation(false)
                .build()

            locationCallback = object : LocationCallback() {
                override fun onLocationResult(r: LocationResult) {
                    r.lastLocation?.let {
                        LocationState.latitude  = it.latitude
                        LocationState.longitude = it.longitude
                        LocationState.isReady   = true
                        LocationState.save(this@LiveTrackingService)
                        publishLiveLocation(it.latitude, it.longitude, it.accuracy)
                    }
                }
            }

            // Use a dedicated HandlerThread — avoids Looper.getMainLooper() which
            // can be throttled when the screen is off
            val locThread = HandlerThread("SOS-Location").also { it.start() }
            // Permission already checked above, but wrap in try/catch
            // to handle SecurityException if user revokes permission mid-session
            try {
                fusedClient.requestLocationUpdates(request, locationCallback, locThread.looper)
            } catch (e: SecurityException) {
                // Location permission was revoked — stop service gracefully
                stopSelf(); return
            }

            // Seed immediately from last known location
            val lm = getSystemService(LOCATION_SERVICE) as android.location.LocationManager
            listOf(
                android.location.LocationManager.GPS_PROVIDER,
                android.location.LocationManager.NETWORK_PROVIDER
            ).forEach { p ->
                try {
                    lm.getLastKnownLocation(p)?.let {
                        if (!LocationState.isReady) {
                            LocationState.latitude  = it.latitude
                            LocationState.longitude = it.longitude
                            LocationState.isReady   = true
                            LocationState.save(this)
                        }
                    }
                } catch (_: SecurityException) {
                    // Location permission revoked — skip last known location
                } catch (_: Exception) { }
            }
        } catch (_: Exception) { }
    }

    // ── SMS sender ────────────────────────────────────────
    // Send SOS once, then send one share link when a GPS fix is available.
    // Location movement is published to Firebase; it must not generate repeated SMSes.
    @SuppressLint("MissingPermission")
    private fun startSmsSender() {
        val contacts = loadContacts(this)
        if (contacts.isEmpty()) return

        ioScope.launch {
            // Give GPS up to 10 seconds to get a fresh fix before sending a standalone SOS.
            var waited = 0
            // The live session is created asynchronously after the first GPS fix. Wait briefly
            // for it even if a cached location exists, so SOS and the live URL fit in one SMS.
            while (liveSessionId == null && waited < 20 && isActive && sosActive) {
                delay(500L); waited++
            }

            if (sosActive && liveSessionId == null) {
                SmsHelper.sendSosAlert(
                    this@LiveTrackingService, contacts,
                    onSuccess = { updateNotif("🆘 SOS sent (location pending)") }
                )
                sosAlertSent = true
                if (!LiveLocationRepository.isConfigured() && LocationState.isReady && !fallbackLocationSent) {
                    SmsHelper.sendLocationUpdate(this@LiveTrackingService, contacts, isFirst = true,
                        onSuccess = { fallbackLocationSent = true; updateNotif("📍 Latest location sent") })
                }
            }
        }
    }

    @Synchronized
    private fun publishLiveLocation(latitude: Double, longitude: Double, accuracy: Float) {
        if (!sosActive || !LiveLocationRepository.isConfigured()) {
            if (sosActive && !LiveLocationRepository.isConfigured() && !fallbackLocationSent) {
                val contacts = loadContacts(this)
                if (contacts.isNotEmpty()) {
                    fallbackLocationSent = true
                    SmsHelper.sendLocationUpdate(this, contacts, isFirst = true,
                        onSuccess = { updateNotif("📍 Latest location sent") })
                }
            }
            return
        }
        val existingId = liveSessionId
        if (existingId != null) {
            LiveLocationRepository.updateLocation(this, existingId, latitude, longitude, accuracy)
            return
        }
        if (liveSessionStarting) return
        liveSessionStarting = true
        LiveLocationRepository.startSession(this, latitude, longitude, accuracy) { result ->
            liveSessionStarting = false
            result.onSuccess { session ->
                liveSessionId = session.id
                LiveLocationRepository.updateLocation(this, session.id, latitude, longitude, accuracy)
                val contacts = loadContacts(this)
                if (!liveLinkSent && contacts.isNotEmpty()) {
                    SmsHelper.sendLiveTrackingLink(
                        this, contacts, session.url, includeSosAlert = !sosAlertSent,
                        onSuccess = { liveLinkSent = true; sosAlertSent = true; updateNotif("📍 Live tracking link sent") },
                        onFail = { updateNotif("Live link could not be sent") }
                    )
                }
            }.onFailure {
                updateNotif("Live map unavailable — check Firebase setup")
            }
        }
    }

    // ── Auto Call — dials the first contact after a 10s countdown ────
    private fun startAutoCall() {
        val contacts = loadContacts(this)
        if (contacts.isEmpty()) return

        val contact = contacts[0]

        mainScope.launch {
            // 10s delay before calling (gives user time to cancel SOS if accidental)
            for (i in 10 downTo 1) {
                if (!sosActive) return@launch
                delay(1_000L)
            }
            if (!sosActive) return@launch
            pendingCallPhone = contact.phone
        }
    }

    private fun updateNotif(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SOS ACTIVE")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true).build()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "SOS Tracking",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(false)          // stop buzzing on every notification update
            setSound(null, null)            // no sound on updates either
        }
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (sosActive)
            startForegroundService(Intent(applicationContext, LiveTrackingService::class.java))
    }

    override fun onDestroy() {
        LiveLocationRepository.endSession(this, liveSessionId)
        liveSessionId = null
        super.onDestroy()
        isRunning = false
        cancelSmsAlarm(this)
        if (::wakeLock.isInitialized && wakeLock.isHeld) wakeLock.release()
        ioScope.cancel()
        mainScope.cancel()
        if (::locationCallback.isInitialized)
            fusedClient.removeLocationUpdates(locationCallback)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
