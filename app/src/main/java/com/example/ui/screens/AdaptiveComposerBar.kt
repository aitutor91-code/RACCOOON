package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CardTone
import com.example.ui.theme.LocalCoeurTokens
import com.example.viewmodel.ComposerMode

@Composable
fun AdaptiveComposerBar(
    composerMode: ComposerMode,
    text: String,
    onTextChanged: (String) -> Unit,
    onModeChanged: (ComposerMode) -> Unit,
    onSendText: () -> Unit,
    onPostPoll: (String, List<String>, CardTone) -> Unit,
    onPostSplit: (String, Double, CardTone) -> Unit,
    onOpenCamera: () -> Unit,
    onPickAnyFile: () -> Unit,
    onPickMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    var showAttachmentTray by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.white)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairline)

        // Expandable Poll or Split inline composer
        AnimatedVisibility(
            visible = composerMode != ComposerMode.TEXT,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            when (composerMode) {
                ComposerMode.DECIDE -> InlinePollComposer(
                    onPost = { q, opts -> onPostPoll(q, opts, CardTone.OCHRE) },
                    onCancel = { onModeChanged(ComposerMode.TEXT) }
                )
                ComposerMode.SPLIT -> InlineSplitComposer(
                    onPost = { t, amt -> onPostSplit(t, amt, CardTone.OCHRE) },
                    onCancel = { onModeChanged(ComposerMode.TEXT) }
                )
                ComposerMode.TEXT -> Unit
            }
        }

        // Clean iOS WhatsApp Attachment Tray (triggered by + button)
        AnimatedVisibility(
            visible = showAttachmentTray && composerMode == ComposerMode.TEXT,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.surfaceTint)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentActionTile(
                    icon = Icons.Outlined.PhotoLibrary,
                    label = "Photos",
                    testTag = "attach_media_button",
                    onClick = {
                        showAttachmentTray = false
                        onPickMedia()
                    }
                )
                AttachmentActionTile(
                    icon = Icons.Outlined.InsertDriveFile,
                    label = "Document",
                    testTag = "attach_file_button",
                    onClick = {
                        showAttachmentTray = false
                        onPickAnyFile()
                    }
                )
                AttachmentActionTile(
                    icon = Icons.Outlined.PhotoCamera,
                    label = "Camera",
                    testTag = "attach_camera_button",
                    onClick = {
                        showAttachmentTray = false
                        onOpenCamera()
                    }
                )
                AttachmentActionTile(
                    icon = Icons.Outlined.Poll,
                    label = "Poll",
                    testTag = "attach_poll_button",
                    onClick = {
                        showAttachmentTray = false
                        onModeChanged(ComposerMode.DECIDE)
                    }
                )
                AttachmentActionTile(
                    icon = Icons.Outlined.Payments,
                    label = "Split",
                    testTag = "attach_split_button",
                    onClick = {
                        showAttachmentTray = false
                        onModeChanged(ComposerMode.SPLIT)
                    }
                )
            }
        }

        // Core iOS WhatsApp Text Input Bar
        if (composerMode == ComposerMode.TEXT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left "+" Attachment Button
                IconButton(
                    onClick = { showAttachmentTray = !showAttachmentTray },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("composer_attach_button")
                ) {
                    Icon(
                        imageVector = if (showAttachmentTray) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = "Attachments",
                        tint = tokens.accentDeep,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Rounded Pill Text Input
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = tokens.inputFill,
                    border = BorderStroke(0.75.dp, tokens.hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.inkTertiary
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = onTextChanged,
                            maxLines = 5,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.inkPrimary),
                            cursorBrush = SolidColor(tokens.accentDeep),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (text.isNotBlank()) onSendText()
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_input_field")
                        )
                    }
                }

                // Right Camera (when empty) OR Deep Accent Circular Send Button (when typing)
                AnimatedContent(
                    targetState = text.isNotBlank(),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "send_or_camera"
                ) { hasText ->
                    if (hasText) {
                        Surface(
                            onClick = onSendText,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("send_message_button"),
                            shape = CircleShape,
                            color = tokens.accentDeep
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = onOpenCamera,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("composer_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Camera",
                                tint = tokens.accentDeep,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentActionTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Surface(
            modifier = Modifier.size(46.dp),
            shape = CircleShape,
            color = tokens.white,
            border = BorderStroke(1.dp, tokens.accentSoft)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tokens.accentDeep,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.inkSecondary
        )
    }
}

@Composable
private fun InlinePollComposer(
    onPost: (String, List<String>) -> Unit,
    onCancel: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.surfaceTint)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Create Poll", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = tokens.inkSecondary)
            }
        }
        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            placeholder = { Text("Ask a question…") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = opt1,
                onValueChange = { opt1 = it },
                placeholder = { Text("Option 1") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = opt2,
                onValueChange = { opt2 = it },
                placeholder = { Text("Option 2") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = opt3,
            onValueChange = { opt3 = it },
            placeholder = { Text("Option 3 (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val opts = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotEmpty() }
                if (question.isNotBlank() && opts.size >= 2) onPost(question.trim(), opts)
            },
            enabled = question.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank(),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Send Poll")
        }
    }
}

@Composable
private fun InlineSplitComposer(
    onPost: (String, Double) -> Unit,
    onCancel: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.surfaceTint)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Split Expense", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = tokens.inkSecondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Dinner, flight…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                placeholder = { Text("0.00") },
                prefix = { Text("$", fontWeight = FontWeight.SemiBold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Button(
            onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                if (title.isNotBlank() && amt > 0.0) onPost(title.trim(), amt)
            },
            enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.accentDeep, contentColor = Color.White),
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Send Split")
        }
    }
}
