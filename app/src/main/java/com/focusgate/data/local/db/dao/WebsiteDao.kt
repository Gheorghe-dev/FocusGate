package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusgate.data.local.db.entity.BlockedWebsiteEntity
import com.focusgate.data.local.db.entity.SafeWebsiteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebsiteDao {

    @Query("SELECT * FROM blocked_website ORDER BY domain")
    fun observeBlocked(): Flow<List<BlockedWebsiteEntity>>

    @Query("SELECT * FROM safe_website ORDER BY domain")
    fun observeSafe(): Flow<List<SafeWebsiteEntity>>

    @Query("SELECT domain FROM blocked_website")
    suspend fun blockedDomains(): List<String>

    @Query("SELECT domain FROM safe_website")
    suspend fun safeDomains(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlocked(website: BlockedWebsiteEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSafe(website: SafeWebsiteEntity): Long

    @Query("DELETE FROM blocked_website WHERE domain = :domain")
    suspend fun deleteBlocked(domain: String)

    @Query("DELETE FROM safe_website WHERE domain = :domain")
    suspend fun deleteSafe(domain: String)
}
