package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.BannerTone
import com.example.ui.BoardFilter
import com.example.ui.CuraViewModel
import com.example.ui.FeedbackBanner
import com.example.ui.components.AskCuraSheet
import com.example.ui.components.CuraBrandHeader
import com.example.ui.components.KpiStrip
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiveWhatsAppPanel
import com.example.ui.components.OpsDetailSheet
import com.example.ui.components.OpsItemCard
import com.example.ui.components.TeamDirectorySheet
import com.example.ui.components.liquidGlass
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.ActiveGreenTint
import com.example.ui.theme.GlassEdgeShadow
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedTint
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuraApp(viewModel: CuraViewModel) {
    val opsItems by viewModel.filteredOpsItems.collectAsStateWithLifecycle()
    val allOpsItems by viewModel.allOpsItems.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val teamMembers by viewModel.teamMembers.collectAsStateWithLifecycle()
    val kpi by viewModel.kpi.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val intakeState by viewModel.intakeState.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val expandedRawIds by viewModel.expandedRawIds.collectAsStateWithLifecycle()
    val isIntakeOpen by viewModel.isIntakeOpen.collectAsStateWithLifecycle()
    val isAgentOpen by viewModel.isAgentOpen.collectAsStateWithLifecycle()
    val isTeamOpen by viewModel.isTeamOpen.collectAsStateWithLifecycle()
    val isAuditLogOpen by viewModel.isAuditLogOpen.collectAsStateWithLifecycle()
    val selectedDetailId by viewModel.selectedDetailItemId.collectAsStateWithLifecycle()
    val agentInput by viewModel.agentInput.collectAsStateWithLifecycle()
    val agentMessages by viewModel.agentMessages.collectAsStateWithLifecycle()
    val isAgentThinking by viewModel.isAgentThinking.collectAsStateWithLifecycle()

    val selectedDetailItem = remember(allOpsItems, selectedDetailId) {
        allOpsItems.find { it.id == selectedDetailId }
    }

    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(1_000L)
            value = System.currentTimeMillis()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.syncFromTwilioWebhook(silent = true)
                delay(20_000L)
            }
        }
    }

    LaunchedEffect(banner?.timestamp) {
        if (banner != null) {
            delay(3_600L)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = isIntakeOpen || isAgentOpen || isTeamOpen || isAuditLogOpen || selectedDetailItem != null) {
        when {
            selectedDetailItem != null -> viewModel.closeDetail()
            isAgentOpen -> viewModel.closeAgent()
            isTeamOpen -> viewModel.closeTeam()
            isAuditLogOpen -> viewModel.closeAuditLog()
            isIntakeOpen -> viewModel.closeIntake()
        }
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp
            val gridColumns = when {
                maxWidth >= 960.dp -> 3
                maxWidth >= 600.dp -> 2
                else -> 1
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = 12.dp,
                            bottom = 112.dp // breathing room above floating Liquid Glass dock
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .widthIn(max = 1152.dp)
                            .align(Alignment.TopCenter)
                            .fillMaxSize()
                    ) {
                        // Floating Liquid Glass Header Capsule
                        item(span = { GridItemSpan(gridColumns) }, key = "glass_header") {
                            CuraBrandHeader(
                                trackedValueInr = kpi.trackedValueInr,
                                onOpenTeam = viewModel::openTeam,
                                onOpenAuditLog = viewModel::openAuditLog,
                                onSyncWebhook = { viewModel.syncFromTwilioWebhook(silent = false) },
                                onClearBoard = viewModel::clearBoard
                            )
                        }

                        // Frosted Liquid Glass KPI Bar
                        item(span = { GridItemSpan(gridColumns) }, key = "kpi_strip") {
                            KpiStrip(
                                kpi = kpi,
                                selectedFilter = selectedFilter,
                                onFilterClick = viewModel::selectFilter
                            )
                        }

                        // Floating Segmented Glass Filter Capsule
                        item(span = { GridItemSpan(gridColumns) }, key = "filter_bar") {
                            GlassFilterBar(
                                selectedFilter = selectedFilter,
                                onSelect = viewModel::selectFilter
                            )
                        }

                        if (opsItems.isEmpty()) {
                            item(span = { GridItemSpan(gridColumns) }, key = "empty_state") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 64.dp, horizontal = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No ${selectedFilter.label.lowercase()} WhatsApp items",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "Message +1 737 250 8034 on WhatsApp or tap WhatsApp below to sync live.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted
                                    )
                                }
                            }
                        } else {
                            items(opsItems, key = { it.id }) { item ->
                                OpsItemCard(
                                    item = item,
                                    nowMillis = nowMillis,
                                    rawExpanded = item.id in expandedRawIds,
                                    onCardClick = { viewModel.openDetail(item.id) },
                                    onToggleRaw = { viewModel.toggleRawMessage(item.id) },
                                    onConfirm = { viewModel.confirmItem(item.id) },
                                    onDiscard = { viewModel.discardItem(item.id) },
                                    onComplete = { viewModel.completeItem(item.id) },
                                    onReopen = { viewModel.reopenItem(item.id) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
                                    )
                                )
                            }
                        }
                    }

                    // Transient status pill above dock
                    AnimatedVisibility(
                        visible = banner != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
                    ) {
                        banner?.let { activeBanner ->
                            FloatingNoticePill(
                                banner = activeBanner,
                                onDismiss = viewModel::dismissBanner
                            )
                        }
                    }

                    // iOS Liquid Glass Floating Bottom Action Dock (Ask CURA + WhatsApp)
                    FloatingGlassDock(
                        onAskCuraClick = viewModel::openAgent,
                        onWhatsAppClick = viewModel::openIntake,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp, start = 20.dp, end = 20.dp)
                    )

                    // Wide-screen slide-over WhatsApp Intake drawer
                    if (isWideScreen) {
                        AnimatedVisibility(
                            visible = isIntakeOpen,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(160))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(InkPrimary.copy(alpha = 0.16f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = viewModel::closeIntake
                                    )
                            )
                        }
                        AnimatedVisibility(
                            visible = isIntakeOpen,
                            enter = slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 360f)) { it },
                            exit = slideOutHorizontally(tween(180)) { it },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .imePadding()
                            ) {
                                VerticalDivider(color = GlassEdgeShadow, thickness = 1.dp)
                                Surface(
                                    color = PureWhite,
                                    shadowElevation = 16.dp,
                                    modifier = Modifier
                                        .width(400.dp)
                                        .fillMaxHeight()
                                ) {
                                    LiveWhatsAppPanel(
                                        messages = messages,
                                        intakeState = intakeState,
                                        cloudSyncState = cloudSyncState,
                                        onSyncWebhook = { viewModel.syncFromTwilioWebhook(silent = false) },
                                        onPasteClipboard = viewModel::handleClipboardPaste,
                                        onDismissError = viewModel::clearError,
                                        onClose = viewModel::closeIntake
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact phone Live WhatsApp Feed sheet
            if (!isWideScreen && isIntakeOpen) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = viewModel::closeIntake,
                    sheetState = sheetState,
                    containerColor = PureWhite,
                    dragHandle = null,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.84f)
                            .imePadding()
                    ) {
                        LiveWhatsAppPanel(
                            messages = messages,
                            intakeState = intakeState,
                            cloudSyncState = cloudSyncState,
                            onSyncWebhook = { viewModel.syncFromTwilioWebhook(silent = false) },
                            onPasteClipboard = viewModel::handleClipboardPaste,
                            onDismissError = viewModel::clearError,
                            onClose = viewModel::closeIntake
                        )
                    }
                }
            }

            // Ask CURA AI Agent sheet
            if (isAgentOpen) {
                AskCuraSheet(
                    messages = agentMessages,
                    inputText = agentInput,
                    isThinking = isAgentThinking,
                    onInputChange = viewModel::updateAgentInput,
                    onSend = viewModel::askAgent,
                    onClearChat = viewModel::clearAgentChat,
                    onDismiss = viewModel::closeAgent
                )
            }

            // Team Directory sheet
            if (isTeamOpen) {
                TeamDirectorySheet(
                    members = teamMembers,
                    opsItems = allOpsItems,
                    onAddMember = viewModel::addTeamMember,
                    onDeleteMember = viewModel::deleteTeamMember,
                    onDismiss = viewModel::closeTeam
                )
            }

            // Card Detail Sheet (with 1-tap Reassign + Assign on WhatsApp)
            if (selectedDetailItem != null) {
                OpsDetailSheet(
                    item = selectedDetailItem,
                    teamMembers = teamMembers,
                    onAssignOwner = { owner -> viewModel.assignOwner(selectedDetailItem.id, owner) },
                    onDismiss = viewModel::closeDetail,
                    onConfirm = { viewModel.confirmItem(selectedDetailItem.id) },
                    onDiscard = { viewModel.discardItem(selectedDetailItem.id) },
                    onComplete = { viewModel.completeItem(selectedDetailItem.id) },
                    onReopen = { viewModel.reopenItem(selectedDetailItem.id) }
                )
            }

            if (isAuditLogOpen) {
                AuditLogSheet(
                    messages = messages,
                    onDismiss = viewModel::closeAuditLog
                )
            }
        }
    }
}

@Composable
private fun FloatingGlassDock(
    onAskCuraClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .liquidGlass(shape = RoundedCornerShape(100.dp), highOpacity = false, elevation = 18.dp)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Ask CURA AI Agent Pill
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(44.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(Color.White.copy(alpha = 0.80f))
                .clickable(onClick = onAskCuraClick)
                .padding(horizontal = 18.dp)
                .testTag("dock_ask_cura_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = "Ask CURA AI Agent",
                tint = AccentBlue,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Ask CURA",
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary
            )
        }

        // Primary WhatsApp Intake Pill
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(44.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(InkPrimary)
                .clickable(onClick = onWhatsAppClick)
                .padding(horizontal = 20.dp)
                .testTag("header_whatsapp_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = "WhatsApp Intake",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "WhatsApp",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}

@Composable
private fun GlassFilterBar(
    selectedFilter: BoardFilter,
    onSelect: (BoardFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoardFilter.entries.forEach { filter ->
            val selected = selectedFilter == filter
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .then(
                        if (selected) {
                            Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(InkPrimary)
                        } else {
                            Modifier.liquidGlass(
                                shape = RoundedCornerShape(100.dp),
                                highOpacity = false,
                                elevation = 4.dp
                            )
                        }
                    )
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 16.dp)
                    .testTag("filter_${filter.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Color.White else InkSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun FloatingNoticePill(
    banner: FeedbackBanner,
    onDismiss: () -> Unit
) {
    val (bg, fg) = when (banner.tone) {
        BannerTone.GREEN -> ActiveGreenTint to ActiveGreen
        BannerTone.AMBER -> PendingAmberTint to PendingAmber
        BannerTone.RED -> UrgentRedTint to UrgentRed
        BannerTone.NEUTRAL -> PureWhite to InkPrimary
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(100.dp),
        shadowElevation = 8.dp,
        modifier = Modifier.testTag("feedback_banner")
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
