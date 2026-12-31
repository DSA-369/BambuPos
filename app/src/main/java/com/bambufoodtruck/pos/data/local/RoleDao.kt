package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoleDao {
    @Query("SELECT * FROM roles ORDER BY isSystemRole DESC, name ASC")
    fun getAllRoles(): Flow<List<RoleEntity>>

    @Query("SELECT * FROM roles ORDER BY isSystemRole DESC, name ASC")
    suspend fun getAllRolesOnce(): List<RoleEntity>

    @Query("SELECT * FROM roles WHERE id = :id LIMIT 1")
    suspend fun getRoleById(id: String): RoleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(role: RoleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(roles: List<RoleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(roles: List<RoleEntity>)

    @Update
    suspend fun update(role: RoleEntity)

    @Query("DELETE FROM roles WHERE id = :id AND isSystemRole = 0")
    suspend fun deleteCustomRole(id: String)

    @Query("DELETE FROM roles")
    suspend fun deleteAllRoles()

    @Transaction
    suspend fun replaceAllRoles(roles: List<RoleEntity>) {
        deleteAllRoles()
        if (roles.isNotEmpty()) {
            insertAll(roles)
        }
    }
}