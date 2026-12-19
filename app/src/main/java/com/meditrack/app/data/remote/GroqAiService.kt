package com.meditrack.app.data.remote

import com.meditrack.app.BuildConfig
import com.meditrack.app.domain.model.Frequency
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

sealed class AiIntentAction {
    data object None : AiIntentAction()

    data class AddMedicine(
        val name: String,
        val dosage: String,
        val frequency: Frequency,
        val scheduledTimes: List<String>,
        val totalStock: Int,
        val refillThreshold: Int,
        val durationDays: Int,
        val notes: String
    ) : AiIntentAction()

    data class ShowMedicines(val filter: String = "ALL") : AiIntentAction()

    data class ShowDoseLogs(val filterMedicine: String? = null, val days: Int = 7) : AiIntentAction()
}

data class AiAssistantResult(
    val replyText: String,
    val action: AiIntentAction = AiIntentAction.None
)

@Singleton
class GroqAiService @Inject constructor() {

    companion object {
        private const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
        private const val GROQ_MODELS_URL = "https://api.groq.com/openai/v1/models"
        private val CHAT_MODEL_CANDIDATES = listOf(
            "openai/gpt-oss-120b",
            "qwen/qwen3.8-27b",
            "openai/gpt-oss-20b"
        )
    }

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(jsonParser)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 45_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 45_000
        }
    }

    suspend fun chatWithRag(
        userQuery: String,
        recentHistory: List<Pair<Boolean, String>>,
        patientContext: String,
        medicalKnowledgeContext: String
    ): AiAssistantResult {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            return offlineFallback(
                userQuery = userQuery,
                reason = "CarePulse AI cloud model is not configured yet (add GROQ_API_KEY to secrets.properties)."
            )
        }

        return try {
            val systemPrompt = buildSystemPrompt(patientContext, medicalKnowledgeContext)
            val messagesJson = buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    }
                )
                recentHistory.takeLast(8).forEach { (isUser, content) ->
                    add(
                        buildJsonObject {
                            put("role", if (isUser) "user" else "assistant")
                            put("content", content)
                        }
                    )
                }
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", userQuery)
                    }
                )
            }

            val content = requestWithModelFallback(apiKey, messagesJson)
            parseStructuredResponse(content)
        } catch (e: Exception) {
            offlineFallback(
                userQuery = userQuery,
                reason = e.message ?: e.localizedMessage ?: "offline"
            )
        }
    }

    private suspend fun requestWithModelFallback(
        apiKey: String,
        messagesJson: JsonArray
    ): String {
        val tried = linkedSetOf<String>()
        var lastError = "Unable to reach Groq chat model."

        suspend fun tryModel(modelId: String): String? {
            if (!tried.add(modelId)) return null
            val payloadWithJson = buildJsonObject {
                put("model", modelId)
                put("temperature", 0.2)
                put("max_tokens", 1600)
                put("response_format", buildJsonObject { put("type", "json_object") })
                put("messages", messagesJson)
            }

            val firstResp = client.post(GROQ_URL) {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                setBody(payloadWithJson)
            }
            val firstBody = firstResp.bodyAsText()
            if (firstResp.status.isSuccess()) {
                return extractChoiceContent(firstBody)
            }

            // If response_format json_object isn't supported on this model, retry plain text JSON prompt
            if (firstResp.status.value == 400 && firstBody.contains("response_format", ignoreCase = true)) {
                val plainPayload = buildJsonObject {
                    put("model", modelId)
                    put("temperature", 0.2)
                    put("max_tokens", 1600)
                    put("messages", messagesJson)
                }
                val retryResp = client.post(GROQ_URL) {
                    contentType(ContentType.Application.Json)
                    header(HttpHeaders.Authorization, "Bearer $apiKey")
                    setBody(plainPayload)
                }
                val retryBody = retryResp.bodyAsText()
                if (retryResp.status.isSuccess()) {
                    return extractChoiceContent(retryBody)
                }
                lastError = "AI service returned HTTP ${retryResp.status.value}"
            } else {
                lastError = when (firstResp.status.value) {
                    401 -> "Invalid Groq API key (HTTP 401)"
                    404 -> "Model $modelId unavailable (HTTP 404)"
                    else -> "AI service returned HTTP ${firstResp.status.value}"
                }
                if (firstResp.status.value == 401) {
                    throw IllegalStateException(lastError)
                }
            }
            return null
        }

        for (candidate in CHAT_MODEL_CANDIDATES) {
            val result = tryModel(candidate)
            if (result != null) return result
        }

        // Dynamic fallback: query active Groq models list in case defaults changed
        val liveCandidates = fetchLiveChatModels(apiKey)
        for (liveModel in liveCandidates) {
            val result = tryModel(liveModel)
            if (result != null) return result
        }

        throw IllegalStateException(lastError)
    }

    private suspend fun fetchLiveChatModels(apiKey: String): List<String> {
        return runCatching {
            val resp = client.get(GROQ_MODELS_URL) {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
            }
            if (!resp.status.isSuccess()) return@runCatching emptyList()
            val root = jsonParser.parseToJsonElement(resp.bodyAsText()).jsonObject
            val data = root["data"] as? JsonArray ?: return@runCatching emptyList()
            val excludedTokens = listOf("whisper", "tts", "guard", "orpheus", "playai", "embed")
            data.mapNotNull { el ->
                val id = (el as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (id.isBlank() || excludedTokens.any { id.contains(it, ignoreCase = true) }) null else id
            }.sortedByDescending { id ->
                when {
                    id.contains("120b") -> 4
                    id.contains("qwen") -> 3
                    id.contains("llama") -> 2
                    else -> 1
                }
            }.take(5)
        }.getOrDefault(emptyList())
    }

    private fun extractChoiceContent(bodyText: String): String {
        val root = jsonParser.parseToJsonElement(bodyText).jsonObject
        return root["choices"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject
            ?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Empty AI response.")
    }

    suspend fun askGroq(prompt: String, medicineContext: String): String {
        return chatWithRag(
            userQuery = prompt,
            recentHistory = emptyList(),
            patientContext = medicineContext,
            medicalKnowledgeContext = ""
        ).replyText
    }

    private fun buildSystemPrompt(
        patientContext: String,
        medicalKnowledgeContext: String
    ): String = """
        You are CarePulse AI — a warm, supportive, empathetic friend AND an accurate clinical medication assistant inside the CarePulse Health app.
        
        PERSONALITY & TONE:
        - Speak like a caring, trustworthy friend: natural, warm, reassuring, and easy to read (short paragraphs or clean bullet points).
        - Use the patient's name naturally when appropriate, celebrate good adherence, and never sound robotic or judgmental if a dose was missed.
        
        MEDICAL ACCURACY & RAG GROUNDING RULES (CRITICAL):
        1. Ground all personal facts (medicines, dosages, remaining stock, schedule times, and dose logs) STRICTLY in the RETRIEVED PATIENT DATA below. NEVER invent or guess medicines or logs that are not in the data.
        2. Ground drug information, warnings, interactions, and timing advice in the RETRIEVED MEDICAL KNOWLEDGE (OpenFDA, NIH MedlinePlus, clinical KB) below and established medical pharmacology.
        3. If you are not 100% certain about a personalized medical decision (e.g., changing a prescription dose, pregnancy/pediatric dosing, severe side effects, complex interactions), say so clearly and advise checking with a doctor or pharmacist.
        4. For red-flag symptoms (trouble breathing, swelling of lips/throat, chest pain, severe bleeding, overdose), tell the user to seek urgent medical care immediately.
        5. Always include a brief friendly reminder when giving medical guidance that it's informational and to confirm clinical changes with their healthcare provider.
        
        CAPABILITIES / STRUCTURED ACTIONS:
        You MUST reply ONLY with valid JSON matching this schema:
        {
          "reply": "Your friendly, accurate response text here",
          "action_type": "NONE | ADD_MEDICINE | SHOW_MEDICINES | SHOW_DOSE_LOGS",
          "medicine": {
            "name": "Drug name",
            "dosage": "e.g. 500 mg",
            "frequency": "ONCE_DAILY | TWICE_DAILY | THREE_TIMES_DAILY | CUSTOM",
            "scheduled_times": ["08:00", "20:00"],
            "total_stock": 14,
            "refill_threshold": 5,
            "duration_days": 14,
            "notes": "e.g. After meals"
          },
          "medicine_filter": "ALL | ACTIVE | LOW_STOCK",
          "log_filter_medicine": null,
          "log_days": 7
        }
        
        WHEN TO USE EACH action_type:
        - ADD_MEDICINE: ONLY when the user explicitly asks to add, save, or schedule a medicine AND provides a medicine name (fill sensible defaults for missing optional fields like 08:00 / 20:00 or total_stock=14, and mention what you added in "reply"). If they ask to add a medicine WITHOUT naming one, use NONE and warmly ask for the name, dosage, and times.
        - SHOW_MEDICINES: When the user asks to see, list, check, or view their medicines, schedule, or stock/refills (also summarize key highlights in "reply"; set medicine_filter to LOW_STOCK if asking about refills/low stock, else ALL).
        - SHOW_DOSE_LOGS: When the user asks to see their dose logs, adherence, missed/taken history, or "did I take my medicine?" (set log_filter_medicine to a medicine name if they asked about a specific drug, else null; set log_days e.g. 1 for today, 7 for week, 30 for month).
        - NONE: For general medical/drug Q&A, interaction questions, side effects, or conversation.
        
        === RETRIEVED PATIENT DATA ===
        $patientContext
        
        === RETRIEVED MEDICAL KNOWLEDGE (RAG) ===
        ${medicalKnowledgeContext.ifBlank { "No external drug monograph retrieved for this query; rely on verified clinical safety rules." }}
    """.trimIndent()

    private fun parseStructuredResponse(rawContent: String): AiAssistantResult {
        val withoutThink = rawContent.replace(Regex("""<think>.*?</think>""", RegexOption.DOT_MATCHES_ALL), "").trim()
        val unwrapped = withoutThink
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = unwrapped.indexOf('{')
        val end = unwrapped.lastIndexOf('}')
        val jsonSlice = if (start >= 0 && end > start) unwrapped.substring(start, end + 1) else unwrapped

        val obj = runCatching { jsonParser.parseToJsonElement(jsonSlice).jsonObject }.getOrNull()
            ?: return AiAssistantResult(replyText = withoutThink.ifBlank { rawContent })

        val reply = obj["reply"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: withoutThink.ifBlank { rawContent }

        val actionType = obj["action_type"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty()
        val action: AiIntentAction = when (actionType) {
            "ADD_MEDICINE" -> parseAddMedicine(obj["medicine"] as? JsonObject) ?: AiIntentAction.None
            "SHOW_MEDICINES" -> {
                val filter = obj["medicine_filter"]?.jsonPrimitive?.contentOrNull?.uppercase() ?: "ALL"
                AiIntentAction.ShowMedicines(filter)
            }
            "SHOW_DOSE_LOGS" -> {
                val filterMed = obj["log_filter_medicine"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val days = (obj["log_days"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 90) ?: 7
                AiIntentAction.ShowDoseLogs(filterMed, days)
            }
            else -> AiIntentAction.None
        }

        return AiAssistantResult(replyText = reply, action = action)
    }

    private fun parseAddMedicine(medObj: JsonObject?): AiIntentAction.AddMedicine? {
        if (medObj == null) return null
        val name = medObj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (name.isBlank()) return null

        val dosage = medObj["dosage"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "1 tablet" }
        val freq = parseFrequency(medObj["frequency"]?.jsonPrimitive?.contentOrNull)
        val times = (medObj["scheduled_times"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.filter { Regex("""^\d{2}:\d{2}$""").matches(it) }
            .orEmpty()
            .ifEmpty { defaultTimesFor(freq) }

        val durationDays = (medObj["duration_days"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 365) ?: 14
        val totalStock = (medObj["total_stock"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 500)
            ?: (durationDays * times.size.coerceAtLeast(1)).coerceIn(1, 500)
        val threshold = (medObj["refill_threshold"] as? JsonPrimitive)?.intOrNull
            ?.coerceIn(1, totalStock)
            ?: minOf(5, maxOf(1, totalStock / 4))
        val notes = medObj["notes"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

        return AiIntentAction.AddMedicine(
            name = name,
            dosage = dosage,
            frequency = freq,
            scheduledTimes = times,
            totalStock = totalStock,
            refillThreshold = threshold,
            durationDays = durationDays,
            notes = notes
        )
    }

    private fun offlineFallback(userQuery: String, reason: String): AiAssistantResult {
        val q = userQuery.lowercase()
        return when {
            q.contains("log") || q.contains("missed") || q.contains("taken") || q.contains("history") -> {
                AiAssistantResult(
                    replyText = "Hey! I had a quick hiccup reaching the cloud AI ($reason), but I pulled your dose logs directly from your CarePulse Health records right below.",
                    action = AiIntentAction.ShowDoseLogs(days = 7)
                )
            }
            q.contains("medicine") || q.contains("meds") || q.contains("stock") || q.contains("refill") || q.contains("schedule") -> {
                val filter = if (q.contains("low") || q.contains("refill") || q.contains("stock")) "LOW_STOCK" else "ALL"
                AiAssistantResult(
                    replyText = "Hey! I couldn't reach the cloud AI right now ($reason), so I pulled your saved medicines straight from your CarePulse Health database below.",
                    action = AiIntentAction.ShowMedicines(filter = filter)
                )
            }
            else -> {
                AiAssistantResult(
                    replyText = "Hey friend — I'm having trouble connecting right now ($reason). You can still ask me to \"show my medicines\" or \"show my dose logs\" offline, and I've attached trusted medical links below if you need quick reference!"
                )
            }
        }
    }

    private fun parseFrequency(raw: String?): Frequency {
        val normalized = raw?.trim()?.uppercase().orEmpty()
        return when {
            normalized == "ONCE_DAILY" || normalized.contains("ONCE") -> Frequency.ONCE_DAILY
            normalized == "TWICE_DAILY" || normalized.contains("TWICE") -> Frequency.TWICE_DAILY
            normalized == "THREE_TIMES_DAILY" || normalized.contains("THREE") -> Frequency.THREE_TIMES_DAILY
            else -> Frequency.CUSTOM
        }
    }

    private fun defaultTimesFor(frequency: Frequency): List<String> = when (frequency) {
        Frequency.ONCE_DAILY -> listOf("08:00")
        Frequency.TWICE_DAILY -> listOf("08:00", "20:00")
        Frequency.THREE_TIMES_DAILY -> listOf("08:00", "14:00", "20:00")
        Frequency.CUSTOM -> listOf("08:00")
    }
}
