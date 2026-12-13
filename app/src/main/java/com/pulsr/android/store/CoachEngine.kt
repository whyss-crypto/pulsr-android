package com.pulsr.android.store

import android.content.Context
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.pulsr.android.data.BodyAgeResult
import com.pulsr.android.data.DayScores
import com.pulsr.android.data.RecoveryZone
import com.pulsr.android.data.SleepStage
import com.pulsr.android.data.StressLevel
import com.pulsr.android.data.UserProfile
import com.pulsr.android.data.formatHoursMinutes
import com.pulsr.android.data.oneDecimal
import com.pulsr.android.engine.HealthMonitor
import com.pulsr.android.engine.Insights
import com.pulsr.android.engine.ScoreEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
enum class CoachMode(val title: String) {
    AUTO("Auto (On-device → Local)"),
    CLOUD_BYOK("Cloud / Custom LLM (BYOK)"),
    LOCAL_ONLY("Local Analyst Only")
}

@Serializable
enum class CloudProvider(val title: String, val defaultModel: String, val defaultBaseUrl: String) {
    GEMINI(
        title = "Google Gemini API",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com"
    ),
    OPENAI_COMPATIBLE(
        title = "OpenAI / Ollama Compatible",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    )
}

@Serializable
data class CoachConfig(
    val mode: CoachMode = CoachMode.AUTO,
    val provider: CloudProvider = CloudProvider.GEMINI,
    val apiKey: String = "",
    val baseUrl: String = CloudProvider.GEMINI.defaultBaseUrl,
    val model: String = CloudProvider.GEMINI.defaultModel
) {
    val isCloudConfigured: Boolean
        get() = apiKey.isNotBlank() || (provider == CloudProvider.OPENAI_COMPATIBLE && baseUrl.isNotBlank() && !baseUrl.contains("api.openai.com"))
}

enum class NanoStatus(val label: String) {
    CHECKING("Checking device…"),
    AVAILABLE("Ready on-device"),
    DOWNLOADABLE("Download available"),
    DOWNLOADING("Downloading…"),
    UNAVAILABLE("Unavailable on device")
}

@Serializable
data class CoachMessage(
    val id: String = UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val sourceLabel: String? = null
)

data class CoachUiState(
    val messages: List<CoachMessage> = emptyList(),
    val isThinking: Boolean = false,
    val config: CoachConfig = CoachConfig(),
    val nanoStatus: NanoStatus = NanoStatus.CHECKING,
    val statusNotice: String? = null
) {
    val activeBadge: String
        get() = when {
            config.mode == CoachMode.CLOUD_BYOK && config.isCloudConfigured ->
                if (config.provider == CloudProvider.GEMINI) "BYOK · GEMINI API" else "BYOK · CUSTOM LLM"
            config.mode == CoachMode.AUTO && nanoStatus == NanoStatus.AVAILABLE ->
                "ON-DEVICE · GEMINI NANO"
            else ->
                "ON-DEVICE · LOCAL ANALYST"
        }
}

class CoachEngine(private val context: Context? = null) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context?.getSharedPreferences("pulsr_coach_prefs", Context.MODE_PRIVATE)
    private val historyFile = context?.let { File(it.filesDir, "coach_history.json") }

    private var nanoClient: GenerativeModel? = null
    private var lastTopic: CoachTopic? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<CoachUiState> = _state.asStateFlow()

    private fun loadInitialState(): CoachUiState {
        val configJson = prefs?.getString("coach.config", null)
        val config = if (configJson != null) {
            runCatching { json.decodeFromString<CoachConfig>(configJson) }.getOrDefault(CoachConfig())
        } else {
            CoachConfig()
        }
        val history = historyFile?.takeIf { it.exists() }?.let { file ->
            runCatching { json.decodeFromString<List<CoachMessage>>(file.readText()) }.getOrDefault(emptyList())
        } ?: emptyList()
        return CoachUiState(
            messages = history,
            config = config,
            nanoStatus = if (context == null) NanoStatus.UNAVAILABLE else NanoStatus.CHECKING
        )
    }

    private fun saveHistory(messages: List<CoachMessage>) {
        historyFile?.let { file ->
            runCatching { file.writeText(json.encodeToString(messages)) }
        }
    }

    fun updateConfig(config: CoachConfig) {
        prefs?.edit()?.putString("coach.config", json.encodeToString(config))?.apply()
        _state.update { it.copy(config = config, statusNotice = null) }
    }

    suspend fun refreshNanoStatus() {
        if (context == null) {
            _state.update { it.copy(nanoStatus = NanoStatus.UNAVAILABLE) }
            return
        }
        _state.update { it.copy(nanoStatus = NanoStatus.CHECKING) }
        val status = withContext(Dispatchers.IO) {
            runCatching {
                val client = nanoClient ?: Generation.getClient().also { nanoClient = it }
                when (client.checkStatus()) {
                    FeatureStatus.AVAILABLE -> NanoStatus.AVAILABLE
                    FeatureStatus.DOWNLOADABLE -> NanoStatus.DOWNLOADABLE
                    FeatureStatus.DOWNLOADING -> NanoStatus.DOWNLOADING
                    else -> NanoStatus.UNAVAILABLE
                }
            }.getOrDefault(NanoStatus.UNAVAILABLE)
        }
        _state.update { it.copy(nanoStatus = status) }
    }

    suspend fun downloadNanoModel() {
        if (context == null) return
        _state.update { it.copy(nanoStatus = NanoStatus.DOWNLOADING, statusNotice = null) }
        withContext(Dispatchers.IO) {
            runCatching {
                val client = nanoClient ?: Generation.getClient().also { nanoClient = it }
                client.download().collect { dl ->
                    when (dl) {
                        is DownloadStatus.DownloadStarted -> {
                            _state.update { it.copy(nanoStatus = NanoStatus.DOWNLOADING, statusNotice = "Downloading Gemini Nano on-device…") }
                        }
                        is DownloadStatus.DownloadProgress -> {
                            _state.update { it.copy(nanoStatus = NanoStatus.DOWNLOADING) }
                        }
                        is DownloadStatus.DownloadCompleted -> {
                            _state.update { it.copy(nanoStatus = NanoStatus.AVAILABLE, statusNotice = "Gemini Nano is ready on-device.") }
                        }
                        is DownloadStatus.DownloadFailed -> {
                            _state.update {
                                it.copy(
                                    nanoStatus = NanoStatus.UNAVAILABLE,
                                    statusNotice = "On-device model download failed: ${dl.e.localizedMessage ?: "error"}"
                                )
                            }
                        }
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        nanoStatus = NanoStatus.UNAVAILABLE,
                        statusNotice = "Gemini Nano download unavailable: ${err.localizedMessage ?: "unsupported"}"
                    )
                }
            }
        }
    }

    suspend fun testCloudConnection(config: CoachConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val reply = callCloudLlm(
                config = config,
                systemPrompt = "Reply with exactly: OK",
                history = emptyList(),
                userMessage = "Ping"
            )
            reply.take(80)
        }
    }

    suspend fun ask(
        question: String,
        days: List<DayScores>,
        bodyAge: BodyAgeResult?,
        profile: UserProfile,
        impacts: List<JournalImpact> = emptyList()
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        val priorMessages = _state.value.messages
        val withUser = priorMessages + CoachMessage(fromUser = true, text = trimmed)
        _state.update {
            it.copy(messages = withUser, isThinking = true, statusNotice = null)
        }
        saveHistory(withUser)

        val config = _state.value.config
        val dataContext = Insights.coachContext(days, bodyAge, profile, impacts)
        val systemPrompt = buildSystemPrompt(dataContext)

        var replyText: String? = null
        var sourceLabel = "Local Analyst"
        var notice: String? = null

        // 1. User-configured Cloud / Custom LLM (BYOK)
        if (config.mode == CoachMode.CLOUD_BYOK && config.isCloudConfigured) {
            val cloudResult = withContext(Dispatchers.IO) {
                runCatching {
                    callCloudLlm(
                        config = config,
                        systemPrompt = systemPrompt,
                        history = priorMessages.takeLast(8),
                        userMessage = trimmed
                    )
                }
            }
            cloudResult.onSuccess { text ->
                replyText = text
                sourceLabel = if (config.provider == CloudProvider.GEMINI) "Gemini API" else config.model
            }.onFailure { err ->
                notice = "Cloud LLM error (${err.localizedMessage ?: "request failed"}) — answered locally."
            }
        }

        // 2. On-device Gemini Nano via ML Kit GenAI Prompt API
        if (replyText == null && config.mode == CoachMode.AUTO && context != null) {
            if (_state.value.nanoStatus == NanoStatus.CHECKING) {
                refreshNanoStatus()
            }
            if (_state.value.nanoStatus == NanoStatus.AVAILABLE) {
                val nanoResult = withContext(Dispatchers.IO) {
                    runCatching {
                        callGeminiNano(
                            systemPrompt = systemPrompt,
                            history = priorMessages.takeLast(4),
                            userMessage = trimmed
                        )
                    }
                }
                nanoResult.onSuccess { text ->
                    if (text.isNotBlank()) {
                        replyText = text
                        sourceLabel = "Gemini Nano"
                    }
                }.onFailure {
                    // Fall through cleanly to local analyst
                }
            }
        }

        // 3. Comprehensive local analytical coach (works everywhere, zero network)
        if (replyText == null) {
            delay(180)
            val analysis = analyzeLocally(
                q = trimmed,
                days = days,
                bodyAge = bodyAge,
                profile = profile,
                impacts = impacts,
                previousTopic = lastTopic
            )
            lastTopic = analysis.topic
            replyText = analysis.reply
            sourceLabel = "Local Analyst"
        }

        val finalMessages = withUser + CoachMessage(
            fromUser = false,
            text = replyText!!.trim(),
            sourceLabel = sourceLabel
        )
        _state.update {
            it.copy(
                messages = finalMessages,
                isThinking = false,
                statusNotice = notice
            )
        }
        saveHistory(finalMessages)
    }

    fun reset() {
        lastTopic = null
        _state.update { it.copy(messages = emptyList(), isThinking = false, statusNotice = null) }
        saveHistory(emptyList())
    }

    fun close() {
        runCatching { nanoClient?.close() }
        nanoClient = null
    }

    private suspend fun callGeminiNano(
        systemPrompt: String,
        history: List<CoachMessage>,
        userMessage: String
    ): String {
        val client = nanoClient ?: Generation.getClient().also { nanoClient = it }
        val prompt = buildString {
            appendLine(systemPrompt)
            appendLine()
            if (history.isNotEmpty()) {
                appendLine("Recent conversation:")
                for (msg in history) {
                    appendLine(if (msg.fromUser) "User: ${msg.text}" else "Coach: ${msg.text}")
                }
            }
            appendLine("User: $userMessage")
            append("Coach:")
        }
        val request = generateContentRequest(TextPart(prompt)) {}
        val response = client.generateContent(request)
        return response.candidates.firstOrNull()?.text?.trim().orEmpty()
    }

    private fun callCloudLlm(
        config: CoachConfig,
        systemPrompt: String,
        history: List<CoachMessage>,
        userMessage: String
    ): String {
        return when (config.provider) {
            CloudProvider.GEMINI -> callGeminiRest(config, systemPrompt, history, userMessage)
            CloudProvider.OPENAI_COMPATIBLE -> callOpenAiRest(config, systemPrompt, history, userMessage)
        }
    }

    private fun callGeminiRest(
        config: CoachConfig,
        systemPrompt: String,
        history: List<CoachMessage>,
        userMessage: String
    ): String {
        val base = config.baseUrl.ifBlank { CloudProvider.GEMINI.defaultBaseUrl }.trimEnd('/')
        val model = config.model.ifBlank { CloudProvider.GEMINI.defaultModel }
        val endpoint = "$base/v1beta/models/$model:generateContent?key=${config.apiKey.trim()}"

        val contents = JSONArray()
        for (m in history) {
            contents.put(
                JSONObject().apply {
                    put("role", if (m.fromUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", m.text)))
                }
            )
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            }
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.5)
                    put("maxOutputTokens", 350)
                }
            )
        }

        val raw = postJson(endpoint, payload.toString(), headers = emptyMap())
        val jsonObj = JSONObject(raw)
        val candidates = jsonObj.optJSONArray("candidates")
            ?: throw IllegalStateException(jsonObj.optJSONObject("error")?.optString("message") ?: "No candidates returned")
        val text = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.trim()
        return text?.takeIf { it.isNotEmpty() } ?: throw IllegalStateException("Empty response from Gemini API")
    }

    private fun callOpenAiRest(
        config: CoachConfig,
        systemPrompt: String,
        history: List<CoachMessage>,
        userMessage: String
    ): String {
        val base = config.baseUrl.ifBlank { CloudProvider.OPENAI_COMPATIBLE.defaultBaseUrl }.trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val model = config.model.ifBlank { CloudProvider.OPENAI_COMPATIBLE.defaultModel }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            for (m in history) {
                put(JSONObject().put("role", if (m.fromUser) "user" else "assistant").put("content", m.text))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.5)
            put("max_tokens", 350)
        }

        val headers = buildMap {
            if (config.apiKey.isNotBlank()) {
                put("Authorization", "Bearer ${config.apiKey.trim()}")
            }
        }

        val raw = postJson(endpoint, payload.toString(), headers = headers)
        val jsonObj = JSONObject(raw)
        val choices = jsonObj.optJSONArray("choices")
            ?: throw IllegalStateException(jsonObj.optJSONObject("error")?.optString("message") ?: "No choices returned")
        val text = choices.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.trim()
        return text?.takeIf { it.isNotEmpty() } ?: throw IllegalStateException("Empty response from LLM endpoint")
    }

    private fun postJson(urlStr: String, body: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code"
                throw IllegalStateException(msg)
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    enum class CoachTopic {
        BRIEFING, TRENDS, JOURNAL, HEALTH_MONITOR, SLEEP, HRV_RECOVERY, STRAIN_TRAINING, BODY_AGE, STRESS
    }

    data class LocalAnalysis(val topic: CoachTopic, val reply: String)

    companion object {
        private fun buildSystemPrompt(dataContext: String): String = """
            You are Pulsr Coach, a concise, practical health and fitness coach inside an open-source wearable recovery app.
            Recovery (0-100%) comes from overnight HRV, resting heart rate, respiratory rate, and sleep performance. Strain (0-21) is cardiovascular load.
            Answer in 2-5 short, clear sentences grounded directly in the user's metrics below. Give concrete actionable guidance.
            You are not a doctor; for symptoms or medical questions, advise consulting a healthcare professional.
            Reply in the same language the user writes in.

            User health data:
            $dataContext
        """.trimIndent()

        fun dynamicSuggestions(
            days: List<DayScores>,
            impacts: List<JournalImpact>
        ): List<String> {
            val today = days.lastOrNull() ?: return listOf(
                "How can I improve my HRV?",
                "Should I train hard today?",
                "Why was my sleep score low?",
                "How do I lower my body age?"
            )
            val list = mutableListOf<String>()
            list.add("Give me today's briefing")
            val flags = HealthMonitor.metrics(today).count { !it.inRange }
            if (flags > 0) {
                list.add("Why is my Health Monitor flagging?")
            } else if (today.recovery != null && RecoveryZone.from(today.recovery) == RecoveryZone.RED) {
                list.add("Should I take a rest day today?")
            } else {
                list.add("Should I train hard today?")
            }
            if (impacts.isNotEmpty()) {
                list.add("Which habits hurt or help my recovery?")
            } else {
                list.add("How is my 7-day trend?")
            }
            if ((today.sleepPerformance ?: 100.0) < 75.0) {
                list.add("Why was my sleep score low?")
            } else {
                list.add("How do I lower my body age?")
            }
            return list
        }

        fun generateReply(
            q: String,
            days: List<DayScores>,
            bodyAge: BodyAgeResult?,
            profile: UserProfile,
            impacts: List<JournalImpact> = emptyList()
        ): String = analyzeLocally(q, days, bodyAge, profile, impacts, previousTopic = null).reply

        fun analyzeLocally(
            q: String,
            days: List<DayScores>,
            bodyAge: BodyAgeResult?,
            profile: UserProfile,
            impacts: List<JournalImpact> = emptyList(),
            previousTopic: CoachTopic? = null
        ): LocalAnalysis {
            val s = q.lowercase()
            val today = days.lastOrNull()
                ?: return LocalAnalysis(
                    CoachTopic.BRIEFING,
                    "I don't see any metrics loaded yet. Connect Health Connect or switch to demo data in Settings so I can coach you from your numbers."
                )

            fun has(vararg words: String) = words.any { s.contains(it) }

            val topic = when {
                has("habit", "journal", "alcohol", "caffeine", "coffee", "sauna", "cold", "magnesium", "meditation", "help", "hurt") ->
                    CoachTopic.JOURNAL
                has("sick", "ill", "fever", "vital", "health monitor", "out of range", "temp", "spo2", "oxygen", "respirat") ->
                    CoachTopic.HEALTH_MONITOR
                has("trend", "week", "month", "progress", "improv", "declin", "compar", "average", "avg", "last 7", "30 day") ->
                    CoachTopic.TRENDS
                has("sleep", "bed", "tired", "nap", "deep", "rem", "efficiency", "consisten", "debt", "сон", "спать") ->
                    CoachTopic.SLEEP
                has("hrv", "variability", "rhr", "resting heart", "recovery", "recover", "вариабельн") ->
                    CoachTopic.HRV_RECOVERY
                has("train", "workout", "strain", "run", "lift", "strength", "cycle", "exercise", "hard", "rest day", "zone", "трен", "нагруз", "бег") ->
                    CoachTopic.STRAIN_TRAINING
                has("body age", "healthspan", "vo2", "longevity", "steps", "age", "кардио") ->
                    CoachTopic.BODY_AGE
                has("stress", "stressed", "calm", "breathe", "anxious", "стресс") ->
                    CoachTopic.STRESS
                has("brief", "today", "summary", "overview", "status", "how am i", "ready", "readiness", "do today") ->
                    CoachTopic.BRIEFING
                has("why", "more", "explain", "detail", "what should i do", "how") && previousTopic != null ->
                    previousTopic
                else -> CoachTopic.BRIEFING
            }

            val reply = when (topic) {
                CoachTopic.BRIEFING -> buildBriefing(today, days, bodyAge, impacts)
                CoachTopic.TRENDS -> buildTrendsReply(days)
                CoachTopic.JOURNAL -> buildJournalReply(impacts, s)
                CoachTopic.HEALTH_MONITOR -> buildHealthMonitorReply(today)
                CoachTopic.SLEEP -> buildSleepReply(today, days)
                CoachTopic.HRV_RECOVERY -> buildHrvRecoveryReply(today)
                CoachTopic.STRAIN_TRAINING -> buildStrainReply(today)
                CoachTopic.BODY_AGE -> buildBodyAgeReply(bodyAge)
                CoachTopic.STRESS -> buildStressReply(today)
            }

            return LocalAnalysis(topic, reply)
        }

        private fun buildBriefing(
            today: DayScores,
            days: List<DayScores>,
            bodyAge: BodyAgeResult?,
            impacts: List<JournalImpact>
        ): String {
            val (title, body) = Insights.headline(today)
            val sleepPart = today.raw.sleep?.let {
                "You slept ${formatHoursMinutes(it.asleepSec)} (${(today.sleepPerformance ?: 0.0).roundToInt()}% sleep score)."
            } ?: "No sleep logged yet for last night."
            val strainPart = "Current Strain is ${today.strain.oneDecimal()} of 21."
            val flags = HealthMonitor.metrics(today).filter { !it.inRange }
            val monitorPart = if (flags.isNotEmpty()) {
                " Watch out: ${flags.joinToString(", ") { it.name }} ${if (flags.size == 1) "is" else "are"} outside your normal range."
            } else {
                ""
            }
            val bedtime = ScoreEngine.recommendedBedtimeMillis(days, today.sleepNeedSec)?.let { Insights.formatShortTime(it) }
            val bedPart = bedtime?.let { " Aim for bed around $it tonight (${formatHoursMinutes(today.sleepNeedSec)} needed)." } ?: ""
            val habitHint = impacts.firstOrNull { it.percent >= 5.0 }?.let {
                " Your journal shows ${it.behavior.title} boosts next-day recovery by ${it.percent.roundToInt()}%."
            } ?: ""
            return "$title — $body $sleepPart $strainPart$monitorPart$bedPart$habitHint".trim()
        }

        private fun buildTrendsReply(days: List<DayScores>): String {
            val week = days.takeLast(7)
            val prevWeek = days.dropLast(7).takeLast(7)
            val rec7 = week.mapNotNull { it.recovery }.takeIf { it.isNotEmpty() }?.average()
            val strain7 = week.map { it.strain }.takeIf { it.isNotEmpty() }?.average()
            val sleep7 = week.mapNotNull { it.raw.sleep?.asleepSec }.takeIf { it.isNotEmpty() }?.average()
            val hrv7 = week.mapNotNull { it.raw.hrv }.takeIf { it.isNotEmpty() }?.average()
            val prevHrv7 = prevWeek.mapNotNull { it.raw.hrv }.takeIf { it.isNotEmpty() }?.average()

            val hrvTrend = if (hrv7 != null && prevHrv7 != null && prevHrv7 > 0) {
                val deltaPct = ((hrv7 - prevHrv7) / prevHrv7 * 100.0).roundToInt()
                when {
                    deltaPct >= 4 -> "Your 7-day HRV (${hrv7.roundToInt()} ms) is up $deltaPct% vs the week before."
                    deltaPct <= -4 -> "Your 7-day HRV (${hrv7.roundToInt()} ms) is down ${abs(deltaPct)}% vs the week before — keep an eye on recovery."
                    else -> "Your 7-day HRV (${hrv7.roundToInt()} ms) is steady compared to last week."
                }
            } else if (hrv7 != null) {
                "Your 7-day average HRV is ${hrv7.roundToInt()} ms."
            } else {
                ""
            }

            return "Over the last 7 days you averaged ${rec7?.roundToInt() ?: "-"}% recovery, ${strain7?.oneDecimal() ?: "-"} daily strain, and ${sleep7?.let { formatHoursMinutes(it) } ?: "-"} sleep. $hrvTrend".trim()
        }

        private fun buildJournalReply(impacts: List<JournalImpact>, query: String): String {
            if (impacts.isEmpty()) {
                return "I need at least 3 'Yes' and 3 'No' days for a habit in your Journal to measure its recovery impact. Log habits daily in the Journal tab, or switch to Demo data to preview impact correlations."
            }
            val specific = impacts.firstOrNull { query.contains(it.behavior.title.lowercase().substringBefore(" ")) }
            if (specific != null) {
                val dir = if (specific.percent >= 0) "increases" else "reduces"
                return "${specific.behavior.title} $dir your next-day Recovery by ${abs(specific.percent).roundToInt()}% across ${specific.samples} logged days."
            }
            val helps = impacts.filter { it.percent >= 2.0 }.take(3)
            val hurts = impacts.filter { it.percent <= -2.0 }.sortedBy { it.percent }.take(3)
            val helpStr = if (helps.isNotEmpty()) {
                "Top positive habits: ${helps.joinToString(", ") { "${it.behavior.title} (+${it.percent.roundToInt()}%)" }}."
            } else ""
            val hurtStr = if (hurts.isNotEmpty()) {
                " Biggest drags: ${hurts.joinToString(", ") { "${it.behavior.title} (${it.percent.roundToInt()}%)" }}."
            } else ""
            return "$helpStr$hurtStr Focus on repeating your top positive habits on days before hard training.".trim()
        }

        private fun buildHealthMonitorReply(today: DayScores): String {
            val metrics = HealthMonitor.metrics(today)
            if (metrics.isEmpty()) {
                return "No overnight vitals are available for today yet. Wear your watch to sleep so Pulsr can compare HRV, resting HR, respiratory rate, SpO₂, and temperature against your 30-day normal."
            }
            val out = metrics.filter { !it.inRange }
            return if (out.isEmpty()) {
                "All ${metrics.size} Health Monitor vitals are within your personal 30-day normal range (${metrics.joinToString(", ") { "${it.name}: ${it.value}" }})."
            } else {
                val details = out.joinToString("; ") { "${it.name} is ${it.value} vs normal ${it.range}" }
                "${out.size} of ${metrics.size} vitals are outside your normal range: $details. Multiple out-of-range vitals can signal fatigue, poor sleep, or early illness — consider taking it easy and prioritizing rest (if you feel unwell, consult a clinician)."
            }
        }

        private fun buildSleepReply(today: DayScores, days: List<DayScores>): String {
            val sleep = today.raw.sleep
            val need = formatHoursMinutes(today.sleepNeedSec)
            val bedtime = ScoreEngine.recommendedBedtimeMillis(days, today.sleepNeedSec)
                ?.let { Insights.formatShortTime(it) }
            if (sleep == null) {
                return "No sleep was recorded for last night. Your baseline need tonight is $need" +
                    (bedtime?.let { " (target bedtime $it)." } ?: ".")
            }
            val slept = formatHoursMinutes(sleep.asleepSec)
            val perf = (today.sleepPerformance ?: 0.0).roundToInt()
            val deep = formatHoursMinutes(sleep.durationOf(SleepStage.DEEP))
            val rem = formatHoursMinutes(sleep.durationOf(SleepStage.REM))
            val eff = today.sleepEfficiency?.let { "${(it * 100).roundToInt()}%" } ?: "–"
            val cons = today.sleepConsistency?.let { "${(it * 100).roundToInt()}%" } ?: "–"
            val limiter = listOfNotNull(
                today.hoursVsNeeded?.let { "duration" to it },
                today.sleepConsistency?.let { "consistency" to it },
                today.sleepEfficiency?.let { "efficiency" to it }
            ).minByOrNull { it.second }?.takeIf { it.second < 0.85 }?.first

            val tip = when (limiter) {
                "consistency" -> "Consistency was your main bottleneck — try locking your wake time within a 30-minute window."
                "efficiency" -> "Efficiency was slightly low ($eff) — avoid screens and heavy meals right before bed."
                "duration" -> "Total duration fell short of your $need need — aim for bed around ${bedtime ?: "earlier"} tonight."
                else -> "Keep bed and wake times consistent and target ${bedtime ?: "your usual bedtime"} for $need tonight."
            }
            return "You slept $slept ($perf% performance, $eff efficiency, $cons consistency), including $deep Deep and $rem REM. $tip"
        }

        private fun buildHrvRecoveryReply(today: DayScores): String {
            val hrv = today.raw.hrv?.roundToInt()
            val base = Insights.hrvBaselineValue(today)?.roundToInt()
            val change = Insights.hrvChange(today)
            val rec = today.recovery?.roundToInt()
            val rhr = today.raw.restingHR?.roundToInt()
            val rhrBase = today.rhrBaseline?.mean?.roundToInt()

            val personal = buildString {
                if (rec != null) append("Today's recovery is $rec%. ")
                if (hrv != null && base != null && change != null) {
                    val pct = abs(change * 100).roundToInt()
                    val dir = if (change >= 0) "above" else "below"
                    append("Your HRV is $hrv ms ($pct% $dir your $base ms baseline). ")
                }
                if (rhr != null && rhrBase != null) {
                    append("Resting HR is $rhr bpm vs $rhrBase bpm baseline. ")
                }
            }
            return personal + "HRV improves most with consistent sleep duration, minimal late alcohol/caffeine, aerobic Zone 2 base work, and managed daytime stress."
        }

        private fun buildStrainReply(today: DayScores): String {
            val rec = today.recovery
            val target = ScoreEngine.strainTarget(rec)
            val targetStr = "${target.start.toInt()}–${target.endInclusive.toInt()}"
            val zoneAdvice = when (rec?.let { RecoveryZone.from(it) }) {
                RecoveryZone.GREEN -> "You're in the green (${rec.roundToInt()}% recovery), so today is great for intervals, heavy strength work, or a long session."
                RecoveryZone.YELLOW -> "You're in the yellow (${rec.roundToInt()}% recovery) — stick to steady Zone 2 cardio or controlled strength without pushing to failure."
                RecoveryZone.RED -> "You're in the red (${rec.roundToInt()}% recovery) — prioritize light walking, mobility, or a rest day."
                null -> "Aim for a moderate strain of $targetStr while your recovery baseline builds."
            }
            val workouts = if (today.raw.workouts.isNotEmpty()) {
                " Logged today: ${today.raw.workouts.joinToString(", ") { "${it.name} (${(it.durationSec / 60).roundToInt()}m)" }}."
            } else ""
            return "$zoneAdvice Target daily Strain: $targetStr (currently ${today.strain.oneDecimal()}).$workouts"
        }

        private fun buildBodyAgeReply(bodyAge: BodyAgeResult?): String {
            if (bodyAge == null) {
                return "Body Age unlocks once Pulsr has at least 7 days of data. Keep wearing your tracker and building Zone 2–3 minutes and consistent sleep."
            }
            val diff = abs(bodyAge.difference).oneDecimal()
            val rel = if (bodyAge.difference <= 0) "$diff years younger" else "$diff years older"
            val best = bodyAge.factors.firstOrNull()?.takeIf { it.years < 0 }
            val worst = bodyAge.factors.lastOrNull()?.takeIf { it.years > 0.2 }
            val bestStr = best?.let { " Strongest asset: ${it.name} (${it.value}, ${it.years.oneDecimal()} yrs)." } ?: ""
            val worstStr = worst?.let { " Biggest lever to improve: ${it.name} (${it.value}, +${it.years.oneDecimal()} yrs)." }
                ?: " Every tracked factor is currently neutral or helping your Body Age."
            return "Your Body Age is ${bodyAge.bodyAge.oneDecimal()} ($rel than ${bodyAge.chronological.toInt()}).$bestStr$worstStr"
        }

        private fun buildStressReply(today: DayScores): String {
            val latest = today.latestStress
            val total = today.stress.size
            val highPct = if (total > 0) (today.stress.count { it.level >= 2.0 } * 100.0 / total).roundToInt() else 0
            val prefix = if (latest != null) {
                "Your latest stress is ${latest.oneDecimal()}/3.0 (${StressLevel.from(latest).label}), with $highPct% of sampled time in high stress. "
            } else ""
            return prefix + Insights.stressSummary(today) + " Five minutes of slow nasal breathing (6 breaths/min) and brief daylight walks quickly lower heart-rate stress."
        }
    }
}
