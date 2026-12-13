package com.pulsr.android.engine

import com.pulsr.android.data.Baseline
import com.pulsr.android.data.BodyAgeFactor
import com.pulsr.android.data.BodyAgeResult
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.HeartRatePoint
import com.pulsr.android.data.RawDay
import com.pulsr.android.data.RecoveryZone
import com.pulsr.android.data.Sex
import com.pulsr.android.data.SleepSession
import com.pulsr.android.data.StressPoint
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.WorkoutSummary
import com.pulsr.android.data.clamped
import com.pulsr.android.data.oneDecimal
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * All scoring lives here as pure functions over [RawDay] values.
 * Formulas match Pulsr's documented algorithms (docs/ALGORITHMS.md).
 */
object ScoreEngine {
    const val BASELINE_WINDOW = 30
    const val CALIBRATION_NIGHTS = 7

    data class StrainResult(
        val strain: Double,
        val zoneMinutes: List<Double>,
        val perWorkout: Map<String, Double>
    )

    /**
     * [days] must be sorted oldest -> newest. Each day is scored against the days before it.
     */
    fun score(
        days: List<RawDay>,
        profile: UserProfile,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DayScores> {
        val result = mutableListOf<DayScores>()
        for (i in days.indices) {
            val raw = days[i]
            val history = days.subList(max(0, i - BASELINE_WINDOW), i)

            val hrvBase = baseline(
                history.mapNotNull { it.hrv?.takeIf { v -> v > 0 }?.let(::ln) },
                prior = Baseline(mean = ln(45.0), sd = 0.30, samples = 0)
            )
            val rhrBase = baseline(
                history.mapNotNull { it.restingHR },
                prior = Baseline(mean = 60.0, sd = 5.0, samples = 0)
            )
            val respBase = baseline(
                history.mapNotNull { it.respiratoryRate },
                prior = Baseline(mean = 15.0, sd = 1.0, samples = 0)
            )
            val tempBase = baseline(
                history.mapNotNull { it.wristTemperature },
                prior = null
            )
            val isCalibrating = history.count { it.hrv != null } < CALIBRATION_NIGHTS

            val effectiveRhr = raw.restingHR ?: rhrBase?.mean ?: 60.0
            val strainRes = strain(
                heartRate = raw.heartRate,
                restingHR = effectiveRhr,
                profile = profile,
                workouts = raw.workouts
            )
            val strengthMin = raw.workouts.filter { it.isStrength }.sumOf { it.durationSec } / 60.0

            val previous = result.lastOrNull()
            val sleepNeedSec = sleepNeed(
                profile = profile,
                previousStrain = previous?.strain,
                recent = result.takeLast(3)
            )

            var hoursVsNeeded: Double? = null
            var sleepEfficiency: Double? = null
            var sleepConsistency: Double? = null
            var sleepPerformance: Double? = null

            val sleep = raw.sleep
            if (sleep != null) {
                val priorSleeps = history.takeLast(4).mapNotNull { it.sleep }
                hoursVsNeeded = minOf(1.0, sleep.asleepSec / sleepNeedSec)
                sleepEfficiency = if (sleep.inBedSec > 0) sleep.asleepSec / sleep.inBedSec else null
                sleepConsistency = consistency(sleep, priorSleeps, zoneId)
                sleepPerformance = 100.0 * (
                    0.6 * (hoursVsNeeded ?: 0.0) +
                        0.2 * (sleepConsistency ?: 0.7) +
                        0.2 * (sleepEfficiency ?: 0.85)
                    )
            }

            val rec = recovery(
                raw = raw,
                hrvBase = hrvBase,
                rhrBase = rhrBase,
                respBase = respBase,
                sleepPerformance = sleepPerformance
            )

            val stressPoints = stress(
                heartRate = raw.heartRate,
                restingHR = effectiveRhr,
                maxHR = profile.maxHeartRate,
                sleep = raw.sleep,
                workouts = raw.workouts
            )

            result.add(
                DayScores(
                    raw = raw,
                    recovery = rec,
                    hrvBaseline = hrvBase,
                    rhrBaseline = rhrBase,
                    respBaseline = respBase,
                    tempBaseline = tempBase,
                    isCalibrating = isCalibrating,
                    sleepPerformance = sleepPerformance,
                    sleepNeedSec = sleepNeedSec,
                    hoursVsNeeded = hoursVsNeeded,
                    sleepConsistency = sleepConsistency,
                    sleepEfficiency = sleepEfficiency,
                    strain = strainRes.strain,
                    zoneMinutes = strainRes.zoneMinutes,
                    strengthMinutes = strengthMin,
                    workoutStrain = strainRes.perWorkout,
                    stress = stressPoints
                )
            )
        }
        return result
    }

    /**
     * Mean / SD of recent values, shrunk toward a population prior while there are few samples.
     */
    fun baseline(values: List<Double>, prior: Baseline?): Baseline? {
        val n = values.size.toDouble()
        if (n == 0.0 && prior == null) return null
        val k = 4.0
        val sampleMean = if (n > 0) values.sum() / n else 0.0
        val sampleVar = if (n > 1) values.sumOf { (it - sampleMean).pow(2) } / (n - 1.0) else 0.0
        if (prior == null) {
            if (values.size < 3) return null
            return Baseline(mean = sampleMean, sd = max(sqrt(sampleVar), 0.1), samples = values.size)
        }
        val mean = (n * sampleMean + k * prior.mean) / (n + k)
        val variance = (max(n - 1.0, 0.0) * sampleVar + k * prior.sd * prior.sd) / (max(n - 1.0, 0.0) + k)
        return Baseline(mean = mean, sd = max(sqrt(variance), prior.sd * 0.35), samples = values.size)
    }

    fun recovery(
        raw: RawDay,
        hrvBase: Baseline?,
        rhrBase: Baseline?,
        respBase: Baseline?,
        sleepPerformance: Double?
    ): Double? {
        val hrv = raw.hrv?.takeIf { it > 0 } ?: return null
        if (hrvBase == null) return null

        var composite = 0.55 * hrvBase.z(ln(hrv)).clamped(-3.0, 3.0)
        var weight = 0.55

        val rhr = raw.restingHR
        if (rhr != null && rhrBase != null) {
            composite += 0.25 * -rhrBase.z(rhr).clamped(-3.0, 3.0)
            weight += 0.25
        }

        val resp = raw.respiratoryRate
        if (resp != null && respBase != null) {
            composite += 0.05 * -abs(respBase.z(resp)).clamped(0.0, 3.0)
            weight += 0.05
        }

        if (sleepPerformance != null) {
            composite += 0.15 * ((sleepPerformance / 100.0 - 0.85) / 0.12).clamped(-3.0, 2.0)
            weight += 0.15
        }

        composite /= weight
        return (100.0 / (1.0 + exp(-(1.25 * composite + 0.35)))).clamped(1.0, 99.0)
    }

    fun strain(
        heartRate: List<HeartRatePoint>,
        restingHR: Double,
        profile: UserProfile,
        workouts: List<WorkoutSummary>
    ): StrainResult {
        val minutes = fillGaps(heartRate)
        val maxHR = profile.maxHeartRate
        val (a, b) = if (profile.sex == Sex.FEMALE) 0.86 to 1.67 else 0.64 to 1.92
        var trimp = 0.0
        val zones = MutableList(6) { 0.0 }
        val perWorkoutTrimp = mutableMapOf<String, Double>()

        val hrSpan = max(maxHR - restingHR, 1.0)
        for (p in minutes) {
            val z = zoneIndex(p.bpm, maxHR)
            zones[z] += 1.0
            val hrr = ((p.bpm - restingHR) / hrSpan).clamped(0.0, 1.0)
            if (hrr < 0.25) continue
            val load = hrr * a * exp(b * hrr)
            trimp += load
            val workout = workouts.firstOrNull { p.timestampMillis in it.startMillis..it.endMillis }
            if (workout != null) {
                perWorkoutTrimp[workout.id] = (perWorkoutTrimp[workout.id] ?: 0.0) + load
            }
        }
        return StrainResult(
            strain = strainScale(trimp),
            zoneMinutes = zones,
            perWorkout = perWorkoutTrimp.mapValues { strainScale(it.value) }
        )
    }

    fun strainScale(trimp: Double): Double = 21.0 * (1.0 - exp(-trimp / 125.0))

    fun zoneIndex(bpm: Double, maxHR: Double): Int {
        val pct = bpm / max(maxHR, 1.0)
        return when {
            pct < 0.5 -> 0
            pct < 0.6 -> 1
            pct < 0.7 -> 2
            pct < 0.8 -> 3
            pct < 0.9 -> 4
            else -> 5
        }
    }

    fun fillGaps(points: List<HeartRatePoint>): List<HeartRatePoint> {
        if (points.size <= 1) return points
        val out = ArrayList<HeartRatePoint>(points.size * 2)
        for (i in 0 until points.size - 1) {
            val p = points[i]
            val next = points[i + 1]
            out.add(p)
            val gapMin = ((next.timestampMillis - p.timestampMillis) / 60_000L).toInt()
            if (gapMin in 2..10) {
                for (m in 1 until gapMin) {
                    val t = m.toDouble() / gapMin.toDouble()
                    out.add(
                        HeartRatePoint(
                            timestampMillis = p.timestampMillis + m * 60_000L,
                            bpm = p.bpm + (next.bpm - p.bpm) * t
                        )
                    )
                }
            }
        }
        out.add(points.last())
        return out
    }

    fun strainTarget(recovery: Double?): ClosedFloatingPointRange<Double> {
        if (recovery == null) return 10.0..14.0
        return when (RecoveryZone.from(recovery)) {
            RecoveryZone.GREEN -> 14.0..18.0
            RecoveryZone.YELLOW -> 10.0..14.0
            RecoveryZone.RED -> 4.0..10.0
        }
    }

    fun sleepNeed(
        profile: UserProfile,
        previousStrain: Double?,
        recent: List<DayScores>
    ): Double {
        var hours = profile.sleepGoalHours
        if (previousStrain != null && previousStrain > 10.0) {
            hours += (previousStrain - 10.0) * 0.06
        }
        val debt = recent.mapNotNull { d ->
            val slept = d.raw.sleep?.asleepSec ?: return@mapNotNull null
            max(0.0, profile.sleepGoalHours * 3600.0 - slept) / 3600.0
        }.sum()
        hours += minOf(debt * 0.25, 1.5)
        return hours * 3600.0
    }

    fun consistency(
        sleep: SleepSession,
        previous: List<SleepSession>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Double? {
        if (previous.isEmpty()) return null
        fun minuteOfDay(millis: Long): Double {
            val zdt = Instant.ofEpochMilli(millis).atZone(zoneId)
            var m = (zdt.hour * 60 + zdt.minute).toDouble()
            if (m < 12 * 60) m += 24 * 60
            return m
        }
        fun wakeMinute(millis: Long): Double {
            val zdt = Instant.ofEpochMilli(millis).atZone(zoneId)
            return (zdt.hour * 60 + zdt.minute).toDouble()
        }
        val bedDev = previous.sumOf { abs(minuteOfDay(it.startMillis) - minuteOfDay(sleep.startMillis)) } / previous.size
        val wakeDev = previous.sumOf { abs(wakeMinute(it.endMillis) - wakeMinute(sleep.endMillis)) } / previous.size
        return (1.0 - (bedDev + wakeDev) / 2.0 / 120.0).clamped(0.0, 1.0)
    }

    fun recommendedBedtimeMillis(
        days: List<DayScores>,
        needSec: Double,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val wakes = days.takeLast(7).mapNotNull { it.raw.sleep?.endMillis }
        if (wakes.isEmpty()) return null
        val avgMin = wakes.sumOf { millis ->
            val zdt = Instant.ofEpochMilli(millis).atZone(zoneId)
            (zdt.hour * 60 + zdt.minute).toDouble()
        } / wakes.size
        val tomorrowStart = java.time.LocalDate.now(zoneId).plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val wakeMillis = tomorrowStart + (avgMin * 60_000.0).toLong()
        return wakeMillis - ((needSec / 0.92) * 1000.0).toLong()
    }

    fun stress(
        heartRate: List<HeartRatePoint>,
        restingHR: Double,
        maxHR: Double,
        sleep: SleepSession?,
        workouts: List<WorkoutSummary>
    ): List<StressPoint> {
        if (heartRate.isEmpty()) return emptyList()
        val span = max(0.35 * (maxHR - restingHR), 1.0)
        val buckets = mutableMapOf<Long, MutableList<Double>>()
        for (p in heartRate) {
            val level = when {
                sleep != null && p.timestampMillis in sleep.startMillis..sleep.endMillis ->
                    (0.6 * (p.bpm - restingHR) / span).clamped(0.0, 1.0)
                workouts.any { p.timestampMillis in it.startMillis..it.endMillis } ->
                    continue
                else ->
                    3.0 * ((p.bpm - restingHR - 5.0) / span).clamped(0.0, 1.0)
            }
            val bucket = (floor(p.timestampMillis / 900_000.0) * 900_000.0).toLong()
            buckets.getOrPut(bucket) { mutableListOf() }.add(level)
        }
        return buckets.entries
            .sortedBy { it.key }
            .map { (ts, vals) -> StressPoint(ts, vals.sum() / vals.size) }
    }

    fun bodyAge(days: List<DayScores>, profile: UserProfile): BodyAgeResult? {
        val recent = days.takeLast(30)
        if (recent.size < 7) return null
        val age = profile.age.toDouble()
        val factors = mutableListOf<BodyAgeFactor>()

        val vo2 = recent.mapNotNull { it.raw.vo2Max }.lastOrNull()
        if (vo2 != null) {
            val norm = (if (profile.sex == Sex.FEMALE) 43.0 else 50.0) - 0.32 * max(age - 20.0, 0.0)
            factors.add(BodyAgeFactor("VO₂ Max", vo2.oneDecimal(), (-(vo2 - norm) * 0.45).clamped(-6.0, 6.0)))
        }

        val rhrs = recent.mapNotNull { it.raw.restingHR }
        if (rhrs.isNotEmpty()) {
            val rhr = rhrs.sum() / rhrs.size
            factors.add(BodyAgeFactor("Resting Heart Rate", "${rhr.roundToInt()} bpm", ((rhr - 62.0) * 0.15).clamped(-3.0, 4.0)))
        }

        val hrvs = recent.mapNotNull { it.raw.hrv }
        if (hrvs.isNotEmpty()) {
            val hrv = hrvs.sum() / hrvs.size
            val norm = max(55.0 - 0.6 * (age - 20.0), 20.0)
            factors.add(BodyAgeFactor("Heart Rate Variability", "${hrv.roundToInt()} ms", (-(hrv - norm) * 0.06).clamped(-3.0, 3.0)))
        }

        val sleeps = recent.mapNotNull { it.raw.sleep?.asleepSec?.div(3600.0) }
        if (sleeps.isNotEmpty()) {
            val avg = sleeps.sum() / sleeps.size
            val years = if (avg < 7.0) (7.0 - avg) * 1.2 else -0.5
            factors.add(BodyAgeFactor("Sleep Duration", "${avg.oneDecimal()} h", years))
        }

        val consistencies = recent.mapNotNull { it.sleepConsistency }
        if (consistencies.isNotEmpty()) {
            val c = consistencies.sum() / consistencies.size
            factors.add(BodyAgeFactor("Sleep Consistency", "${(c * 100).roundToInt()}%", (0.8 - c) * 4.0))
        }

        val avgSteps = recent.sumOf { it.raw.steps } / recent.size
        factors.add(
            BodyAgeFactor(
                "Daily Steps",
                "${avgSteps.roundToInt()}",
                (-(avgSteps - 7000.0) / 1000.0 * 0.25).clamped(-1.5, 2.0)
            )
        )

        val zone2 = recent.sumOf { it.zoneMinutes[2] + it.zoneMinutes[3] } / recent.size * 7.0
        factors.add(
            BodyAgeFactor(
                "Zone 2–3 per week",
                "${zone2.toInt()} min",
                (-(zone2 - 150.0) / 60.0 * 0.4).clamped(-2.0, 2.0)
            )
        )

        val delta = factors.sumOf { it.years }.clamped(-12.0, 12.0)
        return BodyAgeResult(
            chronological = age,
            bodyAge = age + delta,
            factors = factors.sortedBy { it.years }
        )
    }
}
