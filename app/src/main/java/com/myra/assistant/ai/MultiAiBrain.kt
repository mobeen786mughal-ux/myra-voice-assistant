package com.myra.assistant.ai

import com.myra.assistant.data.AiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AiDecision(
    val replyText: String,
    val actionType: String = "none",
    val actionTarget: String = ""
)

class MultiAiBrain(private val httpClient: OkHttpClient = OkHttpClient()) {

    suspend fun askMyra(
        provider: AiProvider,
        model: String,
        apiKey: String,
        userCommand: String,
        screenSummary: String
    ): AiDecision = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext AiDecision(
                replyText = "API key set nahi hai. Settings mein ja kar API key add karein.",
                actionType = "none"
            )
        }

        val systemPrompt = """
            You are Myra, an Android voice assistant.
            Respond strictly in valid JSON with keys:
            "reply": short clear response for the user,
            "action": one of ["none", "open_app", "click", "type", "scroll_down", "scroll_up", "home", "back"],
            "target": app name, button/text label, or text to type (empty if not needed).
            Screen context: $screenSummary
        """.trimIndent()

        val rawBody = when (provider) {
            AiProvider.GEMINI -> callGemini(model, apiKey, systemPrompt, userCommand)
            AiProvider.CLAUDE -> callClaude(model, apiKey, systemPrompt, userCommand)
            AiProvider.GROQ, AiProvider.OPENAI, AiProvider.GROK ->
                callOpenAiCompatible(provider.endpoint, model, apiKey, systemPrompt, userCommand)
        }

        parseDecision(rawBody)
    }

    private fun callOpenAiCompatible(
        url: String,
        model: String,
        apiKey: String,
        systemPrompt: String,
        userCommand: String
    ): String {
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userCommand))
            })
        }
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return """{"reply":"API error ${res.code}","action":"none","target":""}"""
            return JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
        }
    }

    private fun callGemini(
        model: String,
        apiKey: String,
        systemPrompt: String,
        userCommand: String
    ): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().put("parts", JSONArray().apply {
                    put(JSONObject().put("text", "$systemPrompt\nUser command:$userCommand"))
                }))
            })
        }
        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return """{"reply":"Gemini error ${res.code}","action":"none","target":""}"""
            return JSONObject(body)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
        }
    }

    private fun callClaude(
        model: String,
        apiKey: String,
        systemPrompt: String,
        userCommand: String
    ): String {
        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", 300)
            put("system", systemPrompt)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "user").put("content", userCommand))
            })
        }
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return """{"reply":"Claude error ${res.code}","action":"none","target":""}"""
            return JSONObject(body)
                .optJSONArray("content")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
        }
    }

    private fun parseDecision(raw: String): AiDecision {
        val clean = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val obj = JSONObject(clean)
            AiDecision(
                replyText = obj.optString("reply", clean),
                actionType = obj.optString("action", "none"),
                actionTarget = obj.optString("target", "")
            )
        } catch (_: Exception) {
            AiDecision(replyText = clean.ifBlank { "Jawab nahi mila." }, actionType = "none")
        }
    }
}
