package com.cravita.lio

import com.cravita.lio.data.mapper.TelemetryMapper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TelemetryMapperTest {
    @Test
    fun `maps snapshot json into typed domain models safely`() {
        val json = JSONObject(
            """
            {
              "ts": 1700000000000,
              "host": { "hostname": "srv1612685", "uptimeSec": 1200, "coresCount": 4 },
              "cpu": { "total": 12.5, "iowait": 0.4, "cores": [{"id": "cpu0", "pct": 10.0}] },
              "load": { "load1": 0.25, "load5": 0.20, "load15": 0.15 },
              "mem": { "used": 1024, "total": 4096, "pct": 25.0, "swapPct": 0.0 },
              "disk": { "free": 5000, "total": 10000, "pct": 50.0, "readPerSec": 100, "writePerSec": 200 },
              "net": { "rxPerSec": 512, "txPerSec": 256 },
              "pm2": [{ "id": 1, "name": "api-gateway", "pid": 123, "status": "online", "cpu": 1.2, "mem": 1048576, "restarts": 0, "uptimeMs": 60000 }]
            }
            """.trimIndent()
        )
        val snap = TelemetryMapper.mapSnapshot(json)
        assertEquals("srv1612685", snap.host.hostname)
        assertEquals(12.5f, snap.cpu.totalPercent, 0.01f)
        assertEquals(1, snap.pm2.size)
        assertEquals("api-gateway", snap.pm2[0].name)
        assertEquals(true, snap.pm2[0].isOnline)
        assertNotNull(snap.cpu.cores.firstOrNull())
    }
}
