package com.pulsr.android.store

import android.content.Context
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.SeededRandom
import com.pulsr.android.data.clamped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max

data class Behavior(
    val id: String,
    val title: String
) {
    companion object {
        val all: List<Behavior> = listOf(
            Behavior("alcohol", "Alcohol"),
            Behavior("caffeine_late", "Caffeine after 2 PM"),
            Behavior("late_meal", "Late meal"),
            Behavior("hydrated", "Well hydrated"),
            Behavior("phone_in_bed", "Phone in bed"),
            Behavior("read_in_bed", "Read in bed"),
            Behavior("meditation", "Meditation"),
            Behavior("stretching", "Stretching / mobility"),
            Behavior("morning_light", "Morning sunlight"),
            Behavior("sauna", "Sauna"),
            Behavior("cold", "Cold exposure"),
            Behavior("work_late", "Worked late"),
            Behavior("magnesium", "Magnesium")
        )
    }
}

data class JournalImpact(
    val behavior: Behavior,
    val percent: Double,
    val samples: Int
)

class JournalStore(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val file = File(context.filesDir, "journal.json")
    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE

    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<Map<String, Map<String, Boolean>>> = _entries.asStateFlow()

    private fun loadEntries(): Map<String, Map<String, Boolean>> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, Map<String, Boolean>>>(file.readText())
        }.getOrDefault(emptyMap())
    }

    fun key(date: LocalDate): String = date.format(formatter)

    fun answer(behaviorId: String, date: LocalDate): Boolean? =
        _entries.value[key(date)]?.get(behaviorId)

    fun set(behaviorId: String, date: LocalDate, value: Boolean?) {
        val dateKey = key(date)
        val updated = _entries.value.toMutableMap()
        val dayMap = (updated[dateKey] ?: emptyMap()).toMutableMap()
        if (value == null) {
            dayMap.remove(behaviorId)
        } else {
            dayMap[behaviorId] = value
        }
        updated[dateKey] = dayMap
        _entries.value = updated
        runCatching { file.writeText(json.encodeToString(updated)) }
    }

    fun impacts(days: List<DayScores>, demo: Boolean): List<JournalImpact> =
        computeImpacts(
            days = days,
            source = if (demo) demoEntries(days) else _entries.value
        )

    companion object {
        fun computeImpacts(
            days: List<DayScores>,
            source: Map<String, Map<String, Boolean>>
        ): List<JournalImpact> {
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE
            val recoveryByKey = days.mapNotNull { d ->
                d.recovery?.let { d.date.format(formatter) to it }
            }.toMap()

            return Behavior.all.mapNotNull { b ->
                val yes = mutableListOf<Double>()
                val no = mutableListOf<Double>()
                for (d in days) {
                    val answer = source[d.date.format(formatter)]?.get(b.id) ?: continue
                    val nextKey = d.date.plusDays(1).format(formatter)
                    val rec = recoveryByKey[nextKey] ?: continue
                    if (answer) yes.add(rec) else no.add(rec)
                }
                if (yes.size < 3 || no.size < 3) return@mapNotNull null
                val my = yes.average()
                val mn = no.average()
                val pct = (my - mn) / max(mn, 1.0) * 100.0
                JournalImpact(behavior = b, percent = pct, samples = yes.size + no.size)
            }.sortedByDescending { it.percent }
        }

        fun demoEntries(days: List<DayScores>): Map<String, Map<String, Boolean>> {
            val effects = mapOf(
                "alcohol" to -18.0,
                "caffeine_late" to -8.0,
                "late_meal" to -6.0,
                "hydrated" to 12.0,
                "phone_in_bed" to -3.0,
                "read_in_bed" to 7.0,
                "meditation" to 5.0,
                "stretching" to 3.0,
                "morning_light" to 4.0,
                "sauna" to 6.0,
                "cold" to 1.0,
                "work_late" to -6.0,
                "magnesium" to 2.0
            )
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE
            val out = mutableMapOf<String, Map<String, Boolean>>()
            for (i in 0 until (days.size - 1)) {
                val next = days[i + 1].recovery ?: continue
                val rng = SeededRandom((i * 7919 + 13).toULong())
                val answers = mutableMapOf<String, Boolean>()
                for ((id, effect) in effects) {
                    val p = (0.4 + (next - 55.0) / 100.0 * (effect / 20.0)).clamped(0.08, 0.92)
                    answers[id] = rng.uniform() < p
                }
                out[days[i].date.format(formatter)] = answers
            }
            return out
        }
    }
}
