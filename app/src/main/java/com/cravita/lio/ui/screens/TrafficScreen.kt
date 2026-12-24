package com.cravita.lio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cravita.lio.domain.model.RankedCount
import com.cravita.lio.domain.model.TrafficSummary
import com.cravita.lio.ui.components.LioEmptyState
import com.cravita.lio.ui.components.LioSurfaceCard
import com.cravita.lio.ui.components.MetricTile
import com.cravita.lio.ui.components.fmtBytes
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

@Composable
fun TrafficScreen(traffic: TrafficSummary?) {
    if (traffic == null) {
        LioEmptyState("Waiting for HTTP traffic", "Connect to server to view live Nginx traffic.")
        return
    }
    val totalStatus = (traffic.s2xx + traffic.s3xx + traffic.s4xx + traffic.s5xx).coerceAtLeast(1)

    LazyColumn(
        contentPadding = PaddingValues(LioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LioSpacing.md)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                MetricTile(
                    Modifier.weight(1f),
                    label = "Req / Min",
                    value = "${traffic.rpm}",
                    sub = "${traffic.rps} req/s • ${fmtBytes(traffic.bytesPerMin)}",
                    progress = (traffic.rps / 100f).coerceIn(0.05f, 1f),
                    accent = LioColors.Emerald
                )
                MetricTile(
                    Modifier.weight(1f),
                    label = "TCP Sockets",
                    value = "${traffic.tcpInuse}",
                    sub = "TW ${traffic.tcpTw} • Orphan ${traffic.tcpOrphan}",
                    progress = (traffic.tcpInuse / 1000f).coerceIn(0.05f, 1f),
                    accent = LioColors.Cyan
                )
            }
        }

        item {
            LioSurfaceCard(Modifier.fillMaxWidth()) {
                Text("HTTP STATUS DISTRIBUTION (60S)", style = LioType.LabelCaps)
                Spacer(Modifier.height(LioSpacing.sm))
                Row(
                    Modifier.fillMaxWidth().height(10.dp).clip(LioShapes.pill).background(LioColors.Border),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (traffic.s2xx > 0) Box(Modifier.weight(traffic.s2xx.toFloat() / totalStatus).fillMaxHeight().background(LioColors.Emerald))
                    if (traffic.s3xx > 0) Box(Modifier.weight(traffic.s3xx.toFloat() / totalStatus).fillMaxHeight().background(LioColors.Cyan))
                    if (traffic.s4xx > 0) Box(Modifier.weight(traffic.s4xx.toFloat() / totalStatus).fillMaxHeight().background(LioColors.Amber))
                    if (traffic.s5xx > 0) Box(Modifier.weight(traffic.s5xx.toFloat() / totalStatus).fillMaxHeight().background(LioColors.Rose))
                }
                Spacer(Modifier.height(LioSpacing.sm))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusCount("2xx", traffic.s2xx, LioColors.Emerald)
                    StatusCount("3xx", traffic.s3xx, LioColors.Cyan)
                    StatusCount("4xx", traffic.s4xx, LioColors.Amber)
                    StatusCount("5xx", traffic.s5xx, LioColors.Rose)
                }
            }
        }

        item { RankedBarCard("TOP DOMAINS", traffic.topDomains, LioColors.Cyan) }
        item { RankedBarCard("TOP ENDPOINTS", traffic.topEndpoints, LioColors.Violet) }
        item { RankedBarCard("TOP VISITOR IPS", traffic.topIps, LioColors.Emerald) }
    }
}

@Composable
private fun StatusCount(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = LioType.MonoSmall, color = color, fontWeight = FontWeight.Bold)
        Text("$count", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = LioColors.TextPrimary)
    }
}

@Composable
private fun RankedBarCard(title: String, items: List<RankedCount>, accent: Color) {
    LioSurfaceCard(Modifier.fillMaxWidth()) {
        Text(title, style = LioType.LabelCaps)
        Spacer(Modifier.height(LioSpacing.sm))
        if (items.isEmpty()) {
            Text("No recent HTTP traffic", style = LioType.MonoSmall, color = LioColors.TextMuted)
        } else {
            val maxCount = items.maxOf { it.count }.coerceAtLeast(1)
            items.forEach { item ->
                val frac = (item.count.toFloat() / maxCount).coerceIn(0.04f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(LioShapes.chip)
                        .background(LioColors.SurfaceElevated)
                ) {
                    Box(Modifier.fillMaxWidth(frac).matchParentSize().background(accent.copy(alpha = 0.14f)))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = LioSpacing.sm, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            item.key,
                            style = LioType.MonoSmall,
                            color = LioColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(LioSpacing.sm))
                        Text("${item.count}", style = LioType.MonoSmall, fontWeight = FontWeight.Bold, color = accent)
                    }
                }
            }
        }
    }
}
