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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.engine.Cards
import com.homescapestool.app.engine.Cosmetics
import com.homescapestool.app.engine.CosmeticsData
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.AssetImage
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GhostButton
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.SectionLabel
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.theme.Palette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Feature(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val art: String,
) {
    CLONE("IGG Account Clone", "The whole home, one tap", Icons.Rounded.Home, Palette.Gold, "ui/nav-home.png"),
    CARDS("Cards", "Album · send to friends", Icons.Rounded.Style, Palette.Violet, "ui/nav-cards.png"),
    COSMETICS("Cosmetics", "Avatars, frames, styles, badges, titles", Icons.Rounded.Face, Palette.Teal, "ui/nav-frames.png"),
    SEASON("Season Pass", "MAX GP — max the season track", Icons.Rounded.WorkspacePremium, Palette.GoldDeep, "ui/nav-homepass.png"),
    OWNER("Owner Console", "Issue, list and revoke keys", Icons.Rounded.Key, Palette.Violet, "ui/gear.png"),
    LOGS("Console", "Everything the tool does", Icons.Rounded.Refresh, Palette.Muted, "ui/nav-stats.png"),
    FRESH("Fresh Start", "Remove the save, keep a backup", Icons.Rounded.DeleteForever, Palette.Err, "ui/nav-decor.png"),
}

@Composable
fun ToolsScreen(state: UiState, onOpen: (Feature) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Tools", style = MaterialTheme.typography.headlineMedium, color = Palette.Text)
        Text(
            "Every operation reads the live save, writes byte-surgically and backs it up first.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Muted,
        )
        if (state.save == null) {
            Spacer(Modifier.height(12.dp))
            Banner(
                "No save loaded — open Home and press Load game so the tools can read the album, " +
                    "season and cosmetics.",
                Palette.Warn,
            )
        }
        Spacer(Modifier.height(16.dp))
        for (row in Feature.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (f in row) {
                    FeatureCard(f, Modifier.weight(1f)) { onOpen(f) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FeatureCard(f: Feature, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(118.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Palette.Surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, f.accent.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(f.accent.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AssetImage(f.art, Modifier.size(26.dp), contentDescription = f.title)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                f.title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Text,
                maxLines = 1,
                fontSize = 13.sp,
            )
            Text(
                f.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Palette.Muted,
                maxLines = 2,
            )
        }
    }
}

@Composable
fun FeatureHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.Rounded.ArrowBack, "Back", tint = Palette.Text)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Palette.Text, fontSize = 20.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
        }
    }
}

/* ------------------------------------------------------------------ clone -- */

@Composable
fun CloneScreen(state: UiState, onBack: () -> Unit, onClone: (Boolean) -> Unit) {
    var withProgress by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        FeatureHeader("IGG Account Clone", "The whole home, transplanted", onBack)
        Spacer(Modifier.height(16.dp))

        GlassCard(accent = Palette.Gold) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Home, null, tint = Palette.Gold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Source: built-in IGG account", style = MaterialTheme.typography.titleMedium, color = Palette.Text)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Rooms, furniture and designs, garden, characters, avatars, costumes and photo " +
                    "albums are copied onto this account. Every write lands with the R1/R4 mirrors " +
                    "re-derived, then the save is backed up and pushed.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("ROOTED", if (state.device?.rooted == true) Palette.Ok else Palette.Err)
                StatusPill("LIVE SAVE", if (state.save != null) Palette.Teal else Palette.Muted)
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { withProgress = !withProgress },
            shape = RoundedCornerShape(16.dp),
            color = Palette.SurfaceHi.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, if (withProgress) Palette.Gold.copy(alpha = 0.5f) else Palette.Stroke),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(if (withProgress) Palette.Gold else Color.Transparent, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (withProgress) Icon(Icons.Rounded.Check, null, tint = Palette.Bg, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "Also copy level, stars and coins",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Text,
                    fontSize = 14.sp,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        GradientButton(
            text = if (state.busy) state.busyLabel.ifBlank { "Cloning…" } else "Clone IGG account",
            onClick = { onClone(withProgress) },
            enabled = !state.busy,
            loading = state.busy,
            icon = Icons.Rounded.AutoAwesome,
        )
        state.featureResult?.let {
            Spacer(Modifier.height(12.dp))
            GlassCard(accent = Palette.Teal) {
                Text("Copied", style = MaterialTheme.typography.labelSmall, color = Palette.Dim)
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.Teal)
            }
        }
        Spacer(Modifier.height(20.dp))
        Banner(
            "Progression is scored server-side against this account's own history. The clone " +
                "carries content by default; the tick above is the only way level/coins move.",
            Palette.Warn,
        )
        Spacer(Modifier.height(28.dp))
    }
}

/* ------------------------------------------------------------------ cards -- */

@Composable
fun CardsScreen(state: UiState, onBack: () -> Unit, onSend: (List<Int>, Int) -> Unit) {
    val album = state.save?.cards
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var copies by remember { mutableIntStateOf(1) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            FeatureHeader("Cards", "Send cards to the live album", onBack)
            Spacer(Modifier.height(10.dp))
            GlassCard(accent = Palette.Violet) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    MiniStat("Owned", "${album?.uniqueOwned ?: 0}/${Cards.COUNT}")
                    MiniStat("Sets", "${Cards.SET_COUNT}")
                    MiniStat("Selected", selected.size.toString())
                }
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
                                Text("$n", style = MaterialTheme.typography.bodySmall, color = if (copies == n) Palette.Bg else Palette.Text)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        selected = if (selected.isEmpty()) (1..Cards.COUNT).toSet() else emptySet()
                    }) { Text(if (selected.isEmpty()) "Select all" else "Clear", color = Palette.Gold, fontSize = 12.sp) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items((1..Cards.COUNT).toList()) { num ->
                val owned = album?.byNum?.containsKey(num) == true
                val sel = num in selected
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selected = if (sel) selected - num else selected + num
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        sel -> Palette.Violet.copy(alpha = 0.22f)
                        owned -> Palette.SurfaceHi
                        else -> Palette.Surface.copy(alpha = 0.5f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            sel -> Palette.Violet
                            owned -> Palette.Violet.copy(alpha = 0.35f)
                            else -> Palette.Stroke
                        },
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "$num",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (sel) Palette.Violet else if (owned) Palette.Text else Palette.Dim,
                        )
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            GradientButton(
                text = if (state.busy) state.busyLabel.ifBlank { "Sending…" }
                else "Send ${selected.size} card${if (selected.size == 1) "" else "s"}",
                onClick = { onSend(selected.toList(), copies) },
                enabled = selected.isNotEmpty() && !state.busy,
                loading = state.busy,
                icon = Icons.Rounded.Style,
                colors = listOf(Palette.Violet, Color(0xFF6C5CE7)),
            )
        }
    }
}

/* -------------------------------------------------------------- cosmetics -- */

@Composable
fun CosmeticsScreen(state: UiState, onBack: () -> Unit, onApply: (Cosmetics.Kind, String, Boolean) -> Unit) {
    var kind by remember { mutableStateOf(Cosmetics.Kind.AVATARS) }
    val owned = state.save?.owned(kind) ?: emptySet()
    val items = kind.items

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            FeatureHeader("Cosmetics", "Grant and equip from the real catalog", onBack)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in listOf(Cosmetics.Kind.AVATARS, Cosmetics.Kind.FRAMES, Cosmetics.Kind.STYLES, Cosmetics.Kind.BADGES, Cosmetics.Kind.TITLES)) {
                    val active = k == kind
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { kind = k },
                        shape = RoundedCornerShape(50),
                        color = if (active) Palette.Teal.copy(alpha = 0.18f) else Palette.SurfaceHi,
                        border = BorderStroke(1.dp, if (active) Palette.Teal.copy(alpha = 0.6f) else Palette.Stroke),
                    ) {
                        Text(
                            k.label.replace("Avatar ", "").replace("Name ", ""),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = if (active) Palette.Teal else Palette.Muted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (state.save == null) "Load the game save first so ownership can be read"
                else "${owned.size} of ${items.size} owned · tap an item to grant and equip it",
                style = MaterialTheme.typography.bodySmall,
                color = if (state.save == null) Palette.Warn else Palette.Muted,
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items) { item ->
                val has = item.id in owned
                Surface(
                    modifier = Modifier
                        .height(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !state.busy) { onApply(kind, item.id, true) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (has) Palette.Teal.copy(alpha = 0.08f) else Palette.Surface.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, if (has) Palette.Teal.copy(alpha = 0.4f) else Palette.Stroke),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item.label,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                                color = if (has) Palette.Teal else Palette.Text,
                                maxLines = 2,
                            )
                            if (has) {
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Rounded.Verified, null, tint = Palette.Teal, modifier = Modifier.size(12.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            item.id,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Palette.Dim,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/* ----------------------------------------------------------------- season -- */

@Composable
fun SeasonScreen(state: UiState, onBack: () -> Unit, onMax: () -> Unit) {
    val season = state.save?.season
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(8.dp))
        FeatureHeader("Season Pass", "MAX GP", onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard(accent = Palette.GoldDeep) {
            Row {
                SectionLabel("SEASON")
                Spacer(Modifier.weight(1f))
                StatusPill(
                    when {
                        season == null -> "NOT FOUND"
                        season.inProgress -> "LIVE"
                        else -> "FOUND"
                    },
                    when {
                        season == null -> Palette.Err
                        season.inProgress -> Palette.Ok
                        else -> Palette.Warn
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                season?.season ?: "No GoldenTicket season in GameModifiers",
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Text,
            )
            Text(
                season?.source ?: "Open the game once so the save carries its season",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
        }
        Spacer(Modifier.height(14.dp))
        Banner(
            "MAX GP writes 10,000 points into this season's currency and sets the GoldenTicket " +
                "flag. The game may strip the currency on its next sync — the result says exactly " +
                "what was written.",
            Palette.Warn,
        )
        Spacer(Modifier.height(16.dp))
        GradientButton(
            text = if (state.busy) state.busyLabel.ifBlank { "Writing…" } else "MAX GP",
            onClick = onMax,
            enabled = !state.busy && season != null,
            loading = state.busy,
            icon = Icons.Rounded.WorkspacePremium,
            colors = listOf(Palette.GoldDeep, Palette.Gold),
        )
        Spacer(Modifier.height(28.dp))
    }
}

/* ------------------------------------------------------------- fresh start -- */

@Composable
fun FreshStartScreen(state: UiState, onBack: () -> Unit, onFresh: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(8.dp))
        FeatureHeader("Fresh Start", "Remove the save files", onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard(accent = Palette.Err) {
            Icon(Icons.Rounded.DeleteForever, null, tint = Palette.Err, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(10.dp))
            Text("This deletes SaveGame.db, .bak and .buf", style = MaterialTheme.typography.titleMedium, color = Palette.Text)
            Spacer(Modifier.height(8.dp))
            Text(
                "A copy of all three is written to this app's private storage first, then the game " +
                    "is stopped, the files are removed and Homescapes is relaunched to create a new " +
                    "account. The tool's own .hcsbak is left alone.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
            )
        }
        Spacer(Modifier.height(16.dp))
        GradientButton(
            text = "Fresh Start",
            onClick = { confirm = true },
            enabled = !state.busy,
            icon = Icons.Rounded.DeleteForever,
            colors = listOf(Palette.Err, Color(0xFFB93A48)),
        )
        Spacer(Modifier.height(28.dp))
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = Palette.Surface,
            title = { Text("Delete the save?", color = Palette.Text) },
            text = {
                Text(
                    "The three save files are removed from the game. A copy is kept inside this app. " +
                        "The game will start a brand-new account.",
                    color = Palette.Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; onFresh() }) { Text("Delete", color = Palette.Err) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel", color = Palette.Muted) } },
        )
    }
}

/* ------------------------------------------------------------------ owner -- */

@Composable
fun OwnerScreen(
    state: UiState,
    onBack: () -> Unit,
    onList: (String) -> Unit,
    onIssue: (String, String, Int, Int) -> Unit,
    onSetActive: (String, String, Boolean) -> Unit,
) {
    var passcode by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf("month") }
    var days by remember { mutableStateOf("30") }
    var devices by remember { mutableStateOf("2") }

    val df = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(8.dp))
        FeatureHeader("Owner Console", "Same backend as the desktop Owner tab", onBack)
        Spacer(Modifier.height(14.dp))

        GlassCard(accent = Palette.Violet) {
            SectionLabel("OWNER PASSCODE")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = passcode,
                onValueChange = { passcode = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Palette.Violet,
                    unfocusedBorderColor = Palette.Stroke,
                    focusedTextColor = Palette.Text,
                    unfocusedTextColor = Palette.Text,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("List keys", { onList(passcode) }, Modifier.weight(1f), enabled = !state.ownerBusy, icon = Icons.Rounded.LocalOffer)
                GhostButton("Refresh", { onList(passcode) }, Modifier.weight(1f), enabled = !state.ownerBusy, icon = Icons.Rounded.Refresh)
            }
            if (state.ownerError != null) {
                Spacer(Modifier.height(10.dp))
                Banner(state.ownerError, Palette.Err)
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(accent = Palette.Gold) {
            SectionLabel("ISSUE A KEY")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in listOf("week", "month", "year", "lifetime")) {
                    val active = plan == p
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { plan = p },
                        shape = RoundedCornerShape(50),
                        color = if (active) Palette.Gold.copy(alpha = 0.18f) else Palette.SurfaceHi,
                        border = BorderStroke(1.dp, if (active) Palette.Gold else Palette.Stroke),
                    ) {
                        Text(
                            p,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) Palette.Gold else Palette.Muted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallField("Days", days, Modifier.weight(1f)) { days = it.filter(Char::isDigit).take(3) }
                SmallField("Devices", devices, Modifier.weight(1f)) { devices = it.filter(Char::isDigit).take(2) }
            }
            Spacer(Modifier.height(12.dp))
            GradientButton(
                text = if (state.ownerBusy) "Working…" else "Issue key",
                onClick = {
                    onIssue(passcode, plan, days.toIntOrNull() ?: 30, devices.toIntOrNull() ?: 1)
                },
                enabled = !state.ownerBusy && passcode.isNotBlank(),
                loading = state.ownerBusy,
                icon = Icons.Rounded.Key,
            )
            state.ownerIssued?.let {
                Spacer(Modifier.height(12.dp))
                Banner("New key: $it", Palette.Ok)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (state.ownerRows.isNotEmpty()) {
            SectionLabel("KEYS (${state.ownerRows.size})")
            Spacer(Modifier.height(8.dp))
            for (row in state.ownerRows) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Palette.SurfaceHi.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Palette.Stroke),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                row.shortFp + "…",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = Palette.Text,
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                if (row.active) row.plan.uppercase() else "REVOKED",
                                if (row.active) Palette.Ok else Palette.Err,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${row.devices}/${row.maxDevices}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.Muted,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (row.expiresAt == 0L) "Lifetime" else "until ${df.format(Date(row.expiresAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Muted,
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { onSetActive(passcode, row.fp, !row.active) }) {
                            Text(if (row.active) "Revoke" else "Restore", color = if (row.active) Palette.Err else Palette.Ok, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SmallField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.Gold,
            unfocusedBorderColor = Palette.Stroke,
            focusedTextColor = Palette.Text,
            unfocusedTextColor = Palette.Text,
        ),
    )
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Palette.Dim)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
    }
}
