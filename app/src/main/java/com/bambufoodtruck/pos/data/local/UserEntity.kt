package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["roleId"])]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val pinHash: String,
    val roleId: String,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val isSynced: Boolean = false
)