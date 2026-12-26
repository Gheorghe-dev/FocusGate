package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusgate.data.local.db.entity.FocusSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {

    @Query("SELECT * FROM focus_session ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_session WHERE status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_session WHERE status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): FocusSessionEntity?

    @Query("SELECT * FROM focus_session WHERE id = :id")
    suspend fun getById(id: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Query("UPDATE focus_session SET status = :status, endedAt = :endedAt WHERE id = :id")
    suspend fun finish(id: Long, status: String, endedAt: Long)

    @Query("UPDATE focus_session SET interruptions = interruptions + 1 WHERE id = :id")
    suspend fun incrementInterruptions(id: Long)

    @Query("DELETE FROM focus_session WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM focus_session")
    suspend fun deleteAll()
}
