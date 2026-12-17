package com.example.sosrescue

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.location.LocationListener
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.ScaleBarOverlay

// ─────────────────────────────────────────────────────────────────────────────
//  MapScreen — 100% offline location support
//
//  Location strategy (no WiFi / no mobile data required at all):
//
//    1. SharedPreferences   — instant seed from previous session (zero latency)
//    2. GPS_PROVIDER (last) — OS stores last GNSS fix across reboots; no network
//    3. GPS_PROVIDER (live) — direct GNSS chip listener; works with no network
//    4. PASSIVE_PROVIDER    — piggybacks fixes from any other app at zero cost
//    5. Fused (bonus)       — faster warm-up when Play Services has a cached fix
//
//  Map tiles are cached as they are viewed. The public OSM tile server does not
//  permit prefetching areas for offline use.
// ─────────────────────────────────────────────────────────────────────────────

/** Draws a clean circular location pin — no drawable asset needed */
private fun makeLocationMarkerBitmap(accentArgb: Int, sizePx: Int = 80): Bitmap {
    val bmp    = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val r  = sizePx * 0.34f

    // Soft glow ring
    canvas.drawCircle(cx, cy, r + sizePx * 0.14f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb; alpha = 55; style = Paint.Style.FILL })
    // White border
    canvas.drawCircle(cx, cy, r + 5f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.FILL })
    // Accent fill
    canvas.drawCircle(cx, cy, r,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb; style = Paint.Style.FILL })
    // White centre dot
    canvas.drawCircle(cx, cy, r * 0.33f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.FILL })
    return bmp
}

@Composable
fun MapScreen() {
    val context = LocalContext.current

    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPerm = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    // ── Step 1: Instant seed from SharedPreferences (previous session) ────────
    //    Completely offline, zero latency — the map centers immediately.
    val seedLat: Double
    val seedLng: Double
    if (LocationState.isReady) {
        seedLat = LocationState.latitude
        seedLng = LocationState.longitude
    } else {
        LocationState.loadSaved(context)
        seedLat = if (LocationState.isReady) LocationState.latitude  else 19.0760
        seedLng = if (LocationState.isReady) LocationState.longitude else 72.8777
    }

    var currentLat    by remember { mutableDoubleStateOf(seedLat) }
    var currentLng    by remember { mutableDoubleStateOf(seedLng) }
    var accuracy      by remember { mutableFloatStateOf(0f) }
    var speed         by remember { mutableFloatStateOf(0f) }
    var isTracking    by remember { mutableStateOf(false) }
    var isLastKnown   by remember { mutableStateOf(LocationState.isReady) }
    var mapView       by remember { mutableStateOf<MapView?>(null) }
    var userMarker    by remember { mutableStateOf<Marker?>(null) }

    val markerArgb = ElectricBlue.toArgb()

    // Keep the native map surface in sync with Compose screen visibility.
    DisposableEffect(mapView) {
        mapView?.onResume()
        onDispose { mapView?.onPause() }
    }

    fun updateMapPosition(lat: Double, lng: Double) {
        val pt = GeoPoint(lat, lng)
        userMarker?.position = pt
        mapView?.controller?.animateTo(pt)
        mapView?.invalidate()
    }

    // ── Step 2: Read last-known GPS fix from OS — fully offline ──────────────
    //    Android's LocationManager stores the last GNSS hardware fix persistently.
    //    GPS_PROVIDER's last-known is available with NO network whatsoever.
    //    PASSIVE_PROVIDER delivers any fix from any app at zero battery cost.
    LaunchedEffect(hasLocationPerm) {
        if (!hasLocationPerm) return@LaunchedEffect
        val lm = context.getSystemService(LocationManager::class.java)
        for (provider in listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            try {
                val loc = lm.getLastKnownLocation(provider) ?: continue
                if (!isTracking) {
                    currentLat  = loc.latitude
                    currentLng  = loc.longitude
                    accuracy    = loc.accuracy
                    isLastKnown = true
                    LocationState.latitude  = loc.latitude
                    LocationState.longitude = loc.longitude
                    LocationState.isReady   = true
                    LocationState.save(context)
                    updateMapPosition(loc.latitude, loc.longitude)
                }
                break
            } catch (_: SecurityException) { }
        }
    }

    // ── Step 3: Live raw GPS listener — PRIMARY offline source ────────────────
    //    LocationManager.GPS_PROVIDER talks directly to the GNSS chip via the OS.
    //    It requires ONLY the ACCESS_FINE_LOCATION permission — no WiFi, no mobile
    //    data, no Google Play Services network call needed.
    //    PASSIVE_PROVIDER also registered to capture fixes from other apps for free.
    DisposableEffect(hasLocationPerm) {
        if (!hasLocationPerm) return@DisposableEffect onDispose {}

        val lm = context.getSystemService(LocationManager::class.java)

        val gpsListener = LocationListener { loc ->
            currentLat  = loc.latitude
            currentLng  = loc.longitude
            accuracy    = loc.accuracy
            speed       = loc.speed * 3.6f
            isTracking  = true
            isLastKnown = false
            LocationState.latitude  = loc.latitude
            LocationState.longitude = loc.longitude
            LocationState.isReady   = true
            LocationState.save(context)
            updateMapPosition(loc.latitude, loc.longitude)
        }

        // GPS_PROVIDER — direct GNSS chip, works 100% offline
        try {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                2000L,   // min 2 s
                2f,      // or 2 m
                gpsListener,
                android.os.Looper.getMainLooper()
            )
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        // PASSIVE_PROVIDER — zero extra battery; delivers fixes from other apps
        try {
            lm.requestLocationUpdates(
                LocationManager.PASSIVE_PROVIDER,
                2000L, 2f, gpsListener,
                android.os.Looper.getMainLooper()
            )
        } catch (_: Exception) { }

        onDispose {
            try { lm.removeUpdates(gpsListener) } catch (_: Exception) { }
        }
    }

    // ── Step 4: Fused client — bonus speed when Play Services has a cached fix ─
    //    If the device was never online, lastLocation returns null and the callback
    //    never fires — that's fine, the raw GPS listener above handles everything.
    DisposableEffect(hasLocationPerm) {
        if (!hasLocationPerm) return@DisposableEffect onDispose {}

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && !isTracking) {
                    currentLat  = loc.latitude
                    currentLng  = loc.longitude
                    accuracy    = loc.accuracy
                    speed       = loc.speed * 3.6f
                    isLastKnown = true
                    LocationState.latitude  = loc.latitude
                    LocationState.longitude = loc.longitude
                    LocationState.isReady   = true
                    LocationState.save(context)
                    updateMapPosition(loc.latitude, loc.longitude)
                }
            }
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        // HIGH_ACCURACY so Fused also activates the GPS chip when available
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 3000L
        )
            .setMinUpdateDistanceMeters(2f)
            .setWaitForAccurateLocation(false)  // deliver first fix immediately
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    // Only update from Fused if it has better accuracy than raw GPS
                    if (!isTracking || loc.accuracy < accuracy) {
                        currentLat  = loc.latitude
                        currentLng  = loc.longitude
                        accuracy    = loc.accuracy
                        speed       = loc.speed * 3.6f
                        isTracking  = true
                        isLastKnown = false
                        LocationState.latitude  = loc.latitude
                        LocationState.longitude = loc.longitude
                        LocationState.isReady   = true
                        LocationState.save(context)
                        updateMapPosition(loc.latitude, loc.longitude)
                    }
                }
            }
        }

        try {
            fusedClient.requestLocationUpdates(
                request, callback, android.os.Looper.getMainLooper()
            )
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        onDispose {
            try { fusedClient.removeLocationUpdates(callback) } catch (_: Exception) { }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPerm) permLauncher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // ── Map view — fills full screen, sits behind UI overlays ─────────────
        AndroidView(
            factory = { ctx ->
                configureMapTiles(ctx)
                MapView(ctx).also { mv ->
                    mv.setTileSource(TileSourceFactory.MAPNIK)
                    mv.setMultiTouchControls(true)
                    mv.setBuiltInZoomControls(false)
                    mv.overlays.add(ScaleBarOverlay(mv).apply {
                        setAlignBottom(true)
                        setAlignRight(true)
                        setTextSize(12f)
                        setLineWidth(3f)
                    })
                    mv.controller.setZoom(17.0)
                    mv.controller.setCenter(GeoPoint(seedLat, seedLng))

                    // Custom clean circular marker — no drawable asset required
                    val bmp      = makeLocationMarkerBitmap(markerArgb, sizePx = 80)
                    val drawable = BitmapDrawable(ctx.resources, bmp)

                    val m = Marker(mv).apply {
                        position = GeoPoint(seedLat, seedLng)
                        icon     = drawable
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        title    = "My Location"
                        setOnMarkerClickListener { _, _ -> true }
                    }
                    mv.overlays.add(m)
                    userMarker = m
                    mapView    = mv
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // ── UI Overlay ────────────────────────────────────────────────────────
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            // Location header: a solid elevated panel keeps the title legible over map tiles.
            Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightNavy.copy(alpha = 0.98f),
                    contentColor = TextPrimary,
                    border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.85f)),
                    tonalElevation = 7.dp,
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Live Tracking",
                                fontSize = 12.sp,
                                color = ElectricBlue,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            )
                            Text(
                                "My Location",
                                fontSize = 24.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            )
                        }

                        val badgeColor = when {
                            isTracking  -> SuccessGreen
                            isLastKnown -> WarnAmber
                            else        -> TextMuted
                        }
                        val badgeLabel = when {
                            isTracking  -> "LIVE"
                            isLastKnown -> "LAST KNOWN"
                            else        -> "SEARCHING"
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = badgeColor.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(6.dp).background(badgeColor, CircleShape))
                                Text(
                                    badgeLabel,
                                    fontSize = 10.sp,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }
            }

            // Bottom panel
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(
                        listOf(Color.Transparent, MidnightBg.copy(alpha = 0.97f))))
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                    // Stat cards
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MapStatCard("Latitude",  "%.5f°".format(currentLat), ElectricBlue, Modifier.weight(1f))
                        MapStatCard("Longitude", "%.5f°".format(currentLng), ElectricBlue, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MapStatCard("Accuracy",
                            if (accuracy > 0f) "±${accuracy.toInt()} m" else "—",
                            WarnAmber, Modifier.weight(1f))
                        MapStatCard("Speed",
                            if (isTracking) "%.1f km/h".format(speed) else "—",
                            SuccessGreen, Modifier.weight(1f))
                    }

                    // Re-center map
                    Column {
                        GlassButton(
                            onClick = {
                                mapView?.controller?.animateTo(GeoPoint(currentLat, currentLng))
                                mapView?.controller?.setZoom(18.0)
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape    = RoundedCornerShape(14.dp),
                            colors   = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue.copy(alpha = 0.15f))
                        ) {
                            Text("◎  Re-center", fontSize = 12.sp,
                                color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "© OpenStreetMap contributors",
                            modifier = Modifier.align(Alignment.End),
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Compact map controls stay visible without covering the location details.
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp, bottom = 210.dp),
            shape = RoundedCornerShape(18.dp),
            color = MidnightBg.copy(alpha = 0.92f),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MapControlButton("+", "Zoom in") {
                    mapView?.controller?.zoomIn()
                }
                HorizontalDivider(
                    modifier = Modifier.width(30.dp),
                    color = BorderColor.copy(alpha = 0.65f)
                )
                MapControlButton("−", "Zoom out") {
                    mapView?.controller?.zoomOut()
                }
                HorizontalDivider(
                    modifier = Modifier.width(30.dp),
                    color = BorderColor.copy(alpha = 0.65f)
                )
                MapControlButton("◎", "Center on my location") {
                    mapView?.controller?.animateTo(GeoPoint(currentLat, currentLng))
                    mapView?.controller?.setZoom(17.0)
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(label: String, description: String, onClick: () -> Unit) {
    GlassIconButton(
        onClick = onClick,
        modifier = Modifier.size(46.dp).semantics { contentDescription = description }
    ) {
        Text(
            text = label,
            color = ElectricBlue,
            fontSize = if (label == "◎") 22.sp else 24.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MapStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(12.dp)
            )
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column {
            Text(label, fontSize = 9.sp, color = TextMuted,
                fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(2.dp))
            Text(value, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
        }
    }
}