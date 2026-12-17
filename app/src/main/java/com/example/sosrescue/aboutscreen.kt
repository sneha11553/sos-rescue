package com.example.sosrescue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Translations ──────────────────────────────────────────
private data class AboutStrings(
    val headerSub:    String,
    val headerTitle:  String,
    val tagline:      String,
    val description:  String,
    val appDetails:   String,
    val keyFeatures:  String,
    val madeWith:     String,
    val features: List<Triple<String, String, String>>, // icon, label, desc
    val details:  List<Triple<String, String, String>>  // icon, label, value
)

private val stringsEn = AboutStrings(
    headerSub   = "App",
    headerTitle = "About",
    tagline     = "Personal Emergency Response App",
    description = "SOS Rescue helps you alert your emergency contacts instantly during any dangerous situation. With one tap, shake, or voice command — your GPS location is sent via SMS and contacts are auto-called.",
    appDetails  = "APP DETAILS",
    keyFeatures = "KEY FEATURES",
    madeWith    = "Made with ❤️ for safety",
    features = listOf(
        Triple("🔴", "SOS Button",    "Hold 3 seconds to alert contacts"),
        Triple("📳", "Shake to SOS",  "Shake 3 times to trigger alert"),
        Triple("🎤", "Voice SOS",     "Say 'Help' or 'Bachao'"),
        Triple("📍", "GPS Location",  "Sends location link via SMS"),
        Triple("📞", "Auto Calling",  "Calls contacts sequentially"),
        Triple("🏥", "Nearby Places", "Hospitals, police & pharmacy"),
        Triple("☎️", "Helplines",     "112, 100, 108 & more")
    ),
    details = listOf(
        Triple("🛰️", "Location",  "Google Fused Location API"),
        Triple("🗺️", "Maps",      "OpenStreetMap (osmdroid)"),
        Triple("📡", "Backend",   "No server — fully on-device"),
        Triple("🔒", "Privacy",   "No login, no data collection"),
        Triple("📱", "Platform",  "Android 8.0+"),
        Triple("🌐", "Language",  "Kotlin + Jetpack Compose")
    )
)

private val stringsHi = AboutStrings(
    headerSub   = "ऐप",
    headerTitle = "हमारे बारे में",
    tagline     = "व्यक्तिगत आपातकालीन प्रतिक्रिया ऐप",
    description = "SOS Rescue किसी भी खतरनाक स्थिति में आपके आपातकालीन संपर्कों को तुरंत सतर्क करने में मदद करता है। एक टैप, हिलाने या आवाज़ कमांड से — आपकी GPS लोकेशन SMS द्वारा भेजी जाती है और संपर्क अपने आप कॉल होते हैं।",
    appDetails  = "ऐप विवरण",
    keyFeatures = "मुख्य सुविधाएं",
    madeWith    = "सुरक्षा के लिए ❤️ से बनाया गया",
    features = listOf(
        Triple("🔴", "SOS बटन",       "3 सेकंड दबाएं — सभी को अलर्ट"),
        Triple("📳", "हिलाकर SOS",    "3 बार हिलाएं — SOS चालू"),
        Triple("🎤", "आवाज़ SOS",     "'Help' या 'बचाओ' बोलें"),
        Triple("📍", "GPS लोकेशन",   "SMS से लोकेशन लिंक भेजता है"),
        Triple("📞", "अपने आप कॉल",  "सभी संपर्कों को क्रम से कॉल"),
        Triple("🏥", "नज़दीकी जगह",  "अस्पताल, पुलिस और दवाखाना"),
        Triple("☎️", "हेल्पलाइन",    "112, 100, 108 और अन्य")
    ),
    details = listOf(
        Triple("🛰️", "लोकेशन",   "Google Fused Location API"),
        Triple("🗺️", "नक्शे",    "OpenStreetMap (osmdroid)"),
        Triple("📡", "सर्वर",    "कोई सर्वर नहीं — पूरी तरह ऑन-डिवाइस"),
        Triple("🔒", "गोपनीयता","कोई लॉगिन नहीं, कोई डेटा नहीं"),
        Triple("📱", "प्लेटफ़ॉर्म","Android 8.0+"),
        Triple("🌐", "भाषा",    "Kotlin + Jetpack Compose")
    )
)

private val stringsMr = AboutStrings(
    headerSub   = "ॲप",
    headerTitle = "आमच्याबद्दल",
    tagline     = "वैयक्तिक आणीबाणी प्रतिसाद ॲप",
    description = "SOS Rescue कोणत्याही धोकादायक परिस्थितीत तुमच्या आणीबाणी संपर्कांना त्वरित सतर्क करण्यास मदत करतो। एक टॅप, हलवणे किंवा आवाज कमांडने — तुमची GPS location SMS द्वारे पाठवली जाते आणि संपर्क आपोआप कॉल होतात।",
    appDetails  = "ॲप तपशील",
    keyFeatures = "मुख्य वैशिष्ट्ये",
    madeWith    = "सुरक्षिततेसाठी ❤️ ने बनवले",
    features = listOf(
        Triple("🔴", "SOS बटण",       "3 सेकंद दाबा — सर्वांना अलर्ट"),
        Triple("📳", "हलवून SOS",     "3 वेळा हलवा — SOS सुरू"),
        Triple("🎤", "आवाज SOS",      "'Help' किंवा 'बचाओ' म्हणा"),
        Triple("📍", "GPS लोकेशन",   "SMS ने location link पाठवते"),
        Triple("📞", "आपोआप कॉल",    "सर्व संपर्कांना क्रमाने कॉल"),
        Triple("🏥", "जवळची ठिकाणे", "रुग्णालय, पोलीस आणि औषधालय"),
        Triple("☎️", "हेल्पलाइन",    "112, 100, 108 आणि इतर")
    ),
    details = listOf(
        Triple("🛰️", "लोकेशन",    "Google Fused Location API"),
        Triple("🗺️", "नकाशे",     "OpenStreetMap (osmdroid)"),
        Triple("📡", "सर्व्हर",   "सर्व्हर नाही — पूर्णपणे ऑन-डिव्हाइस"),
        Triple("🔒", "गोपनीयता", "लॉगिन नाही, डेटा संकलन नाही"),
        Triple("📱", "प्लॅटफॉर्म","Android 8.0+"),
        Triple("🌐", "भाषा",     "Kotlin + Jetpack Compose")
    )
)

// ── Screen ────────────────────────────────────────────────
@Composable
fun AboutScreen() {
    var selectedLang by remember { mutableStateOf(HelpLanguage.ENGLISH) }
    val s = when (selectedLang) {
        HelpLanguage.HINDI   -> stringsHi
        HelpLanguage.MARATHI -> stringsMr
        else                 -> stringsEn
    }

    Box(modifier = Modifier.fillMaxSize().background(MidnightBg)) {
        Column(Modifier.fillMaxSize()) {

            // ── Header ────────────────────────────────────
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(MidnightNavy)
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 20.dp)
            ) {
                Column {
                    Text(s.headerSub, fontSize = 13.sp,
                        color = AlertRed, fontWeight = FontWeight.SemiBold)
                    Text(s.headerTitle, fontSize = 30.sp, color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                }
            }

            Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                // ── Language Switcher ─────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(12.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                        .padding(4.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            HelpLanguage.ENGLISH to "English",
                            HelpLanguage.HINDI   to "हिंदी",
                            HelpLanguage.MARATHI to "मराठी"
                        ).forEach { (lang, label) ->
                            Box(
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (selectedLang == lang) ElectricBlue.copy(0.2f)
                                        else Color.Transparent
                                    )
                                    .border(
                                        1.dp,
                                        if (selectedLang == lang) ElectricBlue.copy(0.5f)
                                        else Color.Transparent,
                                        RoundedCornerShape(9.dp)
                                    )
                                    .clickable { selectedLang = lang }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 12.sp,
                                    color = if (selectedLang == lang) ElectricBlue else TextMuted,
                                    fontWeight = if (selectedLang == lang) FontWeight.Bold
                                    else FontWeight.Normal)
                            }
                        }
                    }
                }

                // ── App Identity Card ─────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(20.dp))
                        .border(1.dp, AlertRed.copy(0.3f), RoundedCornerShape(20.dp))
                        .padding(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            Modifier.size(80.dp)
                                .background(AlertRed.copy(0.12f), RoundedCornerShape(22.dp))
                                .border(1.5.dp, AlertRed.copy(0.4f), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text("🆘", fontSize = 40.sp) }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("SOS Rescue", fontSize = 24.sp,
                                color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp)
                            Text("Version 1.0.0", fontSize = 12.sp, color = TextMuted)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .background(ElectricBlue.copy(0.1f), RoundedCornerShape(8.dp))
                                    .border(1.dp, ElectricBlue.copy(0.3f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(s.tagline, fontSize = 10.sp, color = ElectricBlue,
                                    fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Divider(color = BorderColor)

                        Text(s.description, fontSize = 12.sp,
                            color = TextSecondary, lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth())
                    }
                }

                // ── Tech Details ──────────────────────────
                Text(s.appDetails, fontSize = 10.sp, color = TextMuted,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        s.details.forEachIndexed { i, (icon, label, value) ->
                            InfoRow(icon, label, value)
                            if (i < s.details.size - 1) Divider(color = BorderColor)
                        }
                    }
                }

                // ── Key Features ──────────────────────────
                Text(s.keyFeatures, fontSize = 10.sp, color = TextMuted,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val colors = listOf(
                            AlertRed, WarnAmber, Color(0xFFCC44FF),
                            SuccessGreen, ElectricBlue, ElectricBlue, Color(0xFFFF6B9D)
                        )
                        s.features.forEachIndexed { i, (icon, label, desc) ->
                            FeatureRow(icon, label, desc, colors.getOrElse(i) { ElectricBlue })
                        }
                    }
                }

                // ── Made with ─────────────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightCard, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text(s.madeWith, fontSize = 12.sp, color = TextMuted,
                        modifier = Modifier.align(Alignment.Center))
                }

                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
fun FeatureRow(icon: String, label: String, desc: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(36.dp)
                .background(color.copy(0.1f), CircleShape)
                .border(1.dp, color.copy(0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 14.sp) }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(desc, fontSize = 10.sp, color = TextMuted)
        }
    }
}