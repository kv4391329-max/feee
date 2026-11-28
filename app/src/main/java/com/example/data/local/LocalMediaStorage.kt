package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

enum class MediaKind {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT
}

object LocalMediaStorage {

    private const val DIR_TIMELINE = "timeline_photos"
    private const val DIR_LEGACY_IDEAS = "idea_images"
    private const val DIR_BACKGROUNDS = "backgrounds"

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "webm", "mkv", "3gp", "m4v", "avi")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr", "wma")

    fun detectRefMediaKind(storedRef: String?): MediaKind {
        val clean = storedRef?.trim()?.substringBefore('?')?.substringBefore('#').orEmpty()
        if (clean.isEmpty()) return MediaKind.IMAGE
        val ext = clean.substringAfterLast('.', "").lowercase()
        val baseName = clean.substringAfterLast('/').lowercase()
        return when {
            ext in VIDEO_EXTENSIONS || baseName.startsWith("vid_") || baseName.startsWith("tl_vid_") -> MediaKind.VIDEO
            ext in AUDIO_EXTENSIONS || baseName.startsWith("aud_") || baseName.startsWith("tl_aud_") -> MediaKind.AUDIO
            ext in IMAGE_EXTENSIONS -> MediaKind.IMAGE
            baseName.startsWith("doc_") || baseName.startsWith("tl_doc_") -> MediaKind.DOCUMENT
            ext.isEmpty() -> MediaKind.IMAGE
            else -> MediaKind.DOCUMENT
        }
    }

    fun isVideoRef(storedRef: String?): Boolean = detectRefMediaKind(storedRef) == MediaKind.VIDEO

    fun isAudioRef(storedRef: String?): Boolean = detectRefMediaKind(storedRef) == MediaKind.AUDIO

    fun isDocumentRef(storedRef: String?): Boolean = detectRefMediaKind(storedRef) == MediaKind.DOCUMENT

    fun isImageRef(storedRef: String?): Boolean = detectRefMediaKind(storedRef) == MediaKind.IMAGE

    fun queryUriDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
    }

    fun detectUriMediaKind(context: Context, uri: Uri): MediaKind {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        when {
            mime.startsWith("video/") -> return MediaKind.VIDEO
            mime.startsWith("audio/") -> return MediaKind.AUDIO
            mime.startsWith("image/") -> return MediaKind.IMAGE
        }
        val displayName = queryUriDisplayName(context, uri)
        val ext = (displayName ?: uri.lastPathSegment ?: uri.toString())
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('.', "")
            .lowercase()
        return when {
            ext in VIDEO_EXTENSIONS -> MediaKind.VIDEO
            ext in AUDIO_EXTENSIONS -> MediaKind.AUDIO
            ext in IMAGE_EXTENSIONS -> MediaKind.IMAGE
            mime.isNotBlank() -> MediaKind.DOCUMENT
            ext.isNotBlank() -> MediaKind.DOCUMENT
            else -> MediaKind.IMAGE
        }
    }

    fun isVideoUri(context: Context, uri: Uri): Boolean =
        detectUriMediaKind(context, uri) == MediaKind.VIDEO

    fun isAudioUri(context: Context, uri: Uri): Boolean =
        detectUriMediaKind(context, uri) == MediaKind.AUDIO

    fun displayNameForRef(storedRef: String?): String {
        val raw = storedRef?.trim()?.substringBefore('?')?.substringBefore('#').orEmpty()
        return raw.substringAfterLast('/').ifBlank { "file" }
    }

    fun mimeTypeForRef(storedRef: String?): String {
        val ext = storedRef?.trim()?.substringBefore('?')?.substringBefore('#')
            ?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mapped = if (ext.isNotBlank()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        if (!mapped.isNullOrBlank()) return mapped
        return when (detectRefMediaKind(storedRef)) {
            MediaKind.IMAGE -> "image/*"
            MediaKind.VIDEO -> "video/*"
            MediaKind.AUDIO -> "audio/*"
            MediaKind.DOCUMENT -> "*/*"
        }
    }

    fun parsePhotoRefs(photoPathsJson: String?, legacyImageUri: String?): List<String> {
        val result = LinkedHashSet<String>()
        if (!photoPathsJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(photoPathsJson)
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) result += item
                }
            }
        }
        val legacy = legacyImageUri?.trim().orEmpty()
        if (legacy.isNotEmpty()) {
            result += legacy
        }
        return result.toList()
    }

    fun encodePhotoRefs(refs: List<String>): String {
        val arr = JSONArray()
        refs.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { arr.put(it) }
        return arr.toString()
    }

    fun saveTimelineMedia(context: Context, sourceUri: Uri): Pair<String, MediaKind>? {
        val kind = detectUriMediaKind(context, sourceUri)
        val savedPath = when (kind) {
            MediaKind.VIDEO -> saveTimelineVideo(context, sourceUri)
            MediaKind.AUDIO -> saveTimelineAudio(context, sourceUri)
            MediaKind.DOCUMENT -> saveTimelineDocument(context, sourceUri)
            MediaKind.IMAGE -> saveTimelinePhoto(context, sourceUri)
        } ?: return null
        val verifiedKind = detectRefMediaKind(savedPath)
        return savedPath to verifiedKind
    }

    fun saveTimelinePhoto(context: Context, sourceUri: Uri): String? {
        return saveScaledImage(
            context = context,
            sourceUri = sourceUri,
            subDir = DIR_TIMELINE,
            prefix = "tl",
            maxLongEdge = 1600,
            quality = 86
        )
    }

    fun saveTimelineVideo(context: Context, sourceUri: Uri): String? {
        return copyTimelineBinary(
            context = context,
            sourceUri = sourceUri,
            prefix = "vid",
            allowedExts = VIDEO_EXTENSIONS,
            defaultExt = "mp4"
        )
    }

    fun saveTimelineAudio(context: Context, sourceUri: Uri): String? {
        return copyTimelineBinary(
            context = context,
            sourceUri = sourceUri,
            prefix = "aud",
            allowedExts = AUDIO_EXTENSIONS,
            defaultExt = "mp3"
        )
    }

    fun saveTimelineDocument(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val cr = context.contentResolver
            val rawName = queryUriDisplayName(context, sourceUri)
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.replace(Regex("[^a-zA-Z0-9._\\-а-яА-ЯёЁ ]"), "_")
                ?.trim()
                .orEmpty()
            val extFromMime = runCatching { cr.getType(sourceUri) }.getOrNull()
                ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.lowercase()
                ?.takeIf { it.isNotBlank() && it.length <= 6 }
            val extFromName = rawName.substringAfterLast('.', "")
                .lowercase()
                .takeIf { rawName.contains('.') && it.isNotBlank() && it.length <= 6 }
            val ext = extFromName ?: extFromMime ?: "bin"
            val stem = rawName.substringBeforeLast('.', rawName)
                .replace(Regex("\\s+"), "_")
                .take(36)
                .ifBlank { "file" }

            val dir = File(context.filesDir, DIR_TIMELINE).apply { if (!exists()) mkdirs() }
            val fileName = "doc_${System.currentTimeMillis()}_${stem}.$ext"
            val dest = File(dir, fileName)

            val copied = cr.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: 0L

            if (copied > 0L && dest.exists() && dest.length() > 0L) {
                "$DIR_TIMELINE/$fileName"
            } else {
                runCatching { dest.delete() }
                null
            }
        }.getOrNull()
    }

    private fun copyTimelineBinary(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        allowedExts: Set<String>,
        defaultExt: String
    ): String? {
        return runCatching {
            val cr = context.contentResolver
            val mime = runCatching { cr.getType(sourceUri) }.getOrNull()
            val extFromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.lowercase()
                ?.takeIf { it in allowedExts }
            val displayName = queryUriDisplayName(context, sourceUri)
            val extFromDisplay = displayName
                ?.substringAfterLast('.', "")
                ?.lowercase()
                ?.takeIf { it in allowedExts }
            val extFromPath = sourceUri.lastPathSegment
                ?.substringAfterLast('.', "")
                ?.lowercase()
                ?.takeIf { it in allowedExts }
            val ext = extFromDisplay ?: extFromMime ?: extFromPath ?: defaultExt

            val dir = File(context.filesDir, DIR_TIMELINE).apply { if (!exists()) mkdirs() }
            val fileName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext"
            val dest = File(dir, fileName)

            val copied = cr.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: 0L

            if (copied > 0L && dest.exists() && dest.length() > 0L) {
                "$DIR_TIMELINE/$fileName"
            } else {
                runCatching { dest.delete() }
                null
            }
        }.getOrNull()
    }

    fun saveBackgroundPhoto(context: Context, sourceUri: Uri, tag: String): String? {
        val safeTag = tag.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "custom" }
        val newRel = saveScaledImage(
            context = context,
            sourceUri = sourceUri,
            subDir = DIR_BACKGROUNDS,
            prefix = "bg_$safeTag",
            maxLongEdge = 1920,
            quality = 88
        ) ?: return null

        // Remove older saved files with the same background tag so cache doesn't grow indefinitely
        val dir = File(context.filesDir, DIR_BACKGROUNDS)
        val newName = newRel.substringAfterLast('/')
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("bg_${safeTag}_") && file.name != newName) {
                runCatching { file.delete() }
            }
        }
        return newRel
    }

    private fun saveScaledImage(
        context: Context,
        sourceUri: Uri,
        subDir: String,
        prefix: String,
        maxLongEdge: Int,
        quality: Int
    ): String? {
        val dir = File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
        val fileName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        val outFile = File(dir, fileName)

        // Attempt 1 (API 28+): Single-pass ImageDecoder handles EXIF rotation, HEIC/WebP, and target sizing
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = maxOf(w, h)
                    if (maxSide > maxLongEdge && maxSide > 0) {
                        val ratio = maxLongEdge.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()

            if (decoded != null) {
                val savedOk = runCatching {
                    FileOutputStream(outFile).use { fos ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, quality, fos)
                    }
                }.getOrDefault(false)
                decoded.recycle()
                if (savedOk && outFile.exists() && outFile.length() > 0L) {
                    return "$subDir/$fileName"
                } else {
                    runCatching { outFile.delete() }
                }
            }
        }

        // Attempt 2: Single-stream copy to temporary cache file so we never reopen content:// URI multiple times
        val tempFile = File.createTempFile("mc_img_", ".tmp", context.cacheDir)
        try {
            val copiedBytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: 0L

            if (copiedBytes <= 0L || !tempFile.exists() || tempFile.length() <= 0L) {
                return null
            }

            val orientation = runCatching {
                ExifInterface(tempFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight

            if (rawW > 0 && rawH > 0) {
                var sampleSize = 1
                val longest = maxOf(rawW, rawH)
                while (longest / (sampleSize * 2) >= maxLongEdge) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val rawBitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                if (rawBitmap != null) {
                    val finalBitmap = applyExifAndResize(rawBitmap, orientation, maxLongEdge)
                    val savedOk = runCatching {
                        FileOutputStream(outFile).use { fos ->
                            finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
                        }
                    }.getOrDefault(false)
                    finalBitmap.recycle()
                    if (savedOk && outFile.exists() && outFile.length() > 0L) {
                        return "$subDir/$fileName"
                    } else {
                        runCatching { outFile.delete() }
                    }
                }
            }

            // Attempt 3: Raw byte fallback preserving valid image files (e.g. animated GIF / HEIC) without renaming audio/docs as images
            val mime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull().orEmpty()
            val extFromMime = mime.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.lowercase()
                ?.takeIf { it in IMAGE_EXTENSIONS }
            val extFromPath = (queryUriDisplayName(context, sourceUri) ?: sourceUri.lastPathSegment)
                ?.substringAfterLast('.', "")
                ?.lowercase()
                ?.takeIf { it in IMAGE_EXTENSIONS }
            val fallbackExt = extFromMime ?: extFromPath
            if (mime.startsWith("image/", ignoreCase = true) || fallbackExt != null) {
                val chosenExt = fallbackExt ?: "jpg"
                val fallbackName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$chosenExt"
                val fallbackOut = File(dir, fallbackName)
                tempFile.inputStream().use { input ->
                    FileOutputStream(fallbackOut).use { output ->
                        input.copyTo(output)
                    }
                }
                if (fallbackOut.exists() && fallbackOut.length() > 0L) {
                    return "$subDir/$fallbackName"
                }
                runCatching { fallbackOut.delete() }
            }
            return null
        } catch (_: Exception) {
            runCatching { outFile.delete() }
            return null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun applyExifAndResize(src: Bitmap, orientation: Int, maxLongEdge: Int): Bitmap {
        val matrix = Matrix()
        var transformed = false
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> {
                matrix.postRotate(90f)
                transformed = true
            }
            ExifInterface.ORIENTATION_ROTATE_180 -> {
                matrix.postRotate(180f)
                transformed = true
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> {
                matrix.postRotate(270f)
                transformed = true
            }
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.preScale(-1f, 1f)
                transformed = true
            }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.preScale(1f, -1f)
                transformed = true
            }
        }

        var current = if (transformed) {
            val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (rotated !== src) src.recycle()
            rotated
        } else {
            src
        }

        val maxSide = maxOf(current.width, current.height)
        if (maxSide > maxLongEdge) {
            val ratio = maxLongEdge.toFloat() / maxSide.toFloat()
            val targetW = (current.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (current.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(current, targetW, targetH, true)
            if (scaled !== current) current.recycle()
            current = scaled
        }
        return current
    }

    fun resolveStoredFile(context: Context, storedRef: String?): File? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("file://")) {
            val path = Uri.parse(raw).path ?: return null
            val candidate = File(path)
            return candidate.takeIf { it.exists() && isInsideAppFiles(context, it) }
                ?: resolveByKnownSubdir(context, candidate.parentFile?.name, candidate.name)
        }
        if (raw.startsWith("content://")) {
            return null
        }
        val rel = sanitizeBackupRelativePath(raw)
        if (rel != null) {
            val f = File(context.filesDir, rel)
            if (f.exists()) return f
        }
        val direct = File(raw)
        if (direct.isAbsolute && direct.exists() && isInsideAppFiles(context, direct)) {
            return direct
        }
        return null
    }

    private fun resolveByKnownSubdir(context: Context, parentName: String?, fileName: String): File? {
        if (fileName.isBlank()) return null
        val sub = when (parentName) {
            DIR_TIMELINE, DIR_LEGACY_IDEAS, DIR_BACKGROUNDS -> parentName
            else -> return null
        }
        val candidate = File(File(context.filesDir, sub), File(fileName).name)
        return candidate.takeIf { it.exists() }
    }

    private fun isInsideAppFiles(context: Context, file: File): Boolean {
        return runCatching {
            val root = context.filesDir.canonicalPath
            file.canonicalPath.startsWith(root)
        }.getOrDefault(false)
    }

    fun toCoilModel(context: Context, storedRef: String?): Any? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return resolveStoredFile(context, raw) ?: raw
    }

    fun toShareUri(context: Context, storedRef: String?): Uri? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val localFile = resolveStoredFile(context, raw)
        if (localFile != null && localFile.exists()) {
            return runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
            }.getOrNull()
        }
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun sanitizeBackupRelativePath(rawPath: String?): String? {
        val clean = rawPath?.trim()?.replace('\\', '/')?.trimStart('/') ?: return null
        if (clean.isEmpty() || clean.contains("..")) return null
        val fileName = clean.substringAfterLast('/')
        if (fileName.isBlank() || fileName.contains('/')) return null
        val subDir = when {
            clean.startsWith("$DIR_TIMELINE/") -> DIR_TIMELINE
            clean.startsWith("$DIR_LEGACY_IDEAS/") -> DIR_LEGACY_IDEAS
            clean.startsWith("$DIR_BACKGROUNDS/") -> DIR_BACKGROUNDS
            else -> return null
        }
        return "$subDir/$fileName"
    }

    fun toExportRelativePath(context: Context, storedRef: String?): String? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        sanitizeBackupRelativePath(raw)?.let { rel ->
            if (File(context.filesDir, rel).exists()) return rel
        }
        val file = resolveStoredFile(context, raw) ?: return null
        val filesRoot = context.filesDir.canonicalPath.trimEnd(File.separatorChar) + File.separatorChar
        val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return null
        if (!canonical.startsWith(filesRoot)) return null
        val rel = canonical.removePrefix(filesRoot).replace(File.separatorChar, '/')
        return sanitizeBackupRelativePath(rel)
    }

    fun normalizeRestoredRef(context: Context, rawRef: String?): String? {
        val raw = rawRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        sanitizeBackupRelativePath(raw)?.let { return it }
        if (raw.startsWith("file://")) {
            val f = Uri.parse(raw).path?.let { File(it) }
            val sub = f?.parentFile?.name
            val name = f?.name
            if (!name.isNullOrBlank() && (sub == DIR_TIMELINE || sub == DIR_LEGACY_IDEAS || sub == DIR_BACKGROUNDS)) {
                return "$sub/$name"
            }
        }
        return raw
    }

    fun cleanupOrphanedTimelinePhotos(context: Context, allIdeas: List<IdeaEntity>) {
        runCatching {
            val activeFiles = HashSet<String>()
            allIdeas.forEach { idea ->
                parsePhotoRefs(idea.photoPathsJson, idea.imageUri).forEach { ref ->
                    resolveStoredFile(context, ref)?.let { file ->
                        activeFiles += file.canonicalPath
                    }
                }
            }
            listOf(DIR_TIMELINE, DIR_LEGACY_IDEAS).forEach { dirName ->
                val dir = File(context.filesDir, dirName)
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.canonicalPath !in activeFiles) {
                        file.delete()
                    }
                }
            }
        }
    }
}
