package com.example.core.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.core.model.AiProviderMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Immutable
data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val providerLabel: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Streaming(val partialText: String) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

object AiAssistantService {
    private const val TAG = "AiAssistantService"
    private const val TIMEOUT_MS = 60_000L
    private const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

    private val GEMINI_FALLBACK_MODELS = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash"
    )

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun streamReply(
        provider: AiProviderMode,
        geminiApiKey: String,
        geminiModel: String,
        openAiApiKey: String,
        openAiModel: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val systemInstruction = """
            Ты — персональный интеллектуальный ассистент внутри приложения «Main Character».
            У тебя есть актуальная сводка по целям, проектам, финансам, напоминаниям, фокусу, данным и хронологии пользователя.
            Отвечай на русском языке, структурно, по делу, без воды и без эмодзи.
            Опирайся на реальные цифры и задачи из контекста; если данных по вопросу нет, прямо скажи об этом.
            Если даёшь план действий, формулируй короткие конкретные шаги.
        """.trimIndent()

        return when (provider) {
            AiProviderMode.GEMINI -> streamWithGeminiApiKey(
                apiKey = geminiApiKey,
                model = geminiModel,
                systemInstruction = systemInstruction,
                contextSummary = contextSummary,
                history = history,
                userQuery = userQuery,
                onPartialUpdate = onPartialUpdate
            )
            AiProviderMode.CHATGPT -> streamWithOpenAi(
                apiKey = openAiApiKey,
                model = openAiModel,
                systemInstruction = systemInstruction,
                contextSummary = contextSummary,
                history = history,
                userQuery = userQuery,
                onPartialUpdate = onPartialUpdate
            )
        }
    }

    private fun buildGeminiPayload(
        modelId: String,
        systemInstruction: String,
        contentsArray: JSONArray,
        includeThinkingConfig: Boolean
    ): String {
        val genConfig = JSONObject()
            .put("temperature", 0.7)
            .put("maxOutputTokens", 4096)
        if (includeThinkingConfig && modelId.startsWith("gemini-2.5")) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }
        return JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            .put("contents", contentsArray)
            .put("generationConfig", genConfig)
            .toString()
    }

    private suspend fun streamWithGeminiApiKey(
        apiKey: String,
        model: String,
        systemInstruction: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Укажите ваш Gemini API Key в настройках, чтобы использовать Gemini.")
        }

        val normalizedRequested = model.trim()
            .takeIf { it.isNotBlank() && it != "gemini-3.5-flash-lite" }
            ?: DEFAULT_GEMINI_MODEL
        val modelsToTry = buildList {
            add(normalizedRequested)
            GEMINI_FALLBACK_MODELS.forEach { fallback ->
                if (fallback != normalizedRequested) add(fallback)
            }
        }

        val contentsArray = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", "=== АКТУАЛЬНЫЙ КОНТЕКСТ ПРИЛОЖЕНИЯ ===\n$contextSummary")
                        )
                    )
            )
            put(
                JSONObject()
                    .put("role", "model")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", "Контекст принят. Готов помочь по вашим данным."))
                    )
            )
            history.takeLast(8).forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.isUser) "user" else "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                )
            }
            put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userQuery)))
            )
        }

        val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
        var lastError: Exception? = null

        try {
            return withTimeout(TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    for (candidateModel in modelsToTry) {
                        var useThinkingConfig = candidateModel.startsWith("gemini-2.5")
                        var retrySameModelWithoutThinking = false
                        var tryNextModel = false
                        val accumulated = StringBuilder()

                        do {
                            retrySameModelWithoutThinking = false
                            accumulated.clear()
                            val payload = buildGeminiPayload(
                                modelId = candidateModel,
                                systemInstruction = systemInstruction,
                                contentsArray = contentsArray,
                                includeThinkingConfig = useThinkingConfig
                            )
                            val sseUrl = "https://generativelanguage.googleapis.com/v1beta/models/" +
                                "$candidateModel:streamGenerateContent?alt=sse&key=$encodedKey"
                            val request = Request.Builder()
                                .url(sseUrl)
                                .header("Content-Type", "application/json")
                                .header("x-goog-api-key", cleanKey)
                                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                                .build()

                            try {
                                httpClient.newCall(request).execute().use { response ->
                                    if (!response.isSuccessful) {
                                        val errBody = response.body?.string().orEmpty()
                                        val apiMsg = extractGoogleError(errBody)
                                        if (response.code == 400 && useThinkingConfig &&
                                            (apiMsg.contains("thinking", ignoreCase = true) ||
                                                apiMsg.contains("Unknown name", ignoreCase = true))
                                        ) {
                                            useThinkingConfig = false
                                            retrySameModelWithoutThinking = true
                                            return@use
                                        }
                                        if (response.code == 404 || response.code == 503 ||
                                            (response.code == 400 && apiMsg.contains("not found", ignoreCase = true))
                                        ) {
                                            Log.w(TAG, "Gemini model $candidateModel returned ${response.code}; trying fallback")
                                            lastError = IllegalStateException("Модель $candidateModel недоступна ($apiMsg)")
                                            tryNextModel = true
                                            return@use
                                        }
                                        val humanMsg = when (response.code) {
                                            400, 403 -> apiMsg.ifBlank { "Недействительный Gemini API Key или нет доступа к API" }
                                            429 -> "Превышена квота запросов Gemini API. Попробуйте чуть позже."
                                            else -> apiMsg.ifBlank { "HTTP ${response.code}" }
                                        }
                                        throw IllegalStateException("Ошибка Gemini: $humanMsg")
                                    }

                                    val source = response.body?.source()
                                        ?: throw IllegalStateException("Пустой ответ от Gemini API")

                                    while (!source.exhausted()) {
                                        val line = source.readUtf8Line() ?: break
                                        if (!line.startsWith("data:")) continue
                                        val data = line.removePrefix("data:").trim()
                                        if (data.isEmpty() || data == "[DONE]") continue

                                        val piece = extractGeminiChunkText(data)
                                        if (piece.isNotEmpty()) {
                                            accumulated.append(piece)
                                            withContext(Dispatchers.Main) {
                                                onPartialUpdate(accumulated.toString())
                                            }
                                        }
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: IllegalStateException) {
                                throw e
                            } catch (e: Exception) {
                                lastError = e
                                Log.w(TAG, "SSE request failed on $candidateModel: ${e.message}")
                                tryNextModel = true
                            }
                        } while (retrySameModelWithoutThinking)

                        if (tryNextModel) continue

                        val streamed = accumulated.toString().trim()
                        if (streamed.isNotEmpty()) {
                            return@withContext streamed
                        }

                        // If SSE closed cleanly with empty stream, try unary generateContent once on same model
                        val unaryPayload = buildGeminiPayload(
                            modelId = candidateModel,
                            systemInstruction = systemInstruction,
                            contentsArray = contentsArray,
                            includeThinkingConfig = useThinkingConfig
                        )
                        val unaryUrl = "https://generativelanguage.googleapis.com/v1beta/models/" +
                            "$candidateModel:generateContent?key=$encodedKey"
                        val unaryReq = Request.Builder()
                            .url(unaryUrl)
                            .header("Content-Type", "application/json")
                            .header("x-goog-api-key", cleanKey)
                            .post(unaryPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                        httpClient.newCall(unaryReq).execute().use { unaryResp ->
                            val bodyStr = unaryResp.body?.string().orEmpty()
                            if (unaryResp.isSuccessful) {
                                val unaryText = extractGeminiChunkText(bodyStr).trim()
                                if (unaryText.isNotEmpty()) {
                                    withContext(Dispatchers.Main) {
                                        onPartialUpdate(unaryText)
                                    }
                                    return@withContext unaryText
                                }
                                val blockReason = extractBlockOrFinishReason(bodyStr)
                                if (blockReason.isNotEmpty()) {
                                    lastError = IllegalStateException("Ответ Gemini остановлен ($blockReason)")
                                }
                            } else if (unaryResp.code != 404 && unaryResp.code != 503) {
                                val apiMsg = extractGoogleError(bodyStr).ifBlank { "HTTP ${unaryResp.code}" }
                                throw IllegalStateException("Ошибка Gemini: $apiMsg")
                            }
                        }
                    }

                    throw IllegalStateException(
                        lastError?.message ?: "Не удалось получить ответ от Gemini. Проверьте API-ключ и сеть."
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            throw IllegalStateException("Превышено время ожидания ответа Gemini (60 сек). Проверьте соединение и повторите.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini error", e)
            throw IllegalStateException("Ошибка Gemini: ${e.localizedMessage ?: "сбой сети"}")
        }
    }

    private fun extractGeminiChunkText(jsonText: String): String {
        val json = runCatching { JSONObject(jsonText) }.getOrNull() ?: return ""
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        return sb.toString()
    }

    private fun extractBlockOrFinishReason(jsonText: String): String {
        val json = runCatching { JSONObject(jsonText) }.getOrNull() ?: return ""
        val block = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
        if (block.isNotBlank()) return block
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        return candidates.optJSONObject(0)?.optString("finishReason").orEmpty()
            .takeIf { it.isNotBlank() && it != "STOP" }
            .orEmpty()
    }

    private fun extractGoogleError(errBody: String): String {
        return runCatching {
            JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
    }

    private suspend fun streamWithOpenAi(
        apiKey: String,
        model: String,
        systemInstruction: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Для режима ChatGPT укажите ваш OpenAI API Key в настройках.")
        }

        val effectiveModel = model.trim().ifBlank { "gpt-4o-mini" }
        val messages = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "$systemInstruction\n\n=== ДАННЫЕ ПОЛЬЗОВАТЕЛЯ ===\n$contextSummary")
            )
            history.takeLast(8).forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.isUser) "user" else "assistant")
                        .put("content", msg.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userQuery))
        }

        val payload = JSONObject()
            .put("model", effectiveModel)
            .put("messages", messages)
            .put("stream", true)
            .toString()

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        try {
            withTimeout(TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = response.body?.string().orEmpty()
                            val apiMessage = runCatching {
                                JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty()
                            }.getOrDefault("")
                            val detail = apiMessage.ifBlank { "HTTP ${response.code}" }
                            throw IllegalStateException("Ошибка OpenAI ($detail)")
                        }

                        val source = response.body?.source()
                            ?: throw IllegalStateException("Пустой ответ от OpenAI API")

                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            if (data.isEmpty()) continue

                            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                            val choices = json.optJSONArray("choices") ?: continue
                            if (choices.length() == 0) continue
                            val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: continue
                            val piece = delta.optString("content", "")
                            if (piece.isNotEmpty()) {
                                accumulated.append(piece)
                                withContext(Dispatchers.Main) {
                                    onPartialUpdate(accumulated.toString())
                                }
                            }
                        }
                    }
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isEmpty()) {
                throw IllegalStateException("ChatGPT вернул пустой ответ. Попробуйте повторить запрос.")
            }
            return finalText
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "OpenAI request timed out", e)
            throw IllegalStateException("Превышено время ожидания ответа ChatGPT (60 сек).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI error", e)
            if (e is IllegalStateException) throw e
            throw IllegalStateException("Ошибка ChatGPT: ${e.localizedMessage ?: "сбой сети"}")
        }
    }
}
