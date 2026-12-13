package com.pulsr.android.engine

import com.pulsr.android.data.Baseline
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.oneDecimal
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

enum class VitalIcon { HRV, RHR, RESPIRATORY, SPO2, TEMPERATURE }

data class HealthMetric(
    val name: String,
    val icon: VitalIcon,
    val value: String,
    val range: String,
    val inRange: Boolean
)

object HealthMonitor {
    fun metrics(d: DayScores): List<HealthMetric> {
        val out = mutableListOf<HealthMetric>()

        fun addMetric(
            name: String,
            icon: VitalIcon,
            value: Double?,
            base: Baseline?,
            format: (Double) -> String
        ) {
            if (value == null) return
            if (base != null) {
                val lo = base.mean - 2.0 * base.sd
                val hi = base.mean + 2.0 * base.sd
                out.add(
                    HealthMetric(
                        name = name,
                        icon = icon,
                        value = format(value),
                        range = "${format(lo)}–${format(hi)}",
                        inRange = value in lo..hi
                    )
                )
            } else {
                out.add(
                    HealthMetric(
                        name = name,
                        icon = icon,
                        value = format(value),
                        range = "learning",
                        inRange = true
                    )
                )
            }
        }

        val hrv = d.raw.hrv
        val hrvBase = d.hrvBaseline
        if (hrv != null && hrvBase != null) {
            val lo = exp(hrvBase.mean - 2.0 * hrvBase.sd)
            val hi = exp(hrvBase.mean + 2.0 * hrvBase.sd)
            out.add(
                HealthMetric(
                    name = "Heart Rate Variability",
                    icon = VitalIcon.HRV,
                    value = "${hrv.roundToInt()} ms",
                    range = "${lo.roundToInt()}–${hi.roundToInt()}",
                    inRange = hrv in lo..hi
                )
            )
        }

        addMetric("Resting Heart Rate", VitalIcon.RHR, d.raw.restingHR, d.rhrBaseline) {
            "${it.roundToInt()}"
        }
        addMetric("Respiratory Rate", VitalIcon.RESPIRATORY, d.raw.respiratoryRate, d.respBaseline) {
            it.oneDecimal()
        }

        d.raw.spo2?.let { spo2 ->
            out.add(
                HealthMetric(
                    name = "Blood Oxygen",
                    icon = VitalIcon.SPO2,
                    value = "${(spo2 * 100).roundToInt()}%",
                    range = "95–100%",
                    inRange = spo2 >= 0.94
                )
            )
        }

        d.raw.wristTemperature?.let { temp ->
            val b = d.tempBaseline
            if (b != null) {
                val delta = temp - b.mean
                out.add(
                    HealthMetric(
                        name = "Skin Temperature",
                        icon = VitalIcon.TEMPERATURE,
                        value = "%+.1f°".format(delta),
                        range = "±0.5°",
                        inRange = abs(delta) <= 0.5
                    )
                )
            } else {
                out.add(
                    HealthMetric(
                        name = "Skin Temperature",
                        icon = VitalIcon.TEMPERATURE,
                        value = "%.1f°".format(temp),
                        range = "learning",
                        inRange = true
                    )
                )
            }
        }

        return out
    }
}
