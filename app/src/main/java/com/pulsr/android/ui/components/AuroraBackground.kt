package com.pulsr.android.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.pulsr.android.ui.theme.PulsrColors
import kotlin.math.cos
import kotlin.math.sin

private const val FILM_GRAIN_AGSL = """
uniform float iStrength;
half4 main(float2 fragCoord) {
    float n = fract(sin(dot(floor(fragCoord), float2(12.9898, 78.233))) * 43758.5453);
    return half4(float3(n) * iStrength, iStrength * 0.35);
}
"""

/**
 * Screen background: deep near-black (or pale grey) with drifting radial aurora light and subtle grain.
 */
@Composable
fun AuroraBackground(
    accent: Color,
    secondary: Color = Color(0xFF4F7BFF),
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val screen = PulsrColors.screen
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                time = ((now - start) / 1_000_000_000.0 % 3600.0).toFloat()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screen)
    ) {
        val grainShader = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                RuntimeShader(FILM_GRAIN_AGSL)
            } else {
                null
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            fun blob(c: Color, alpha: Float, nx: Float, ny: Float, radius: Float) {
                val center = Offset(w * nx, h * ny)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c.copy(alpha = alpha), Color.Transparent),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }

            blob(accent, if (dark) 0.20f else 0.16f, 0.5f + 0.06f * sin(time * 0.05f), 0.24f, w * 0.9f)
            blob(secondary, if (dark) 0.20f else 0.12f, 0.05f * cos(time * 0.04f), 0.0f, w * 0.8f)
            blob(Color(0xFF7B6CFF), if (dark) 0.22f else 0.10f, 1.0f, 0.06f + 0.04f * sin(time * 0.06f), w * 0.8f)
            blob(accent, 0.10f, 0.5f, 1.1f, w)

            if (grainShader != null) {
                grainShader.setFloatUniform("iStrength", if (dark) 0.08f else 0.04f)
                drawRect(
                    brush = ShaderBrush(grainShader),
                    blendMode = if (dark) BlendMode.Overlay else BlendMode.Multiply
                )
            }
        }
    }
}
