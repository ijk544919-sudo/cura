package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TAG = "CuraAiExtractor"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ExtractedOpsItem(
    val type: String, // ORDER | BLOCKER | RATE_CHANGE | NOISE
    val partyName: String?,
    val summary: String,
    val quantity: String?,
    val oldRate: String?,
    val newRate: String?,
    val estimatedAmountInr: Long?,
    val owner: String,
    val dueAtIso: String?,
    val urgency: String, // HIGH | MEDIUM | LOW
    val confidence: Double,
    val confirmationPrompt: String
)

data class AiExtractionResult(
    val extracted: ExtractedOpsItem,
    val modelUsed: String,
    val usedFallback: Boolean
)

class CuraAiExtractor {
    private val responseSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf("ORDER", "BLOCKER", "RATE_CHANGE", "NOISE"),
                description = "Classify incoming message intent"
            ),
            "party_name" to Schema.string(
                description = "Customer, supplier, or party name if mentioned",
                nullable = true
            ),
            "summary" to Schema.string(
                description = "Concise one-line English operational summary"
            ),
            "quantity" to Schema.string(
                description = "Quantity with Indian trade unit (e.g., 500 peti, 200 bory, 2 ton)",
                nullable = true
            ),
            "old_rate" to Schema.string(
                description = "Previous rate if mentioned (e.g., ₹142/kg)",
                nullable = true
            ),
            "new_rate" to Schema.string(
                description = "New rate if mentioned (e.g., ₹156/kg)",
                nullable = true
            ),
            "estimated_amount_inr" to Schema.integer(
                description = "Total estimated rupee value if derivable from price/rate and quantity, else null",
                nullable = true
            ),
            "owner" to Schema.string(
                description = "Best matching worker name from Team Directory or person mentioned, else Unassigned"
            ),
            "due_at_iso" to Schema.string(
                description = "ISO-8601 timestamp with +05:30 offset if a relative or exact deadline is given",
                nullable = true
            ),
            "urgency" to Schema.enumeration(
                values = listOf("HIGH", "MEDIUM", "LOW"),
                description = "Operational urgency level"
            ),
            "confidence" to Schema.double(
                description = "Calibrated confidence score from 0.0 to 1.0"
            ),
            "confirmation_prompt" to Schema.string(
                description = "Short Hinglish/English WhatsApp confirmation question"
            )
        ),
        optionalProperties = listOf(
            "party_name",
            "quantity",
            "old_rate",
            "new_rate",
            "estimated_amount_inr",
            "due_at_iso"
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@CuraAiExtractor.responseSchema
        maxOutputTokens = 4096
        temperature = 0.1f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; use LOW
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun streamModelJson(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    suspend fun extractOpsFromHinglish(
        rawText: String,
        recentHistory: List<String>,
        teamMembers: List<String> = emptyList()
    ): AiExtractionResult {
        val istZone = TimeZone.getTimeZone("Asia/Kolkata")
        val formatter = SimpleDateFormat("EEEE, d MMMM yyyy 'at' hh:mm a 'IST'", Locale.ENGLISH).apply {
            timeZone = istZone
        }
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ENGLISH).apply {
            timeZone = istZone
        }
        val now = Date()
        val historyBlock = if (recentHistory.isEmpty()) "None" else recentHistory.joinToString("\n") { "- $it" }
        val teamBlock = if (teamMembers.isEmpty()) "None" else teamMembers.joinToString(", ")

        val prompt = """
            You are CURA, an operations AI for Indian B2B factories, distributors, and wholesalers.
            Current IST Date & Time: ${formatter.format(now)} (${isoFormatter.format(now)})
            Team Directory (match owner names to these exact spellings when appropriate): $teamBlock
            Recent inbound messages from this sender:
            $historyBlock

            Incoming WhatsApp message: "$rawText"

            Rules:
            1. Classify into ORDER, BLOCKER, RATE_CHANGE, or NOISE (greetings like "Good morning", "chai pee li", "ok", "thanks").
            2. Understand Hinglish & Indian trade terms (peti, bory/bori, gatta, bundle, kal, parso, aaj shaam, hold pe hai, dispatch, truckwala, rate badha diya, kam kiya).
            3. Convert relative deadlines into exact ISO-8601 timestamps with +05:30 offset. Leave null if no deadline exists.
            4. Match owner to the closest name in Team Directory if mentioned or implied by role; otherwise use the named person or "Unassigned".
            5. Include currency symbol ₹ for old_rate and new_rate when rates are mentioned.
            6. Set estimated_amount_inr to an integer INR total only if a total or unit price * quantity is clearly mentioned (do not fabricate random prices; return null if unknown).
            7. Return a calibrated confidence score from 0.0 to 1.0.
            8. Write a crisp 1-line summary in English so factory owners can scan fast.
            9. For confirmation_prompt, write a short reply asking the sender to confirm with YES or NO.
        """.trimIndent()

        val (rawJson, modelUsed, usedFallback) = try {
            val primaryJson = withTimeout(PRIMARY_TIMEOUT_MS) {
                streamModelJson(primaryModel, prompt)
            }
            Triple(primaryJson, PRIMARY_MODEL_NAME, false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
            val fallbackJson = withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModelJson(fallbackModel, prompt)
            }
            Triple(fallbackJson, FALLBACK_MODEL_NAME, true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over to $FALLBACK_MODEL_NAME", e)
            val fallbackJson = withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModelJson(fallbackModel, prompt)
            }
            Triple(fallbackJson, FALLBACK_MODEL_NAME, true)
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        return AiExtractionResult(
            extracted = parseExtractedJson(rawJson),
            modelUsed = modelUsed,
            usedFallback = usedFallback
        )
    }

    private fun parseExtractedJson(jsonString: String): ExtractedOpsItem {
        val obj = JSONObject(jsonString)

        fun optNullableString(key: String): String? {
            if (!obj.has(key) || obj.isNull(key)) return null
            return obj.optString(key).takeIf { it.isNotBlank() && it != "null" }
        }

        val estimatedAmount = if (obj.has("estimated_amount_inr") && !obj.isNull("estimated_amount_inr")) {
            val value = obj.optLong("estimated_amount_inr", -1L)
            value.takeIf { it > 0L }
        } else {
            null
        }

        val type = obj.optString("type", "ORDER").uppercase(Locale.ENGLISH)
            .takeIf { it in setOf("ORDER", "BLOCKER", "RATE_CHANGE", "NOISE") } ?: "ORDER"
        val urgency = obj.optString("urgency", "MEDIUM").uppercase(Locale.ENGLISH)
            .takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM"
        val rawConfidence = obj.optDouble("confidence", 0.85)
        val confidence = if (rawConfidence.isNaN()) 0.85 else rawConfidence.coerceIn(0.0, 1.0)

        return ExtractedOpsItem(
            type = type,
            partyName = optNullableString("party_name"),
            summary = obj.optString("summary", "Operational update").ifBlank { "Operational update" },
            quantity = optNullableString("quantity"),
            oldRate = optNullableString("old_rate"),
            newRate = optNullableString("new_rate"),
            estimatedAmountInr = estimatedAmount,
            owner = optNullableString("owner") ?: "Unassigned",
            dueAtIso = optNullableString("due_at_iso"),
            urgency = urgency,
            confidence = confidence,
            confirmationPrompt = obj.optString(
                "confirmation_prompt",
                "Reply YES to confirm or NO to cancel."
            ).ifBlank { "Reply YES to confirm or NO to cancel." }
        )
    }
}
