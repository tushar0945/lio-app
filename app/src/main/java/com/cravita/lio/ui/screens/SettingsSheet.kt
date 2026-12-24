package com.cravita.lio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cravita.lio.domain.model.ServerCredentials
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    initialCreds: ServerCredentials,
    onDismiss: () -> Unit,
    onSaveCredentials: (url: String, user: String, pass: String, onDone: (String?) -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    var serverUrl by remember { mutableStateOf(initialCreds.url) }
    var username by remember { mutableStateOf(initialCreds.username) }
    var password by remember { mutableStateOf(initialCreds.password) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LioColors.Surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = LioColors.Border) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = LioSpacing.lg)
                .padding(bottom = LioSpacing.xl)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Server Settings", style = LioType.Title)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, null, tint = LioColors.TextSecondary)
                }
            }
            Text("Stored encrypted with Android Keystore.", style = LioType.MonoSmall, color = LioColors.TextMuted)
            Spacer(Modifier.height(LioSpacing.md))

            OutlinedTextField(
                value = serverUrl, onValueChange = { serverUrl = it; error = null },
                label = { Text("Server URL") }, singleLine = true, shape = LioShapes.input, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(LioSpacing.sm))
            OutlinedTextField(
                value = username, onValueChange = { username = it; error = null },
                label = { Text("Username") }, singleLine = true, shape = LioShapes.input, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(LioSpacing.sm))
            OutlinedTextField(
                value = password, onValueChange = { password = it; error = null },
                label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                shape = LioShapes.input, modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Spacer(Modifier.height(LioSpacing.xs))
                Text(it, style = LioType.MonoSmall, color = LioColors.Rose)
            }
            Spacer(Modifier.height(LioSpacing.lg))
            Button(
                enabled = !saving,
                shape = LioShapes.button,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                onClick = {
                    saving = true
                    onSaveCredentials(serverUrl, username, password) { err ->
                        saving = false
                        if (err == null) onDismiss() else error = err
                    }
                }
            ) {
                Text(if (saving) "Verifying..." else "Save & Reconnect", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(LioSpacing.sm))
            OutlinedButton(
                onClick = { onDismiss(); onLogout() },
                shape = LioShapes.button,
                border = BorderStroke(1.dp, LioColors.Rose.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Disconnect & Clear Credentials", color = LioColors.Rose)
            }
        }
    }
}
