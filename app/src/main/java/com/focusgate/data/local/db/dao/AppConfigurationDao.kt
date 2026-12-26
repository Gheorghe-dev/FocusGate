package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.focusgate.data.local.db.entity.AppConfigurationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppConfigurationDao {

    @Query("SELECT * FROM app_configuration")
    fun observeAll(): Flow<List<AppConfigurationEntity>>

    @Query("SELECT * FROM app_configuration WHERE packageName = :packageName")
    fun observe(packageName: String): Flow<AppConfigurationEntity?>

    @Query("SELECT * FROM app_configuration WHERE packageName = :packageName")
    suspend fun get(packageName: String): AppConfigurationEntity?

    @Query("SELECT * FROM app_configuration")
    suspend fun getAll(): List<AppConfigurationEntity>

    @Upsert
    suspend fun upsert(configuration: AppConfigurationEntity)

    @Upsert
    suspend fun upsertAll(configurations: List<AppConfigurationEntity>)

    @Query("DELETE FROM app_configuration")
    suspend fun deleteAll()
}
