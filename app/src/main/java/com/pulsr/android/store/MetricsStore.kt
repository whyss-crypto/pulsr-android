package com.pulsr.android.store

import android.content.Context
import com.pulsr.android.data.BodyAgeResult
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.DemoSource
import com.pulsr.android.data.HealthConnectSource
import com.pulsr.android.data.HealthDataSource
import com.pulsr.android.data.RawDay
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.clamped
import com.pulsr.android.engine.ScoreEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DataSourceMode { HEALTH, DEMO }

data class MetricsUiState(
    val days: List<DayScores> = emptyList(),
    val bodyAge: BodyAgeResult? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedIndex: Int = 0,
    val profile: UserProfile = UserProfile(),
    val source: DataSourceMode = DataSourceMode.DEMO,
    val hasOnboarded: Boolean = false,
    val healthConnectAvailable: Boolean = false
) {
    val selected: DayScores? get() = days.getOrNull(selectedIndex)
    val today: DayScores? get() = days.lastOrNull()
    val isToday: Boolean get() = days.isNotEmpty() && selectedIndex == days.lastIndex

    fun window(count: Int): List<DayScores> {
        if (days.isEmpty()) return emptyList()
        val end = selectedIndex.coerceAtMost(days.lastIndex)
        val start = (end - count + 1).coerceAtLeast(0)
        return days.subList(start, end + 1)
    }
}

class MetricsStore(
    private val context: Context,
    private val historyDays: Int = 60,
    private val detailedDays: Int = 14
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("pulsr_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private var rawDays: List<RawDay> = emptyList()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<MetricsUiState> = _state.asStateFlow()

    private fun loadInitialState(): MetricsUiState {
        val available = HealthConnectSource.isAvailable(context)
        val savedSource = prefs.getString("pulsr.source", null)?.let {
            runCatching { DataSourceMode.valueOf(it) }.getOrNull()
        } ?: if (available) DataSourceMode.HEALTH else DataSourceMode.DEMO

        val profileJson = prefs.getString("pulsr.profile", null)
        val profile = if (profileJson != null) {
            runCatching { json.decodeFromString<UserProfile>(profileJson) }.getOrDefault(UserProfile())
        } else {
            UserProfile()
        }

        val onboarded = prefs.getBoolean("pulsr.onboarded", false)
        return MetricsUiState(
            profile = profile,
            source = savedSource,
            hasOnboarded = onboarded,
            healthConnectAvailable = available
        )
    }

    private fun currentDataSource(mode: DataSourceMode): HealthDataSource =
        if (mode == DataSourceMode.HEALTH && HealthConnectSource.isAvailable(context)) {
            HealthConnectSource(context)
        } else {
            DemoSource()
        }

    fun setHasOnboarded(value: Boolean) {
        prefs.edit().putBoolean("pulsr.onboarded", value).apply()
        _state.update { it.copy(hasOnboarded = value) }
    }

    fun setSource(mode: DataSourceMode) {
        prefs.edit().putString("pulsr.source", mode.name).apply()
        _state.update { it.copy(source = mode) }
        scope.launch { load() }
    }

    fun updateProfile(profile: UserProfile) {
        prefs.edit().putString("pulsr.profile", json.encodeToString(profile)).apply()
        _state.update { current ->
            val scored = if (rawDays.isNotEmpty()) ScoreEngine.score(rawDays, profile) else current.days
            val bodyAge = if (scored.isNotEmpty()) ScoreEngine.bodyAge(scored, profile) else current.bodyAge
            current.copy(
                profile = profile,
                days = scored,
                bodyAge = bodyAge,
                selectedIndex = current.selectedIndex.clamped(0, maxOf(scored.lastIndex, 0))
            )
        }
    }

    fun step(delta: Int) {
        _state.update { current ->
            val maxIdx = maxOf(current.days.lastIndex, 0)
            current.copy(selectedIndex = (current.selectedIndex + delta).clamped(0, maxIdx))
        }
    }

    suspend fun load() {
        _state.update { it.copy(isLoading = true) }
        val mode = _state.value.source
        val profile = _state.value.profile
        try {
            val loaded = withContext(Dispatchers.IO) {
                currentDataSource(mode).loadDays(count = historyDays, detailedDays = detailedDays)
            }
            rawDays = loaded
            val scored = withContext(Dispatchers.Default) {
                ScoreEngine.score(loaded, profile)
            }
            val bodyAge = withContext(Dispatchers.Default) {
                ScoreEngine.bodyAge(scored, profile)
            }
            _state.update {
                it.copy(
                    days = scored,
                    bodyAge = bodyAge,
                    isLoading = false,
                    errorMessage = null,
                    selectedIndex = maxOf(scored.lastIndex, 0)
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "Unable to load health data."
                )
            }
        }
    }
}
