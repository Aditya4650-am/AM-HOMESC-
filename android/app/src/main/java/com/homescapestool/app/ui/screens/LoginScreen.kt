package com.homescapestool.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homescapestool.app.R
import com.homescapestool.app.ui.UiState
import com.homescapestool.app.ui.components.Banner
import com.homescapestool.app.ui.components.GlassCard
import com.homescapestool.app.ui.components.GradientButton
import com.homescapestool.app.ui.components.StatusPill
import com.homescapestool.app.ui.components.StudioBackground
import com.homescapestool.app.ui.theme.Palette

@Composable
fun LoginScreen(state: UiState, onActivate: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePad = 22.dp + (((maxWidth - 520.dp) / 2).coerceAtLeast(0.dp))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sidePad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))

            Box(
                Modifier
                    .size(112.dp)
                    .background(Palette.Gold.copy(alpha = 0.10f), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "HOMESCAPES TOOL",
                    modifier = Modifier.size(92.dp),
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                "HOMESCAPES",
                style = MaterialTheme.typography.displaySmall,
                color = Palette.Text,
                letterSpacing = 2.sp,
            )
            Text(
                "T O O L",
                style = MaterialTheme.typography.displaySmall,
                color = Palette.Gold,
                letterSpacing = 6.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "ANDROID EDITION",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Muted,
                letterSpacing = 3.sp,
            )

            Spacer(Modifier.height(36.dp))

            GlassCard(accent = Palette.Gold) {
                Text(
                    "LICENCE KEY",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.Dim,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it.uppercase() },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("HS-XXXXX-XXXXX-XXXXX-XXXXX", color = Palette.Dim, fontSize = 13.sp) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Rounded.Key, null, tint = Palette.Gold, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { reveal = !reveal }) {
                            Icon(
                                if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                null,
                                tint = Palette.Muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Gold.copy(alpha = 0.7f),
                        unfocusedBorderColor = Palette.Stroke,
                        focusedContainerColor = Palette.Bg.copy(alpha = 0.5f),
                        unfocusedContainerColor = Palette.Bg.copy(alpha = 0.35f),
                        cursorColor = Palette.Gold,
                        focusedTextColor = Palette.Text,
                        unfocusedTextColor = Palette.Text,
                    ),
                )

                if (state.licenceError != null) {
                    Spacer(Modifier.height(12.dp))
                    Banner(state.licenceError, Palette.Err)
                }

                Spacer(Modifier.height(18.dp))
                GradientButton(
                    text = if (state.licenceLoading) "Verifying…" else "Activate",
                    onClick = { onActivate(key) },
                    loading = state.licenceLoading,
                    icon = Icons.Rounded.Key,
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Same keys as the desktop EXE",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Dim,
                    )
                    StatusPill(
                        text = when (state.online) {
                            true -> "SERVER ONLINE"
                            false -> "OFFLINE"
                            null -> "CHECKING"
                        },
                        color = when (state.online) {
                            true -> Palette.Ok
                            false -> Palette.Err
                            null -> Palette.Muted
                        },
                        icon = if (state.online == false) Icons.Rounded.CloudOff else null,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                "Homescapes save studio for VPhoneOS and rooted emulators.\n" +
                    "Your key, plan and expiry are verified by the same server as the PC tool.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Dim,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.height(36.dp))
            Text(
                "v" + com.homescapestool.app.BuildConfig.VERSION_NAME,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Dim.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
