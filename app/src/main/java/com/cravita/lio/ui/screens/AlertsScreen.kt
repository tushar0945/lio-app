package com.cravita.lio.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cravita.lio.domain.model.AlertItem
import com.cravita.lio.domain.model.ServerCredentials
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
    initialCreds: ServerCredentials,
    actionMessage: String?,
    onRefreshAlerts: () -> Unit,
    onTestAlert: () -> Unit,
    onSaveCredentials: (url: String, user: String, pass: String, onDone: (String?) -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    val ctx = LocalContext.current
    var serverUrl by remember { mutableStateOf(initialCreds.url) }
    var username by remember { mutableStateOf(initialCreds.username) }
    var password by remember { mutableStateOf(initialCreds.password) }
    var formError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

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
                    Text("You won't receive server alerts when Lio is closed.", style = LioType.Body, color = LioColors.TextSecondary)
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
                    Text("PUSH NOTIFICATIONS & SERVER", style = LioType.LabelCaps)
                    StatusPill(
                        text = if (fcmStatus.contains("Registered")) "FCM Active" else "Setup Needed",
                        color = if (fcmStatus.contains("Registered")) LioColors.Emerald else LioColors.Amber
                    )
                }
                Spacer(Modifier.height(LioSpacing.xs))
                Text(fcmStatus, style = LioType.MonoSmall, color = LioColors.TextSecondary)
                Spacer(Modifier.height(LioSpacing.md))

                OutlinedTextField(
                    value = serverUrl, onValueChange = { serverUrl = it; formError = null },
                    label = { Text("Server URL") }, singleLine = true, shape = LioShapes.input, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(LioSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                    OutlinedTextField(
                        value = username, onValueChange = { username = it; formError = null },
                        label = { Text("User") }, singleLine = true, shape = LioShapes.input, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = password, onValueChange = { password = it; formError = null },
                        label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        shape = LioShapes.input, modifier = Modifier.weight(1f)
                    )
                }
                formError?.let {
                    Spacer(Modifier.height(LioSpacing.xs))
                    Text(it, style = LioType.MonoSmall, color = LioColors.Rose)
                }
                actionMessage?.let {
                    Spacer(Modifier.height(LioSpacing.xs))
                    Text(it, style = LioType.MonoSmall, color = LioColors.Emerald)
                }
                Spacer(Modifier.height(LioSpacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(LioSpacing.sm)) {
                    Button(
                        enabled = !saving,
                        shape = LioShapes.button,
                        onClick = {
                            saving = true
                            onSaveCredentials(serverUrl, username, password) { err ->
                                saving = false
                                formError = err
                            }
                        }
                    ) { Text(if (saving) "Verifying..." else "Save & Reconnect") }
                    OutlinedButton(
                        onClick = onTestAlert,
                        shape = LioShapes.button,
                        border = BorderStroke(1.dp, LioColors.Border)
                    ) { Text("Test Alert") }
                    TextButton(onClick = onLogout) { Text("Logout", color = LioColors.Rose) }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ALERT TIMELINE", style = LioType.LabelCaps)
                IconButton(onClick = onRefreshAlerts) {
                    Icon(Icons.Default.Refresh, null, tint = LioColors.Cyan)
                }
            }
        }

        when (alertsState) {
            is UiState.Loading -> item { LioLoadingState("Loading alerts...") }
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
                            StatusPill(a.type, pillColor)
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
