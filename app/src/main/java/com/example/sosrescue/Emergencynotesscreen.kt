package com.example.sosrescue

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

// ── Data ──────────────────────────────────────────────────
data class EmergencyNotes(
    val name:          String = "",
    val age:           String = "",
    val bloodGroup:    String = "",
    val allergies:     String = "",
    val medications:   String = "",
    val conditions:    String = "",
    val doctorName:    String = "",
    val doctorPhone:   String = "",
    val emergencyInfo: String = ""
)

fun saveEmergencyNotes(context: Context, notes: EmergencyNotes) {
    val obj = JSONObject().apply {
        put("name",          notes.name)
        put("age",           notes.age)
        put("bloodGroup",    notes.bloodGroup)
        put("allergies",     notes.allergies)
        put("medications",   notes.medications)
        put("conditions",    notes.conditions)
        put("doctorName",    notes.doctorName)
        put("doctorPhone",   notes.doctorPhone)
        put("emergencyInfo", notes.emergencyInfo)
    }
    context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        .edit().putString("emergency_notes", obj.toString()).apply()
}

fun loadEmergencyNotes(context: Context): EmergencyNotes {
    val str = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        .getString("emergency_notes", null) ?: return EmergencyNotes()
    return try {
        val obj = JSONObject(str)
        EmergencyNotes(
            name          = obj.optString("name"),
            age           = obj.optString("age"),
            bloodGroup    = obj.optString("bloodGroup"),
            allergies     = obj.optString("allergies"),
            medications   = obj.optString("medications"),
            conditions    = obj.optString("conditions"),
            doctorName    = obj.optString("doctorName"),
            doctorPhone   = obj.optString("doctorPhone"),
            emergencyInfo = obj.optString("emergencyInfo")
        )
    } catch (e: Exception) { EmergencyNotes() }
}

// ── Screen ────────────────────────────────────────────────
@Composable
fun EmergencyNotesScreen() {
    val context = LocalContext.current
    var notes           by remember { mutableStateOf(loadEmergencyNotes(context)) }
    var editing         by remember { mutableStateOf(false) }
    var saved           by remember { mutableStateOf(false) }
    var lockScreenOn    by remember { mutableStateOf(MedicalIdLockScreenService.isEnabled(context)) }

    // Draft state for editing
    var draftName          by remember { mutableStateOf(notes.name) }
    var draftAge           by remember { mutableStateOf(notes.age) }
    var draftBloodGroup    by remember { mutableStateOf(notes.bloodGroup) }
    var draftAllergies     by remember { mutableStateOf(notes.allergies) }
    var draftMedications   by remember { mutableStateOf(notes.medications) }
    var draftConditions    by remember { mutableStateOf(notes.conditions) }
    var draftDoctorName    by remember { mutableStateOf(notes.doctorName) }
    var draftDoctorPhone   by remember { mutableStateOf(notes.doctorPhone) }
    var draftEmergencyInfo by remember { mutableStateOf(notes.emergencyInfo) }

    fun startEdit() {
        draftName          = notes.name
        draftAge           = notes.age
        draftBloodGroup    = notes.bloodGroup
        draftAllergies     = notes.allergies
        draftMedications   = notes.medications
        draftConditions    = notes.conditions
        draftDoctorName    = notes.doctorName
        draftDoctorPhone   = notes.doctorPhone
        draftEmergencyInfo = notes.emergencyInfo
        editing = true
    }

    fun saveEdit() {
        notes = EmergencyNotes(
            name          = draftName,
            age           = draftAge,
            bloodGroup    = draftBloodGroup,
            allergies     = draftAllergies,
            medications   = draftMedications,
            conditions    = draftConditions,
            doctorName    = draftDoctorName,
            doctorPhone   = draftDoctorPhone,
            emergencyInfo = draftEmergencyInfo
        )
        saveEmergencyNotes(context, notes)
        MedicalIdLockScreenService.refresh(context)  // update lock screen notification
        editing = false
        saved   = true
    }

    LaunchedEffect(saved) {
        if (saved) {
            kotlinx.coroutines.delay(2000)
            saved = false
        }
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
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Medical", fontSize = 13.sp,
                                color = AlertRed, fontWeight = FontWeight.SemiBold)
                            Text("Medical ID", fontSize = 26.sp,
                                color = TextPrimary, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp)
                        }
                        if (!editing) {
                            GlassButton(
                                onClick = { startEdit() },
                                shape   = RoundedCornerShape(12.dp),
                                colors  = ButtonDefaults.buttonColors(
                                    containerColor = ElectricBlue.copy(0.15f)),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text("✏️  Edit", fontSize = 12.sp,
                                    color = ElectricBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    // Cancel + Save on their own full row when editing
                    if (editing) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassTextButton(onClick = { editing = false }) {
                                Text("Cancel", color = TextMuted,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(8.dp))
                            GlassButton(
                                onClick = { saveEdit() },
                                shape   = RoundedCornerShape(12.dp),
                                colors  = ButtonDefaults.buttonColors(
                                    containerColor = SuccessGreen.copy(0.2f)),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text("✓  Save", fontSize = 13.sp,
                                    color = SuccessGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                // Saved banner
                if (saved) {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .background(SuccessGreen.copy(0.12f), RoundedCornerShape(12.dp))
                            .border(1.dp, SuccessGreen.copy(0.4f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("✅", fontSize = 18.sp)
                            Text("Medical ID saved successfully!",
                                fontSize = 12.sp, color = SuccessGreen,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Info banner
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(ElectricBlue.copy(0.08f), RoundedCornerShape(14.dp))
                        .border(1.dp, ElectricBlue.copy(0.25f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("🔒", fontSize = 22.sp)
                        Column {
                            Text("Stored Privately On Your Device", fontSize = 13.sp,
                                color = ElectricBlue, fontWeight = FontWeight.Bold)
                            Text("This info is only for your reference. It is never sent to anyone or shared anywhere.",
                                fontSize = 10.sp, color = TextSecondary, lineHeight = 15.sp)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // ── Personal Info ─────────────────────────
                NotesSectionHeader("👤", "Personal Information", ElectricBlue)
                Spacer(Modifier.height(10.dp))

                NotesCard {
                    if (editing) {
                        NoteField("Full Name", draftName, "Enter your full name") { draftName = it }
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteField("Age", draftAge, "Enter your age") { draftAge = it }
                    } else {
                        NoteRow("👤", "Full Name", notes.name.ifBlank { "Not set" }, ElectricBlue)
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteRow("🎂", "Age", notes.age.ifBlank { "Not set" }, ElectricBlue)
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Medical Info ──────────────────────────
                NotesSectionHeader("🩺", "Medical Information", AlertRed)
                Spacer(Modifier.height(10.dp))

                NotesCard {
                    if (editing) {
                        BloodGroupPicker(draftBloodGroup) { draftBloodGroup = it }
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteField("Allergies", draftAllergies, "e.g. Penicillin, Peanuts, Dust") { draftAllergies = it }
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteField("Current Medications", draftMedications, "e.g. Metformin 500mg, Aspirin") { draftMedications = it }
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteField("Medical Conditions", draftConditions, "e.g. Diabetes, Hypertension, Asthma") { draftConditions = it }
                    } else {
                        NoteRow("🩸", "Blood Group", notes.bloodGroup.ifBlank { "Not set" }, AlertRed)
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteRow("⚠️", "Allergies", notes.allergies.ifBlank { "None" }, WarnAmber)
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteRow("💊", "Medications", notes.medications.ifBlank { "None" }, Color(0xFFCC44FF))
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteRow("🫀", "Conditions", notes.conditions.ifBlank { "None" }, Color(0xFFFF6B2D))
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Doctor Info ───────────────────────────
                NotesSectionHeader("👨‍⚕️", "Doctor Information", SuccessGreen)
                Spacer(Modifier.height(10.dp))

                NotesCard {
                    if (editing) {
                        NoteField("Doctor Name", draftDoctorName, "Dr. full name") { draftDoctorName = it }
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteField("Doctor Phone", draftDoctorPhone, "Doctor's contact number") { draftDoctorPhone = it }
                    } else {
                        NoteRow("👨‍⚕️", "Doctor Name",  notes.doctorName.ifBlank  { "Not set" }, SuccessGreen)
                        Divider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                        NoteRow("📞", "Doctor Phone", notes.doctorPhone.ifBlank { "Not set" }, SuccessGreen)
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Extra Info ────────────────────────────
                NotesSectionHeader("📝", "Additional Notes", TextSecondary)
                Spacer(Modifier.height(10.dp))

                NotesCard {
                    if (editing) {
                        OutlinedTextField(
                            value       = draftEmergencyInfo,
                            onValueChange = { draftEmergencyInfo = it },
                            placeholder = { Text("Any other important info for first responders...",
                                color = TextMuted, fontSize = 12.sp) },
                            modifier    = Modifier.fillMaxWidth(),
                            minLines    = 3,
                            colors      = noteFieldColors(),
                            shape       = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences)
                        )
                    } else {
                        Text(
                            notes.emergencyInfo.ifBlank { "No additional notes" },
                            fontSize = 13.sp, color = TextSecondary, lineHeight = 18.sp
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Lock Screen Toggle ────────────────────
                NotesSectionHeader("🔒", "Lock Screen Visibility", ElectricBlue)
                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(
                            if (lockScreenOn)
                                Brush.verticalGradient(listOf(
                                    ElectricBlue.copy(0.12f), ElectricBlue.copy(0.06f)))
                            else
                                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                            RoundedCornerShape(16.dp)
                        )
                        .border(
                            1.dp,
                            if (lockScreenOn) ElectricBlue.copy(0.4f) else BorderColor,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            if (lockScreenOn) ElectricBlue.copy(0.2f)
                                            else MidnightBg,
                                            CircleShape
                                        )
                                        .border(1.dp,
                                            if (lockScreenOn) ElectricBlue.copy(0.5f)
                                            else BorderColor,
                                            CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Text("🔒", fontSize = 18.sp) }
                                Column {
                                    Text(
                                        "Show on Lock Screen",
                                        fontSize = 14.sp,
                                        color = if (lockScreenOn) ElectricBlue else TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (lockScreenOn) "Visible to paramedics without unlocking"
                                        else "Tap to enable for emergency responders",
                                        fontSize = 10.sp,
                                        color = if (lockScreenOn) ElectricBlue.copy(0.7f) else TextMuted
                                    )
                                }
                            }
                            Switch(
                                checked = lockScreenOn,
                                onCheckedChange = { on ->
                                    lockScreenOn = on
                                    if (on) MedicalIdLockScreenService.enable(context)
                                    else    MedicalIdLockScreenService.disable(context)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor   = ElectricBlue,
                                    checkedTrackColor   = ElectricBlue.copy(0.3f),
                                    uncheckedThumbColor = TextMuted,
                                    uncheckedTrackColor = BorderColor
                                )
                            )
                        }
                        if (lockScreenOn) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ElectricBlue.copy(0.08f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("ℹ️", fontSize = 12.sp)
                                    Text(
                                        "Your Medical ID is now visible on the lock screen. Paramedics can read it without unlocking your phone.",
                                        fontSize = 10.sp,
                                        color = ElectricBlue.copy(0.8f),
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

// ── Reusable components ───────────────────────────────────

@Composable
fun NotesSectionHeader(icon: String, title: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(3.dp).height(16.dp).background(color, RoundedCornerShape(2.dp)))
        Text(icon, fontSize = 14.sp)
        Text(title, fontSize = 11.sp, color = color,
            fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Box(Modifier.weight(1f).height(1.dp).background(color.copy(0.2f)))
    }
}

@Composable
fun NotesCard(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(MidnightCardHigh, MidnightCard)),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(content = content)
    }
}

@Composable
fun NoteRow(icon: String, label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(34.dp)
                .background(color.copy(0.1f), CircleShape)
                .border(1.dp, color.copy(0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 14.sp) }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun NoteField(label: String, value: String, placeholder: String, onChange: (String) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, fontSize = 10.sp, color = TextMuted,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value         = value,
            onValueChange = onChange,
            placeholder   = { Text(placeholder, color = TextMuted, fontSize = 12.sp) },
            modifier      = Modifier.fillMaxWidth(),
            singleLine    = true,
            colors        = noteFieldColors(),
            shape         = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )
    }
}

@Composable
fun noteFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor   = ElectricBlue,
    unfocusedBorderColor = BorderColor,
    focusedTextColor     = TextPrimary,
    unfocusedTextColor   = TextSecondary,
    cursorColor          = ElectricBlue
)

@Composable
fun BloodGroupPicker(selected: String, onSelect: (String) -> Unit) {
    val groups = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")
    Column(Modifier.padding(vertical = 4.dp)) {
        Text("Blood Group", fontSize = 10.sp, color = TextMuted,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groups.take(4).forEach { group ->
                BloodGroupChip(group, selected == group) { onSelect(group) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groups.drop(4).forEach { group ->
                BloodGroupChip(group, selected == group) { onSelect(group) }
            }
        }
    }
}

@Composable
fun BloodGroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick  = onClick,
        shape    = RoundedCornerShape(8.dp),
        color    = if (selected) AlertRed.copy(0.2f) else MidnightBg,
        modifier = Modifier.border(
            1.dp,
            if (selected) AlertRed.copy(0.6f) else BorderColor,
            RoundedCornerShape(8.dp)
        )
    ) {
        Text(
            label, fontSize = 13.sp,
            color      = if (selected) AlertRed else TextMuted,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal,
            modifier   = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}