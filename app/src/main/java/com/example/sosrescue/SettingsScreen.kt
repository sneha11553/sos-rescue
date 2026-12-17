package com.example.sosrescue

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HelpStep(
    val icon:  String,
    val title: String,
    val desc:  String,
    val titleHi: String = "",  // Hindi
    val descHi:  String = "",
    val titleMr: String = "",  // Marathi
    val descMr:  String = "",
    val color: Color
)

enum class HelpLanguage { ENGLISH, HINDI, MARATHI }

val helpSteps = listOf(
    HelpStep(
        icon    = "👥",
        title   = "Add Contacts",
        desc    = "Go to Contacts tab → tap 'Import from Contacts' → add up to 5 emergency contacts who will receive your SOS alerts.",
        titleHi = "संपर्क जोड़ें",
        descHi  = "Contacts टैब पर जाएं → 'Import from Contacts' दबाएं → अपने 5 आपातकालीन संपर्क जोड़ें जिन्हें SOS अलर्ट मिलेगा।",
        titleMr = "संपर्क जोडा",
        descMr  = "Contacts टॅब उघडा → 'Import from Contacts' दाबा → 5 आणीबाणी संपर्क जोडा जे SOS अलर्ट प्राप्त करतील।",
        color   = ElectricBlue
    ),
    HelpStep(
        icon    = "🆘",
        title   = "Activate SOS",
        desc    = "On the Home screen, HOLD the red SOS button for 3 seconds. An SMS with your location will be sent to all contacts immediately.",
        titleHi = "SOS चालू करें",
        descHi  = "Home स्क्रीन पर लाल SOS बटन को 3 सेकंड तक दबाए रखें। आपकी लोकेशन SMS सभी संपर्कों को तुरंत भेजी जाएगी।",
        titleMr = "SOS सुरू करा",
        descMr  = "Home स्क्रीनवर लाल SOS बटन 3 सेकंद दाबून ठेवा। तुमची location सर्व संपर्कांना SMS द्वारे लगेच पाठवली जाईल।",
        color   = AlertRed
    ),
    HelpStep(
        icon    = "📳",
        title   = "Shake to SOS",
        desc    = "Shake your phone 3 times quickly to activate SOS — useful when you can't look at your screen.",
        titleHi = "हिलाकर SOS",
        descHi  = "फोन को 3 बार तेज़ी से हिलाएं — SOS अपने आप चालू हो जाएगा। स्क्रीन देखना ज़रूरी नहीं।",
        titleMr = "हलवून SOS",
        descMr  = "फोन 3 वेळा जोरात हलवा — SOS आपोआप सुरू होईल। स्क्रीन बघण्याची गरज नाही।",
        color   = WarnAmber
    ),
    HelpStep(
        icon    = "🎤",
        title   = "Voice SOS",
        desc    = "Tap the 🎤 Voice SOS button and say 'Help' or 'SOS' or 'Bachao'. The app recognizes your voice and triggers SOS instantly!",
        titleHi = "आवाज़ से SOS",
        descHi  = "🎤 Voice SOS बटन दबाएं और 'Help', 'SOS' या 'बचाओ' बोलें। ऐप आपकी आवाज़ पहचानकर SOS चालू करेगा!",
        titleMr = "आवाजाने SOS",
        descMr  = "🎤 Voice SOS बटन दाबा आणि 'Help', 'SOS' किंवा 'बचाओ' म्हणा। ॲप तुमचा आवाज ओळखून SOS सुरू करेल!",
        color   = Color(0xFFCC44FF)
    ),
    HelpStep(
        icon    = "🔊",
        title   = "Volume Button SOS (Lock Screen)",
        desc    = "Press Volume Up 3 times quickly to trigger SOS — works even when phone is locked! Enable in Settings → Accessibility → SOS Rescue.",
        titleHi = "वॉल्यूम बटन SOS (लॉक स्क्रीन)",
        descHi  = "वॉल्यूम UP 3 सेकंड दबाए रखें — फोन लॉक हो तब भी SOS चालू होगा! Settings → Accessibility → SOS Rescue में चालू करें।",
        titleMr = "व्हॉल्युम बटन SOS (लॉक स्क्रीन)",
        descMr  = "Volume UP 3 सेकंद दाबून ठेवा — फोन लॉक असतानाही SOS सुरू होईल! Settings → Accessibility → SOS Rescue मध्ये चालू करा।",
        color   = ElectricBlue
    ),
    HelpStep(
        icon    = "📍",
        title   = "Location Updates",
        desc    = "After SOS is activated, your contacts receive a fresh GPS location by SMS every 30 seconds until you stop SOS. SMS charges may apply.",
        titleHi = "लोकेशन अपडेट",
        descHi  = "SOS चालू होने के बाद, SOS बंद करने तक आपके संपर्कों को हर 30 सेकंड में नई GPS लोकेशन SMS से मिलेगी। SMS शुल्क लग सकता है।",
        titleMr = "लोकेशन अपडेट",
        descMr  = "SOS सुरू झाल्यानंतर, SOS बंद करेपर्यंत तुमच्या संपर्कांना दर 30 सेकंदांनी नवीन GPS location SMS द्वारे मिळेल। SMS शुल्क लागू शकते।",
        color   = SuccessGreen
    ),
    HelpStep(
        icon    = "📞",
        title   = "Auto Calling",
        desc    = "60 seconds after SOS, the app automatically calls your first contact. If no answer, it calls the next one every 60 seconds.",
        titleHi = "अपने आप कॉल",
        descHi  = "SOS के 60 सेकंड बाद ऐप पहले संपर्क को कॉल करता है। अगर कोई जवाब नहीं, तो अगले संपर्क को कॉल होती है।",
        titleMr = "आपोआप कॉल",
        descMr  = "SOS च्या 60 सेकंदांनंतर ॲप पहिल्या संपर्काला कॉल करतो। उत्तर नाही आले तर पुढील संपर्काला कॉल होतो।",
        color   = Color(0xFFCC44FF)
    ),
    HelpStep(
        icon    = "✅",
        title   = "Cancel SOS",
        desc    = "Once you're safe, tap 'I'm Safe ✓' on the alert banner to stop all alerts, calls and location updates immediately.",
        titleHi = "SOS रद्द करें",
        descHi  = "सुरक्षित होने पर 'I'm Safe ✓' बटन दबाएं — सभी अलर्ट, कॉल और लोकेशन अपडेट तुरंत बंद हो जाएंगे।",
        titleMr = "SOS रद्द करा",
        descMr  = "सुरक्षित असल्यावर 'I'm Safe ✓' बटन दाबा — सर्व अलर्ट, कॉल आणि location updates लगेच थांबतील।",
        color   = SuccessGreen
    ),
    HelpStep(
        icon    = "🛡️",
        title   = "Safety Helplines",
        desc    = "Access helplines like 1091, 181, 112 from the drawer menu → Women's Safety.",
        titleHi = "हेल्पलाइन नंबर",
        descHi  = "1091, 181, 112 जैसे हेल्पलाइन नंबर मेनू → Women's Safety में उपलब्ध हैं।",
        titleMr = "हेल्पलाइन नंबर",
        descMr  = "1091, 181, 112 सारखे हेल्पलाइन नंबर मेनू → Women's Safety मध्ये उपलब्ध आहेत।",
        color   = Color(0xFFFF6B9D)
    ),
    HelpStep(
        icon    = "📍",
        title   = "Nearby Places",
        desc    = "Find hospitals, police stations and pharmacies within 3km from the drawer menu → Nearby Places.",
        titleHi = "नज़दीकी जगह",
        descHi  = "3km के अंदर अस्पताल, पुलिस स्टेशन और दवाखाना खोजें — मेनू → Nearby Places।",
        titleMr = "जवळची ठिकाणे",
        descMr  = "3km च्या आत रुग्णालय, पोलीस स्टेशन आणि औषधालय शोधा — मेनू → Nearby Places।",
        color   = ElectricBlue
    ),
)

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) }  // 0 = Support, 1 = Help

    Box(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightBg, Color(0xFF070E1F).copy(
                red   = if (ThemeManager.mode == AppThemeMode.LIGHT) 0.97f else 0.028f,
                green = if (ThemeManager.mode == AppThemeMode.LIGHT) 0.97f else 0.055f,
                blue  = if (ThemeManager.mode == AppThemeMode.LIGHT) 0.99f else 0.122f,
                alpha = 1f
            ), MidnightBg)))
    ) {
        Column(Modifier.fillMaxSize()) {

            // ── Header ────────────────────────────────────
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(MidnightNavy)
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 20.dp)
            ) {
                Column {
                    Text("App", fontSize = 13.sp,
                        color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                    Text("Settings", fontSize = 30.sp,
                        color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp)
                }
            }

            // ── Tab Switcher ──────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .background(MidnightCard, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("🎧  Support", "❓  Help").forEachIndexed { index, label ->
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selectedTab == index)
                                    ElectricBlue.copy(alpha = 0.2f)
                                else Color.Transparent
                            )
                            .border(
                                1.dp,
                                if (selectedTab == index) ElectricBlue.copy(0.4f)
                                else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedTab = index }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, fontSize = 13.sp,
                            color = if (selectedTab == index) ElectricBlue else TextMuted,
                            fontWeight = if (selectedTab == index) FontWeight.Bold
                            else FontWeight.Normal)
                    }
                }
            }

            // ── Content ───────────────────────────────────
            AnimatedContent(targetState = selectedTab, label = "tab") { tab ->
                when (tab) {
                    0 -> SupportTab(context)
                    1 -> HelpTab()
                }
            }
        }
    }
}

@Composable
fun SupportTab(context: Context) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        Text("SUPPORT", fontSize = 10.sp, color = TextMuted,
            fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        Spacer(Modifier.height(8.dp))

        // Support card
        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                    RoundedCornerShape(16.dp))
                .border(1.dp, ElectricBlue.copy(0.2f), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🎧", fontSize = 22.sp)
                    Column {
                        Text("Contact Support", fontSize = 14.sp,
                            color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Having issues? We're here to help",
                            fontSize = 11.sp, color = TextMuted)
                    }
                }
                HorizontalDivider(color = BorderColor)
                // Email support
                ActionRow(
                    icon  = "📧",
                    label = "Email Us",
                    value = "sosrescue.help@gmail.com",
                    color = ElectricBlue,
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:sosrescue.help@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, "SOS Rescue App Support")
                        }
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(intent)
                    }
                )
                // Copy email
                ActionRow(
                    icon  = "📋",
                    label = "Copy Email",
                    value = "Tap to copy",
                    color = SuccessGreen,
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("email", "sosrescue.help@gmail.com"))
                    }
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text("SHARE", fontSize = 10.sp, color = TextMuted,
            fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        Spacer(Modifier.height(8.dp))

        // Invite friends card
        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                    RoundedCornerShape(16.dp))
                .border(1.dp, SuccessGreen.copy(0.2f), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🤝", fontSize = 22.sp)
                    Column {
                        Text("Invite Friends & Family", fontSize = 14.sp,
                            color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Help others stay safe too",
                            fontSize = 11.sp, color = TextMuted)
                    }
                }
                HorizontalDivider(color = BorderColor)
                // Share via apps
                ActionRow(
                    icon  = "📤",
                    label = "Share App",
                    value = "Via WhatsApp, SMS & more",
                    color = SuccessGreen,
                    onClick = {
                        val shareText = """
🆘 *SOS Rescue App* — Stay Safe!

I'm using this app for personal safety. It lets you:
• Send SOS alerts with live GPS location 📍
• Auto-call emergency contacts 📞
• Find nearby hospitals & police stations 🏥
• Access women's safety helplines 🛡️

📲 Download APK here:
https://drive.google.com/file/d/1RDXp1Ofci2SNdQPuIosY4OPxiNaTBQgv/view?usp=sharing

Stay safe! 🆘
                        """.trimIndent()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type  = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                            putExtra(Intent.EXTRA_SUBJECT, "SOS Rescue — Safety App")
                        }
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(Intent.createChooser(intent, "Share SOS Rescue")
                            .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                    }
                )
                // Copy invite message
                ActionRow(
                    icon  = "📋",
                    label = "Copy Invite Message",
                    value = "Paste anywhere",
                    color = ElectricBlue,
                    onClick = {
                        val msg = "🆘 SOS Rescue App — Stay Safe! Send SOS alerts with live GPS. Auto-call contacts. Nearby hospitals & police. Download: https://drive.google.com/file/d/1RDXp1Ofci2SNdQPuIosY4OPxiNaTBQgv/view?usp=sharing 🛡️"
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("invite", msg))
                    }
                )
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
fun ActionRow(
    icon:    String,
    label:   String,
    value:   String,
    color:   Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(36.dp)
                .background(color.copy(0.1f), CircleShape)
                .border(1.dp, color.copy(0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 16.sp) }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp,
                color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 10.sp, color = TextMuted)
        }
        Text("›", fontSize = 20.sp, color = color)
    }
}

@Composable
fun InfoRow(icon: String, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 14.sp)
        Text(label, fontSize = 11.sp, color = TextMuted, modifier = Modifier.width(80.dp))
        Text(value, fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun HelpTab() {
    val context = LocalContext.current
    var selectedLang by remember { mutableStateOf(HelpLanguage.ENGLISH) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // Banner
        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(
                        ElectricBlue.copy(0.12f), ElectricBlue.copy(0.05f))),
                    RoundedCornerShape(14.dp))
                .border(1.dp, ElectricBlue.copy(0.3f), RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("💡", fontSize = 28.sp)
                Column {
                    Text("How to use SOS Rescue", fontSize = 14.sp,
                        color = ElectricBlue, fontWeight = FontWeight.Bold)
                    Text("Follow these steps to stay safe",
                        fontSize = 11.sp, color = TextSecondary)
                }
            }
        }

        // ── Language Switcher ─────────────────────────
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
                        Text(
                            label,
                            fontSize = 12.sp,
                            color = if (selectedLang == lang) ElectricBlue else TextMuted,
                            fontWeight = if (selectedLang == lang) FontWeight.Bold
                            else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Text("QUICK GUIDE", fontSize = 10.sp, color = TextMuted,
            fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        // Steps
        helpSteps.forEachIndexed { index, step ->
            HelpStepCard(step = step, stepNumber = index + 1, lang = selectedLang)
        }

        Spacer(Modifier.height(16.dp))

        // Tips card
        val tips = when (selectedLang) {
            HelpLanguage.HINDI -> listOf(
                "• SOS चालू करने से पहले Map टैब खोलें — GPS लॉक होगा",
                "• Settings में SOS Rescue की Battery Optimization 'Unrestricted' करें",
                "• आपातकाल से पहले संपर्क जोड़ें — दौरान नहीं!",
                "• किसी विश्वसनीय व्यक्ति के साथ SOS टेस्ट करें",
                "• Nearby Places के लिए मोबाइल डेटा या WiFi चालू रखें",
                "• SMS, कॉल, GPS, शेक, आवाज़ — ये सब बिना इंटरनेट काम करते हैं!"
            )
            HelpLanguage.MARATHI -> listOf(
                "• SOS सुरू करण्यापूर्वी Map टॅब उघडा — GPS लॉक होईल",
                "• Settings मध्ये SOS Rescue ची Battery Optimization 'Unrestricted' करा",
                "• आणीबाणीपूर्वी संपर्क जोडा — दरम्यान नाही!",
                "• एखाद्या विश्वासू व्यक्तीसोबत SOS टेस्ट करा",
                "• Nearby Places साठी मोबाइल डेटा किंवा WiFi चालू ठेवा",
                "• SMS, कॉल, GPS, हलवणे, आवाज — हे सर्व इंटरनेटशिवाय काम करतात!"
            )
            else -> listOf(
                "• Open Map tab first to get GPS lock before activating SOS",
                "• Set Battery Optimization to 'Unrestricted' for SOS Rescue in Settings",
                "• Enable Accessibility Service: Settings → Accessibility → SOS Rescue → ON",
                "• On Xiaomi/Oppo/Vivo: Settings → Apps → SOS Rescue → Autostart → ON",
                "• Add contacts before an emergency — not during!",
                "• Test SOS with a trusted contact before relying on it",
                "• Keep mobile data or WiFi ON for Nearby Places feature",
                "• Core SOS features (SMS, calls, GPS, shake, voice) work fully offline!"
            )
        }
        val tipsTitle = when (selectedLang) {
            HelpLanguage.HINDI   -> "महत्वपूर्ण सुझाव"
            HelpLanguage.MARATHI -> "महत्त्वाच्या टिप्स"
            else                 -> "Pro Tips"
        }

        // ── Accessibility Service Card ─────────────────────
        val accessibilityEnabled = remember {
            try {
                val enabled = android.provider.Settings.Secure.getString(
                    context.contentResolver,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: ""
                enabled.contains("sosrescue/com.example.sosrescue.SosAccessibilityService", ignoreCase = true)
            } catch (e: Exception) { false }
        }

        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                    RoundedCornerShape(16.dp))
                .border(1.dp,
                    if (accessibilityEnabled) SuccessGreen.copy(0.4f) else ElectricBlue.copy(0.4f),
                    RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🔊", fontSize = 18.sp)
                    Column(Modifier.weight(1f)) {
                        Text("Volume Button SOS",
                            fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Press Volume Up 3× to trigger SOS on lock screen",
                            fontSize = 11.sp, color = TextSecondary)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (accessibilityEnabled) SuccessGreen.copy(0.15f) else AlertRed.copy(0.15f)
                    ) {
                        Text(
                            if (accessibilityEnabled) "✅ ON" else "❌ OFF",
                            fontSize = 11.sp,
                            color    = if (accessibilityEnabled) SuccessGreen else AlertRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                // Check overlay permission
                val overlayGranted = android.provider.Settings.canDrawOverlays(context)
                if (!overlayGranted) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AlertRed.copy(0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("⚠️ Auto-call needs overlay permission",
                                fontSize = 11.sp, color = AlertRed, fontWeight = FontWeight.Bold)
                            GlassButton(
                                onClick = {
                                    context.startActivity(android.content.Intent(
                                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        android.net.Uri.parse("package:${context.packageName}")
                                    ).apply { flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK })
                                },
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed.copy(0.15f))
                            ) {
                                Text("Grant Overlay Permission →",
                                    fontSize = 11.sp, color = AlertRed)
                            }
                        }
                    }
                } else {
                    Text("✅ Overlay permission granted — auto-call will work",
                        fontSize = 11.sp, color = SuccessGreen)
                }

                if (!accessibilityEnabled) {
                    GlassButton(
                        onClick = {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
                                ).apply { flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape    = RoundedCornerShape(10.dp),
                        colors   = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue.copy(0.15f))
                    ) {
                        Text("Enable in Accessibility Settings →",
                            fontSize = 12.sp, color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Settings → Accessibility → Installed Services → SOS Rescue → Turn ON",
                        fontSize = 10.sp, color = TextMuted)
                } else {
                    Text("✅ Press Volume Up 3× quickly → SOS triggers even on lock screen!",
                        fontSize = 11.sp, color = SuccessGreen)
                    Spacer(Modifier.height(6.dp))
                    // Test button — triggers a test vibration to confirm service is alive
                    GlassButton(
                        onClick = {
                            try {
                                val vib = context.getSystemService(android.os.Vibrator::class.java)
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    vib?.vibrate(android.os.VibrationEffect.createWaveform(
                                        longArrayOf(0, 200, 100, 200, 100, 200), -1))
                                } else {
                                    @Suppress("DEPRECATION")
                                    vib?.vibrate(longArrayOf(0, 200, 100, 200, 100, 200), -1)
                                }
                                android.widget.Toast.makeText(context,
                                    "✅ Service alive! Now try Vol+ x3", android.widget.Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context,
                                    "❌ Service not responding", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape    = RoundedCornerShape(10.dp),
                        colors   = ButtonDefaults.buttonColors(containerColor = SuccessGreen.copy(0.15f))
                    ) {
                        Text("🧪 Test Service (vibrate)", fontSize = 11.sp, color = SuccessGreen)
                    }
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                    RoundedCornerShape(16.dp))
                .border(1.dp, WarnAmber.copy(0.3f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⚡", fontSize = 18.sp)
                    Text(tipsTitle, fontSize = 14.sp,
                        color = WarnAmber, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = BorderColor)
                tips.forEach { tip -> TipRow(tip) }
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
fun HelpStepCard(step: HelpStep, stepNumber: Int, lang: HelpLanguage = HelpLanguage.ENGLISH) {
    val title = when (lang) {
        HelpLanguage.HINDI   -> step.titleHi.ifBlank { step.title }
        HelpLanguage.MARATHI -> step.titleMr.ifBlank { step.title }
        else                 -> step.title
    }
    val desc = when (lang) {
        HelpLanguage.HINDI   -> step.descHi.ifBlank { step.desc }
        HelpLanguage.MARATHI -> step.descMr.ifBlank { step.desc }
        else                 -> step.desc
    }

    Box(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp))
            .border(1.dp, step.color.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(46.dp)
                        .background(step.color.copy(0.1f), CircleShape)
                        .border(1.dp, step.color.copy(0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(step.icon, fontSize = 20.sp) }
                Spacer(Modifier.height(4.dp))
                Text("$stepNumber", fontSize = 9.sp, color = step.color,
                    fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp,
                    color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(desc, fontSize = 11.sp,
                    color = TextSecondary, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
fun TipRow(text: String) {
    Text(text, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)
}
