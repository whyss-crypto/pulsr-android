package com.pulsr.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.BodyAgeFactor
import com.pulsr.android.data.BodyAgeResult
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.engine.Insights
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.ui.components.BigNumber
import com.pulsr.android.ui.components.DetailScaffold
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.HaloOrb
import com.pulsr.android.ui.components.InsightCallout
import com.pulsr.android.ui.components.OrbPalette
import com.pulsr.android.ui.components.StressDayChart
import com.pulsr.android.ui.components.StressGauge
import com.pulsr.android.ui.theme.PulsrColors
import com.pulsr.android.ui.theme.TabularNumberStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun StressScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    val stressColors = PulsrColors.stress
    DetailScaffold(
        title = "Stress Monitor",
        accent = stressColors[1],
        onBack = onBack
    ) {
        val d = state.selected
        if (d != null) {
            val current = d.latestStress ?: 0.0
            StressGauge(
                value = current,
                updatedMillis = d.stress.lastOrNull()?.timestampMillis
            )

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Through the day")
                    StressDayChart(day = d)
                }
            }

            InsightCallout(text = Insights.stressSummary(d))

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Eyebrow(text = "Total day")
                    val total = max(d.stress.size, 1).toDouble()
                    val shares = listOf(
                        d.stress.count { it.level < 1.0 } / total,
                        d.stress.count { it.level >= 1.0 && it.level < 2.0 } / total,
                        d.stress.count { it.level >= 2.0 } / total
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        shares.forEachIndexed { idx, share ->
                            Box(
                                modifier = Modifier
                                    .weight(max(share.toFloat(), 0.02f))
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(stressColors[idx])
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("LOW", "MEDIUM", "HIGH").forEachIndexed { idx, label ->
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = stressColors[idx]
                                )
                                Text(
                                    text = "${(shares[idx] * 100).roundToInt()}%",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PulsrColors.primaryText,
                                    style = TabularNumberStyle
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BodyAgeScreen(
    state: MetricsUiState,
    onBack: () -> Unit
) {
    DetailScaffold(
        title = "Healthspan",
        accent = PulsrColors.green,
        onBack = onBack
    ) {
        val age = state.bodyAge
        if (age != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                HaloOrb(
                    palette = OrbPalette.Recovery(80.0),
                    diameter = 200.dp,
                    energy = 0.3f,
                    speed = 0.45f,
                    modifier = Modifier.alpha(0.9f)
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BigNumber(text = age.bodyAge.oneDecimal(), size = 60.sp)
                    Text(
                        text = "BODY AGE",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                        color = PulsrColors.primaryText.copy(alpha = 0.8f)
                    )
                    Text(
                        text = if (age.difference <= 0) {
                            "${abs(age.difference).oneDecimal()} years younger"
                        } else {
                            "${age.difference.oneDecimal()} years older"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (age.difference <= 0) PulsrColors.green else PulsrColors.hurts
                    )
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Eyebrow(text = "What moves it", modifier = Modifier.weight(1f))
                        Text(
                            text = "YEARS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = PulsrColors.secondaryText
                        )
                    }
                    age.factors.forEach { factor ->
                        FactorRow(factor = factor)
                    }
                }
            }

            InsightCallout(text = bodyAgeText(age))

            Text(
                text = "Body Age is an estimate built from published population norms for VO₂ max, resting heart rate, HRV, sleep and activity. It is a motivational trend, not a medical measurement.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = PulsrColors.tertiaryText,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        } else {
            GlassCard(modifier = Modifier.padding(top = 60.dp)) {
                Text(
                    text = "Body Age needs at least a week of data.",
                    fontSize = 15.sp,
                    color = PulsrColors.secondaryText
                )
            }
        }
    }
}

private fun bodyAgeText(age: BodyAgeResult): String {
    val worst = age.factors.lastOrNull()
    if (worst == null || worst.years <= 0.3) {
        return "Every factor is working in your favor. Keep your current habits to hold this Body Age."
    }
    val best = age.factors.firstOrNull()
    var text = "${worst.name} is adding ${worst.years.oneDecimal()} years — the biggest lever you have right now."
    if (best != null && best.years < 0) {
        text += " ${best.name} is your strongest asset (${best.years.oneDecimal()} years)."
    }
    return text
}

@Composable
private fun FactorRow(factor: BodyAgeFactor) {
    val barColor = if (factor.years <= 0) PulsrColors.helps else PulsrColors.hurts
    val trackColor = PulsrColors.primaryText.copy(alpha = 0.06f)
    val midLineColor = PulsrColors.primaryText.copy(alpha = 0.3f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = factor.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PulsrColors.primaryText
            )
            Text(
                text = factor.value,
                fontSize = 12.sp,
                color = PulsrColors.secondaryText
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .width(104.dp)
                .height(8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val half = maxWidth / 2f
            val w = min(half.value, (half.value * abs(factor.years) / 4.0).toFloat()).coerceAtLeast(3f).dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            )
            Box(
                modifier = Modifier
                    .offset(x = half)
                    .width(1.dp)
                    .height(8.dp)
                    .background(midLineColor)
            )
            Box(
                modifier = Modifier
                    .offset(x = if (factor.years <= 0) half - w else half)
                    .width(w)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Text(
            text = "%+.1f".format(factor.years),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = barColor,
            style = TabularNumberStyle,
            textAlign = TextAlign.End,
            modifier = Modifier.width(46.dp)
        )
    }
}
