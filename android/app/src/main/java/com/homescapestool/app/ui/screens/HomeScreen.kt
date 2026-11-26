package com.homescapestool.app.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.R
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GhostButton
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.components.StatTile
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.theme.Palette

@Composable
fun HomeScreen(
    state: UiState,
    onRefresh: () -> Unit,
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
            subtitle = if (save != null) "Connected game · ${save.playerName.ifBlank { "Unknown player" }}"
            else "Load your game to begin",
        ) {
            GhostButton(
                text = "Refresh",
                onClick = onRefresh,
                icon = Icons.Rounded.Refresh,
            )
        }

        Spacer(Modifier.height(16.dp))

        // ------------------------------------------------ account hero -----
        GlassCard(accent = Palette.Gold) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .background(Palette.Gold.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (save != null) save.playerName.ifBlank { "Player" } else "No save loaded",
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.Text,
                    )
                    Text(
                        if (save != null) "Level ${save.values["Properties.level"]?.toString() ?: "—"}"
                        else "Press Load game",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Muted,
                    )
                }
                StatusPill(
                    text = if (save != null) "LIVE" else "IDLE",
                    color = if (save != null) Palette.Ok else Palette.Muted,
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Coins",
                    value = save?.values?.get("Properties.coins")?.toString() ?: "—",
                    accent = Palette.Gold,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "Stars",
                    value = starBalance(save),
                    accent = Palette.Teal,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Match-3",
                    value = save?.values?.get("Properties.LID_Lvl")?.toString() ?: "—",
                    accent = Palette.Violet,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "Lives",
                    value = save?.values?.get("Properties.lives.current")?.toString() ?: "—",
                    accent = Palette.Ok,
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
                            absent -> "No R1/R4 mirrors on this save — nothing to re-derive"
                            ok -> "Integrity mirrors in sync (R1/R4)"
                            else -> "Mirrors will be re-derived on push (R1/R4)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tone,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ------------------------------------------------------ device -----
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
            Text(
                device?.model ?: "Unknown device",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Text,
            )
            Text(
                "Android ${device?.android ?: "?"}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    "ROOT ${if (device?.rooted == true) "ON" else "OFF"}",
                    if (device?.rooted == true) Palette.Ok else Palette.Err,
                )
                StatusPill(
                    if (device?.gameInstalled == true) "GAME FOUND" else "NO GAME",
                    if (device?.gameInstalled == true) Palette.Ok else Palette.Err,
                )
                StatusPill(
                    if (device?.gameRunning == true) "RUNNING" else "STOPPED",
                    if (device?.gameRunning == true) Palette.Teal else Palette.Muted,
                )
            }
            if (device?.rooted == false) {
                Spacer(Modifier.height(12.dp))
                Banner(
                    "Root is required. Enable root in this emulator / VPhoneOS settings, then press Refresh.",
                    Palette.Err,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ----------------------------------------------------- actions -----
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                text = if (state.saveLoading) "Reading…" else "Load game",
                onClick = onLoad,
                icon = Icons.Rounded.Download,
                enabled = !state.saveLoading,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Backup",
                onClick = onBackup,
                icon = Icons.Rounded.Save,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                text = if (device?.gameRunning == true) "Stop game" else "Open game",
                onClick = { onToggleGame(device?.gameRunning != true) },
                icon = if (device?.gameRunning == true) Icons.Rounded.PowerSettingsNew else Icons.Rounded.OpenInNew,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Edit fields",
                onClick = onOpenEditor,
                icon = Icons.Rounded.Bolt,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(18.dp))

        if (state.dirty) {
            GlassCard(accent = Palette.Gold) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Upload, null, tint = Palette.Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${state.pending.size} change${if (state.pending.size == 1) "" else "s"} staged",
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Gold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Push writes the save, re-derives the R1/R4 mirrors, backs up the current " +
                        "file and relaunches the game.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = if (state.busy) (state.busyLabel.ifBlank { "Working…" }) else "Apply & Push",
                    onClick = onApplyPush,
                    enabled = !state.busy,
                    loading = state.busy,
                    icon = Icons.Rounded.Upload,
                )
            }
        } else {
            GradientButton(
                text = "Load game save",
                onClick = onLoad,
                enabled = !state.saveLoading,
                loading = state.saveLoading,
                icon = Icons.Rounded.Download,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Modifier.modulusWeight(): Modifier = this.fillMaxWidth(0.42f)

private fun starBalance(save: com.homescapestool.app.ui.LoadedSave?): String {
    if (save == null) return "—"
    val earned = (save.values["Properties.earnedStars"] as? Long) ?: 0L
    val spent = (save.values["Properties.spentStars"] as? Long) ?: 0L
    val u32 = ((earned % 4_294_967_296L) + 4_294_967_296L) % 4_294_967_296L
    return (u32 - spent).toString()
}
