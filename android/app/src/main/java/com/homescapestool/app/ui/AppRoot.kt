package com.homescapestool.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.StudioBackground
import com.homescapestool.app.ui.screens.CardsScreenPremium
import com.homescapestool.app.ui.screens.CloneScreen
import com.homescapestool.app.ui.screens.ConsoleScreen
import com.homescapestool.app.ui.screens.CosmeticsScreenPremium
import com.homescapestool.app.ui.screens.EditorScreen
import com.homescapestool.app.ui.screens.Feature
import com.homescapestool.app.ui.screens.FreshStartScreen
import com.homescapestool.app.ui.screens.HomeScreen
import com.homescapestool.app.ui.screens.LoginScreen
import com.homescapestool.app.ui.screens.LogsScreen
import com.homescapestool.app.ui.screens.OwnerScreen
import com.homescapestool.app.ui.screens.SaveScreen
import com.homescapestool.app.ui.screens.SeasonScreen
import com.homescapestool.app.ui.screens.SettingsScreen
import com.homescapestool.app.ui.screens.ToolsScreen
import com.homescapestool.app.ui.theme.HomescapesToolTheme
import com.homescapestool.app.ui.theme.Palette

private data class Tab(val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("Home", Icons.Rounded.Dashboard),
    Tab("Editor", Icons.Rounded.Tune),
    Tab("Tools", Icons.Rounded.GridView),
    Tab("Save", Icons.Rounded.Save),
    Tab("Settings", Icons.Rounded.Settings),
)

@Composable
fun AppRoot(vm: StudioViewModel) {
    val state by vm.ui.collectAsState()

    HomescapesToolTheme {
        StudioBackground {
            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                if (!state.activated) {
                    LoginScreen(state = state, onActivate = vm::activate)
                } else {
                    MainShell(state, vm)
                }
                if (state.busy) BusyOverlay(state.busyLabel)
            }
        }
    }
}

@Composable
private fun MainShell(state: UiState, vm: StudioViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    var feature by remember { mutableStateOf<Feature?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxHeight().widthIn(max = 900.dp)) {
                val open = feature
                if (open != null) {
                    val back = { feature = null; vm.clearFeatureResult() }
                    when (open) {
                        Feature.CLONE -> CloneScreen(state, back, vm::cloneAccount)
                        Feature.CARDS -> CardsScreenPremium(
                            state = state,
                            onBack = back,
                            onSendAlbum = vm::grantCards,
                            onSendFriends = vm::sendCardsToFriends,
                        )
                        Feature.COSMETICS -> CosmeticsScreenPremium(state, back) { kind, id, equip ->
                            vm.applyCosmetic(kind, id, equip)
                        }
                        Feature.SEASON -> SeasonScreen(state, back, vm::maxSeason)
                        Feature.OWNER -> OwnerScreen(
                            state, back, vm::ownerRefresh, vm::ownerIssue, vm::ownerSetActive,
                        )
                        Feature.LOGS -> ConsoleScreen(state, back)
                        Feature.FRESH -> FreshStartScreen(state, back, vm::freshStart)
                    }
                } else {
                    when (tab) {
                        0 -> HomeScreen(
                            state = state,
                            onConnect = { vm.refreshDevice(); vm.loadFromDevice() },
                            onLoad = vm::loadFromDevice,
                            onBackup = vm::backupNow,
                            onToggleGame = vm::gameControl,
                            onApplyPush = vm::applyAndPush,
                            onOpenEditor = { tab = 1 },
                        )
                        1 -> EditorScreen(
                            state = state,
                            onStage = vm::stage,
                            onApplyPush = vm::applyAndPush,
                            onClear = vm::clearStaged,
                            onLoad = vm::loadFromDevice,
                        )
                        2 -> ToolsScreen(state = state, onOpen = { feature = it })
                        3 -> SaveScreen(
                            state = state,
                            onLoad = vm::loadFromDevice,
                            onBackup = vm::backupNow,
                            onRestore = vm::restoreBackup,
                            onApplyPush = vm::applyAndPush,
                            onToggleGame = vm::gameControl,
                        )
                        else -> SettingsScreen(
                            state = state,
                            deviceId = vm.deviceId(),
                            serverUrl = vm.serverUrl(),
                            onSaveServer = vm::setServer,
                            onLogout = vm::logout,
                        )
                    }
                }
            }
        }
        BottomBar(selected = tab, onSelect = { tab = it; feature = null })
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.BgElev.copy(alpha = 0.95f))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TABS.forEachIndexed { index, tab ->
            val active = index == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(index) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    tab.icon,
                    contentDescription = tab.label,
                    tint = if (active) Palette.Gold else Palette.Dim,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (active) Palette.Gold else Palette.Dim,
                )
            }
        }
    }
}

@Composable
private fun BusyOverlay(label: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(accent = Palette.Gold, modifier = Modifier.padding(horizontal = 48.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = Palette.Gold,
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Working", style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                    Text(
                        label.ifBlank { "Please wait…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Muted,
                    )
                }
            }
        }
    }
}
