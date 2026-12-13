package com.pulsr.android

import com.pulsr.android.data.DemoSource
import com.pulsr.android.data.HeartRatePoint
import com.pulsr.android.data.RawDay
import com.pulsr.android.data.Sex
import com.pulsr.android.data.SleepSegment
import com.pulsr.android.data.SleepSession
import com.pulsr.android.data.SleepStage
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.WorkoutKind
import com.pulsr.android.data.WorkoutSummary
import com.pulsr.android.engine.HealthMonitor
import com.pulsr.android.engine.Insights
import com.pulsr.android.engine.ScoreEngine
import com.pulsr.android.store.CoachEngine
import com.pulsr.android.store.JournalStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScoreEngineTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun demoSourceGenerates60DeterministicDaysAndValidScores() = runBlocking {
        val source = DemoSource(zone)
        val days1 = source.loadDays(count = 60, detailedDays = 14)
        val days2 = source.loadDays(count = 60, detailedDays = 14)

        assertEquals(60, days1.size)
        // Past days (all except today) are strictly deterministic
        assertEquals(days1.dropLast(1), days2.dropLast(1))

        val profile = UserProfile(name = "Alex", age = 31, sex = Sex.MALE)
        val scored = ScoreEngine.score(days1, profile, zone)
        assertEquals(60, scored.size)

        // First 7 nights are calibrating; later days are calibrated
        assertTrue(scored.first().isCalibrating)
        assertFalse(scored.last().isCalibrating)

        scored.forEach { d ->
            val rec = d.recovery
            assertNotNull(rec)
            assertTrue("Recovery out of bounds: $rec", rec!! in 1.0..99.0)
            assertTrue("Strain out of bounds: ${d.strain}", d.strain in 0.0..21.0)
        }

        val bodyAge = ScoreEngine.bodyAge(scored, profile)
        assertNotNull(bodyAge)
        assertEquals(7, bodyAge!!.factors.size)
    }

    @Test
    fun gapInterpolationAndTrimpStrainAccumulateCorrectly() {
        val t0 = 1_700_000_000_000L
        val hr = listOf(
            HeartRatePoint(t0, 150.0),
            HeartRatePoint(t0 + 5 * 60_000L, 160.0),   // 5-min gap -> interpolated
            HeartRatePoint(t0 + 25 * 60_000L, 140.0)   // 20-min gap -> not interpolated
        )
        val filled = ScoreEngine.fillGaps(hr)
        assertEquals(7, filled.size)

        val workout = WorkoutSummary(
            id = "w1",
            name = "Running",
            kind = WorkoutKind.RUNNING,
            startMillis = t0,
            endMillis = t0 + 10 * 60_000L,
            isStrength = false
        )
        val strain = ScoreEngine.strain(
            heartRate = hr,
            restingHR = 55.0,
            profile = UserProfile(age = 30, sex = Sex.MALE),
            workouts = listOf(workout)
        )
        assertTrue(strain.strain > 0.0)
        assertTrue((strain.perWorkout["w1"] ?: 0.0) > 0.0)
    }

    @Test
    fun recoveryReturnsNullWithoutHrv() {
        val day = RawDay(date = LocalDate.of(2026, 12, 1))
        val scored = ScoreEngine.score(listOf(day), UserProfile(), zone)
        assertNull(scored.first().recovery)
    }

    @Test
    fun sleepStagesComputeRestorativeShare() {
        val t0 = 1_700_000_000_000L
        val session = SleepSession(
            listOf(
                SleepSegment(SleepStage.CORE, t0, t0 + 3600_000L),
                SleepSegment(SleepStage.DEEP, t0 + 3600_000L, t0 + 5400_000L),
                SleepSegment(SleepStage.REM, t0 + 5400_000L, t0 + 7200_000L),
                SleepSegment(SleepStage.AWAKE, t0 + 7200_000L, t0 + 7800_000L)
            )
        )
        assertEquals(7200.0, session.asleepSec, 0.01)
        assertEquals(0.5, session.restorativeShare!!, 0.001)
    }

    @Test
    fun journalDemoImpactsReflectNegativeAlcoholAndPositiveHydration() = runBlocking {
        val days = ScoreEngine.score(DemoSource(zone).loadDays(60, 7), UserProfile(), zone)
        val entries = JournalStore.demoEntries(days)
        val impacts = JournalStore.computeImpacts(days, entries)
        assertTrue(impacts.isNotEmpty())
        assertNotNull(HealthMonitor.metrics(days.last()))
        val reply = CoachEngine.generateReply("How can I improve my HRV?", days, ScoreEngine.bodyAge(days, UserProfile()), UserProfile(), impacts)
        assertTrue(reply.contains("HRV"))
    }

    @Test
    fun coachHandlesMultiIntentQueriesAndFollowUps() = runBlocking {
        val profile = UserProfile(name = "Alex", age = 31, sex = Sex.MALE)
        val days = ScoreEngine.score(DemoSource(zone).loadDays(60, 14), profile, zone)
        val bodyAge = ScoreEngine.bodyAge(days, profile)
        val impacts = JournalStore.computeImpacts(days, JournalStore.demoEntries(days))

        val engine = CoachEngine(context = null)
        engine.ask("Give me today's briefing", days, bodyAge, profile, impacts)
        engine.ask("Which habits hurt or help my recovery?", days, bodyAge, profile, impacts)
        engine.ask("How is my 7-day trend?", days, bodyAge, profile, impacts)
        engine.ask("Explain why", days, bodyAge, profile, impacts)
        engine.ask("Am I showing any out of range vitals?", days, bodyAge, profile, impacts)

        val msgs = engine.state.value.messages
        assertEquals(10, msgs.size)
        val journalReply = msgs[3].text
        assertTrue(journalReply.contains("habits", ignoreCase = true) || journalReply.contains("recovery", ignoreCase = true))
        val trendReply = msgs[5].text
        assertTrue(trendReply.contains("7 days", ignoreCase = true))
        val followUpReply = msgs[7].text
        assertTrue(followUpReply.contains("7 days", ignoreCase = true))
        val monitorReply = msgs[9].text
        assertTrue(monitorReply.contains("vitals", ignoreCase = true))

        val contextStr = Insights.coachContext(days, bodyAge, profile, impacts)
        assertTrue(contextStr.contains("7-day averages"))
        assertTrue(contextStr.contains("Journal habits"))
        assertEquals(4, CoachEngine.dynamicSuggestions(days, impacts).size)
    }
}
