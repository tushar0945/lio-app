package com.cravita.lio.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cravita.lio.data.remote.ApiResult
import com.cravita.lio.data.remote.LioApiClient
import com.cravita.lio.data.remote.SseConnectionManager
import com.cravita.lio.data.repository.ServerRepository
import com.cravita.lio.data.security.CredentialStore
import com.cravita.lio.domain.model.*
import com.cravita.lio.domain.validation.ServerUrlValidator
import com.cravita.lio.domain.validation.ValidationResult
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LioViewModel(app: Application) : AndroidViewModel(app) {

    private val api = LioApiClient()
    private val store = CredentialStore(app)
    private val repo = ServerRepository(api, store)

    private val _isConfigured = MutableStateFlow(repo.hasCredentials())
    val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

    private val _snapshotState = MutableStateFlow<UiState<ServerSnapshot>>(UiState.Loading)
    val snapshotState: StateFlow<UiState<ServerSnapshot>> = _snapshotState.asStateFlow()

    private val _selectedRange = MutableStateFlow("live")
    val selectedRange: StateFlow<String> = _selectedRange.asStateFlow()

    private val _historyPoints = MutableStateFlow<List<HistoryPoint>>(emptyList())
    val historyPoints: StateFlow<List<HistoryPoint>> = _historyPoints.asStateFlow()

    private val _historyState = MutableStateFlow<UiState<List<HistoryPoint>>>(UiState.Loading)
    val historyState: StateFlow<UiState<List<HistoryPoint>>> = _historyState.asStateFlow()

    private val _logsState = MutableStateFlow<UiState<List<String>>>(UiState.Loading)
    val logsState: StateFlow<UiState<List<String>>> = _logsState.asStateFlow()

    private val _alertsState = MutableStateFlow<UiState<List<AlertItem>>>(UiState.Loading)
    val alertsState: StateFlow<UiState<List<AlertItem>>> = _alertsState.asStateFlow()

    private val _fcmStatus = MutableStateFlow("Checking FCM...")
    val fcmStatus: StateFlow<String> = _fcmStatus.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var liveBuffer = emptyList<HistoryPoint>()

    private val sseManager = SseConnectionManager(
        context = app,
        api = api,
        scope = viewModelScope,
        onInit = { snap, hist ->
            _snapshotState.value = UiState.Success(snap)
            liveBuffer = hist
            if (_selectedRange.value == "live") {
                _historyPoints.value = liveBuffer
                _historyState.value = UiState.Success(liveBuffer)
            }
        },
        onSample = { snap ->
            _snapshotState.value = UiState.Success(snap)
            val pt = HistoryPoint(
                ts = snap.ts,
                cpu = snap.cpu.totalPercent,
                iowait = snap.cpu.iowaitPercent,
                mem = snap.mem.percent,
                swap = snap.mem.swapPercent,
                rxKb = snap.net.rxBytesPerSec / 1024f,
                txKb = snap.net.txBytesPerSec / 1024f,
                diskReadKb = snap.disk.readBytesPerSec / 1024f,
                diskWriteKb = snap.disk.writeBytesPerSec / 1024f,
                rps = snap.traffic?.rps ?: 0f,
                errRpm = ((snap.traffic?.s4xx ?: 0) + (snap.traffic?.s5xx ?: 0)).toFloat()
            )
            liveBuffer = (liveBuffer + pt).takeLast(60)
            if (_selectedRange.value == "live") {
                _historyPoints.value = liveBuffer
                _historyState.value = UiState.Success(liveBuffer)
            }
        }
    )

    val connectionState: StateFlow<ConnectionState> = sseManager.state

    fun getCredentials(): ServerCredentials = repo.getCredentials()

    fun onForeground() {
        if (repo.hasCredentials()) {
            sseManager.start(repo.getCredentials())
            syncFcmToken()
        }
    }

    fun onBackground() {
        sseManager.stop()
    }

    fun reconnect() {
        if (repo.hasCredentials()) {
            _snapshotState.value = UiState.Loading
            sseManager.reconnectNow()
        }
    }

    fun validateAndConnect(
        rawUrl: String,
        username: String,
        password: String,
        onResult: (String?) -> Unit
    ) {
        val urlRes = ServerUrlValidator.validate(rawUrl)
        if (urlRes is ValidationResult.Invalid) {
            onResult(urlRes.error)
            return
        }
        if (username.isBlank() || password.isBlank()) {
            onResult("Username and password are required")
            return
        }
        val creds = ServerCredentials((urlRes as ValidationResult.Valid).normalizedUrl, username.trim(), password)
        viewModelScope.launch {
            when (val res = repo.verifyConnection(creds)) {
                is ApiResult.Ok -> {
                    repo.saveCredentials(creds)
                    _isConfigured.value = true
                    _snapshotState.value = UiState.Loading
                    sseManager.start(creds)
                    syncFcmToken()
                    onResult(null)
                }
                is ApiResult.Err -> onResult(res.message)
            }
        }
    }

    fun logout() {
        sseManager.stop()
        repo.clearCredentials()
        _isConfigured.value = false
        _snapshotState.value = UiState.Loading
    }

    fun selectRange(range: String) {
        _selectedRange.value = range
        if (range == "live") {
            _historyPoints.value = liveBuffer
            _historyState.value = UiState.Success(liveBuffer)
            return
        }
        _historyState.value = UiState.Loading
        viewModelScope.launch {
            when (val res = repo.getHistory(range)) {
                is ApiResult.Ok -> {
                    _historyPoints.value = res.value
                    _historyState.value = if (res.value.isEmpty()) {
                        UiState.Empty("No history yet", "1-minute rollups are accumulating for $range.")
                    } else {
                        UiState.Success(res.value)
                    }
                }
                is ApiResult.Err -> _historyState.value = UiState.Error(res.message)
            }
        }
    }

    fun loadLogs(id: String, query: String = "") {
        _logsState.value = UiState.Loading
        viewModelScope.launch {
            when (val res = repo.getLogs(id, 150, query)) {
                is ApiResult.Ok -> {
                    _logsState.value = if (res.value.isEmpty()) {
                        UiState.Empty("No log lines", "No entries matched your filter.")
                    } else {
                        UiState.Success(res.value)
                    }
                }
                is ApiResult.Err -> _logsState.value = UiState.Error(res.message)
            }
        }
    }

    fun loadAlerts() {
        _alertsState.value = UiState.Loading
        viewModelScope.launch {
            when (val res = repo.getAlerts()) {
                is ApiResult.Ok -> {
                    _alertsState.value = if (res.value.isEmpty()) {
                        UiState.Empty("All clear", "No slow queries, 5xx errors, or restarts recorded.")
                    } else {
                        UiState.Success(res.value)
                    }
                }
                is ApiResult.Err -> _alertsState.value = UiState.Error(res.message)
            }
        }
    }

    fun restartService(name: String) {
        viewModelScope.launch {
            when (val res = repo.restartService(name)) {
                is ApiResult.Ok -> _actionMessage.value = "Restarted $name"
                is ApiResult.Err -> _actionMessage.value = "Restart failed: ${res.message}"
            }
        }
    }

    fun sendTestAlert() {
        viewModelScope.launch {
            when (val res = repo.sendTestAlert()) {
                is ApiResult.Ok -> {
                    _actionMessage.value = "Test alert dispatched"
                    loadAlerts()
                }
                is ApiResult.Err -> _actionMessage.value = res.message
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private fun syncFcmToken() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                _fcmStatus.value = "Token ready"
                viewModelScope.launch {
                    when (repo.registerFcmToken(token)) {
                        is ApiResult.Ok -> _fcmStatus.value = "FCM Registered"
                        is ApiResult.Err -> _fcmStatus.value = "Token ready (registration failed)"
                    }
                }
            }.addOnFailureListener {
                _fcmStatus.value = "FCM not configured (add google-services.json)"
            }
        }.onFailure {
            _fcmStatus.value = "FCM not configured (add google-services.json)"
        }
    }

    override fun onCleared() {
        sseManager.stop()
        super.onCleared()
    }
}
