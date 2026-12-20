package com.example.data

import android.util.Log
import com.example.data.ai.CuraAiExtractor
import com.example.data.local.CuraDao
import com.example.data.local.MessageDirection
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.OpsType
import com.example.data.local.OpsUrgency
import com.example.data.local.RawMessageEntity
import com.example.data.local.TeamMemberEntity
import com.example.data.remote.DEFAULT_WEBHOOK_URL
import com.example.data.remote.WebhookSyncClient
import com.example.data.remote.WebhookSyncResult
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private const val TAG = "CuraRepository"
const val REAL_WHATSAPP_SENDER = "whatsapp-share"

private val CONFIRM_WORDS = setOf("YES", "HAAN", "HAN", "CONFIRM", "OK YES", "HA")
private val CANCEL_WORDS = setOf("NO", "CANCEL", "NAHI", "NAH", "REJECT")

sealed interface ProcessOutcome {
    data class Created(
        val item: OpsItemEntity,
        val replyText: String,
        val routeBadge: String
    ) : ProcessOutcome

    data class Confirmed(
        val item: OpsItemEntity,
        val replyText: String
    ) : ProcessOutcome

    data class Discarded(
        val item: OpsItemEntity,
        val replyText: String
    ) : ProcessOutcome

    data class NoPendingMatch(val replyText: String) : ProcessOutcome

    data class NoiseFiltered(
        val routeBadge: String,
        val replyText: String
    ) : ProcessOutcome
}

class CuraRepository(
    private val dao: CuraDao,
    private val aiExtractor: CuraAiExtractor,
    private val webhookSyncClient: WebhookSyncClient = WebhookSyncClient()
) {
    val opsItems: Flow<List<OpsItemEntity>> = dao.observeAllOpsItems()
    val messages: Flow<List<RawMessageEntity>> = dao.observeAllMessages()
    val teamMembers: Flow<List<TeamMemberEntity>> = dao.observeTeamMembers()

    suspend fun seedIfEmpty() {
        // Purge any legacy simulator/sample seed rows left from older installs
        dao.deleteSeedOps()
        dao.deleteSeedMessages()
        if (dao.getTeamCount() == 0) {
            insertSeedTeam()
        }
    }

    suspend fun clearAll() {
        dao.clearOpsItems()
        dao.clearMessages()
    }

    private suspend fun insertSeedTeam() {
        val now = System.currentTimeMillis()
        dao.insertTeamMembers(
            listOf(
                TeamMemberEntity(
                    name = "Mehta Ji",
                    role = "Dispatch Lead",
                    phone = "",
                    createdAt = now - 4_000L
                ),
                TeamMemberEntity(
                    name = "Rakesh",
                    role = "Logistics & Fleet",
                    phone = "",
                    createdAt = now - 3_000L
                ),
                TeamMemberEntity(
                    name = "Purchase Desk",
                    role = "Rates & Raw Material",
                    phone = "",
                    createdAt = now - 2_000L
                ),
                TeamMemberEntity(
                    name = "Sunita Verma",
                    role = "Accounts & Billing",
                    phone = "",
                    createdAt = now - 1_000L
                )
            )
        )
    }

    suspend fun processMessage(
        body: String,
        senderPhone: String = REAL_WHATSAPP_SENDER
    ): ProcessOutcome {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty." }

        val inboundMsg = RawMessageEntity(
            senderPhone = senderPhone,
            body = trimmed,
            direction = MessageDirection.INBOUND.name
        )
        dao.insertMessage(inboundMsg)

        // Deterministic Interceptor (0 AI Calls)
        val normalized = trimmed.uppercase(Locale.ENGLISH)
            .replace(Regex("[^A-Z ]"), "")
            .trim()

        if (normalized in CONFIRM_WORDS) {
            val pending = dao.getLatestPendingForSender(senderPhone)
            if (pending == null) {
                val reply = "No pending confirmation item found. Try sending a Rate Change first."
                dao.insertMessage(
                    RawMessageEntity(
                        senderPhone = senderPhone,
                        body = reply,
                        direction = MessageDirection.OUTBOUND.name,
                        routeBadge = "0 AI Calls • Interceptor"
                    )
                )
                return ProcessOutcome.NoPendingMatch(reply)
            }
            dao.updateOpsStatus(pending.id, OpsStatus.ACTIVE.name)
            val confirmed = pending.copy(status = OpsStatus.ACTIVE.name)
            val reply = "Confirmed! \"${pending.partyName ?: "Item"}: ${pending.summary}\" is now LIVE on CURA Board."
            dao.insertMessage(
                RawMessageEntity(
                    senderPhone = senderPhone,
                    body = reply,
                    direction = MessageDirection.OUTBOUND.name,
                    routeBadge = "0 AI Calls • Interceptor",
                    linkedOpsItemId = pending.id
                )
            )
            return ProcessOutcome.Confirmed(confirmed, reply)
        }

        if (normalized in CANCEL_WORDS) {
            val pending = dao.getLatestPendingForSender(senderPhone)
            if (pending == null) {
                val reply = "No pending item found to discard."
                dao.insertMessage(
                    RawMessageEntity(
                        senderPhone = senderPhone,
                        body = reply,
                        direction = MessageDirection.OUTBOUND.name,
                        routeBadge = "0 AI Calls • Interceptor"
                    )
                )
                return ProcessOutcome.NoPendingMatch(reply)
            }
            dao.updateOpsStatus(pending.id, OpsStatus.DISCARDED.name)
            val discarded = pending.copy(status = OpsStatus.DISCARDED.name)
            val reply = "Discarded \"${pending.partyName ?: "Item"}: ${pending.summary}\". Not pushed to live board."
            dao.insertMessage(
                RawMessageEntity(
                    senderPhone = senderPhone,
                    body = reply,
                    direction = MessageDirection.OUTBOUND.name,
                    routeBadge = "0 AI Calls • Interceptor",
                    linkedOpsItemId = pending.id
                )
            )
            return ProcessOutcome.Discarded(discarded, reply)
        }

        // Context & Team Directory lookup
        val recentHistory = dao.getRecentInboundBodies(senderPhone, limit = 6)
            .drop(1)
            .take(5)
            .reversed()
        val teamMembersList = dao.getTeamMembersOnce()
        val teamNames = teamMembersList.map { it.name }

        // Real Gemini extraction via Firebase AI Logic
        val aiResult = try {
            aiExtractor.extractOpsFromHinglish(trimmed, recentHistory, teamNames)
        } catch (e: Exception) {
            Log.e(TAG, "AI extraction failed", e)
            val errMsg = e.localizedMessage ?: "Failed to process message with Gemini."
            dao.insertMessage(
                RawMessageEntity(
                    senderPhone = senderPhone,
                    body = "CURA AI error: $errMsg",
                    direction = MessageDirection.OUTBOUND.name,
                    routeBadge = "AI Error"
                )
            )
            throw e
        }

        val extracted = aiResult.extracted
        val modelBadge = if (aiResult.usedFallback) "Flash-Lite Fallback" else "Gemini 4 Hydrogen"

        if (extracted.type == "NOISE") {
            val reply = "Silent drop: recognized as casual chatter/noise — Operations Board kept spotless."
            dao.insertMessage(
                RawMessageEntity(
                    senderPhone = senderPhone,
                    body = reply,
                    direction = MessageDirection.OUTBOUND.name,
                    routeBadge = "Noise Filtered • $modelBadge"
                )
            )
            return ProcessOutcome.NoiseFiltered(
                routeBadge = "Noise Filtered • $modelBadge",
                replyText = reply
            )
        }

        // Match extracted owner to canonical Team Directory casing
        val matchedOwner = teamMembersList.firstOrNull {
            it.name.equals(extracted.owner, ignoreCase = true) ||
                extracted.owner.contains(it.name, ignoreCase = true) ||
                it.name.contains(extracted.owner, ignoreCase = true) && extracted.owner.length >= 3
        }?.name ?: extracted.owner

        val needsConfirm = extracted.type == "RATE_CHANGE" || extracted.confidence < 0.85
        val status = if (needsConfirm) OpsStatus.PENDING_CONFIRM.name else OpsStatus.ACTIVE.name
        val dueAtMillis = parseIsoToMillis(extracted.dueAtIso)

        val entity = OpsItemEntity(
            rawMessageId = inboundMsg.id,
            senderPhone = senderPhone,
            type = extracted.type,
            status = status,
            partyName = extracted.partyName,
            summary = extracted.summary,
            quantity = extracted.quantity,
            oldRate = extracted.oldRate,
            newRate = extracted.newRate,
            estimatedAmountInr = extracted.estimatedAmountInr,
            owner = matchedOwner,
            dueAtMillis = dueAtMillis,
            urgency = extracted.urgency,
            confidence = extracted.confidence,
            rawText = trimmed,
            modelTag = modelBadge
        )
        dao.insertOpsItem(entity)

        val label = extracted.partyName?.let { "$it — " }.orEmpty()
        val rateText = if (!extracted.oldRate.isNullOrBlank() && !extracted.newRate.isNullOrBlank()) {
            " (${extracted.oldRate} → ${extracted.newRate})"
        } else if (!extracted.newRate.isNullOrBlank()) {
            " (${extracted.newRate})"
        } else {
            ""
        }

        val reply = if (needsConfirm) {
            "Confirmation Needed (${extracted.type}): $label${extracted.summary}$rateText. Reply YES to confirm or NO to cancel."
        } else {
            "Logged ${extracted.type}: $label${extracted.summary}$rateText (Owner: $matchedOwner)."
        }

        val routeBadge = if (needsConfirm) "$modelBadge • Guardrail" else modelBadge

        dao.insertMessage(
            RawMessageEntity(
                senderPhone = senderPhone,
                body = reply,
                direction = MessageDirection.OUTBOUND.name,
                routeBadge = routeBadge,
                linkedOpsItemId = entity.id
            )
        )

        return ProcessOutcome.Created(entity, reply, routeBadge)
    }

    suspend fun confirmItem(id: String) = dao.updateOpsStatus(id, OpsStatus.ACTIVE.name)
    suspend fun discardItem(id: String) = dao.updateOpsStatus(id, OpsStatus.DISCARDED.name)
    suspend fun completeItem(id: String) = dao.updateOpsStatus(id, OpsStatus.COMPLETED.name)
    suspend fun reopenItem(id: String) = dao.updateOpsStatus(id, OpsStatus.ACTIVE.name)
    suspend fun assignOwner(id: String, ownerName: String) = dao.updateOpsOwner(id, ownerName)
    suspend fun deleteItem(id: String) = dao.deleteOpsItemById(id)

    suspend fun addTeamMember(name: String, role: String, phone: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        dao.insertTeamMember(
            TeamMemberEntity(
                name = cleanName,
                role = role.trim().ifBlank { "Operations" },
                phone = phone.trim()
            )
        )
    }

    suspend fun deleteTeamMember(id: String) = dao.deleteTeamMemberById(id)

    suspend fun syncFromWebhook(webhookUrl: String = DEFAULT_WEBHOOK_URL): WebhookSyncResult {
        val result = webhookSyncClient.fetchLiveTickets(webhookUrl)
        if (result is WebhookSyncResult.Success) {
            val existingItemsById = dao.getAllOpsItemsOnce().associateBy { it.id }
            val existingMsgIds = dao.getAllMessageIds().toSet()

            val itemsToUpsert = result.payload.items.mapNotNull { remote ->
                val local = existingItemsById[remote.id]
                when {
                    local == null -> remote
                    // Preserve local status changes, but propagate remote YES/NO confirmation updates
                    local.opsStatus == OpsStatus.PENDING_CONFIRM &&
                        (remote.opsStatus == OpsStatus.ACTIVE || remote.opsStatus == OpsStatus.DISCARDED) ->
                        local.copy(status = remote.status)
                    else -> null
                }
            }
            if (itemsToUpsert.isNotEmpty()) {
                dao.insertOpsItems(itemsToUpsert)
            }

            val newMessages = result.payload.messages.filter { it.id !in existingMsgIds }
            if (newMessages.isNotEmpty()) {
                dao.insertMessages(newMessages)
            }
        }
        return result
    }

    private fun parseIsoToMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                }
                val parsed = sdf.parse(iso)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}
