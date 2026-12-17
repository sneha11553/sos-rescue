package com.example.sosrescue

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackScreen() {
    val context = LocalContext.current
    var selectedRating by remember { mutableIntStateOf(0) }
    var feedbackText   by remember { mutableStateOf("") }
    var submitted      by remember { mutableStateOf(false) }
    var selectedTags   by remember { mutableStateOf(setOf<String>()) }

    val starLabels = listOf("", "Poor", "Fair", "Good", "Great", "Excellent!")
    val starColors = listOf(
        Color.Transparent,
        AlertRed, WarnAmber, WarnAmber, SuccessGreen, SuccessGreen
    )

    Box(modifier = Modifier.fillMaxSize().background(MidnightBg)) {
        Column(Modifier.fillMaxSize()) {

            // ── Header ─────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightNavy)
                    .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 20.dp)
            ) {
                Column {
                    Text(
                        text = "Your",
                        fontSize = 13.sp,
                        color = ElectricBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Rate & Feedback",
                        fontSize = 28.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                if (submitted) {
                    // ── Thank You Card ──────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SuccessGreen.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                            .border(1.dp, SuccessGreen.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("🎉", fontSize = 48.sp)
                            Text(
                                text = "Thank You!",
                                fontSize = 22.sp,
                                color = SuccessGreen,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Your feedback helps us improve SOS Rescue for everyone.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            GlassButton(
                                onClick = {
                                    submitted = false
                                    selectedRating = 0
                                    feedbackText = ""
                                    selectedTags = emptySet()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuccessGreen.copy(alpha = 0.2f)
                                )
                            ) {
                                Text(
                                    text = "Submit Another",
                                    fontSize = 13.sp,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                } else {

                    // ── Star Rating Card ────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MidnightCard, RoundedCornerShape(20.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(20.dp))
                            .padding(20.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "How would you rate SOS Rescue?",
                                fontSize = 14.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            // Stars row
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                (1..5).forEach { star ->
                                    val isActive = star <= selectedRating
                                    val scale by animateFloatAsState(
                                        targetValue = if (isActive) 1.2f else 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy
                                        ),
                                        label = "star$star"
                                    )
                                    Text(
                                        text = if (isActive) "⭐" else "☆",
                                        fontSize = 36.sp,
                                        color = if (isActive) WarnAmber else TextMuted,
                                        modifier = Modifier
                                            .scale(scale)
                                            .clickable { selectedRating = star }
                                    )
                                }
                            }

                            // Rating label pill
                            if (selectedRating > 0) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            starColors[selectedRating].copy(alpha = 0.1f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .border(
                                            1.dp,
                                            starColors[selectedRating].copy(alpha = 0.3f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = starLabels[selectedRating],
                                        fontSize = 13.sp,
                                        color = starColors[selectedRating],
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // ── Feedback Text Card ──────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MidnightCard, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Tell us more (optional)",
                                fontSize = 13.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = feedbackText,
                                onValueChange = { if (it.length <= 300) feedbackText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 100.dp),
                                placeholder = {
                                    Text(
                                        text = "What do you like? What can we improve?",
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor   = ElectricBlue,
                                    unfocusedBorderColor = BorderColor,
                                    focusedTextColor     = TextPrimary,
                                    unfocusedTextColor   = TextPrimary,
                                    cursorColor          = ElectricBlue
                                ),
                                shape = RoundedCornerShape(12.dp),
                                maxLines = 6
                            )
                            Text(
                                text = "${feedbackText.length}/300",
                                fontSize = 10.sp,
                                color = TextMuted,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }

                    // ── Quick Tags ──────────────────────────
                    Text(
                        text = "Quick tags",
                        fontSize = 11.sp,
                        color = TextMuted,
                        fontWeight = FontWeight.SemiBold
                    )

                    val tags = listOf(
                        "Easy to use", "SOS works great", "Good design",
                        "Voice trigger 👍", "Needs improvement", "Missing features"
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement   = Arrangement.spacedBy(8.dp)
                    ) {
                        tags.forEach { tag ->
                            val active = tag in selectedTags
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (active) ElectricBlue.copy(alpha = 0.15f)
                                        else MidnightCard
                                    )
                                    .border(
                                        1.dp,
                                        if (active) ElectricBlue.copy(alpha = 0.5f)
                                        else BorderColor,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable {
                                        selectedTags = if (active)
                                            selectedTags - tag
                                        else
                                            selectedTags + tag
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 12.sp,
                                    color = if (active) ElectricBlue else TextSecondary,
                                    fontWeight = if (active) FontWeight.SemiBold
                                    else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // ── Submit Button ───────────────────────
                    GlassButton(
                        onClick = {
                            if (selectedRating > 0) {
                                submitted = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedRating > 0)
                                ElectricBlue
                            else
                                ElectricBlue.copy(alpha = 0.3f)
                        ),
                        enabled = selectedRating > 0
                    ) {
                        Text(
                            text = if (selectedRating > 0) "Submit Feedback ✓"
                            else "Please select a rating first",
                            fontSize = 14.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // ── Contact directly ────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MidnightCard, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(ElectricBlue.copy(alpha = 0.1f), CircleShape)
                                    .border(1.dp, ElectricBlue.copy(alpha = 0.3f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📧", fontSize = 18.sp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Contact us directly",
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "sosrescue.help@gmail.com",
                                    fontSize = 11.sp,
                                    color = ElectricBlue
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(80.dp))
            }
        }
    }
}