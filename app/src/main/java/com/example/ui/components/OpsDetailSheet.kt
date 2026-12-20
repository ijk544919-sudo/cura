package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.OpsType
import com.example.data.local.TeamMemberEntity
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.ChatCanvas
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftInputFill
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.WhatsAppGreen
import com.example.util.WhatsAppIntents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpsDetailSheet(
    item: OpsItemEntity,
    teamMembers: List<TeamMemberEntity>,
    onAssignOwner: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit,
    onComplete: () -> Unit,
    onReopen: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isPending = item.opsStatus == OpsStatus.PENDING_CONFIRM
    val isClosed = item.opsStatus == OpsStatus.COMPLETED || item.opsStatus == OpsStatus.DISCARDED

    val matchedMember = teamMembers.firstOrNull {
        it.name.equals(item.owner, ignoreCase = true)
    }

    val dotColor = when {
        isPending -> PendingAmber
        item.opsStatus == OpsStatus.COMPLETED -> ActiveGreen
        item.opsStatus == OpsStatus.DISCARDED -> InkMuted
        item.opsType == OpsType.BLOCKER -> UrgentRed
        item.opsType == OpsType.RATE_CHANGE -> PendingAmber
        else -> ActiveGreen
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "${item.type.replace('_', ' ')} · ${item.status.replace('_', ' ')}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                Text(
                    text = item.partyName ?: item.type.replace('_', ' '),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkSecondary
                )
            }

            // Raw Hinglish WhatsApp Quote
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ChatCanvas)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Raw WhatsApp message",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
                Text(
                    text = "“${item.rawText}”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
            }

            // 1-Tap Reassign Worker Strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Assign worker (no app install needed for them)",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val workerNames = (teamMembers.map { it.name } + "Unassigned").distinct()
                    workerNames.forEach { worker ->
                        val selected = item.owner.equals(worker, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (selected) InkPrimary else SoftInputFill)
                                .clickable { onAssignOwner(worker) }
                                .padding(horizontal = 14.dp)
                                .testTag("assign_chip_${worker.replace(' ', '_').lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = worker,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) Color.White else InkPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Details Table
            Column {
                if (!item.quantity.isNullOrBlank()) DetailRow("Quantity", item.quantity)
                if (item.estimatedAmountInr != null && item.estimatedAmountInr > 0L) {
                    DetailRow("Est. Value", WhatsAppIntents.formatInr(item.estimatedAmountInr), isMono = true)
                }
                if (!item.oldRate.isNullOrBlank() || !item.newRate.isNullOrBlank()) {
                    val rateText = when {
                        !item.oldRate.isNullOrBlank() && !item.newRate.isNullOrBlank() ->
                            "${item.oldRate} → ${item.newRate}"
                        !item.newRate.isNullOrBlank() -> item.newRate
                        else -> item.oldRate.orEmpty()
                    }
                    DetailRow("Rate", rateText, isMono = true)
                }
                item.dueAtMillis?.let { due ->
                    DetailRow("Deadline (IST)", formatIstDateTime(due), isMono = true)
                }
                DetailRow("AI Confidence", "${(item.confidence * 100).toInt()}%", isMono = true)
                DetailRow("Source", item.modelTag, showDivider = false)
            }

            // Direct Worker Assignment & Reply on real WhatsApp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        WhatsAppIntents.assignTaskToWorker(
                            context = context,
                            workerPhone = matchedMember?.phone,
                            workerName = item.owner,
                            item = item
                        )
                    },
                    shape = RoundedCornerShape(100.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("sheet_assign_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (item.owner == "Unassigned") "Send Task" else "Send to ${item.owner}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        val reply = WhatsAppIntents.buildReplyMessage(item)
                        WhatsAppIntents.replyInWhatsApp(context, reply)
                    },
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("sheet_reply_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Receipt", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Status actions
            when {
                isPending -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(
                            onClick = {
                                onDiscard()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text("Dismiss", color = InkSecondary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                onConfirm()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(100.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = InkPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                        ) {
                            Text("Confirm Live", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                isClosed -> {
                    OutlinedButton(
                        onClick = {
                            onReopen()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Move Back to Active", color = InkPrimary)
                    }
                }
                else -> {
                    OutlinedButton(
                        onClick = {
                            onComplete()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Mark Done", color = InkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    isMono: Boolean = false,
    showDivider: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        Text(
            text = value,
            style = if (isMono) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
            fontWeight = FontWeight.Medium
        )
    }
    if (showDivider) HorizontalDivider(color = GlassDivider, thickness = 1.dp)
}

private fun formatIstDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    return sdf.format(Date(millis))
}
