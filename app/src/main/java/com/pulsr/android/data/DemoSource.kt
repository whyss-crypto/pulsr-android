package com.pulsr.android.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic synthetic data so the app can be explored without Health Connect / wearable data.
 */
class DemoSource(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : HealthDataSource {

    override suspend fun hasPermissions(): Boolean = true

    override suspend fun loadDays(count: Int, detailedDays: Int): List<RawDay> {
        val today = LocalDate.now(zoneId)
        val first = today.minusDays((count - 1).toLong())
        return (0 until count).map { i ->
            val day = first.plusDays(i.toLong())
            makeDay(day = day, detailed = i >= count - detailedDays, isToday = day == today)
        }
    }

    private fun makeDay(day: LocalDate, detailed: Boolean, isToday: Boolean): RawDay {
        val epochDay = day.toEpochDay()
        val rng = SeededRandom(seed = epochDay.toULong())
        val dow = day.dayOfWeek.value // 1=Mon ... 7=Sun
        val fitnessTrend = ((epochDay % 60L).toDouble() / 60.0).coerceAtLeast(0.0)

        val isWeekend = dow == 6 || dow == 7
        val bedHour = 22.8 + rng.normal() * 0.6 + (if (isWeekend) 0.8 else 0.0)
        val sleepHours = (7.2 + rng.normal() * 0.8).clamped(4.8, 9.3)
        val dayStartMillis = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val bedMillis = dayStartMillis + ((bedHour - 24.0) * 3_600_000.0).toLong()
        val sleep = makeSleep(bedMillis, sleepHours, rng)

        val readiness = rng.normal() + (sleepHours - 7.2) * 0.6
        val hrv = (52.0 + readiness * 9.0 + fitnessTrend * 6.0).clamped(22.0, 110.0)
        val rhr = (54.0 - readiness * 2.2 - fitnessTrend * 2.0).clamped(44.0, 70.0)
        val resp = 14.6 + rng.normal() * 0.4
        val wristTemp = 34.9 + rng.normal() * 0.15
        val spo2 = (0.965 + rng.normal() * 0.008).clamped(0.92, 1.0)
        val vo2 = 46.0 + fitnessTrend * 2.5

        // Mon/Wed/Sat runs, Tue/Thu strength, Sun cycling
        val hasRun = dow in setOf(1, 3, 6)
        val hasLift = dow in setOf(2, 4)
        val wakeMillis = sleep.endMillis
        val nowMillis = System.currentTimeMillis()
        val currentMinute = if (isToday) {
            ((nowMillis - dayStartMillis) / 60_000L).toInt().coerceIn(0, 1440)
        } else {
            1440
        }

        var steps = (if (hasRun) 12_500.0 else 7_800.0) + rng.normal() * 1500.0
        var activeEnergy = steps * 0.045 + (if (hasRun) 450.0 else if (hasLift) 280.0 else 0.0)

        val allWorkouts = mutableListOf<WorkoutSummary>()
        if (hasRun) {
            val start = dayStartMillis + ((7.2 + rng.uniform() * 0.5) * 3_600_000.0).toLong()
            val dur = ((38.0 + rng.uniform() * 20.0) * 60_000.0).toLong()
            allWorkouts.add(
                WorkoutSummary(
                    id = "demo-run-$epochDay",
                    name = "Running",
                    kind = WorkoutKind.RUNNING,
                    startMillis = start,
                    endMillis = start + dur,
                    isStrength = false,
                    energyKcal = 480.0
                )
            )
        }
        if (hasLift) {
            val start = dayStartMillis + ((18.0 + rng.uniform()) * 3_600_000.0).toLong()
            allWorkouts.add(
                WorkoutSummary(
                    id = "demo-lift-$epochDay",
                    name = "Strength",
                    kind = WorkoutKind.STRENGTH,
                    startMillis = start,
                    endMillis = start + 55L * 60_000L,
                    isStrength = true,
                    energyKcal = 310.0
                )
            )
        }
        if (dow == 7) {
            val start = dayStartMillis + (10.5 * 3_600_000.0).toLong()
            allWorkouts.add(
                WorkoutSummary(
                    id = "demo-cycle-$epochDay",
                    name = "Cycling",
                    kind = WorkoutKind.CYCLING,
                    startMillis = start,
                    endMillis = start + 95L * 60_000L,
                    isStrength = false,
                    energyKcal = 820.0
                )
            )
        }

        val workouts = allWorkouts.filter {
            ((it.startMillis - dayStartMillis) / 60_000.0) < currentMinute.toDouble()
        }

        val heartRate = if (detailed) {
            makeHeartRate(
                dayStartMillis = dayStartMillis,
                sleep = sleep,
                wakeMillis = wakeMillis,
                rhr = rhr,
                workouts = workouts,
                upToMinute = currentMinute,
                rng = rng
            )
        } else {
            emptyList()
        }

        if (isToday) {
            val fraction = currentMinute / 1440.0
            steps *= fraction
            activeEnergy *= fraction
        }

        return RawDay(
            date = day,
            sleep = sleep,
            hrv = hrv,
            restingHR = rhr,
            respiratoryRate = resp,
            wristTemperature = wristTemp,
            spo2 = spo2,
            heartRate = heartRate,
            steps = steps.coerceAtLeast(0.0),
            activeEnergy = activeEnergy.coerceAtLeast(0.0),
            workouts = workouts,
            vo2Max = vo2
        )
    }

    private fun makeSleep(startMillis: Long, hours: Double, rng: SeededRandom): SleepSession {
        val segments = mutableListOf<SleepSegment>()
        var t = startMillis
        val end = startMillis + (hours * 3_600_000.0 * 1.07).toLong()
        var cycle = 0
        while (t < end) {
            val plan = listOf(
                SleepStage.CORE to (20.0 + rng.uniform() * 15.0),
                SleepStage.DEEP to max(5.0, (if (cycle < 2) 35.0 else 10.0) + rng.normal() * 6.0),
                SleepStage.CORE to (15.0 + rng.uniform() * 10.0),
                SleepStage.REM to ((if (cycle < 2) 12.0 else 28.0) + rng.normal() * 5.0),
                SleepStage.AWAKE to (if (rng.uniform() < 0.4) 2.0 + rng.uniform() * 6.0 else 0.0)
            )
            for ((stage, minutes) in plan) {
                if (minutes <= 0.0 || t >= end) continue
                val next = minOf(t + (minutes * 60_000.0).toLong(), end)
                segments.add(SleepSegment(stage = stage, startMillis = t, endMillis = next))
                t = next
            }
            cycle += 1
        }
        return SleepSession(segments)
    }

    private fun makeHeartRate(
        dayStartMillis: Long,
        sleep: SleepSession,
        wakeMillis: Long,
        rhr: Double,
        workouts: List<WorkoutSummary>,
        upToMinute: Int,
        rng: SeededRandom
    ): List<HeartRatePoint> {
        val points = mutableListOf<HeartRatePoint>()
        var drift = 0.0
        val nextBedMillis = sleep.startMillis + 86_400_000L
        val limit = minOf(upToMinute, 1440)
        for (m in 0 until limit) {
            val t = dayStartMillis + m * 60_000L
            drift = drift * 0.9 + rng.normal() * 1.5
            val workout = workouts.firstOrNull { t in it.startMillis..it.endMillis }
            var bpm = when {
                workout != null -> {
                    val progress = ((t - workout.startMillis).toDouble() / max(workout.durationSec * 1000.0, 1.0))
                    val base = when {
                        workout.isStrength -> 118.0
                        workout.name == "Cycling" -> 138.0
                        else -> 152.0
                    }
                    base + 18.0 * sin(progress * PI) + rng.normal() * (if (workout.isStrength) 14.0 else 5.0)
                }
                t < wakeMillis || t >= nextBedMillis -> {
                    rhr - 3.0 + drift * 0.5
                }
                else -> {
                    val hour = m / 60.0
                    val busy = if (hour in 9.0..12.0 || hour in 14.0..17.0) 24.0 else 14.0
                    var awakeBpm = rhr + busy + max(drift, -6.0) * 2.0
                    if (hour in 8.4..8.8 || hour in 18.2..18.6) {
                        awakeBpm = rhr + 48.0 + drift
                    }
                    if (rng.uniform() < 0.02) {
                        awakeBpm += 25.0
                    }
                    awakeBpm
                }
            }
            val sampled = workout != null || m % 5 == 0
            if (sampled) {
                points.add(HeartRatePoint(t, bpm.clamped(40.0, 200.0)))
            }
        }
        return points
    }
}

class SeededRandom(seed: ULong) {
    private var state: ULong = (seed * 0x9E3779B97F4A7C15uL) or 1uL

    fun next(): ULong {
        state = state xor (state shl 13)
        state = state xor (state shr 7)
        state = state xor (state shl 17)
        return state
    }

    fun uniform(): Double = (next() % 1_000_000uL).toDouble() / 1_000_000.0

    fun normal(): Double {
        val u1 = max(uniform(), 1e-9)
        val u2 = uniform()
        return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
    }
}
