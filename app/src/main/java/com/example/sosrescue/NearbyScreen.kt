package com.example.sosrescue

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.CopyrightOverlay
import kotlin.math.*

// ─────────────────────────────────────────────────────────────────────────────
//  NearbyPlace — shared data model (used by NearbyScreen + EmergencyDatabase)
// ─────────────────────────────────────────────────────────────────────────────

data class NearbyPlace(
    val id:       Long,
    val name:     String,
    val type:     String,
    val lat:      Double,
    val lng:      Double,
    val distance: Double,   // km from user
    val phone:    String = ""
)

/** Haversine distance in km — kept here for backward-compat with other screens */
fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double =
    haversineKm(lat1, lng1, lat2, lng2)

// ─────────────────────────────────────────────────────────────────────────────
//  Location helpers
// ─────────────────────────────────────────────────────────────────────────────

/** Returns current best location from LocationState or device providers.
 *  Falls back to SharedPreferences last-known if GPS is disabled. */
fun getFreshLocation(context: Context): Pair<Double, Double>? {
    // 1. Use LocationState if GPS has already fixed
    if (LocationState.isReady) return Pair(LocationState.latitude, LocationState.longitude)

    // 2. Try to get last-known from system providers
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED) return null

    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    for (provider in listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )) {
        try {
            val loc = lm.getLastKnownLocation(provider)
            if (loc != null) {
                LocationState.latitude  = loc.latitude
                LocationState.longitude = loc.longitude
                LocationState.isReady   = true
                LocationState.save(context)
                return Pair(loc.latitude, loc.longitude)
            }
        } catch (_: SecurityException) { }
    }

    // 3. Fallback: use SharedPreferences last-saved location (offline resilience)
    LocationState.loadSaved(context)
    if (LocationState.isReady) return Pair(LocationState.latitude, LocationState.longitude)

    return null
}

// ─────────────────────────────────────────────────────────────────────────────
//  Offline fallback — open system Maps with a search query
// ─────────────────────────────────────────────────────────────────────────────

fun openMapsSearch(context: Context, type: String, lat: Double, lng: Double) {
    val query = when (type) {
        "hospital" -> "hospitals near me"
        "police"   -> "police station near me"
        "pharmacy" -> "pharmacy near me"
        else       -> "emergency services near me"
    }
    try {
        val uri = Uri.parse("geo:$lat,$lng?q=${Uri.encode(query)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
        return
    } catch (_: Exception) { }
    try {
        val uri = Uri.parse("https://www.google.com/maps/search/${Uri.encode(query)}/@$lat,$lng,14z")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
    } catch (_: Exception) { }
}

// ─────────────────────────────────────────────────────────────────────────────
//  NearbyScreen — Hybrid Offline / Online UI
//
//  Strategy (executed in loadPlaces()):
//
//  Step 1 ── Query SQLite (instant, fully offline)
//            If rows exist  → show immediately
//            Check staleness → if stale, schedule silent background refresh
//
//  Step 2 ── If SQLite is empty AND internet is available
//            → fetch from Overpass API, upsert into SQLite, show results
//
//  Step 3 ── If SQLite empty AND offline
//            → show "open Maps app" fallback button
//
//  Background refresh (after Step 1):
//            → fetch fresh data, upsert DB, update UI silently
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NearbyScreen() {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    // Ensure DB is ready (idempotent — safe to call multiple times)
    LaunchedEffect(Unit) { EmergencyDatabase.init(context) }

    var selectedType by remember { mutableStateOf("hospital") }
    var places       by remember { mutableStateOf<List<NearbyPlace>>(emptyList()) }
    var isLoading    by remember { mutableStateOf(false) }
    var statusMsg    by remember { mutableStateOf("") }
    var statusSource by remember { mutableStateOf("") }   // "db" | "online" | ""
    var errorMsg     by remember { mutableStateOf("") }
    var mapView      by remember { mutableStateOf<MapView?>(null) }
    var dbRowCount   by remember { mutableIntStateOf(0) }

    val locationPair = getFreshLocation(context)
    val lat          = locationPair?.first  ?: LocationState.latitude
    val lng          = locationPair?.second ?: LocationState.longitude
    val hasLocation  = locationPair != null || LocationState.isReady

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }

    // Refresh row count badge whenever places list changes
    LaunchedEffect(places) {
        dbRowCount = withContext(Dispatchers.IO) { EmergencyDatabase.rowCount() }
    }

    fun isOnline(): Boolean {
        val cm  = context.getSystemService(ConnectivityManager::class.java)
        val cap = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun makeCall(number: String) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) context.startActivity(
            Intent(Intent.ACTION_CALL, Uri.parse("tel:${number.replace(" ", "")}"))
                .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        else callPermLauncher.launch(Manifest.permission.CALL_PHONE)
    }

    fun openMaps(place: NearbyPlace) {
        val uri = Uri.parse("geo:${place.lat},${place.lng}?q=${place.lat},${place.lng}(${place.name})")
        try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)
            .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) { }
    }

    fun updateMapMarkers(result: List<NearbyPlace>) {
        mapView?.let { mv ->
            mv.overlays.removeAll { it is Marker }
            if (hasLocation) {
                mv.overlays.add(Marker(mv).apply {
                    position = GeoPoint(lat, lng)
                    title    = "You are here"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                })
            }
            result.take(15).forEach { p ->
                mv.overlays.add(Marker(mv).apply {
                    position = GeoPoint(p.lat, p.lng)
                    title    = p.name
                    snippet  = "%.1f km".format(p.distance)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                })
            }
            mv.controller.setCenter(GeoPoint(lat, lng))
            mv.controller.setZoom(13.0)
            mv.invalidate()
        }
    }

    // ── Core load logic ───────────────────────────────────────────────────────
    fun loadPlaces() {
        val freshLoc   = getFreshLocation(context)
        val searchLat  = freshLoc?.first  ?: lat
        val searchLng  = freshLoc?.second ?: lng

        if (!hasLocation && freshLoc == null) {
            isLoading = false
            statusMsg = ""
            return
        }

        isLoading    = true
        errorMsg     = ""
        statusMsg    = ""
        statusSource = ""
        places       = emptyList()

        scope.launch {
            // ── STEP 1: SQLite — instant offline-first response ────────────────
            val cached = withContext(Dispatchers.IO) {
                EmergencyDatabase.queryNearby(searchLat, searchLng, selectedType)
            }

            if (cached.isNotEmpty()) {
                places       = cached
                isLoading    = false
                statusMsg    = "${cached.size} found"
                statusSource = "db"
                updateMapMarkers(cached)

                // Check staleness — refresh silently if data is old
                val fresh = withContext(Dispatchers.IO) {
                    EmergencyDatabase.isFresh(searchLat, searchLng, selectedType)
                }
                if (!fresh && isOnline()) {
                    // Background refresh — don't block UI
                    scope.launch {
                        try {
                            val updated = EmergencyDatabase.fetchAndStore(
                                searchLat, searchLng, selectedType)
                            if (updated.isNotEmpty()) {
                                places       = updated
                                statusMsg    = "Refreshed • ${updated.size} found"
                                statusSource = "online"
                                updateMapMarkers(updated)
                            }
                        } catch (_: Exception) { /* stay with cached */ }
                    }
                }
                return@launch
            }

            // ── STEP 2: Online fetch → store in SQLite ─────────────────────────
            if (isOnline()) {
                statusMsg    = "Searching online…"
                statusSource = ""
                try {
                    val fetched = EmergencyDatabase.fetchAndStore(
                        searchLat, searchLng, selectedType)
                    if (fetched.isNotEmpty()) {
                        places       = fetched
                        isLoading    = false
                        statusMsg    = "${fetched.size} found"
                        statusSource = "online"
                        updateMapMarkers(fetched)
                        return@launch
                    }
                } catch (_: Exception) { /* fall through to Step 3 */ }
            }

            // ── STEP 3: Fully offline, no DB data ─────────────────────────────
            isLoading = false
            statusMsg = ""
            errorMsg  = ""
        }
    }

    // Auto-load on first entry
    LaunchedEffect(Unit) { loadPlaces() }

    // ── Type chip configuration ───────────────────────────────────────────────
    // Each entry: icon, label, color, fallback emergency dial number
    // The fallback number is used when OSM has no phone for a place,
    // so Call is ALWAYS available (e.g. police always shows 100, hospital 108).
    data class TypeMeta(
        val icon:          String,
        val label:        String,
        val color:        Color,
        val emergencyNum: String   // dialled when place.phone is empty
    )
    val typeConfig = mapOf(
        "hospital" to TypeMeta("🏥", "Hospitals", ElectricBlue, "108"),
        "police"   to TypeMeta("🚔", "Police",    AlertRed,     "100"),
        "pharmacy" to TypeMeta("💊", "Pharmacy",  SuccessGreen, "112")
    )

    Box(modifier = Modifier
        .fillMaxSize()
        .background(MidnightBg)) {

        // Single LazyColumn — the entire page scrolls together
        LazyColumn(
            modifier       = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {

            // ── Header ────────────────────────────────────────────────────────
            item {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightNavy)
                        .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 16.dp)
                ) {
                    Column {
                        Text("Nearby", fontSize = 13.sp,
                            color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                        Text("Emergency Places", fontSize = 26.sp,
                            color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (hasLocation) "Within 5 km of your location"
                                else "Waiting for GPS…",
                                fontSize = 11.sp,
                                color    = if (hasLocation) TextMuted else WarnAmber
                            )
                            if (statusMsg.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when (statusSource) {
                                        "db"     -> WarnAmber.copy(0.12f)
                                        "online" -> SuccessGreen.copy(0.12f)
                                        else     -> ElectricBlue.copy(0.10f)
                                    }
                                ) {
                                    Text(
                                        statusMsg,
                                        fontSize = 9.sp,
                                        color    = when (statusSource) {
                                            "db"     -> WarnAmber
                                            "online" -> SuccessGreen
                                            else     -> ElectricBlue
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (dbRowCount > 0) {
                                Surface(shape = RoundedCornerShape(6.dp), color = MidnightCard) {
                                    Text("DB: $dbRowCount", fontSize = 9.sp, color = TextMuted,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }

            // ── Type chips ────────────────────────────────────────────────────
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(typeConfig.entries.toList()) { (type, config) ->
                        val icon     = config.icon
                        val label    = config.label
                        val color    = config.color
                        val selected = selectedType == type
                        GlassButton(
                            onClick = {
                                if (selectedType != type) {
                                    selectedType = type
                                    if (!isLoading) loadPlaces()
                                }
                            },
                            shape  = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) color.copy(0.2f) else MidnightCard
                            ),
                            border = if (selected)
                                androidx.compose.foundation.BorderStroke(1.dp, color)
                            else
                                androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(icon, fontSize = 14.sp)
                                Text(label, fontSize = 12.sp,
                                    color      = if (selected) color else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }

            // ── Mini Map ──────────────────────────────────────────────────────
            if (hasLocation) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                configureMapTiles(ctx)
                                MapView(ctx).apply {
                                    setTileSource(TileSourceFactory.MAPNIK)
                                    overlays.add(CopyrightOverlay(ctx).apply {
                                        setAlignBottom(true)
                                        setAlignRight(true)
                                        setTextColor(android.graphics.Color.DKGRAY)
                                    })
                                    setMultiTouchControls(true)
                                    controller.setZoom(13.0)
                                    controller.setCenter(GeoPoint(lat, lng))
                                    mapView = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            // ── Search / Refresh button ───────────────────────────────────────
            item {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    GlassButton(
                        onClick  = { loadPlaces() },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape    = RoundedCornerShape(12.dp),
                        enabled  = !isLoading,
                        colors   = ButtonDefaults.buttonColors(
                            containerColor         = ElectricBlue.copy(alpha = 0.15f),
                            disabledContainerColor = MidnightCard
                        )
                    ) {
                        if (isLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(Modifier.size(16.dp),
                                    color = ElectricBlue, strokeWidth = 2.dp)
                                Text("Searching…", color = ElectricBlue, fontSize = 13.sp)
                            }
                        } else {
                            Text(
                                "Search ${typeConfig[selectedType]?.label}",
                                color      = ElectricBlue,
                                fontSize   = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // ── Empty state ───────────────────────────────────────────────────
            if (places.isEmpty() && !isLoading) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp, start = 32.dp, end = 32.dp)
                    ) {
                        Text(typeConfig[selectedType]?.icon ?: "🏥", fontSize = 40.sp)
                        Text(
                            "Tap Search to find nearby ${typeConfig[selectedType]?.label}",
                            fontSize = 13.sp, color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Results are saved to local DB — works offline after first search",
                            fontSize = 11.sp, color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // ── Results count ─────────────────────────────────────────────────
            if (places.isNotEmpty()) {
                item {
                    Text(
                        "${places.size} found nearby",
                        fontSize = 11.sp, color = TextMuted,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            // ── Place cards ───────────────────────────────────────────────────
            items(places, key = { it.id }) { place ->
                Box(Modifier.padding(horizontal = 20.dp)) {
                    NearbyPlaceCard(
                        place        = place,
                        color        = typeConfig[place.type]?.color        ?: ElectricBlue,
                        icon         = typeConfig[place.type]?.icon         ?: "📍",
                        emergencyNum = typeConfig[place.type]?.emergencyNum ?: "112",
                        onCall       = {
                            val num = place.phone.ifEmpty {
                                typeConfig[place.type]?.emergencyNum ?: "112"
                            }
                            makeCall(num)
                        },
                        onMaps   = { openMaps(place) },
                        onSelect = {
                            mapView?.controller?.animateTo(GeoPoint(place.lat, place.lng))
                            mapView?.controller?.setZoom(16.0)
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  NearbyPlaceCard
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NearbyPlaceCard(
    place:        NearbyPlace,
    color:        Color,
    icon:         String,
    emergencyNum: String,        // fallback dial number when place has no phone
    onCall:       () -> Unit,
    onMaps:       () -> Unit,
    onSelect:     () -> Unit
) {
    // The number that will actually be dialled
    val dialNumber = place.phone.ifEmpty { emergencyNum }
    // True when OSM provided a direct number for this specific place
    val hasDirectPhone = place.phone.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(color.copy(alpha = 0.1f), CircleShape)
                        .border(1.dp, color.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(icon, fontSize = 20.sp) }

                Column(Modifier.weight(1f)) {
                    Text(place.name, fontSize = 14.sp,
                        color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Distance badge
                        Surface(shape = RoundedCornerShape(6.dp), color = color.copy(0.1f)) {
                            Text("📍 %.1f km".format(place.distance), fontSize = 10.sp,
                                color = color, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        // Phone badge — shows direct number if available, emergency number otherwise
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SuccessGreen.copy(0.08f)
                        ) {
                            Text(
                                if (hasDirectPhone) "📞 $dialNumber"
                                else "📞 $dialNumber",
                                fontSize = 9.sp,
                                color    = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── Always show BOTH buttons ──────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                // Directions button — always present
                GlassButton(
                    onClick  = { onSelect(); onMaps() },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape    = RoundedCornerShape(10.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue.copy(alpha = 0.12f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Directions", fontSize = 11.sp,
                        color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                }

                // Call button — always present
                // Shows direct OSM number if available, emergency number as fallback
                GlassButton(
                    onClick  = onCall,
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape    = RoundedCornerShape(10.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor = SuccessGreen.copy(alpha = 0.12f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        if (hasDirectPhone) "Call" else "Call $dialNumber",
                        fontSize   = 11.sp,
                        color      = SuccessGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}