package com.cravita.lio.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.cravita.lio.data.mapper.TelemetryMapper
import com.cravita.lio.domain.model.ConnectionState
import com.cravita.lio.domain.model.HistoryPoint
import com.cravita.lio.domain.model.ServerCredentials
import com.cravita.lio.domain.model.ServerSnapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import org.json.JSONArray
import org.json.JSONObject

class SseConnectionManager(
    context: Context,
    private val api: LioApiClient,
    private val scope: CoroutineScope,
    private val onInit: (ServerSnapshot, List<HistoryPoint>) -> Unit,
    private val onSample: (ServerSnapshot) -> Unit
) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private var activeCreds: ServerCredentials? = null
    private var eventSource: EventSource? = null
    private var reconnectJob: Job? = null
    private var attempt = 0
    private var isForeground = false
    private var networkRegistered = false

    private val backoffSec = intArrayOf(1, 2, 4, 8, 16, 30)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (isForeground && _state.value is ConnectionState.Backoff) {
                attempt = 0
                scope.launch { connectNow() }
            }
        }
    }

    fun start(creds: ServerCredentials) {
        activeCreds = creds
        isForeground = true
        registerNetworkCallback()
        attempt = 0
        connectNow()
    }

    fun stop() {
        isForeground = false
        reconnectJob?.cancel()
        reconnectJob = null
        eventSource?.cancel()
        eventSource = null
        unregisterNetworkCallback()
        _state.value = ConnectionState.Disconnected
    }

    fun reconnectNow() {
        attempt = 0
        connectNow()
    }

    private fun connectNow() {
        val creds = activeCreds ?: return
        if (!isForeground) return
        reconnectJob?.cancel()
        eventSource?.cancel()
        _state.value = ConnectionState.Connecting

        eventSource = api.openStream(creds, 2000, object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                attempt = 0
                _state.value = ConnectionState.Streaming
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                try {
                    val json = JSONObject(data)
                    if (type == "init") {
                        val snap = json.optJSONObject("sample")?.let(TelemetryMapper::mapSnapshot)
                        val hist = TelemetryMapper.mapHistoryList(json.optJSONArray("history") ?: JSONArray())
                        if (snap != null) onInit(snap, hist)
                    } else {
                        onSample(TelemetryMapper.mapSnapshot(json))
                    }
                } catch (_: Exception) {
                }
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (response?.code == 401 || response?.code == 403) {
                    _state.value = ConnectionState.AuthError("Invalid credentials (HTTP ${response.code})")
                    return
                }
                scheduleBackoff()
            }

            override fun onClosed(eventSource: EventSource) {
                if (isForeground) scheduleBackoff()
            }
        })
    }

    private fun scheduleBackoff() {
        if (!isForeground) return
        if (reconnectJob?.isActive == true) return
        val delaySec = backoffSec[attempt.coerceAtMost(backoffSec.lastIndex)]
        attempt++
        _state.value = ConnectionState.Backoff(attempt, delaySec)
        reconnectJob = scope.launch {
            delay(delaySec * 1000L)
            if (isForeground) connectNow()
        }
    }

    private fun registerNetworkCallback() {
        if (networkRegistered) return
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
            networkRegistered = true
        }
    }

    private fun unregisterNetworkCallback() {
        if (!networkRegistered) return
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        networkRegistered = false
    }
}
