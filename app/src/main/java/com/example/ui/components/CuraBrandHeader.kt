package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.UrgentRed
import com.example.util.WhatsAppIntents

@Composable
fun CuraBrandHeader(
    trackedValueInr: Long,
    onOpenTeam: () -> Unit,
    onOpenAuditLog: () -> Unit,
    onSyncWebhook: () -> Unit,
    onClearBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp), highOpacity = false, elevation = 12.dp)
            .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CURA",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(ActiveGreen)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Live",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
            if (trackedValueInr > 0L) {
                Text(
                    text = "Tracked ${WhatsAppIntents.formatInr(trackedValueInr)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(PureWhite.copy(alpha = 0.72f))
                    .clickable(onClick = onOpenTeam)
                    .padding(horizontal = 12.dp)
                    .testTag("header_team_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = "Team directory",
                    tint = InkPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Team",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("header_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "More options",
                        tint = InkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(PureWhite)
                ) {
                    DropdownMenuItem(
                        text = { Text("Audit Log", color = InkPrimary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = InkSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenAuditLog()
                        },
                        modifier = Modifier.testTag("menu_audit_log")
                    )
                    DropdownMenuItem(
                        text = { Text("How CURA Works", color = InkPrimary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = InkSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            showGuideDialog = true
                        },
                        modifier = Modifier.testTag("menu_guide")
                    )
                    HorizontalDivider(color = GlassDivider)
                    DropdownMenuItem(
                        text = { Text("Sync WhatsApp", color = InkPrimary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Sync, contentDescription = null, tint = ActiveGreen)
                        },
                        onClick = {
                            menuExpanded = false
                            onSyncWebhook()
                        },
                        modifier = Modifier.testTag("menu_sync_whatsapp")
                    )
                    DropdownMenuItem(
                        text = { Text("Clear Board", color = UrgentRed) },
                        leadingIcon = {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = UrgentRed)
                        },
                        onClick = {
                            menuExpanded = false
                            onClearBoard()
                        },
                        modifier = Modifier.testTag("menu_clear_board")
                    )
                }
            }
        }
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            containerColor = PureWhite,
            title = {
                Text("How CURA Works", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GuideLine("1. Live WhatsApp Sync", "Messages sent to +1 737 250 8034 hit your Twilio/Supabase webhook and sync live into CURA.")
                    GuideLine("2. Assign Workers (No App Needed)", "Open any card to reassign a worker from Team and tap Assign on WhatsApp.")
                    GuideLine("3. Ask CURA AI Agent", "Tap Ask CURA in the glass dock to query orders, ₹ spending, rate hikes, or worker workload.")
                    GuideLine("4. Zero-AI Guardrails", "Rate changes wait for confirmation. Reply YES on WhatsApp or tap Confirm to push live.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showGuideDialog = false },
                    modifier = Modifier.testTag("close_guide_button")
                ) {
                    Text("Got it", color = InkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun GuideLine(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = InkMuted)
    }
}
