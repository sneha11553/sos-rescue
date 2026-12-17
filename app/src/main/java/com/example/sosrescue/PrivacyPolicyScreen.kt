package com.example.sosrescue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class PolicySection(
    val icon:    String,
    val title:   String,
    val points:  List<String>,
    val color:   Color
)

val policySections = listOf(
    PolicySection(
        icon   = "📍",
        title  = "Location Data",
        color  = ElectricBlue,
        points = listOf(
            "We access your GPS location only when SOS is activated.",
            "Location is shared via SMS directly to your saved emergency contacts.",
            "Location is never uploaded to any server or third-party service.",
            "Location updates stop immediately when you tap 'I'm Safe' or cancel SOS.",
            "We do not store your location history anywhere outside your device."
        )
    ),
    PolicySection(
        icon   = "👥",
        title  = "Contacts",
        color  = SuccessGreen,
        points = listOf(
            "We access your phone contacts only when you choose to import them.",
            "Saved emergency contacts are stored locally on your device only.",
            "We never upload, sync or share your contacts with any server.",
            "You can delete contacts from the app at any time."
        )
    ),
    PolicySection(
        icon   = "📱",
        title  = "SMS & Calls",
        color  = WarnAmber,
        points = listOf(
            "SMS messages are sent only to your saved emergency contacts during SOS.",
            "SMS content includes your GPS location link and emergency alert text.",
            "Phone calls are made only to your saved contacts during SOS activation.",
            "We never send SMS or make calls without your explicit SOS activation.",
            "Standard SMS/call charges from your carrier may apply."
        )
    ),
    PolicySection(
        icon   = "🎤",
        title  = "Microphone",
        color  = Color(0xFFCC44FF),
        points = listOf(
            "Microphone is accessed only when you tap the Voice SOS button.",
            "Voice recognition is processed entirely on-device using Android's built-in API.",
            "Audio is never recorded, stored or sent to any server.",
            "We do not retain any voice data after recognition is complete."
        )
    ),
    PolicySection(
        icon   = "💾",
        title  = "Data Storage",
        color  = Color(0xFF00B8D4),
        points = listOf(
            "All app data is stored locally on your device using SharedPreferences.",
            "This includes your contacts, SOS history and theme preferences.",
            "No data is transmitted to external servers or cloud services.",
            "Uninstalling the app permanently removes all stored data."
        )
    ),
    PolicySection(
        icon   = "🌐",
        title  = "Internet & Third Party",
        color  = Color(0xFFFF6B2D),
        points = listOf(
            "Internet is used only for the Nearby Places feature (OpenStreetMap API).",
            "OpenStreetMap queries include your approximate location to find nearby places.",
            "We do not use Google Analytics, Firebase, Ads or any tracking service.",
            "No user data is sold or shared with any third party."
        )
    ),
    PolicySection(
        icon   = "🔒",
        title  = "Security",
        color  = AlertRed,
        points = listOf(
            "This app has no user accounts, passwords or login system.",
            "No personal data leaves your device except SOS SMS to your contacts.",
            "The app does not contain advertisements of any kind.",
            "We follow Android security best practices for all permissions."
        )
    ),
    PolicySection(
        icon   = "👶",
        title  = "Children's Privacy",
        color  = SuccessGreen,
        points = listOf(
            "This app is designed for users aged 13 and above.",
            "We do not knowingly collect data from children under 13.",
            "Parents/guardians should supervise app usage for minors."
        )
    )
)

@Composable
fun PrivacyPolicyScreen() {
    Box(
        modifier = Modifier.fillMaxSize()
            .background(MidnightBg)
    ) {
        Column(Modifier.fillMaxSize()) {

            // ── Header ────────────────────────────────────
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(MidnightNavy)
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 20.dp)
            ) {
                Column {
                    Text("Legal", fontSize = 13.sp,
                        color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                    Text("Privacy Policy", fontSize = 30.sp,
                        color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Last updated: February 2026",
                        fontSize = 11.sp, color = TextMuted)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                // ── Intro Card ────────────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, ElectricBlue.copy(0.4f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("🛡️", fontSize = 28.sp)
                        Column {
                            Text("Your Privacy Matters", fontSize = 14.sp,
                                color = ElectricBlue, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "SOS Rescue is built with privacy-first principles. " +
                                        "This app works entirely on-device — your data stays on your phone. " +
                                        "We never sell, share or upload your personal information.",
                                fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text("POLICY DETAILS", fontSize = 10.sp, color = TextMuted,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

                Spacer(Modifier.height(12.dp))

                // ── Policy Sections ───────────────────────
                policySections.forEach { section ->
                    PolicySectionCard(section)
                    Spacer(Modifier.height(12.dp))
                }

                // ── Permissions Summary ───────────────────
                Spacer(Modifier.height(4.dp))
                Text("PERMISSIONS WE USE", fontSize = 10.sp, color = TextMuted,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PermissionRow("📍", "ACCESS_FINE_LOCATION",    "GPS for SOS location sharing",       true)
                        Divider(color = BorderColor)
                        PermissionRow("📱", "SEND_SMS",                "Send SOS alerts to contacts",         true)
                        Divider(color = BorderColor)
                        PermissionRow("📞", "CALL_PHONE",              "Auto-call emergency contacts",        true)
                        Divider(color = BorderColor)
                        PermissionRow("👥", "READ_CONTACTS",           "Import emergency contacts",           true)
                        Divider(color = BorderColor)
                        PermissionRow("🎤", "RECORD_AUDIO",            "Voice SOS activation",                true)
                        Divider(color = BorderColor)
                        PermissionRow("🔔", "FOREGROUND_SERVICE",      "Background location & SMS updates",   true)
                        Divider(color = BorderColor)
                        PermissionRow("🌐", "INTERNET",                "Nearby hospitals & police search",    false)
                    }
                }

                Spacer(Modifier.height(20.dp))

                // ── Contact ───────────────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Questions?", fontSize = 14.sp,
                            color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("If you have any questions about this privacy policy, contact us at:",
                            fontSize = 11.sp, color = TextSecondary)
                        Text("sosrescue.help@gmail.com",
                            fontSize = 12.sp, color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
fun PolicySectionCard(section: PolicySection) {
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxWidth()
            .background(MidnightCard, RoundedCornerShape(16.dp))
            .border(1.dp, section.color.copy(0.35f), RoundedCornerShape(16.dp))
    ) {
        Column {
            // Header row — tap to expand
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(40.dp)
                        .background(section.color.copy(0.1f), CircleShape)
                        .border(1.dp, section.color.copy(0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(section.icon, fontSize = 18.sp) }

                Text(section.title, fontSize = 14.sp,
                    color = TextPrimary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))

                GlassTextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (expanded) "▲ Hide" else "▼ Show",
                        fontSize = 10.sp, color = section.color,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Expandable content
            if (expanded) {
                Divider(color = BorderColor, modifier = Modifier.padding(horizontal = 16.dp))
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    section.points.forEach { point ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", fontSize = 12.sp, color = section.color,
                                fontWeight = FontWeight.Bold)
                            Text(point, fontSize = 11.sp,
                                color = TextSecondary, lineHeight = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionRow(
    icon:      String,
    name:      String,
    purpose:   String,
    required:  Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(icon, fontSize = 16.sp)
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 10.sp,
                color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(purpose, fontSize = 10.sp, color = TextMuted)
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (required) AlertRed.copy(0.1f) else ElectricBlue.copy(0.1f)
        ) {
            Text(
                if (required) "Required" else "Optional",
                fontSize = 8.sp,
                color = if (required) AlertRed else ElectricBlue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}