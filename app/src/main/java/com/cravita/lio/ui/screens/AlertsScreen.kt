package com.cravita.lio.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cravita.lio.domain.model.AlertItem
import com.cravita.lio.domain.model.UiState
import com.cravita.lio.ui.components.*
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

@Composable
fun AlertsScreen(
    alertsState: UiState<List<AlertItem>>,
    fcmStatus: String,
    actionMessage: String?,
    onRefreshAlerts: () -> Unit,
    onTestAlert: () -> Unit
) {
    val ctx = LocalContext.current
    val notifGranted = remember {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) { onRefreshAlerts() }

    LazyColumn(
        contentPadding = PaddingValues(LioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LioSpacing.md)
    ) {
        if (!notifGranted) {
            item {
                LioSurfaceCard(Modifier.fillMaxWidth()) {
                    Text("NOTIFICATIONS DISABLED", style = LioType.LabelCaps, color = LioColors.Rose)
                    Spacer(Modifier.height(LioSpacing.xs))
                    Text("Enable notifications in Android Settings to receive alerts when Lio is closed.", style = LioType.Body, color = LioColors.TextSecondary)
                    Spacer(Modifier.height(LioSpacing.sm))
                    Button(
                        shape = LioShapes.button,
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            }
                            ctx.startActivity(intent)
                        }
                    ) { Text("Open Settings") }
                }
            }
        }

        item {
            LioSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("REAL-TIME PUSH ALERTS", style = LioType.LabelCaps)
                        Spacer(Modifier.height(2.dp))
                        Text(fcmStatus, style = LioType.MonoSmall, color = LioColors.TextSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (fcmStatus.contains("Registered")) "FCM Active" else "Local Only",
                            color = if (fcmStatus.contains("Registered")) LioColors.Emerald else LioColors.Amber
                        )
                    }
                }
                Spacer(Modifier.height(LioSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onTestAlert, shape = LioShapes.button) {
                        Text("Send Test Alert", fontSize = 12.sp)
                    }
                    IconButton(onClick = onRefreshAlerts) {
                        Icon(Icons.Default.Refresh, null, tint = LioColors.Cyan)
                    }
                }
                actionMessage?.let {
                    Spacer(Modifier.height(LioSpacing.xs))
                    Text(it, style = LioType.MonoSmall, color = LioColors.Emerald)
                }
            }
        }

        when (alertsState) {
            is UiState.Loading -> item { LioLoadingState("Loading alert timeline...") }
            is UiState.Error -> item { LioErrorState(alertsState.message, onRefreshAlerts) }
            is UiState.Empty -> item { LioEmptyState(alertsState.title, alertsState.subtitle) }
            is UiState.Success -> {
                items(alertsState.data, key = { it.id }) { a ->
                    val pillColor = when (a.type) {
                        "down", "api_error" -> LioColors.Rose
                        "slow_query", "restart" -> LioColors.Amber
                        else -> LioColors.Cyan
                    }
                    val agoSec = ((System.currentTimeMillis() - a.ts) / 1000L).coerceAtLeast(0L)
                    val ago = when {
                        agoSec < 60 -> "${agoSec}s ago"
                        agoSec < 3600 -> "${agoSec / 60}m ago"
                        else -> "${agoSec / 3600}h ago"
                    }
                    LioSurfaceCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(a.type.uppercase(), pillColor)
                            Text(ago, style = LioType.MonoSmall, color = LioColors.TextMuted)
                        }
                        Spacer(Modifier.height(LioSpacing.xs))
                        Text(a.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LioColors.TextPrimary)
                        Text(a.message, style = LioType.MonoSmall, color = LioColors.TextSecondary, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}
