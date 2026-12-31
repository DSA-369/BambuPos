package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bambufoodtruck.pos.domain.CashMovement

@Entity(
    tableName = "cash_movements",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["orderId"]),
        Index(value = ["shiftId"]),
        Index(value = ["recipientId"])
    ]
)
data class CashMovementEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val type: String,
    val orderId: String? = null,
    val referenceLabel: String = "",
    val paymentMethod: String,
    val amountUSD: Double,
    val amountVES: Double,
    val exchangeRateVES: Double,
    val isCancelled: Boolean = false,
    val isSynced: Boolean = false,
    val shiftId: String = "",
    val userId: String = "",
    val userName: String = "",
    val recipientId: String = "",
    val recipientName: String = ""
)

fun CashMovementEntity.toDomain(): CashMovement = CashMovement(
    id = id,
    timestamp = timestamp,
    type = type,
    orderId = orderId,
    referenceLabel = referenceLabel,
    paymentMethod = paymentMethod,
    amountUSD = amountUSD,
    amountVES = amountVES,
    exchangeRateVES = exchangeRateVES,
    isCancelled = isCancelled,
    isSynced = isSynced,
    shiftId = shiftId,
    userId = userId,
    userName = userName,
    recipientId = recipientId,
    recipientName = recipientName
)

fun CashMovement.toEntity(): CashMovementEntity = CashMovementEntity(
    id = id,
    timestamp = timestamp,
    type = type,
    orderId = orderId,
    referenceLabel = referenceLabel,
    paymentMethod = paymentMethod,
    amountUSD = amountUSD,
    amountVES = amountVES,
    exchangeRateVES = exchangeRateVES,
    isCancelled = isCancelled,
    isSynced = isSynced,
    shiftId = shiftId,
    userId = userId,
    userName = userName,
    recipientId = recipientId,
    recipientName = recipientName
)