package com.meditrack.app.data.remote

import com.meditrack.app.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GroqMessage(val role: String, val content: String)

@Serializable
data class GroqRequest(val model: String = "llama3-70b-8192", val messages: List<GroqMessage>)

@Serializable
data class GroqChoice(val message: GroqMessage)

@Serializable
data class GroqResponse(val choices: List<GroqChoice>)

class GroqAiService {
    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private val apiKey: String = BuildConfig.GROQ_API_KEY

    suspend fun askGroq(prompt: String, medicineContext: String): String {
        if (apiKey.isBlank()) {
            return "CarePulse AI is not configured yet. Add GROQ_API_KEY to secrets.properties and rebuild to enable AI assistance."
        }
        return try {
            val systemPrompt =
                "You are CarePulse Health AI Assistant, a supportive medication and adherence helper. " +
                    "Analyze the patient's active medicines and provide clear, practical guidance with a reminder to confirm medical decisions with a healthcare professional. " +
                    "Patient Data: $medicineContext"
            val request = GroqRequest(
                messages = listOf(
                    GroqMessage("system", systemPrompt),
                    GroqMessage("user", prompt)
                )
            )
            val response: GroqResponse = client.post("https://api.groq.com/openai/v1/chat/completions") {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                setBody(request)
            }.body()
            response.choices.firstOrNull()?.message?.content ?: "No response from CarePulse AI."
        } catch (e: Exception) {
            "Error connecting to CarePulse AI: ${e.localizedMessage}"
        }
    }
}
