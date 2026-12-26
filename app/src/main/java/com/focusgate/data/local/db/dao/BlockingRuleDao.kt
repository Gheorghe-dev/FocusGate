package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockingRuleDao {

    @Query("SELECT * FROM blocking_rule ORDER BY packageName, section")
    fun observeAll(): Flow<List<BlockingRuleEntity>>

    @Query("SELECT * FROM blocking_rule WHERE packageName = :packageName ORDER BY section")
    fun observeForPackage(packageName: String): Flow<List<BlockingRuleEntity>>

    @Query("SELECT * FROM blocking_rule")
    suspend fun getAll(): List<BlockingRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: BlockingRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<BlockingRuleEntity>)

    @Update
    suspend fun update(rule: BlockingRuleEntity)

    @Delete
    suspend fun delete(rule: BlockingRuleEntity)

    @Query("DELETE FROM blocking_rule WHERE packageName = :packageName")
    suspend fun deleteForPackage(packageName: String)

    @Query("DELETE FROM blocking_rule")
    suspend fun deleteAll()
}
