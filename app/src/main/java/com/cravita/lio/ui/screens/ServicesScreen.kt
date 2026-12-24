package com.cravita.lio.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cravita.lio.domain.model.Pm2Process
import com.cravita.lio.domain.model.UiState
import com.cravita.lio.ui.components.*
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

@Composable
fun ServicesScreen(
    pm2: List<Pm2Process>,
    logsState: UiState<List<String>>,
    selectedLogId: String?,
    actionMessage: String?,
    onSelectLog: (String?) -> Unit,
    onLoadLogs: (id: String, query: String) -> Unit,
    onRestartService: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var logSearch by remember { mutableStateOf("") }
    var errorsOnly by remember { mutableStateOf(false) }
    var confirmRestartName by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    // System Back button/gesture closes Log Console instead of killing Activity
    BackHandler(enabled = selectedLogId != null) {
        onSelectLog(null)
    }

    LaunchedEffect(selectedLogId) {
        if (selectedLogId != null) onLoadLogs(selectedLogId, logSearch)
    }

    confirmRestartName?.let { svcName ->
        AlertDialog(
            onDismissRequest = { confirmRestartName = null },
            containerColor = LioColors.SurfaceElevated,
            title = { Text("Restart $svcName?", style = LioType.Title, fontSize = 16.sp) },
            text = { Text("This executes `pm2 restart $svcName` on the production server.", style = LioType.Body, color = LioColors.TextSecondary) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = LioColors.Amber),
                    shape = LioShapes.button,
                    onClick = {
                        confirmRestartName = null
                        onRestartService(svcName)
                    }
                ) { Text("Restart", color = Color.Black, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestartName = null }) { Text("Cancel") }
            }
        )
    }

    if (selectedLogId != null) {
        Column(Modifier.fillMaxSize().padding(LioSpacing.md)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { onSelectLog(null) }) {
                        Icon(Icons.Default.ArrowBack, null, tint = LioColors.TextPrimary)
                    }
                    Text(selectedLogId, fontWeight = FontWeight.Bold, color = LioColors.Cyan, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SegmentedPill("Errors", selected = errorsOnly) { errorsOnly = !errorsOnly }
                    if (logsState is UiState.Success) {
                        IconButton(onClick = { clipboard.setText(AnnotatedString(logsState.data.joinToString("\n"))) }) {
                            Icon(Icons.Default.ContentCopy, null, tint = LioColors.TextSecondary)
                        }
                    }
                    IconButton(onClick = { onLoadLogs(selectedLogId, logSearch) }) {
                        Icon(Icons.Default.Refresh, null, tint = LioColors.Cyan)
                    }
                }
            }
            OutlinedTextField(
                value = logSearch,
                onValueChange = { logSearch = it; onLoadLogs(selectedLogId, it) },
                placeholder = { Text("Filter log lines...", style = LioType.Body) },
                singleLine = true,
                shape = LioShapes.input,
                modifier = Modifier.fillMaxWidth().padding(bottom = LioSpacing.sm)
            )
            when (logsState) {
                is UiState.Loading -> LioLoadingState("Loading logs...")
                is UiState.Error -> LioErrorState(logsState.message) { onLoadLogs(selectedLogId, logSearch) }
                is UiState.Empty -> LioEmptyState(logsState.title, logsState.subtitle)
                is UiState.Success -> {
                    val shown = remember(logsState.data, errorsOnly) {
                        if (!errorsOnly) logsState.data
                        else logsState.data.filter { it.contains("error", true) || it.contains("exception", true) || it.contains("warn", true) }
                    }
                    LazyColumn(
                        Modifier
                            .fillMaxSize()
                            .clip(LioShapes.card)
                            .background(Color(0xFF05070B))
                            .padding(LioSpacing.md)
                    ) {
                        items(shown) { line ->
                            val c = when {
                                line.contains("error", true) || line.contains("exception", true) -> Color(0xFFFCA5A5)
                                line.contains("warn", true) -> Color(0xFFFCD34D)
                                else -> LioColors.TextPrimary
                            }
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = c, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
        return
    }

    val filtered = remember(pm2, query, filter) {
        pm2.filter { p ->
            (query.isBlank() || p.name.contains(query, true)) &&
                (filter == "all" || p.status == filter)
        }
    }

    Column(Modifier.fillMaxSize().padding(LioSpacing.md)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = LioColors.TextMuted) },
            placeholder = { Text("Search PM2 services...") },
            singleLine = true,
            shape = LioShapes.input,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(LioSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm), modifier = Modifier.padding(bottom = LioSpacing.sm)) {
            listOf("all" to "All", "online" to "Online", "stopped" to "Stopped").forEach { (k, label) ->
                SegmentedPill(label, selected = filter == k) { filter = k }
            }
        }
        actionMessage?.let {
            Text(it, style = LioType.MonoSmall, color = LioColors.Emerald, modifier = Modifier.padding(bottom = LioSpacing.sm))
        }
        if (filtered.isEmpty()) {
            LioEmptyState("No services found", "Try clearing your search or status filter.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                items(filtered, key = { it.name }) { p ->
                    val upSec = p.uptimeMs / 1000L
                    LioSurfaceCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                p.name,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                color = LioColors.TextPrimary,
                                modifier = Modifier.weight(1f).padding(end = LioSpacing.sm),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(p.status, if (p.isOnline) LioColors.Emerald else LioColors.Rose)
                        }
                        Spacer(Modifier.height(LioSpacing.sm))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CPU ${p.cpuPercent}%", style = LioType.MonoSmall, color = LioColors.TextSecondary)
                            Text("RAM ${fmtBytes(p.memoryBytes)}", style = LioType.MonoSmall, color = LioColors.TextSecondary)
                            Text("↺ ${p.restarts}", style = LioType.MonoSmall, color = LioColors.Amber)
                            Text(if (p.isOnline) fmtUptime(upSec) else "-", style = LioType.MonoSmall, color = LioColors.TextMuted)
                        }
                        Spacer(Modifier.height(LioSpacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                            OutlinedButton(
                                onClick = { onSelectLog("pm2:${p.name}:out") },
                                shape = LioShapes.chip,
                                border = BorderStroke(1.dp, LioColors.Border),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) { Text("Stdout", fontSize = 11.sp, color = LioColors.Cyan) }
                            OutlinedButton(
                                onClick = { onSelectLog("pm2:${p.name}:err") },
                                shape = LioShapes.chip,
                                border = BorderStroke(1.dp, LioColors.Border),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) { Text("Stderr", fontSize = 11.sp, color = LioColors.Rose) }
                            if (p.name != "vps-monitor") {
                                OutlinedButton(
                                    onClick = { confirmRestartName = p.name },
                                    shape = LioShapes.chip,
                                    border = BorderStroke(1.dp, LioColors.Amber.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) { Text("Restart", fontSize = 11.sp, color = LioColors.Amber) }
                            }
                        }
                    }
                }
            }
        }
    }
}
