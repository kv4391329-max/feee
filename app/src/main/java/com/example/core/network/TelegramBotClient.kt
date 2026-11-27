package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class TelegramMediaUpload(
    val file: File,
    val isVideo: Boolean
)

object TelegramBotClient {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    fun resolveChatId(rawChatId: String, fallbackChannel: String): String {
        val primary = rawChatId.trim().ifBlank { fallbackChannel.trim() }
        if (primary.isEmpty()) return ""
        if (primary.startsWith("-100") || primary.startsWith("-") && primary.drop(1).all { it.isDigit() }) {
            return primary
        }
        val cleaned = primary
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("t.me/")
            .removePrefix("telegram.me/")
            .trim('/')
            .substringBefore('/')
        return when {
            cleaned.isEmpty() -> ""
            cleaned.startsWith("@") -> cleaned
            cleaned.all { it.isDigit() } -> cleaned
            else -> "@$cleaned"
        }
    }

    fun formatChannelPostText(
        dateText: String,
        location: String,
        description: String
    ): String = buildString {
        if (dateText.isNotBlank()) {
            append(dateText.trim())
        }
        if (location.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(location.trim())
        }
        if (description.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append(description.trim())
        }
    }

    suspend fun sendChannelPost(
        botToken: String,
        chatId: String,
        text: String,
        mediaItems: List<TelegramMediaUpload>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = botToken.trim().removePrefix("bot")
            require(token.contains(":")) {
                "Укажите корректный Token Telegram-бота в Настройках"
            }
            require(chatId.isNotBlank()) {
                "Укажите @канал или Chat ID в Настройках или Профиле"
            }

            val existingMedia = mediaItems.filter { it.file.exists() && it.file.length() > 0L }.take(10)
            val safeCaption = if (text.length > 1020) text.take(1017) + "..." else text

            when {
                existingMedia.isEmpty() -> {
                    require(text.isNotBlank()) { "Введите описание или прикрепите фото/видео" }
                    sendMessage(token, chatId, text)
                }
                existingMedia.size == 1 -> {
                    val item = existingMedia.first()
                    if (item.isVideo) {
                        sendSingleVideo(token, chatId, item.file, safeCaption)
                    } else {
                        sendSinglePhoto(token, chatId, item.file, safeCaption)
                    }
                    if (text.length > 1020) {
                        sendMessage(token, chatId, text.drop(1017).trim())
                    }
                }
                else -> {
                    sendMediaGroup(token, chatId, existingMedia, safeCaption)
                    if (text.length > 1020) {
                        sendMessage(token, chatId, text.drop(1017).trim())
                    }
                }
            }
            "Опубликовано в Telegram и сохранено локально"
        }
    }

    private fun sendMessage(token: String, chatId: String, text: String) {
        val bodyJson = JSONObject()
            .put("chat_id", chatId)
            .put("text", text)
            .toString()
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendMessage")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        executeTelegramRequest(request)
    }

    private fun sendSinglePhoto(token: String, chatId: String, file: File, caption: String) {
        val mediaType = "image/*".toMediaType()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)
            .apply {
                if (caption.isNotBlank()) addFormDataPart("caption", caption)
            }
            .addFormDataPart("photo", file.name, file.asRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendPhoto")
            .post(multipart)
            .build()
        executeTelegramRequest(request)
    }

    private fun sendSingleVideo(token: String, chatId: String, file: File, caption: String) {
        val mediaType = "video/mp4".toMediaType()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)
            .addFormDataPart("supports_streaming", "true")
            .apply {
                if (caption.isNotBlank()) addFormDataPart("caption", caption)
            }
            .addFormDataPart("video", file.name, file.asRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendVideo")
            .post(multipart)
            .build()
        executeTelegramRequest(request)
    }

    private fun sendMediaGroup(
        token: String,
        chatId: String,
        items: List<TelegramMediaUpload>,
        caption: String
    ) {
        val mediaArray = JSONArray()
        val multipartBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)

        items.forEachIndexed { idx, item ->
            val attachKey = "media$idx"
            val entry = JSONObject()
                .put("type", if (item.isVideo) "video" else "photo")
                .put("media", "attach://$attachKey")
            if (idx == 0 && caption.isNotBlank()) {
                entry.put("caption", caption)
            }
            if (item.isVideo) {
                entry.put("supports_streaming", true)
            }
            mediaArray.put(entry)

            val mime = if (item.isVideo) "video/mp4" else "image/*"
            multipartBuilder.addFormDataPart(
                attachKey,
                item.file.name,
                item.file.asRequestBody(mime.toMediaType())
            )
        }

        multipartBuilder.addFormDataPart("media", mediaArray.toString())
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendMediaGroup")
            .post(multipartBuilder.build())
            .build()
        executeTelegramRequest(request)
    }

    private fun executeTelegramRequest(request: Request) {
        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
            val ok = parsed?.optBoolean("ok", response.isSuccessful) ?: response.isSuccessful
            if (!response.isSuccessful || !ok) {
                val desc = parsed?.optString("description").orEmpty().ifBlank { "HTTP ${response.code}" }
                throw IllegalStateException("Telegram API: $desc")
            }
        }
    }
}
