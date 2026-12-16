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
    val items: List<OrderItem> = emptyList()
) {
    val hasDelivery: Boolean
        get() = deliveryType != DeliveryType.NONE.code && deliveryType.isNotBlank()

    val productsSubtotalUSD: Double
        get() = (totalUSD - deliveryFeeUSD).coerceAtLeast(0.0)
}

data class OrderItem(
    val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val productName: String,
    val priceUSD: Double,
    val quantity: Double,
    val variantId: String? = null
)