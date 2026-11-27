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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.engine.Cosmetics
import com.homescapestool.app.engine.CosmeticsData
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.AssetImage
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.theme.Palette

@Composable
fun CosmeticsScreenPremium(
    state: UiState,
    onBack: () -> Unit,
    onApply: (Cosmetics.Kind, String, Boolean) -> Unit,
) {
    var kind by remember { mutableStateOf(Cosmetics.Kind.AVATARS) }
    val owned = state.save?.owned(kind) ?: emptySet()
    val items = kind.items

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            FeatureHeader("Cosmetics", "Real catalog · real art · grant + equip", onBack)
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in listOf(
                    Cosmetics.Kind.AVATARS,
                    Cosmetics.Kind.FRAMES,
                    Cosmetics.Kind.STYLES,
                    Cosmetics.Kind.BADGES,
                    Cosmetics.Kind.TITLES,
                )) {
                    val active = k == kind
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { kind = k },
                        shape = RoundedCornerShape(50),
                        color = if (active) Palette.Teal.copy(alpha = 0.18f) else Palette.SurfaceHi,
                        border = BorderStroke(1.dp, if (active) Palette.Teal.copy(alpha = 0.65f) else Palette.Stroke),
                    ) {
                        Text(
                            k.label.replace("Avatar ", "").replace("Name ", ""),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = if (active) Palette.Teal else Palette.Muted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                if (state.save == null) "Connect first so ownership can be read"
                else "${owned.size} of ${items.size} owned · tap a tile to grant and equip",
                style = MaterialTheme.typography.bodySmall,
                color = if (state.save == null) Palette.Warn else Palette.Muted,
            )
            if (state.save == null) {
                Spacer(Modifier.height(8.dp))
                Banner("Open Home and press Connect.", Palette.Warn)
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items) { item ->
                val has = item.id in owned
                Surface(
                    modifier = Modifier
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !state.busy) { onApply(kind, item.id, true) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (has) Palette.Teal.copy(alpha = 0.07f) else Palette.Surface.copy(alpha = 0.8f),
                    border = BorderStroke(
                        if (has) 1.5.dp else 1.dp,
                        if (has) Palette.Teal.copy(alpha = 0.6f) else Palette.Stroke,
                    ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.fillMaxSize().padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                Modifier.size(52.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.icon != null) {
                                    AssetImage(item.icon, Modifier.fillMaxSize(), item.label, ContentScale.Fit)
                                } else {
                                    // No shipped art for this id: a branded monogram
                                    // tile, never a fake game icon.
                                    Box(
                                        Modifier
                                            .size(46.dp)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Palette.Violet.copy(alpha = 0.55f), Palette.Teal.copy(alpha = 0.35f))
                                                ),
                                                RoundedCornerShape(14.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            when (kind) {
                                                Cosmetics.Kind.AVATARS -> item.id
                                                else -> (item.mono ?: item.label).take(4).uppercase()
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Black,
                                                fontSize = if (kind == Cosmetics.Kind.AVATARS) 15.sp else 9.sp,
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                item.label,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = if (has) Palette.Teal else Palette.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (has) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                null,
                                tint = Palette.Teal,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
