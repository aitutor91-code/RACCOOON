package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.crypto.QrCodeEngine
import com.example.data.LocalIdentity
import com.example.ui.adaptive.*
import com.example.ui.theme.*

/**
 * 100% Google-Free Identity Setup presented on the deep green Cutting-Mat Studio
 * with drifting leaf shadows, tactile Cream Paper & Warm Sand blocks, angled stickers,
 * and dot-matrix keypair graphics.
 */
@Composable
fun UsernameSetupScreen(
    identity: LocalIdentity,
    onClaimUsername: (String) -> Unit,
    onShuffleSuggestion: () -> Unit
) {
    var username by remember(identity.ephemeralHandle) { mutableStateOf(identity.ephemeralHandle) }
    val clean = QrCodeEngine.normalizeUsername(username)
    val isValid = QrCodeEngine.isValidUsername(clean)

    CuttingMatStudioBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Main Cream Paper Studio Identity Card
                TactileStudioCard(
                    backgroundColor = CreamPaper,
                    borderColor = StudioInk,
                    shadowOffset = 4.dp,
                    cornerRadius = 16.dp,
                    isDarkSurface = false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AngledPriorityTag(
                                label = "KEYPAIR • 01",
                                backgroundColor = StudioCoral,
                                contentColor = StudioInk,
                                angleDegrees = -2.8f
                            )
                            DotMatrixGraphic(
                                rows = 3,
                                columns = 8,
                                activeColor = StudioInk,
                                inactiveColor = StudioInk.copy(alpha = 0.16f),
                                activeFraction = 0.85f,
                                patternSeed = 31,
                                dotSize = 3.5.dp,
                                spacing = 3.dp
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "IDENTITY STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = CreamPaperMuted
                            )
                            Text(
                                text = "CIPHERA",
                                style = TabularHeroNumberStyle,
                                color = StudioInk
                            )
                        }

                        StampedStatusPill(
                            text = identity.uniqueId.ifBlank { "SECP256K1 READY" },
                            accentColor = StudioCobalt,
                            backgroundColor = StudioCobalt.copy(alpha = 0.10f),
                            borderColor = StudioCobalt.copy(alpha = 0.55f),
                            pulseDot = true
                        )

                        // Warm Sand inset input block
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarmSand)
                                .border(1.5.dp, StudioInk, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "CHOOSE HANDLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = WarmSandMuted
                                    )
                                    Text(
                                        text = "${clean.length.toString().padStart(2, '0')}/24",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmSandMuted
                                    )
                                }

                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { input ->
                                        username = input.lowercase()
                                            .filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '.' || it == '-' }
                                            .take(24)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.AlternateEmail,
                                            contentDescription = null,
                                            tint = StudioCoral
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = onShuffleSuggestion) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = "Random username",
                                                tint = StudioInk
                                            )
                                        }
                                    },
                                    placeholder = { Text("username", color = CreamPaperMuted) },
                                    singleLine = true,
                                    isError = username.isNotEmpty() && !isValid,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { if (isValid) onClaimUsername(clean) }),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = StudioInk,
                                        unfocusedTextColor = StudioInk,
                                        focusedBorderColor = StudioInk,
                                        unfocusedBorderColor = StudioInk.copy(alpha = 0.45f),
                                        focusedContainerColor = EditorialCardCream,
                                        unfocusedContainerColor = EditorialCardCream,
                                        cursorColor = StudioCoral
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("username_setup_input")
                                )
                            }
                        }

                        Button(
                            onClick = { onClaimUsername(clean) },
                            enabled = isValid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("claim_username_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, StudioInk),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioCobalt,
                                contentColor = CreamPaper,
                                disabledContainerColor = WarmSand,
                                disabledContentColor = WarmSandMuted
                            )
                        ) {
                            Text(
                                text = "ENTER AS @$clean",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
