package com.pulsr.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.SleepStage
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.data.percentInt
import com.pulsr.android.engine.HealthMonitor
import com.pulsr.android.engine.Insights
import com.pulsr.android.engine.ScoreEngine
import com.pulsr.android.engine.VitalIcon
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.ActivityRow
import com.pulsr.android.ui.components.ContributorRow
import com.pulsr.android.ui.components.DetailScaffold
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.GlassDivider
import com.pulsr.android.ui.components.HeartRateChart
import com.pulsr.android.ui.components.HeroRing
import com.pulsr.android.ui.components.Hypnogram
import com.pulsr.android.ui.theme.TabularNumberStyle
import com.pulsr.android.ui.components.InsightCallout
import com.pulsr.android.ui.components.OrbPalette
import com.pulsr.android.ui.components.RecoveryBarChart
import com.pulsr.android.ui.components.SleepNeedChart
import com.pulsr.android.ui.components.Trend
import com.pulsr.android.ui.components.TrendLine
import com.pulsr.android.ui.components.TrendPoint
import com.pulsr.android.ui.components.ZoneBar
import com.pulsr.android.ui.components.workoutIcon
import com.pulsr.android.ui.theme.PulsrColors
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val DETAIL_DAY_FMT = DateTimeFormatter.ofPattern("EEE, MMM d")

@Composable
fun RecoveryDetailScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    val d = state.selected
    val title = if (state.isToday) "Today" else (d?.date?.format(DETAIL_DAY_FMT) ?: "Recovery")
    DetailScaffold(
        title = title,
        accent = PulsrColors.recoveryColor(d?.recovery),
        onBack = onBack
    ) {
        if (d != null) {
            HeroRing(
                value = d.recovery?.percentInt() ?: "–",
                unit = if (d.recovery == null) null else "%",
                caption = "Recovery",
                orb = OrbPalette.Recovery(d.recovery)
            )

            GlassCard {
                Column {
                    val hrv = d.raw.hrv
                    val hrvBase = Insights.hrvBaselineValue(d)
                    if (hrv != null && hrvBase != null) {
                        ContributorRow(
                            icon = Icons.Rounded.MonitorHeart,
                            title = "Heart Rate Variability",
                            value = "${hrv.toInt()}",
                            arrowUp = hrv >= hrvBase,
                            trend = if (hrv >= hrvBase) Trend.BETTER else Trend.WORSE
                        )
                        GlassDivider()
                    }
                    val rhr = d.raw.restingHR
                    val rhrBase = d.rhrBaseline
                    if (rhr != null && rhrBase != null) {
                        ContributorRow(
                            icon = Icons.Rounded.FavoriteBorder,
                            title = "Resting Heart Rate",
                            value = "${rhr.roundToInt()}",
                            arrowUp = rhr >= rhrBase.mean,
                            trend = if (rhr <= rhrBase.mean) Trend.BETTER else Trend.WORSE
                        )
                        GlassDivider()
                    }
                    val resp = d.raw.respiratoryRate
                    val respBase = d.respBaseline
                    if (resp != null && respBase != null) {
                        ContributorRow(
                            icon = Icons.Rounded.Air,
                            title = "Respiratory Rate",
                            value = resp.oneDecimal(),
                            arrowUp = resp >= respBase.mean,
                            trend = if (abs(respBase.z(resp)) < 1.0) Trend.NEUTRAL else Trend.WORSE
                        )
                        GlassDivider()
                    }
                    ContributorRow(
                        icon = Icons.Rounded.Bedtime,
                        title = "Sleep Performance",
                        value = d.sleepPerformance?.let { "${it.percentInt()}%" } ?: "–"
                    )
                    Text(
                        text = "▲▼ Today vs. prior 30 days",
                        fontSize = 12.sp,
                        color = PulsrColors.secondaryText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .padding(10.dp)
                    )
                }
            }

            InsightCallout(text = Insights.recoveryExplanation(d))

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Recovery · 14 days")
                    RecoveryBarChart(days = state.window(14))
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "HRV · 30 days")
                    TrendLine(
                        points = state.window(30).mapNotNull { day ->
                            day.raw.hrv?.let { TrendPoint(day.date, it) }
                        },
                        baseline = Insights.hrvBaselineValue(d),
                        color = PulsrColors.green,
                        unit = "ms"
                    )
                }
            }
        }
    }
}

@Composable
fun SleepDetailScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    val d = state.selected
    val title = if (state.isToday) "Today" else (d?.date?.format(DETAIL_DAY_FMT) ?: "Sleep")
    DetailScaffold(
        title = title,
        accent = PulsrColors.sleep[1],
        onBack = onBack
    ) {
        if (d != null) {
            HeroRing(
                value = d.sleepPerformance?.percentInt() ?: "–",
                unit = if (d.sleepPerformance == null) null else "%",
                caption = "Sleep Performance",
                orb = OrbPalette.Sleep,
                speed = 0.6f
            )

            GlassCard {
                Column {
                    val rest = d.raw.sleep?.restorativeShare
                    ContributorRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Hours vs. Needed",
                        value = d.hoursVsNeeded?.let { "${(it * 100).roundToInt()}%" } ?: "–",
                        bar = d.hoursVsNeeded
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Sleep Consistency",
                        value = d.sleepConsistency?.let { "${(it * 100).roundToInt()}%" } ?: "–",
                        bar = d.sleepConsistency
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.Hotel,
                        title = "Sleep Efficiency",
                        value = d.sleepEfficiency?.let { "${(it * 100).roundToInt()}%" } ?: "–",
                        bar = d.sleepEfficiency
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Restorative Sleep",
                        value = rest?.let { "${(it * 100).roundToInt()}%" } ?: "–",
                        bar = rest?.let { minOf(1.0, it / 0.45) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LegendPill(PulsrColors.hurts, "Poor")
                        LegendPill(PulsrColors.primaryText.copy(alpha = 0.7f), "Sufficient")
                        LegendPill(PulsrColors.helps, "Optimal")
                    }
                }
            }

            InsightCallout(text = Insights.sleepSummary(d))

            d.raw.sleep?.let { sleep ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Eyebrow(text = "Sleep Stages", modifier = Modifier.weight(1f))
                            Text(
                                text = "${Insights.formatShortTime(sleep.startMillis)} – ${Insights.formatShortTime(sleep.endMillis)}",
                                fontSize = 12.sp,
                                color = PulsrColors.secondaryText
                            )
                        }
                        Hypnogram(sleep = sleep)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                Triple(SleepStage.AWAKE, sleep.durationOf(SleepStage.AWAKE), PulsrColors.awake),
                                Triple(SleepStage.REM, sleep.durationOf(SleepStage.REM), PulsrColors.rem),
                                Triple(SleepStage.CORE, sleep.durationOf(SleepStage.CORE) + sleep.durationOf(SleepStage.ASLEEP), PulsrColors.lightSleep),
                                Triple(SleepStage.DEEP, sleep.durationOf(SleepStage.DEEP), PulsrColors.deep)
                            ).forEach { (stage, dur, col) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = formatHoursMinutes(dur),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PulsrColors.primaryText,
                                        style = TabularNumberStyle
                                    )
                                    Text(
                                        text = stage.title.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp,
                                        color = col
                                    )
                                }
                            }
                        }
                    }
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Hours slept vs. needed · 14 days")
                    SleepNeedChart(days = state.window(14))
                }
            }
        }
    }
}

@Composable
private fun LegendPill(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, fontSize = 12.sp, color = PulsrColors.secondaryText)
    }
}

@Composable
fun StrainDetailScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    val d = state.selected
    val title = if (state.isToday) "Today" else (d?.date?.format(DETAIL_DAY_FMT) ?: "Strain")
    DetailScaffold(
        title = title,
        accent = PulsrColors.strain[1],
        onBack = onBack
    ) {
        if (d != null) {
            val target = ScoreEngine.strainTarget(d.recovery)
            HeroRing(
                value = d.strain.oneDecimal(),
                unit = null,
                caption = "Day Strain",
                orb = OrbPalette.Strain,
                speed = 1.3f
            )
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Target ${target.start.toInt()}–${target.endInclusive.toInt()} based on your recovery",
                    fontSize = 12.sp,
                    color = PulsrColors.secondaryText
                )
            }

            GlassCard {
                Column {
                    ContributorRow(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "Heart Rate Zones 1–3",
                        value = formatHoursMinutes((d.zoneMinutes[1] + d.zoneMinutes[2] + d.zoneMinutes[3]) * 60.0)
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.Favorite,
                        title = "Heart Rate Zones 4–5",
                        value = formatHoursMinutes((d.zoneMinutes[4] + d.zoneMinutes[5]) * 60.0)
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.FitnessCenter,
                        title = "Strength Activity Time",
                        value = formatHoursMinutes(d.strengthMinutes * 60.0)
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.DirectionsWalk,
                        title = "Steps",
                        value = "%,d".format(d.raw.steps.roundToInt())
                    )
                    GlassDivider()
                    ContributorRow(
                        icon = Icons.Rounded.LocalFireDepartment,
                        title = "Active Calories",
                        value = "%,d".format(d.raw.activeEnergy.roundToInt())
                    )
                }
            }

            InsightCallout(text = Insights.strainSummary(d))

            if (d.raw.heartRate.isNotEmpty()) {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Eyebrow(text = "Heart Rate")
                        HeartRateChart(
                            points = d.raw.heartRate,
                            workouts = d.raw.workouts,
                            maxHR = state.profile.maxHeartRate
                        )
                    }
                }

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow(text = "Time in zones")
                        val totalZoneMin = maxOf((1..5).sumOf { d.zoneMinutes[it] }, 1.0)
                        for (z in 5 downTo 1) {
                            ZoneBar(zone = z, minutes = d.zoneMinutes[z], total = totalZoneMin)
                        }
                    }
                }
            }

            if (d.raw.workouts.isNotEmpty()) {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow(text = "Activities")
                        d.raw.workouts.forEach { w ->
                            ActivityRow(
                                icon = workoutIcon(w.kind),
                                tint = PulsrColors.strain[0],
                                badge = (d.workoutStrain[w.id] ?: 0.0).oneDecimal(),
                                title = w.name,
                                detail = "${Insights.formatShortTime(w.startMillis)} · ${(w.durationSec / 60).toInt()} min"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HealthMonitorScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    DetailScaffold(
        title = "Health Monitor",
        accent = PulsrColors.green,
        onBack = onBack
    ) {
        val d = state.selected
        if (d != null) {
            val metrics = HealthMonitor.metrics(d)
            GlassCard {
                Column {
                    if (metrics.isEmpty()) {
                        Text(
                            text = "No overnight vitals recorded for this day.",
                            fontSize = 14.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                    metrics.forEachIndexed { idx, m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val iconVec = when (m.icon) {
                                VitalIcon.HRV -> Icons.Rounded.MonitorHeart
                                VitalIcon.RHR -> Icons.Rounded.FavoriteBorder
                                VitalIcon.RESPIRATORY -> Icons.Rounded.Air
                                VitalIcon.SPO2 -> Icons.Rounded.WaterDrop
                                VitalIcon.TEMPERATURE -> Icons.Rounded.Thermostat
                            }
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = PulsrColors.secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = m.name.uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = PulsrColors.primaryText
                                )
                                Text(
                                    text = "Your range ${m.range}",
                                    fontSize = 12.sp,
                                    color = PulsrColors.secondaryText
                                )
                            }
                            Text(
                                text = m.value,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PulsrColors.primaryText,
                                style = TabularNumberStyle
                            )
                            Icon(
                                imageVector = if (m.inRange) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                                contentDescription = null,
                                tint = if (m.inRange) PulsrColors.green else PulsrColors.yellow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (idx < metrics.lastIndex) {
                            GlassDivider()
                        }
                    }
                }
            }

            InsightCallout(
                text = "Ranges are your personal 30-day normal (±2 standard deviations). Several metrics out of range at once can be an early sign of illness, overtraining or poor sleep."
            )
        }
    }
}
