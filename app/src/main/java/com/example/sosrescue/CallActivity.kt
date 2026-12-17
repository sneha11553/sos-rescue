package com.example.sosrescue

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
/**
 * FILE: CallActivity.kt
 * PURPOSE: Places the emergency phone call to the saved contact.
 *
 * This is a thin invisible Activity (no UI shown to user).
 * It exists because Android requires an Activity context to place calls —
 * a Service alone cannot reliably dial a phone number on all devices.
 *
 * HOW IT WORKS:
 *   1. LiveTrackingService sets pendingCallPhone = contact's number
 *   2. HomeScreen sees this and starts CallActivity with the phone number
 *   3. CallActivity dials the number using TelecomManager (most reliable)
 *   4. Falls back to ACTION_CALL intent if TelecomManager fails
 *   5. Finishes itself after 3 seconds (it has no visible UI)
 *
 * LOCK SCREEN: The window flags ensure the call can be placed
 * even when the screen is locked.
 */
class CallActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // These flags allow this Activity to show over the lock screen
        // and turn on the screen if needed so the call goes through
        @Suppress("DEPRECATION")
        window.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            // Modern API equivalent of the above flags (Android 8.1+)
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        // Get the phone number passed in by LiveTrackingService via HomeScreen
        val phone = intent?.getStringExtra("phone")
        if (phone.isNullOrEmpty()) { finish(); return }

        // Check CALL_PHONE permission before attempting to dial
        if (checkSelfPermission(Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED) { finish(); return }

        val uri = Uri.parse("tel:$phone")

        // OnePlus/Android 14: Use TelecomManager.placeCall() — most reliable
        // ── Primary: TelecomManager.placeCall() ───────────────
        // Most reliable method — works on all modern Android versions
        var called = false
        try {
            val telecom = getSystemService(TelecomManager::class.java)
            telecom?.placeCall(uri, Bundle())
            called = true
        } catch (_: Exception) { }

        // Fallback: ACTION_CALL without any flags from Activity context
        // ── Fallback: ACTION_CALL intent ───────────────────────
        // Used if TelecomManager fails (e.g. some older devices)
        if (!called) {
            try {
                startActivity(Intent(Intent.ACTION_CALL, uri))
                called = true
            } catch (_: Exception) { }
        }
        // Finish this invisible Activity after 3 seconds
        // The phone call continues in the background normally
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 3000L)
    }
}