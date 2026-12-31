package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "roles")
data class RoleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val permissionsCsv: String,
    val isSystemRole: Boolean = false,
    val isSynced: Boolean = false
)