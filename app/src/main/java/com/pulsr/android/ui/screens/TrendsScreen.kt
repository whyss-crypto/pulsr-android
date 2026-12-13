package com.pulsr.android.ui.screens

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.data.percentInt
import com.pulsr.android.engine.Insights
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.SleepNeedChart
import com.pulsr.android.ui.components.StrainRecoveryChart
import com.pulsr.android.ui.components.TrendLine
import com.pulsr.android.ui.components.TrendPoint
import com.pulsr.android.ui.theme.TabularNumberStyle
import com.pulsr.android.ui.theme.PulsrColors

@Composable
fun TrendsScreen(
    state: MetricsUiState,
    onOpenBodyAge: () -> Unit
) {
    var range by remember { mutableIntStateOf(7) }
    val days = state.days.takeLast(range)

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = Color(0xFF4F7BFF), secondary = PulsrColors.green)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Trends",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = PulsrColors.primaryText
            )

            RangeSegmentedPicker(
                selected = range,
                onSelect = { range = it }
            )

            val recAvg = days.mapNotNull { it.recovery }.takeIf { it.isNotEmpty() }?.average()
            val strainAvg = days.map { it.strain }.takeIf { it.isNotEmpty() }?.average()
            val sleepAvg = days.mapNotNull { it.raw.sleep?.asleepSec }.takeIf { it.isNotEmpty() }?.average()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    title = "Avg Recovery",
                    value = recAvg?.let { "${it.percentInt()}%" } ?: "–",
                    color = PulsrColors.recoveryColor(recAvg),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "Avg Strain",
                    value = strainAvg?.oneDecimal() ?: "–",
                    color = PulsrColors.strain[0],
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "Avg Sleep",
                    value = sleepAvg?.let { formatHoursMinutes(it) } ?: "–",
                    color = PulsrColors.sleep[0],
                    modifier = Modifier.weight(1f)
                )
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Eyebrow(text = "Strain & Recovery", modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DotLegend(color = PulsrColors.strain[0], label = "Strain")
                            DotLegend(color = PulsrColors.green, label = "Recovery")
                        }
                    }
                    StrainRecoveryChart(
                        days = days,
                        compact = range > 7,
                        modifier = Modifier.height(230.dp)
                    )
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Heart rate variability")
                    TrendLine(
                        points = days.mapNotNull { d -> d.raw.hrv?.let { TrendPoint(d.date, it) } },
                        baseline = days.lastOrNull()?.let { Insights.hrvBaselineValue(it) },
                        color = PulsrColors.green,
                        unit = "ms"
                    )
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Resting heart rate")
                    TrendLine(
                        points = days.mapNotNull { d -> d.raw.restingHR?.let { TrendPoint(d.date, it) } },
                        baseline = days.lastOrNull()?.rhrBaseline?.mean,
                        color = PulsrColors.red,
                        unit = "bpm"
                    )
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Sleep")
                    SleepNeedChart(days = days)
                }
            }

            if (state.bodyAge != null) {
                GlassCard(tint = PulsrColors.green, onClick = onOpenBodyAge) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = PulsrColors.green
                        )
                        Text(
                            text = "Healthspan & Body Age",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PulsrColors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = PulsrColors.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeSegmentedPicker(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(PulsrColors.glassSurface)
            .border(1.dp, PulsrColors.glassBorder, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(7 to "7 days", 30 to "30 days").forEach { (value, label) ->
            val active = selected == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) PulsrColors.primaryText.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) PulsrColors.primaryText else PulsrColors.secondaryText
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(PulsrColors.glassSurface, shape)
            .border(1.dp, PulsrColors.glassBorder, shape)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            style = TabularNumberStyle
        )
        Text(
            text = title.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = PulsrColors.secondaryText,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun DotLegend(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = PulsrColors.secondaryText
        )
    }
}
