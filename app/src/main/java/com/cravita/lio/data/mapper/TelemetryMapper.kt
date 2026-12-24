package com.cravita.lio.data.mapper

import com.cravita.lio.domain.model.*
import org.json.JSONArray
import org.json.JSONObject

object TelemetryMapper {

    fun mapSnapshot(json: JSONObject): ServerSnapshot {
        val hostObj = json.optJSONObject("host")
        val cpuObj = json.optJSONObject("cpu")
        val loadObj = json.optJSONObject("load")
        val memObj = json.optJSONObject("mem")
        val diskObj = json.optJSONObject("disk")
        val netObj = json.optJSONObject("net")

        val coresArr = cpuObj?.optJSONArray("cores") ?: JSONArray()
        val cores = buildList {
            for (i in 0 until coresArr.length()) {
                val c = coresArr.optJSONObject(i) ?: continue
                add(CoreUsage(c.optString("id", "cpu$i"), c.optDouble("pct", 0.0).toFloat()))
            }
        }

        val pm2Arr = json.optJSONArray("pm2") ?: JSONArray()
        val pm2List = buildList {
            for (i in 0 until pm2Arr.length()) {
                val p = pm2Arr.optJSONObject(i) ?: continue
                add(
                    Pm2Process(
                        id = p.optInt("id", i),
                        name = p.optString("name", "unknown"),
                        pid = p.optInt("pid", 0),
                        status = p.optString("status", "unknown"),
                        cpuPercent = p.optDouble("cpu", 0.0),
                        memoryBytes = p.optLong("mem", 0L),
                        restarts = p.optInt("restarts", 0),
                        uptimeMs = p.optLong("uptimeMs", 0L)
                    )
                )
            }
        }

        return ServerSnapshot(
            ts = json.optLong("ts", System.currentTimeMillis()),
            host = HostInfo(
                hostname = hostObj?.optString("hostname").orEmpty().ifEmpty { "server" },
                uptimeSec = hostObj?.optLong("uptimeSec", 0L) ?: 0L,
                cpuModel = hostObj?.optString("cpuModel").orEmpty(),
                coresCount = hostObj?.optInt("coresCount", cores.size) ?: cores.size
            ),
            cpu = CpuMetrics(
                totalPercent = cpuObj?.optDouble("total", 0.0)?.toFloat() ?: 0f,
                iowaitPercent = cpuObj?.optDouble("iowait", 0.0)?.toFloat() ?: 0f,
                cores = cores,
                load1 = loadObj?.optDouble("load1", 0.0)?.toFloat() ?: 0f,
                load5 = loadObj?.optDouble("load5", 0.0)?.toFloat() ?: 0f,
                load15 = loadObj?.optDouble("load15", 0.0)?.toFloat() ?: 0f
            ),
            mem = MemoryMetrics(
                usedBytes = memObj?.optLong("used", 0L) ?: 0L,
                totalBytes = memObj?.optLong("total", 0L) ?: 0L,
                percent = memObj?.optDouble("pct", 0.0)?.toFloat() ?: 0f,
                swapPercent = memObj?.optDouble("swapPct", 0.0)?.toFloat() ?: 0f
            ),
            disk = DiskMetrics(
                freeBytes = diskObj?.optLong("free", 0L) ?: 0L,
                totalBytes = diskObj?.optLong("total", 0L) ?: 0L,
                percent = diskObj?.optDouble("pct", 0.0)?.toFloat() ?: 0f,
                readBytesPerSec = diskObj?.optLong("readPerSec", 0L) ?: 0L,
                writeBytesPerSec = diskObj?.optLong("writePerSec", 0L) ?: 0L
            ),
            net = NetworkMetrics(
                rxBytesPerSec = netObj?.optLong("rxPerSec", 0L) ?: 0L,
                txBytesPerSec = netObj?.optLong("txPerSec", 0L) ?: 0L
            ),
            pm2 = pm2List,
            traffic = json.optJSONObject("traffic")?.let(::mapTraffic),
            infra = json.optJSONObject("infra")?.let(::mapInfra)
        )
    }

    fun mapHistoryList(arr: JSONArray): List<HistoryPoint> = buildList {
        for (i in 0 until arr.length()) {
            val h = arr.optJSONObject(i) ?: continue
            add(
                HistoryPoint(
                    ts = h.optLong("ts", System.currentTimeMillis()),
                    cpu = h.optDouble("cpu", 0.0).toFloat(),
                    iowait = h.optDouble("iowait", 0.0).toFloat(),
                    mem = h.optDouble("mem", 0.0).toFloat(),
                    swap = h.optDouble("swap", 0.0).toFloat(),
                    rxKb = (h.optDouble("rx", 0.0) / 1024.0).toFloat(),
                    txKb = (h.optDouble("tx", 0.0) / 1024.0).toFloat(),
                    diskReadKb = (h.optDouble("diskR", 0.0) / 1024.0).toFloat(),
                    diskWriteKb = (h.optDouble("diskW", 0.0) / 1024.0).toFloat(),
                    rps = h.optDouble("rps", 0.0).toFloat(),
                    errRpm = h.optDouble("errRpm", 0.0).toFloat()
                )
            )
        }
    }

    fun mapAlerts(arr: JSONArray): List<AlertItem> = buildList {
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            add(
                AlertItem(
                    id = a.optString("id", "$i"),
                    ts = a.optLong("ts", System.currentTimeMillis()),
                    type = a.optString("type", "alert"),
                    title = a.optString("title", "Alert"),
                    message = a.optString("message", "")
                )
            )
        }
    }

    private fun mapTraffic(t: JSONObject): TrafficSummary {
        val st = t.optJSONObject("status")
        val sock = t.optJSONObject("sock")
        return TrafficSummary(
            rpm = t.optInt("rpm", 0),
            rps = t.optDouble("rps", 0.0).toFloat(),
            bytesPerMin = t.optLong("bytesPerMin", 0L),
            s2xx = st?.optInt("s2xx", 0) ?: 0,
            s3xx = st?.optInt("s3xx", 0) ?: 0,
            s4xx = st?.optInt("s4xx", 0) ?: 0,
            s5xx = st?.optInt("s5xx", 0) ?: 0,
            tcpInuse = sock?.optInt("tcpInuse", 0) ?: 0,
            tcpTw = sock?.optInt("tcpTw", 0) ?: 0,
            tcpOrphan = sock?.optInt("tcpOrphan", 0) ?: 0,
            topDomains = mapRanked(t.optJSONArray("topDomains")),
            topEndpoints = mapRanked(t.optJSONArray("topEndpoints")),
            topIps = mapRanked(t.optJSONArray("topIps"))
        )
    }

    private fun mapRanked(arr: JSONArray?): List<RankedCount> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(RankedCount(o.optString("key", ""), o.optInt("count", 0)))
            }
        }
    }

    private fun mapInfra(inf: JSONObject): InfraHealth {
        val pg = inf.optJSONObject("pg")?.let {
            PostgresHealth(
                up = it.optBoolean("up", false),
                totalConns = it.optInt("total", 0),
                activeConns = it.optInt("active", 0),
                idleTxConns = it.optInt("idleTx", 0),
                maxConns = it.optInt("max", 200).coerceAtLeast(1)
            )
        }
        val redis = inf.optJSONObject("redis")?.let {
            RedisHealth(
                up = it.optBoolean("up", false),
                usedMemMb = it.optDouble("usedMemMb", 0.0),
                clients = it.optInt("clients", 0),
                opsPerSec = it.optInt("opsPerSec", 0)
            )
        }
        val sslArr = inf.optJSONArray("ssl") ?: JSONArray()
        val ssl = buildList {
            for (i in 0 until sslArr.length()) {
                val c = sslArr.optJSONObject(i) ?: continue
                add(SslCertInfo(c.optString("domain", ""), c.optInt("daysLeft", 0)))
            }
        }
        return InfraHealth(pg, redis, ssl)
    }
}
