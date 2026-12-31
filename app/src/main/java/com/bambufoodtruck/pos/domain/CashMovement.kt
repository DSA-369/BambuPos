package com.bambufoodtruck.pos.domain

import java.util.UUID

enum class CashMovementType(val code: String, val label: String) {
    CHANGE("CHANGE", "Vuelto entregado"),
    DELIVERY_IMMEDIATE("DELIVERY_IMMEDIATE", "Delivery inmediato"),
    COMMISSION_PAYOUT("COMMISSION_PAYOUT", "Pago de comisión"),
    MANUAL_EXPENSE("MANUAL_EXPENSE", "Salida manual / Caja chica"),
    SURPLUS_ROUNDING("ROUNDING_SURPLUS", "Ajuste por redondeo"),
    TIP("TIP", "Propina recibida"),
    OPENING_FLOAT("OPENING_FLOAT", "Fondo inicial de turno");

    companion object {
        fun fromCode(code: String?): CashMovementType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: MANUAL_EXPENSE
    }
}

enum class CashOutMethod(val code: String, val label: String) {
    USD_CASH("USD_CASH", "Efectivo ($ USD)"),
    VES_CASH("VES_CASH", "Efectivo (Bs.)"),
    VES_PAGO_MOVIL("VES_PAGO_MOVIL", "Pago Móvil (Bs.)");

    val isUsd: Boolean get() = this == USD_CASH

    companion object {
        fun fromCode(code: String?): CashOutMethod =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: USD_CASH
    }
}

data class CashMovement(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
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