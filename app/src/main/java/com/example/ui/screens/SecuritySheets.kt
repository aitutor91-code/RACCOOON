package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.crypto.QrCodeEngine
import com.example.data.ChatRoom
import com.example.data.LocalIdentity
import com.example.ui.adaptive.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentityKeycardSheet(
    identity: LocalIdentity,
    onUpdateUsername: (String) -> Unit,
    onRotateHandle: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedUri by remember { mutableStateOf(false) }
    var editingHandle by remember { mutableStateOf(false) }
    var draftHandle by remember(identity.ephemeralHandle) { mutableStateOf(identity.ephemeralHandle) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CreamPaper,
        contentColor = StudioInk,
        dragHandle = { BottomSheetDefaults.DragHandle(color = StudioInk.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AngledPriorityTag(
                    label = "KEYCARD • QR",
                    backgroundColor = StudioCoral,
                    contentColor = StudioInk,
                    angleDegrees = -2.4f
                )
                DotMatrixGraphic(
                    rows = 2,
                    columns = 7,
                    activeColor = StudioInk,
                    inactiveColor = StudioInk.copy(alpha = 0.16f),
                    dotSize = 3.dp,
                    spacing = 2.5.dp
                )
            }

            if (editingHandle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftHandle,
                        onValueChange = { s ->
                            draftHandle = s.lowercase()
                                .filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '.' || it == '-' }
                                .take(24)
                        },
                        leadingIcon = { Text("@", color = StudioCoral, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = StudioInk,
                            unfocusedTextColor = StudioInk,
                            focusedContainerColor = EditorialCardCream,
                            unfocusedContainerColor = EditorialCardCream,
                            focusedBorderColor = StudioInk,
                            unfocusedBorderColor = StudioInk.copy(alpha = 0.45f)
                        )
                    )
                    Button(
                        onClick = {
                            onUpdateUsername(draftHandle)
                            editingHandle = false
                        },
                        enabled = QrCodeEngine.isValidUsername(draftHandle),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, StudioInk),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioCobalt, contentColor = CreamPaper),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("SAVE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "@${identity.ephemeralHandle}",
                        style = MaterialTheme.typography.displayMedium,
                        color = StudioInk
                    )
                    IconButton(onClick = { editingHandle = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit username", tint = StudioCobalt, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Real scannable ZXing QR Code
            CryptographicQrCanvas(
                seedText = identity.inviteUri,
                foregroundColor = StudioInk,
                accentColor = StudioInk,
                backgroundColor = EditorialCardCream,
                size = 200.dp
            )

            StampedStatusPill(
                text = identity.uniqueId.ifBlank { identity.safetyFingerprint },
                accentColor = StudioCobalt,
                backgroundColor = WarmSand,
                borderColor = StudioInk,
                pulseDot = true
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(identity.inviteUri))
                        copiedUri = true
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("copy_invite_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, StudioInk),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCobalt, contentColor = CreamPaper)
                ) {
                    Text(if (copiedUri) "COPIED" else "COPY LINK", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        copiedUri = false
                        onRotateHandle()
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("rotate_handle_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, StudioInk),
                    colors = ButtonDefaults.buttonColors(containerColor = WarmSand, contentColor = StudioInk)
                ) {
                    Text("NEW @HANDLE", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomControlsSheet(
    room: ChatRoom,
    onRotateEpoch: () -> Unit,
    onToggleLock: () -> Unit,
    onLockNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedCode by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CreamPaper,
        contentColor = StudioInk,
        dragHandle = { BottomSheetDefaults.DragHandle(color = StudioInk.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(room.title, style = MaterialTheme.typography.headlineLarge, color = StudioInk)
                StampedStatusPill(
                    text = "EPOCH #${"%02d".format(room.epochNumber)}",
                    accentColor = StudioInk,
                    backgroundColor = WarmSand,
                    borderColor = StudioInk
                )
            }

            if (room.qrUri.isNotBlank()) {
                CryptographicQrCanvas(
                    seedText = room.qrUri,
                    foregroundColor = StudioInk,
                    accentColor = StudioInk,
                    backgroundColor = EditorialCardCream,
                    size = 172.dp
                )
            }

            if (room.inviteCode.isNotBlank()) {
                TactileStudioCard(
                    backgroundColor = WarmSand,
                    borderColor = StudioInk,
                    shadowOffset = 3.dp,
                    cornerRadius = 12.dp,
                    onClick = {
                        clipboard.setText(AnnotatedString(room.inviteCode))
                        copiedCode = true
                    },
                    modifier = Modifier.testTag("copy_room_invite_code")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("INVITE CODE", style = MaterialTheme.typography.labelSmall, color = WarmSandMuted)
                            Text(room.inviteCode, style = MaterialTheme.typography.headlineMedium, color = StudioInk)
                        }
                        AngledPriorityTag(
                            label = if (copiedCode) "COPIED" else "COPY",
                            backgroundColor = StudioCobalt,
                            contentColor = CreamPaper,
                            angleDegrees = -2f
                        )
                    }
                }
            }

            TactileStudioCard(
                backgroundColor = EditorialCardCream,
                borderColor = StudioInk,
                shadowOffset = 2.5.dp,
                cornerRadius = 12.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PEERS (${"%02d".format(room.members.size)})", style = MaterialTheme.typography.labelSmall, color = CreamPaperMuted)
                    Text(room.members.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = StudioInk)
                    Text("KEY • ${room.epochKeyHash}", style = MaterialTheme.typography.labelSmall, color = StudioCobalt)
                }
            }

            Button(
                onClick = onRotateEpoch,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("rotate_epoch_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, StudioInk),
                colors = ButtonDefaults.buttonColors(containerColor = StudioCobalt, contentColor = CreamPaper)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ROTATE ROOM KEY", style = MaterialTheme.typography.labelLarge)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PIN LOCK (4242)", style = MaterialTheme.typography.labelLarge, color = StudioInk)
                Switch(
                    checked = room.isLocked,
                    onCheckedChange = { onToggleLock() },
                    modifier = Modifier.testTag("thread_lock_switch")
                )
            }

            if (room.isLocked) {
                Button(
                    onClick = onLockNow,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, StudioInk),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCoral, contentColor = StudioInk)
                ) {
                    Text("LOCK NOW", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultSecuritySheet(
    identity: LocalIdentity?,
    onToggleShakeToBurn: (Boolean) -> Unit,
    onExecutePanicWipe: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DarkTexturedGrain,
        contentColor = ChalkWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BurnEmber) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("VAULT SECURITY", style = MaterialTheme.typography.headlineLarge, color = BurnEmber)
                AngledPriorityTag(
                    label = "ZEROIZE",
                    backgroundColor = BurnEmber,
                    contentColor = ChalkWhite,
                    angleDegrees = 2.2f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Shake-to-Burn", style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
                Switch(
                    checked = identity?.shakeToBurnEnabled == true,
                    onCheckedChange = onToggleShakeToBurn,
                    modifier = Modifier.testTag("shake_to_burn_switch")
                )
            }

            Button(
                onClick = onExecutePanicWipe,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("execute_panic_wipe_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, StudioInk),
                colors = ButtonDefaults.buttonColors(containerColor = BurnEmber, contentColor = ChalkWhite)
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("PANIC WIPE", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ThreadPinLockDialog(
    roomTitle: String,
    pinError: Boolean,
    onSubmitPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var entered by remember { mutableStateOf("") }

    LaunchedEffect(entered) {
        if (entered.length == 4) {
            onSubmitPin(entered)
            entered = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        TactileStudioCard(
            backgroundColor = DarkTexturedGrain,
            borderColor = BurnEmber,
            shadowOffset = 4.dp,
            cornerRadius = 18.dp,
            isDarkSurface = true,
            modifier = Modifier.testTag("thread_pin_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AngledPriorityTag(
                    label = "LOCKED THREAD",
                    backgroundColor = BurnEmber,
                    contentColor = ChalkWhite,
                    angleDegrees = -2f
                )
                Text(roomTitle, style = MaterialTheme.typography.headlineLarge, color = ChalkWhite, textAlign = TextAlign.Center)
                Text(
                    text = if (pinError) "WRONG PIN • DEFAULT 4242" else "ENTER 4-DIGIT PIN",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pinError) BurnEmber else SilverMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (idx < entered.length) BurnEmber else Color.Transparent)
                                .border(2.dp, if (pinError) BurnEmber else ChalkWhite.copy(alpha = 0.65f), CircleShape)
                        )
                    }
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { key ->
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "CLR" -> entered = ""
                                            "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            else -> if (entered.length < 4) entered += key
                                        }
                                    },
                                    modifier = Modifier.size(60.dp).testTag("pin_key_$key"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = DarkTexturedElevated,
                                    border = BorderStroke(1.2.dp, CuttingMatGridMajor)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = ChalkWhite, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text(key, style = MaterialTheme.typography.headlineMedium, color = ChalkWhite)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
