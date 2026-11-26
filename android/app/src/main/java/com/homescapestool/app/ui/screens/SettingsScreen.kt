package com.homescapestool.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GhostButton
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.theme.Palette

@Composable
fun SettingsScreen(
    state: UiState,
    deviceId: String,
    serverUrl: String,
    onSaveServer: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var url by remember(serverUrl) { mutableStateOf(serverUrl) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenHeader("Settings", "Licence, server and device identity")

        Spacer(Modifier.height(16.dp))

        GlassCard(accent = Palette.Gold) {
            Row {
                SectionLabel("LICENCE")
                Spacer(Modifier.weight(1f))
                StatusPill(
                    state.snap?.status?.uppercase() ?: "—",
                    if (state.snap?.active == true) Palette.Ok else Palette.Err,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Pair2("Plan", state.snap?.plan?.uppercase() ?: "—")
                Pair2("Expiry", if (state.snap?.expiresAt == 0L) "Lifetime" else state.snap?.status ?: "—")
                Pair2("Devices", "${state.snap?.devices ?: 0}/${state.snap?.maxDevices ?: 0}")
            }
            Spacer(Modifier.height(14.dp))
            SelectionContainer {
                Text(
                    deviceId,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(accent = Palette.Teal) {
            SectionLabel("LICENCE SERVER")
            Spacer(Modifier.height(8.dp))
            Text(
                "The same backend the desktop EXE uses. Only change this if you were told to.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodySmall,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Palette.Teal,
                    unfocusedBorderColor = Palette.Stroke,
                    focusedTextColor = Palette.Text,
                    unfocusedTextColor = Palette.Text,
                ),
            )
            Spacer(Modifier.height(10.dp))
            GhostButton("Save server", { onSaveServer(url) }, icon = Icons.Rounded.Save)
        }

        Spacer(Modifier.height(16.dp))

        GhostButton("Sign out", onLogout, icon = Icons.Rounded.Logout)

        Spacer(Modifier.height(20.dp))

        Banner(
            "HOMESCAPES TOOL · Android Edition 1.0.0 · native Kotlin port of the PC tool. " +
                "Root is used only to read and write the game's own save file on this device.",
            Palette.Muted,
        )

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Pair2(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Palette.Dim)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Palette.Text,
        )
    }
}
