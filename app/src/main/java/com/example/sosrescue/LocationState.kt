package com.example.sosrescue

import android.content.Context

// Global location state shared across screens
object LocationState {
    var latitude:  Double = 0.0
    var longitude: Double = 0.0
    var accuracy:  Float  = 0f
    var speed:     Float  = 0f
    var isReady:   Boolean = false

    private const val PREFS = "location_prefs"

    // Save location to SharedPreferences so it survives app kill.
    // Uses Long bits to preserve full Double precision (Float only gives ~11 m accuracy).
    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("lat_bits",  java.lang.Double.doubleToRawLongBits(latitude))
            .putLong("lng_bits",  java.lang.Double.doubleToRawLongBits(longitude))
            .putBoolean("ready", isReady)
            .putLong("time", System.currentTimeMillis())
            .apply()
    }

    // Load last known location from SharedPreferences — fully offline, zero latency.
    fun loadSaved(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains("lat_bits")) {
            // New precision format
            latitude  = java.lang.Double.longBitsToDouble(prefs.getLong("lat_bits", 0L))
            longitude = java.lang.Double.longBitsToDouble(prefs.getLong("lng_bits", 0L))
            isReady   = prefs.getBoolean("ready", false)
        } else if (prefs.contains("lat")) {
            // Legacy float format — migrate on first load
            latitude  = prefs.getFloat("lat", 0f).toDouble()
            longitude = prefs.getFloat("lng", 0f).toDouble()
            isReady   = prefs.getBoolean("ready", false)
            if (isReady) save(context)   // re-save in new format
        }
    }

    fun getMapsLink(): String = "https://maps.google.com/?q=$latitude,$longitude"

    fun getCoordsText(): String = "(%.5f°N, %.5f°E)".format(latitude, longitude)

    fun getLocationText(): String {
        return if (isReady) "${getMapsLink()}\n${getCoordsText()}"
        else "Location not available — please enable GPS"
    }
}