package com.pulsr.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.store.Behavior
import com.pulsr.android.store.DataSourceMode
import com.pulsr.android.store.JournalImpact
import com.pulsr.android.ui.theme.TabularNumberStyle
import com.pulsr.android.store.JournalStore
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.DetailScaffold
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.theme.PulsrColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.min

private val JOURNAL_DAY_FMT = DateTimeFormatter.ofPattern("EEE, MMM d")

private fun behaviorIcon(id: String): ImageVector = when (id) {
    "alcohol" -> Icons.Rounded.LocalBar
    "caffeine_late" -> Icons.Rounded.Coffee
    "late_meal" -> Icons.Rounded.Restaurant
    "hydrated" -> Icons.Rounded.WaterDrop
    "phone_in_bed" -> Icons.Rounded.PhoneAndroid
    "read_in_bed" -> Icons.Rounded.MenuBook
    "meditation" -> Icons.Rounded.Psychology
    "stretching" -> Icons.Rounded.SelfImprovement
    "morning_light" -> Icons.Rounded.WbSunny
    "sauna" -> Icons.Rounded.LocalFireDepartment
    "cold" -> Icons.Rounded.AcUnit
    "work_late" -> Icons.Rounded.LaptopMac
    "magnesium" -> Icons.Rounded.Medication
    else -> Icons.Rounded.Psychology
}

@Composable
fun JournalScreen(
    state: MetricsUiState,
    entries: Map<String, Map<String, Boolean>>,
    journalStore: JournalStore,
    onOpenInsights: () -> Unit
) {
    val date = state.selected?.date ?: LocalDate.now()
    val dateKey = journalStore.key(date)

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = Color(0xFF6E7BFF), secondary = PulsrColors.green)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Journal",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = PulsrColors.primaryText
                )
                Text(
                    text = if (state.isToday) "What did you do today?" else "Entries for ${date.format(JOURNAL_DAY_FMT)}",
                    fontSize = 15.sp,
                    color = PulsrColors.secondaryText
                )
            }

            GlassCard(tint = Color(0xFF6E7BFF), onClick = onOpenInsights) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = PulsrColors.primaryText,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Recovery Impact",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PulsrColors.primaryText
                        )
                        Text(
                            text = "See which habits help or hurt your recovery",
                            fontSize = 12.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = PulsrColors.secondaryText
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Behavior.all.forEach { b ->
                    val answer = entries[dateKey]?.get(b.id)
                    BehaviorRow(
                        behavior = b,
                        answer = answer,
                        onChange = { next -> journalStore.set(b.id, date, next) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BehaviorRow(
    behavior: Behavior,
    answer: Boolean?,
    onChange: (Boolean?) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PulsrColors.glassSurface, shape)
            .border(1.dp, PulsrColors.glassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = behaviorIcon(behavior.id),
            contentDescription = null,
            tint = PulsrColors.secondaryText,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = behavior.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = PulsrColors.primaryText,
            modifier = Modifier.weight(1f)
        )
        ChoicePill(
            label = "No",
            selected = answer == false,
            selectedColor = PulsrColors.primaryText,
            onClick = { onChange(if (answer == false) null else false) }
        )
        ChoicePill(
            label = "Yes",
            selected = answer == true,
            selectedColor = PulsrColors.green,
            onClick = { onChange(if (answer == true) null else true) }
        )
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit
) {
    val bg = if (selected) selectedColor else PulsrColors.primaryText.copy(alpha = 0.08f)
    val fg = if (selected) PulsrColors.screen else PulsrColors.primaryText
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(30.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun JournalInsightsScreen(
    state: MetricsUiState,
    journalStore: JournalStore,
    onBack: () -> Unit
) {
    val impacts = journalStore.impacts(
        days = state.days.takeLast(90),
        demo = state.source == DataSourceMode.DEMO
    )

    DetailScaffold(
        title = "Journal Insights",
        accent = Color(0xFF6E7BFF),
        onBack = onBack
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow(text = "Refreshed daily")
            Text(
                text = "Recovery Impact Analysis",
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = PulsrColors.primaryText
            )
            Text(
                text = "How each behavior changed your next-day Recovery over the past 90 days.",
                fontSize = 14.sp,
                color = PulsrColors.secondaryText
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = PulsrColors.hurts)
                Text(
                    text = "HURTS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = PulsrColors.hurts
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "% IMPACT",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = PulsrColors.secondaryText
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ArrowDropUp, contentDescription = null, tint = PulsrColors.helps)
                Text(
                    text = "HELPS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = PulsrColors.helps
                )
            }
        }

        if (impacts.isEmpty()) {
            GlassCard {
                Text(
                    text = "Answer the journal for a few weeks — each behavior needs at least 3 “yes” and 3 “no” days to show its impact.",
                    fontSize = 14.sp,
                    color = PulsrColors.secondaryText
                )
            }
        } else {
            impacts.forEach { impact ->
                ImpactRow(impact = impact)
            }
        }
    }
}

@Composable
private fun ImpactRow(impact: JournalImpact) {
    val color = if (impact.percent >= 0) PulsrColors.helps else PulsrColors.hurts
    val displayColor = if (abs(impact.percent) < 2.0) PulsrColors.secondaryText else color
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PulsrColors.glassSurface, shape)
            .border(1.dp, PulsrColors.glassBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = impact.behavior.title.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = PulsrColors.primaryText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "%+.0f%%".format(impact.percent),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = displayColor,
                style = TabularNumberStyle
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val half = maxWidth / 2f
            val w = min(half.value, (half.value * abs(impact.percent) / 25.0).toFloat()).coerceAtLeast(4f).dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.primaryText.copy(alpha = 0.06f))
            )
            Box(
                modifier = Modifier
                    .offset(x = if (impact.percent >= 0) half else half - w)
                    .width(w)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (abs(impact.percent) < 2.0) Color.Gray else color)
            )
            Box(
                modifier = Modifier
                    .offset(x = half - 3.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.primaryText)
            )
        }
    }
}
