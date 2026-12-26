package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusgate.data.local.db.entity.ReminderMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderMessageDao {

    @Query("SELECT * FROM reminder_message ORDER BY custom DESC, id")
    fun observeAll(): Flow<List<ReminderMessageEntity>>

    @Query("SELECT * FROM reminder_message WHERE enabled = 1")
    fun observeEnabled(): Flow<List<ReminderMessageEntity>>

    @Query("SELECT * FROM reminder_message WHERE enabled = 1 AND (packageName IS NULL OR packageName = :packageName)")
    suspend fun getEnabledFor(packageName: String?): List<ReminderMessageEntity>

    @Query("SELECT * FROM reminder_message WHERE packageName = :packageName")
    fun observeForPackage(packageName: String): Flow<List<ReminderMessageEntity>>

    @Query("SELECT COUNT(*) FROM reminder_message")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ReminderMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<ReminderMessageEntity>)

    @Update
    suspend fun update(message: ReminderMessageEntity)

    @Delete
    suspend fun delete(message: ReminderMessageEntity)

    @Query("UPDATE reminder_message SET lastShownAt = :timestamp, timesShown = timesShown + 1 WHERE id = :id")
    suspend fun markShown(id: Long, timestamp: Long)

    @Query("DELETE FROM reminder_message")
    suspend fun deleteAll()
}
