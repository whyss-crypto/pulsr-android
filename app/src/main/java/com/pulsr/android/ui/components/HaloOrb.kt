package com.pulsr.android.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import com.pulsr.android.data.RecoveryZone
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

sealed interface OrbPalette {
    data class Recovery(val value: Double?) : OrbPalette
    data object Spectral : OrbPalette
    data object Sleep : OrbPalette
    data object Strain : OrbPalette

    fun hexList(): List<Long> = when (this) {
        is Recovery -> when (value?.let { RecoveryZone.from(it) }) {
            RecoveryZone.YELLOW -> listOf(0xFFFFD84D, 0xFFFF8A3D, 0xFFFF5FA2, 0xFF7B6CFF)
            RecoveryZone.RED -> listOf(0xFFFF4D6A, 0xFFFF8A3D, 0xFFB44BFF, 0xFFFF2D9B)
            else -> listOf(0xFF2FD4FF, 0xFF2EF2A0, 0xFF7B6CFF, 0xFFFFB25B)
        }
        Spectral -> listOf(0xFF3D7BFF, 0xFFFF4FD8, 0xFF2FE6FF, 0xFFFF8A1F)
        Sleep -> listOf(0xFF8C7BFF, 0xFF5AD8FF, 0xFFC08BFF, 0xFF3D5BFF)
        Strain -> listOf(0xFF2FD4FF, 0xFF3D6BFF, 0xFF00F0FF, 0xFF9C7BFF)
    }

    fun colors(light: Boolean): List<Color> =
        hexList().map { hex ->
            val base = Color(hex)
            if (light) lerp(base, Color.Black, 0.22f) else base
        }
}

private object OrbBeat {
    const val PERIOD = 60.0 / 52.0

    fun value(t: Double): Float {
        val ph = t % PERIOD
        fun g(x: Double, c: Double, w: Double) = exp(-((x - c) / w).pow(2.0))
        return min(1.0, g(ph, 0.0, 0.07) + g(ph, PERIOD, 0.07) + 0.55 * g(ph, 0.3, 0.08)).toFloat()
    }
}

private const val HALO_ORB_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iBeat;
uniform float iLightMode;
uniform float iSpread;
uniform float3 iC0;
uniform float3 iC1;
uniform float3 iC2;
uniform float3 iC3;

float orbBand(float2 q, float t, float amp, float fr, float sp, float ph, float th) {
    float x = q.x;
    float env = pow(clamp(1.0 - x * x, 0.0, 1.0), 1.35);
    float y0 = env * (amp * sin(fr * x + t * sp + ph) + amp * 0.38 * sin(fr * 2.1 * x - t * sp * 1.35 + ph * 1.7));
    float h = th * (0.6 + 0.4 * sin(1.3 * x + t * 0.75 + ph)) * env + 0.012;
    float d = (q.y - y0) / h;
    float crest = exp(-d * d * 1.5);
    float under = q.y < y0 ? exp((q.y - y0) / (h * 3.2 + 0.03)) * 0.42 : 0.0;
    return (crest + under) * env;
}

half4 main(float2 fragCoord) {
    float scale = 1.8;
    float2 p = (fragCoord / iResolution * 2.0 - 1.0) * scale;
    p.y = -p.y;
    float t = iTime;
    float r = length(p);
    float rc = min(r, 1.0);
    float2 q = p * (1.0 + 0.22 * rc * rc);

    float amp = 0.24 * (0.75 + 0.3 * iBeat);
    float3 L = iC0 * orbBand(q, t, amp, 2.3, 0.85, 0.0, 0.15)
             + iC1 * orbBand(q, t, amp * 0.85, 2.9, -0.7, 1.9, 0.13)
             + iC2 * orbBand(q, t, amp * 1.1, 1.9, 0.52, 3.7, 0.11)
             + iC3 * orbBand(q, t, amp * 0.65, 3.4, 1.05, 5.2, 0.075) * 0.7;

    float3 F = float3(0.0);
    for (int k = 0; k < 3; k++) {
        float fk = float(k);
        float2 c = float2(0.42 * sin(t * 0.29 + fk * 2.1), 0.26 * cos(t * 0.25 + fk * 1.7) - 0.04);
        float3 ck = k == 0 ? iC0 : (k == 1 ? iC1 : iC2);
        F += ck * exp(-dot(q - c, q - c) * 2.2);
    }
    L += F * 0.08;

    float lum = dot(L, float3(0.3333));
    L += float3(1.0) * smoothstep(1.15, 2.6, lum) * 0.55;
    L *= 0.78 + 0.36 * iBeat;

    float m = 1.0 - smoothstep(0.8075, 1.35, r);
    float3 tint = (iC0 + iC1 + iC2) * 0.3333;
    float ang = atan(p.y, p.x);
    float3 spectral = 0.55 + 0.45 * cos(6.2831 * (float3(0.0, 0.33, 0.67) + ang * 0.32 + t * 0.03));
    float side = exp(-pow(p.y * 2.2, 2.0));
    float vol = pow(clamp(1.0 - r / 1.1225, 0.0, 1.0), 1.15) * (0.75 - 0.25 * p.y);
    L += mix(tint, float3(1.0), 0.15) * vol * 0.22;
    L += mix(spectral, tint, 0.4) * exp(-pow((r - 0.96) / 0.11, 2.0)) * 0.38 * (0.35 + 0.65 * side) * (0.8 + 0.4 * iBeat);

    float glow = exp(-pow(max(r - 0.15, 0.0) / iSpread, 1.6)) * (1.0 - smoothstep(1.4, 1.8, r));
    float gA = glow * mix(0.30, 0.22, iLightMode) * (0.7 + 0.5 * iBeat);

    float3 light = L * m;
    float lA = clamp(max(max(light.r, light.g), light.b), 0.0, 1.0);
    if (iLightMode > 0.5) {
        light *= 1.05;
        lA = clamp(lA * 1.1, 0.0, 1.0);
    }

    float3 col = light + tint * gA * (1.0 - lA);
    float a = lA + gA * (1.0 - lA);
    return half4(min(col, float3(1.0)), clamp(a, 0.0, 1.0));
}
"""

/**
 * The living Halo recovery orb: ribbons of light inside a glowing volume,
 * rendered with an AGSL RuntimeShader on Android 13+ and Canvas fallback on older APIs.
 */
@Composable
fun HaloOrb(
    palette: OrbPalette,
    diameter: Dp,
    modifier: Modifier = Modifier,
    energy: Float = 0.5f,
    speed: Float = 1.0f,
    forceDark: Boolean = false
) {
    val light = !forceDark && !isSystemInDarkTheme()
    val colors = remember(palette, light) { palette.colors(light) }
    var elapsedSec by remember { mutableFloatStateOf(2.2f) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsedSec = ((now - startNanos) / 1_000_000_000.0 % 3600.0).toFloat()
            }
        }
    }

    val beat = OrbBeat.value(elapsedSec.toDouble())
    val spread = 0.6f * (0.85f + 0.3f * energy)
    val shaderTime = elapsedSec * speed

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shader = remember { RuntimeShader(HALO_ORB_AGSL) }
            Canvas(modifier = Modifier.requiredSize(diameter * 1.8f)) {
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", shaderTime)
                shader.setFloatUniform("iBeat", beat)
                shader.setFloatUniform("iLightMode", if (light) 1f else 0f)
                shader.setFloatUniform("iSpread", spread)
                shader.setFloatUniform("iC0", colors[0].red, colors[0].green, colors[0].blue)
                shader.setFloatUniform("iC1", colors[1].red, colors[1].green, colors[1].blue)
                shader.setFloatUniform("iC2", colors[2].red, colors[2].green, colors[2].blue)
                shader.setFloatUniform("iC3", colors[3].red, colors[3].green, colors[3].blue)
                drawRect(brush = ShaderBrush(shader))
            }
        } else {
            Canvas(modifier = Modifier.requiredSize(diameter * 1.8f)) {
                drawCanvasOrb(
                    time = shaderTime.toDouble(),
                    beat = beat.toDouble(),
                    colors = colors,
                    diameterPx = size.minDimension / 1.8f
                )
            }
        }
    }
}

private fun DrawScope.drawCanvasOrb(
    time: Double,
    beat: Double,
    colors: List<Color>,
    diameterPx: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = diameterPx / 2f
    val tint = colors[1]

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                tint.copy(alpha = (0.34 + 0.20 * beat).toFloat()),
                tint.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = r * 1.7f
        ),
        radius = r * 1.7f,
        center = Offset(cx, cy)
    )

    val specs = listOf(
        floatArrayOf(2.3f, 0.85f, 0f, 0.15f, 1f),
        floatArrayOf(2.9f, -0.7f, 1.9f, 0.13f, 0.85f),
        floatArrayOf(1.9f, 0.52f, 3.7f, 0.11f, 1.1f)
    )

    for (i in specs.indices) {
        val s = specs[i]
        val amp = 0.24 * (0.75 + 0.3 * beat) * s[4]
        val path = Path()
        val bottom = ArrayList<Offset>(41)
        for (step in 0..40) {
            val x = -1.0 + 2.0 * step / 40.0
            val env = (1.0 - x * x).coerceAtLeast(0.0).pow(1.35)
            val wave1 = sin(s[0] * x + time * s[1] + s[2])
            val wave2 = sin(s[0] * 2.1 * x - time * s[1] * 1.35 + s[2] * 1.7)
            val y0 = env * amp * (wave1 + 0.38 * wave2)
            val h = (s[3] * env + 0.012) * 0.9
            val px = cx + (x * r).toFloat()
            val topY = cy - ((y0 + h) * r).toFloat()
            val botY = cy - ((y0 - h) * r).toFloat()
            if (step == 0) path.moveTo(px, topY) else path.lineTo(px, topY)
            bottom.add(Offset(px, botY))
        }
        for (pt in bottom.asReversed()) {
            path.lineTo(pt.x, pt.y)
        }
        path.close()
        drawPath(path = path, color = colors[i].copy(alpha = 0.85f), blendMode = BlendMode.Plus)
    }
}
