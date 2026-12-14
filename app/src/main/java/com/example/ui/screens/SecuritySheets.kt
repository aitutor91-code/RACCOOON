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
import androidx.compose.material.icons.outlined.*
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
import com.example.data.RoomMood
import com.example.ui.adaptive.CryptographicQrCanvas
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentityKeycardSheet(
    identity: LocalIdentity,
    onUpdateUsername: (String) -> Unit,
    onRotateHandle: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var editingHandle by remember { mutableStateOf(false) }
    var draftHandle by remember(identity.ephemeralHandle) { mutableStateOf(identity.ephemeralHandle) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.white,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "My QR Code",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                color = tokens.inkPrimary
            )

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
                                .filter { it in 'a'..'z' || it in '0'..'9' || it in "_.-" }
                                .take(24)
                        },
                        prefix = { Text("@", color = tokens.accentDeep, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onUpdateUsername(draftHandle)
                            editingHandle = false
                        },
                        enabled = QrCodeEngine.isValidUsername(draftHandle),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Save")
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "@${identity.ephemeralHandle}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = tokens.inkPrimary
                        )
                        IconButton(
                            onClick = { editingHandle = true },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("edit_handle_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit handle", tint = tokens.accentDeep, modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.surfaceTint,
                        border = BorderStroke(0.8.dp, tokens.accentSoft)
                    ) {
                        Text(
                            text = "ID · ${identity.uniqueId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accentDeep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Crisp Framed QR Code
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = tokens.white,
                border = BorderStroke(1.5.dp, tokens.accentSoft),
                shadowElevation = 4.dp
            ) {
                Box(modifier = Modifier.padding(18.dp)) {
                    CryptographicQrCanvas(
                        seedText = identity.inviteUri,
                        foregroundColor = tokens.inkPrimary,
                        accentColor = tokens.accentDeep,
                        backgroundColor = Color.White,
                        size = 216.dp
                    )
                }
            }

            Text(
                text = "Scan this code or share your @username to start an end-to-end encrypted chat.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkSecondary,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString("@${identity.ephemeralHandle}"))
                        copied = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_handle_button"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White)
                ) {
                    Icon(if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copied) "Copied" else "Copy @handle")
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(identity.inviteUri))
                        copied = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_qr_link_button"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, tokens.accentDeep.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.accentDeep)
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Link")
                }
            }

            TextButton(onClick = onRotateHandle) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = tokens.inkSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Generate Random Handle", color = tokens.inkSecondary)
            }

            Spacer(Modifier.height(8.dp))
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
    val tokens = LocalCoeurTokens.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.white,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = room.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                color = tokens.inkPrimary
            )

            if (room.inviteCode.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.surfaceTint,
                    border = BorderStroke(1.dp, tokens.accentSoft)
                ) {
                    Text(
                        text = "Invite Code · ${room.inviteCode}",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.accentDeep,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            if (room.qrUri.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tokens.white,
                    border = BorderStroke(1.dp, tokens.hairline)
                ) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        CryptographicQrCanvas(
                            seedText = room.qrUri,
                            foregroundColor = tokens.inkPrimary,
                            accentColor = tokens.accentDeep,
                            backgroundColor = Color.White,
                            size = 172.dp
                        )
                    }
                }
            }

            if (room.inviteCode.isNotBlank()) {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(room.inviteCode))
                        copied = true
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copied) "Code Copied" else "Copy Invite Code")
                }
            }

            HorizontalDivider(color = tokens.hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PIN Lock", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                    Text("Require vault PIN (4242) to open this chat", style = MaterialTheme.typography.bodyMedium, color = tokens.inkSecondary)
                }
                Switch(
                    checked = room.isLocked,
                    onCheckedChange = { onToggleLock() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = tokens.accentDeep
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRotateEpoch,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, tokens.hairline)
                ) {
                    Text("Rotate Key (E${room.epochNumber})", color = tokens.inkPrimary)
                }
                if (room.isLocked) {
                    OutlinedButton(
                        onClick = onLockNow,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, tokens.accentDeep.copy(alpha = 0.5f))
                    ) {
                        Text("Lock Now", color = tokens.accentDeep)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultSecuritySheet(
    identity: LocalIdentity,
    onToggleShakeToBurn: (Boolean) -> Unit,
    onExecutePanicWipe: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalCoeurTokens.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.white,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Vault & Security",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                color = tokens.inkPrimary
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.surfaceTint,
                border = BorderStroke(0.8.dp, tokens.accentSoft)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Hardware Keystore · ${identity.backendLabel}", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                    Text("Safety ID · ${identity.safetyFingerprint}", style = MaterialTheme.typography.bodyMedium, color = tokens.inkSecondary)
                    Text("Default Locked Chat PIN · ${identity.vaultPin}", style = MaterialTheme.typography.labelMedium, color = tokens.accentDeep)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shake to Burn", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                    Text("Hard shake clears local vault and rotates handle", style = MaterialTheme.typography.bodyMedium, color = tokens.inkSecondary)
                }
                Switch(
                    checked = identity.shakeToBurnEnabled,
                    onCheckedChange = onToggleShakeToBurn,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = tokens.accentDeep
                    )
                )
            }

            Button(
                onClick = onExecutePanicWipe,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("panic_wipe_button"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC8322B), contentColor = Color.White)
            ) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Panic Wipe Local Vault")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun ConnectPeerDialog(
    isConnecting: Boolean,
    onConnect: (String) -> Unit,
    onScanQr: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.white,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "New Chat",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                color = tokens.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Enter a @username, invite code (CPH-...), or scan a friend's QR code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("@username or invite code") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connect_peer_input")
                )
                OutlinedButton(
                    onClick = onScanQr,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, tokens.accentDeep.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connect_scan_qr_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = tokens.accentDeep, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan QR Code", color = tokens.accentDeep)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (input.isNotBlank()) onConnect(input.trim()) },
                enabled = input.isNotBlank() && !isConnecting,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
                modifier = Modifier.testTag("connect_submit_button")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Connect")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.inkSecondary)
            }
        }
    )
}

@Composable
fun CreateRoomDialog(
    onCreate: (String, RoomMood, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var title by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf(RoomMood.GROUP_PLANNING) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.white,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "New Encrypted Group",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                color = tokens.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RoomMood.GROUP_PLANNING to "Group",
                        RoomMood.EPHEMERAL_BURN to "Disappearing"
                    ).forEach { (mood, label) ->
                        val selected = selectedMood == mood
                        Surface(
                            onClick = { selectedMood = mood },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) tokens.accentSoft.copy(alpha = 0.6f) else tokens.inputFill,
                            border = BorderStroke(0.8.dp, if (selected) tokens.accentDeep else tokens.hairline)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) tokens.accentDeep else tokens.inkSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onCreate(title.trim(), selectedMood, 120) },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
                modifier = Modifier.testTag("create_room_submit_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.inkSecondary)
            }
        }
    )
}

@Composable
fun ThreadPinLockDialog(
    roomTitle: String,
    pinError: Boolean,
    onSubmitPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var entered by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = tokens.white,
            border = BorderStroke(1.dp, tokens.hairline),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = tokens.accentDeep, modifier = Modifier.size(28.dp))
                Text(
                    text = "Unlock $roomTitle",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary
                )
                Text(
                    text = if (pinError) "Incorrect PIN · Try 4242" else "Enter 4-digit PIN (default 4242)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (pinError) Color(0xFFC8322B) else tokens.inkSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { i ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (i < entered.length) tokens.accentDeep else tokens.inputFill)
                                .border(1.dp, tokens.accentDeep.copy(alpha = 0.4f), CircleShape)
                        )
                    }
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "←")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "C" -> entered = ""
                                            "←" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            else -> if (entered.length < 4) {
                                                val next = entered + key
                                                entered = next
                                                if (next.length == 4) onSubmitPin(next)
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(56.dp),
                                    shape = CircleShape,
                                    color = tokens.inputFill
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "←") {
                                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = tokens.inkPrimary, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text(key, style = MaterialTheme.typography.titleLarge, color = tokens.inkPrimary)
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
