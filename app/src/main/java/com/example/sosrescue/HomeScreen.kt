package com.example.sosrescue

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseInOut
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Colors defined in Theme.kt

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    var sosActive         by remember { mutableStateOf(false) }
    var holdCountdown     by remember { mutableIntStateOf(0) }
    var alertSent         by remember { mutableStateOf(false) }
    var statusMsg         by remember { mutableStateOf("") }
    var gpsReady          by remember { mutableStateOf(false) }
    var locationDisplay   by remember { mutableStateOf("Acquiring GPS…") }
    var shakeCount        by remember { mutableIntStateOf(0) }
    var shakeSosArmed     by remember { mutableStateOf(false) }
    var voiceListening    by remember { mutableStateOf(false) }
    var voiceStatus       by remember { mutableStateOf("") }
    var voiceError        by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    val contacts = remember { loadContacts(context) }

    // ── Permission state ──────────────────────────────────
    var hasGpsPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val gpsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasGpsPerm = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    // ── OFFLINE-FIRST location strategy ──────────────────
    //
    //  Step 1 (instant):  Load coords saved to SharedPreferences last session.
    //                     Zero latency, works even if GPS was never acquired this boot.
    //
    //  Step 2 (fast):     Read last-known fix from the OS LocationManager.
    //                     GPS_PROVIDER stores the last hardware fix even across reboots.
    //                     Works 100% offline — no network, no Play Services needed.
    //
    //  Step 3 (live):     Register a raw GPS_PROVIDER listener.
    //                     Speaks directly to the GNSS chip; no WiFi or mobile data required.
    //
    //  Step 4 (bonus):    Also try Fused lastLocation — faster when Play Services has
    //                     a cached fix, but gracefully ignored if null (device never online).

    // Step 1 — SharedPreferences seed
    LaunchedEffect(Unit) {
        LocationState.loadSaved(context)
        if (LocationState.isReady) {
            gpsReady        = true
            locationDisplay = "%.5f°,  %.5f°".format(
                LocationState.latitude, LocationState.longitude
            )
        }
    }

    // Step 2 + 3 — Raw GPS (fully offline)
    DisposableEffect(hasGpsPerm) {
        if (!hasGpsPerm) return@DisposableEffect onDispose {}

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // Step 2: last-known from GPS chip (available even with no network)
        try {
            for (provider in listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )) {
                val loc = lm.getLastKnownLocation(provider) ?: continue
                if (!gpsReady) {
                    LocationState.latitude  = loc.latitude
                    LocationState.longitude = loc.longitude
                    LocationState.isReady   = true
                    LocationState.save(context)
                    gpsReady        = true
                    locationDisplay = "%.5f°,  %.5f°".format(loc.latitude, loc.longitude)
                }
                break
            }
        } catch (_: SecurityException) { }

        // Step 3: live raw GPS listener — primary offline source
        val gpsListener = LocationListener { loc ->
            LocationState.latitude  = loc.latitude
            LocationState.longitude = loc.longitude
            LocationState.isReady   = true
            LocationState.save(context)
            gpsReady        = true
            locationDisplay = "%.5f°,  %.5f°".format(loc.latitude, loc.longitude)
        }

        try {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                3000L,   // every 3 s
                2f,      // or 2 m moved
                gpsListener,
                Looper.getMainLooper()
            )
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        // Also listen on PASSIVE so any GPS fix from any other app is used instantly
        try {
            lm.requestLocationUpdates(
                LocationManager.PASSIVE_PROVIDER,
                3000L, 2f, gpsListener, Looper.getMainLooper()
            )
        } catch (_: Exception) { }

        onDispose {
            try { lm.removeUpdates(gpsListener) } catch (_: Exception) { }
        }
    }

    // Step 4 — Fused client (supplemental; may return null when never online)
    DisposableEffect(hasGpsPerm) {
        if (!hasGpsPerm) return@DisposableEffect onDispose {}

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // Seed from fused last-known (fast if Play Services has a cache; null otherwise)
        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && !gpsReady) {
                    LocationState.latitude  = loc.latitude
                    LocationState.longitude = loc.longitude
                    LocationState.isReady   = true
                    LocationState.save(context)
                    gpsReady        = true
                    locationDisplay = "%.5f°,  %.5f°".format(loc.latitude, loc.longitude)
                }
            }
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        // BALANCED_POWER uses whatever hardware is available; setWaitForAccurateLocation(false)
        // means the first fix is delivered immediately rather than waiting for GPS cold-start.
        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY, 5000L
        )
            .setMinUpdateDistanceMeters(2f)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    LocationState.latitude  = loc.latitude
                    LocationState.longitude = loc.longitude
                    LocationState.isReady   = true
                    LocationState.save(context)
                    gpsReady        = true
                    locationDisplay = "%.5f°,  %.5f°".format(loc.latitude, loc.longitude)
                }
            }
        }

        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) { }
        catch (_: Exception) { }

        onDispose {
            try { fusedClient.removeLocationUpdates(callback) } catch (_: Exception) { }
        }
    }

    // Request permissions on first launch
    LaunchedEffect(Unit) {
        val permsToRequest = mutableListOf<String>()
        if (!hasGpsPerm) {
            permsToRequest += Manifest.permission.ACCESS_FINE_LOCATION
            permsToRequest += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) {
            permsToRequest += Manifest.permission.READ_PHONE_STATE
        }
        if (permsToRequest.isNotEmpty()) {
            gpsPermLauncher.launch(permsToRequest.toTypedArray())
        }
    }

    // ── Call ──────────────────────────────────────────────
    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }

    fun makeCall(number: String) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) { callPermLauncher.launch(Manifest.permission.CALL_PHONE); return }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                } catch (_: Exception) { }
            }
        }
    }

    // ── SMS ───────────────────────────────────────────────
    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) SmsHelper.sendSosAlert(context, contacts,
            onSuccess = { statusMsg = it }, onFail = { statusMsg = it })
    }

    fun triggerSms() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) SmsHelper.sendSosAlert(context, contacts,
            onSuccess = { statusMsg = it }, onFail = { statusMsg = it })
        else smsPermLauncher.launch(Manifest.permission.SEND_SMS)
    }

    // ── Mic Permission ────────────────────────────────────
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) statusMsg = "Microphone permission needed for Voice SOS"
    }

    // ── Voice SOS ─────────────────────────────────────────
    val voiceHelper = remember {
        VoiceSosHelper(
            context     = context,
            onTrigger   = {
                voiceListening = false
                voiceStatus    = ""
                voiceError     = ""
                if (!sosActive) {
                    sosActive  = true
                    alertSent  = true
                    LiveTrackingService.startTracking(context)
                    saveSosEvent(context, SosEvent(
                        id        = System.currentTimeMillis().toString(),
                        timestamp = System.currentTimeMillis(),
                        latitude  = LocationState.latitude,
                        longitude = LocationState.longitude,
                        address   = LocationState.getLocationText(),
                        contacts  = contacts.size,
                        trigger   = "VOICE"
                    ))
                }
            },
            onListening = { voiceListening = true; voiceStatus = "Listening... say 'Help' or 'SOS'" },
            onError     = { msg -> voiceListening = false; voiceError = msg; voiceStatus = "" },
            onResult    = { heard -> voiceStatus = "Heard: \"$heard\"" }
        )
    }

    DisposableEffect(Unit) { onDispose { voiceHelper.stopListening() } }

    fun startVoiceSos() {
        val hasMicPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO); return }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            statusMsg = "Speech recognition not available on this device"; return
        }
        voiceError = ""
        voiceHelper.startListening()
    }

    // ── Shake ─────────────────────────────────────────────
    val shakeDetector = remember {
        ShakeDetector(context) {
            if (!sosActive) { shakeCount++; shakeSosArmed = true }
        }
    }
    DisposableEffect(Unit) { shakeDetector.start(); onDispose { shakeDetector.stop() } }

    LaunchedEffect(shakeCount) {
        if (shakeCount >= 3 && !sosActive) {
            shakeCount = 0; shakeSosArmed = false
            sosActive = true; alertSent = true
            LiveTrackingService.startTracking(context)
            saveSosEvent(context, SosEvent(
                id        = System.currentTimeMillis().toString(),
                timestamp = System.currentTimeMillis(),
                latitude  = LocationState.latitude,
                longitude = LocationState.longitude,
                address   = LocationState.getLocationText(),
                contacts  = contacts.size,
                trigger   = "SHAKE"
            ))
        } else if (shakeCount in 1..2) {
            delay(2000); shakeCount = 0; shakeSosArmed = false
        }
    }

    // ── Sync with service state ───────────────────────────
    LaunchedEffect(Unit) {
        context.getSharedPreferences("sos_state", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("sos_active", false).apply()

        while (true) {
            val serviceActive = LiveTrackingService.sosActive
            if (serviceActive && !sosActive) { sosActive = true; alertSent = true }
            else if (!serviceActive && sosActive) { sosActive = false; alertSent = false }

            if (sosActive) {
                val phone = LiveTrackingService.pendingCallPhone
                if (phone.isNotEmpty()) {
                    LiveTrackingService.pendingCallPhone = ""
                    makeCall(phone)
                }
            }
            delay(250L)
        }
    }

    LaunchedEffect(statusMsg) {
        if (statusMsg.isNotEmpty()) { snackbarHostState.showSnackbar(statusMsg); statusMsg = "" }
    }

    // ── Animations ────────────────────────────────────────
    val infiniteTransition = rememberInfiniteTransition(label = "midnight")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = if (sosActive) 1.14f else 1.03f,
        animationSpec = infiniteRepeatable(tween(1000, easing = EaseInOut), RepeatMode.Reverse),
        label = "pulse"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOut), RepeatMode.Reverse),
        label = "glow"
    )

    Scaffold(
        containerColor = MidnightBg,
        snackbarHost   = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize()
                .background(MidnightBg)
                .drawBehind {
                    if (ThemeManager.mode != AppThemeMode.LIGHT) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(ElectricBlue.copy(alpha = 0.06f), Color.Transparent),
                                center = Offset(size.width / 2, 0f),
                                radius = size.width * 0.8f
                            ),
                            radius = size.width * 0.8f,
                            center = Offset(size.width / 2, 0f)
                        )
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(48.dp))

                // ── Header ────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("SOS RESCUE",
                            fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary, letterSpacing = 1.sp)
                        Text(if (sosActive) "Emergency Active" else "Ready to Help",
                            fontSize = 12.sp, color = if (sosActive) AlertRed else ElectricGlow,
                            fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .scale(if (sosActive) pulseScale else 1f)
                            .background(
                                Brush.radialGradient(listOf(
                                    (if (sosActive) AlertRed else ElectricBlue).copy(alpha = 0.2f),
                                    Color.Transparent
                                )), CircleShape
                            )
                            .border(1.dp,
                                (if (sosActive) AlertRed else ElectricBlue).copy(alpha = 0.6f),
                                CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(12.dp).background(
                            if (sosActive) AlertRed else ElectricBlue, CircleShape))
                    }
                }

                Spacer(Modifier.height(24.dp))

                // ── GPS Card ──────────────────────────────
                MidnightCard(modifier = Modifier.fillMaxWidth(),
                    borderColor = if (gpsReady) ElectricBlue.copy(alpha = 0.4f) else BorderColor) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp)
                                .background(ElectricBlue.copy(alpha = 0.1f), CircleShape)
                                .border(1.dp, ElectricBlue.copy(alpha = 0.3f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text("📍", fontSize = 18.sp) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Live Location", fontSize = 10.sp,
                                color = TextMuted, fontWeight = FontWeight.Medium)
                            Text(locationDisplay, fontSize = 12.sp,
                                color = if (gpsReady) ElectricGlow else TextSecondary,
                                fontWeight = FontWeight.SemiBold)
                        }
                        if (gpsReady) {
                            Surface(shape = RoundedCornerShape(20.dp),
                                color = SuccessGreen.copy(alpha = 0.12f)) {
                                Text("LIVE", fontSize = 9.sp, color = SuccessGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        } else {
                            CircularProgressIndicator(Modifier.size(18.dp),
                                color = ElectricBlue, strokeWidth = 2.dp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // ── Shake Indicator ───────────────────────
                if (shakeSosArmed && !sosActive) {
                    MidnightCard(Modifier.fillMaxWidth(), WarnAmber.copy(alpha = 0.4f)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("⚡", fontSize = 20.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Shake Detected", fontSize = 12.sp,
                                    color = WarnAmber, fontWeight = FontWeight.Bold)
                                Text("${3 - shakeCount} more shake(s) to activate SOS",
                                    fontSize = 10.sp, color = TextSecondary)
                            }
                            Text("$shakeCount/3", fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold, color = WarnAmber)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                // ── Voice Status Banner ───────────────────
                if (voiceListening || voiceError.isNotEmpty()) {
                    MidnightCard(
                        modifier    = Modifier.fillMaxWidth(),
                        borderColor = if (voiceListening) Color(0xFFCC44FF).copy(0.6f)
                        else AlertRed.copy(0.4f)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (voiceListening) "🎤" else "❌", fontSize = 20.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (voiceListening) "Listening for Voice SOS" else "Voice SOS",
                                    fontSize = 12.sp,
                                    color = if (voiceListening) Color(0xFFCC44FF) else AlertRed,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (voiceListening) voiceStatus else voiceError,
                                    fontSize = 10.sp, color = TextSecondary
                                )
                            }
                            if (voiceListening) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp),
                                    color = Color(0xFFCC44FF), strokeWidth = 2.dp)
                            } else {
                                GlassTextButton(onClick = { voiceError = "" }) {
                                    Text("Dismiss", color = TextMuted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // ── Alert Banner ──────────────────────────
                if (alertSent) {
                    MidnightCard(Modifier.fillMaxWidth(), AlertRed.copy(alpha = 0.4f)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🚨", fontSize = 20.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Alert Sent", fontSize = 13.sp,
                                    color = AlertRed, fontWeight = FontWeight.Bold)
                                Text("${contacts.size} contact(s) notified",
                                    fontSize = 10.sp, color = TextSecondary)
                            }
                            Row {
                                GlassTextButton(onClick = {
                                    sosActive = false; alertSent = false
                                    LiveTrackingService.stopTracking(context)
                                }) {
                                    Text("Cancel", color = AlertRed,
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                GlassTextButton(onClick = {
                                    sosActive = false; alertSent = false
                                    LiveTrackingService.stopTracking(context)
                                    statusMsg = "✅ You're marked safe — all alerts stopped"
                                }) {
                                    Text("I'm Safe ✓", color = SuccessGreen,
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                // ── SOS Button ────────────────────────────
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(260.dp)) {

                    if (ThemeManager.mode != AppThemeMode.LIGHT) {
                        Box(
                            Modifier.size(260.dp).scale(pulseScale).clip(CircleShape)
                                .background(Brush.radialGradient(listOf(
                                    (if (sosActive) AlertRed else ElectricBlue).copy(alpha = glowAlpha * 0.12f),
                                    Color.Transparent
                                )))
                        )
                    }

                    Box(Modifier.size(230.dp).clip(CircleShape)
                        .border(1.dp,
                            (if (sosActive) AlertRed else ElectricBlue).copy(alpha = 0.2f),
                            CircleShape))
                    Box(Modifier.size(210.dp).clip(CircleShape)
                        .border(1.dp,
                            (if (sosActive) AlertRed else ElectricBlue).copy(alpha = 0.4f),
                            CircleShape))

                    var pressing by remember { mutableStateOf(false) }
                    val interactionSource = remember { MutableInteractionSource() }

                    val holdProgress = when {
                        pressing && holdCountdown == 3 -> 0.08f
                        pressing && holdCountdown == 2 -> 0.38f
                        pressing && holdCountdown == 1 -> 0.68f
                        pressing && holdCountdown == 0 -> 1.00f
                        else                           -> 0f
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue   = holdProgress,
                        animationSpec = tween(durationMillis = 950, easing = EaseInOut),
                        label         = "countdownArc"
                    )

                    Canvas(modifier = Modifier.size(210.dp)) {
                        val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        val inset  = stroke.width / 2
                        val arcSize = androidx.compose.ui.geometry.Size(
                            size.width - inset * 2, size.height - inset * 2
                        )
                        drawArc(
                            color      = AlertRed.copy(alpha = 0.15f),
                            startAngle = -90f, sweepAngle = 360f, useCenter = false,
                            topLeft    = androidx.compose.ui.geometry.Offset(inset, inset),
                            size       = arcSize, style = stroke
                        )
                        if (animatedProgress > 0f) {
                            drawArc(
                                brush      = androidx.compose.ui.graphics.Brush.sweepGradient(
                                    listOf(AlertRed.copy(0.6f), AlertRed, Color(0xFFFF6B6B))),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter  = false,
                                topLeft    = androidx.compose.ui.geometry.Offset(inset, inset),
                                size       = arcSize, style = stroke
                            )
                        }
                    }

                    LaunchedEffect(interactionSource) {
                        interactionSource.interactions.collect { interaction ->
                            when (interaction) {
                                is PressInteraction.Press -> {
                                    pressing = true
                                    if (!sosActive) {
                                        scope.launch {
                                            for (i in 3 downTo 1) {
                                                if (!pressing) return@launch
                                                holdCountdown = i; delay(1000)
                                            }
                                            if (pressing) {
                                                holdCountdown = 0
                                                sosActive = true; alertSent = true
                                                LiveTrackingService.startTracking(context)
                                                saveSosEvent(context, SosEvent(
                                                    id        = System.currentTimeMillis().toString(),
                                                    timestamp = System.currentTimeMillis(),
                                                    latitude  = LocationState.latitude,
                                                    longitude = LocationState.longitude,
                                                    address   = LocationState.getLocationText(),
                                                    contacts  = contacts.size,
                                                    trigger   = "BUTTON"
                                                ))
                                            } else holdCountdown = 0
                                        }
                                    }
                                }
                                is PressInteraction.Release,
                                is PressInteraction.Cancel -> {
                                    pressing = false
                                    if (!sosActive) holdCountdown = 0
                                }
                            }
                        }
                    }

                    GlassButton(
                        onClick = {
                            if (!sosActive) statusMsg = "Hold for 3 seconds to activate SOS"
                        },
                        modifier = Modifier.size(165.dp),
                        shape    = CircleShape,
                        colors   = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent
                        ),
                        contentPadding = PaddingValues(0.dp),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 14.dp,
                            pressedElevation = 3.dp,
                            focusedElevation = 12.dp,
                            hoveredElevation = 14.dp
                        ),
                        interactionSource = interactionSource
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (sosActive) listOf(
                                            Color(0xFFFF6677), AlertRed, AlertRedDim
                                        ) else listOf(
                                            Color(0xFFFF7183), AlertRed, AlertRedDim
                                        )
                                    ),
                                    CircleShape
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 21.dp)
                                    .size(width = 66.dp, height = 20.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.White.copy(0.42f), Color.White.copy(0.08f))
                                        ),
                                        CircleShape
                                    )
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                when {
                                    holdCountdown > 0 -> "$holdCountdown"
                                    sosActive         -> "🆘"
                                    else              -> "SOS"
                                },
                                fontSize      = if (holdCountdown > 0 || !sosActive) 42.sp else 36.sp,
                                fontWeight    = FontWeight.ExtraBold,
                                color         = Color.White,
                                letterSpacing = if (holdCountdown > 0) 0.sp else 6.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when {
                                    holdCountdown > 0 -> "Release to cancel"
                                    sosActive         -> "Help is on the way"
                                    else              -> "Hold 3 seconds"
                                },
                                fontSize   = 10.sp,
                                color      = if (sosActive) Color.White.copy(0.7f) else TextSecondary,
                                textAlign  = TextAlign.Center,
                                fontWeight = FontWeight.Medium
                            )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))

                // ── Voice SOS Button ──────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    val voiceBorderColor = if (voiceListening) Color(0xFFCC44FF) else BorderColor
                    GlassOutlinedButton(
                        onClick  = { startVoiceSos() },
                        modifier = Modifier.height(48.dp),
                        shape    = RoundedCornerShape(24.dp),
                        colors   = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (voiceListening)
                                Color(0xFFCC44FF).copy(0.2f) else Color.Transparent
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, voiceBorderColor)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🎤", fontSize = 16.sp)
                            Text(
                                if (voiceListening) "Listening..." else "Voice SOS",
                                fontSize = 13.sp,
                                color = if (voiceListening) Color(0xFFCC44FF) else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // ── Quick Actions ─────────────────────────
                Text("Quick Actions", fontSize = 11.sp,
                    color = TextMuted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MidnightActionCard("🚔", "Police",    "100", ElectricBlue, Modifier.weight(1f)) { makeCall("100") }
                    MidnightActionCard("🚑", "Ambulance", "108", SuccessGreen, Modifier.weight(1f)) { makeCall("108") }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MidnightActionCard("💬", "Alert",     "SMS Contacts", Color(0xFFFF6D3B), Modifier.weight(1f)) { triggerSms() }
                    MidnightActionCard("🚒", "Fire",      "101", Color(0xFFCC44FF), Modifier.weight(1f)) { makeCall("101") }
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
fun MidnightCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BorderColor,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) { content() }
}

@Composable
fun MidnightActionCard(
    icon: String, label: String, sub: String,
    color: Color, modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick  = onClick,
        modifier = modifier,
        shape    = RoundedCornerShape(16.dp),
        colors   = CardDefaults.cardColors(containerColor = Color.Transparent),
        border   = CardDefaults.outlinedCardBorder(),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 7.dp,
            pressedElevation = 2.dp
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                    RoundedCornerShape(16.dp)
                )
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(icon, fontSize = 26.sp)
                Spacer(Modifier.height(8.dp))
                Text(label, fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(sub,   fontSize = 10.sp, color = color, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.height(2.dp).width(32.dp)
                    .background(Brush.horizontalGradient(listOf(color, color.copy(alpha = 0f))),
                        RoundedCornerShape(1.dp)))
            }
        }
    }
}

@Composable
fun QuickActionCard(
    icon: String, label: String, sub: String,
    accentColor: Color, modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) = MidnightActionCard(icon, label, sub, accentColor, modifier, onClick)
