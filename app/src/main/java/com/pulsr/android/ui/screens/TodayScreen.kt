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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.StressLevel
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.data.percentInt
import com.pulsr.android.engine.HealthMonitor
import com.pulsr.android.engine.Insights
import com.pulsr.android.engine.ScoreEngine
import com.pulsr.android.store.DataSourceMode
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.ActivityRow
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.BigNumber
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.HaloOrb
import com.pulsr.android.ui.theme.TabularNumberStyle
import com.pulsr.android.ui.components.MetricCapsule
import com.pulsr.android.ui.components.OrbPalette
import com.pulsr.android.ui.components.SectionTitle
import com.pulsr.android.ui.components.StrainRecoveryChart
import com.pulsr.android.ui.components.workoutIcon
import com.pulsr.android.ui.theme.PulsrColors
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val DAY_LABEL_FMT = DateTimeFormatter.ofPattern("EEE, MMM d")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: MetricsUiState,
    onStep: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenStrain: () -> Unit,
    onOpenHealthMonitor: () -> Unit,
    onOpenStress: () -> Unit,
    onOpenBodyAge: () -> Unit,
    onUseDemoData: () -> Unit
) {
    val day = state.selected
    val accent = PulsrColors.recoveryColor(day?.recovery)

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = accent)

        PullToRefreshBox(
            isRefreshing = state.isLoading && state.days.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TodayHeader(
                    initials = state.profile.initials,
                    isDemo = state.source == DataSourceMode.DEMO,
                    isToday = state.isToday,
                    canStepBack = state.selectedIndex > 0,
                    dateLabel = if (state.isToday) "TODAY" else (day?.date?.format(DAY_LABEL_FMT)?.uppercase() ?: ""),
                    onOpenSettings = onOpenSettings,
                    onStepBack = { onStep(-1) },
                    onStepForward = { onStep(1) }
                )

                when {
                    day != null -> {
                        RingsHeroSection(
                            day = day,
                            onOpenRecovery = onOpenRecovery,
                            onOpenSleep = onOpenSleep,
                            onOpenStrain = onOpenStrain
                        )

                        InsightHeadlineCard(day = day)

                        MonitorsRow(
                            day = day,
                            onOpenHealthMonitor = onOpenHealthMonitor,
                            onOpenStress = onOpenStress
                        )

                        SectionTitle(title = "My Day")

                        ActivitiesCard(
                            day = day,
                            onOpenSleep = onOpenSleep,
                            onOpenStrain = onOpenStrain
                        )

                        if (state.isToday) {
                            TonightsSleepCard(state = state, day = day)
                        }

                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Eyebrow(text = "Strain & Recovery · 7 days")
                                StrainRecoveryChart(
                                    days = state.window(7),
                                    compact = true,
                                    modifier = Modifier.height(210.dp)
                                )
                            }
                        }

                        state.bodyAge?.let { age ->
                            GlassCard(
                                tint = PulsrColors.green,
                                onClick = onOpenBodyAge
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    HaloOrb(
                                        palette = OrbPalette.Recovery(80.0),
                                        diameter = 56.dp,
                                        energy = 0.2f,
                                        speed = 0.45f
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Eyebrow(text = "Body Age")
                                        BigNumber(text = age.bodyAge.oneDecimal(), size = 28.sp)
                                        Text(
                                            text = if (age.difference <= 0) {
                                                "${abs(age.difference).oneDecimal()} years younger"
                                            } else {
                                                "${age.difference.oneDecimal()} years older"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (age.difference <= 0) PulsrColors.green else PulsrColors.hurts
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = PulsrColors.secondaryText
                                    )
                                }
                            }
                        }
                    }

                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PulsrColors.green)
                        }
                    }

                    else -> {
                        GlassCard(modifier = Modifier.padding(top = 60.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "No data yet",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PulsrColors.primaryText
                                )
                                Text(
                                    text = state.errorMessage
                                        ?: "Wear your watch through the day and to bed so it syncs to Health Connect, then pull to refresh.",
                                    fontSize = 14.sp,
                                    color = PulsrColors.secondaryText
                                )
                                Button(onClick = onUseDemoData) {
                                    Text("Use demo data")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(
    initials: String,
    isDemo: Boolean,
    isToday: Boolean,
    canStepBack: Boolean,
    dateLabel: String,
    onOpenSettings: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PulsrColors.glassSurface)
                .border(1.dp, PulsrColors.glassBorder, CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = PulsrColors.primaryText
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onStepBack,
                enabled = canStepBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.glassSurface)
                    .border(1.dp, PulsrColors.glassBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous day",
                    tint = if (canStepBack) PulsrColors.primaryText else PulsrColors.tertiaryText
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(PulsrColors.glassSurface)
                    .border(1.dp, PulsrColors.glassBorder, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dateLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    color = PulsrColors.primaryText
                )
            }

            IconButton(
                onClick = onStepForward,
                enabled = !isToday,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.glassSurface)
                    .border(1.dp, PulsrColors.glassBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Next day",
                    tint = if (!isToday) PulsrColors.primaryText else PulsrColors.tertiaryText
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PulsrColors.glassSurface)
                .border(1.dp, PulsrColors.glassBorder, CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isDemo) Icons.Rounded.AutoAwesome else Icons.Rounded.Watch,
                contentDescription = if (isDemo) "Demo source" else "Health Connect",
                tint = PulsrColors.primaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RingsHeroSection(
    day: DayScores,
    onOpenRecovery: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenStrain: () -> Unit
) {
    val headline = Insights.headline(day)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenRecovery)
                .padding(top = 18.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HaloOrb(
                palette = OrbPalette.Recovery(day.recovery),
                diameter = 204.dp
            )
            Spacer(Modifier.height(18.dp))
            BigNumber(
                text = day.recovery?.percentInt() ?: "–",
                unit = if (day.recovery == null) null else "%",
                size = 74.sp
            )
            Spacer(Modifier.height(6.dp))
            Eyebrow(
                text = if (day.recovery == null) {
                    "Recovery · waiting for sleep"
                } else {
                    "Recovery · ${headline.first}"
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCapsule(
                progress = (day.sleepPerformance ?: 0.0) / 100.0,
                color = PulsrColors.sleep[0],
                value = day.sleepPerformance?.let { "${it.percentInt()}%" } ?: "–",
                title = "Sleep",
                onClick = onOpenSleep,
                modifier = Modifier.weight(1f)
            )
            MetricCapsule(
                progress = day.strain / 21.0,
                color = PulsrColors.strain[0],
                value = day.strain.oneDecimal(),
                title = "Strain",
                onClick = onOpenStrain,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InsightHeadlineCard(day: DayScores) {
    val (title, body) = Insights.headline(day)
    GlassCard(tint = PulsrColors.recoveryColor(day.recovery)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PulsrColors.primaryText,
                    modifier = Modifier.weight(1f)
                )
                if (day.isCalibrating) {
                    Text(
                        text = "CALIBRATING",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = PulsrColors.yellow,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PulsrColors.yellow.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = body,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = PulsrColors.secondaryText
            )
        }
    }
}

@Composable
private fun MonitorsRow(
    day: DayScores,
    onOpenHealthMonitor: () -> Unit,
    onOpenStress: () -> Unit
) {
    val health = HealthMonitor.metrics(day)
    val inRange = health.count { it.inRange }
    val allOk = health.isNotEmpty() && inRange == health.size
    val stress = day.latestStress

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(
            padding = 16.dp,
            onClick = onOpenHealthMonitor,
            modifier = Modifier.weight(1f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Eyebrow(text = "Health Monitor", modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = PulsrColors.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val statusColor = if (allOk) PulsrColors.green else PulsrColors.yellow
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(statusColor.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (allOk) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (health.isEmpty()) "NO VITALS" else if (allOk) "WITHIN RANGE" else "OUT OF RANGE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = statusColor
                        )
                        Text(
                            text = "$inRange/${health.size} metrics",
                            fontSize = 12.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                }
            }
        }

        GlassCard(
            padding = 16.dp,
            onClick = onOpenStress,
            modifier = Modifier.weight(1f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Eyebrow(text = "Stress", modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = PulsrColors.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val stressColor = PulsrColors.stressColor(stress ?: 0.0)
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(stressColor.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stress?.oneDecimal() ?: "–",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PulsrColors.primaryText,
                            style = TabularNumberStyle
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stress?.let { StressLevel.from(it).label.uppercase() } ?: "NO DATA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = stressColor
                        )
                        Text(
                            text = day.stress.lastOrNull()?.let { Insights.formatShortTime(it.timestampMillis) } ?: "—",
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
private fun ActivitiesCard(
    day: DayScores,
    onOpenSleep: () -> Unit,
    onOpenStrain: () -> Unit
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow(text = "Activities")
            day.raw.sleep?.let { sleep ->
                ActivityRow(
                    icon = Icons.Rounded.Bedtime,
                    tint = PulsrColors.sleep[0],
                    badge = formatHoursMinutes(sleep.asleepSec),
                    title = "Sleep",
                    detail = "${Insights.formatShortTime(sleep.startMillis)} – ${Insights.formatShortTime(sleep.endMillis)}",
                    onClick = onOpenSleep
                )
            }
            day.raw.workouts.forEach { w ->
                ActivityRow(
                    icon = workoutIcon(w.kind),
                    tint = PulsrColors.strain[0],
                    badge = (day.workoutStrain[w.id] ?: 0.0).oneDecimal(),
                    title = w.name,
                    detail = "${Insights.formatShortTime(w.startMillis)} · ${(w.durationSec / 60).toInt()} min",
                    onClick = onOpenStrain
                )
            }
            if (day.raw.sleep == null && day.raw.workouts.isEmpty()) {
                Text(
                    text = "No activities recorded.",
                    fontSize = 14.sp,
                    color = PulsrColors.secondaryText
                )
            }
        }
    }
}

@Composable
private fun TonightsSleepCard(state: MetricsUiState, day: DayScores) {
    val need = ScoreEngine.sleepNeed(
        profile = state.profile,
        previousStrain = day.strain,
        recent = state.window(3)
    )
    val bedtimeMillis = ScoreEngine.recommendedBedtimeMillis(state.days, need)

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Eyebrow(text = "Tonight's Sleep")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = PulsrColors.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = bedtimeMillis?.let { Insights.formatShortTime(it) } ?: "–",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PulsrColors.primaryText,
                            style = TabularNumberStyle
                        )
                    }
                    Text(
                        text = "RECOMMENDED BEDTIME",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = PulsrColors.secondaryText
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatHoursMinutes(need),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PulsrColors.primaryText,
                        style = TabularNumberStyle
                    )
                    Text(
                        text = "SLEEP NEEDED",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = PulsrColors.sleep[0]
                    )
                }
            }
        }
    }
}
