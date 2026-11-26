package com.homescapestool.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Upload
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
import com.homescapestool.app.engine.Catalog
import com.homescapestool.app.engine.Field
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.FieldRow
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.theme.Palette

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
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            ScreenHeader("Field editor", "Load the game save first")
            Spacer(Modifier.height(24.dp))
            GlassCard {
                Text(
                    "No save loaded yet.",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "The editor reads the live SaveGame.db through root, so every value you " +
                        "see is the account's real number.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(16.dp))
                GradientButton("Load game save", onClick = onLoad, loading = state.saveLoading)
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
            "Field editor",
            if (state.dirty) "${state.pending.size} staged · push to apply"
            else "Tap a field to change it",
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
                icon = Icons.Rounded.Upload,
            )
            Spacer(Modifier.height(14.dp))
        }

        for (group in Catalog.groups) {
            SectionLabel(group.label)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (field in group.fields) {
                    val staged = state.pending.containsKey(field.path)
                    val current = state.pending[field.path]
                        ?: save.values[field.path]
                        ?: if (save.save.has(field.path)) "" else "—"
                    FieldRow(
                        label = field.label,
                        path = field.path,
                        value = current.toString(),
                        staged = staged,
                        onClick = { editing = field },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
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
            title = { Text(field.label) },
            text = {
                Column {
                    Text(
                        field.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Dim,
                    )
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
                    if (isText) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Set empty to stage the value as an empty string.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Dim,
                        )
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
