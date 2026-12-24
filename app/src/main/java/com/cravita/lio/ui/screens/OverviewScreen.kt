package com.cravita.lio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cravita.lio.domain.model.HistoryPoint
import com.cravita.lio.domain.model.ServerSnapshot
import com.cravita.lio.domain.model.UiState
import com.cravita.lio.ui.components.*
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

private val TIME_RANGES = listOf(
    "live" to "Live",
    "1h" to "1h",
    "2h" to "2h",
    "today" to "Today",
    "24h" to "24h",
    "yesterday" to "Yesterday",
    "2d" to "2d",
    "5d" to "5d",
    "7d" to "Week",
    "30d" to "Month"
)

private val CHART_METRICS = listOf("CPU", "Memory", "Network", "Disk I/O", "HTTP")

@Composable
fun OverviewScreen(
    snapshotState: UiState<ServerSnapshot>,
    historyState: UiState<List<HistoryPoint>>,
    selectedRange: String,
    onRangeChange: (String) -> Unit,
    onRetry: () -> Unit
) {
    when (snapshotState) {
        is UiState.Loading -> LioLoadingState("Connecting to server...", "Waiting for live SSE metrics")
        is UiState.Error -> LioErrorState(snapshotState.message, onRetry)
        is UiState.Empty -> LioEmptyState(snapshotState.title, snapshotState.subtitle)
        is UiState.Success -> {
            OverviewContent(
                snap = snapshotState.data,
                historyState = historyState,
                selectedRange = selectedRange,
                onRangeChange = onRangeChange
            )
        }
    }
}

@Composable
private fun OverviewContent(
    snap: ServerSnapshot,
    historyState: UiState<List<HistoryPoint>>,
    selectedRange: String,
    onRangeChange: (String) -> Unit
) {
    var activeMetric by remember { mutableIntStateOf(0) }
    val stoppedCount = remember(snap.pm2) { snap.pm2.count { !it.isOnline } }

    LazyColumn(
        contentPadding = PaddingValues(LioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LioSpacing.md)
    ) {
        item {
            LioSurfaceCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(snap.host.hostname, style = LioType.Title, fontSize = 16.sp)
                        Text(
                            "Load ${snap.cpu.load1} / ${snap.cpu.load5}  •  Up ${fmtUptime(snap.host.uptimeSec)}",
                            style = LioType.MonoSmall,
                            color = LioColors.TextSecondary
                        )
                    }
                    StatusPill(
                        text = if (stoppedCount > 0) "$stoppedCount Stopped" else "Nominal",
                        color = if (stoppedCount > 0) LioColors.Amber else LioColors.Emerald
                    )
                }

                Spacer(Modifier.height(LioSpacing.md))
                HorizontalDivider(color = LioColors.BorderSubtle)
                Spacer(Modifier.height(LioSpacing.md))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HeroStat("CPU", "${snap.cpu.totalPercent}%", "${snap.cpu.cores.size} cores", if (snap.cpu.totalPercent > 80f) LioColors.Rose else LioColors.Cyan)
                    HeroStat("RAM", "${snap.mem.percent}%", fmtBytes(snap.mem.usedBytes), if (snap.mem.percent > 85f) LioColors.Amber else LioColors.TextPrimary)
                    HeroStat("DISK", "${snap.disk.percent}%", "${fmtBytes(snap.disk.freeBytes)} free", LioColors.TextPrimary)
                    HeroStat("NET", "${fmtBytes(snap.net.rxBytesPerSec + snap.net.txBytesPerSec)}/s", "↓${fmtBytes(snap.net.rxBytesPerSec)}", LioColors.Emerald)
                }

                if (snap.cpu.cores.isNotEmpty()) {
                    Spacer(Modifier.height(LioSpacing.md))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                        snap.cpu.cores.forEachIndexed { i, core ->
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("C$i", style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                                    Text("${core.percent.toInt()}%", style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextSecondary)
                                }
                                Spacer(Modifier.height(3.dp))
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(LioShapes.pill).background(LioColors.Border)) {
                                    Box(
                                        Modifier.fillMaxWidth((core.percent / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                                            .clip(LioShapes.pill)
                                            .background(if (core.percent > 80f) LioColors.Rose else LioColors.Cyan)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            LioSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CHART_METRICS.forEachIndexed { idx, label ->
                        SegmentedPill(label, selected = activeMetric == idx) { activeMetric = idx }
                    }
                }
                Spacer(Modifier.height(LioSpacing.sm))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TIME_RANGES.forEach { (key, label) ->
                        SegmentedPill(label, selected = selectedRange == key) { onRangeChange(key) }
                    }
                }
                Spacer(Modifier.height(LioSpacing.md))

                when (historyState) {
                    is UiState.Loading -> Box(Modifier.fillMaxWidth().height(175.dp), contentAlignment = Alignment.Center) {
                        Text("Loading range...", style = LioType.MonoSmall, color = LioColors.TextSecondary)
                    }
                    is UiState.Error -> LioEmptyState("Failed to load history", historyState.message)
                    is UiState.Empty -> LioEmptyState(historyState.title, historyState.subtitle)
                    is UiState.Success -> {
                        val pts = historyState.data
                        val ts = pts.map { it.ts }
                        when (activeMetric) {
                            0 -> ProInteractiveChart("%", listOf(ChartSeries("CPU", pts.map { it.cpu }, LioColors.Cyan), ChartSeries("IOWait", pts.map { it.iowait }, LioColors.Rose)), ts, 100f)
                            1 -> ProInteractiveChart("%", listOf(ChartSeries("RAM", pts.map { it.mem }, LioColors.Violet), ChartSeries("Swap", pts.map { it.swap }, LioColors.Amber)), ts, 100f)
                            2 -> ProInteractiveChart("KB/s", listOf(ChartSeries("RX", pts.map { it.rxKb }, LioColors.Emerald), ChartSeries("TX", pts.map { it.txKb }, LioColors.Amber)), ts)
                            3 -> ProInteractiveChart("KB/s", listOf(ChartSeries("Read", pts.map { it.diskReadKb }, LioColors.Cyan), ChartSeries("Write", pts.map { it.diskWriteKb }, LioColors.Violet)), ts)
                            else -> ProInteractiveChart("req/s", listOf(ChartSeries("Req/s", pts.map { it.rps }, LioColors.Emerald), ChartSeries("Err/m", pts.map { it.errRpm }, LioColors.Rose)), ts)
                        }
                    }
                }
            }
        }

        snap.infra?.let { infra ->
            item {
                LioSurfaceCard(Modifier.fillMaxWidth()) {
                    Text("INFRASTRUCTURE & SSL", style = LioType.LabelCaps)
                    Spacer(Modifier.height(LioSpacing.sm))
                    infra.postgres?.let { pg ->
                        InfraRow(
                            name = "PostgreSQL Pool",
                            value = "${pg.totalConns} / ${pg.maxConns} conns",
                            color = if (pg.totalConns > pg.maxConns * 0.8) LioColors.Rose else LioColors.Cyan
                        )
                    }
                    infra.redis?.let { r ->
                        InfraRow(
                            name = "Redis Cache",
                            value = "${r.usedMemMb} MB • ${r.opsPerSec} ops/s",
                            color = if (r.up) LioColors.Emerald else LioColors.Rose
                        )
                    }
                    if (infra.sslCerts.isNotEmpty()) {
                        HorizontalDivider(color = LioColors.BorderSubtle, modifier = Modifier.padding(vertical = LioSpacing.sm))
                        infra.sslCerts.forEach { c ->
                            val col = when {
                                c.daysLeft <= 7 -> LioColors.Rose
                                c.daysLeft <= 21 -> LioColors.Amber
                                else -> LioColors.TextSecondary
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(c.domain, style = LioType.MonoSmall, color = LioColors.TextSecondary, modifier = Modifier.weight(1f), maxLines = 1)
                                Text(if (c.daysLeft < 0) "Expired (${c.daysLeft}d)" else "${c.daysLeft}d", style = LioType.MonoSmall, fontWeight = FontWeight.Bold, color = col)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, sub: String, color: Color) {
    Column {
        Text(label, style = LioType.LabelCaps)
        Spacer(Modifier.height(2.dp))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color, style = LioType.MonoSmall)
        Text(sub, style = LioType.MonoSmall, fontSize = 10.sp, color = LioColors.TextMuted, maxLines = 1)
    }
}

@Composable
private fun InfraRow(name: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = LioType.Body)
        Text(value, style = LioType.MonoSmall, fontWeight = FontWeight.SemiBold, color = color)
    }
}
