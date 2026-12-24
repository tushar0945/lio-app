package com.cravita.lio.domain.model

import androidx.compose.runtime.Immutable

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Empty(val title: String, val subtitle: String) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Connecting : ConnectionState
    data object Streaming : ConnectionState
    data class Backoff(val attempt: Int, val nextRetrySec: Int) : ConnectionState
    data class AuthError(val message: String) : ConnectionState
}

@Immutable
data class ServerCredentials(
    val url: String,
    val username: String,
    val password: String
)

@Immutable
data class HostInfo(
    val hostname: String,
    val uptimeSec: Long,
    val cpuModel: String,
    val coresCount: Int
)

@Immutable
data class CoreUsage(
    val id: String,
    val percent: Float
)

@Immutable
data class CpuMetrics(
    val totalPercent: Float,
    val iowaitPercent: Float,
    val cores: List<CoreUsage>,
    val load1: Float,
    val load5: Float,
    val load15: Float
)

@Immutable
data class MemoryMetrics(
    val usedBytes: Long,
    val totalBytes: Long,
    val percent: Float,
    val swapPercent: Float
)

@Immutable
data class DiskMetrics(
    val freeBytes: Long,
    val totalBytes: Long,
    val percent: Float,
    val readBytesPerSec: Long,
    val writeBytesPerSec: Long
)

@Immutable
data class NetworkMetrics(
    val rxBytesPerSec: Long,
    val txBytesPerSec: Long
)

@Immutable
data class Pm2Process(
    val id: Int,
    val name: String,
    val pid: Int,
    val status: String,
    val cpuPercent: Double,
    val memoryBytes: Long,
    val restarts: Int,
    val uptimeMs: Long
) {
    val isOnline: Boolean get() = status == "online"
}

@Immutable
data class RankedCount(
    val key: String,
    val count: Int
)

@Immutable
data class TrafficSummary(
    val rpm: Int,
    val rps: Float,
    val bytesPerMin: Long,
    val s2xx: Int,
    val s3xx: Int,
    val s4xx: Int,
    val s5xx: Int,
    val tcpInuse: Int,
    val tcpTw: Int,
    val tcpOrphan: Int,
    val topDomains: List<RankedCount>,
    val topEndpoints: List<RankedCount>,
    val topIps: List<RankedCount>
)

@Immutable
data class PostgresHealth(
    val up: Boolean,
    val totalConns: Int,
    val activeConns: Int,
    val idleTxConns: Int,
    val maxConns: Int
)

@Immutable
data class RedisHealth(
    val up: Boolean,
    val usedMemMb: Double,
    val clients: Int,
    val opsPerSec: Int
)

@Immutable
data class SslCertInfo(
    val domain: String,
    val daysLeft: Int
)

@Immutable
data class InfraHealth(
    val postgres: PostgresHealth?,
    val redis: RedisHealth?,
    val sslCerts: List<SslCertInfo>
)

@Immutable
data class HistoryPoint(
    val ts: Long,
    val cpu: Float,
    val iowait: Float,
    val mem: Float,
    val swap: Float,
    val rxKb: Float,
    val txKb: Float,
    val diskReadKb: Float,
    val diskWriteKb: Float,
    val rps: Float,
    val errRpm: Float
)

@Immutable
data class ServerSnapshot(
    val ts: Long,
    val host: HostInfo,
    val cpu: CpuMetrics,
    val mem: MemoryMetrics,
    val disk: DiskMetrics,
    val net: NetworkMetrics,
    val pm2: List<Pm2Process>,
    val traffic: TrafficSummary?,
    val infra: InfraHealth?
)

@Immutable
data class AlertItem(
    val id: String,
    val ts: Long,
    val type: String,
    val title: String,
    val message: String
)
