package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusgate.data.local.db.entity.ProtectionChallengeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtectionChallengeDao {

    @Query("SELECT * FROM protection_challenge ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ProtectionChallengeEntity>>

    @Query("SELECT COUNT(*) FROM protection_challenge WHERE resolved = 0 AND blockedByCooldown = 0")
    fun observeUnresolvedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM protection_challenge WHERE resolved = 0 AND blockedByCooldown = 0")
    suspend fun unresolvedCount(): Int

    @Query("SELECT * FROM protection_challenge WHERE resolved = 0 AND blockedByCooldown = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestUnresolved(): ProtectionChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(challenge: ProtectionChallengeEntity): Long

    @Query("UPDATE protection_challenge SET resolved = 1 WHERE id = :id")
    suspend fun markResolved(id: Long)

    /** Resolves every open attempt - used after the user confirmed the sentence. */
    @Query("UPDATE protection_challenge SET resolved = 1 WHERE resolved = 0")
    suspend fun resolveAll()

    @Query("DELETE FROM protection_challenge")
    suspend fun deleteAll()
}
