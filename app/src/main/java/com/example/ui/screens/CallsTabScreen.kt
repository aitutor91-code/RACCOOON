package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CallType
import com.example.data.ChatRoom
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens

@Composable
fun CallsTabScreen(
    rooms: List<ChatRoom>,
    onStartCall: (ChatRoom, CallType) -> Unit,
    onOpenConnectDialog: () -> Unit
) {
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.white)
            .statusBarsPadding()
            .testTag("calls_tab_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Calls",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 33.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = tokens.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onOpenConnectDialog,
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = tokens.accentDeep
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Add, contentDescription = "Add contact", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (rooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = CircleShape,
                        color = tokens.surfaceTint,
                        border = BorderStroke(1.dp, tokens.accentSoft)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Call, contentDescription = null, tint = tokens.accentDeep, modifier = Modifier.size(28.dp))
                        }
                    }
                    Text("Encrypted Voice & Video", style = MaterialTheme.typography.titleLarge, color = tokens.inkPrimary)
                    Text(
                        "Connect with someone by @username or QR to start live peer-to-peer calls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onOpenConnectDialog,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White)
                    ) {
                        Text("Add Contact")
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(rooms, key = { it.id }) { room ->
                    val initial = room.title.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(tokens.surfaceTint)
                                    .border(1.dp, tokens.hairline, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = CoeurSerifFont),
                                    color = tokens.accentDeep
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Encrypted P2P · Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.inkSecondary
                                )
                            }
                            IconButton(
                                onClick = { onStartCall(room, CallType.AUDIO) },
                                modifier = Modifier.testTag("calls_audio_${room.id}")
                            ) {
                                Icon(Icons.Outlined.Call, contentDescription = "Voice call", tint = tokens.accentDeep)
                            }
                            IconButton(
                                onClick = { onStartCall(room, CallType.VIDEO) },
                                modifier = Modifier.testTag("calls_video_${room.id}")
                            ) {
                                Icon(Icons.Outlined.Videocam, contentDescription = "Video call", tint = tokens.accentDeep)
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                            thickness = 0.6.dp,
                            color = tokens.hairline
                        )
                    }
                }
            }
        }
    }
}
