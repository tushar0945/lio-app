package com.cravita.lio.data.remote

import com.cravita.lio.domain.model.ServerCredentials
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Err(val code: Int, val message: String) : ApiResult<Nothing>
}

class LioApiClient {
    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    private val restClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun openStream(
        creds: ServerCredentials,
        intervalMs: Int,
        listener: EventSourceListener
    ): EventSource {
        val req = Request.Builder()
            .url("${creds.url}/api/stream?interval=$intervalMs")
            .header("Authorization", Credentials.basic(creds.username, creds.password))
            .build()
        return EventSources.createFactory(sseClient).newEventSource(req, listener)
    }

    fun getJson(creds: ServerCredentials, path: String): ApiResult<JSONObject> {
        return try {
            val req = Request.Builder()
                .url("${creds.url}$path")
                .header("Authorization", Credentials.basic(creds.username, creds.password))
                .build()
            restClient.newCall(req).execute().use { res ->
                when {
                    res.code == 401 || res.code == 403 -> ApiResult.Err(res.code, "Invalid username or password")
                    !res.isSuccessful -> ApiResult.Err(res.code, "Server returned HTTP ${res.code}")
                    else -> ApiResult.Ok(JSONObject(res.body?.string() ?: "{}"))
                }
            }
        } catch (e: Exception) {
            ApiResult.Err(-1, e.message ?: "Network error")
        }
    }

    fun postJson(creds: ServerCredentials, path: String, payload: JSONObject): ApiResult<JSONObject> {
        return try {
            val body = payload.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("${creds.url}$path")
                .header("Authorization", Credentials.basic(creds.username, creds.password))
                .post(body)
                .build()
            restClient.newCall(req).execute().use { res ->
                when {
                    res.code == 401 || res.code == 403 -> ApiResult.Err(res.code, "Authentication failed")
                    !res.isSuccessful -> ApiResult.Err(res.code, "Server returned HTTP ${res.code}")
                    else -> ApiResult.Ok(JSONObject(res.body?.string() ?: "{}"))
                }
            }
        } catch (e: Exception) {
            ApiResult.Err(-1, e.message ?: "Network error")
        }
    }
}
