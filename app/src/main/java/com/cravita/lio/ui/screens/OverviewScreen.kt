package com.cravita.lio.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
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
    "7d" to "7d",
    "30d" to "30d"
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
        is UiState.Loading -> LioLoadingState("Connecting to server...", "Establishing live SSE telemetry")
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
        // 1. Server Identity + Health Summary Header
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
                        text = if (stoppedCount > 0) "$stoppedCount Stopped" else "All Nominal",
                        color = if (stoppedCount > 0) LioColors.Amber else LioColors.Emerald
                    )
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

        // 2. Interactive 2x2 Bento Metric Tiles (Tap any tile to focus chart below)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                    SelectableMetricTile(
                        Modifier.weight(1f),
                        label = "CPU",
                        value = "${snap.cpu.totalPercent}%",
                        sub = "IOWait ${snap.cpu.iowaitPercent}%",
                        progress = snap.cpu.totalPercent / 100f,
                        accent = if (snap.cpu.totalPercent > 80f) LioColors.Rose else LioColors.Cyan,
                        selected = activeMetric == 0,
                        onClick = { activeMetric = 0 }
                    )
                    SelectableMetricTile(
                        Modifier.weight(1f),
                        label = "Memory",
                        value = "${snap.mem.percent}%",
                        sub = "${fmtBytes(snap.mem.usedBytes)} / ${fmtBytes(snap.mem.totalBytes)}",
                        progress = snap.mem.percent / 100f,
                        accent = LioColors.Violet,
                        selected = activeMetric == 1,
                        onClick = { activeMetric = 1 }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                    SelectableMetricTile(
                        Modifier.weight(1f),
                        label = "Network",
                        value = "${fmtBytes(snap.net.rxBytesPerSec + snap.net.txBytesPerSec)}/s",
                        sub = "↓${fmtBytes(snap.net.rxBytesPerSec)}  ↑${fmtBytes(snap.net.txBytesPerSec)}",
                        progress = ((snap.net.rxBytesPerSec + snap.net.txBytesPerSec) / (10f * 1024f * 1024f)).coerceIn(0.05f, 1f),
                        accent = LioColors.Emerald,
                        selected = activeMetric == 2,
                        onClick = { activeMetric = 2 }
                    )
                    SelectableMetricTile(
                        Modifier.weight(1f),
                        label = "Disk (/)",
                        value = "${snap.disk.percent}%",
                        sub = "${fmtBytes(snap.disk.freeBytes)} free",
                        progress = snap.disk.percent / 100f,
                        accent = LioColors.Amber,
                        selected = activeMetric == 3,
                        onClick = { activeMetric = 3 }
                    )
                }
            }
        }

        // 3. Interactive Telemetry Chart Card
        item {
            LioSurfaceCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(CHART_METRICS[activeMetric].uppercase() + " TELEMETRY", style = LioType.LabelCaps)
                    SegmentedPill("HTTP", selected = activeMetric == 4) { activeMetric = 4 }
                }
                Spacer(Modifier.height(LioSpacing.sm))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TIME_RANGES.forEach { (key, label) ->
                        SegmentedPill(label, selected = selectedRange == key) { onRangeChange(key) }
                    }
                }
                Spacer(Modifier.height(LioSpacing.md))

                AnimatedContent(targetState = activeMetric to historyState, label = "chart") { (metric, hState) ->
                    when (hState) {
                        is UiState.Loading -> Box(Modifier.fillMaxWidth().height(175.dp), contentAlignment = Alignment.Center) {
                            Text("Loading range...", style = LioType.MonoSmall, color = LioColors.TextSecondary)
                        }
                        is UiState.Error -> LioEmptyState("Failed to load history", hState.message)
                        is UiState.Empty -> LioEmptyState(hState.title, hState.subtitle)
                        is UiState.Success -> {
                            val pts = hState.data
                            val ts = pts.map { it.ts }
                            when (metric) {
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
        }

        // 4. Infrastructure Pool & SSL Health
        snap.infra?.let { infra ->
            item {
                LioSurfaceCard(Modifier.fillMaxWidth()) {
                    Text("INFRASTRUCTURE & SSL", style = LioType.LabelCaps)
                    Spacer(Modifier.height(LioSpacing.sm))
                    infra.postgres?.let { pg ->
                        val frac = (pg.totalConns.toFloat() / pg.maxConns).coerceIn(0f, 1f)
                        val pgCol = if (frac > 0.8f) LioColors.Rose else LioColors.Cyan
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("PostgreSQL Pool", style = LioType.Body)
                            Text("${pg.totalConns} / ${pg.maxConns} conns", style = LioType.MonoSmall, fontWeight = FontWeight.Bold, color = pgCol)
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(LioShapes.pill).background(LioColors.Border)) {
                            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(LioShapes.pill).background(pgCol))
                        }
                        Spacer(Modifier.height(LioSpacing.sm))
                    }
                    infra.redis?.let { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Redis Cache", style = LioType.Body)
                            Text(
                                "${r.usedMemMb} MB • ${r.clients} clients • ${r.opsPerSec} ops/s",
                                style = LioType.MonoSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (r.up) LioColors.Emerald else LioColors.Rose
                            )
                        }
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
private fun SelectableMetricTile(
    modifier: Modifier,
    label: String,
    value: String,
    sub: String,
    progress: Float,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val animProg by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), animationSpec = tween(350), label = "prog")
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) LioColors.SurfaceElevated else LioColors.Surface,
        shape = LioShapes.card,
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.6f) else LioColors.Border)
    ) {
        Column(Modifier.padding(LioSpacing.md)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label.uppercase(), style = LioType.LabelCaps, color = if (selected) accent else LioColors.TextMuted)
                if (selected) {
                    Text("ACTIVE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accent)
                }
            }
            Spacer(Modifier.height(LioSpacing.xs))
            Text(value, style = LioType.MetricLarge, color = LioColors.TextPrimary)
            Text(sub, style = LioType.MonoSmall, color = LioColors.TextSecondary, maxLines = 1)
            Spacer(Modifier.height(LioSpacing.sm))
            Box(Modifier.fillMaxWidth().height(3.dp).clip(LioShapes.pill).background(LioColors.Border)) {
                Box(Modifier.fillMaxWidth(animProg).fillMaxHeight().clip(LioShapes.pill).background(accent))
            }
        }
    }
}
