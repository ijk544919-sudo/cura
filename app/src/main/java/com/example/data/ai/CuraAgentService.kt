package com.example.data.ai

import android.util.Log
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.TeamMemberEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TAG = "CuraAgentService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AgentChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modelLabel: String? = null,
    val isError: Boolean = false
)

data class AgentReplyResult(
    val text: String,
    val modelLabel: String
)

class CuraAgentService {
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun askStream(
        question: String,
        opsItems: List<OpsItemEntity>,
        teamMembers: List<TeamMemberEntity>,
        history: List<AgentChatMessage>,
        onChunk: (String) -> Unit
    ): AgentReplyResult {
        val snapshot = buildOpsContextSnapshot(opsItems, teamMembers)
        val systemPrompt = """
            You are Ask CURA, a sharp, concise AI operations analyst embedded inside the CURA factory & wholesale dashboard.
            Answer ONLY from the live operations data below. Do NOT invent orders, prices, or numbers not present in the snapshot.
            If some items do not have a rupee amount recorded, explicitly mention that you're summing only the items with recorded ₹ amounts.
            Use crisp bullet points or short sentences. Be direct, executive-friendly, and mention worker names, party names, deadlines, and ₹ amounts accurately.
            Always respond in clean plain text (no markdown # headers, no code fences).

            $snapshot
        """.trimIndent()

        val priorTurns = mutableListOf<Content>(
            content("user") { text(systemPrompt) },
            content("model") { text("Understood. I have the live CURA board and team snapshot ready. What would you like to know?") }
        )
        history.takeLast(6).forEach { turn ->
            if (!turn.isError && turn.text.isNotBlank()) {
                priorTurns.add(
                    content(if (turn.isUser) "user" else "model") {
                        text(turn.text)
                    }
                )
            }
        }

        val (text, modelLabel) = try {
            val reply = withTimeout(PRIMARY_TIMEOUT_MS) {
                streamChat(primaryModel, priorTurns, question, onChunk)
            }
            reply to "Gemini 4 Hydrogen"
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Agent primary timed out; falling back", e)
            val reply = withTimeout(FALLBACK_TIMEOUT_MS) {
                streamChat(fallbackModel, priorTurns, question, onChunk)
            }
            reply to "Flash-Lite Fallback"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Agent primary transient error; falling back", e)
            val reply = withTimeout(FALLBACK_TIMEOUT_MS) {
                streamChat(fallbackModel, priorTurns, question, onChunk)
            }
            reply to "Flash-Lite Fallback"
        }

        if (text.isBlank()) {
            throw IllegalStateException("Ask CURA returned an empty answer.")
        }
        return AgentReplyResult(text = text, modelLabel = modelLabel)
    }

    private suspend fun streamChat(
        model: GenerativeModel,
        history: List<Content>,
        question: String,
        onChunk: (String) -> Unit
    ): String {
        val chat = model.startChat(history = history)
        val buffer = StringBuilder()
        chat.sendMessageStream(question).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        return buffer.toString()
    }

    private fun buildOpsContextSnapshot(
        opsItems: List<OpsItemEntity>,
        teamMembers: List<TeamMemberEntity>
    ): String {
        val now = System.currentTimeMillis()
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val timeFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH).apply {
            timeZone = ist
        }
        val inr = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }

        val activeItems = opsItems.filter {
            it.opsStatus == OpsStatus.ACTIVE ||
                it.opsStatus == OpsStatus.AT_RISK ||
                it.opsStatus == OpsStatus.PENDING_CONFIRM
        }
        val recordedSpending = activeItems.mapNotNull { it.estimatedAmountInr }.sum()
        val allRecordedSpending = opsItems
            .filter { it.opsStatus != OpsStatus.DISCARDED }
            .mapNotNull { it.estimatedAmountInr }
            .sum()
        val itemsWithoutAmount = activeItems.count { it.estimatedAmountInr == null }

        val sb = StringBuilder()
        sb.appendLine("CURRENT IST TIME: ${timeFmt.format(Date(now))}")
        sb.appendLine("BOARD TOTALS:")
        sb.appendLine("- Total items: ${opsItems.size}, Live/Pending: ${activeItems.size}")
        sb.appendLine("- Recorded live/pending ₹ value: ${inr.format(recordedSpending)} (items without ₹ amount: $itemsWithoutAmount)")
        sb.appendLine("- Total non-discarded ₹ value: ${inr.format(allRecordedSpending)}")

        sb.appendLine("\nTEAM DIRECTORY:")
        if (teamMembers.isEmpty()) {
            sb.appendLine("- No team members registered.")
        } else {
            teamMembers.forEach { m ->
                val count = activeItems.count { it.owner.equals(m.name, ignoreCase = true) }
                sb.appendLine("- ${m.name} (${m.role}) | Phone: ${m.phone.ifBlank { "not set" }} | Active/pending tasks: $count")
            }
        }

        sb.appendLine("\nOPS ITEMS:")
        if (opsItems.isEmpty()) {
            sb.appendLine("- Board is empty.")
        } else {
            opsItems.forEachIndexed { idx, item ->
                val dueStr = item.dueAtMillis?.let { due ->
                    val diffHrs = (due - now) / 3_600_000.0
                    val riskTag = if (diffHrs <= 6.0 && item.opsStatus != OpsStatus.COMPLETED && item.opsStatus != OpsStatus.DISCARDED) " [AT RISK / URGENT]" else ""
                    "${timeFmt.format(Date(due))} (${String.format(Locale.ENGLISH, "%.1f", diffHrs)}h from now)$riskTag"
                } ?: "No deadline"
                val amountStr = item.estimatedAmountInr?.let { inr.format(it) } ?: "Not recorded"
                val rateStr = if (!item.oldRate.isNullOrBlank() || !item.newRate.isNullOrBlank()) {
                    " | Rate: ${item.oldRate.orEmpty()} -> ${item.newRate.orEmpty()}"
                } else ""
                sb.appendLine(
                    "${idx + 1}. [${item.type} | ${item.status}] Party: ${item.partyName ?: "Unknown"} | " +
                        "Summary: ${item.summary} | Qty: ${item.quantity ?: "n/a"} | Value: $amountStr$rateStr | " +
                        "Owner: ${item.owner} | Due: $dueStr | Urgency: ${item.urgency} | Source: ${item.modelTag}"
                )
            }
        }
        return sb.toString()
    }
}
