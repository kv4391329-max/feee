package com.example.core.network

import android.graphics.BitmapFactory
import android.webkit.MimeTypeMap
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

enum class TelegramMediaType {
    PHOTO,
    VIDEO,
    AUDIO,
    DOCUMENT
}

data class TelegramMediaUpload(
    val file: File,
    val mediaType: TelegramMediaType
) {
    constructor(file: File, isVideo: Boolean) : this(
        file = file,
        mediaType = if (isVideo) TelegramMediaType.VIDEO else classifyByFileExtension(file)
    )

    companion object {
        private val VIDEO_EXTS = setOf("mp4", "mov", "webm", "mkv", "3gp", "m4v", "avi")
        private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr", "wma")
        private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

        fun classifyByFileExtension(file: File): TelegramMediaType {
            val ext = file.extension.lowercase()
            return when {
                ext in VIDEO_EXTS -> TelegramMediaType.VIDEO
                ext in AUDIO_EXTS -> TelegramMediaType.AUDIO
                ext in IMAGE_EXTS -> TelegramMediaType.PHOTO
                else -> TelegramMediaType.DOCUMENT
            }
        }
    }
}

object TelegramBotClient {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    private const val MAX_BOT_UPLOAD_BYTES = 48_000_000L

    fun resolveChatId(rawChatId: String, fallbackChannel: String): String {
        val primary = rawChatId.trim().ifBlank { fallbackChannel.trim() }
        if (primary.isEmpty()) return ""
        if (primary.startsWith("-100") && primary.drop(4).all { it.isDigit() } && primary.length > 4) {
            return primary
        }
        if (primary.startsWith("-") && primary.drop(1).all { it.isDigit() } && primary.length > 1) {
            return primary
        }
        var path = primary
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("t.me/")
            .removePrefix("telegram.me/")
            .trim('/')
        if (path.startsWith("s/")) {
            path = path.removePrefix("s/")
        }
        if (path.startsWith("c/")) {
            val channelNum = path.removePrefix("c/").substringBefore('/').trim()
            if (channelNum.isNotEmpty() && channelNum.all { it.isDigit() }) {
                return "-100$channelNum"
            }
        }
        val cleaned = path.substringBefore('/').trim()
        return when {
            cleaned.isEmpty() -> ""
            cleaned.startsWith("@") -> cleaned
            cleaned.all { it.isDigit() } -> cleaned
            else -> "@$cleaned"
        }
    }

    private fun normalizeBotToken(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("bot", ignoreCase = true) && trimmed.drop(3).firstOrNull()?.isDigit() == true ->
                trimmed.drop(3).trim()
            trimmed.startsWith("Bot ") -> trimmed.removePrefix("Bot ").trim()
            else -> trimmed
        }
    }

    private fun imageMimeForFile(file: File): String {
        return when (file.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private fun videoMimeForFile(file: File): String {
        return when (file.extension.lowercase()) {
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            else -> "video/mp4"
        }
    }

    private fun audioMimeForFile(file: File): String {
        return when (file.extension.lowercase()) {
            "m4a", "aac" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            else -> "audio/mpeg"
        }
    }

    private fun genericMimeForFile(file: File): String {
        val ext = file.extension.lowercase()
        val fromMap = if (ext.isNotBlank()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        return fromMap ?: "application/octet-stream"
    }

    internal fun resolveEffectiveMediaType(upload: TelegramMediaUpload): TelegramMediaType {
        if (upload.mediaType != TelegramMediaType.PHOTO) {
            return upload.mediaType
        }
        // Double-check file actually decodes as an image so Telegram never returns IMAGE_PROCESS_FAILED
        val extType = TelegramMediaUpload.classifyByFileExtension(upload.file)
        if (extType != TelegramMediaType.PHOTO) {
            return extType
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(upload.file.absolutePath, bounds) }
        return if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            TelegramMediaType.PHOTO
        } else {
            TelegramMediaType.DOCUMENT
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
            val token = normalizeBotToken(botToken)
            require(token.contains(":")) {
                "Укажите корректный Token Telegram-бота в Настройках"
            }
            require(chatId.isNotBlank()) {
                "Укажите @канал или Chat ID в Настройках или Профиле"
            }

            val existingMedia = mediaItems
                .filter { it.file.exists() && it.file.length() > 0L }
                .take(10)
                .map { it.copy(mediaType = resolveEffectiveMediaType(it)) }

            existingMedia.forEach { item ->
                require(item.file.length() <= MAX_BOT_UPLOAD_BYTES) {
                    "Файл ${item.file.name} больше 50 МБ — лимит Telegram Bot API"
                }
            }
            val safeCaption = if (text.length > 1020) text.take(1017) + "..." else text

            when {
                existingMedia.isEmpty() -> {
                    require(text.isNotBlank()) { "Введите описание или прикрепите файл" }
                    sendMessage(token, chatId, text)
                }
                existingMedia.size == 1 -> {
                    sendSingleUpload(token, chatId, existingMedia.first(), safeCaption)
                    if (text.length > 1020) {
                        sendMessage(token, chatId, text.drop(1017).trim())
                    }
                }
                else -> {
                    // Telegram Bot API only allows PHOTO+VIDEO together, or homogeneous AUDIO, or homogeneous DOCUMENT
                    val visualItems = existingMedia.filter {
                        it.mediaType == TelegramMediaType.PHOTO || it.mediaType == TelegramMediaType.VIDEO
                    }
                    val audioItems = existingMedia.filter { it.mediaType == TelegramMediaType.AUDIO }
                    val docItems = existingMedia.filter { it.mediaType == TelegramMediaType.DOCUMENT }
                    val batches = listOf(visualItems, audioItems, docItems).filter { it.isNotEmpty() }

                    var captionAssigned = false
                    batches.forEach { batch ->
                        val batchCaption = if (!captionAssigned) safeCaption else ""
                        captionAssigned = true
                        if (batch.size == 1) {
                            sendSingleUpload(token, chatId, batch.first(), batchCaption)
                        } else {
                            sendHomogeneousMediaGroup(token, chatId, batch, batchCaption)
                        }
                    }
                    if (text.length > 1020) {
                        sendMessage(token, chatId, text.drop(1017).trim())
                    }
                }
            }
            "Опубликовано в Telegram и сохранено локально"
        }
    }

    private fun sendSingleUpload(
        token: String,
        chatId: String,
        item: TelegramMediaUpload,
        caption: String
    ) {
        when (item.mediaType) {
            TelegramMediaType.PHOTO -> sendSinglePhoto(token, chatId, item.file, caption)
            TelegramMediaType.VIDEO -> sendSingleVideo(token, chatId, item.file, caption)
            TelegramMediaType.AUDIO -> sendAudioSync(
                token = token,
                chatId = chatId,
                audioFile = item.file,
                title = item.file.nameWithoutExtension,
                performer = "",
                caption = caption
            )
            TelegramMediaType.DOCUMENT -> sendSingleDocument(token, chatId, item.file, caption)
        }
    }

    suspend fun sendAudioFile(
        botToken: String,
        chatId: String,
        audioFile: File,
        title: String,
        performer: String,
        caption: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = normalizeBotToken(botToken)
            require(token.contains(":")) {
                "Укажите корректный Token Telegram-бота в Настройках"
            }
            require(chatId.isNotBlank()) {
                "Укажите @канал или Chat ID в Настройках или Профиле"
            }
            require(audioFile.exists() && audioFile.length() > 0L) {
                "Аудиофайл недоступен для отправки"
            }
            require(audioFile.length() <= MAX_BOT_UPLOAD_BYTES) {
                "Аудиофайл превышает 48 МБ (лимит Telegram Bot API)"
            }
            val safeTitle = sendAudioSync(token, chatId, audioFile, title, performer, caption)
            "Трек «$safeTitle» загружен в Telegram-канал"
        }
    }

    private fun sendAudioSync(
        token: String,
        chatId: String,
        audioFile: File,
        title: String,
        performer: String,
        caption: String
    ): String {
        val mediaType = audioMimeForFile(audioFile).toMediaType()
        val safeTitle = title.ifBlank { audioFile.nameWithoutExtension }.take(128)
        val cleanPerformer = performer.trim().takeUnless {
            it.isEmpty() || it == "<unknown>" || it.equals("unknown", ignoreCase = true)
        }?.take(128)
        val safeCap = caption.trim().take(1020)

        val ext = audioFile.extension.lowercase()
        val preferDocumentFirst = ext !in setOf("mp3", "m4a", "ogg", "opus")
        var sentViaAudio = false
        var audioErr: Throwable? = null

        if (!preferDocumentFirst) {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart("title", safeTitle)
                .apply {
                    if (cleanPerformer != null) addFormDataPart("performer", cleanPerformer)
                    if (safeCap.isNotBlank()) addFormDataPart("caption", safeCap)
                }
                .addFormDataPart("audio", audioFile.name, audioFile.asRequestBody(mediaType))
                .build()
            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendAudio")
                .post(multipart)
                .build()
            val res = runCatching { executeTelegramRequest(request) }
            if (res.isSuccess) {
                sentViaAudio = true
            } else {
                audioErr = res.exceptionOrNull()
            }
        }

        if (!sentViaAudio) {
            val docMultipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .apply {
                    if (safeCap.isNotBlank()) addFormDataPart("caption", safeCap)
                }
                .addFormDataPart("document", audioFile.name, audioFile.asRequestBody(mediaType))
                .build()
            val docRequest = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendDocument")
                .post(docMultipart)
                .build()
            val docRes = runCatching { executeTelegramRequest(docRequest) }
            if (docRes.isFailure) {
                throw (audioErr ?: docRes.exceptionOrNull() ?: IllegalStateException("Ошибка загрузки аудио в Telegram"))
            }
        }
        return safeTitle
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
        val mediaType = imageMimeForFile(file).toMediaType()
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
        val mediaType = videoMimeForFile(file).toMediaType()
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

    private fun sendSingleDocument(token: String, chatId: String, file: File, caption: String) {
        val mediaType = genericMimeForFile(file).toMediaType()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)
            .apply {
                if (caption.isNotBlank()) addFormDataPart("caption", caption)
            }
            .addFormDataPart("document", file.name, file.asRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendDocument")
            .post(multipart)
            .build()
        executeTelegramRequest(request)
    }

    private fun sendHomogeneousMediaGroup(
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
            val typeStr = when (item.mediaType) {
                TelegramMediaType.PHOTO -> "photo"
                TelegramMediaType.VIDEO -> "video"
                TelegramMediaType.AUDIO -> "audio"
                TelegramMediaType.DOCUMENT -> "document"
            }
            val entry = JSONObject()
                .put("type", typeStr)
                .put("media", "attach://$attachKey")
            if (idx == 0 && caption.isNotBlank()) {
                entry.put("caption", caption)
            }
            if (item.mediaType == TelegramMediaType.VIDEO) {
                entry.put("supports_streaming", true)
            }
            if (item.mediaType == TelegramMediaType.AUDIO) {
                entry.put("title", item.file.nameWithoutExtension.take(128))
            }
            mediaArray.put(entry)

            val mime = when (item.mediaType) {
                TelegramMediaType.PHOTO -> imageMimeForFile(item.file)
                TelegramMediaType.VIDEO -> videoMimeForFile(item.file)
                TelegramMediaType.AUDIO -> audioMimeForFile(item.file)
                TelegramMediaType.DOCUMENT -> genericMimeForFile(item.file)
            }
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
