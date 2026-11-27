package com.homescapestool.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.ui.LogEntry
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.theme.Palette

/**
 * iOS-style console: a dark translucent terminal with traffic lights, a
 * monospace feed and a blinking cursor. Newest operation first, exactly the
 * order the tool performs them.
 */
@Composable
fun ConsoleScreen(state: UiState, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(8.dp))
        FeatureHeader("Console", "Everything the tool does, in order", onBack)
        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxSize().padding(bottom = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF00A0C11),
            border = androidx.compose.foundation.BorderStroke(1.dp, Palette.Stroke),
        ) {
            Column(Modifier.fillMaxSize()) {
                // window chrome
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141821))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Dot(Color(0xFFFF5F57))
                    Dot(Color(0xFFFEBC2E))
                    Dot(Color(0xFF28C840))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "homescapes-tool — console",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        ),
                        color = Palette.Muted,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${state.logs.size} lines",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Palette.Dim,
                    )
                }

                if (state.logs.isEmpty()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "$ homescapes-tool --ready",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = Palette.Ok,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "// connect to the game to start the session",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = Palette.Dim,
                        )
                        Spacer(Modifier.height(10.dp))
                        Cursor()
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        items(state.logs) { entry -> ConsoleLine(entry) }
                        item {
                            Spacer(Modifier.height(4.dp))
                            Cursor()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.padding(end = 5.dp).size(9.dp).clip(CircleShape).background(color))
}

@Composable
private fun Cursor() {
    val transition = rememberInfiniteTransition(label = "cursor")
    val alpha by transition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "alpha",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = Palette.Ok,
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .width(7.dp)
                .height(13.dp)
                .background(Palette.Teal.copy(alpha = alpha), RoundedCornerShape(2.dp)),
        )
    }
}

@Composable
private fun ConsoleLine(entry: LogEntry) {
    val tone = when (entry.level) {
        LogEntry.Level.OK -> Palette.Ok
        LogEntry.Level.WARN -> Palette.Warn
        LogEntry.Level.ERR -> Palette.Err
        LogEntry.Level.INFO -> Palette.Teal
    }
    val tag = when (entry.level) {
        LogEntry.Level.OK -> " ok "
        LogEntry.Level.WARN -> "warn"
        LogEntry.Level.ERR -> "fail"
        LogEntry.Level.INFO -> "info"
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(
            entry.time,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
            color = Palette.Dim,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            tag,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = tone,
            modifier = Modifier
                .background(tone.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Palette.Text,
            )
            if (entry.detail.isNotBlank()) {
                Text(
                    entry.detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                    color = Palette.Muted,
                )
            }
        }
    }
}
