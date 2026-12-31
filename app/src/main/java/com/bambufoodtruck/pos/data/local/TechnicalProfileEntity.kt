package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bambufoodtruck.pos.domain.TechnicalProfileRecord

@Entity(
    tableName = "technical_profiles",
    indices = [
        Index(value = ["profileType", "profileKey"], unique = true)
    ]
)
data class TechnicalProfileEntity(
    @PrimaryKey val id: String,
    val profileType: String,
    val profileKey: String,
    val displayName: String,
    val ownerName: String = "",
    val ownerPhone: String = "",
    val profileJson: String,
    val alertDate: String = "",
    val alertKm: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val isSynced: Boolean = false
)

fun TechnicalProfileEntity.toDomain(): TechnicalProfileRecord = TechnicalProfileRecord(
    id = id,
    profileType = profileType,
    profileKey = profileKey,
    displayName = displayName,
    ownerName = ownerName,
    ownerPhone = ownerPhone,
    profileJson = profileJson,
    alertDate = alertDate,
    alertKm = alertKm,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isSynced = isSynced
)

fun TechnicalProfileRecord.toEntity(): TechnicalProfileEntity = TechnicalProfileEntity(
    id = id,
    profileType = profileType,
    profileKey = profileKey,
    displayName = displayName,
    ownerName = ownerName,
    ownerPhone = ownerPhone,
    profileJson = profileJson,
    alertDate = alertDate,
    alertKm = alertKm,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isSynced = isSynced
)