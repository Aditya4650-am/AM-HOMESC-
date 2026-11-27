package com.homescapestool.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.engine.Catalog
import com.homescapestool.app.engine.Field
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.AssetImage
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.components.StatCard
import com.homescapestool.app.ui.theme.Palette

/** Real game art per field — the same icons the desktop tool shows. */
internal fun iconForField(path: String): String? = when {
    path == "Properties.coins" -> "ui/coin-tile.png"
    path.contains("Stars") -> "ui/star-tile.png"
    path == "Properties.level" -> "ui/crown.png"
    path == "Properties.LID_Lvl" -> "ui/nav-stats.png"
    path == "Properties.avatarId" -> "ui/nav-styles.png"
    path.contains("BombAndLine") -> "boosters/game-bombline.png"
    path.contains("Lightning") -> "boosters/game-ball.png"
    path.contains("MultiplyFish") -> "boosters/game-plane.png"
    path.contains("Hammer") -> "boosters/pack-hammer.webp"
    path.contains("HorizontalLine") -> "boosters/pack-broom.webp"
    path.contains("VerticalLine") -> "boosters/pack-kettlebell.webp"
    path.contains("Reshuffle") -> "boosters/pack-fan.webp"
    path.contains("Swap") -> "boosters/pack-glove.webp"
    else -> null
}

private fun emojiForField(path: String): String = when {
    path == "Properties.lives.current" -> "❤"
    path == "Properties.name" -> "👤"
    path == "Properties.firstPlayTime" -> "📅"
    else -> "•"
}

private fun accentForField(path: String) = when {
    path == "Properties.coins" -> Palette.Gold
    path.contains("Stars") -> Palette.Teal
    path == "Properties.level" -> Palette.Violet
    path.contains("Lives") -> Palette.Ok
    else -> Palette.Muted
}

@Composable
fun EditorScreen(
    state: UiState,
    onStage: (String, Any?) -> Unit,
    onApplyPush: () -> Unit,
    onClear: () -> Unit,
    onLoad: () -> Unit,
) {
    val save = state.save
    var editing by remember { mutableStateOf<Field?>(null) }

    if (save == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            ScreenHeader("All stats", "Connect first")
            Spacer(Modifier.height(24.dp))
            GlassCard {
                Text("No save loaded yet.", style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Every value shown here is read live from SaveGame.db through root — nothing is guessed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(16.dp))
                GradientButton("Connect to the game", onLoad, loading = state.saveLoading)
            }
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        ScreenHeader(
            "All stats",
            if (state.dirty) "${state.pending.size} staged · push to apply" else "Tap any stat to edit it",
        ) {
            if (state.dirty) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.Close, "Discard staged", tint = Palette.Muted)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (state.dirty) {
            GradientButton(
                text = if (state.busy) (state.busyLabel.ifBlank { "Working…" }) else "Apply & Push",
                onClick = onApplyPush,
                enabled = !state.busy,
                loading = state.busy,
                icon = Icons.Rounded.CheckCircle,
            )
            Spacer(Modifier.height(16.dp))
        }

        for (group in Catalog.groups) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (group.id) {
                    "boosters" -> AssetImage("boosters/pack-hammer.webp", Modifier.size(18.dp))
                    "profile" -> AssetImage("ui/nav-frames.png", Modifier.size(18.dp))
                    else -> AssetImage("ui/nav-stats.png", Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                SectionLabel(group.label)
            }
            Spacer(Modifier.height(8.dp))

            for (row in group.fields.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (field in row) {
                        val staged = state.pending.containsKey(field.path)
                        val shown = state.pending[field.path] ?: save.values[field.path]
                        StatCard(
                            label = field.label,
                            value = shown?.toString() ?: "—",
                            sub = field.path,
                            accent = accentForField(field.path),
                            staged = staged,
                            iconPath = iconForField(field.path),
                            emoji = emojiForField(field.path),
                            onClick = { editing = field },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
        }

        if (save.integrity.r1Present || save.integrity.r4Present) {
            Banner(
                "R1/R4 mirrors are re-derived automatically on every push " +
                    "(C=${save.integrity.expectedR1}, V=${save.integrity.expectedR4}).",
                Palette.Teal,
            )
            Spacer(Modifier.height(20.dp))
        }
    }

    val field = editing
    if (field != null) {
        val existing = state.pending[field.path] ?: save.values[field.path]
        var text by remember(field.path) { mutableStateOf(existing?.toString() ?: "") }
        val isText = field.control == Field.Control.TEXT

        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = Palette.Surface,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Muted,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val icon = iconForField(field.path)
                    if (icon != null) {
                        AssetImage(icon, Modifier.size(26.dp))
                    } else {
                        Text(emojiForField(field.path), fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(field.label)
                }
            },
            text = {
                Column {
                    Text(field.path, style = MaterialTheme.typography.bodySmall, color = Palette.Dim)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isText) KeyboardType.Text else KeyboardType.Number
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Palette.Gold,
                            unfocusedBorderColor = Palette.Stroke,
                            focusedTextColor = Palette.Text,
                            unfocusedTextColor = Palette.Text,
                            cursorColor = Palette.Gold,
                        ),
                    )
                    if (field.hint.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(field.hint, style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
                    }
                    if (field.warning.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Banner(field.warning, Palette.Warn)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value: Any? = if (isText) text else text.trim().toLongOrNull()
                    if (isText || text.trim().toLongOrNull() != null) {
                        onStage(field.path, value)
                        editing = null
                    }
                }) {
                    Text("Stage", color = Palette.Gold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text("Cancel", color = Palette.Muted)
                }
            },
        )
    }
}
