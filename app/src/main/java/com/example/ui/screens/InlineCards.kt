package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.adaptive.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdaptiveMessageCard(
    message: DecryptedMessage,
    visual: RoomVisualSystem,
    currentTimeMs: Long,
    roomBurnTtlSeconds: Int?,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload
    val isFromMe = payload?.isFromMe == true
    val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date(message.createdAtMs))

    val remainingMs = message.expiresAtMs?.let { (it - currentTimeMs).coerceAtLeast(0L) }
    val totalTtlMs = ((roomBurnTtlSeconds ?: 120) * 1000L).coerceAtLeast(1000L)
    val burnFraction = remainingMs?.let { (it.toFloat() / totalTtlMs.toFloat()).coerceIn(0f, 1f) }

    val bubbleBg = if (isFromMe) visual.outgoingBubble else visual.incomingBubble
    val bubbleFg = if (isFromMe) visual.onOutgoing else visual.onSurface
    val isDarkBubble = bubbleBg == DarkTexturedGrain || bubbleBg == StudioCobalt || bubbleBg == Color(0xFF2B1715)
    val bubbleShape = RoundedCornerShape(
        topStart = visual.cardCornerRadius,
        topEnd = visual.cardCornerRadius,
        bottomStart = if (isFromMe) visual.cardCornerRadius else 4.dp,
        bottomEnd = if (isFromMe) 4.dp else visual.cardCornerRadius
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 314.dp)
                .drawBehind {
                    val off = 2.5.dp.toPx()
                    drawRoundRect(
                        color = StudioInk.copy(alpha = 0.65f),
                        topLeft = Offset(off, off),
                        size = size,
                        cornerRadius = CornerRadius(visual.cardCornerRadius.toPx(), visual.cardCornerRadius.toPx())
                    )
                }
        ) {
            Surface(
                modifier = Modifier
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = visual.springDamping,
                            stiffness = visual.springStiffness
                        )
                    ),
                shape = bubbleShape,
                color = bubbleBg,
                border = BorderStroke(visual.borderWidth, visual.borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .editorialSurfaceGrain(grainAlpha = 0.038f, isDark = isDarkBubble)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!isFromMe && payload != null) {
                        Text(
                            text = "@${payload.trueSenderHandle}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isDarkBubble) WarmSand else StudioCobalt
                        )
                    }

                    Text(
                        text = payload?.body ?: "Encrypted message",
                        style = MaterialTheme.typography.bodyLarge,
                        color = bubbleFg
                    )

                    if (remainingMs != null && burnFraction != null) {
                        val animatedProgress by animateFloatAsState(
                            targetValue = burnFraction,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "burn_progress"
                        )
                        val secs = (remainingMs / 1000L).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (secs <= 30) BurnEmber else BurnAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "%02d:%02d".format(secs / 60, secs % 60),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (secs <= 30) BurnEmber else BurnAmber
                                )
                            }
                            Text(text = timeText, style = MaterialTheme.typography.labelSmall, color = bubbleFg.copy(alpha = 0.68f))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .background(if (secs <= 30) BurnEmber else BurnAmber)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = bubbleFg.copy(alpha = 0.52f),
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleFg.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageMessageCard(
    message: DecryptedMessage,
    visual: RoomVisualSystem,
    onSaveAttachment: (FileAttachmentData) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload ?: return
    val attachment = payload.fileAttachment ?: return
    val isFromMe = payload.isFromMe
    val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date(message.createdAtMs))

    val imageBitmap = remember(attachment.inlineBase64) {
        try {
            val b64 = attachment.inlineBase64 ?: return@remember null
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val cardBg = if (isFromMe) WarmSand else CreamPaper

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        TactileStudioCard(
            backgroundColor = cardBg,
            borderColor = StudioInk,
            shadowOffset = 3.dp,
            cornerRadius = 14.dp,
            isDarkSurface = false,
            modifier = Modifier.widthIn(max = 282.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = attachment.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 260.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.2.dp, StudioInk, RoundedCornerShape(10.dp))
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AngledPriorityTag(
                            label = "IMG",
                            backgroundColor = StudioCoral,
                            contentColor = StudioInk,
                            angleDegrees = -2f
                        )
                        Text(
                            text = "${formatFileSize(attachment.fileSizeBytes)} • $timeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamPaperMuted
                        )
                    }
                    IconButton(
                        onClick = { onSaveAttachment(attachment) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Save image",
                            tint = StudioInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FileAttachmentCard(
    message: DecryptedMessage,
    visual: RoomVisualSystem,
    onSaveAttachment: (FileAttachmentData) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload ?: return
    val file = payload.fileAttachment ?: return
    val isFromMe = payload.isFromMe
    val ext = file.fileName.substringAfterLast('.', "FILE").uppercase().take(5)

    val cardBg = if (isFromMe) StudioCobalt else CreamPaper
    val fg = if (isFromMe) CreamPaper else StudioInk
    val muted = if (isFromMe) Color(0xFFD0E1FA) else CreamPaperMuted

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        TactileStudioCard(
            backgroundColor = cardBg,
            borderColor = StudioInk,
            shadowOffset = 3.dp,
            cornerRadius = 14.dp,
            isDarkSurface = isFromMe,
            modifier = Modifier
                .widthIn(max = 316.dp)
                .testTag("file_card_${file.transferId}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AngledPriorityTag(
                    label = ext,
                    backgroundColor = if (isFromMe) WarmSand else StudioCoral,
                    contentColor = StudioInk,
                    angleDegrees = -3.2f
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = file.fileName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatFileSize(file.fileSizeBytes)} • ${file.sha256Prefix.take(8)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                }

                IconButton(
                    onClick = { onSaveAttachment(file) },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("download_file_${file.transferId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Download file",
                        tint = fg
                    )
                }
            }
        }
    }
}

@Composable
fun EpochEventBanner(
    message: DecryptedMessage,
    visual: RoomVisualSystem,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload ?: return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = DarkTexturedGrain.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, RelayPhosphorMint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = RelayPhosphorMint, modifier = Modifier.size(14.dp))
                Text(
                    text = payload.body,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite
                )
            }
            DotMatrixGraphic(
                rows = 2,
                columns = 4,
                activeColor = RelayPhosphorMint,
                inactiveColor = ChalkWhite.copy(alpha = 0.15f),
                dotSize = 2.4.dp,
                spacing = 2.dp
            )
        }
    }
}

@Composable
fun DecisionPollCard(
    message: DecryptedMessage,
    myHandle: String,
    onVote: (optionId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload ?: return
    val poll = payload.pollCard ?: return
    val block = AdaptiveVisualEngine.resolveCardBlock(poll.cardTone)
    val totalVotes = poll.totalVotes

    TactileStudioCard(
        backgroundColor = block.background,
        borderColor = block.borderColor,
        shadowOffset = 4.dp,
        cornerRadius = 16.dp,
        isDarkSurface = block.isDarkSurface,
        modifier = modifier.testTag("decision_poll_card_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AngledPriorityTag(
                    label = poll.tagLabel,
                    backgroundColor = block.tagBackground,
                    contentColor = block.tagForeground,
                    angleDegrees = -2.4f
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotMatrixGraphic(
                        rows = 2,
                        columns = 5,
                        activeColor = block.onBackground.copy(alpha = 0.7f),
                        inactiveColor = block.onBackground.copy(alpha = 0.18f),
                        patternSeed = totalVotes + 5,
                        dotSize = 2.8.dp,
                        spacing = 2.2.dp
                    )
                    StampedStatusPill(
                        text = "${"%02d".format(totalVotes)} ${if (totalVotes == 1) "VOTE" else "VOTES"}",
                        accentColor = block.onBackground,
                        backgroundColor = block.trackColor,
                        borderColor = block.borderColor.copy(alpha = 0.55f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "GROUP DECISION",
                    style = MaterialTheme.typography.labelSmall,
                    color = block.secondaryText
                )
                Text(
                    text = poll.question,
                    style = MaterialTheme.typography.headlineLarge,
                    color = block.onBackground
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                poll.options.forEach { option ->
                    val isSelected = option.voters.contains(myHandle)
                    val fraction = if (totalVotes > 0) option.voters.size.toFloat() / totalVotes.toFloat() else 0f
                    val animatedWidth by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "poll_bar_${option.id}"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(block.trackColor)
                            .border(
                                width = if (isSelected) 2.dp else 1.2.dp,
                                color = if (isSelected) block.onBackground else block.borderColor.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onVote(option.id) }
                            .testTag("poll_option_${option.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .fillMaxWidth(animatedWidth)
                                .background(block.fillColor.copy(alpha = if (isSelected) 0.25f else 0.13f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = block.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = block.onBackground
                                )
                            }
                            Text(
                                text = "${(fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = block.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseSplitCard(
    message: DecryptedMessage,
    onToggleSettled: (participantHandle: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val payload = message.innerPayload ?: return
    val split = payload.splitCard ?: return
    val block = AdaptiveVisualEngine.resolveCardBlock(split.cardTone)
    val totalFormatted = formatCents(split.totalCents, split.currencySymbol)
    val settledFraction = if (split.participants.isNotEmpty()) {
        split.settledCount.toFloat() / split.participants.size.toFloat()
    } else 0f

    val animatedSettled by animateFloatAsState(
        targetValue = settledFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "split_settled"
    )

    TactileStudioCard(
        backgroundColor = block.background,
        borderColor = block.borderColor,
        shadowOffset = 4.dp,
        cornerRadius = 16.dp,
        isDarkSurface = block.isDarkSurface,
        modifier = modifier.testTag("expense_split_card_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AngledPriorityTag(
                        label = "EXPENSE SPLIT",
                        backgroundColor = block.tagBackground,
                        contentColor = block.tagForeground,
                        angleDegrees = 2.0f
                    )
                    Text(
                        text = split.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = block.onBackground
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = totalFormatted,
                        style = MaterialTheme.typography.displayMedium,
                        color = block.onBackground
                    )
                    StampedStatusPill(
                        text = "${split.settledCount}/${split.participants.size} PAID",
                        accentColor = block.onBackground,
                        backgroundColor = block.trackColor,
                        borderColor = block.borderColor.copy(alpha = 0.5f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(block.trackColor)
                    .border(1.dp, block.borderColor.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedSettled)
                        .fillMaxHeight()
                        .background(block.fillColor)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                split.participants.forEach { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(block.trackColor)
                            .border(1.dp, block.borderColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable { onToggleSettled(person.handle) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("split_participant_${person.handle}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = person.displayName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = block.onBackground
                            )
                            Text(
                                text = formatCents(person.shareCents, split.currencySymbol),
                                style = MaterialTheme.typography.labelMedium,
                                color = block.secondaryText
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (person.settled) block.tagBackground else Color.Transparent,
                            border = BorderStroke(1.2.dp, block.onBackground)
                        ) {
                            Text(
                                text = if (person.settled) "PAID" else "SETTLE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (person.settled) block.tagForeground else block.onBackground,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCents(cents: Int, symbol: String): String {
    val dollars = cents / 100
    val rem = cents % 100
    return "$symbol$dollars.${"%02d".format(rem)}"
}
