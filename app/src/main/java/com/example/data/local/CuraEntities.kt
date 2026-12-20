package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class OpsType {
    ORDER,
    BLOCKER,
    RATE_CHANGE
}

enum class OpsStatus {
    PENDING_CONFIRM,
    ACTIVE,
    AT_RISK,
    COMPLETED,
    DISCARDED
}

enum class OpsUrgency {
    HIGH,
    MEDIUM,
    LOW
}

enum class MessageDirection {
    INBOUND,
    OUTBOUND
}

@Entity(tableName = "raw_messages")
data class RawMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val senderPhone: String,
    val body: String,
    val direction: String = MessageDirection.INBOUND.name,
    val routeBadge: String? = null,
    val linkedOpsItemId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ops_items")
data class OpsItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val rawMessageId: String?,
    val senderPhone: String,
    val type: String,
    val status: String,
    val partyName: String?,
    val summary: String,
    val quantity: String?,
    val oldRate: String?,
    val newRate: String?,
    val estimatedAmountInr: Long? = null,
    val owner: String = "Unassigned",
    val dueAtMillis: Long?,
    val urgency: String = OpsUrgency.MEDIUM.name,
    val confidence: Double,
    val rawText: String,
    val modelTag: String = "Seeded",
    val createdAt: Long = System.currentTimeMillis()
) {
    val opsType: OpsType
        get() = runCatching { OpsType.valueOf(type) }.getOrDefault(OpsType.ORDER)

    val opsStatus: OpsStatus
        get() = runCatching { OpsStatus.valueOf(status) }.getOrDefault(OpsStatus.ACTIVE)

    val opsUrgency: OpsUrgency
        get() = runCatching { OpsUrgency.valueOf(urgency) }.getOrDefault(OpsUrgency.MEDIUM)
}

@Entity(tableName = "team_members")
data class TeamMemberEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: String,
    val phone: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
