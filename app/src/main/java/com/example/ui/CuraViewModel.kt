package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CuraRepository
import com.example.data.ProcessOutcome
import com.example.data.REAL_WHATSAPP_SENDER
import com.example.data.ai.AgentChatMessage
import com.example.data.ai.CuraAgentService
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.OpsType
import com.example.data.local.RawMessageEntity
import com.example.data.local.TeamMemberEntity
import com.example.data.remote.DEFAULT_WEBHOOK_URL
import com.example.data.remote.WebhookSyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "CuraViewModel"
const val AT_RISK_WINDOW_MS = 6 * 3_600_000L

enum class BoardFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    ORDERS("Orders"),
    BLOCKERS("Blockers"),
    RATE_CHANGE("Rates"),
    DONE("Done")
}

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Status(val message: String, val isWarning: Boolean = false) : CloudSyncState
}

sealed interface IntakeUiState {
    data object Idle : IntakeUiState
    data object Loading : IntakeUiState
    data class Error(val message: String) : IntakeUiState
}

data class CuraKpi(
    val activeOrders: Int = 0,
    val openBlockers: Int = 0,
    val pendingConfirm: Int = 0,
    val atRisk: Int = 0,
    val trackedValueInr: Long = 0L
)

data class FeedbackBanner(
    val message: String,
    val tone: BannerTone,
    val timestamp: Long = System.currentTimeMillis()
)

enum class BannerTone {
    GREEN,
    AMBER,
    RED,
    NEUTRAL
}

val AGENT_STARTER_PROMPTS = listOf(
    "Which orders are at risk?",
    "Total tracked spending & rate hikes?",
    "What is Mehta Ji handling?",
    "Summarize blockers & pending"
)

class CuraViewModel(
    private val repository: CuraRepository,
    private val agentService: CuraAgentService
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(BoardFilter.ALL)
    val selectedFilter: StateFlow<BoardFilter> = _selectedFilter.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val _intakeState = MutableStateFlow<IntakeUiState>(IntakeUiState.Idle)
    val intakeState: StateFlow<IntakeUiState> = _intakeState.asStateFlow()

    private val _banner = MutableStateFlow<FeedbackBanner?>(null)
    val banner: StateFlow<FeedbackBanner?> = _banner.asStateFlow()

    private val _expandedRawIds = MutableStateFlow<Set<String>>(emptySet())
    val expandedRawIds: StateFlow<Set<String>> = _expandedRawIds.asStateFlow()

    private val _isIntakeOpen = MutableStateFlow(false)
    val isIntakeOpen: StateFlow<Boolean> = _isIntakeOpen.asStateFlow()

    private val _isAgentOpen = MutableStateFlow(false)
    val isAgentOpen: StateFlow<Boolean> = _isAgentOpen.asStateFlow()

    private val _isTeamOpen = MutableStateFlow(false)
    val isTeamOpen: StateFlow<Boolean> = _isTeamOpen.asStateFlow()

    private val _isAuditLogOpen = MutableStateFlow(false)
    val isAuditLogOpen: StateFlow<Boolean> = _isAuditLogOpen.asStateFlow()

    private val _selectedDetailItemId = MutableStateFlow<String?>(null)
    val selectedDetailItemId: StateFlow<String?> = _selectedDetailItemId.asStateFlow()

    // Ask CURA AI Agent state
    private val _agentInput = MutableStateFlow("")
    val agentInput: StateFlow<String> = _agentInput.asStateFlow()

    private val _agentMessages = MutableStateFlow<List<AgentChatMessage>>(emptyList())
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    private val _isAgentThinking = MutableStateFlow(false)
    val isAgentThinking: StateFlow<Boolean> = _isAgentThinking.asStateFlow()

    val allOpsItems: StateFlow<List<OpsItemEntity>> = repository.opsItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<RawMessageEntity>> = repository.messages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val teamMembers: StateFlow<List<TeamMemberEntity>> = repository.teamMembers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val filteredOpsItems: StateFlow<List<OpsItemEntity>> = combine(
        allOpsItems,
        _selectedFilter
    ) { items, filter ->
        when (filter) {
            BoardFilter.ALL -> items.filter {
                it.opsStatus == OpsStatus.ACTIVE ||
                    it.opsStatus == OpsStatus.PENDING_CONFIRM ||
                    it.opsStatus == OpsStatus.AT_RISK
            }
            BoardFilter.PENDING -> items.filter { it.opsStatus == OpsStatus.PENDING_CONFIRM }
            BoardFilter.ORDERS -> items.filter {
                it.opsType == OpsType.ORDER &&
                    it.opsStatus != OpsStatus.DISCARDED &&
                    it.opsStatus != OpsStatus.COMPLETED
            }
            BoardFilter.BLOCKERS -> items.filter {
                it.opsType == OpsType.BLOCKER &&
                    it.opsStatus != OpsStatus.DISCARDED &&
                    it.opsStatus != OpsStatus.COMPLETED
            }
            BoardFilter.RATE_CHANGE -> items.filter {
                it.opsType == OpsType.RATE_CHANGE && it.opsStatus != OpsStatus.DISCARDED
            }
            BoardFilter.DONE -> items.filter {
                it.opsStatus == OpsStatus.COMPLETED || it.opsStatus == OpsStatus.DISCARDED
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val kpi: StateFlow<CuraKpi> = combine(allOpsItems, _selectedFilter) { items, _ ->
        val now = System.currentTimeMillis()
        val liveItems = items.filter {
            it.opsStatus == OpsStatus.ACTIVE ||
                it.opsStatus == OpsStatus.AT_RISK ||
                it.opsStatus == OpsStatus.PENDING_CONFIRM
        }
        CuraKpi(
            activeOrders = liveItems.count { it.opsType == OpsType.ORDER && it.opsStatus != OpsStatus.PENDING_CONFIRM },
            openBlockers = liveItems.count { it.opsType == OpsType.BLOCKER && it.opsStatus != OpsStatus.PENDING_CONFIRM },
            pendingConfirm = liveItems.count { it.opsStatus == OpsStatus.PENDING_CONFIRM },
            atRisk = liveItems.count { isAtRisk(it, now) },
            trackedValueInr = liveItems.mapNotNull { it.estimatedAmountInr }.sum()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CuraKpi()
    )

    init {
        viewModelScope.launch {
            try {
                repository.seedIfEmpty()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize team directory", e)
            }
        }
    }

    fun selectFilter(filter: BoardFilter) { _selectedFilter.value = filter }
    fun openIntake() { _isIntakeOpen.value = true }
    fun closeIntake() { _isIntakeOpen.value = false }
    fun openAgent() { _isAgentOpen.value = true }
    fun closeAgent() { _isAgentOpen.value = false }
    fun openTeam() { _isTeamOpen.value = true }
    fun closeTeam() { _isTeamOpen.value = false }
    fun openAuditLog() { _isAuditLogOpen.value = true }
    fun closeAuditLog() { _isAuditLogOpen.value = false }
    fun openDetail(itemId: String) { _selectedDetailItemId.value = itemId }
    fun closeDetail() { _selectedDetailItemId.value = null }
    fun updateAgentInput(text: String) { _agentInput.value = text }

    fun toggleRawMessage(itemId: String) {
        _expandedRawIds.value = _expandedRawIds.value.let { current ->
            if (itemId in current) current - itemId else current + itemId
        }
    }

    fun dismissBanner() { _banner.value = null }

    fun clearError() {
        if (_intakeState.value is IntakeUiState.Error) {
            _intakeState.value = IntakeUiState.Idle
        }
    }

    fun syncFromTwilioWebhook(silent: Boolean = false) {
        if (_cloudSyncState.value is CloudSyncState.Syncing) return
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Syncing
            when (val res = repository.syncFromWebhook(DEFAULT_WEBHOOK_URL)) {
                is WebhookSyncResult.Success -> {
                    val count = res.payload.items.size
                    val msg = if (count == 0) {
                        "Connected (${res.payload.serverMode}) · No live tickets yet"
                    } else {
                        "Live · $count ticket(s) synced (${res.payload.serverMode})"
                    }
                    _cloudSyncState.value = CloudSyncState.Status(msg, isWarning = false)
                    if (!silent) {
                        _banner.value = FeedbackBanner(msg, BannerTone.GREEN)
                    }
                }
                is WebhookSyncResult.NeedsWebhookUpgrade -> {
                    _cloudSyncState.value = CloudSyncState.Status(res.message, isWarning = true)
                    if (!silent) {
                        _banner.value = FeedbackBanner(
                            "Webhook live (POST-only) — deploy updated api/webhook.js for sync",
                            BannerTone.AMBER
                        )
                    }
                }
                is WebhookSyncResult.Error -> {
                    _cloudSyncState.value = CloudSyncState.Status(res.message, isWarning = true)
                    if (!silent) {
                        _banner.value = FeedbackBanner(res.message, BannerTone.RED)
                    }
                }
            }
        }
    }

    fun handleIncomingWhatsAppShare(sharedText: String) {
        val clean = sharedText.trim()
        if (clean.isEmpty()) return
        _isIntakeOpen.value = true
        sendMessageInternal(clean, "WhatsApp Share")
    }

    fun handleClipboardPaste(clipboardText: String?) {
        if (clipboardText.isNullOrBlank()) {
            _banner.value = FeedbackBanner(
                "Clipboard is empty — copy a message in WhatsApp first.",
                BannerTone.NEUTRAL
            )
            return
        }
        _isIntakeOpen.value = true
        sendMessageInternal(clipboardText, "WhatsApp Paste")
    }

    private fun sendMessageInternal(text: String, sourceLabel: String?) {
        if (_intakeState.value is IntakeUiState.Loading) return
        viewModelScope.launch {
            _intakeState.value = IntakeUiState.Loading
            try {
                val outcome = repository.processMessage(text, REAL_WHATSAPP_SENDER)
                _intakeState.value = IntakeUiState.Idle
                val prefix = sourceLabel?.let { "$it · " }.orEmpty()
                when (outcome) {
                    is ProcessOutcome.Created -> {
                        val isPending = outcome.item.opsStatus == OpsStatus.PENDING_CONFIRM
                        _banner.value = FeedbackBanner(
                            message = if (isPending) {
                                "${prefix}Held for confirmation — reply YES or Confirm"
                            } else {
                                "${prefix}Added ${outcome.item.partyName ?: outcome.item.type.lowercase()}"
                            },
                            tone = if (isPending) BannerTone.AMBER else BannerTone.GREEN
                        )
                    }
                    is ProcessOutcome.Confirmed -> _banner.value = FeedbackBanner(
                        "Confirmed live (0 AI calls): ${outcome.item.partyName ?: "Item"}",
                        BannerTone.GREEN
                    )
                    is ProcessOutcome.Discarded -> _banner.value = FeedbackBanner(
                        "Discarded pending item (0 AI calls)",
                        BannerTone.NEUTRAL
                    )
                    is ProcessOutcome.NoPendingMatch -> _banner.value = FeedbackBanner(
                        "No pending item to confirm right now",
                        BannerTone.NEUTRAL
                    )
                    is ProcessOutcome.NoiseFiltered -> _banner.value = FeedbackBanner(
                        "Noise filtered — board stays spotless",
                        BannerTone.NEUTRAL
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Message extraction timed out", e)
                _intakeState.value = IntakeUiState.Error(
                    "Gemini timed out after fallback attempt. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process Hinglish message", e)
                _intakeState.value = IntakeUiState.Error(
                    e.localizedMessage ?: "Failed to process message with Gemini."
                )
            }
        }
    }

    // Ask CURA AI Agent (streaming grounded answers)
    fun askAgent(questionOverride: String? = null) {
        val question = (questionOverride ?: _agentInput.value).trim()
        if (question.isEmpty() || _isAgentThinking.value) return
        if (questionOverride == null) _agentInput.value = ""

        val userMsg = AgentChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = question
        )
        val placeholderId = UUID.randomUUID().toString()
        val historyBefore = _agentMessages.value

        _agentMessages.value = historyBefore + userMsg + AgentChatMessage(
            id = placeholderId,
            isUser = false,
            text = ""
        )
        _isAgentThinking.value = true

        viewModelScope.launch {
            try {
                val result = agentService.askStream(
                    question = question,
                    opsItems = allOpsItems.value,
                    teamMembers = teamMembers.value,
                    history = historyBefore,
                    onChunk = { accumulated ->
                        _agentMessages.value = _agentMessages.value.map { msg ->
                            if (msg.id == placeholderId) msg.copy(text = accumulated) else msg
                        }
                    }
                )
                _agentMessages.value = _agentMessages.value.map { msg ->
                    if (msg.id == placeholderId) {
                        msg.copy(text = result.text, modelLabel = result.modelLabel)
                    } else msg
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ask CURA timed out", e)
                _agentMessages.value = _agentMessages.value.map { msg ->
                    if (msg.id == placeholderId) {
                        msg.copy(
                            text = "Ask CURA timed out after fallback. Please try again.",
                            isError = true
                        )
                    } else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ask CURA failed", e)
                _agentMessages.value = _agentMessages.value.map { msg ->
                    if (msg.id == placeholderId) {
                        msg.copy(
                            text = e.localizedMessage ?: "Failed to query Gemini.",
                            isError = true
                        )
                    } else msg
                }
            } finally {
                _isAgentThinking.value = false
            }
        }
    }

    fun clearAgentChat() {
        _agentMessages.value = emptyList()
    }

    // Card actions
    fun confirmItem(id: String) {
        viewModelScope.launch {
            repository.confirmItem(id)
            _banner.value = FeedbackBanner("Confirmed and live", BannerTone.GREEN)
        }
    }

    fun discardItem(id: String) {
        viewModelScope.launch {
            repository.discardItem(id)
            _banner.value = FeedbackBanner("Dismissed from active board", BannerTone.NEUTRAL)
        }
    }

    fun completeItem(id: String) {
        viewModelScope.launch {
            repository.completeItem(id)
            _banner.value = FeedbackBanner("Marked done", BannerTone.GREEN)
        }
    }

    fun reopenItem(id: String) {
        viewModelScope.launch {
            repository.reopenItem(id)
            _banner.value = FeedbackBanner("Moved back to active", BannerTone.GREEN)
        }
    }

    fun assignOwner(itemId: String, ownerName: String) {
        viewModelScope.launch {
            repository.assignOwner(itemId, ownerName)
            _banner.value = FeedbackBanner("Assigned to $ownerName", BannerTone.GREEN)
        }
    }

    fun addTeamMember(name: String, role: String, phone: String) {
        viewModelScope.launch {
            repository.addTeamMember(name, role, phone)
            _banner.value = FeedbackBanner("Added $name to team", BannerTone.GREEN)
        }
    }

    fun deleteTeamMember(id: String) {
        viewModelScope.launch {
            repository.deleteTeamMember(id)
        }
    }

    fun clearBoard() {
        viewModelScope.launch {
            repository.clearAll()
            _intakeState.value = IntakeUiState.Idle
            _expandedRawIds.value = emptySet()
            _selectedDetailItemId.value = null
            _banner.value = FeedbackBanner("Local view cleared — tap Sync to reload from Supabase", BannerTone.NEUTRAL)
        }
    }

    companion object {
        fun isAtRisk(item: OpsItemEntity, nowMillis: Long): Boolean {
            if (item.opsStatus == OpsStatus.COMPLETED || item.opsStatus == OpsStatus.DISCARDED) return false
            val due = item.dueAtMillis ?: return item.opsStatus == OpsStatus.AT_RISK
            return (due - nowMillis) <= AT_RISK_WINDOW_MS
        }

        fun factory(
            repository: CuraRepository,
            agentService: CuraAgentService
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CuraViewModel(repository, agentService) as T
                }
            }
        }
    }
}
