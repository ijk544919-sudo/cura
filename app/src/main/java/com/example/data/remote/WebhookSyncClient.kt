package com.example.data.remote

import android.util.Log
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import com.example.data.local.OpsType
import com.example.data.local.OpsUrgency
import com.example.data.local.RawMessageEntity
import com.example.data.local.MessageDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "WebhookSyncClient"
const val DEFAULT_WEBHOOK_URL = "https://cura-whatsapp-webhook.vercel.app/api/webhook"

data class WebhookSyncPayload(
    val items: List<OpsItemEntity>,
    val messages: List<RawMessageEntity>,
    val serverMode: String
)

sealed interface WebhookSyncResult {
    data class Success(val payload: WebhookSyncPayload) : WebhookSyncResult
    data class NeedsWebhookUpgrade(val message: String) : WebhookSyncResult
    data class Error(val message: String) : WebhookSyncResult
}

class WebhookSyncClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchLiveTickets(webhookUrl: String = DEFAULT_WEBHOOK_URL): WebhookSyncResult =
        withContext(Dispatchers.IO) {
            val cleanUrl = webhookUrl.trim().trimEnd('/')
            if (cleanUrl.isEmpty() || (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://"))) {
                return@withContext WebhookSyncResult.Error("Invalid webhook URL.")
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .get()
                .header("Accept", "application/json")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val rawBody = response.body?.string().orEmpty()

                    if (code == 405) {
                        return@withContext WebhookSyncResult.NeedsWebhookUpgrade(
                            "Webhook is online (POST-only). Deploy the updated api/webhook.js to sync live tickets."
                        )
                    }
                    if (!response.isSuccessful) {
                        return@withContext WebhookSyncResult.Error(
                            "Webhook returned HTTP $code."
                        )
                    }
                    val contentType = response.header("Content-Type").orEmpty()
                    if (!contentType.contains("json", ignoreCase = true) && !rawBody.trimStart().startsWith("{")) {
                        return@withContext WebhookSyncResult.NeedsWebhookUpgrade(
                            "Webhook responded without JSON feed. Deploy the updated api/webhook.js on Vercel."
                        )
                    }

                    val root = JSONObject(rawBody)
                    val itemsArray = root.optJSONArray("items") ?: JSONArray()
                    val messagesArray = root.optJSONArray("messages") ?: JSONArray()
                    val mode = root.optString("storage", "memory")

                    val parsedItems = parseItems(itemsArray)
                    val parsedMessages = parseMessages(messagesArray)

                    WebhookSyncResult.Success(
                        WebhookSyncPayload(
                            items = parsedItems,
                            messages = parsedMessages,
                            serverMode = mode
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync from Vercel webhook", e)
                WebhookSyncResult.Error(e.localizedMessage ?: "Could not reach webhook.")
            }
        }

    private fun parseItems(array: JSONArray): List<OpsItemEntity> {
        val list = mutableListOf<OpsItemEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { continue }
            val rawText = obj.optString("raw_text", obj.optString("rawText", ""))
            val summary = obj.optString("summary", rawText).ifBlank { "WhatsApp ticket" }
            val type = obj.optString("type", OpsType.ORDER.name).uppercase(Locale.ENGLISH)
                .takeIf { it in setOf("ORDER", "BLOCKER", "RATE_CHANGE") } ?: OpsType.ORDER.name
            val status = obj.optString("status", OpsStatus.ACTIVE.name).uppercase(Locale.ENGLISH)
                .takeIf { it in setOf("PENDING_CONFIRM", "ACTIVE", "AT_RISK", "COMPLETED", "DISCARDED") }
                ?: OpsStatus.ACTIVE.name
            val urgency = obj.optString("urgency", OpsUrgency.MEDIUM.name).uppercase(Locale.ENGLISH)
                .takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: OpsUrgency.MEDIUM.name

            val dueMillis = obj.optLong("due_at_millis", -1L).takeIf { it > 0L }
                ?: parseIsoMillis(obj.optString("due_at", "").takeIf { it.isNotBlank() && it != "null" })
            val createdAt = obj.optLong("created_at_millis", -1L).takeIf { it > 0L }
                ?: parseIsoMillis(obj.optString("created_at", "").takeIf { it.isNotBlank() && it != "null" })
                ?: System.currentTimeMillis()
            val amount = if (obj.has("estimated_amount_inr") && !obj.isNull("estimated_amount_inr")) {
                obj.optLong("estimated_amount_inr", -1L).takeIf { it > 0L }
            } else null

            list.add(
                OpsItemEntity(
                    id = id,
                    rawMessageId = obj.optString("message_sid").takeIf { it.isNotBlank() && it != "null" },
                    senderPhone = obj.optString("sender_phone", "whatsapp:unknown"),
                    type = type,
                    status = status,
                    partyName = obj.optString("party_name").takeIf { it.isNotBlank() && it != "null" },
                    summary = summary,
                    quantity = obj.optString("quantity").takeIf { it.isNotBlank() && it != "null" },
                    oldRate = obj.optString("old_rate").takeIf { it.isNotBlank() && it != "null" },
                    newRate = obj.optString("new_rate").takeIf { it.isNotBlank() && it != "null" },
                    estimatedAmountInr = amount,
                    owner = obj.optString("owner", "Unassigned").ifBlank { "Unassigned" },
                    dueAtMillis = dueMillis,
                    urgency = urgency,
                    confidence = obj.optDouble("confidence", 0.85).takeIf { !it.isNaN() } ?: 0.85,
                    rawText = rawText.ifBlank { summary },
                    modelTag = obj.optString("source", "Twilio Webhook"),
                    createdAt = createdAt
                )
            )
        }
        return list
    }

    private fun parseMessages(array: JSONArray): List<RawMessageEntity> {
        val list = mutableListOf<RawMessageEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { continue }
            val body = obj.optString("body").ifBlank { continue }
            val dir = obj.optString("direction", MessageDirection.INBOUND.name).uppercase(Locale.ENGLISH)
                .takeIf { it in setOf("INBOUND", "OUTBOUND") } ?: MessageDirection.INBOUND.name
            val createdAt = obj.optLong("created_at_millis", -1L).takeIf { it > 0L }
                ?: parseIsoMillis(obj.optString("created_at", "").takeIf { it.isNotBlank() && it != "null" })
                ?: System.currentTimeMillis()
            list.add(
                RawMessageEntity(
                    id = id,
                    senderPhone = obj.optString("sender_phone", "whatsapp:unknown"),
                    body = body,
                    direction = dir,
                    routeBadge = obj.optString("route_badge").takeIf { it.isNotBlank() && it != "null" },
                    linkedOpsItemId = obj.optString("linked_ops_item_id").takeIf { it.isNotBlank() && it != "null" },
                    createdAt = createdAt
                )
            )
        }
        return list
    }

    private fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank() || iso == "null") return null
        val trimmed = iso.trim()
        // Truncate Postgres microsecond/nanosecond fractions (e.g. .482917+00:00 -> .482+00:00)
        val normalizedFraction = trimmed.replace(Regex("""\.(\d{3})\d+"""), ".$1")
        // Normalize short timezone offsets like +00 -> +00:00
        val normalized = normalizedFraction.replace(Regex("""([+-]\d{2})$"""), "$1:00")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next
            }
        }
        return null
    }
}
