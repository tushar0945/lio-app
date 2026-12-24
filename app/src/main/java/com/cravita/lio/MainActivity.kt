package com.cravita.lio

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cravita.lio.domain.model.ConnectionState
import com.cravita.lio.domain.model.UiState
import com.cravita.lio.ui.LioViewModel
import com.cravita.lio.ui.components.LivePulseDot
import com.cravita.lio.ui.components.StatusPill
import com.cravita.lio.ui.screens.*
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(0xFF0F1420.toInt())
        )
        LioFirebaseService.ensureChannel(this)
        setContent {
            LioTheme {
                LioApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LioApp(vm: LioViewModel = viewModel()) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isConfigured by vm.isConfigured.collectAsState()
    val connState by vm.connectionState.collectAsState()
    val snapshotState by vm.snapshotState.collectAsState()
    val historyState by vm.historyState.collectAsState()
    val selectedRange by vm.selectedRange.collectAsState()
    val logsState by vm.logsState.collectAsState()
    val alertsState by vm.alertsState.collectAsState()
    val fcmStatus by vm.fcmStatus.collectAsState()
    val actionMessage by vm.actionMessage.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var selectedLogId by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onForeground() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onBackground() }

    if (!isConfigured) {
        val creds = vm.getCredentials()
        SetupScreen(
            initialUrl = creds.url,
            initialUser = creds.username,
            onConnect = { url, user, pass, onDone ->
                vm.validateAndConnect(url, user, pass, onDone)
            }
        )
        return
    }

    if (showSettings) {
        SettingsSheet(
            initialCreds = vm.getCredentials(),
            onDismiss = { showSettings = false },
            onSaveCredentials = vm::validateAndConnect,
            onLogout = vm::logout
        )
    }

    val statusText = when (val st = connState) {
        is ConnectionState.Streaming -> "LIVE"
        is ConnectionState.Connecting -> "CONNECTING"
        is ConnectionState.Backoff -> "RETRY ${st.nextRetrySec}s"
        is ConnectionState.AuthError -> "AUTH ERR"
        is ConnectionState.Disconnected -> "PAUSED"
    }
    val statusColor = when (connState) {
        is ConnectionState.Streaming -> LioColors.Emerald
        is ConnectionState.Connecting, is ConnectionState.Backoff -> LioColors.Amber
        else -> LioColors.Rose
    }

    Scaffold(
        containerColor = LioColors.Bg,
        topBar = {
            Column(Modifier.background(LioColors.Surface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = LioColors.Surface),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LivePulseDot(connState)
                            Spacer(Modifier.width(10.dp))
                            Text("Lio", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = LioColors.TextPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Monitor", fontWeight = FontWeight.Normal, fontSize = 18.sp, color = LioColors.TextSecondary)
                        }
                    },
                    actions = {
                        StatusPill(text = statusText, color = statusColor)
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = LioColors.TextSecondary)
                        }
                    }
                )
                HorizontalDivider(color = LioColors.Border)
            }
        },
        bottomBar = {
            LioBottomBar(
                selectedTab = tab,
                onSelect = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    tab = it
                    vm.clearActionMessage()
                }
            )
        }
    ) { pad ->
        Box(
            Modifier
                .padding(pad)
                .consumeWindowInsets(pad)
                .imePadding()
                .fillMaxSize()
        ) {
            val snap = (snapshotState as? UiState.Success)?.data
            Crossfade(targetState = tab, label = "tab") { currentTab ->
                when (currentTab) {
                    0 -> OverviewScreen(
                        snapshotState = snapshotState,
                        historyState = historyState,
                        selectedRange = selectedRange,
                        onRangeChange = vm::selectRange,
                        onRetry = vm::reconnect
                    )
                    1 -> TrafficScreen(snap?.traffic)
                    2 -> ServicesScreen(
                        pm2 = snap?.pm2.orEmpty(),
                        logsState = logsState,
                        selectedLogId = selectedLogId,
                        actionMessage = actionMessage,
                        onSelectLog = { selectedLogId = it },
                        onLoadLogs = vm::loadLogs,
                        onRestartService = vm::restartService
                    )
                    3 -> AlertsScreen(
                        alertsState = alertsState,
                        fcmStatus = fcmStatus,
                        actionMessage = actionMessage,
                        onRefreshAlerts = vm::loadAlerts,
                        onTestAlert = vm::sendTestAlert
                    )
                }
            }
        }
    }
}

@Composable
private fun LioBottomBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "Overview" to Icons.Default.Speed,
        "Traffic" to Icons.Default.Public,
        "Services" to Icons.Default.Dns,
        "Alerts" to Icons.Default.Notifications
    )
    Surface(color = LioColors.Surface) {
        Column {
            HorizontalDivider(color = LioColors.Border)
            Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, (label, icon) ->
                    val active = selectedTab == idx
                    val col = if (active) LioColors.Cyan else LioColors.TextMuted
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(idx) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier
                                .width(20.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (active) LioColors.Cyan else LioColors.Surface)
                        )
                        Spacer(Modifier.height(5.dp))
                        Icon(icon, contentDescription = label, tint = col, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            label,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = col
                        )
                    }
                }
            }
        }
    }
}
