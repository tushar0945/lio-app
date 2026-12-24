package com.cravita.lio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cravita.lio.ui.components.LioSurfaceCard
import com.cravita.lio.ui.theme.LioColors
import com.cravita.lio.ui.theme.LioShapes
import com.cravita.lio.ui.theme.LioSpacing
import com.cravita.lio.ui.theme.LioType

@Composable
fun SetupScreen(
    initialUrl: String,
    initialUser: String,
    onConnect: (url: String, user: String, pass: String, onDone: (String?) -> Unit) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl.ifBlank { "https://lio.cravitaindia.com" }) }
    var user by remember { mutableStateOf(initialUser) }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(LioSpacing.lg),
        contentAlignment = Alignment.Center
    ) {
        LioSurfaceCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(LioSpacing.lg)) {
            Text("CONNECT TO LIO MONITOR", style = LioType.LabelCaps)
            Spacer(Modifier.height(LioSpacing.xs))
            Text("Server Credentials", style = LioType.Title)
            Spacer(Modifier.height(LioSpacing.xs))
            Text(
                "Credentials are stored encrypted in Android Keystore.",
                style = LioType.MonoSmall,
                color = LioColors.TextSecondary
            )
            Spacer(Modifier.height(LioSpacing.lg))

            OutlinedTextField(
                value = url,
                onValueChange = { url = it; error = null },
                label = { Text("Server URL (https://...)") },
                singleLine = true,
                shape = LioShapes.input,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(LioSpacing.sm))
            OutlinedTextField(
                value = user,
                onValueChange = { user = it; error = null },
                label = { Text("Username") },
                singleLine = true,
                shape = LioShapes.input,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(LioSpacing.sm))
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it; error = null },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = LioShapes.input,
                modifier = Modifier.fillMaxWidth()
            )

            error?.let {
                Spacer(Modifier.height(LioSpacing.sm))
                Text(it, style = LioType.MonoSmall, color = LioColors.Rose)
            }

            Spacer(Modifier.height(LioSpacing.lg))
            Button(
                enabled = !loading,
                shape = LioShapes.button,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                onClick = {
                    loading = true
                    error = null
                    onConnect(url, user, pass) { err ->
                        loading = false
                        error = err
                    }
                }
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LioColors.Bg)
                } else {
                    Text("Verify & Connect", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
