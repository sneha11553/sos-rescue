package com.example.sosrescue

import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.core.content.ContextCompat

data class HelplineNumber(
    val name:        String,
    val number:      String,
    val description: String,
    val category:    String,
    val available:   String,
    val color:       Color
)

val womenHelplines = listOf(
    HelplineNumber(
        name        = "Women Helpline",
        number      = "1091",
        description = "All India police women helpline for immediate help",
        category    = "EMERGENCY",
        available   = "24×7",
        color       = Color(0xFFFF1744)
    ),
    HelplineNumber(
        name        = "Domestic Abuse Helpline",
        number      = "181",
        description = "Women in distress — domestic violence support",
        category    = "EMERGENCY",
        available   = "24×7",
        color       = Color(0xFFFF1744)
    ),
    HelplineNumber(
        name        = "Emergency (ERSS)",
        number      = "112",
        description = "Pan-India emergency response — police, ambulance, fire",
        category    = "EMERGENCY",
        available   = "24×7",
        color       = Color(0xFFFF1744)
    ),
    HelplineNumber(
        name        = "NCW Helpline",
        number      = "7827170170",
        description = "National Commission for Women — violence & harassment",
        category    = "NATIONAL",
        available   = "24×7",
        color       = Color(0xFF2979FF)
    ),
    HelplineNumber(
        name        = "NCW Toll Free",
        number      = "14490",
        description = "National Commission for Women toll-free helpline",
        category    = "NATIONAL",
        available   = "24×7",
        color       = Color(0xFF2979FF)
    ),
    HelplineNumber(
        name        = "Cyber Crime",
        number      = "1930",
        description = "Report cyber crime, online harassment & blackmail",
        category    = "CYBER",
        available   = "24×7",
        color       = Color(0xFF00E5AA)
    ),
    HelplineNumber(
        name        = "Child Helpline",
        number      = "1098",
        description = "CHILDLINE — children in need of care & protection",
        category    = "CHILDREN",
        available   = "24×7",
        color       = Color(0xFFFFAB00)
    ),
    HelplineNumber(
        name        = "Mumbai Women Helpline",
        number      = "022-22633333",
        description = "Mumbai Police women helpline",
        category    = "MAHARASHTRA",
        available   = "24×7",
        color       = Color(0xFFCC44FF)
    ),
    HelplineNumber(
        name        = "Maharashtra Women Helpline",
        number      = "1298",
        description = "Maharashtra state women in distress helpline",
        category    = "MAHARASHTRA",
        available   = "24×7",
        color       = Color(0xFFCC44FF)
    ),
    HelplineNumber(
        name        = "iCall (Mental Health)",
        number      = "9152987821",
        description = "TISS psychological support & counselling for women",
        category    = "MENTAL HEALTH",
        available   = "Mon–Sat 8am–10pm",
        color       = Color(0xFF00B8D4)
    )
)

val categoryOrder = listOf("EMERGENCY", "NATIONAL", "MAHARASHTRA", "CYBER", "CHILDREN", "MENTAL HEALTH")

@Composable
fun WomenSafetyScreen() {
    val context = LocalContext.current

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }

    fun makeCall(number: String) {
        val clean = number.replace(" ", "").replace("-", "")
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean"))
                .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } else {
            callPermLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    val grouped = categoryOrder.associateWith { cat ->
        womenHelplines.filter { it.category == cat }
    }

    Box(
        modifier = Modifier.fillMaxSize()
            .background(MidnightBg)
    ) {
        LazyColumn(
            modifier       = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // ── Header ────────────────────────────────────
            item {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(MidnightNavy)
                        .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 20.dp)
                ) {
                    Column {
                        Text("Women's", fontSize = 13.sp,
                            color = Color(0xFFFF6B9D), fontWeight = FontWeight.SemiBold)
                        Text("Safety Helplines", fontSize = 28.sp,
                            color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Tap any number to call instantly",
                            fontSize = 11.sp, color = TextMuted)
                    }
                }
            }

            // ── Banner ────────────────────────────────────
            item {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(
                                Color(0xFFFF1744).copy(alpha = 0.12f),
                                Color(0xFFFF6B9D).copy(alpha = 0.08f)
                            )), RoundedCornerShape(14.dp)
                        )
                        .border(1.dp, Color(0xFFFF1744).copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("🆘", fontSize = 28.sp)
                        Column {
                            Text("In immediate danger?", fontSize = 13.sp,
                                color = Color(0xFFFF6B9D), fontWeight = FontWeight.Bold)
                            Text("Call 112 (ERSS) or 1091 (Women Helpline) right away",
                                fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                }
            }

            // ── Categories ────────────────────────────────
            grouped.forEach { (category, numbers) ->
                if (numbers.isEmpty()) return@forEach

                item {
                    val catColor = numbers.first().color
                    Row(
                        modifier = Modifier
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(3.dp).height(16.dp)
                            .background(catColor, RoundedCornerShape(2.dp)))
                        Text(category, fontSize = 10.sp,
                            color = catColor, fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp)
                        Box(Modifier.weight(1f).height(1.dp).background(catColor.copy(0.2f)))
                    }
                }

                items(numbers) { helpline ->
                    HelplineCard(helpline = helpline, onCall = { makeCall(helpline.number) })
                }
            }
        }
    }
}

@Composable
fun HelplineCard(helpline: HelplineNumber, onCall: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, helpline.color.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Color dot
            Box(
                modifier = Modifier.size(46.dp)
                    .background(helpline.color.copy(alpha = 0.1f), CircleShape)
                    .border(1.dp, helpline.color.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when(helpline.category) {
                        "EMERGENCY"    -> "🚨"
                        "NATIONAL"     -> "🏛️"
                        "CYBER"        -> "💻"
                        "CHILDREN"     -> "👶"
                        "MAHARASHTRA"  -> "🏙️"
                        "MENTAL HEALTH"-> "💙"
                        else           -> "📞"
                    }, fontSize = 20.sp
                )
            }

            Column(Modifier.weight(1f)) {
                Text(helpline.name, fontSize = 14.sp,
                    color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(helpline.description, fontSize = 10.sp,
                    color = TextSecondary, lineHeight = 14.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(4.dp),
                        color = helpline.color.copy(alpha = 0.1f)) {
                        Text(helpline.available, fontSize = 8.sp,
                            color = helpline.color, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            // Call button
            GlassButton(
                onClick  = onCall,
                shape    = RoundedCornerShape(12.dp),
                colors   = ButtonDefaults.buttonColors(
                    containerColor = helpline.color.copy(alpha = 0.15f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📞", fontSize = 14.sp)
                    Text(helpline.number, fontSize = 10.sp,
                        color = helpline.color, fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}