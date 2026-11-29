package com.example.core.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BetaAccessViewModel(
    private val repository: BetaAccessRepository
) : ViewModel() {

    private var activeSession: BetaSession? = repository.getSavedSession()

    private val _status = MutableStateFlow<BetaAccessStatus>(
        activeSession?.let { BetaAccessStatus.Checking(email = it.email) }
            ?: BetaAccessStatus.Unauthenticated
    )
    val status: StateFlow<BetaAccessStatus> = _status.asStateFlow()

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    private var verificationJob: Job? = null
    private var expiryJob: Job? = null
    private var consecutiveNetworkErrors = 0

    init {
        if (activeSession != null) {
            startWatchers()
        }
    }

    fun signIn(email: String, password: String) {
        if (_isSigningIn.value) return
        val cleanEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        if (cleanEmail.isEmpty() || cleanPassword.isEmpty()) {
            _signInError.value = "Введите email и пароль."
            return
        }

        viewModelScope.launch {
            _isSigningIn.value = true
            _signInError.value = null
            val result = repository.signInWithEmailAndPassword(cleanEmail, cleanPassword)
            _isSigningIn.value = false

            result.onSuccess { evaluated ->
                when (evaluated) {
                    is BetaAccessStatus.Granted -> {
                        activeSession = repository.getSavedSession()
                        consecutiveNetworkErrors = 0
                        _status.value = evaluated
                        startWatchers()
                    }
                    is BetaAccessStatus.NoAccess -> {
                        _signInError.value = "Доступ для $cleanEmail не найден в GitHub (или пароль удалён)."
                    }
                    is BetaAccessStatus.Blocked -> {
                        _signInError.value = evaluated.reason?.takeIf { it.isNotBlank() }
                            ?: "Доступ отключён администратором (active = false)."
                    }
                    is BetaAccessStatus.Expired -> {
                        _signInError.value = "Срок действия доступа истёк."
                    }
                    is BetaAccessStatus.Error -> {
                        _signInError.value = evaluated.message
                    }
                    BetaAccessStatus.Unauthenticated,
                    is BetaAccessStatus.Checking -> {
                        _signInError.value = "Не удалось подтвердить учётные данные."
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "GitHub beta sign-in failed", err)
                _signInError.value = err.localizedMessage
                    ?: "Не удалось подключиться к GitHub для проверки доступа."
            }
        }
    }

    fun clearSignInError() {
        _signInError.value = null
    }

    fun recheckNow(showLoading: Boolean = true) {
        val session = activeSession ?: return
        viewModelScope.launch {
            recheckFromGitHub(session = session, showLoading = showLoading)
        }
    }

    fun signOut() {
        verificationJob?.cancel()
        expiryJob?.cancel()
        verificationJob = null
        expiryJob = null
        consecutiveNetworkErrors = 0
        activeSession = null
        repository.clearSession()
        _signInError.value = null
        _status.value = BetaAccessStatus.Unauthenticated
    }

    private fun startWatchers() {
        verificationJob?.cancel()
        expiryJob?.cancel()

        verificationJob = viewModelScope.launch {
            val initialSession = activeSession ?: return@launch
            recheckFromGitHub(session = initialSession, showLoading = false)
            while (isActive) {
                delay(SERVER_RECHECK_INTERVAL_MS)
                val session = activeSession ?: break
                recheckFromGitHub(session = session, showLoading = false)
            }
        }

        expiryJob = viewModelScope.launch {
            while (isActive) {
                delay(EXPIRY_TICK_MS)
                val current = _status.value
                val exp = (current as? BetaAccessStatus.Granted)?.expiresAtMillis
                if (exp != null && System.currentTimeMillis() >= exp) {
                    _status.value = BetaAccessStatus.Expired(
                        email = current.email,
                        expiredAtMillis = exp
                    )
                }
            }
        }
    }

    private suspend fun recheckFromGitHub(session: BetaSession, showLoading: Boolean) {
        if (showLoading && _status.value !is BetaAccessStatus.Granted) {
            _status.value = BetaAccessStatus.Checking(email = session.email)
        }
        val result = repository.verifyFromGitHub(session.email, session.passwordSha256)
        result.onSuccess { evaluated ->
            consecutiveNetworkErrors = 0
            // Apply immediately: if deleted, password removed/changed, active=false, or expired -> user is kicked out
            _status.value = evaluated
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "GitHub beta recheck failed", err)
            consecutiveNetworkErrors += 1
            if (_status.value !is BetaAccessStatus.Granted ||
                consecutiveNetworkErrors >= MAX_OFFLINE_RETRIES
            ) {
                _status.value = BetaAccessStatus.Error(
                    email = session.email,
                    message = err.localizedMessage
                        ?: "Нет связи с GitHub для подтверждения доступа. Проверьте интернет."
                )
            }
        }
    }

    private companion object {
        const val TAG = "BetaAccessVM"
        const val SERVER_RECHECK_INTERVAL_MS = 15_000L
        const val EXPIRY_TICK_MS = 10_000L
        const val MAX_OFFLINE_RETRIES = 3
    }
}
