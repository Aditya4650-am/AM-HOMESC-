package com.homescapestool.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GhostButton
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.theme.Palette

@Composable
fun SaveScreen(
    state: UiState,
    onLoad: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onApplyPush: () -> Unit,
    onToggleGame: (Boolean) -> Unit,
) {
    val save = state.save
    val device = state.device

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenHeader("Save", "Read, back up, write and restore SaveGame.db")

        Spacer(Modifier.height(16.dp))

        GlassCard(accent = Palette.Teal) {
            Row {
                SectionLabel("CONTAINER")
                Spacer(Modifier.weight(1f))
                StatusPill(
                    if (save == null) "NO SAVE" else if (save.codec.wasEncrypted) "XOR" else "JSON",
                    if (save == null) Palette.Muted else Palette.Teal,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    save == null -> "Load the save to inspect it."
                    save.codec.wasEncrypted -> "Per-install XOR container — key recovered from the file itself."
                    else -> "Plain JSON save."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                InfoPair("Size", if (save == null) "—" else "${save.raw.size / 1024} KB")
                InfoPair("Fields", if (save == null) "—" else save.save.index.members.size.toString())
                InfoPair("Player", save?.playerName?.ifBlank { "—" } ?: "—")
            }
            if (save?.codec?.warning != null) {
                Spacer(Modifier.height(12.dp))
                Banner(save.codec.warning!!, Palette.Warn)
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                "Reload",
                onLoad,
                Modifier.weight(1f),
                enabled = !state.saveLoading,
                icon = Icons.Rounded.Download,
            )
            GhostButton(
                "Backup now",
                onBackup,
                Modifier.weight(1f),
                enabled = !state.busy,
                icon = Icons.Rounded.Save,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                "Restore backup",
                onRestore,
                Modifier.weight(1f),
                enabled = !state.busy,
                icon = Icons.Rounded.Restore,
            )
            GhostButton(
                if (device?.gameRunning == true) "Stop game" else "Open game",
                { onToggleGame(device?.gameRunning != true) },
                Modifier.weight(1f),
                icon = Icons.Rounded.OpenInNew,
            )
        }

        Spacer(Modifier.height(18.dp))

        GlassCard(accent = Palette.Gold) {
            Text(
                "PUSH",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Dim,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.dirty) "${state.pending.size} field${if (state.pending.size == 1) "" else "s"} staged and ready."
                else "Nothing staged — open the editor to change values.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.dirty) Palette.Gold else Palette.Muted,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Every push stops the game, snapshots the pre-edit file to SaveGame.db.hcsbak, " +
                    "writes the new bytes, verifies the size, then relaunches.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Dim,
            )
            Spacer(Modifier.height(14.dp))
            GradientButton(
                text = if (state.busy) state.busyLabel.ifBlank { "Working…" } else "Apply & Push",
                onClick = onApplyPush,
                enabled = state.dirty && !state.busy,
                loading = state.busy,
                icon = Icons.Rounded.Upload,
            )
        }

        Spacer(Modifier.height(16.dp))
        Banner(
            "Restore always undoes the last push: the tool keeps its own .hcsbak on the device.",
            Palette.Teal,
        )

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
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
