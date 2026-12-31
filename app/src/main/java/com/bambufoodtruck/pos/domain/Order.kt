package com.bambufoodtruck.pos.domain

import java.util.UUID

enum class DeliveryType(val code: String, val label: String) {
    NONE("NONE", "Retiro en Local / Mostrador"),
    IN_HOUSE_RIDER("IN_HOUSE", "Flota Propia / Repartidor Fijo"),
    EXTERNAL_APP("EXTERNAL_APP", "App Externa (Yummy / Ridery / Yango / PedidosYa)");

    companion object {
        fun fromCode(code: String?): DeliveryType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

enum class DeliverySettlementMode(val code: String, val label: String) {
    NONE("NONE", "No aplica"),
    COMPANY_PAYS("COMPANY_PAYS", "Paga la Empresa (Al pedir)"),
    CUSTOMER_PAYS_DIRECT("CUSTOMER_PAYS", "Paga el Cliente al Delivery"),
    IMMEDIATE_PER_TRIP("IMMEDIATE", "Pago Inmediato (Por carrera)"),
    WEEKLY_ACCUMULATED("WEEKLY", "Acumular Semanal");

    companion object {
        fun fromCode(code: String?): DeliverySettlementMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

data class Order(
    val id: String = UUID.randomUUID().toString(),
    val totalUSD: Double,
    val exchangeRateVES: Double,
    val paidUsdCash: Double = 0.0,
    val paidVesCash: Double = 0.0,
    val paidVesCard: Double = 0.0,
    val paidVesPagoMovil: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isCancelled: Boolean = false,
    val deliveryType: String = DeliveryType.NONE.code,
    val deliverySettlementMode: String = DeliverySettlementMode.NONE.code,
    val deliveryProviderName: String = "",
    val deliveryFeeUSD: Double = 0.0,
    val deliveryAddress: String = "",
    val profileType: String = "NONE",
    val profileKey: String = "",
    val profileSnapshotJson: String = "",
    val shiftId: String = "",
    val createdByUserId: String = "",
    val createdByUserName: String = "",
    val items: List<OrderItem> = emptyList()
) {
    val hasTechnicalProfile: Boolean
        get() = profileType != "NONE" && profileType.isNotBlank() && profileSnapshotJson.isNotBlank()
    val hasDelivery: Boolean
        get() = deliveryType != DeliveryType.NONE.code && deliveryType.isNotBlank()

    val productsSubtotalUSD: Double
        get() = (totalUSD - deliveryFeeUSD).coerceAtLeast(0.0)

    val totalServiceCommissionUSD: Double
        get() = items.sumOf { it.commissionUSD }

    val servicesSubtotalUSD: Double
        get() = items.filter { it.isService }.sumOf { it.priceUSD * it.quantity }

    val totalPaidUSD: Double
        get() = if (exchangeRateVES > 0.0) {
            paidUsdCash + ((paidVesCash + paidVesCard + paidVesPagoMovil) / exchangeRateVES)
        } else {
            paidUsdCash
        }

    val changeUSD: Double
        get() = (totalPaidUSD - totalUSD).coerceAtLeast(0.0)

    val changeVES: Double
        get() = if (exchangeRateVES > 0.0) changeUSD * exchangeRateVES else 0.0
}

data class OrderItem(
    val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val productName: String,
    val priceUSD: Double,
    val quantity: Double,
    val variantId: String? = null,
    val isService: Boolean = false,
    val staffName: String = "",
    val commissionUSD: Double = 0.0
)

enum class HeldOrderStatus(val code: String, val label: String) {
    WAITING("WAITING", "⏳ En Espera"),
    IN_PROGRESS("IN_PROGRESS", "🔧 En Proceso"),
    READY("READY", "✅ Lista para Cobrar");

    companion object {
        fun fromCode(code: String?): HeldOrderStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: WAITING
    }
}

data class HeldOrder(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val status: String = HeldOrderStatus.WAITING.code,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val profileType: String = "NONE",
    val profileKey: String = "",
    val profileSnapshotJson: String = "",
    val items: List<HeldOrderItem> = emptyList()
) {
    val statusEnum: HeldOrderStatus
        get() = HeldOrderStatus.fromCode(status)

    val totalUSD: Double
        get() = items.sumOf { it.unitPriceUSD * it.quantity }
}

data class HeldOrderItem(
    val productId: String,
    val productName: String,
    val variantId: String? = null,
    val variantName: String? = null,
    val unitPriceUSD: Double,
    val quantity: Double,
    val notes: String = "",
    val assignedStaffName: String = ""
)