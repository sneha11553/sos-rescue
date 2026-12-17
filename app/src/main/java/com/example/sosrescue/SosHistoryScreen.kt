package com.example.sosrescue

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

// ── SOS Event Data Class ──────────────────────────────────
data class SosEvent(
    val id:        String,
    val timestamp: Long,
    val latitude:  Double,
    val longitude: Double,
    val address:   String,
    val contacts:  Int,
    val trigger:   String  // "BUTTON" or "SHAKE"
)

// ── Persistence ───────────────────────────────────────────
fun saveSosEvent(context: Context, event: SosEvent) {
    val prefs   = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
    val existing = JSONArray(prefs.getString("sos_history", "[]") ?: "[]")
    val obj = JSONObject().apply {
        put("id",        event.id)
        put("timestamp", event.timestamp)
        put("latitude",  event.latitude)
        put("longitude", event.longitude)
        put("address",   event.address)
        put("contacts",  event.contacts)
        put("trigger",   event.trigger)
    }
    // Insert at beginning so newest is first
    val updated = JSONArray()
    updated.put(obj)
    for (i in 0 until minOf(existing.length(), 49)) updated.put(existing.getJSONObject(i))
    prefs.edit().putString("sos_history", updated.toString()).apply()
}

fun loadSosHistory(context: Context): List<SosEvent> {
    val prefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
    val arr   = JSONArray(prefs.getString("sos_history", "[]") ?: "[]")
    return (0 until arr.length()).map { i ->
        arr.getJSONObject(i).let {
            SosEvent(
                id        = it.getString("id"),
                timestamp = it.getLong("timestamp"),
                latitude  = it.getDouble("latitude"),
                longitude = it.getDouble("longitude"),
                address   = it.getString("address"),
                contacts  = it.getInt("contacts"),
                trigger   = it.optString("trigger", "BUTTON")
            )
        }
    }
}

fun clearSosHistory(context: Context) {
    context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        .edit().remove("sos_history").apply()
}

// ── History Screen ────────────────────────────────────────
@Composable
fun SosHistoryScreen() {
    val context = LocalContext.current
    var history     by remember { mutableStateOf(loadSosHistory(context)) }
    var showClearDlg by remember { mutableStateOf(false) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("Emergency", fontSize = 13.sp,
                            color = AlertRed, fontWeight = FontWeight.SemiBold)
                        Text("SOS History", fontSize = 30.sp,
                            color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp)
                    }
                    // Count badge
                    Box(
                        modifier = Modifier
                            .background(MidnightCard, RoundedCornerShape(12.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${history.size}", fontSize = 20.sp,
                                color = AlertRed, fontWeight = FontWeight.ExtraBold)
                            Text("events", fontSize = 9.sp, color = TextMuted)
                        }
                    }
                }
            }

            // ── Clear Button ──────────────────────────────
            if (history.isNotEmpty()) {
                GlassTextButton(
                    onClick  = { showClearDlg = true },
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 16.dp, top = 4.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null,
                        tint = TextMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear all", fontSize = 11.sp, color = TextMuted)
                }
            }

            // ── List ──────────────────────────────────────
            if (history.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("🛡️", fontSize = 52.sp)
                        Text("No SOS events yet", fontSize = 16.sp,
                            color = TextSecondary, fontWeight = FontWeight.SemiBold)
                        Text("Stay safe — your history will appear here",
                            fontSize = 12.sp, color = TextMuted, textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(history, key = { _, e -> e.id }) { index, event ->
                        SosEventCard(
                            event    = event,
                            isLatest = index == 0,
                            onDelete = {
                                val prefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                                val arr   = JSONArray(prefs.getString("sos_history", "[]") ?: "[]")
                                val updated = JSONArray()
                                for (i in 0 until arr.length())
                                    if (arr.getJSONObject(i).getString("id") != event.id)
                                        updated.put(arr.getJSONObject(i))
                                prefs.edit().putString("sos_history", updated.toString()).apply()
                                history = loadSosHistory(context)
                            }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // ── Clear All Dialog ──────────────────────────────────
    if (showClearDlg) {
        AlertDialog(
            onDismissRequest = { showClearDlg = false },
            containerColor   = MidnightCard,
            shape            = RoundedCornerShape(20.dp),
            title  = { Text("Clear History?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text   = { Text("All ${history.size} SOS events will be permanently deleted.",
                color = TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                GlassButton(onClick = {
                    clearSosHistory(context)
                    history = emptyList()
                    showClearDlg = false
                }, colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape = RoundedCornerShape(10.dp)) {
                    Text("Clear All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                GlassTextButton(onClick = { showClearDlg = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun SosEventCard(event: SosEvent, isLatest: Boolean, onDelete: () -> Unit) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val date    = Date(event.timestamp)

    var showDelete by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(
                1.dp,
                if (isLatest) AlertRed.copy(alpha = 0.5f) else BorderColor,
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(Modifier.padding(16.dp)) {

            // Top row — date + trigger badge + delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Red dot
                    Box(Modifier.size(8.dp).background(
                        if (isLatest) AlertRed else TextMuted, CircleShape))
                    Text(dateFmt.format(date), fontSize = 12.sp,
                        color = TextSecondary, fontWeight = FontWeight.SemiBold)
                    if (isLatest) {
                        Surface(shape = RoundedCornerShape(6.dp),
                            color = AlertRed.copy(alpha = 0.12f)) {
                            Text("LATEST", fontSize = 8.sp, color = AlertRed,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Trigger badge
                    Surface(shape = RoundedCornerShape(6.dp),
                        color = if (event.trigger == "SHAKE")
                            WarnAmber.copy(0.12f) else ElectricBlue.copy(0.12f)) {
                        Text(
                            if (event.trigger == "SHAKE") "⚡ SHAKE" else "👆 BUTTON",
                            fontSize = 8.sp,
                            color = if (event.trigger == "SHAKE") WarnAmber else ElectricBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    GlassIconButton(onClick = { showDelete = true },
                        modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = null,
                            tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Time
            Text(timeFmt.format(date), fontSize = 28.sp,
                color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp)

            Spacer(Modifier.height(12.dp))
            Divider(color = BorderColor, thickness = 1.dp)
            Spacer(Modifier.height(12.dp))

            // Stats row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryStat("📍", "Location",
                    "%.4f°, %.4f°".format(event.latitude, event.longitude),
                    ElectricBlue, Modifier.weight(1f))
                HistoryStat("👥", "Notified",
                    "${event.contacts} contact${if (event.contacts != 1) "s" else ""}",
                    SuccessGreen, Modifier.weight(1f))
            }

            Spacer(Modifier.height(8.dp))

            // Maps link row
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(TextMuted))
                Text("maps.google.com/?q=${event.latitude},${event.longitude}",
                    fontSize = 9.sp, color = TextMuted,
                    maxLines = 1)
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor   = MidnightCard,
            shape            = RoundedCornerShape(20.dp),
            title  = { Text("Delete Event?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text   = { Text("This SOS event from ${dateFmt.format(date)} will be deleted.",
                color = TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                GlassButton(onClick = { showDelete = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape  = RoundedCornerShape(10.dp)) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                GlassTextButton(onClick = { showDelete = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun HistoryStat(
    icon: String, label: String, value: String,
    color: Color, modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MidnightBg, RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(icon, fontSize = 10.sp)
                Text(label, fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(3.dp))
            Text(value, fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
        }
    }
}