package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.MessageDirection
import com.example.data.local.RawMessageEntity
import com.example.ui.CloudSyncState
import com.example.ui.IntakeUiState
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.ChatCanvas
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.GlassEdgeShadow
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftInputFill
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedTint
import com.example.ui.theme.WhatsAppBubbleOut
import com.example.ui.theme.WhatsAppGreen
import com.example.util.TWILIO_SANDBOX_DISPLAY
import com.example.util.WhatsAppIntents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun LiveWhatsAppPanel(
    messages: List<RawMessageEntity>,
    intakeState: IntakeUiState,
    cloudSyncState: CloudSyncState,
    onSyncWebhook: () -> Unit,
    onPasteClipboard: (String?) -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val isParsing = intakeState is IntakeUiState.Loading
    val isSyncing = cloudSyncState is CloudSyncState.Syncing

    LaunchedEffect(messages.size, isParsing) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val syncSubtitle = when {
        isParsing -> "Parsing forwarded message with Gemini…"
        cloudSyncState is CloudSyncState.Syncing -> "Syncing live messages from Supabase…"
        cloudSyncState is CloudSyncState.Status -> cloudSyncState.message
        else -> "Live sync · $TWILIO_SANDBOX_DISPLAY"
    }
    val syncColor = when {
        isParsing -> PendingAmber
        cloudSyncState is CloudSyncState.Status && cloudSyncState.isWarning -> PendingAmber
        cloudSyncState is CloudSyncState.Status -> ActiveGreen
        else -> InkMuted
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live WhatsApp",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(
                    text = syncSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = syncColor,
                    maxLines = 2
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_intake_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close Live WhatsApp",
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Primary Actions: Sync + Open real WhatsApp chat
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onSyncWebhook,
                enabled = !isSyncing,
                color = InkPrimary,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .testTag("sync_webhook_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 1.8.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Sync,
                            contentDescription = "Sync live WhatsApp messages",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSyncing) "Syncing…" else "Sync Now",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            Surface(
                onClick = { WhatsAppIntents.openWhatsAppSandbox(context) },
                color = SoftInputFill,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .testTag("open_whatsapp_sandbox_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open WhatsApp",
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open WhatsApp",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
            }
        }

        // Real WhatsApp forward / paste helper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Or Share → CURA from any chat",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = {
                    val clipText = WhatsAppIntents.readClipboardText(context)
                    onPasteClipboard(clipText)
                },
                enabled = !isParsing,
                color = SoftInputFill,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .testTag("paste_clipboard_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Paste",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
            }
        }

        HorizontalDivider(color = GlassDivider, thickness = 1.dp)

        // Live synced message history
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ChatCanvas)
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No WhatsApp messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Send an order, blocker, or rate update on WhatsApp to $TWILIO_SANDBOX_DISPLAY, then tap Sync Now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Auto-refreshes every 20s while open.",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        LiveChatBubble(
                            message = msg,
                            onReplyInWhatsApp = { WhatsAppIntents.replyInWhatsApp(context, msg.body) }
                        )
                    }
                    if (isParsing) {
                        item(key = "parsing_bubble") { ParsingBubble() }
                    }
                }
            }
        }

        if (intakeState is IntakeUiState.Error) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UrgentRedTint)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = intakeState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = UrgentRed,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismissError,
                    modifier = Modifier.testTag("dismiss_intake_error_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss error",
                        tint = UrgentRed,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = GlassDivider, thickness = 1.dp)

        // Quiet footer showing connected backend endpoint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureWhite)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "cura-whatsapp-webhook.vercel.app",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
            Text(
                text = "${messages.size} msg${if (messages.size == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun LiveChatBubble(
    message: RawMessageEntity,
    onReplyInWhatsApp: () -> Unit
) {
    val isInbound = message.direction == MessageDirection.INBOUND.name
    val senderLabel = message.senderPhone
        .removePrefix("whatsapp:")
        .takeIf { it.isNotBlank() && it != "whatsapp-share" && it != "unknown" }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isInbound) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isInbound) 18.dp else 4.dp,
                        bottomEnd = if (isInbound) 4.dp else 18.dp
                    )
                )
                .background(if (isInbound) WhatsAppBubbleOut else PureWhite)
                .then(
                    if (!isInbound) {
                        Modifier.border(
                            1.dp,
                            GlassEdgeShadow,
                            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
                        )
                    } else Modifier
                )
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isInbound && senderLabel != null) {
                Text(
                    text = senderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = WhatsAppGreen,
                    fontWeight = FontWeight.Medium
                )
            } else if (!isInbound && !message.routeBadge.isNullOrBlank()) {
                val badgeColor = when {
                    message.routeBadge.contains("0 AI", ignoreCase = true) -> ActiveGreen
                    message.routeBadge.contains("Guardrail", ignoreCase = true) ||
                        message.routeBadge.contains("Awaiting", ignoreCase = true) -> PendingAmber
                    message.routeBadge.contains("Error", ignoreCase = true) -> UrgentRed
                    else -> InkMuted
                }
                Text(
                    text = message.routeBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Medium
                )
            }

            Text(text = message.body, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatIstTime(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )

                if (!isInbound && !message.routeBadge.orEmpty().contains("Error", ignoreCase = true)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onReplyInWhatsApp)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Forward on WhatsApp",
                            tint = WhatsAppGreen,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "WhatsApp",
                            style = MaterialTheme.typography.labelSmall,
                            color = WhatsAppGreen,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParsingBubble() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(PureWhite)
                .border(1.dp, GlassEdgeShadow, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(color = InkPrimary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            Text(text = "Extracting with Gemini…", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
    }
}

private fun formatIstTime(millis: Long): String {
    val sdf = SimpleDateFormat("hh:mm a", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    return sdf.format(Date(millis))
}
