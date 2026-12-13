package com.pulsr.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.pulsr.android.data.RecoveryZone

val TabularNumberStyle = TextStyle(fontFeatureSettings = "tnum")

object PulsrColors {
    @Composable
    fun adaptive(light: Long, dark: Long): Color =
        if (isSystemInDarkTheme()) Color(dark) else Color(light)

    val green @Composable get() = adaptive(0xFF0DB877, 0xFF2EF2A0)
    val yellow @Composable get() = adaptive(0xFFC98F00, 0xFFFFD84D)
    val red @Composable get() = adaptive(0xFFE0364F, 0xFFFF5A6E)
    val helps @Composable get() = adaptive(0xFF0DB877, 0xFF2EF2A0)
    val hurts @Composable get() = adaptive(0xFFD9731A, 0xFFFFA845)
    val screen @Composable get() = adaptive(0xFFF2F4F7, 0xFF020306)
    val track @Composable get() = adaptive(0x170B0F14, 0x17FFFFFF)

    val sleep @Composable get() = listOf(adaptive(0xFF6B5CE6, 0xFFA9A0FF), adaptive(0xFF8B6CF0, 0xFFB49BFF))
    val strain @Composable get() = listOf(adaptive(0xFF0A8FD1, 0xFF2FD4FF), adaptive(0xFF2F5BE0, 0xFF4F7BFF))
    val stress @Composable get() = listOf(
        adaptive(0xFF1E9BD7, 0xFF5AC8FA),
        adaptive(0xFF0DB877, 0xFF30E0A1),
        adaptive(0xFFD98200, 0xFFFFB340)
    )

    val awake @Composable get() = adaptive(0xFFC9A27A, 0xFFE2B98E)
    val rem @Composable get() = adaptive(0xFFA39FF5, 0xFFC3C0FF)
    val lightSleep @Composable get() = adaptive(0xFF6F69E8, 0xFF8A85FF)
    val deep @Composable get() = adaptive(0xFF3F37B8, 0xFF5B54F0)

    val primaryText @Composable get() = if (isSystemInDarkTheme()) Color.White else Color(0xFF0B0F14)
    val secondaryText @Composable get() = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.65f) else Color(0xFF0B0F14).copy(alpha = 0.62f)
    val tertiaryText @Composable get() = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.42f) else Color(0xFF0B0F14).copy(alpha = 0.40f)

    val glassSurface @Composable get() = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f)
    val glassBorder @Composable get() = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    @Composable
    fun recoveryColor(value: Double?): Color {
        if (value == null) return Color.Gray
        return when (RecoveryZone.from(value)) {
            RecoveryZone.GREEN -> green
            RecoveryZone.YELLOW -> yellow
            RecoveryZone.RED -> red
        }
    }

    @Composable
    fun recoveryGradient(value: Double?): List<Color> {
        val c = recoveryColor(value)
        return listOf(c.copy(alpha = 0.75f), c)
    }

    @Composable
    fun stressColor(level: Double): Color {
        val list = stress
        return when {
            level < 1.0 -> list[0]
            level < 2.0 -> list[1]
            else -> list[2]
        }
    }
}

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF2EF2A0),
    secondary = Color(0xFF2FD4FF),
    tertiary = Color(0xFFA9A0FF),
    background = Color(0xFF020306),
    surface = Color(0xFF10131A),
    onBackground = Color.White,
    onSurface = Color.White
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0DB877),
    secondary = Color(0xFF0A8FD1),
    tertiary = Color(0xFF6B5CE6),
    background = Color(0xFFF2F4F7),
    surface = Color.White,
    onBackground = Color(0xFF0B0F14),
    onSurface = Color(0xFF0B0F14)
)

@Composable
fun PulsrTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
