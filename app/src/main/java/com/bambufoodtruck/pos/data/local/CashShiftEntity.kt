package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cash_shifts",
    indices = [
        Index(value = ["status"]),
        Index(value = ["openedAt"]),
        Index(value = ["shiftNumber"])
    ]
)
data class CashShiftEntity(
    @PrimaryKey val id: String,
    val shiftNumber: Int,
    val status: String, // "OPEN" o "CLOSED"
    val openedAt: Long,
    val closedAt: Long? = null,
    val openedByUserId: String,
    val openedByUserName: String,
    val closedByUserId: String = "",
    val closedByUserName: String = "",
    // Fondo inicial declarado al abrir turno
    val openingUsdCash: Double = 0.0,
    val openingVesCash: Double = 0.0,
    // Montos esperados congelados al cerrar (Z)
    val expectedUsdCash: Double = 0.0,
    val expectedVesCash: Double = 0.0,
    val expectedVesCard: Double = 0.0,
    val expectedVesPagoMovil: Double = 0.0,
    // Montos físicos contados por el cajero
    val countedUsdCash: Double = 0.0,
    val countedVesCash: Double = 0.0,
    val countedVesCard: Double = 0.0,
    val countedVesPagoMovil: Double = 0.0,
    // Diferencias (counted - expected: negativo = faltante, positivo = sobrante)
    val diffUsdCash: Double = 0.0,
    val diffVesCash: Double = 0.0,
    val diffVesCard: Double = 0.0,
    val diffVesPagoMovil: Double = 0.0,
    // Resumen congelado del turno
    val totalSalesUSD: Double = 0.0,
    val totalSurplusUSD: Double = 0.0,
    val totalTipsUSD: Double = 0.0,
    val totalExpensesUSD: Double = 0.0,
    val ordersCount: Int = 0,
    val wasBlindClose: Boolean = false,
    val notes: String = "",
    val isSynced: Boolean = false
)