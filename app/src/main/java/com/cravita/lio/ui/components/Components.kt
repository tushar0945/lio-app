package com.cravita.lio.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cravita.lio.domain.model.ConnectionState
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType
import java.util.Calendar
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class ChartSeries(
    val name: String,
    val data: List<Float>,
    val color: Color
)

@Composable
fun LivePulseDot(state: ConnectionState) {
    val inf = rememberInfiniteTransition(label = "pulse")
    val alpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "alpha"
    )
    val color = when (state) {
        is ConnectionState.Streaming -> LioColors.Emerald
        is ConnectionState.Connecting, is ConnectionState.Backoff -> LioColors.Amber
        else -> LioColors.Rose
    }
    Box(
        Modifier
            .size(8.dp)
            .alpha(if (state is ConnectionState.Streaming) alpha else 1f)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun LioSurfaceCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(LioSpacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = LioColors.Surface,
        shape = LioShapes.card,
        border = BorderStroke(1.dp, LioColors.Border)
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun LioLoadingState(title: String, subtitle: String = "") {
    Box(Modifier.fillMaxSize().padding(LioSpacing.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = LioColors.Cyan, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(LioSpacing.md))
            Text(title, style = LioType.SectionTitle)
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(LioSpacing.xs))
                Text(subtitle, style = LioType.MonoSmall, color = LioColors.TextSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun LioErrorState(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(LioSpacing.xl), contentAlignment = Alignment.Center) {
        LioSurfaceCard(Modifier.fillMaxWidth()) {
            Text("CONNECTION ISSUE", style = LioType.LabelCaps, color = LioColors.Rose)
            Spacer(Modifier.height(LioSpacing.xs))
            Text(message, style = LioType.Body)
            Spacer(Modifier.height(LioSpacing.md))
            Button(onClick = onRetry, shape = LioShapes.button) {
                Text("Retry")
            }
        }
    }
}

@Composable
fun LioEmptyState(title: String, subtitle: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = LioSpacing.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = LioType.SectionTitle)
            Spacer(Modifier.height(LioSpacing.xs))
            Text(subtitle, style = LioType.MonoSmall, color = LioColors.TextSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun MetricTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    sub: String,
    progress: Float,
    accent: Color
) {
    val animProg by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), animationSpec = tween(350), label = "prog")
    LioSurfaceCard(modifier = modifier) {
        Text(label.uppercase(), style = LioType.LabelCaps)
        Spacer(Modifier.height(LioSpacing.xs))
        Text(value, style = LioType.MetricLarge, color = LioColors.TextPrimary)
        Text(sub, style = LioType.MonoSmall, color = LioColors.TextSecondary, maxLines = 1)
        Spacer(Modifier.height(LioSpacing.sm))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(LioShapes.pill).background(LioColors.Border)) {
            Box(Modifier.fillMaxWidth(animProg).fillMaxHeight().clip(LioShapes.pill).background(accent))
        }
    }
}

@Composable
fun ProInteractiveChart(
    unit: String,
    series: List<ChartSeries>,
    timestamps: List<Long>,
    fixedMax: Float? = null
) {
    val haptic = LocalHapticFeedback.current
    var scrubIdx by remember { mutableStateOf<Int?>(null) }
    val primary = series.firstOrNull() ?: return
    val pointCount = primary.data.size

    val sorted = remember(primary.data) { primary.data.sorted() }
    val avg = if (primary.data.isNotEmpty()) primary.data.average().toFloat() else 0f
    val p95 = if (sorted.isNotEmpty()) sorted[((sorted.size - 1) * 0.95f).roundToInt()] else 0f
    val peak = sorted.lastOrNull() ?: 0f
    val now = primary.data.lastOrNull() ?: 0f
    val activeIdx = scrubIdx?.coerceIn(0, (pointCount - 1).coerceAtLeast(0))

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = LioSpacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeIdx != null) {
                val timeStr = timestamps.getOrNull(activeIdx)?.let { formatClock(it) } ?: ""
                val readout = series.joinToString("  •  ") { s ->
                    "${s.name} ${formatMetric(s.data.getOrNull(activeIdx) ?: 0f, unit)}"
                }
                Text("$timeStr  —  $readout", style = LioType.MonoSmall, fontWeight = FontWeight.Bold, color = LioColors.Cyan, maxLines = 1)
            } else {
                StatItem("NOW", formatMetric(now, unit), primary.color)
                StatItem("AVG", formatMetric(avg, unit), LioColors.TextSecondary)
                StatItem("P95", formatMetric(p95, unit), LioColors.TextSecondary)
                StatItem("PEAK", formatMetric(peak, unit), LioColors.TextPrimary)
            }
        }

        val maxV = fixedMax ?: (series.flatMap { it.data }.maxOrNull()?.times(1.15f) ?: 1f).coerceAtLeast(1f)

        Row(Modifier.fillMaxWidth().height(175.dp)) {
            Column(
                Modifier.width(42.dp).fillMaxHeight().padding(bottom = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatMetric(maxV, unit), style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                Text(formatMetric(maxV / 2f, unit), style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                Text(formatMetric(0f, unit), style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
            }

            Column(Modifier.weight(1f).fillMaxHeight()) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(pointCount) {
                            detectTapGestures { offset ->
                                if (pointCount >= 2) {
                                    val idx = ((offset.x / size.width) * (pointCount - 1)).roundToInt().coerceIn(0, pointCount - 1)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scrubIdx = if (scrubIdx == idx) null else idx
                                }
                            }
                        }
                        .pointerInput(pointCount) {
                            detectHorizontalDragGestures(
                                onDragEnd = { scrubIdx = null },
                                onDragCancel = { scrubIdx = null }
                            ) { change, _ ->
                                if (pointCount >= 2) {
                                    val next = ((change.position.x / size.width) * (pointCount - 1)).roundToInt().coerceIn(0, pointCount - 1)
                                    if (next != scrubIdx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scrubIdx = next
                                    }
                                }
                            }
                        }
                ) {
                    for (i in 0..2) {
                        val y = size.height * (i / 2f)
                        drawLine(
                            color = LioColors.BorderSubtle,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                    }
                    if (pointCount < 2) return@Canvas

                    series.forEach { s ->
                        if (s.data.size < 2) return@forEach
                        val pts = s.data.mapIndexed { idx, v ->
                            Offset(
                                x = (idx.toFloat() / (s.data.size - 1)) * size.width,
                                y = size.height - ((v / maxV).coerceIn(0f, 1f) * (size.height - 8f)) - 4f
                            )
                        }
                        val linePath = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 0 until pts.lastIndex) {
                                val p0 = pts[i]
                                val p1 = pts[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(pts.last().x, size.height)
                            lineTo(pts.first().x, size.height)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(s.color.copy(alpha = 0.20f), s.color.copy(alpha = 0f)),
                                startY = 0f,
                                endY = size.height
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = s.color,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        activeIdx?.let { idx ->
                            pts.getOrNull(idx)?.let { pt ->
                                drawLine(LioColors.TextMuted.copy(alpha = 0.45f), Offset(pt.x, 0f), Offset(pt.x, size.height), strokeWidth = 1.dp.toPx())
                                drawCircle(s.color, radius = 4.5.dp.toPx(), center = pt)
                                drawCircle(LioColors.Bg, radius = 2.dp.toPx(), center = pt)
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    val t0 = timestamps.firstOrNull()?.let { formatClock(it) } ?: ""
                    val tMid = timestamps.getOrNull(timestamps.size / 2)?.let { formatClock(it) } ?: ""
                    val tEnd = timestamps.lastOrNull()?.let { formatClock(it) } ?: ""
                    Text(t0, style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                    Text(tMid, style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                    Text(tEnd, style = LioType.MonoSmall, fontSize = 9.sp, color = LioColors.TextMuted)
                }
            }
        }

        if (series.size > 1) {
            Row(Modifier.padding(top = LioSpacing.xs), horizontalArrangement = Arrangement.spacedBy(LioSpacing.md)) {
                series.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(s.color))
                        Spacer(Modifier.width(LioSpacing.xs))
                        Text(s.name, style = LioType.MonoSmall, color = LioColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, color: Color) {
    Column {
        Text(label, style = LioType.LabelCaps, fontSize = 9.sp)
        Text(value, style = LioType.MonoSmall, fontWeight = FontWeight.Bold, color = color, fontSize = 12.sp)
    }
}

@Composable
fun SegmentedPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = if (selected) LioColors.Cyan.copy(alpha = 0.16f) else LioColors.SurfaceElevated,
        shape = LioShapes.chip,
        border = BorderStroke(1.dp, if (selected) LioColors.Cyan.copy(alpha = 0.5f) else LioColors.BorderSubtle)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) LioColors.Cyan else LioColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = LioShapes.pill,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

private fun formatClock(tsMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = tsMs }
    return String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

private fun formatMetric(v: Float, unit: String): String = when (unit) {
    "%" -> "${((v * 10f).roundToInt() / 10f)}%"
    "KB/s" -> if (v >= 1024f) String.format("%.1fM", v / 1024f) else "${v.roundToInt()}K"
    "req/s" -> String.format("%.1f", v)
    else -> "$v"
}

fun fmtBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val idx = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(idx.toDouble())
    return if (idx >= 2) String.format("%.1f %s", value, units[idx]) else "${value.toInt()} ${units[idx]}"
}

fun fmtUptime(sec: Long): String {
    val d = sec / 86400
    val h = (sec % 86400) / 3600
    val m = (sec % 3600) / 60
    return (if (d > 0) "${d}d " else "") + "${h}h ${m}m"
}
