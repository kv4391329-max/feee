package com.example.core.auth

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class BetaAccessRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .cache(null)
        .build()

    fun getSavedSession(): BetaSession? {
        val email = prefs.getString(KEY_EMAIL, null)?.trim()?.lowercase().orEmpty()
        val hash = prefs.getString(KEY_PASSWORD_SHA256, null)?.trim()?.lowercase().orEmpty()
        if (email.isEmpty() || hash.isEmpty()) return null
        return BetaSession(email = email, passwordSha256 = hash)
    }

    fun saveSession(session: BetaSession) {
        prefs.edit()
            .putString(KEY_EMAIL, session.email.trim().lowercase())
            .putString(KEY_PASSWORD_SHA256, session.passwordSha256.trim().lowercase())
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_EMAIL)
            .remove(KEY_PASSWORD_SHA256)
            .apply()
    }

    suspend fun signInWithEmailAndPassword(email: String, password: String): Result<BetaAccessStatus> {
        val cleanEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        if (cleanEmail.isEmpty() || cleanPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("Введите email и пароль."))
        }
        val passwordHash = sha256Hex(cleanPassword)
        return verifyFromGitHub(cleanEmail, passwordHash).map { status ->
            if (status is BetaAccessStatus.Granted) {
                saveSession(BetaSession(email = cleanEmail, passwordSha256 = passwordHash))
            }
            status
        }
    }

    suspend fun verifyFromGitHub(email: String, passwordSha256: String): Result<BetaAccessStatus> {
        return withContext(Dispatchers.IO) {
            try {
                val jsonText = fetchBetaAccessJsonFromGitHub()
                val testers = parseGitHubBetaAccessJson(jsonText)
                val status = evaluateGitHubBetaAccess(
                    email = email,
                    passwordSha256 = passwordSha256,
                    testers = testers,
                    nowMillis = System.currentTimeMillis()
                )
                Result.success(status)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun fetchBetaAccessJsonFromGitHub(): String {
        val bust = System.currentTimeMillis()
        val urls = listOf(
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/contents/$ACCESS_FILE_PATH?ref=main" to true,
            "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/main/$ACCESS_FILE_PATH?t=$bust" to false,
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/contents/$ACCESS_FILE_PATH?ref=master" to true,
            "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/master/$ACCESS_FILE_PATH?t=$bust" to false
        )

        var lastError: Exception? = null
        for ((url, isApi) in urls) {
            try {
                val builder = Request.Builder()
                    .url(url)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .header("Cache-Control", "no-cache, no-store, max-age=0")
                    .header("Pragma", "no-cache")
                if (isApi) {
                    builder.header("Accept", "application/vnd.github.raw+json")
                    builder.header("X-GitHub-Api-Version", "2022-11-28")
                }
                httpClient.newCall(builder.build()).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank()) return body
                    } else {
                        lastError = IOException("GitHub HTTP ${response.code}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Не удалось загрузить конфигурацию доступа с GitHub.")
    }

    companion object {
        private const val PREFS_NAME = "mc_github_beta_session"
        private const val KEY_EMAIL = "session_email"
        private const val KEY_PASSWORD_SHA256 = "session_password_sha256"

        const val GITHUB_OWNER = "kv4391329-max"
        const val GITHUB_REPO = "feee"
        const val ACCESS_FILE_PATH = "beta-access.json"
    }
}
