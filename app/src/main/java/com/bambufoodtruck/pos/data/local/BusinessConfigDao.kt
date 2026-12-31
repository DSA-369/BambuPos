package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessConfigDao {
    @Query("SELECT * FROM business_config WHERE id = 1 LIMIT 1")
    fun getConfig(): Flow<BusinessConfigEntity?>

    @Query("SELECT * FROM business_config WHERE id = 1 LIMIT 1")
    suspend fun getConfigOnce(): BusinessConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: BusinessConfigEntity)

    @Query("DELETE FROM business_config")
    suspend fun deleteAllConfig()
}