package com.meditrack.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.meditrack.app.BuildConfig
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.domain.model.Medicine
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ScannedMedicineDraft(
    val localId: String = UUID.randomUUID().toString(),
    val name: String,
    val dosage: String,
    val frequency: Frequency,
    val scheduledTimes: List<String>,
    val totalStock: Int,
    val refillThreshold: Int = 5,
    val durationDays: Int = 14,
    val notes: String = "",
    val selected: Boolean = true
) {
    fun toMedicine(ownerEmail: String?, color: Int): Medicine {
        val cleanTimes = scheduledTimes
            .map { it.trim() }
            .filter { Regex("""^\d{2}:\d{2}$""").matches(it) }
            .ifEmpty { defaultTimesFor(frequency) }
        val safeStock = totalStock.coerceIn(1, 500)
        val safeThreshold = refillThreshold.coerceIn(1, safeStock)
        val safeDays = durationDays.coerceIn(1, 365)
        val startMillis = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val endMillis = startMillis + safeDays * 86_400_000L

        return Medicine(
            name = name.trim(),
            dosage = dosage.trim().ifBlank { "1 tablet" },
            frequency = frequency,
            scheduledTimes = cleanTimes,
            startDate = startMillis,
            endDate = endMillis,
            totalStock = safeStock,
            remainingStock = safeStock,
            refillThreshold = safeThreshold,
            notes = notes.trim().ifBlank { null },
            color = color,
            isActive = true,
            ownerEmail = ownerEmail?.trim()?.lowercase()?.ifBlank { null }
        )
    }
}

data class PrescriptionScanResult(
    val rawOcrText: String,
    val medicines: List<ScannedMedicineDraft>,
    val visionModel: String,
    val mappingModel: String
)

@Singleton
class PrescriptionScannerService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
        private val VISION_MODELS = listOf(
            "qwen/qwen3.8-27b",
            "meta-models/muse-spark-open",
            "meta-llama/llama-4-scout-17b-16e-instruct"
        )
        private val HIGH_REASONING_MODELS = listOf(
            "openai/gpt-oss-120b",
            "qwen/qwen3.8-27b",
            "openai/gpt-oss-20b"
        )
        private const val MAX_IMAGE_DIM = 1600
    }

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(jsonParser)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 60_000
        }
    }

    suspend fun scanPrescription(imageUri: Uri): Result<PrescriptionScanResult> =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.GROQ_API_KEY
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("GROQ_API_KEY is missing. Add it to secrets.properties and rebuild.")
                )
            }

            try {
                val base64Image = encodeImageToBase64(imageUri)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Unable to read the selected prescription image.")
                    )

                // Pass 1: Vision OCR + initial medicine detection
                val (usedVisionModel, visionContent) = callGroqVision(apiKey, base64Image)
                val visionParsed = parseExtractionJson(visionContent)
                val rawOcr = visionParsed.first.ifBlank { visionContent }

                // Pass 2: High-model reasoning refinement & exact CarePulse DB field mapping
                var usedMappingModel = usedVisionModel
                val refinedMedicines = try {
                    val (modelUsed, refinedJson) = callGroqHighModelMapping(apiKey, rawOcr, visionContent)
                    usedMappingModel = modelUsed
                    val (_, mapped) = parseExtractionJson(refinedJson)
                    mapped.ifEmpty { visionParsed.second }
                } catch (_: Exception) {
                    visionParsed.second
                }

                if (refinedMedicines.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("No medicines could be recognized from this image. Try a clearer, well-lit photo.")
                    )
                }

                Result.success(
                    PrescriptionScanResult(
                        rawOcrText = rawOcr,
                        medicines = refinedMedicines,
                        visionModel = usedVisionModel,
                        mappingModel = usedMappingModel
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun callGroqVision(apiKey: String, base64Jpeg: String): Pair<String, String> {
        val systemInstruction = """
            You are an expert medical prescription OCR and structured data extractor for CarePulse Health.
            Carefully transcribe all visible text from the prescription image (medicine names, strengths/dosages, regimens like OD/BD/TDS/QID/HS/SOS, durations, meal instructions, and quantities), then extract every prescribed medicine into strict JSON.
            Reply ONLY with valid JSON (no markdown fences) matching this exact schema:
            {
              "ocr_text": "full transcribed text from prescription",
              "medicines": [
                {
                  "name": "Medicine name without dosage if separated",
                  "dosage": "e.g. 500mg or 10ml or 1 tab",
                  "frequency": "ONCE_DAILY | TWICE_DAILY | THREE_TIMES_DAILY | CUSTOM",
                  "scheduled_times": ["08:00", "20:00"],
                  "total_stock": 14,
                  "refill_threshold": 5,
                  "duration_days": 7,
                  "notes": "e.g. After meals"
                }
              ]
            }
        """.trimIndent()

        val messages = buildJsonArray {
            add(
                buildJsonObject {
                    put("role", "system")
                    put("content", systemInstruction)
                }
            )
            add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("type", "text")
                                    put(
                                        "text",
                                        "Read this prescription image and return the OCR transcription and structured CarePulse medicines JSON."
                                    )
                                }
                            )
                            add(
                                buildJsonObject {
                                    put("type", "image_url")
                                    put(
                                        "image_url",
                                        buildJsonObject {
                                            put("url", "data:image/jpeg;base64,$base64Jpeg")
                                        }
                                    )
                                }
                            )
                        }
                    )
                }
            )
        }

        return postWithModelFallback(apiKey, VISION_MODELS) { modelId ->
            buildJsonObject {
                put("model", modelId)
                put("temperature", 0.1)
                put("max_tokens", 2048)
                put("messages", messages)
            }
        }
    }

    private suspend fun callGroqHighModelMapping(
        apiKey: String,
        rawOcr: String,
        initialVisionOutput: String
    ): Pair<String, String> {
        val systemInstruction = """
            You are a clinical pharmacist normalization engine for CarePulse Health's Room database.
            Given prescription OCR text and an initial extraction, normalize and verify every medicine so it maps cleanly to CarePulse database columns:
            - name: String (clean drug/brand name, properly capitalized)
            - dosage: String (strength & unit/form, e.g. "500 mg", "1 tablet", "5 ml")
            - frequency: MUST be one of EXACTLY ["ONCE_DAILY", "TWICE_DAILY", "THREE_TIMES_DAILY", "CUSTOM"]
              * OD / once daily / HS / Q24H -> ONCE_DAILY
              * BD / BID / 1-0-1 / twice daily -> TWICE_DAILY
              * TDS / TID / 1-1-1 / thrice daily -> THREE_TIMES_DAILY
              * QID / 4x / SOS / PRN / custom -> CUSTOM
            - scheduled_times: Array of 24h "HH:mm" strings matching frequency (e.g. ["08:00"], ["08:00","20:00"], ["08:00","14:00","20:00"]; if HS/night use ["21:00"])
            - duration_days: Integer >= 1 (default 14 if unspecified)
            - total_stock: Integer >= 1 (total tablets/doses prescribed; compute duration_days * doses_per_day if not explicitly stated)
            - refill_threshold: Integer >= 1 and <= total_stock (usually 5, or max(1, total_stock / 4) for short courses)
            - notes: String (meal timing like "After food (PC)", "Before breakfast", diagnosis context, or warnings)
            Reply ONLY with valid JSON:
            { "ocr_text": "...", "medicines": [ ... ] }
        """.trimIndent()

        val messages = buildJsonArray {
            add(
                buildJsonObject {
                    put("role", "system")
                    put("content", systemInstruction)
                }
            )
            add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        "OCR Text:\n$rawOcr\n\nInitial Vision JSON:\n$initialVisionOutput"
                    )
                }
            )
        }

        return postWithModelFallback(apiKey, HIGH_REASONING_MODELS) { modelId ->
            buildJsonObject {
                put("model", modelId)
                put("temperature", 0.0)
                put("max_tokens", 2048)
                put("response_format", buildJsonObject { put("type", "json_object") })
                put("messages", messages)
            }
        }
    }

    private suspend fun postWithModelFallback(
        apiKey: String,
        candidates: List<String>,
        buildPayload: (String) -> JsonObject
    ): Pair<String, String> {
        var lastException: Exception? = null
        for (modelId in candidates) {
            try {
                return modelId to postGroqCompletion(apiKey, buildPayload(modelId))
            } catch (e: Exception) {
                lastException = e
                val msg = e.message.orEmpty()
                if (msg.contains("401")) throw e
                // If response_format json_object caused 400, retry without it
                if (msg.contains("400") && msg.contains("response_format", ignoreCase = true)) {
                    val stripped = buildJsonObject {
                        buildPayload(modelId).forEach { (k, v) -> if (k != "response_format") put(k, v) }
                    }
                    runCatching { return modelId to postGroqCompletion(apiKey, stripped) }
                }
            }
        }
        throw lastException ?: IllegalStateException("No supported Groq model succeeded.")
    }

    private suspend fun postGroqCompletion(apiKey: String, payload: JsonObject): String {
        val response = client.post(GROQ_URL) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            setBody(payload)
        }
        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Groq API error (${response.status.value}): $bodyText")
        }
        val root = jsonParser.parseToJsonElement(bodyText).jsonObject
        val choices = root["choices"]?.jsonArray
        val firstMessage = choices?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
        return firstMessage?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Empty response from Groq model.")
    }

    private fun parseExtractionJson(rawContent: String): Pair<String, List<ScannedMedicineDraft>> {
        val jsonSlice = extractJsonObjectSlice(rawContent) ?: return "" to emptyList()
        val obj = runCatching { jsonParser.parseToJsonElement(jsonSlice).jsonObject }.getOrNull()
            ?: return "" to emptyList()

        val ocrText = obj["ocr_text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val array = obj["medicines"] as? JsonArray ?: return ocrText to emptyList()

        val items = array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val name = item["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null

            val dosage = item["dosage"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "1 tablet" }
            val freq = parseFrequency(item["frequency"]?.jsonPrimitive?.contentOrNull)
            val parsedTimes = (item["scheduled_times"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.filter { Regex("""^\d{2}:\d{2}$""").matches(it) }
                .orEmpty()
                .ifEmpty { defaultTimesFor(freq) }

            val durationDays = (item["duration_days"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 365) ?: 14
            val dosesPerDay = parsedTimes.size.coerceAtLeast(1)
            val rawStock = (item["total_stock"] as? JsonPrimitive)?.intOrNull
            val totalStock = (rawStock ?: (durationDays * dosesPerDay)).coerceIn(1, 500)
            val rawThreshold = (item["refill_threshold"] as? JsonPrimitive)?.intOrNull
            val threshold = (rawThreshold ?: minOf(5, maxOf(1, totalStock / 4))).coerceIn(1, totalStock)
            val notes = item["notes"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

            ScannedMedicineDraft(
                name = name,
                dosage = dosage,
                frequency = freq,
                scheduledTimes = parsedTimes,
                totalStock = totalStock,
                refillThreshold = threshold,
                durationDays = durationDays,
                notes = notes
            )
        }
        return ocrText to items
    }

    private fun extractJsonObjectSlice(text: String): String? {
        val withoutThink = text.replace(Regex("""<think>.*?</think>""", RegexOption.DOT_MATCHES_ALL), "").trim()
        val cleaned = withoutThink
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }

    private fun parseFrequency(raw: String?): Frequency {
        val normalized = raw?.trim()?.uppercase().orEmpty()
        return when {
            normalized == "ONCE_DAILY" || normalized.contains("ONCE") || normalized == "OD" -> Frequency.ONCE_DAILY
            normalized == "TWICE_DAILY" || normalized.contains("TWICE") || normalized == "BD" || normalized == "BID" -> Frequency.TWICE_DAILY
            normalized == "THREE_TIMES_DAILY" || normalized.contains("THREE") || normalized == "TDS" || normalized == "TID" -> Frequency.THREE_TIMES_DAILY
            else -> Frequency.CUSTOM
        }
    }

    private fun encodeImageToBase64(uri: Uri): String? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_IMAGE_DIM) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val bitmap = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(
                rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
            )
            if (rotated !== rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }

        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }
}

private fun defaultTimesFor(frequency: Frequency): List<String> = when (frequency) {
    Frequency.ONCE_DAILY -> listOf("08:00")
    Frequency.TWICE_DAILY -> listOf("08:00", "20:00")
    Frequency.THREE_TIMES_DAILY -> listOf("08:00", "14:00", "20:00")
    Frequency.CUSTOM -> listOf("08:00")
}
