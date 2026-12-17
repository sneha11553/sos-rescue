package com.example.sosrescue

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Returns a Flow of location updates that works 100% offline.
     *
     * Priority order:
     *  1. Raw GPS_PROVIDER  — talks directly to the GPS chip, needs zero network.
     *  2. Fused client      — adds accuracy when Play Services / network is available.
     *
     * The raw GPS listener is always registered so even if FusedLocationClient
     * fails or returns nothing (device was never online), location still arrives.
     */
    fun getLocationUpdates(context: Context): Flow<Location> = callbackFlow {

        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // ── 1. Seed immediately from last-known GPS fix (zero latency, fully offline) ──
        if (hasLocationPermission(context)) {
            for (provider in listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )) {
                try {
                    locationManager.getLastKnownLocation(provider)
                        ?.let { trySend(it) }
                } catch (_: SecurityException) { }
                catch (_: Exception) { }
            }
        }

        // ── 2. Raw GPS listener — PRIMARY offline source ──────────────────────
        //    Works with no WiFi, no mobile data, no Play Services network calls.
        //    GPS_PROVIDER speaks directly to the GNSS chip via the OS.
        val gpsListener = LocationListener { location -> trySend(location) }

        if (hasLocationPermission(context)) {
            try {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    3000L,  // min time ms
                    2f,     // min distance metres
                    gpsListener,
                    android.os.Looper.getMainLooper()
                )
            } catch (_: SecurityException) { }
            catch (_: Exception) { /* GPS provider unavailable on this device */ }

            // Also register PASSIVE_PROVIDER — delivers any fix from any app at zero cost
            try {
                locationManager.requestLocationUpdates(
                    LocationManager.PASSIVE_PROVIDER,
                    3000L, 2f, gpsListener,
                    android.os.Looper.getMainLooper()
                )
            } catch (_: Exception) { }
        }

        // ── 3. Fused client — supplemental, improves speed when online ────────
        //    If Play Services has no cached location and network was never used,
        //    lastLocation returns null — that's fine, raw GPS covers it.
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }

        if (hasLocationPermission(context)) {
            // Seed from fused last-known (may be null if never online — handled above)
            try {
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    loc?.let { trySend(it) }
                }
            } catch (_: SecurityException) { }

            val request = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                5000L
            )
                .setMinUpdateDistanceMeters(2f)
                .setWaitForAccurateLocation(false)  // don't block; accept first fix immediately
                .build()

            try {
                fusedClient.requestLocationUpdates(
                    request, fusedCallback, android.os.Looper.getMainLooper()
                )
            } catch (_: SecurityException) { }
        }

        awaitClose {
            try { locationManager.removeUpdates(gpsListener) } catch (_: Exception) { }
            try { fusedClient.removeLocationUpdates(fusedCallback) } catch (_: Exception) { }
        }
    }

    fun formatLocation(lat: Double, lng: Double): String {
        return "%.5f°,  %.5f°".format(lat, lng)
    }

    fun getGoogleMapsUrl(lat: Double, lng: Double): String {
        return "https://maps.google.com/?q=$lat,$lng"
    }
}