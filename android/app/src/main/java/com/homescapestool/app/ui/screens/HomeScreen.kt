package com.homescapestool.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.ActionTile
import com.homescapestool.app.ui.components.AssetImage
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GhostButton
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.StatCard
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.theme.Palette

@Composable
fun HomeScreen(
    state: UiState,
    onConnect: () -> Unit,
    onLoad: () -> Unit,
    onBackup: () -> Unit,
    onToggleGame: (Boolean) -> Unit,
    onApplyPush: () -> Unit,
    onOpenEditor: () -> Unit,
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
        ScreenHeader(
            title = "Dashboard",
            subtitle = if (save != null) "Connected · ${save.playerName.ifBlank { "Unknown player" }}"
            else "Connect to read the live game",
        ) {
            StatusPill(
                when {
                    device?.rooted != true -> "NO ROOT"
                    save != null -> "LIVE"
                    else -> "READY"
                },
                when {
                    device?.rooted != true -> Palette.Err
                    save != null -> Palette.Ok
                    else -> Palette.Muted
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        // ------------------------------------------------------- hero -----
        GlassCard(accent = Palette.Gold) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .background(Palette.Gold.copy(alpha = 0.10f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AssetImage("ui/app-icon.png", Modifier.size(44.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        save?.playerName?.ifBlank { "Player" } ?: "No account loaded",
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.Text,
                    )
                    Text(
                        save?.let { "Level ${it.values["Properties.level"] ?: "—"} · ${it.friends.size} friends" }
                            ?: "Press Connect",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Muted,
                    )
                }
                AssetImage("ui/crown.png", Modifier.size(34.dp))
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    label = "Coins",
                    value = save?.values?.get("Properties.coins")?.toString() ?: "—",
                    sub = "Properties.coins",
                    accent = Palette.Gold,
                    staged = state.pending.containsKey("Properties.coins"),
                    iconPath = "ui/coin-tile.png",
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "Stars",
                    value = starBalance(save),
                    sub = "R4 balance",
                    accent = Palette.Teal,
                    staged = false,
                    iconPath = "ui/star-tile.png",
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    label = "Level",
                    value = save?.values?.get("Properties.level")?.toString() ?: "—",
                    sub = "profile level",
                    accent = Palette.Violet,
                    staged = state.pending.containsKey("Properties.level"),
                    iconPath = "ui/nav-stats.png",
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "Lives",
                    value = save?.values?.get("Properties.lives.current")?.toString() ?: "—",
                    sub = "current",
                    accent = Palette.Ok,
                    staged = state.pending.containsKey("Properties.lives.current"),
                    emoji = "❤",
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f),
                )
            }

            if (save != null) {
                Spacer(Modifier.height(14.dp))
                val integrity = save.integrity
                val absent = !integrity.r1Present && !integrity.r4Present
                val ok = integrity.r1InSync && integrity.r4InSync
                val tone = if (absent) Palette.Muted else if (ok) Palette.Ok else Palette.Warn
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (absent) Icons.Rounded.Info else if (ok) Icons.Rounded.CheckCircle
                        else Icons.Rounded.ErrorOutline,
                        null,
                        tint = tone,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            absent -> "No R1/R4 mirrors on this save"
                            ok -> "Integrity mirrors in sync"
                            else -> "Mirrors will be re-derived on push"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tone,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ---------------------------------------------------- actions -----
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(
                label = "Connect",
                caption = if (save != null) "Re-read the save" else "Root + read game",
                iconPath = "ui/nav-home.png",
                accent = Palette.Teal,
                loading = state.saveLoading,
                onClick = onConnect,
                modifier = Modifier.weight(1f),
            )
            ActionTile(
                label = "Save",
                caption = "Backup this exact save",
                iconPath = "ui/save-glyph.png",
                accent = Palette.Gold,
                enabled = !state.busy,
                onClick = onBackup,
                modifier = Modifier.weight(1f),
            )
            ActionTile(
                label = "Push",
                caption = if (state.dirty) "${state.pending.size} staged" else "Apply & write",
                iconPath = "ui/push-glyph.png",
                accent = Palette.Err,
                enabled = state.dirty && !state.busy,
                loading = state.busy,
                onClick = onApplyPush,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                text = if (device?.gameRunning == true) "Stop game" else "Open game",
                onClick = { onToggleGame(device?.gameRunning != true) },
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Memory,
            )
            GhostButton(
                text = "Edit all stats",
                onClick = onOpenEditor,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Info,
            )
        }

        Spacer(Modifier.height(16.dp))

        // ----------------------------------------------------- device -----
        GlassCard(accent = Palette.Teal) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, null, tint = Palette.Teal, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("DEVICE", style = MaterialTheme.typography.labelSmall, color = Palette.Dim)
                Spacer(Modifier.weight(1f))
                if (state.deviceLoading) {
                    Text("checking…", style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(device?.model ?: "Unknown device", style = MaterialTheme.typography.titleMedium, color = Palette.Text)
            Text("Android ${device?.android ?: "?"}", style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("ROOT ${if (device?.rooted == true) "ON" else "OFF"}", if (device?.rooted == true) Palette.Ok else Palette.Err)
                StatusPill(if (device?.gameInstalled == true) "GAME FOUND" else "NO GAME", if (device?.gameInstalled == true) Palette.Ok else Palette.Err)
                StatusPill(if (device?.gameRunning == true) "RUNNING" else "STOPPED", if (device?.gameRunning == true) Palette.Teal else Palette.Muted)
            }
            if (device?.rooted == false) {
                Spacer(Modifier.height(12.dp))
                Banner(
                    "Root is required. Enable root in this emulator / VPhoneOS settings, then press Connect.",
                    Palette.Err,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (state.dirty) {
            GlassCard(accent = Palette.Gold) {
                Text(
                    "${state.pending.size} change${if (state.pending.size == 1) "" else "s"} staged",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Push writes the save, re-derives R1/R4, backs up the current file and relaunches.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = if (state.busy) state.busyLabel.ifBlank { "Working…" } else "Apply & Push",
                    onClick = onApplyPush,
                    enabled = !state.busy,
                    loading = state.busy,
                    icon = Icons.Rounded.CheckCircle,
                )
            }
        } else if (save == null) {
            GradientButton(
                text = "Connect to the game",
                onClick = onConnect,
                enabled = !state.saveLoading,
                loading = state.saveLoading,
                icon = Icons.Rounded.Memory,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

private fun starBalance(save: com.homescapestool.app.ui.LoadedSave?): String {
    if (save == null) return "—"
    val earned = (save.values["Properties.earnedStars"] as? Long) ?: 0L
    val spent = (save.values["Properties.spentStars"] as? Long) ?: 0L
    val u32 = ((earned % 4_294_967_296L) + 4_294_967_296L) % 4_294_967_296L
    return (u32 - spent).toString()
}
