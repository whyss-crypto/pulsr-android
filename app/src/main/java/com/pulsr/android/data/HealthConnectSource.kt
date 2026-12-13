package com.pulsr.android.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.reflect.KClass

/**
 * Read-only Health Connect integration. Pulsr never writes data back to Health Connect.
 */
class HealthConnectSource(
    private val context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : HealthDataSource {

    companion object {
        val READ_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
            HealthPermission.getReadPermission(RespiratoryRateRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(OxygenSaturationRecord::class),
            HealthPermission.getReadPermission(SkinTemperatureRecord::class),
            HealthPermission.getReadPermission(Vo2MaxRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        )

        val HISTORY_PERMISSION: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

        val ALL_PERMISSIONS: Set<String> = READ_PERMISSIONS + HISTORY_PERMISSION

        fun sdkStatus(context: Context): Int = HealthConnectClient.getSdkStatus(context)

        fun isAvailable(context: Context): Boolean =
            sdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    private fun clientOrNull(): HealthConnectClient? =
        if (isAvailable(context)) HealthConnectClient.getOrCreate(context) else null

    override suspend fun hasPermissions(): Boolean {
        val client = clientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            // Core permissions needed for meaningful scores
            granted.containsAll(
                setOf(
                    HealthPermission.getReadPermission(HeartRateRecord::class),
                    HealthPermission.getReadPermission(SleepSessionRecord::class)
                )
            ) || granted.any { it in READ_PERMISSIONS }
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun loadDays(count: Int, detailedDays: Int): List<RawDay> = coroutineScope {
        val client = clientOrNull()
            ?: throw IllegalStateException("Health Connect is not available on this device.")

        val today = LocalDate.now(zoneId)
        val first = today.minusDays((count - 1).toLong())
        val end = today.plusDays(1).atStartOfDay(zoneId).toInstant()
        val firstInstant = first.atStartOfDay(zoneId).toInstant()
        val rangeStart = firstInstant.minusSeconds(9L * 3600L)
        val detailStart = today.minusDays((detailedDays - 1).toLong()).atStartOfDay(zoneId).toInstant()
        val vo2Start = today.minusDays(180).atStartOfDay(zoneId).toInstant()

        val sleepDeferred = async { readAll(client, SleepSessionRecord::class, rangeStart, end) }
        val hrvDeferred = async { readAll(client, HeartRateVariabilityRmssdRecord::class, rangeStart, end) }
        val rhrDeferred = async { readAll(client, RestingHeartRateRecord::class, firstInstant, end) }
        val respDeferred = async { readAll(client, RespiratoryRateRecord::class, rangeStart, end) }
        val spo2Deferred = async { readAll(client, OxygenSaturationRecord::class, rangeStart, end) }
        val tempDeferred = async { readAll(client, SkinTemperatureRecord::class, rangeStart, end) }
        val vo2Deferred = async { readAll(client, Vo2MaxRecord::class, vo2Start, end) }
        val stepsDeferred = async { readAll(client, StepsRecord::class, firstInstant, end) }
        val energyDeferred = async { readAll(client, ActiveCaloriesBurnedRecord::class, firstInstant, end) }
        val exerciseDeferred = async { readAll(client, ExerciseSessionRecord::class, firstInstant, end) }
        val hrDeferred = async { readAll(client, HeartRateRecord::class, detailStart, end) }

        val nights = groupSleep(sleepDeferred.await())
        val hrvSamples = hrvDeferred.await().map { it.time.toEpochMilli() to it.heartRateVariabilityMillis }
        val rhrSamples = rhrDeferred.await().map { it.time.toEpochMilli() to it.beatsPerMinute.toDouble() }.sortedBy { it.first }
        val respSamples = respDeferred.await().map { it.time.toEpochMilli() to it.rate }
        val spo2Samples = spo2Deferred.await().map { it.time.toEpochMilli() to (it.percentage.value / 100.0) }
        val tempSamples = tempDeferred.await().mapNotNull { rec ->
            val avgDelta = rec.deltas.map { it.delta.inCelsius }.takeIf { it.isNotEmpty() }?.average()
            val base = rec.baseline?.inCelsius
            val tempC = when {
                base != null && avgDelta != null -> base + avgDelta
                base != null -> base
                avgDelta != null -> 34.9 + avgDelta
                else -> null
            }
            tempC?.let { rec.endTime.toEpochMilli() to it }
        }.sortedBy { it.first }
        val vo2Samples = vo2Deferred.await().map { it.time.toEpochMilli() to it.vo2MillilitersPerMinuteKilogram }.sortedBy { it.first }

        val stepsByDay = mutableMapOf<LocalDate, Double>()
        for (s in stepsDeferred.await()) {
            val d = s.startTime.atZone(zoneId).toLocalDate()
            stepsByDay[d] = (stepsByDay[d] ?: 0.0) + s.count.toDouble()
        }

        val energyByDay = mutableMapOf<LocalDate, Double>()
        for (e in energyDeferred.await()) {
            val d = e.startTime.atZone(zoneId).toLocalDate()
            energyByDay[d] = (energyByDay[d] ?: 0.0) + e.energy.inKilocalories
        }

        val workouts = exerciseDeferred.await().map { ex ->
            val info = describeExercise(ex.exerciseType, ex.title)
            WorkoutSummary(
                id = ex.metadata.id.ifEmpty { "${ex.exerciseType}-${ex.startTime.toEpochMilli()}" },
                name = info.name,
                kind = info.kind,
                startMillis = ex.startTime.toEpochMilli(),
                endMillis = ex.endTime.toEpochMilli(),
                isStrength = info.isStrength,
                energyKcal = null
            )
        }.sortedBy { it.startMillis }

        // Bucket heart rate samples to 1-minute averages
        val hrByMinute = mutableMapOf<Long, MutableList<Double>>()
        for (hrRec in hrDeferred.await()) {
            for (sample in hrRec.samples) {
                val bucket = (floor(sample.time.toEpochMilli() / 60_000.0) * 60_000.0).toLong()
                hrByMinute.getOrPut(bucket) { mutableListOf() }.add(sample.beatsPerMinute.toDouble())
            }
        }
        val hrPoints = hrByMinute.entries
            .sortedBy { it.key }
            .map { (ts, vals) -> HeartRatePoint(ts, vals.average()) }

        (0 until count).map { offset ->
            val day = first.plusDays(offset.toLong())
            val dayStart = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayEnd = day.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val sleep = nights[day]

            val winStart = sleep?.startMillis ?: dayStart
            val winEnd = sleep?.endMillis ?: (dayStart + 8L * 3_600_000L)

            val nightHrv = hrvSamples.filter { it.first in winStart..winEnd }.map { it.second }
            val nightResp = respSamples.filter { it.first in winStart..winEnd }.map { it.second }
            val nightSpo2 = spo2Samples.filter { it.first in winStart..winEnd }.map { it.second }

            val dayTemp = tempSamples.lastOrNull { it.first in (dayStart - 9L * 3_600_000L) until dayEnd }?.second
            val dayRhr = rhrSamples.lastOrNull { it.first in dayStart until dayEnd }?.second
            val dayVo2 = vo2Samples.lastOrNull { it.first < dayEnd }?.second

            RawDay(
                date = day,
                sleep = sleep,
                hrv = nightHrv.takeIf { it.isNotEmpty() }?.average(),
                restingHR = dayRhr,
                respiratoryRate = nightResp.takeIf { it.isNotEmpty() }?.average(),
                wristTemperature = dayTemp,
                spo2 = nightSpo2.takeIf { it.isNotEmpty() }?.average(),
                heartRate = hrPoints.filter { it.timestampMillis in dayStart until dayEnd },
                steps = stepsByDay[day] ?: 0.0,
                activeEnergy = energyByDay[day] ?: 0.0,
                workouts = workouts.filter { it.startMillis in dayStart until dayEnd },
                vo2Max = dayVo2
            )
        }
    }

    private suspend fun <T : Record> readAll(
        client: HealthConnectClient,
        recordType: KClass<T>,
        start: Instant,
        end: Instant
    ): List<T> {
        val out = mutableListOf<T>()
        var pageToken: String? = null
        try {
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = recordType,
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        pageToken = pageToken
                    )
                )
                out.addAll(response.records)
                pageToken = response.pageToken
            } while (pageToken != null)
        } catch (_: SecurityException) {
            // Permission not granted for this specific metric; skip gracefully.
        } catch (_: Exception) {
            // Unsupported metric or temporary provider error; skip gracefully.
        }
        return out
    }

    private fun groupSleep(records: List<SleepSessionRecord>): Map<LocalDate, SleepSession> {
        val byNight = mutableMapOf<LocalDate, MutableMap<String, MutableList<SleepSegment>>>()
        for (rec in records) {
            val source = rec.metadata.dataOrigin.packageName.ifEmpty { "unknown" }
            val segments = if (rec.stages.isNotEmpty()) {
                rec.stages.mapNotNull { st ->
                    val stage = when (st.stage) {
                        SleepSessionRecord.STAGE_TYPE_AWAKE,
                        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStage.AWAKE
                        SleepSessionRecord.STAGE_TYPE_REM -> SleepStage.REM
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStage.CORE
                        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStage.DEEP
                        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStage.ASLEEP
                        else -> null
                    } ?: return@mapNotNull null
                    SleepSegment(stage, st.startTime.toEpochMilli(), st.endTime.toEpochMilli())
                }
            } else {
                listOf(SleepSegment(SleepStage.ASLEEP, rec.startTime.toEpochMilli(), rec.endTime.toEpochMilli()))
            }

            if (segments.isEmpty()) continue
            val night = rec.startTime.plusSeconds(9L * 3600L).atZone(zoneId).toLocalDate()
            byNight.getOrPut(night) { mutableMapOf() }
                .getOrPut(source) { mutableListOf() }
                .addAll(segments)
        }

        return byNight.mapNotNull { (day, sources) ->
            val best = sources.values.maxWithOrNull(
                compareBy<List<SleepSegment>> { if (SleepSession(it).hasStages) 1 else 0 }
                    .thenBy { SleepSession(it).asleepSec }
            ) ?: return@mapNotNull null
            val session = SleepSession(best.sortedBy { it.startMillis })
            if (session.asleepSec > 2.0 * 3600.0) day to session else null
        }.toMap()
    }

    private data class ExerciseInfo(val name: String, val kind: WorkoutKind, val isStrength: Boolean)

    private fun describeExercise(type: Int, title: String?): ExerciseInfo {
        val mapped = when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL ->
                ExerciseInfo("Running", WorkoutKind.RUNNING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING ->
                ExerciseInfo("Walking", WorkoutKind.WALKING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY ->
                ExerciseInfo("Cycling", WorkoutKind.CYCLING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL ->
                ExerciseInfo("Swimming", WorkoutKind.SWIMMING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING ->
                ExerciseInfo("Hiking", WorkoutKind.HIKING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA ->
                ExerciseInfo("Yoga", WorkoutKind.YOGA, false)
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE ->
                ExerciseInfo("Rowing", WorkoutKind.ROWING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL ->
                ExerciseInfo("Elliptical", WorkoutKind.ELLIPTICAL, false)
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING ->
                ExerciseInfo("HIIT", WorkoutKind.HIIT, false)
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING ->
                ExerciseInfo("Strength", WorkoutKind.STRENGTH, true)
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS ->
                ExerciseInfo("Functional", WorkoutKind.STRENGTH, true)
            ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP ->
                ExerciseInfo("Cross Training", WorkoutKind.CROSS_TRAINING, true)
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER ->
                ExerciseInfo("Football", WorkoutKind.FOOTBALL, false)
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL ->
                ExerciseInfo("Basketball", WorkoutKind.BASKETBALL, false)
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS ->
                ExerciseInfo("Tennis", WorkoutKind.TENNIS, false)
            ExerciseSessionRecord.EXERCISE_TYPE_BOXING ->
                ExerciseInfo("Boxing", WorkoutKind.BOXING, false)
            ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS ->
                ExerciseInfo("Martial Arts", WorkoutKind.MARTIAL_ARTS, false)
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING ->
                ExerciseInfo("Dance", WorkoutKind.DANCE, false)
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES ->
                ExerciseInfo("Pilates", WorkoutKind.PILATES, false)
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE ->
                ExerciseInfo("Stairs", WorkoutKind.STAIRS, false)
            ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING ->
                ExerciseInfo("Mobility", WorkoutKind.MOBILITY, false)
            else -> ExerciseInfo(title?.takeIf { it.isNotBlank() } ?: "Workout", WorkoutKind.WORKOUT, false)
        }
        return mapped
    }
}
