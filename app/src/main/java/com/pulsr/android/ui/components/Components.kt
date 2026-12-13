package com.pulsr.android.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Sports
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.pulsr.android.ui.theme.TabularNumberStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.data.WorkoutKind
import com.pulsr.android.ui.theme.PulsrColors

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tint: Color? = null,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseGlass = PulsrColors.glassSurface
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            (tint ?: Color.White).copy(alpha = 0.24f),
            PulsrColors.glassBorder
        )
    )
    val bgBrush = if (tint != null) {
        Brush.verticalGradient(
            colors = listOf(
                tint.copy(alpha = 0.16f),
                baseGlass
            )
        )
    } else {
        Brush.verticalGradient(colors = listOf(baseGlass, baseGlass))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content
    )
}

@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PulsrColors.secondaryText
) {
    Text(
        text = text.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 1.4.sp,
        color = color,
        modifier = modifier
    )
}

@Composable
fun BigNumber(
    text: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    size: TextUnit = 34.sp,
    color: Color = PulsrColors.primaryText
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = text,
            fontSize = size,
            fontWeight = if (size.value > 40f) FontWeight.Thin else FontWeight.Normal,
            letterSpacing = if (size.value > 40f) (-size.value * 0.04f).sp else 0.sp,
            color = color,
            style = TabularNumberStyle
        )
        if (unit != null) {
            Text(
                text = unit,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Light,
                color = color,
                modifier = Modifier.padding(start = 2.dp, bottom = (size.value * 0.10f).dp)
            )
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = PulsrColors.primaryText,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .padding(top = 6.dp)
    )
}

enum class Trend { BETTER, WORSE, NEUTRAL }

@Composable
fun Trend.color(): Color = when (this) {
    Trend.BETTER -> PulsrColors.helps
    Trend.WORSE -> PulsrColors.hurts
    Trend.NEUTRAL -> PulsrColors.secondaryText
}

@Composable
fun ContributorRow(
    icon: ImageVector,
    title: String,
    value: String,
    arrowUp: Boolean? = null,
    trend: Trend = Trend.NEUTRAL,
    bar: Double? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PulsrColors.secondaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = PulsrColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (bar != null) {
            QualityBar(value = bar, modifier = Modifier.width(68.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = value,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = PulsrColors.primaryText,
            style = TabularNumberStyle
        )
        Spacer(Modifier.width(8.dp))
        if (arrowUp != null) {
            Icon(
                imageVector = Icons.Rounded.ChangeHistory,
                contentDescription = null,
                tint = trend.color(),
                modifier = Modifier
                    .size(11.dp)
                    .rotate(if (arrowUp) 0f else 180f)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(PulsrColors.secondaryText)
            )
        }
    }
}

@Composable
fun QualityBar(value: Double, modifier: Modifier = Modifier) {
    val level = when {
        value < 0.6 -> 0
        value < 0.85 -> 1
        else -> 2
    }
    val colors = listOf(PulsrColors.hurts, PulsrColors.primaryText.copy(alpha = 0.7f), PulsrColors.helps)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (i in 0..2) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == level) colors[level] else PulsrColors.primaryText.copy(alpha = 0.12f)
                    )
            )
        }
    }
}

@Composable
fun InsightCallout(
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(22.dp)
    val accentBlue = Color(0xFF6E7BFF)
    val accentCyan = Color(0xFF2FD4FF)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accentBlue.copy(alpha = 0.12f), shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(accentBlue.copy(alpha = 0.7f), accentCyan.copy(alpha = 0.3f))
                ),
                shape = shape
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = PulsrColors.primaryText
        )
        if (action != null && onAction != null) {
            Row(
                modifier = Modifier.clickable(onClick = onAction),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = action.uppercase(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = Color(0xFF8FA8FF)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color(0xFFB28CFF),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun HeroRing(
    value: String,
    unit: String?,
    caption: String,
    orb: OrbPalette,
    speed: Float = 1f
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HaloOrb(
            palette = orb,
            diameter = 168.dp,
            speed = speed,
            modifier = Modifier
                .padding(top = 18.dp, bottom = 14.dp)
        )
        BigNumber(text = value, unit = unit, size = 66.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = caption.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.8.sp,
            color = PulsrColors.secondaryText
        )
    }
}

@Composable
fun DetailScaffold(
    title: String,
    accent: Color,
    onBack: () -> Unit,
    bottomPadding: Dp = 100.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = accent)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PulsrColors.glassSurface)
                        .border(1.dp, PulsrColors.glassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = PulsrColors.primaryText
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title.uppercase(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        color = PulsrColors.primaryText
                    )
                }
                Spacer(Modifier.width(40.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun MetricCapsule(
    progress: Double,
    color: Color,
    value: String,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.toFloat().coerceIn(0.01f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "capsuleProgress"
    )
    val trackColor = PulsrColors.track
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(PulsrColors.glassSurface, shape)
            .border(1.dp, PulsrColors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val stroke = 4.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = value,
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                color = PulsrColors.primaryText,
                style = TabularNumberStyle
            )
            Eyebrow(text = title)
        }
    }
}

@Composable
fun ActivityRow(
    icon: ImageVector,
    tint: Color,
    badge: String,
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PulsrColors.primaryText.copy(alpha = 0.05f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .width(92.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.35f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PulsrColors.primaryText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = badge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PulsrColors.primaryText,
                style = TabularNumberStyle
            )
        }
        Text(
            text = title.uppercase(),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = PulsrColors.primaryText,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detail,
            fontSize = 12.sp,
            color = PulsrColors.secondaryText
        )
    }
}

fun workoutIcon(kind: WorkoutKind): ImageVector = when (kind) {
    WorkoutKind.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    WorkoutKind.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    WorkoutKind.CYCLING -> Icons.Rounded.DirectionsBike
    WorkoutKind.SWIMMING -> Icons.Rounded.Pool
    WorkoutKind.HIKING -> Icons.Rounded.Landscape
    WorkoutKind.YOGA, WorkoutKind.PILATES, WorkoutKind.MOBILITY -> Icons.Rounded.SelfImprovement
    WorkoutKind.STRENGTH, WorkoutKind.CORE, WorkoutKind.CROSS_TRAINING -> Icons.Rounded.FitnessCenter
    WorkoutKind.HIIT -> Icons.Rounded.Whatshot
    WorkoutKind.FOOTBALL -> Icons.Rounded.SportsSoccer
    WorkoutKind.BASKETBALL -> Icons.Rounded.SportsBasketball
    WorkoutKind.TENNIS -> Icons.Rounded.SportsTennis
    WorkoutKind.BOXING, WorkoutKind.MARTIAL_ARTS -> Icons.Rounded.SportsMma
    WorkoutKind.STAIRS -> Icons.Rounded.Stairs
    else -> Icons.Rounded.Sports
}

@Composable
fun GlassDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PulsrColors.primaryText.copy(alpha = 0.08f))
    )
}
