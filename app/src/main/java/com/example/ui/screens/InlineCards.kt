package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DecryptedMessage
import com.example.data.FileAttachmentData
import com.example.data.formatFileSize
import com.example.ui.adaptive.RoomVisualSystem
import com.example.ui.theme.LocalCoeurTokens

@Composable
fun DecisionPollCard(
    message: DecryptedMessage,
    myHandle: String,
    visual: RoomVisualSystem,
    onVote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    val poll = payload.pollCard ?: return
    val isFromMe = payload.isFromMe

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .testTag("poll_card_${message.id}"),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isFromMe) 18.dp else 4.dp,
                bottomEnd = if (isFromMe) 4.dp else 18.dp
            ),
            color = if (isFromMe) tokens.outgoingBubble else tokens.white,
            border = BorderStroke(0.75.dp, if (isFromMe) tokens.accentSoft else tokens.hairline),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Poll, contentDescription = null, tint = tokens.accentDeep, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Poll · ${poll.totalVotes} vote${if (poll.totalVotes == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accentDeep
                    )
                }

                Text(
                    text = poll.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.inkPrimary
                )

                poll.options.forEach { opt ->
                    val voted = opt.voters.contains(myHandle)
                    val fraction = if (poll.totalVotes > 0) opt.voters.size.toFloat() / poll.totalVotes else 0f
                    Surface(
                        onClick = { onVote(opt.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.white,
                        border = BorderStroke(
                            width = if (voted) 1.5.dp else 0.75.dp,
                            color = if (voted) tokens.accentDeep else tokens.hairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("poll_option_${opt.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (voted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (voted) tokens.accentDeep else tokens.inkTertiary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = tokens.inkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = opt.voters.size.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.inkSecondary
                                )
                            }
                            if (poll.totalVotes > 0) {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(tokens.inputFill)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (voted) tokens.accentDeep else tokens.accentSoft)
                                    )
                                }
                            }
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
    visual: RoomVisualSystem,
    onToggleSettled: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    val split = payload.splitCard ?: return
    val isFromMe = payload.isFromMe
    val totalStr = "${split.currencySymbol}${"%.2f".format(split.totalCents / 100.0)}"

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .testTag("split_card_${message.id}"),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isFromMe) 18.dp else 4.dp,
                bottomEnd = if (isFromMe) 4.dp else 18.dp
            ),
            color = if (isFromMe) tokens.outgoingBubble else tokens.white,
            border = BorderStroke(0.75.dp, if (isFromMe) tokens.accentSoft else tokens.hairline),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = split.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = totalStr,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.accentDeep
                    )
                }
                HorizontalDivider(color = tokens.hairline)
                split.participants.forEach { p ->
                    val shareStr = "${split.currencySymbol}${"%.2f".format(p.shareCents / 100.0)}"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleSettled(p.handle) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (p.settled) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (p.settled) tokens.accentDeep else tokens.inkTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "@${p.handle}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = shareStr,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (p.settled) tokens.accentDeep else tokens.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CapturedPhotoCard(
    message: DecryptedMessage,
    visual: RoomVisualSystem,
    onSaveAttachment: (FileAttachmentData) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    val file = payload.fileAttachment ?: return
    val isFromMe = payload.isFromMe
    val bitmap = remember(file.inlineBase64) {
        try {
            val bytes = Base64.decode(file.inlineBase64 ?: "", Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 270.dp)
                .testTag("photo_card_${file.transferId}"),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isFromMe) 18.dp else 4.dp,
                bottomEnd = if (isFromMe) 4.dp else 18.dp
            ),
            color = if (isFromMe) tokens.outgoingBubble else tokens.white,
            border = BorderStroke(0.75.dp, if (isFromMe) tokens.accentSoft else tokens.hairline),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = file.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatFileSize(file.fileSizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onSaveAttachment(file) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "Save photo", tint = tokens.accentDeep, modifier = Modifier.size(18.dp))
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
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    val file = payload.fileAttachment ?: return
    val isFromMe = payload.isFromMe
    val ext = file.fileName.substringAfterLast('.', "FILE").uppercase().take(5)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .testTag("file_card_${file.transferId}"),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isFromMe) 18.dp else 4.dp,
                bottomEnd = if (isFromMe) 4.dp else 18.dp
            ),
            color = if (isFromMe) tokens.outgoingBubble else tokens.white,
            border = BorderStroke(0.75.dp, if (isFromMe) tokens.accentSoft else tokens.hairline),
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.white,
                    border = BorderStroke(1.dp, tokens.accentSoft)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.accentDeep
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = file.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatFileSize(file.fileSizeBytes)} · Encrypted",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.inkSecondary
                    )
                }

                Surface(
                    onClick = { onSaveAttachment(file) },
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("download_file_${file.transferId}"),
                    shape = CircleShape,
                    color = tokens.accentDeep
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download file",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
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
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.white.copy(alpha = 0.92f),
            border = BorderStroke(0.75.dp, tokens.hairline),
            shadowElevation = 0.5.dp
        ) {
            Text(
                text = payload.body,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.inkSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun RelayCipherEnvelopeCard(
    message: DecryptedMessage,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    val env = message.outerEnvelope
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = tokens.white,
        border = BorderStroke(1.dp, tokens.accentSoft)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "SEALED ENVELOPE · ${env.payloadByteCount}B",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentDeep
            )
            Text(
                text = "TOKEN ${env.ephemeralRoutingToken.take(24)}…",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary
            )
            Text(
                text = env.ciphertextBase64.take(64) + "…",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
