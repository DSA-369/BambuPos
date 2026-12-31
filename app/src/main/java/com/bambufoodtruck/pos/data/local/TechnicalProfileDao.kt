package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TechnicalProfileDao {
    @Query("SELECT * FROM technical_profiles ORDER BY updatedAt DESC")
    fun getAllProfiles(): Flow<List<TechnicalProfileEntity>>

    @Query("SELECT * FROM technical_profiles ORDER BY updatedAt DESC")
    suspend fun getAllProfilesOnce(): List<TechnicalProfileEntity>

    @Query("SELECT * FROM technical_profiles WHERE profileType = :profileType ORDER BY updatedAt DESC")
    fun getProfilesByType(profileType: String): Flow<List<TechnicalProfileEntity>>

    @Query("SELECT * FROM technical_profiles WHERE profileType = :profileType AND profileKey = :profileKey LIMIT 1")
    suspend fun getByKey(profileType: String, profileKey: String): TechnicalProfileEntity?

    @Query("SELECT * FROM technical_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TechnicalProfileEntity?

    @Query(
        """
        SELECT * FROM technical_profiles
        WHERE profileType = :profileType
          AND (profileKey LIKE '%' || :query || '%'
            OR displayName LIKE '%' || :query || '%'
            OR ownerName LIKE '%' || :query || '%'
            OR ownerPhone LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC
        """
    )
    fun searchProfiles(profileType: String, query: String): Flow<List<TechnicalProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: TechnicalProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<TechnicalProfileEntity>)

    @Query("DELETE FROM technical_profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM technical_profiles")
    suspend fun deleteAllProfiles()

    @Transaction
    suspend fun replaceAllProfiles(profiles: List<TechnicalProfileEntity>) {
        deleteAllProfiles()
        if (profiles.isNotEmpty()) {
            insertAll(profiles)
        }
    }

    @Query("SELECT * FROM technical_profiles WHERE isSynced = 0")
    suspend fun getUnsyncedProfiles(): List<TechnicalProfileEntity>

    @Query("UPDATE technical_profiles SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)
}