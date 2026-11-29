package com.example.core.auth

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Immutable
data class BetaTesterRecord(
    val email: String,
    val passwordHash: String?,
    val active: Boolean,
    val expiresAtMillis: Long? = null,
    val reason: String? = null
)

@Immutable
data class BetaSession(
    val email: String,
    val passwordSha256: String
)

sealed interface BetaAccessStatus {
    data object Unauthenticated : BetaAccessStatus
    data class Checking(val email: String) : BetaAccessStatus
    data class Granted(
        val email: String,
        val expiresAtMillis: Long?,
        val lastVerifiedAtMillis: Long
    ) : BetaAccessStatus
    data class NoAccess(val email: String) : BetaAccessStatus
    data class Blocked(val email: String, val reason: String?) : BetaAccessStatus
    data class Expired(val email: String, val expiredAtMillis: Long?) : BetaAccessStatus
    data class Error(val email: String, val message: String) : BetaAccessStatus
}

fun sha256Hex(raw: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

private fun constantTimeEquals(a: String, b: String): Boolean {
    return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}

fun parseGitHubBetaAccessJson(jsonText: String): List<BetaTesterRecord> {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return emptyList()

    val array: JSONArray = when {
        trimmed.startsWith("[") -> JSONArray(trimmed)
        trimmed.startsWith("{") -> {
            val root = JSONObject(trimmed)
            root.optJSONArray("testers") ?: root.optJSONArray("users") ?: JSONArray()
        }
        else -> throw IllegalArgumentException("Некорректный формат файла доступа в GitHub.")
    }

    val result = ArrayList<BetaTesterRecord>(array.length())
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val email = obj.optString("email", "").trim().lowercase()
        if (email.isEmpty()) continue

        val sha256 = obj.optString("passwordSha256", "").trim().lowercase()
        val rawPassword = if (obj.isNull("password")) "" else obj.optString("password", "")
        val passwordHash = when {
            sha256.isNotEmpty() -> sha256
            rawPassword.isNotBlank() -> sha256Hex(rawPassword)
            else -> null
        }

        val active = obj.optBoolean("active", false)
        val expiresAtMillis = parseExpiresAtMillis(obj.opt("expiresAt"))
        val reason = listOf("reason", "note")
            .firstNotNullOfOrNull { key ->
                if (obj.isNull(key)) null else obj.optString(key, "").trim().takeIf { it.isNotEmpty() }
            }

        result += BetaTesterRecord(
            email = email,
            passwordHash = passwordHash,
            active = active,
            expiresAtMillis = expiresAtMillis,
            reason = reason
        )
    }
    return result
}

private fun parseExpiresAtMillis(raw: Any?): Long? {
    return when (raw) {
        null, JSONObject.NULL -> null
        is Number -> {
            val v = raw.toLong()
            if (v in 1L until 10_000_000_000L) v * 1000L else v
        }
        is String -> {
            val s = raw.trim()
            if (s.isEmpty()) null
            else s.toLongOrNull()?.let { v ->
                if (v in 1L until 10_000_000_000L) v * 1000L else v
            } ?: runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
                ?: runCatching {
                    LocalDate.parse(s).plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }.getOrDefault(0L)
        }
        else -> 0L
    }
}

fun evaluateGitHubBetaAccess(
    email: String,
    passwordSha256: String,
    testers: List<BetaTesterRecord>,
    nowMillis: Long = System.currentTimeMillis()
): BetaAccessStatus {
    val normalizedEmail = email.trim().lowercase()
    val normalizedHash = passwordSha256.trim().lowercase()
    if (normalizedEmail.isEmpty() || normalizedHash.isEmpty()) {
        return BetaAccessStatus.Unauthenticated
    }

    val matching = testers.filter { it.email == normalizedEmail }
    if (matching.isEmpty()) {
        return BetaAccessStatus.NoAccess(email = normalizedEmail)
    }

    // Prefer an entry whose password matches if multiple rows share an email
    val entry = matching.firstOrNull {
        val hash = it.passwordHash
        !hash.isNullOrBlank() && constantTimeEquals(normalizedHash, hash)
    } ?: matching.first()

    val expectedHash = entry.passwordHash
    if (expectedHash.isNullOrBlank()) {
        return BetaAccessStatus.NoAccess(email = normalizedEmail)
    }

    if (!constantTimeEquals(normalizedHash, expectedHash)) {
        return BetaAccessStatus.Blocked(
            email = normalizedEmail,
            reason = "Пароль не совпадает или был изменён администратором."
        )
    }

    if (!entry.active) {
        return BetaAccessStatus.Blocked(
            email = normalizedEmail,
            reason = entry.reason
        )
    }

    val expiresAt = entry.expiresAtMillis
    if (expiresAt != null && nowMillis >= expiresAt) {
        return BetaAccessStatus.Expired(
            email = normalizedEmail,
            expiredAtMillis = expiresAt
        )
    }

    return BetaAccessStatus.Granted(
        email = normalizedEmail,
        expiresAtMillis = expiresAt,
        lastVerifiedAtMillis = nowMillis
    )
}
