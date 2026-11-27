package com.homescapestool.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.homescapestool.app.ui.LogEntry
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.ScreenHeader
import com.homescapestool.app.ui.theme.Palette

@Composable
fun LogsScreen(state: UiState, onBack: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        if (onBack != null) {
            FeatureHeader("Activity log", "Every operation this session, newest first", onBack)
        } else {
            ScreenHeader("Activity log", "Every operation this session, newest first")
        }
        Spacer(Modifier.height(16.dp))

        if (state.logs.isEmpty()) {
            Banner("Nothing yet. Load the save or push a change to see the log.", Palette.Muted)
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.logs) { entry -> LogRow(entry) }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val color = when (entry.level) {
        LogEntry.Level.OK -> Palette.Ok
        LogEntry.Level.WARN -> Palette.Warn
        LogEntry.Level.ERR -> Palette.Err
        LogEntry.Level.INFO -> Palette.Teal
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Palette.SurfaceHi.copy(alpha = 0.6f),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row {
                Text(
                    entry.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.Dim,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    entry.level.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Text,
            )
            if (entry.detail.isNotBlank()) {
                Text(
                    entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
            }
        }
    }
}
