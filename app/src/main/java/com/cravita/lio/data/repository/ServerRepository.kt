package com.cravita.lio.data.repository

import android.os.Build
import com.cravita.lio.data.mapper.TelemetryMapper
import com.cravita.lio.data.remote.ApiResult
import com.cravita.lio.data.remote.LioApiClient
import com.cravita.lio.data.security.CredentialStore
import com.cravita.lio.domain.model.AlertItem
import com.cravita.lio.domain.model.HistoryPoint
import com.cravita.lio.domain.model.ServerCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class ServerRepository(
    private val api: LioApiClient,
    private val store: CredentialStore
) {
    fun hasCredentials(): Boolean = store.isConfigured()
    fun getCredentials(): ServerCredentials = store.load()
    fun saveCredentials(creds: ServerCredentials) = store.save(creds)
    fun clearCredentials() = store.clear()

    suspend fun verifyConnection(creds: ServerCredentials): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = api.getJson(creds, "/health")) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> res
        }
    }

    suspend fun getHistory(range: String): ApiResult<List<HistoryPoint>> = withContext(Dispatchers.IO) {
        when (val res = api.getJson(store.load(), "/api/history?range=${URLEncoder.encode(range, "UTF-8")}")) {
            is ApiResult.Ok -> ApiResult.Ok(TelemetryMapper.mapHistoryList(res.value.optJSONArray("points") ?: JSONArray()))
            is ApiResult.Err -> res
        }
    }

    suspend fun getLogs(id: String, lines: Int = 150, query: String = ""): ApiResult<List<String>> = withContext(Dispatchers.IO) {
        val encId = URLEncoder.encode(id, "UTF-8")
        val encQ = URLEncoder.encode(query.trim(), "UTF-8")
        when (val res = api.getJson(store.load(), "/api/logs?id=$encId&lines=$lines&q=$encQ")) {
            is ApiResult.Ok -> {
                val arr = res.value.optJSONArray("lines") ?: JSONArray()
                ApiResult.Ok(List(arr.length()) { arr.optString(it) })
            }
            is ApiResult.Err -> res
        }
    }

    suspend fun getAlerts(): ApiResult<List<AlertItem>> = withContext(Dispatchers.IO) {
        when (val res = api.getJson(store.load(), "/api/alerts")) {
            is ApiResult.Ok -> ApiResult.Ok(TelemetryMapper.mapAlerts(res.value.optJSONArray("alerts") ?: JSONArray()))
            is ApiResult.Err -> res
        }
    }

    suspend fun restartService(name: String): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = api.postJson(store.load(), "/api/pm2/restart", JSONObject().put("name", name))) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> res
        }
    }

    suspend fun sendTestAlert(): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = api.postJson(store.load(), "/api/alerts/test", JSONObject())) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> res
        }
    }

    suspend fun registerFcmToken(token: String): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!store.isConfigured()) return@withContext ApiResult.Err(-1, "Not configured")
        val payload = JSONObject()
            .put("token", token)
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
        when (val res = api.postJson(store.load(), "/api/fcm/register", payload)) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> res
        }
    }
}
