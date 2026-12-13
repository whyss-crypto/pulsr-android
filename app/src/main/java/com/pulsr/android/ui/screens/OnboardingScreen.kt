package com.pulsr.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.HaloOrb
import com.pulsr.android.ui.components.OrbPalette
import com.pulsr.android.ui.theme.PulsrColors

private data class OnboardingFeature(
    val icon: ImageVector,
    val title: String,
    val description: String
)

private val FEATURES = listOf(
    OnboardingFeature(
        Icons.Rounded.MonitorHeart,
        "Recovery",
        "Daily readiness from overnight HRV, resting heart rate and sleep."
    ),
    OnboardingFeature(
        Icons.Rounded.LocalFireDepartment,
        "Strain",
        "Cardiovascular load on a 0–21 scale with a target for the day."
    ),
    OnboardingFeature(
        Icons.Rounded.NightlightRound,
        "Sleep",
        "How much sleep you need tonight and how well you got it."
    ),
    OnboardingFeature(
        Icons.Rounded.Timeline,
        "Stress",
        "Heart-rate based stress through the day."
    ),
    OnboardingFeature(
        Icons.Rounded.AutoAwesome,
        "Coach",
        "Ask questions about your data — answered on device."
    )
)

@Composable
fun OnboardingScreen(
    healthConnectAvailable: Boolean,
    isConnecting: Boolean,
    onConnectHealth: () -> Unit,
    onExploreDemo: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(
            accent = Color(0xFF3D7BFF),
            secondary = Color(0xFFFF4FD8)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                HaloOrb(
                    palette = OrbPalette.Spectral,
                    diameter = 180.dp,
                    energy = 0.9f
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PULSR",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 6.sp,
                    color = PulsrColors.secondaryText
                )
                Text(
                    text = "Your health,\nfully understood.",
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = PulsrColors.primaryText
                )
                Text(
                    text = "Open source. No subscription. Your health data never leaves your phone.",
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = PulsrColors.secondaryText
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FEATURES.forEach { f ->
                    val shape = RoundedCornerShape(22.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(PulsrColors.glassSurface, shape)
                            .border(1.dp, PulsrColors.glassBorder, shape)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = f.icon,
                            contentDescription = null,
                            tint = PulsrColors.green,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = f.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PulsrColors.primaryText
                            )
                            Text(
                                text = f.description,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = PulsrColors.secondaryText
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Button(
                    onClick = onConnectHealth,
                    enabled = healthConnectAvailable && !isConnecting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulsrColors.green,
                        contentColor = Color(0xFF020306)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = when {
                            isConnecting -> "Connecting…"
                            healthConnectAvailable -> "Connect Health Connect"
                            else -> "Health Connect Unavailable"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onExploreDemo,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Explore with demo data",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PulsrColors.primaryText
                    )
                }

                Text(
                    text = "Pulsr is not a medical device and does not diagnose anything.",
                    fontSize = 12.sp,
                    color = PulsrColors.tertiaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
