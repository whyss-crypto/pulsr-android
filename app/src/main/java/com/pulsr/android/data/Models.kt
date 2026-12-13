package com.pulsr.android.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

enum class SleepStage(val title: String, val depth: Int) {
    AWAKE("Awake", 0),
    REM("REM", 1),
    CORE("Light", 2),
    DEEP("Deep", 3),
    ASLEEP("Asleep", 2)
}

data class SleepSegment(
    val stage: SleepStage,
    val startMillis: Long,
    val endMillis: Long
) {
    val durationSec: Double
        get() = ((endMillis - startMillis).coerceAtLeast(0L)) / 1000.0
}

data class SleepSession(
    val segments: List<SleepSegment>
) {
    val startMillis: Long
        get() = segments.minOfOrNull { it.startMillis } ?: 0L

    val endMillis: Long
        get() = segments.maxOfOrNull { it.endMillis } ?: 0L

    val inBedSec: Double
        get() = ((endMillis - startMillis).coerceAtLeast(0L)) / 1000.0

    val asleepSec: Double
        get() = segments.filter { it.stage != SleepStage.AWAKE }.sumOf { it.durationSec }

    val hasStages: Boolean
        get() = segments.any { it.stage == SleepStage.REM || it.stage == SleepStage.CORE || it.stage == SleepStage.DEEP }

    fun durationOf(stage: SleepStage): Double =
        segments.filter { it.stage == stage }.sumOf { it.durationSec }

    /** Deep + REM share of total sleep. */
    val restorativeShare: Double?
        get() = if (hasStages && asleepSec > 0) {
            (durationOf(SleepStage.DEEP) + durationOf(SleepStage.REM)) / asleepSec
        } else {
            null
        }
}

data class HeartRatePoint(
    val timestampMillis: Long,
    val bpm: Double
)

enum class WorkoutKind {
    RUNNING, WALKING, CYCLING, SWIMMING, HIKING, YOGA, ROWING,
    ELLIPTICAL, HIIT, STRENGTH, CORE, CROSS_TRAINING,
    FOOTBALL, BASKETBALL, TENNIS, BOXING, MARTIAL_ARTS,
    DANCE, PILATES, STAIRS, MOBILITY, WORKOUT
}

data class WorkoutSummary(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: WorkoutKind,
    val startMillis: Long,
    val endMillis: Long,
    val isStrength: Boolean,
    val energyKcal: Double? = null
) {
    val durationSec: Double
        get() = ((endMillis - startMillis).coerceAtLeast(0L)) / 1000.0
}

data class RawDay(
    val date: LocalDate,
    val sleep: SleepSession? = null,
    val hrv: Double? = null,
    val restingHR: Double? = null,
    val respiratoryRate: Double? = null,
    val wristTemperature: Double? = null,
    val spo2: Double? = null,
    val heartRate: List<HeartRatePoint> = emptyList(),
    val steps: Double = 0.0,
    val activeEnergy: Double = 0.0,
    val workouts: List<WorkoutSummary> = emptyList(),
    val vo2Max: Double? = null
)

enum class RecoveryZone {
    RED, YELLOW, GREEN;

    companion object {
        fun from(recovery: Double): RecoveryZone = when {
            recovery >= 67.0 -> GREEN
            recovery >= 34.0 -> YELLOW
            else -> RED
        }
    }
}

data class StressPoint(
    val timestampMillis: Long,
    val level: Double
)

enum class StressLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun from(value: Double): StressLevel = when {
            value < 1.0 -> LOW
            value < 2.0 -> MEDIUM
            else -> HIGH
        }
    }
}

data class Baseline(
    val mean: Double,
    val sd: Double,
    val samples: Int
) {
    fun z(value: Double): Double = (value - mean) / maxOf(sd, 0.0001)
}

data class DayScores(
    val raw: RawDay,
    val recovery: Double? = null,
    val hrvBaseline: Baseline? = null,
    val rhrBaseline: Baseline? = null,
    val respBaseline: Baseline? = null,
    val tempBaseline: Baseline? = null,
    val isCalibrating: Boolean = true,
    val sleepPerformance: Double? = null,
    val sleepNeedSec: Double = 8.0 * 3600.0,
    val hoursVsNeeded: Double? = null,
    val sleepConsistency: Double? = null,
    val sleepEfficiency: Double? = null,
    val strain: Double = 0.0,
    val zoneMinutes: List<Double> = List(6) { 0.0 },
    val strengthMinutes: Double = 0.0,
    val workoutStrain: Map<String, Double> = emptyMap(),
    val stress: List<StressPoint> = emptyList()
) {
    val date: LocalDate get() = raw.date
    val latestStress: Double? get() = stress.lastOrNull()?.level
}

data class BodyAgeFactor(
    val name: String,
    val value: String,
    val years: Double
)

data class BodyAgeResult(
    val chronological: Double,
    val bodyAge: Double,
    val factors: List<BodyAgeFactor>
) {
    val difference: Double get() = bodyAge - chronological
}

@Serializable
enum class Sex(val title: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other")
}

@Serializable
data class UserProfile(
    val name: String = "",
    val age: Int = 30,
    val sex: Sex = Sex.MALE,
    val sleepGoalHours: Double = 7.75,
    val maxHeartRateOverride: Int? = null
) {
    val maxHeartRate: Double
        get() = maxHeartRateOverride?.toDouble() ?: (208.0 - 0.7 * age)

    val initials: String
        get() {
            val letters = name.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .take(2)
                .map { it.first().uppercaseChar() }
                .joinToString("")
            return letters.ifEmpty { "ME" }
        }
}

fun Double.clamped(minVal: Double, maxVal: Double): Double = coerceIn(minVal, maxVal)
fun Int.clamped(minVal: Int, maxVal: Int): Int = coerceIn(minVal, maxVal)

fun formatHoursMinutes(seconds: Double): String {
    val totalMin = (seconds / 60.0).roundToInt().coerceAtLeast(0)
    return "%d:%02d".format(totalMin / 60, totalMin % 60)
}

fun Double.oneDecimal(): String = "%.1f".format(this)
fun Double.percentInt(): String = "${roundToInt()}"
