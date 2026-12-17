package com.example.sosrescue

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

object SmsHelper {

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED

    // ── Step 1: Send SOS immediately — no location needed ─
    fun sendSosAlert(
        context:   Context,
        contacts:  List<Contact>,
        onSuccess: (String) -> Unit = {},
        onFail:    (String) -> Unit = {}
    ) {
        if (contacts.isEmpty()) { onFail("No emergency contacts!"); return }
        if (!hasSmsPermission(context)) { onFail("SMS permission not granted."); return }

        val message = buildString {
            append("🆘 SOS EMERGENCY ALERT 🆘\n\n")
            append("I need immediate help! Please respond NOW.\n\n")
            append("📞 Please call me immediately!\n\n")
            append("-- Sent via SOS Rescue App")
        }

        val count = sendToAll(context, contacts, message)
        if (count > 0) onSuccess("✅ SOS alert sent to $count contact(s)!")
        else onFail("❌ Failed to send SOS.")
    }

    // ── Step 2: Send location once GPS is ready ────────────
    fun sendLocationUpdate(
        context:   Context,
        contacts:  List<Contact>,
        isFirst:   Boolean = false,  // true = first location after SOS
        onSuccess: (String) -> Unit = {},
        onFail:    (String) -> Unit = {}
    ) {
        if (contacts.isEmpty()) { onFail("No emergency contacts!"); return }
        if (!hasSmsPermission(context)) { onFail("SMS permission not granted."); return }
        if (!LocationState.isReady) { onFail("Location not ready."); return }

        val message = buildString {
            append("📍 MY LATEST LOCATION (not live)\n\n")
            append("${LocationState.getMapsLink()}\n\n")
            append("Coordinates: ${LocationState.getCoordsText()}\n\n")
            append("Live map link is not configured yet.\n\n")
            append("-- SOS Rescue App")
        }

        val count = sendToAll(context, contacts, message)
        if (count > 0) onSuccess(if (isFirst) "📍 Location sent!" else "📍 Location update sent!")
        else onFail("❌ Failed to send location.")
    }

    fun sendLiveTrackingLink(
        context: Context,
        contacts: List<Contact>,
        url: String,
        includeSosAlert: Boolean = true,
        onSuccess: (String) -> Unit = {},
        onFail: (String) -> Unit = {}
    ) {
        if (contacts.isEmpty()) { onFail("No emergency contacts!"); return }
        if (!hasSmsPermission(context)) { onFail("SMS permission not granted."); return }
        val message = buildString {
            if (includeSosAlert) append("🆘 SOS EMERGENCY — I need help.\n\n")
            append("📍 Open my live location map: $url")
        }
        val count = sendToAll(context, contacts, message)
        if (count > 0) onSuccess("Live location link sent to $count contact(s)!")
        else onFail("Failed to send live location link.")
    }

    // ── Legacy — kept for backward compatibility ───────────
    fun sendSosToAll(
        context:   Context,
        contacts:  List<Contact>,
        location:  String,
        isUpdate:  Boolean = false,
        onSuccess: (String) -> Unit = {},
        onFail:    (String) -> Unit = {}
    ) {
        if (isUpdate) {
            sendLocationUpdate(context, contacts, isFirst = false, onSuccess, onFail)
        } else {
            // Send SOS first then location
            sendSosAlert(context, contacts, onSuccess, onFail)
        }
    }

    // ── Internal send helper ───────────────────────────────
    private fun sendToAll(context: Context, contacts: List<Contact>, message: String): Int {
        var count = 0
        contacts.forEach { contact ->
            try {
                val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    context.getSystemService(SmsManager::class.java)
                else @Suppress("DEPRECATION") SmsManager.getDefault()
                val parts = sms.divideMessage(message)
                sms.sendMultipartTextMessage(contact.phone, null, parts, null, null)
                count++
            } catch (e: Exception) { e.printStackTrace() }
        }
        return count
    }
}
