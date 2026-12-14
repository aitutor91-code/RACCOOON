package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CardTone
import com.example.ui.adaptive.*
import com.example.ui.theme.*
import com.example.viewmodel.ComposerMode

/**
 * Flush, zero-gap adaptive composer bar styled in the Cutting-Mat Studio system.
 * Supports text, CameraX capture, any file up to 4 GB, media picker, and inline /decide or /split cards.
 */
@Composable
fun AdaptiveComposerBar(
    visual: RoomVisualSystem,
    mode: ComposerMode,
    text: String,
    participantCount: Int,
    onTextChanged: (String) -> Unit,
    onModeChanged: (ComposerMode) -> Unit,
    onSendText: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickAnyFile: () -> Unit,
    onPickMedia: () -> Unit,
    onPostPoll: (question: String, options: List<String>, tone: CardTone) -> Unit,
    onPostSplit: (title: String, amountDollars: Double, tone: CardTone) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAttachTray by remember { mutableStateOf(false) }

    val barBg = if (visual.surface == CreamPaper || visual.surface == WarmSand) CreamPaper else DarkTexturedGrain
    val barFg = if (barBg == CreamPaper) StudioInk else ChalkWhite
    val barBtnBg = if (barBg == CreamPaper) WarmSand else DarkTexturedElevated
    val fieldBg = if (barBg == CreamPaper) EditorialCardCream else ObsidianSurface
    val fieldMuted = if (barBg == CreamPaper) CreamPaperMuted else SilverMuted

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .editorialSurfaceGrain(grainAlpha = 0.04f, isDark = barBg == DarkTexturedGrain)
            // Takes MAX(ime, navigationBars) instead of stacking them — eliminates keyboard gap!
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
        HorizontalDivider(thickness = 1.5.dp, color = StudioInk)

        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                        fadeOut(spring(stiffness = Spring.StiffnessHigh))
                },
                label = "composer_morph"
            ) { currentMode ->
                when (currentMode) {
                    ComposerMode.TEXT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showAttachTray) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AttachPill(
                                        icon = Icons.Filled.AttachFile,
                                        label = "FILE 4GB",
                                        bg = StudioCobalt,
                                        fg = CreamPaper,
                                        modifier = Modifier.weight(1f).testTag("attach_file_pill"),
                                        onClick = {
                                            showAttachTray = false
                                            onPickAnyFile()
                                        }
                                    )
                                    AttachPill(
                                        icon = Icons.Filled.PhotoLibrary,
                                        label = "MEDIA",
                                        bg = WarmSand,
                                        fg = StudioInk,
                                        modifier = Modifier.weight(1f).testTag("attach_media_pill"),
                                        onClick = {
                                            showAttachTray = false
                                            onPickMedia()
                                        }
                                    )
                                    AttachPill(
                                        icon = Icons.Filled.HowToVote,
                                        label = "VOTE",
                                        bg = StudioCoral,
                                        fg = StudioInk,
                                        modifier = Modifier.weight(1f).testTag("quick_decide_pill"),
                                        onClick = {
                                            showAttachTray = false
                                            onModeChanged(ComposerMode.DECIDE)
                                        }
                                    )
                                    AttachPill(
                                        icon = Icons.Filled.ReceiptLong,
                                        label = "SPLIT",
                                        bg = CreamPaper,
                                        fg = StudioInk,
                                        modifier = Modifier.weight(1f).testTag("quick_split_pill"),
                                        onClick = {
                                            showAttachTray = false
                                            onModeChanged(ComposerMode.SPLIT)
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { showAttachTray = !showAttachTray },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (showAttachTray) StudioCoral else barBtnBg)
                                        .border(1.2.dp, StudioInk, RoundedCornerShape(11.dp))
                                        .testTag("morph_composer_button")
                                ) {
                                    Icon(
                                        imageVector = if (showAttachTray) Icons.Filled.Close else Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.cd_morph_composer),
                                        tint = if (showAttachTray) StudioInk else barFg
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        showAttachTray = false
                                        onOpenCamera()
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(barBtnBg)
                                        .border(1.2.dp, StudioInk, RoundedCornerShape(11.dp))
                                        .testTag("open_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = stringResource(R.string.cd_camera),
                                        tint = barFg,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                OutlinedTextField(
                                    value = text,
                                    onValueChange = onTextChanged,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("message_input_field"),
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.compose_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = fieldMuted,
                                            maxLines = 1
                                        )
                                    },
                                    maxLines = 4,
                                    shape = RoundedCornerShape(11.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = barFg,
                                        unfocusedTextColor = barFg,
                                        focusedBorderColor = StudioCoral,
                                        unfocusedBorderColor = if (barBg == CreamPaper) StudioInk.copy(alpha = 0.45f) else CuttingMatGridMajor,
                                        focusedContainerColor = fieldBg,
                                        unfocusedContainerColor = fieldBg,
                                        cursorColor = StudioCoral
                                    )
                                )

                                Surface(
                                    onClick = onSendText,
                                    enabled = text.isNotBlank(),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("send_message_button"),
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (text.isNotBlank()) StudioCoral else barBtnBg,
                                    border = BorderStroke(1.2.dp, StudioInk)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = stringResource(R.string.cd_send_message),
                                            tint = if (text.isNotBlank()) StudioInk else fieldMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ComposerMode.DECIDE -> {
                        DecisionCardComposer(
                            onCancel = { onModeChanged(ComposerMode.TEXT) },
                            onSubmit = onPostPoll
                        )
                    }

                    ComposerMode.SPLIT -> {
                        ExpenseSplitComposer(
                            participantCount = participantCount,
                            onCancel = { onModeChanged(ComposerMode.TEXT) },
                            onSubmit = onPostSplit
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachPill(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.4.dp, StudioInk)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun DecisionCardComposer(
    onCancel: () -> Unit,
    onSubmit: (question: String, options: List<String>, tone: CardTone) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(CardTone.CORAL) }
    val block = AdaptiveVisualEngine.resolveCardBlock(selectedTone)

    TactileStudioCard(
        backgroundColor = block.background,
        borderColor = StudioInk,
        shadowOffset = 3.dp,
        cornerRadius = 14.dp,
        isDarkSurface = block.isDarkSurface,
        modifier = Modifier.testTag("decision_composer_panel")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AngledPriorityTag(
                    label = "NEW VOTE",
                    backgroundColor = block.tagBackground,
                    contentColor = block.tagForeground,
                    angleDegrees = -2f
                )
                IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = block.onBackground)
                }
            }
            CardToneSelectorRow(selectedTone = selectedTone, onSelect = { selectedTone = it })
            CompactEditorialInput(question, { question = it }, "Question", "poll_question_input")
            CompactEditorialInput(opt1, { opt1 = it }, "Option 1", "poll_opt1_input")
            CompactEditorialInput(opt2, { opt2 = it }, "Option 2", "poll_opt2_input")
            CompactEditorialInput(opt3, { opt3 = it }, "Option 3 (optional)", "poll_opt3_input")

            val canSubmit = question.isNotBlank() && listOf(opt1, opt2, opt3).count { it.isNotBlank() } >= 2
            Button(
                onClick = { onSubmit(question, listOf(opt1, opt2, opt3).filter { it.isNotBlank() }, selectedTone) },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_poll_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioInk, contentColor = CreamPaper)
            ) {
                Text("POST VOTE", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ExpenseSplitComposer(
    participantCount: Int,
    onCancel: () -> Unit,
    onSubmit: (title: String, amountDollars: Double, tone: CardTone) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(CardTone.OCHRE) }
    val block = AdaptiveVisualEngine.resolveCardBlock(selectedTone)

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val ways = participantCount.coerceAtLeast(1)

    TactileStudioCard(
        backgroundColor = block.background,
        borderColor = StudioInk,
        shadowOffset = 3.dp,
        cornerRadius = 14.dp,
        isDarkSurface = block.isDarkSurface,
        modifier = Modifier.testTag("split_composer_panel")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AngledPriorityTag(
                    label = "NEW SPLIT",
                    backgroundColor = block.tagBackground,
                    contentColor = block.tagForeground,
                    angleDegrees = 2f
                )
                IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = block.onBackground)
                }
            }
            CardToneSelectorRow(selectedTone = selectedTone, onSelect = { selectedTone = it })
            CompactEditorialInput(title, { title = it }, "Title", "split_title_input")
            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) amountText = it },
                modifier = Modifier.fillMaxWidth().testTag("split_amount_input"),
                placeholder = { Text("Amount ($)", color = CreamPaperMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
            if (parsedAmount > 0.0) {
                Text(
                    text = "${"$%.2f".format(parsedAmount / ways)} EACH • $ways WAYS",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = block.onBackground
                )
            }
            Button(
                onClick = { onSubmit(title, parsedAmount, selectedTone) },
                enabled = title.isNotBlank() && parsedAmount > 0.0,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_split_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioInk, contentColor = CreamPaper)
            ) {
                Text("POST SPLIT", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CardToneSelectorRow(selectedTone: CardTone, onSelect: (CardTone) -> Unit) {
    val swatches = listOf(
        CardTone.CORAL to StudioCoral,
        CardTone.OCHRE to WarmSand,
        CardTone.COBALT to StudioCobalt,
        CardTone.CREAM to CreamPaper
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        swatches.forEach { (tone, color) ->
            val selected = tone == selectedTone
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(if (selected) 3.dp else 1.2.dp, StudioInk, CircleShape)
                    .clickable { onSelect(tone) }
            )
        }
    }
}

@Composable
private fun CompactEditorialInput(value: String, onValueChange: (String) -> Unit, placeholder: String, testTag: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        placeholder = { Text(placeholder, color = CreamPaperMuted) },
        singleLine = true,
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
}
