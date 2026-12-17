package com.example.sosrescue

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

/**
 * Required by TelecomManager to make calls from background.
 * Registers a PhoneAccount so Android allows placeCall().
 */
class SosConnectionService : ConnectionService() {
    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val conn = object : Connection() {
            init {
                setDialing()
                setAddress(request?.address, TelecomManager.PRESENTATION_ALLOWED)
                connectionProperties = PROPERTY_SELF_MANAGED
                audioModeIsVoip = false
            }
        }
        return conn
    }
}

object SosPhoneAccount {
    private const val ACCOUNT_ID = "sos_rescue_account"

    fun getHandle(context: Context): PhoneAccountHandle {
        return PhoneAccountHandle(
            ComponentName(context, SosConnectionService::class.java),
            ACCOUNT_ID
        )
    }

    fun register(context: Context) {
        try {
            val telecom = context.getSystemService(TelecomManager::class.java)
            val handle  = getHandle(context)
            val account = PhoneAccount.builder(handle, "SOS Rescue")
                .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
                .build()
            telecom.registerPhoneAccount(account)
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun makeCall(context: Context, phone: String) {
        try {
            val telecom = context.getSystemService(TelecomManager::class.java)

            // Check permission
            if (context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) return

            val uri = Uri.parse("tel:$phone")
            val extras = Bundle().apply {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, getHandle(context))
            }
            telecom.placeCall(uri, extras)
        } catch (e: Exception) {
            // Fallback to simple intent
            try {
                val i = android.content.Intent(
                    android.content.Intent.ACTION_CALL,
                    Uri.parse("tel:$phone")
                ).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(i)
            } catch (ex: Exception) { ex.printStackTrace() }
        }
    }
}