package com.example.sosrescue

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

fun saveContacts(context: Context, contacts: List<Contact>) {
    val prefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
    val arr   = JSONArray()
    contacts.forEach { c ->
        arr.put(JSONObject().apply {
            put("id", c.id); put("name", c.name)
            put("phone", c.phone); put("relation", c.relation)
        })
    }
    prefs.edit().putString("contacts", arr.toString()).apply()
}

fun loadContacts(context: Context): List<Contact> {
    val prefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
    val arr   = JSONArray(prefs.getString("contacts", "[]") ?: "[]")
    return (0 until arr.length()).map { i ->
        arr.getJSONObject(i).let {
            Contact(it.getInt("id"), it.getString("name"),
                it.getString("phone"), it.getString("relation"))
        }
    }
}

fun readPhoneContacts(context: Context): List<Contact> {
    val list   = mutableListOf<Contact>()
    val seen   = mutableSetOf<String>()

    val cursor = context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        ),
        null, null,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
    )

    cursor?.use { c ->
        val nameIdx  = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val phoneIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        var id = 1000
        while (c.moveToNext()) {
            val name  = c.getString(nameIdx)?.trim()  ?: continue
            val phone = c.getString(phoneIdx)?.trim() ?: continue

            // Skip contacts with no real name (just a number as name)
            if (name.isBlank() || phone.isBlank()) continue
            if (name.matches(Regex("^[+\\d\\s\\-()]+"))) continue // name looks like a number

            val cleanPhone = phone.replace(" ", "").replace("-", "")
            if (seen.add(cleanPhone))
                list.add(Contact(id++, name, phone, "Contact"))
        }
    }
    return list
}

@Composable
fun ContactsScreen() {
    val context = LocalContext.current
    var contacts       by remember { mutableStateOf(loadContacts(context)) }
    var showPicker     by remember { mutableStateOf(false) }
    var phoneContacts  by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var searchQuery    by remember { mutableStateOf("") }
    var hasContactPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }

    val contactPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        hasContactPerm = granted
        if (granted) { phoneContacts = readPhoneContacts(context); showPicker = true }
    }

    LaunchedEffect(contacts) { saveContacts(context, contacts) }

    fun openPicker() {
        if (hasContactPerm) { phoneContacts = readPhoneContacts(context); showPicker = true }
        else contactPermLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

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
                            color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                        Text("Contacts", fontSize = 30.sp,
                            color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp)
                    }
                    // Slots indicator
                    Box(
                        modifier = Modifier
                            .background(MidnightCard, RoundedCornerShape(12.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${contacts.size}/1", fontSize = 20.sp,
                                color = if (contacts.size >= 1) AlertRed else ElectricBlue,
                                fontWeight = FontWeight.ExtraBold)
                            Text("slots", fontSize = 9.sp, color = TextMuted)
                        }
                    }
                }
            }

            // ── Slot Progress ─────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(1) { i ->
                    Box(
                        modifier = Modifier.weight(1f).height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (i < contacts.size) ElectricBlue
                                else MidnightCard
                            )
                    )
                }
            }

            // ── Import Button ─────────────────────────────
            if (contacts.size < 1) {
                Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    GlassButton(
                        onClick = { openPicker() },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape  = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue.copy(alpha = 0.12f))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center) {
                            Text("＋", fontSize = 18.sp, color = ElectricBlue)
                            Spacer(Modifier.width(10.dp))
                            Text("Import from Contacts", fontSize = 13.sp,
                                color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Contact List ──────────────────────────────
            if (contacts.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("👥", fontSize = 48.sp)
                        Text("No contacts yet", fontSize = 16.sp,
                            color = TextSecondary, fontWeight = FontWeight.SemiBold)
                        Text("Add 1 emergency contact",
                            fontSize = 12.sp, color = TextMuted)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(contacts, key = { it.id }) { contact ->
                        MidnightContactCard(
                            contact = contact,
                            index   = contacts.indexOf(contact) + 1,
                            onDelete = { contacts = contacts.filter { it.id != contact.id } }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // ── Contact Picker Dialog ─────────────────────────────
    if (showPicker) {
        MidnightContactPicker(
            phoneContacts  = phoneContacts,
            savedContacts  = contacts,
            searchQuery    = searchQuery,
            onSearchChange = { searchQuery = it },
            onSelect = { selected ->
                if (contacts.size < 1 && contacts.none { it.phone == selected.phone }) {
                    val newId = (contacts.maxOfOrNull { it.id } ?: 0) + 1
                    contacts  = contacts + selected.copy(id = newId)
                }
                showPicker = false; searchQuery = ""
            },
            onDismiss = { showPicker = false; searchQuery = "" }
        )
    }
}

@Composable
fun MidnightContactCard(contact: Contact, index: Int, onDelete: () -> Unit) {
    var showConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar
            Box(
                modifier = Modifier.size(48.dp)
                    .background(ElectricBlue.copy(alpha = 0.12f), CircleShape)
                    .border(1.dp, ElectricBlue.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(contact.name.first().uppercaseChar().toString(),
                    fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = ElectricBlue)
            }

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(contact.name, fontSize = 15.sp,
                        color = TextPrimary, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(6.dp),
                        color = ElectricBlue.copy(alpha = 0.1f)) {
                        Text("#$index", fontSize = 9.sp, color = ElectricBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(contact.phone, fontSize = 11.sp, color = TextSecondary)
            }

            GlassIconButton(onClick = { showConfirm = true }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete",
                    tint = TextMuted, modifier = Modifier.size(20.dp))
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor   = MidnightCard,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Remove Contact?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text  = { Text("${contact.name} will be removed from your emergency list.",
                color = TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                GlassButton(onClick = { showConfirm = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape  = RoundedCornerShape(10.dp)) {
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                GlassTextButton(onClick = { showConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun MidnightContactPicker(
    phoneContacts: List<Contact>, savedContacts: List<Contact>,
    searchQuery: String, onSearchChange: (String) -> Unit,
    onSelect: (Contact) -> Unit, onDismiss: () -> Unit
) {
    val filtered = phoneContacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor   = MidnightCard,
        shape            = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text("Add Contact", color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery, onValueChange = onSearchChange,
                    placeholder = { Text("Search name or number...",
                        color = TextMuted, fontSize = 12.sp) },
                    modifier   = Modifier.fillMaxWidth(),
                    shape      = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors     = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = ElectricBlue,
                        unfocusedBorderColor = BorderColor,
                        focusedTextColor     = TextPrimary,
                        unfocusedTextColor   = TextSecondary
                    )
                )
            }
        },
        text = {
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(80.dp), Alignment.Center) {
                    Text("No contacts found", color = TextMuted, fontSize = 12.sp)
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { contact ->
                        val added = savedContacts.any { it.phone == contact.phone }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (added) MidnightBg else MidnightCardHigh,
                                    RoundedCornerShape(12.dp))
                                .border(1.dp,
                                    if (added) BorderColor else ElectricBlue.copy(0.25f),
                                    RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(38.dp)
                                    .background(ElectricBlue.copy(if (added) 0.05f else 0.12f), CircleShape)
                                    .border(1.dp, ElectricBlue.copy(if (added) 0.1f else 0.3f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(contact.name.first().uppercaseChar().toString(),
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = if (added) TextMuted else ElectricBlue)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(contact.name, fontSize = 13.sp,
                                    color = if (added) TextMuted else TextPrimary,
                                    fontWeight = FontWeight.SemiBold)
                                Text(contact.phone, fontSize = 10.sp, color = TextMuted)
                            }
                            if (added) {
                                Surface(shape = RoundedCornerShape(8.dp),
                                    color = SuccessGreen.copy(0.1f)) {
                                    Text("Added", fontSize = 9.sp, color = SuccessGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            } else {
                                GlassButton(onClick = { onSelect(contact) },
                                    shape  = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricBlue.copy(0.15f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Add", fontSize = 11.sp,
                                        color = ElectricBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            GlassTextButton(onClick = onDismiss) {
                Text("Close", color = TextSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}