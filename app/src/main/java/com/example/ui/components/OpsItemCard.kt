package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.OpsType
import com.example.ui.AT_RISK_WINDOW_MS
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.GlassFillSubtle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberTint
import com.example.ui.theme.SoftInputFill
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedTint
import com.example.util.WhatsAppIntents
import kotlin.math.abs

@Composable
fun OpsItemCard(
    item: OpsItemEntity,
    nowMillis: Long,
    rawExpanded: Boolean,
    onCardClick: () -> Unit,
    onToggleRaw: () -> Unit,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit,
    onComplete: () -> Unit,
    onReopen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPending = item.opsStatus == OpsStatus.PENDING_CONFIRM
    val isCompleted = item.opsStatus == OpsStatus.COMPLETED
    val isDiscarded = item.opsStatus == OpsStatus.DISCARDED

    val dotColor = when {
        isPending -> PendingAmber
        isCompleted -> ActiveGreen
        isDiscarded -> InkMuted
        item.opsType == OpsType.BLOCKER -> UrgentRed
        item.opsType == OpsType.RATE_CHANGE -> PendingAmber
        else -> ActiveGreen
    }

    val categoryLabel = when {
        isPending -> "Pending confirm"
        isCompleted -> "Done"
        isDiscarded -> "Dismissed"
        item.opsType == OpsType.ORDER -> "Order"
        item.opsType == OpsType.BLOCKER -> "Blocker"
        else -> "Rate Change"
    }

    val remainingMillis = item.dueAtMillis?.let { it - nowMillis }
    val isAtRisk = !isCompleted && !isDiscarded && remainingMillis != null &&
        remainingMillis <= AT_RISK_WINDOW_MS

    val metadataParts = buildList {
        add(item.owner)
        if (!item.quantity.isNullOrBlank()) add(item.quantity)
        if (item.estimatedAmountInr != null && item.estimatedAmountInr > 0L) {
            add(WhatsAppIntents.formatInr(item.estimatedAmountInr))
        }
    }

    val rateDeltaText = when {
        !item.oldRate.isNullOrBlank() && !item.newRate.isNullOrBlank() ->
            "${item.oldRate} → ${item.newRate}"
        !item.newRate.isNullOrBlank() -> item.newRate
        else -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp), highOpacity = true, elevation = 10.dp)
            .clickable(onClick = onCardClick)
            .padding(20.dp)
            .testTag("ops_card_${item.id}")
    ) {
        // Row 1: Single 6dp semantic dot + muted category label | tabular mono countdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPending) PendingAmber else InkSecondary,
                    fontWeight = FontWeight.Medium
                )
            }

            if (remainingMillis != null && !isCompleted && !isDiscarded) {
                Text(
                    text = formatCountdown(remainingMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAtRisk) UrgentRed else InkMuted,
                    fontWeight = if (isAtRisk) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = if (isAtRisk) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(UrgentRedTint)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    } else {
                        Modifier
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Row 2: Focal Point — Party Name + clean 2-line summary
        Text(
            text = item.partyName ?: categoryLabel,
            style = MaterialTheme.typography.titleLarge,
            color = if (isDiscarded) InkMuted else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isDiscarded) InkMuted else InkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Row 3: Quiet inline metadata separated by middle dots
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = metadataParts.joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (rateDeltaText != null) {
                Text(
                    text = rateDeltaText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPending) PendingAmber else InkPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isPending) PendingAmberTint else SoftInputFill)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = rawExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassFillSubtle)
                    .padding(12.dp)
            ) {
                Text(
                    text = "“${item.rawText}”",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = GlassDivider, thickness = 1.dp)
        Spacer(modifier = Modifier.height(6.dp))

        // Row 4: Footer Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleRaw)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("toggle_raw_${item.id}"),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (rawExpanded) "Hide WhatsApp" else "View WhatsApp",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium
                )
            }

            when {
                isPending -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            onClick = onDiscard,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("discard_btn_${item.id}")
                        ) {
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary
                            )
                        }
                        Button(
                            onClick = onConfirm,
                            shape = RoundedCornerShape(100.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = InkPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("confirm_btn_${item.id}")
                        ) {
                            Text("Confirm", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                isCompleted || isDiscarded -> {
                    Surface(
                        onClick = onReopen,
                        color = SoftInputFill,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("reopen_btn_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Reopen",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }
                else -> {
                    Surface(
                        onClick = onComplete,
                        color = SoftInputFill,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("complete_btn_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Mark Done",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCountdown(remainingMs: Long): String {
    val overdue = remainingMs < 0
    val totalSec = abs(remainingMs) / 1000L
    val days = totalSec / 86_400L
    val hours = (totalSec % 86_400L) / 3_600L
    val mins = (totalSec % 3_600L) / 60L

    val core = when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
    return if (overdue) "Overdue $core" else core
}
