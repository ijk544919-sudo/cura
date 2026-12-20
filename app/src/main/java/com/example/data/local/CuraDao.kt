package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CuraDao {
    // Ops Items
    @Query("SELECT * FROM ops_items ORDER BY createdAt DESC")
    fun observeAllOpsItems(): Flow<List<OpsItemEntity>>

    @Query("SELECT * FROM ops_items ORDER BY createdAt DESC")
    suspend fun getAllOpsItemsOnce(): List<OpsItemEntity>

    @Query("SELECT COUNT(*) FROM ops_items")
    suspend fun getOpsCount(): Int

    @Query(
        "SELECT * FROM ops_items WHERE senderPhone = :senderPhone AND status = 'PENDING_CONFIRM' " +
            "ORDER BY createdAt DESC LIMIT 1"
    )
    suspend fun getLatestPendingForSender(senderPhone: String): OpsItemEntity?

    @Query("UPDATE ops_items SET status = :status WHERE id = :id")
    suspend fun updateOpsStatus(id: String, status: String)

    @Query("UPDATE ops_items SET owner = :owner WHERE id = :id")
    suspend fun updateOpsOwner(id: String, owner: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOpsItem(item: OpsItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOpsItems(items: List<OpsItemEntity>)

    @Query("DELETE FROM ops_items WHERE id = :id")
    suspend fun deleteOpsItemById(id: String)

    @Query("DELETE FROM ops_items")
    suspend fun clearOpsItems()

    @Query("DELETE FROM ops_items WHERE senderPhone = 'demo-judge' OR modelTag = 'Sample Seed'")
    suspend fun deleteSeedOps()

    // Raw Messages
    @Query("SELECT * FROM raw_messages ORDER BY createdAt ASC")
    fun observeAllMessages(): Flow<List<RawMessageEntity>>

    @Query("SELECT id FROM raw_messages")
    suspend fun getAllMessageIds(): List<String>

    @Query("SELECT COUNT(*) FROM raw_messages")
    suspend fun getMessageCount(): Int

    @Query(
        "SELECT body FROM raw_messages WHERE senderPhone = :senderPhone AND direction = 'INBOUND' " +
            "ORDER BY createdAt DESC LIMIT :limit"
    )
    suspend fun getRecentInboundBodies(senderPhone: String, limit: Int): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: RawMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<RawMessageEntity>)

    @Query("DELETE FROM raw_messages")
    suspend fun clearMessages()

    @Query("DELETE FROM raw_messages WHERE senderPhone = 'demo-judge' OR routeBadge = 'Sample Seed'")
    suspend fun deleteSeedMessages()

    // Team Directory
    @Query("SELECT * FROM team_members ORDER BY createdAt ASC")
    fun observeTeamMembers(): Flow<List<TeamMemberEntity>>

    @Query("SELECT * FROM team_members ORDER BY createdAt ASC")
    suspend fun getTeamMembersOnce(): List<TeamMemberEntity>

    @Query("SELECT COUNT(*) FROM team_members")
    suspend fun getTeamCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeamMember(member: TeamMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeamMembers(members: List<TeamMemberEntity>)

    @Query("DELETE FROM team_members WHERE id = :id")
    suspend fun deleteTeamMemberById(id: String)

    @Query("DELETE FROM team_members")
    suspend fun clearTeamMembers()
}
