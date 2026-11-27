package com.homescapestool.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.engine.Cards
import com.homescapestool.app.engine.Friends
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.AssetImage
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.theme.Palette

/** Set palette — 15 distinct, premium accents (one per card set). */
private val SET_COLORS = listOf(
    Color(0xFFFFC24B), Color(0xFF4EE1C1), Color(0xFF8C7BFF), Color(0xFFFF8A65),
    Color(0xFF64B5F6), Color(0xFFF06292), Color(0xFFBA68C8), Color(0xFF4DB6AC),
    Color(0xFFFFD54F), Color(0xFFAED581), Color(0xFF4FC3F7), Color(0xFFFF8A80),
    Color(0xFF9575CD), Color(0xFF4DD0E1), Color(0xFFFFB74D),
)

private fun setColor(num: Int): Color = SET_COLORS[(Cards.setOfCard(num) - 1) % SET_COLORS.size]

@Composable
fun CardsScreenPremium(
    state: UiState,
    onBack: () -> Unit,
    onSendAlbum: (List<Int>, Int) -> Unit,
    onSendFriends: (List<String>, List<Int>) -> Unit,
) {
    val album = state.save?.cards
    val friends = state.save?.friends ?: emptyList()
    var mode by remember { mutableStateOf(0) } // 0 = album, 1 = friends
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var pickedFriends by remember { mutableStateOf<Set<String>>(emptySet()) }
    var copies by remember { mutableIntStateOf(1) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            FeatureHeader("Cards", "Send to the album or to friends", onBack)
            Spacer(Modifier.height(10.dp))

            // ------------------------------------------------ mode switch --
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModePill("My album", mode == 0) { mode = 0 }
                ModePill("Send to friends", mode == 1) { mode = 1 }
            }

            Spacer(Modifier.height(10.dp))

            GlassCard(accent = if (mode == 0) Palette.Violet else Palette.Teal) {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    MiniStat("Owned", "${album?.uniqueOwned ?: 0}/${Cards.COUNT}")
                    MiniStat("Cards", selected.size.toString())
                    if (mode == 1) MiniStat("Friends", pickedFriends.size.toString())
                    Spacer(Modifier.weight(1f))
                    AssetImage("ui/nav-cards.png", Modifier.size(30.dp))
                }
                if (mode == 0) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Copies", style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
                        Spacer(Modifier.width(8.dp))
                        for (n in 1..Cards.STOCK_CAP) {
                            Surface(
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { copies = n },
                                shape = CircleShape,
                                color = if (copies == n) Palette.Violet else Palette.SurfaceHi,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "$n",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (copies == n) Palette.Bg else Palette.Text,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            selected = if (selected.isEmpty()) (1..Cards.COUNT).toSet() else emptySet()
                        }) { Text(if (selected.isEmpty()) "Select all" else "Clear", color = Palette.Gold, fontSize = 12.sp) }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.People, null, tint = Palette.Teal, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (friends.isEmpty()) "No friends in this save" else "${friends.size} friends from the live save",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (friends.isEmpty()) Palette.Warn else Palette.Muted,
                        )
                        Spacer(Modifier.weight(1f))
                        if (friends.isNotEmpty()) {
                            TextButton(onClick = {
                                pickedFriends = if (pickedFriends.size == friends.size) emptySet()
                                else friends.map { it.id }.toSet()
                            }) {
                                Text(
                                    if (pickedFriends.size == friends.size) "Clear" else "All",
                                    color = Palette.Gold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (mode == 1) {
            // ------------------------------------------------- friends ----
            Column(
                Modifier
                    .heightIn(max = 190.dp)
                    .padding(horizontal = 18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (friends.isEmpty()) {
                    Banner(
                        "Friends come from the game's own friends list. Open Homescapes, visit " +
                            "the friends tab once, then Connect again.",
                        Palette.Warn,
                    )
                }
                for (f in friends) {
                    FriendRow(
                        friend = f,
                        checked = f.id in pickedFriends,
                        onToggle = {
                            pickedFriends = if (f.id in pickedFriends) pickedFriends - f.id
                            else pickedFriends + f.id
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // ------------------------------------------------------- grid ----
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items((1..Cards.COUNT).toList()) { num ->
                val owned = album?.byNum?.containsKey(num) == true
                val sel = num in selected
                val accent = setColor(num)
                Surface(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selected = if (sel) selected - num else selected + num },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) accent.copy(alpha = 0.22f) else Palette.Surface.copy(alpha = 0.62f),
                    border = BorderStroke(
                        if (sel) 1.5.dp else 1.dp,
                        when {
                            sel -> accent
                            owned -> accent.copy(alpha = 0.35f)
                            else -> Palette.Stroke
                        },
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$num",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                color = if (sel) accent else if (owned) Palette.Text else Palette.Dim,
                            )
                            Box(
                                Modifier
                                    .width(14.dp)
                                    .height(2.dp)
                                    .background(accent.copy(alpha = if (owned || sel) 0.9f else 0.25f), RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            if (state.sending) {
                LinearProgressIndicator(
                    progress = {
                        if (state.sendTotal == 0) 0f else state.sendDone.toFloat() / state.sendTotal
                    },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Palette.Teal,
                    trackColor = Palette.SurfaceHi,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    state.sendProgress.ifBlank { "Sending…" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(8.dp))
            } else if (state.sendProgress.isNotBlank()) {
                Text(
                    state.sendProgress,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Teal,
                )
                Spacer(Modifier.height(8.dp))
            }

            if (mode == 0) {
                GradientButton(
                    text = if (state.busy) state.busyLabel.ifBlank { "Sending…" }
                    else "Send ${selected.size} card${if (selected.size == 1) "" else "s"} to album",
                    onClick = { onSendAlbum(selected.toList(), copies) },
                    enabled = selected.isNotEmpty() && !state.busy,
                    loading = state.busy,
                    icon = Icons.Rounded.Check,
                    colors = listOf(Palette.Violet, Color(0xFF6C5CE7)),
                )
            } else {
                GradientButton(
                    text = when {
                        state.sending -> "Sending… ${state.sendDone}/${state.sendTotal}"
                        else -> "Send ${selected.size} card${if (selected.size == 1) "" else "s"} " +
                            "to ${pickedFriends.size} friend${if (pickedFriends.size == 1) "" else "s"}"
                    },
                    onClick = { onSendFriends(pickedFriends.toList(), selected.toList()) },
                    enabled = selected.isNotEmpty() && pickedFriends.isNotEmpty() && !state.sending,
                    loading = state.sending,
                    icon = Icons.Rounded.People,
                    colors = listOf(Palette.Teal, Color(0xFF2BB99B)),
                )
            }

            if (mode == 1 && state.sendReport.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .heightIn(max = 90.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    for (line in state.sendReport.takeLast(10)) {
                        Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = Palette.Warn)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) Palette.Gold.copy(alpha = 0.16f) else Palette.SurfaceHi,
        border = BorderStroke(1.dp, if (active) Palette.Gold.copy(alpha = 0.7f) else Palette.Stroke),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) Palette.Gold else Palette.Muted,
        )
    }
}

@Composable
private fun FriendRow(friend: Friends.Friend, checked: Boolean, onToggle: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onToggle),
        shape = RoundedCornerShape(14.dp),
        color = if (checked) Palette.Teal.copy(alpha = 0.10f) else Palette.SurfaceHi.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (checked) Palette.Teal.copy(alpha = 0.5f) else Palette.Stroke),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(
                        Brush.linearGradient(listOf(Palette.Violet, Palette.Teal)),
                        RoundedCornerShape(8.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    (friend.name ?: friend.id).take(1).uppercase(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = Palette.Bg,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    friend.name ?: friend.id,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                    color = Palette.Text,
                    maxLines = 1,
                )
                Text(
                    buildString {
                        friend.level?.let { append("level $it · ") }
                        append(friend.id)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Palette.Dim,
                    maxLines = 1,
                )
            }
            Box(
                Modifier
                    .size(22.dp)
                    .background(if (checked) Palette.Teal else Color.Transparent, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) Icon(Icons.Rounded.Check, null, tint = Palette.Bg, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        SectionLabel(label)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
    }
}
