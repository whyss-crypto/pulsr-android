package com.pulsr.android.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.pulsr.android.ui.theme.TabularNumberStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.HeartRatePoint
import com.pulsr.android.data.SleepSession
import com.pulsr.android.data.SleepStage
import com.pulsr.android.data.StressLevel
import com.pulsr.android.data.WorkoutSummary
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.engine.Insights
import com.pulsr.android.ui.theme.PulsrColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class TrendPoint(val date: LocalDate, val value: Double)

@Composable
fun StrainRecoveryChart(
    days: List<DayScores>,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strainColor = PulsrColors.strain[0]
    val trackColor = PulsrColors.track
    val labelColor = PulsrColors.secondaryText
    val recLineColor = PulsrColors.secondaryText.copy(alpha = 0.5f)
    val green = PulsrColors.green
    val yellow = PulsrColors.yellow
    val red = PulsrColors.red

    fun recColor(r: Double): Color = when {
        r >= 67.0 -> green
        r >= 34.0 -> yellow
        else -> red
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "STRAIN · 0–21",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp,
            color = PulsrColors.secondaryText
        )

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Canvas(modifier = Modifier.weight(1f).height(84.dp)) {
                val n = max(days.size, 1)
                val slotW = size.width / n
                val barW = slotW * 0.52f
                listOf(0f, 7f, 14f, 21f).forEach { v ->
                    val y = size.height * (1f - v / 21f)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                days.forEachIndexed { idx, d ->
                    val frac = (d.strain / 21.0).toFloat().coerceIn(0f, 1f)
                    val h = max(frac * size.height, if (d.strain > 0.1) 3.dp.toPx() else 0f)
                    val x = idx * slotW + (slotW - barW) / 2f
                    val color = strainColor.copy(alpha = if (idx == days.lastIndex) 1f else 0.55f)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            Column(
                modifier = Modifier.width(26.dp).height(84.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("21", "14", "7", "0").forEach {
                    Text(it, fontSize = 9.sp, color = labelColor)
                }
            }
        }

        DayAxisLabels(days = days, compact = compact)

        Text(
            text = "RECOVERY · 0–100%",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp,
            color = PulsrColors.secondaryText
        )

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Canvas(modifier = Modifier.weight(1f).height(84.dp)) {
                val n = max(days.size, 1)
                val slotW = size.width / n
                listOf(0f, 50f, 100f).forEach { v ->
                    val y = size.height * (1f - v / 100f)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val pts = days.mapIndexedNotNull { idx, d ->
                    d.recovery?.let { r ->
                        val x = idx * slotW + slotW / 2f
                        val y = size.height * (1f - (r / 100.0).toFloat().coerceIn(0f, 1f))
                        Triple(Offset(x, y), recColor(r), r)
                    }
                }
                if (pts.size > 1) {
                    val path = Path().apply {
                        moveTo(pts.first().first.x, pts.first().first.y)
                        for (i in 1 until pts.size) lineTo(pts[i].first.x, pts[i].first.y)
                    }
                    drawPath(path, color = recLineColor, style = Stroke(width = 1.8.dp.toPx()))
                }
                val radius = if (compact && days.size > 10) 3.dp.toPx() else 4.5.dp.toPx()
                pts.forEach { (pt, color, _) ->
                    drawCircle(color = color, radius = radius, center = pt)
                }
            }
            Column(
                modifier = Modifier.width(26.dp).height(84.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("100", "50", "0").forEach {
                    Text(it, fontSize = 9.sp, color = labelColor)
                }
            }
        }

        DayAxisLabels(days = days, compact = compact)
    }
}

@Composable
private fun DayAxisLabels(days: List<DayScores>, compact: Boolean) {
    if (days.isEmpty()) return
    val step = if (days.size > 10) 5 else 1
    val fmt = DateTimeFormatter.ofPattern("d MMM")
    Row(modifier = Modifier.fillMaxWidth().padding(end = 26.dp)) {
        days.forEachIndexed { idx, d ->
            val show = idx % step == 0 || (days.size <= 7)
            val label = if (!show) "" else if (days.size > 10) d.date.format(fmt) else {
                d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            }
            Text(
                text = label,
                fontSize = 9.sp,
                color = PulsrColors.secondaryText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun TrendLine(
    points: List<TrendPoint>,
    baseline: Double?,
    color: Color,
    unit: String,
    modifier: Modifier = Modifier
) {
    val labelColor = PulsrColors.secondaryText
    val trackColor = PulsrColors.track
    val baseLineColor = PulsrColors.primaryText.copy(alpha = 0.45f)

    if (points.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
            Text("Not enough data yet", color = labelColor, fontSize = 13.sp)
        }
        return
    }

    val allVals = points.map { it.value } + listOfNotNull(baseline)
    val rawMin = allVals.minOrNull() ?: 0.0
    val rawMax = allVals.maxOrNull() ?: 100.0
    val pad = max((rawMax - rawMin) * 0.18, 2.0)
    val minY = rawMin - pad
    val maxY = rawMax + pad

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            Canvas(modifier = Modifier.weight(1f).height(130.dp)) {
                val spanY = max(maxY - minY, 0.01)
                fun yFor(v: Double): Float = size.height * (1f - ((v - minY) / spanY).toFloat())

                listOf(minY, (minY + maxY) / 2.0, maxY).forEach { v ->
                    val y = yFor(v)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                if (points.size == 1) {
                    drawCircle(color, radius = 4.dp.toPx(), center = Offset(size.width / 2f, yFor(points[0].value)))
                } else {
                    val linePath = Path()
                    val areaPath = Path()
                    points.forEachIndexed { idx, p ->
                        val x = size.width * idx / max(points.size - 1, 1)
                        val y = yFor(p.value)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, size.height)
                            areaPath.lineTo(x, y)
                        } else {
                            val prevX = size.width * (idx - 1) / max(points.size - 1, 1)
                            val prevY = yFor(points[idx - 1].value)
                            val midX = (prevX + x) / 2f
                            linePath.cubicTo(midX, prevY, midX, y, x, y)
                            areaPath.cubicTo(midX, prevY, midX, y, x, y)
                        }
                    }
                    areaPath.lineTo(size.width, size.height)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.35f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                if (baseline != null) {
                    val by = yFor(baseline)
                    drawLine(
                        color = baseLineColor,
                        start = Offset(0f, by),
                        end = Offset(size.width, by),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }
            Column(
                modifier = Modifier.width(38.dp).height(130.dp).padding(start = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxY.toInt()}", fontSize = 9.sp, color = labelColor)
                Text("${((minY + maxY) / 2).toInt()}", fontSize = 9.sp, color = labelColor)
                Text("${minY.toInt()}", fontSize = 9.sp, color = labelColor)
            }
        }
        val fmt = DateTimeFormatter.ofPattern("d MMM")
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, end = 38.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(points.first().date.format(fmt), fontSize = 9.5.sp, color = labelColor)
            if (points.size > 2) {
                Text(points[points.size / 2].date.format(fmt), fontSize = 9.5.sp, color = labelColor)
            }
            Text(points.last().date.format(fmt), fontSize = 9.5.sp, color = labelColor)
        }
    }
}

@Composable
fun RecoveryBarChart(days: List<DayScores>, modifier: Modifier = Modifier) {
    val trackColor = PulsrColors.track
    val labelColor = PulsrColors.secondaryText
    val green = PulsrColors.green
    val yellow = PulsrColors.yellow
    val red = PulsrColors.red

    fun colorFor(r: Double): Color = when {
        r >= 67.0 -> green
        r >= 34.0 -> yellow
        else -> red
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            Canvas(modifier = Modifier.weight(1f).height(130.dp)) {
                val n = max(days.size, 1)
                val slotW = size.width / n
                val barW = slotW * 0.56f
                listOf(0f, 34f, 67f, 100f).forEach { v ->
                    val y = size.height * (1f - v / 100f)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                days.forEachIndexed { idx, d ->
                    val r = d.recovery ?: return@forEachIndexed
                    val h = (r / 100.0).toFloat().coerceIn(0.02f, 1f) * size.height
                    val x = idx * slotW + (slotW - barW) / 2f
                    val c = colorFor(r)
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(c, c.copy(alpha = 0.65f))),
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            Column(
                modifier = Modifier.width(28.dp).height(130.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("100", "67", "34", "0").forEach { Text(it, fontSize = 9.sp, color = labelColor) }
            }
        }
        DayAxisLabels(days = days, compact = days.size > 10)
    }
}

@Composable
fun SleepNeedChart(days: List<DayScores>, modifier: Modifier = Modifier) {
    val sleepColors = PulsrColors.sleep
    val trackColor = PulsrColors.track
    val lineColor = PulsrColors.primaryText.copy(alpha = 0.6f)
    val labelColor = PulsrColors.secondaryText
    val maxHours = max(10.5, days.maxOfOrNull { max((it.raw.sleep?.asleepSec ?: 0.0) / 3600.0, it.sleepNeedSec / 3600.0) } ?: 10.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            Canvas(modifier = Modifier.weight(1f).height(130.dp)) {
                val n = max(days.size, 1)
                val slotW = size.width / n
                val barW = slotW * 0.56f
                listOf(0.0, maxHours / 2, maxHours).forEach { v ->
                    val y = size.height * (1f - (v / maxHours).toFloat())
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val needPath = Path()
                days.forEachIndexed { idx, d ->
                    val asleepH = (d.raw.sleep?.asleepSec ?: 0.0) / 3600.0
                    if (asleepH > 0) {
                        val h = (asleepH / maxHours).toFloat().coerceIn(0f, 1f) * size.height
                        val x = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            brush = Brush.verticalGradient(sleepColors.reversed()),
                            topLeft = Offset(x, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    val needX = idx * slotW + slotW / 2f
                    val needY = size.height * (1f - (d.sleepNeedSec / 3600.0 / maxHours).toFloat().coerceIn(0f, 1f))
                    if (idx == 0) needPath.moveTo(needX, needY) else needPath.lineTo(needX, needY)
                }
                if (days.size > 1) {
                    drawPath(
                        path = needPath,
                        color = lineColor,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    )
                }
            }
            Column(
                modifier = Modifier.width(28.dp).height(130.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxHours.toInt()}h", fontSize = 9.sp, color = labelColor)
                Text("${(maxHours / 2).toInt()}h", fontSize = 9.sp, color = labelColor)
                Text("0h", fontSize = 9.sp, color = labelColor)
            }
        }
        DayAxisLabels(days = days, compact = days.size > 10)
    }
}

@Composable
fun Hypnogram(sleep: SleepSession, modifier: Modifier = Modifier) {
    val awakeColor = PulsrColors.awake
    val remColor = PulsrColors.rem
    val lightColor = PulsrColors.lightSleep
    val deepColor = PulsrColors.deep
    val trackColor = PulsrColors.track
    val labelColor = PulsrColors.secondaryText

    fun stageColor(stage: SleepStage): Color = when (stage) {
        SleepStage.AWAKE -> awakeColor
        SleepStage.REM -> remColor
        SleepStage.CORE, SleepStage.ASLEEP -> lightColor
        SleepStage.DEEP -> deepColor
    }

    val start = sleep.startMillis
    val span = max((sleep.endMillis - start).toDouble(), 1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            Column(
                modifier = Modifier.width(42.dp).height(130.dp),
                verticalArrangement = Arrangement.SpaceAround
            ) {
                listOf("Awake", "REM", "Light", "Deep").forEach {
                    Text(it, fontSize = 10.sp, color = labelColor)
                }
            }
            Canvas(modifier = Modifier.weight(1f).height(130.dp)) {
                val rowH = size.height / 4f
                for (r in 0..3) {
                    val y = r * rowH + rowH / 2f
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                for (seg in sleep.segments) {
                    val x0 = ((seg.startMillis - start) / span).toFloat() * size.width
                    val x1 = ((seg.endMillis - start) / span).toFloat() * size.width
                    val w = max(x1 - x0, 2.dp.toPx())
                    val y = seg.stage.depth * rowH + rowH * 0.16f
                    val h = rowH * 0.68f
                    drawRoundRect(
                        color = stageColor(seg.stage),
                        topLeft = Offset(x0, y),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 42.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(Insights.formatShortTime(sleep.startMillis), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(start + (span / 2).toLong()), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(sleep.endMillis), fontSize = 9.5.sp, color = labelColor)
        }
    }
}

@Composable
fun HeartRateChart(
    points: List<HeartRatePoint>,
    workouts: List<WorkoutSummary>,
    maxHR: Double,
    modifier: Modifier = Modifier
) {
    val lineColor = PulsrColors.strain[0]
    val trackColor = PulsrColors.track
    val labelColor = PulsrColors.secondaryText

    if (points.isEmpty()) return
    val minT = points.first().timestampMillis
    val maxT = max(points.last().timestampMillis, minT + 60_000L)
    val spanT = (maxT - minT).toDouble()
    val spanY = max(maxHR - 40.0, 40.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            Canvas(modifier = Modifier.weight(1f).height(150.dp)) {
                fun xFor(t: Long) = ((t - minT) / spanT).toFloat().coerceIn(0f, 1f) * size.width
                fun yFor(bpm: Double) = size.height * (1f - ((bpm - 40.0) / spanY).toFloat().coerceIn(0f, 1f))

                for (w in workouts) {
                    val x0 = xFor(w.startMillis)
                    val x1 = xFor(w.endMillis)
                    if (x1 > x0) {
                        drawRect(
                            color = lineColor.copy(alpha = 0.14f),
                            topLeft = Offset(x0, 0f),
                            size = Size(x1 - x0, size.height)
                        )
                    }
                }

                listOf(40.0, 90.0, 140.0, maxHR).forEach { bpm ->
                    val y = yFor(bpm)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                val path = Path()
                points.forEachIndexed { idx, p ->
                    val pt = Offset(xFor(p.timestampMillis), yFor(p.bpm))
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(path, color = lineColor, style = Stroke(width = 1.6.dp.toPx()))
            }
            Column(
                modifier = Modifier.width(34.dp).height(150.dp).padding(start = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxHR.toInt()}", fontSize = 9.sp, color = labelColor)
                Text("110", fontSize = 9.sp, color = labelColor)
                Text("40", fontSize = 9.sp, color = labelColor)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 34.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(Insights.formatShortTime(minT), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(minT + (spanT / 2).toLong()), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(maxT), fontSize = 9.5.sp, color = labelColor)
        }
    }
}

@Composable
fun ZoneBar(
    zone: Int,
    minutes: Double,
    total: Double
) {
    val strainBase = PulsrColors.strain[0]
    val zoneColor = strainBase.copy(alpha = (0.25f + zone * 0.15f).coerceAtMost(1f))
    val trackColor = PulsrColors.primaryText.copy(alpha = 0.06f)
    val frac = (minutes / max(total, 1.0)).toFloat().coerceIn(0f, 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Z$zone",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = PulsrColors.primaryText,
            modifier = Modifier.width(24.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(max(frac, 0.02f))
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(zoneColor)
            )
        }
        Text(
            text = formatHoursMinutes(minutes * 60.0),
            fontSize = 12.sp,
            color = PulsrColors.primaryText,
            style = TabularNumberStyle,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
fun StressGauge(
    value: Double,
    updatedMillis: Long?
) {
    val stressColors = PulsrColors.stress
    val activeColor = PulsrColors.stressColor(value)
    val needleColor = PulsrColors.primaryText

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val stroke = 10.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to stressColors[0],
                    0.38f to stressColors[1],
                    0.75f to stressColors[2],
                    1.0f to stressColors[0]
                ),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            // Needle tick along the arc
            val angleDeg = 135.0 + 270.0 * (value / 3.0).coerceIn(0.0, 1.0)
            val rad = Math.toRadians(angleDeg)
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rInner = size.minDimension / 2f - 14.dp.toPx()
            val rOuter = size.minDimension / 2f + 4.dp.toPx()
            drawLine(
                color = needleColor,
                start = Offset(
                    cx + (kotlin.math.cos(rad) * rInner).toFloat(),
                    cy + (kotlin.math.sin(rad) * rInner).toFloat()
                ),
                end = Offset(
                    cx + (kotlin.math.cos(rad) * rOuter).toFloat(),
                    cy + (kotlin.math.sin(rad) * rOuter).toFloat()
                ),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BigNumber(text = value.oneDecimal(), size = 54.sp)
            Text(
                text = StressLevel.from(value).label.uppercase(),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                color = activeColor
            )
            if (updatedMillis != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Last updated ${Insights.formatShortTime(updatedMillis)}",
                    fontSize = 12.sp,
                    color = PulsrColors.secondaryText
                )
            }
        }
    }
}

@Composable
fun StressDayChart(
    day: DayScores,
    modifier: Modifier = Modifier
) {
    val stressColors = PulsrColors.stress
    val strainColor = PulsrColors.strain[0]
    val trackColor = PulsrColors.track
    val sleepBandColor = PulsrColors.primaryText.copy(alpha = 0.06f)
    val labelColor = PulsrColors.secondaryText

    val points = day.stress
    if (points.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            Text("No daytime heart rate samples", color = labelColor, fontSize = 13.sp)
        }
        return
    }

    val minT = day.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val maxT = max(points.last().timestampMillis, minT + 3_600_000L)
    val spanT = (maxT - minT).toDouble()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            Canvas(modifier = Modifier.weight(1f).height(160.dp)) {
                fun xFor(t: Long) = ((t - minT) / spanT).toFloat().coerceIn(0f, 1f) * size.width
                fun yFor(v: Double) = size.height * (1f - (v / 3.0).toFloat().coerceIn(0f, 1f))

                day.raw.sleep?.let { s ->
                    val x0 = xFor(max(s.startMillis, minT))
                    val x1 = xFor(s.endMillis)
                    if (x1 > x0) {
                        drawRect(sleepBandColor, Offset(x0, 0f), Size(x1 - x0, size.height))
                    }
                }
                for (w in day.raw.workouts) {
                    val x0 = xFor(w.startMillis)
                    val x1 = xFor(w.endMillis)
                    if (x1 > x0) {
                        drawRect(strainColor.copy(alpha = 0.14f), Offset(x0, 0f), Size(x1 - x0, size.height))
                    }
                }
                listOf(0.0, 1.0, 2.0, 3.0).forEach { lvl ->
                    val y = yFor(lvl)
                    drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                val path = Path()
                points.forEachIndexed { idx, p ->
                    val pt = Offset(xFor(p.timestampMillis), yFor(p.level))
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(stressColors.reversed()),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Column(
                modifier = Modifier.width(24.dp).height(160.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("3", "2", "1", "0").forEach { Text(it, fontSize = 9.sp, color = labelColor) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 24.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(Insights.formatShortTime(minT), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(minT + (spanT / 2).toLong()), fontSize = 9.5.sp, color = labelColor)
            Text(Insights.formatShortTime(maxT), fontSize = 9.5.sp, color = labelColor)
        }
    }
}
