package com.example.lifeos.data.remote

import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.todayDateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object GeminiClient {
    val MODELS = listOf(
        "gemini-3.1-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.5-pro",
    )
    const val DEFAULT_MODEL = "gemini-3.1-flash-lite"

    private const val COACH_REPLY_FORMAT = """Answer first. Use exactly these markdown sections, in this order, omitting any that do not apply:
## NEXT ACTION
One concrete action that fits in the stated time. No options unless the data is genuinely ambiguous.
## ESTIMATED EFFORT
A realistic duration.
## LIFEOS DATA
2-4 short bullets citing ONLY facts from the data below (task titles, priorities, due dates, overdue flags).
## ASSUMPTION
Only if you had to assume something; state it plainly and do not guess the user's feelings.
## ALTERNATIVE
Only if a genuinely different option exists.
## QUESTION
At most one short question, only if the answer would change your advice."""

    private const val COACH_SAFETY_RULES =
        "Rules: you only advise. You never claim to have created, changed, completed or scheduled anything; the user reviews, edits, approves or rejects every structured proposal in the app. Never invent tasks, deadlines or facts that are not in the data. If asked for medical, legal or financial decisions, give general information and suggest a qualified professional. If the user seems in crisis, respond with care and encourage contacting local emergency services or a trusted person."

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GeminiPart(val text: String = "")

    @Serializable
    private data class GeminiContent(val role: String? = null, val parts: List<GeminiPart> = emptyList())

    @Serializable
    private data class GenerationConfig(val temperature: Double = 0.5, val maxOutputTokens: Int = 1400)

    @Serializable
    private data class GenerateRequest(
        val systemInstruction: GeminiContent,
        val contents: List<GeminiContent>,
        val generationConfig: GenerationConfig = GenerationConfig(),
    )

    @Serializable
    private data class Candidate(val content: GeminiContent? = null)

    @Serializable
    private data class PromptFeedback(val blockReason: String? = null)

    @Serializable
    private data class GenerateResponse(
        val candidates: List<Candidate> = emptyList(),
        val promptFeedback: PromptFeedback? = null,
    )

    sealed class AskResult {
        data class Success(val text: String) : AskResult()
        data class Failure(val reason: String, val message: String) : AskResult()
    }

    data class CoachContextBundle(
        val habitsSummary: String = "",
        val wellbeingSummary: String = "",
        val focusSummary: String = "",
        val financeSummary: String = "",
        val notesSummary: String = "",
        val questionnaireSummary: String = "",
        val intelligenceSummary: String = "",
    )

    fun buildCoachSystem(
        goals: List<Goal>,
        tasks: List<TaskItem>,
        nowMillis: Long = System.currentTimeMillis(),
        extra: String? = null,
        contextBundle: CoachContextBundle? = null,
    ): String {
        val ranked = rankOpenTasks(tasks, nowMillis).take(12)
        fun goalTitle(id: String?) = goals.firstOrNull { it.id == id }?.title ?: "no goal"
        val taskLines = ranked.mapIndexed { idx, t ->
            val due = t.dueAt?.take(10)?.let { ", due $it" } ?: ", no due date"
            val overdue = if (isOverdue(t, nowMillis)) ", OVERDUE" else ""
            val est = t.estimatedMinutes?.let { ", ~$it min" } ?: ""
            "${idx + 1}. \"${t.title}\"  -  priority ${t.priority}$due$overdue$est (goal: ${goalTitle(t.goalId)})"
        }
        val activeGoals = goals.filter { it.status == "active" }.take(8).map { g ->
            val target = g.targetDate?.take(10)?.let { ", target $it" } ?: ""
            "- \"${g.title}\" (id=${g.id}, ${g.priority}$target)"
        }
        val actionHint = """When proposing actionable changes for user review & approval, append at the very end a single ```json [...] ``` array of validated proposal objects:
Supported "type" values: CREATE_GOAL | CREATE_MILESTONE | CREATE_TASKS | CREATE_HABIT | RESCHEDULE_TASKS | BUILD_DAILY_SCHEDULE | GENERATE_WEEKLY_PLAN | RECOMMEND_GOAL_ADJUSTMENT.
Object schema: {"type":"...","title":"...","explanation":"Why this helps","sourceContext":"Which records motivated this","goalId":"optional existing goal id","priority":"low|medium|high|critical","dueDate":"YYYY-MM-DD","targetDate":"YYYY-MM-DD","estimatedMinutes":25,"category":"personal","minimumAction":"2-min version","journeyDays":21,"cadence":"daily|weekly|custom","recommendedStatus":"active|paused|completed","tasks":[{"title":"...","priority":"high","dueDate":"YYYY-MM-DD","estimatedMinutes":30,"startHour":9}]}. Never emit invalid dates."""
        return listOfNotNull(
            "You are the LIFEOS coach: practical, warm, concise, and grounded across all authorized user life systems.",
            "Today is ${todayDateKey(nowMillis)}.",
            COACH_REPLY_FORMAT,
            actionHint,
            COACH_SAFETY_RULES,
            "USER DATA (ranked: overdue first, then priority, then nearest due date):",
            if (taskLines.isNotEmpty()) taskLines.joinToString("\n") else "No open tasks.",
            if (activeGoals.isNotEmpty()) "Active goals:\n${activeGoals.joinToString("\n")}" else "No active goals.",
            contextBundle?.habitsSummary?.takeIf { it.isNotBlank() },
            contextBundle?.wellbeingSummary?.takeIf { it.isNotBlank() },
            contextBundle?.focusSummary?.takeIf { it.isNotBlank() },
            contextBundle?.financeSummary?.takeIf { it.isNotBlank() },
            contextBundle?.notesSummary?.takeIf { it.isNotBlank() },
            contextBundle?.questionnaireSummary?.takeIf { it.isNotBlank() },
            contextBundle?.intelligenceSummary?.takeIf { it.isNotBlank() },
            extra?.takeIf { it.isNotBlank() },
        ).joinToString("\n\n")
    }

    suspend fun askGemini(
        apiKey: String,
        system: String,
        history: List<CoachMessage>,
        prompt: String,
        model: String = DEFAULT_MODEL,
    ): AskResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext AskResult.Failure("no_key", "Add your Gemini API key in Settings to use the coach.")
        }
        val selectedModel = if (model in MODELS) model else DEFAULT_MODEL
        val contents = history.takeLast(10).map { msg ->
            GeminiContent(
                role = if (msg.role == "assistant") "model" else "user",
                parts = listOf(GeminiPart(msg.content.take(4000))),
            )
        } + GeminiContent(role = "user", parts = listOf(GeminiPart(prompt.take(4000))))

        val payload = json.encodeToString(
            GenerateRequest(
                systemInstruction = GeminiContent(parts = listOf(GeminiPart(system))),
                contents = contents,
            ),
        )
        val encodedModel = URLEncoder.encode(selectedModel, "UTF-8")
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent")
            .addHeader("content-type", "application/json")
            .addHeader("x-goog-api-key", trimmedKey)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                when (response.code) {
                    400, 401, 403 -> AskResult.Failure("bad_key", "Gemini rejected the key. Check it in Settings.")
                    429 -> AskResult.Failure("rate_limited", "Gemini is rate limiting this key. Try again in a minute.")
                    in 200..299 -> {
                        val parsed = json.decodeFromString<GenerateResponse>(rawBody)
                        val text = parsed.candidates.firstOrNull()?.content?.parts
                            ?.joinToString("") { it.text }?.trim().orEmpty()
                        if (text.isEmpty()) {
                            val msg = if (parsed.promptFeedback?.blockReason != null) {
                                "Gemini declined to answer that."
                            } else {
                                "Gemini returned an empty answer. Try rephrasing."
                            }
                            AskResult.Failure("blocked", msg)
                        } else {
                            AskResult.Success(text)
                        }
                    }
                    else -> AskResult.Failure("error", "Gemini returned an error (${response.code}).")
                }
            }
        }.getOrElse {
            AskResult.Failure("offline", "You appear to be offline or the request timed out. Your question is saved and can be sent when you are back online.")
        }
    }
}
