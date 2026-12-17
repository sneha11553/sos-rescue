package com.example.sosrescue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.sosrescue.ui.theme.SOSRescueTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Clear stale SOS state on fresh app start
        if (!LiveTrackingService.isRunning) {
            LiveTrackingService.sosActive = false
            getSharedPreferences("sos_state", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("sos_active", false).apply()
        }

        // Allow app and calls to show on lock screen
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        // Register phone account for background calling
        SosPhoneAccount.register(this)
        // Initialise offline SQLite emergency database (idempotent — safe to call multiple times)
        EmergencyDatabase.init(this)
        // Start watchdog — keeps shake + volume services alive forever
        try { WatchdogService.start(this) } catch (e: Exception) { e.printStackTrace() }
        try { ShakeService.start(this) } catch (e: Exception) { e.printStackTrace() }
        setContent {
            SOSRescueTheme(darkTheme = false) {
                MainApp()
            }
        }
    }

}

enum class BottomScreen { HOME, CONTACTS, MAP }
enum class DrawerScreen  { HISTORY, SAFETY, NEARBY, SETTINGS, PRIVACY, ABOUT, NOTES, FEEDBACK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp() {
    val context      = LocalContext.current
    LaunchedEffect(Unit) { ThemeManager.load(context) }

    var bottomScreen by remember { mutableStateOf(BottomScreen.HOME) }
    var drawerScreen by remember { mutableStateOf<DrawerScreen?>(null) }
    val drawerState  = rememberDrawerState(DrawerValue.Closed)
    val scope        = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MidnightNavy,
                drawerShape          = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier             = Modifier.width(300.dp)
            ) {
                AppDrawerContent(
                    currentScreen = drawerScreen,
                    onNavigate    = { screen ->
                        drawerScreen = screen
                        scope.launch { drawerState.close() }
                    },
                    onClose = { scope.launch { drawerState.close() } }
                )
            }
        }
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(
                    containerColor = MidnightNavy,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = bottomScreen == BottomScreen.HOME && drawerScreen == null,
                        onClick  = { bottomScreen = BottomScreen.HOME; drawerScreen = null },
                        icon     = { Text("🏠", fontSize = 22.sp) },
                        label    = { Text("Home", fontSize = 10.sp) },
                        colors   = appNavBarColors()
                    )
                    NavigationBarItem(
                        selected = bottomScreen == BottomScreen.CONTACTS && drawerScreen == null,
                        onClick  = { bottomScreen = BottomScreen.CONTACTS; drawerScreen = null },
                        icon     = { Text("👥", fontSize = 22.sp) },
                        label    = { Text("Contacts", fontSize = 10.sp) },
                        colors   = appNavBarColors()
                    )
                    NavigationBarItem(
                        selected = bottomScreen == BottomScreen.MAP && drawerScreen == null,
                        onClick  = { bottomScreen = BottomScreen.MAP; drawerScreen = null },
                        icon     = { Text("🗺️", fontSize = 22.sp) },
                        label    = { Text("Map", fontSize = 10.sp) },
                        colors   = appNavBarColors()
                    )
                    NavigationBarItem(
                        selected = drawerScreen != null,
                        onClick  = { scope.launch { drawerState.open() } },
                        icon     = { Text("☰", fontSize = 22.sp) },
                        label    = { Text("More", fontSize = 10.sp) },
                        colors   = appNavBarColors()
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier
                .padding(padding)
                .fillMaxSize()) {
                when {
                    drawerScreen == DrawerScreen.HISTORY  -> SosHistoryScreen()
                    drawerScreen == DrawerScreen.SAFETY   -> WomenSafetyScreen()
                    drawerScreen == DrawerScreen.NEARBY   -> NearbyScreen()
                    drawerScreen == DrawerScreen.SETTINGS -> SettingsScreen()
                    drawerScreen == DrawerScreen.PRIVACY  -> PrivacyPolicyScreen()
                    drawerScreen == DrawerScreen.ABOUT    -> AboutScreen()
                    drawerScreen == DrawerScreen.NOTES    -> EmergencyNotesScreen()
                    drawerScreen == DrawerScreen.FEEDBACK -> FeedbackScreen()
                    bottomScreen == BottomScreen.HOME     -> HomeScreen()
                    bottomScreen == BottomScreen.CONTACTS -> ContactsScreen()
                    bottomScreen == BottomScreen.MAP      -> MapScreen()
                }
            }
        }
    }
}

@Composable
fun appNavBarColors() = NavigationBarItemDefaults.colors(
    selectedIconColor   = ElectricBlue,
    selectedTextColor   = ElectricBlue,
    unselectedIconColor = TextMuted,
    unselectedTextColor = TextMuted,
    indicatorColor      = ElectricBlue.copy(alpha = 0.15f)
)

@Composable
fun AppDrawerContent(
    currentScreen: DrawerScreen?,
    onNavigate:    (DrawerScreen) -> Unit,
    onClose:       () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, MidnightBg)))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 48.dp)
    ) {
        // ── Branding ──────────────────────────────────────
        Column(Modifier.padding(horizontal = 24.dp)) {
            Box(
                modifier = Modifier.size(56.dp)
                    .background(AlertRed.copy(0.15f), CircleShape)
                    .border(1.dp, AlertRed.copy(0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("🆘", fontSize = 26.sp) }
            Spacer(Modifier.height(12.dp))
            Text("SOS Rescue", fontSize = 22.sp,
                color = TextPrimary, fontWeight = FontWeight.ExtraBold)
            Text("Emergency Response App", fontSize = 11.sp, color = TextMuted)
        }

        Spacer(Modifier.height(32.dp))
        Divider(color = BorderColor, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))

        Text("FEATURES", fontSize = 9.sp, color = TextMuted,
            fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

        AppDrawerItem("📋", "SOS History",     "View past emergency events",       AlertRed,              currentScreen == DrawerScreen.HISTORY)  { onNavigate(DrawerScreen.HISTORY) }
        AppDrawerItem("🛡️", "Women's Safety",  "Helplines & emergency numbers",    Color(0xFFFF6B9D),     currentScreen == DrawerScreen.SAFETY)   { onNavigate(DrawerScreen.SAFETY) }
        AppDrawerItem("📍", "Nearby Places",   "Hospitals, police & pharmacy",     ElectricBlue,          currentScreen == DrawerScreen.NEARBY)   { onNavigate(DrawerScreen.NEARBY) }
        AppDrawerItem("🩺", "Medical ID",       "Blood group, allergies & doctor",  AlertRed,              currentScreen == DrawerScreen.NOTES)    { onNavigate(DrawerScreen.NOTES) }

        Spacer(Modifier.height(8.dp))
        Divider(color = BorderColor, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(8.dp))

        Text("PREFERENCES", fontSize = 9.sp, color = TextMuted,
            fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

        AppDrawerItem("⚙️", "Settings & Help", "Support, guide & app info",        WarnAmber,             currentScreen == DrawerScreen.SETTINGS) { onNavigate(DrawerScreen.SETTINGS) }
        AppDrawerItem("🔒", "Privacy Policy",  "How we handle your data",          TextSecondary,         currentScreen == DrawerScreen.PRIVACY)   { onNavigate(DrawerScreen.PRIVACY) }
        AppDrawerItem("ℹ️",  "About",           "App info, version & features",     ElectricBlue,          currentScreen == DrawerScreen.ABOUT)    { onNavigate(DrawerScreen.ABOUT) }
        AppDrawerItem("⭐", "Rate & Feedback",  "Share your experience with us",    WarnAmber,             currentScreen == DrawerScreen.FEEDBACK) { onNavigate(DrawerScreen.FEEDBACK) }

        Spacer(Modifier.height(32.dp))
        Divider(color = BorderColor, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))

        Text("Version 1.0 • Stay Safe", fontSize = 10.sp, color = TextMuted,
            modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun AppDrawerItem(
    icon:     String,
    label:    String,
    sub:      String,
    color:    Color,
    selected: Boolean,
    onClick:  () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) color.copy(alpha = 0.12f) else Color.Transparent)
            .border(1.dp,
                if (selected) color.copy(0.3f) else Color.Transparent,
                RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp)
                    .background(color.copy(0.1f), CircleShape)
                    .border(1.dp, color.copy(0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(icon, fontSize = 20.sp) }
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 14.sp,
                    color = if (selected) color else TextPrimary,
                    fontWeight = FontWeight.Bold)
                Text(sub, fontSize = 10.sp, color = TextMuted)
            }
            if (selected) {
                Box(Modifier.size(6.dp).background(color, CircleShape))
            }
        }
    }
}
