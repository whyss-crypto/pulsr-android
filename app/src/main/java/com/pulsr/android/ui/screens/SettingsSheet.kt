package com.pulsr.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.BuildConfig
import com.pulsr.android.data.Sex
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.store.DataSourceMode
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.theme.TabularNumberStyle
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.GlassDivider
import com.pulsr.android.ui.theme.PulsrColors

@Composable
fun SettingsScreen(
    state: MetricsUiState,
    onSaveProfile: (UserProfile) -> Unit,
    onSelectSource: (DataSourceMode) -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember(state.profile) { mutableStateOf(state.profile) }
    var customMaxHR by remember(state.profile) { mutableStateOf(state.profile.maxHeartRateOverride != null) }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = PulsrColors.green)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PulsrColors.glassSurface)
                        .border(1.dp, PulsrColors.glassBorder, CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PulsrColors.primaryText)
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = "SETTINGS",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        color = PulsrColors.primaryText
                    )
                }
                IconButton(
                    onClick = {
                        val finalProfile = if (customMaxHR) draft else draft.copy(maxHeartRateOverride = null)
                        onSaveProfile(finalProfile)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PulsrColors.green)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Done", tint = Color(0xFF020306))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Eyebrow(text = "Profile")
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { draft = draft.copy(name = it) },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        StepperRow(
                            label = "Age",
                            valueText = "${draft.age}",
                            onMinus = { if (draft.age > 14) draft = draft.copy(age = draft.age - 1) },
                            onPlus = { if (draft.age < 99) draft = draft.copy(age = draft.age + 1) }
                        )

                        GlassDivider()

                        Text("Sex", fontSize = 13.sp, color = PulsrColors.secondaryText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Sex.entries.forEach { sex ->
                                val selected = draft.sex == sex
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) PulsrColors.green else PulsrColors.primaryText.copy(alpha = 0.08f))
                                        .clickable { draft = draft.copy(sex = sex) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = sex.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color(0xFF020306) else PulsrColors.primaryText
                                    )
                                }
                            }
                        }
                    }
                }

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Eyebrow(text = "Scoring")
                        StepperRow(
                            label = "Sleep goal",
                            valueText = formatHoursMinutes(draft.sleepGoalHours * 3600.0),
                            onMinus = {
                                if (draft.sleepGoalHours > 6.0) {
                                    draft = draft.copy(sleepGoalHours = draft.sleepGoalHours - 0.25)
                                }
                            },
                            onPlus = {
                                if (draft.sleepGoalHours < 10.0) {
                                    draft = draft.copy(sleepGoalHours = draft.sleepGoalHours + 0.25)
                                }
                            }
                        )

                        GlassDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Custom max heart rate",
                                fontSize = 15.sp,
                                color = PulsrColors.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = customMaxHR,
                                onCheckedChange = {
                                    customMaxHR = it
                                    if (it && draft.maxHeartRateOverride == null) {
                                        draft = draft.copy(maxHeartRateOverride = 190)
                                    }
                                }
                            )
                        }

                        if (customMaxHR) {
                            val hr = draft.maxHeartRateOverride ?: 190
                            StepperRow(
                                label = "Max HR",
                                valueText = "$hr bpm",
                                onMinus = { if (hr > 140) draft = draft.copy(maxHeartRateOverride = hr - 1) },
                                onPlus = { if (hr < 220) draft = draft.copy(maxHeartRateOverride = hr + 1) }
                            )
                        } else {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Estimated max HR", fontSize = 14.sp, color = PulsrColors.secondaryText, modifier = Modifier.weight(1f))
                                Text("${draft.maxHeartRate.toInt()} bpm", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PulsrColors.primaryText)
                            }
                        }
                        Text(
                            text = "Max heart rate sets your heart-rate zones. If you know yours from a test or race, enter it for more accurate Strain.",
                            fontSize = 12.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                }

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Eyebrow(text = "Data")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                DataSourceMode.HEALTH to "Health Connect",
                                DataSourceMode.DEMO to "Demo data"
                            ).forEach { (mode, label) ->
                                val selected = state.source == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) PulsrColors.green else PulsrColors.primaryText.copy(alpha = 0.08f))
                                        .clickable { onSelectSource(mode) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color(0xFF020306) else PulsrColors.primaryText
                                    )
                                }
                            }
                        }

                        if (state.healthConnectAvailable) {
                            Button(
                                onClick = onRequestHealthPermissions,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Re-request Health Connect access")
                            }
                        } else {
                            Text(
                                text = "Health Connect is not installed or unavailable on this device — using Demo mode works everywhere.",
                                fontSize = 12.sp,
                                color = PulsrColors.secondaryText
                            )
                        }
                    }
                }

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow(text = "About")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/0xCodez/pulsr"))
                                    )
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = PulsrColors.green)
                            Text(
                                text = "Original iOS project on GitHub",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = PulsrColors.primaryText
                            )
                        }
                        GlassDivider()
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Version", fontSize = 14.sp, color = PulsrColors.secondaryText, modifier = Modifier.weight(1f))
                            Text(BuildConfig.VERSION_NAME, fontSize = 14.sp, color = PulsrColors.primaryText)
                        }
                        Text(
                            text = "Pulsr is not a medical device. Scores are estimates for wellness purposes only.",
                            fontSize = 12.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = PulsrColors.primaryText,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onMinus,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.primaryText.copy(alpha = 0.08f))
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = PulsrColors.primaryText, modifier = Modifier.size(16.dp))
            }
            Text(
                text = valueText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PulsrColors.primaryText,
                style = TabularNumberStyle
            )
            IconButton(
                onClick = onPlus,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.primaryText.copy(alpha = 0.08f))
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = PulsrColors.primaryText, modifier = Modifier.size(16.dp))
            }
        }
    }
}
