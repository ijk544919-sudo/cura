package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import com.example.data.local.OpsItemEntity
import com.example.data.local.OpsStatus
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val TWILIO_SANDBOX_DISPLAY = "+1 737 250 8034"
const val TWILIO_SANDBOX_DIGITS = "17372508034"

object WhatsAppIntents {

    fun openWhatsAppSandbox(context: Context) {
        val uri = Uri.parse("https://wa.me/$TWILIO_SANDBOX_DIGITS")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Message $TWILIO_SANDBOX_DISPLAY on WhatsApp",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun replyInWhatsApp(context: Context, messageText: String) {
        val text = messageText.trim()
        if (text.isEmpty()) return

        val pm = context.packageManager
        val targetPackage = when {
            isPackageInstalled(pm, "com.whatsapp") -> "com.whatsapp"
            isPackageInstalled(pm, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }

        if (targetPackage != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage(targetPackage)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Fall back to chooser
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Send via WhatsApp"))
        } catch (_: Exception) {
            copyToClipboard(context, text)
            Toast.makeText(
                context,
                "Message copied — paste in WhatsApp",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Opens a direct WhatsApp chat with the assigned worker (if phone saved),
     * pre-filled with the crisp factory task message. Falls back to contact chooser.
     */
    fun assignTaskToWorker(
        context: Context,
        workerPhone: String?,
        workerName: String,
        item: OpsItemEntity
    ) {
        val taskMessage = buildWorkerTaskMessage(workerName, item)
        val digits = workerPhone.orEmpty().filter { it.isDigit() }
        if (digits.length >= 10) {
            val normalizedPhone = if (digits.length == 10) "91$digits" else digits
            try {
                val encoded = URLEncoder.encode(taskMessage, "UTF-8")
                val uri = Uri.parse("https://wa.me/$normalizedPhone?text=$encoded")
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                return
            } catch (_: Exception) {
                // Fall back to regular share intent
            }
        }
        replyInWhatsApp(context, taskMessage)
    }

    fun readClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip: ClipData = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }

    fun copyToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("CURA Message", text))
    }

    fun buildWorkerTaskMessage(workerName: String, item: OpsItemEntity): String {
        val party = item.partyName?.let { "$it — " }.orEmpty()
        val qty = item.quantity?.let { "\nQty: $it" }.orEmpty()
        val due = item.dueAtMillis?.let {
            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            "\nDue: ${fmt.format(Date(it))} IST"
        }.orEmpty()
        val rate = if (!item.oldRate.isNullOrBlank() || !item.newRate.isNullOrBlank()) {
            "\nRate: ${item.oldRate.orEmpty()} → ${item.newRate.orEmpty()}"
        } else {
            ""
        }
        return "Namaste $workerName — CURA Task (${item.type.replace('_', ' ')}):\n$party${item.summary}$qty$rate$due\n\nReply DONE when completed or HOLD if blocked."
    }

    fun buildReplyMessage(item: OpsItemEntity): String {
        val label = item.partyName?.let { "$it — " }.orEmpty()
        val ratePart = when {
            !item.oldRate.isNullOrBlank() && !item.newRate.isNullOrBlank() ->
                " (${item.oldRate} → ${item.newRate})"
            !item.newRate.isNullOrBlank() -> " (${item.newRate})"
            else -> ""
        }
        return when (item.opsStatus) {
            OpsStatus.PENDING_CONFIRM ->
                "CURA Confirmation (${item.type.replace('_', ' ')}): $label${item.summary}$ratePart. Reply YES to confirm or NO to discard."
            OpsStatus.COMPLETED ->
                "CURA Update: $label${item.summary} is marked DONE."
            OpsStatus.DISCARDED ->
                "CURA Update: $label${item.summary} was discarded."
            else ->
                "CURA Logged (${item.type.replace('_', ' ')}): $label${item.summary}$ratePart · Owner: ${item.owner}."
        }
    }

    fun formatInr(amount: Long): String {
        val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
        return fmt.format(amount)
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            pm.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
