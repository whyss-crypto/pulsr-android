package com.pulsr.android.engine

import com.pulsr.android.data.BodyAgeResult
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.RecoveryZone
import com.pulsr.android.data.SleepStage
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.store.JournalImpact
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

object Insights {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun formatShortTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(timeFormatter)

    fun hrvBaselineValue(d: DayScores): Double? = d.hrvBaseline?.let { exp(it.mean) }

    fun hrvChange(d: DayScores): Double? {
        val hrv = d.raw.hrv ?: return null
        val base = hrvBaselineValue(d) ?: return null
        return (hrv - base) / base
    }

    fun headline(d: DayScores): Pair<String, String> {
        val recovery = d.recovery ?: return (
            "Waiting for tonight" to
                "Wear your watch to sleep. Recovery appears once there is overnight heart rate variability."
            )
        val target = ScoreEngine.strainTarget(recovery)
        val targetText = "${target.start.toInt()}–${target.endInclusive.toInt()}"
        val change = hrvChange(d)
        val hrvText = if (change != null) {
            val pct = abs(change * 100).roundToInt()
            if (change >= 0) "Your HRV is $pct% above your baseline. "
            else "Your HRV is $pct% below your baseline. "
        } else {
            ""
        }
        val calibrating = if (d.isCalibrating) {
            " Pulsr is still learning your baseline, so expect scores to settle over the first week."
        } else {
            ""
        }
        return when (RecoveryZone.from(recovery)) {
            RecoveryZone.GREEN ->
                "Primed to perform" to "${hrvText}Your body can take on significant exertion — aim for a Strain of $targetText.$calibrating"
            RecoveryZone.YELLOW ->
                "Maintaining" to "${hrvText}You are functioning normally. A moderate Strain of $targetText keeps you progressing without digging a hole.$calibrating"
            RecoveryZone.RED ->
                "Prioritize recovery" to "${hrvText}Your body is asking for rest. Keep Strain around $targetText, hydrate, and get to bed early.$calibrating"
        }
    }

    fun sleepSummary(d: DayScores): String {
        val perf = d.sleepPerformance
        val sleep = d.raw.sleep
        if (perf == null || sleep == null) {
            return "No sleep recorded for this night. Wear your watch to bed with sleep tracking enabled."
        }
        val weakest = listOfNotNull(
            d.hoursVsNeeded?.let { "Hours vs needed" to it },
            d.sleepConsistency?.let { "Sleep consistency" to it },
            d.sleepEfficiency?.let { "Sleep efficiency" to it }
        ).minByOrNull { it.second }

        val quality = when {
            perf >= 85 -> "optimal"
            perf >= 70 -> "sufficient"
            else -> "poor"
        }
        var text = "You slept ${formatHoursMinutes(sleep.asleepSec)} of the ${formatHoursMinutes(d.sleepNeedSec)} you needed — performance is $quality."
        if (weakest != null && weakest.second < 0.85) {
            text += " ${weakest.first} has the most room to improve."
        }
        return text
    }

    fun strainSummary(d: DayScores): String = when {
        d.strain < 10.0 -> "Strain under 10 is light — good for active recovery days."
        d.strain < 14.0 -> "Strain between 10 and 14 is moderate, building fitness while leaving room to recover."
        d.strain < 18.0 -> "Strain between 14 and 17.9 is strenuous — your cardiovascular system has been working hard."
        else -> "Strain of 18+ is all out. Make tonight's sleep a priority."
    }

    fun stressSummary(d: DayScores, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val sleep = d.raw.sleep
        val awake = d.stress.filter { p ->
            sleep == null || p.timestampMillis !in sleep.startMillis..sleep.endMillis
        }
        if (awake.isEmpty()) {
            return "No daytime heart rate yet. Stress is estimated from heart rate relative to your resting baseline."
        }
        val low = awake.count { it.level < 1.0 }
        val high = awake.count { it.level >= 2.0 }
        var text = if (low * 2 >= awake.size) {
            "Most of your day was spent in the low stress zone."
        } else {
            "A good part of your day was in elevated stress."
        }

        var bestStart: Long? = null
        var bestLen = 0
        var runStart: Long? = null
        var runLen = 0
        for (p in awake) {
            if (p.level >= 2.0) {
                if (runStart == null) runStart = p.timestampMillis
                runLen += 1
                if (runLen > bestLen) {
                    bestStart = runStart
                    bestLen = runLen
                }
            } else {
                runStart = null
                runLen = 0
            }
        }
        if (bestStart != null && high > 0) {
            text += " Your longest high-stress period started at ${formatShortTime(bestStart, zoneId)} and lasted ${bestLen * 15} minutes."
        }
        return text
    }

    fun recoveryExplanation(d: DayScores): String {
        if (d.recovery == null) {
            return "Recovery needs heart rate variability measured while you sleep. Wear your watch to bed tonight."
        }
        val parts = mutableListOf<String>()
        hrvChange(d)?.let { change ->
            parts.add(
                when {
                    abs(change) < 0.05 -> "Your HRV is typical"
                    change > 0 -> "Your HRV is elevated"
                    else -> "Your HRV is suppressed"
                }
            )
        }
        val rhr = d.raw.restingHR
        val rhrBase = d.rhrBaseline
        if (rhr != null && rhrBase != null) {
            parts.add(
                when {
                    abs(rhrBase.z(rhr)) < 1.0 -> "your RHR is typical"
                    rhr < rhrBase.mean -> "your RHR is lower than usual"
                    else -> "your RHR is elevated"
                }
            )
        }
        d.sleepPerformance?.let { p ->
            parts.add(
                when {
                    p >= 85 -> "sleep was optimal"
                    p >= 70 -> "sleep was sufficient"
                    else -> "sleep fell short"
                }
            )
        }
        if (parts.isEmpty()) return "Recovery calculated from your overnight data."
        val joined = parts.joinToString(", ")
        return joined.replaceFirstChar { it.uppercase() } + "."
    }

    fun coachContext(
        days: List<DayScores>,
        bodyAge: BodyAgeResult?,
        profile: UserProfile,
        impacts: List<JournalImpact> = emptyList()
    ): String {
        val d = days.lastOrNull() ?: return "No data yet."
        val lines = mutableListOf("User: ${profile.name.ifBlank { "Athlete" }}, ${profile.age} years old, ${profile.sex.name.lowercase()}.")
        d.recovery?.let { lines.add("Today's recovery: ${it.roundToInt()}% (${RecoveryZone.from(it).name.lowercase()} zone).") }
        val hrv = d.raw.hrv
        val hrvBase = hrvBaselineValue(d)
        if (hrv != null && hrvBase != null) {
            lines.add("HRV ${hrv.roundToInt()} ms (baseline ${hrvBase.roundToInt()} ms).")
        }
        d.raw.restingHR?.let { rhr ->
            val rhrBase = d.rhrBaseline?.mean
            lines.add("Resting HR ${rhr.roundToInt()} bpm" + (rhrBase?.let { " (baseline ${it.roundToInt()} bpm)." } ?: "."))
        }
        d.raw.respiratoryRate?.let { lines.add("Respiratory rate ${it.oneDecimal()} breaths/min.") }
        d.raw.spo2?.let { lines.add("Blood oxygen ${(it * 100).roundToInt()}%.") }
        d.raw.sleep?.let { s ->
            val deep = formatHoursMinutes(s.durationOf(SleepStage.DEEP))
            val rem = formatHoursMinutes(s.durationOf(SleepStage.REM))
            val eff = d.sleepEfficiency?.let { "${(it * 100).roundToInt()}%" } ?: "n/a"
            val cons = d.sleepConsistency?.let { "${(it * 100).roundToInt()}%" } ?: "n/a"
            lines.add("Slept ${formatHoursMinutes(s.asleepSec)} (Deep $deep, REM $rem), performance ${(d.sleepPerformance ?: 0.0).roundToInt()}%, efficiency $eff, consistency $cons, need ${formatHoursMinutes(d.sleepNeedSec)}.")
        }
        val target = ScoreEngine.strainTarget(d.recovery)
        lines.add("Strain today: ${d.strain.oneDecimal()} of 21 (target ${target.start.toInt()}–${target.endInclusive.toInt()}). Steps: ${d.raw.steps.roundToInt()}.")
        d.latestStress?.let { lines.add("Latest stress: ${it.oneDecimal()}/3.0.") }

        val week = days.takeLast(7)
        val rec7 = week.mapNotNull { it.recovery }.takeIf { it.isNotEmpty() }?.average()
        val strain7 = week.map { it.strain }.takeIf { it.isNotEmpty() }?.average()
        val sleep7 = week.mapNotNull { it.raw.sleep?.asleepSec }.takeIf { it.isNotEmpty() }?.average()
        if (rec7 != null || strain7 != null || sleep7 != null) {
            lines.add(
                "7-day averages: recovery ${rec7?.roundToInt() ?: "-"}%, strain ${strain7?.oneDecimal() ?: "-"}, sleep ${sleep7?.let { formatHoursMinutes(it) } ?: "-"}."
            )
        }
        lines.add("Last 7 days recovery: ${week.joinToString(", ") { it.recovery?.roundToInt()?.toString() ?: "-" }}.")
        lines.add("Last 7 days strain: ${week.joinToString(", ") { it.strain.oneDecimal() }}.")

        for (w in d.raw.workouts) {
            val ws = d.workoutStrain[w.id]?.oneDecimal() ?: "-"
            lines.add("Workout today: ${w.name}, ${(w.durationSec / 60).roundToInt()} min (strain $ws).")
        }

        val monitor = HealthMonitor.metrics(d)
        val outOfRange = monitor.filter { !it.inRange }
        if (outOfRange.isNotEmpty()) {
            lines.add("Health monitor flags: ${outOfRange.joinToString(", ") { "${it.name} ${it.value} (range ${it.range})" }}.")
        } else if (monitor.isNotEmpty()) {
            lines.add("Health monitor: all ${monitor.size} vitals within normal range.")
        }

        d.raw.vo2Max?.let { lines.add("VO2 max ${it.oneDecimal()}.") }
        bodyAge?.let {
            val best = it.factors.firstOrNull()
            val worst = it.factors.lastOrNull()
            lines.add("Body age ${it.bodyAge.oneDecimal()} vs ${it.chronological.toInt()} (best: ${best?.name ?: "-"}, biggest drag: ${worst?.name ?: "-"}).")
        }

        if (impacts.isNotEmpty()) {
            val topHelps = impacts.filter { it.percent >= 2.0 }.take(3)
            val topHurts = impacts.filter { it.percent <= -2.0 }.sortedBy { it.percent }.take(3)
            if (topHelps.isNotEmpty()) {
                lines.add("Journal habits helping recovery: ${topHelps.joinToString(", ") { "${it.behavior.title} (%+.0f%%)".format(it.percent) }}.")
            }
            if (topHurts.isNotEmpty()) {
                lines.add("Journal habits hurting recovery: ${topHurts.joinToString(", ") { "${it.behavior.title} (%+.0f%%)".format(it.percent) }}.")
            }
        }

        return lines.joinToString(" ")
    }
}
