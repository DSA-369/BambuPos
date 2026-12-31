package com.bambufoodtruck.pos.domain

import java.util.UUID

/**
 * Variante o presentación de un producto (ej: tamaños, colores, modelos).
 */
data class ProductVariant(
    val id: String = UUID.randomUUID().toString(),
    val productId: String = "",
    val name: String,
    val sku: String? = null,
    val unitCostUSD: Double = 0.0,
    val priceUSD: Double = 0.0,
    val trackStock: Boolean = false,
    val stockQuantity: Double = 0.0
)

/**
 * Modelo de dominio principal para los productos de Bambú POS.
 * Incluye valoración de inventario, trazabilidad de proveedor y soporte multimoneda.
 */
data class Product(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val unitCostUSD: Double = 0.0,
    val priceUSD: Double,
    val category: String,
    val unitOfMeasure: String = "Und",
    val barcode: String? = null, // Funciona como SKU y Código de Barras
    val imageUrl: String? = null,
    val isAvailable: Boolean = true,
    val trackStock: Boolean = false,
    val stockQuantity: Double = 0.0,
    val isSoldByWeight: Boolean = false,
    val location: String = "",
    val minStockAlert: Double = 0.0,
    val expirationDate: String? = null,
    val supplierName: String = "",
    val paymentStatus: String = "CONTADO",
    val creditDays: Int = 0,
    val isService: Boolean = false,
    val commissionPercent: Double = 0.0,
    val commissionFixedUSD: Double = 0.0,
    val variants: List<ProductVariant> = emptyList()
) {
    /** Capital invertido en existencia actual (0.0 si es servicio/mano de obra) */
    val totalInventoryCostUSD: Double
        get() = if (isService) {
            0.0
        } else if (variants.isNotEmpty()) {
            variants.sumOf { v ->
                val effectiveCost = if (v.unitCostUSD > 0.0) v.unitCostUSD else unitCostUSD
                v.stockQuantity * effectiveCost
            }
        } else {
            stockQuantity * unitCostUSD
        }

    /** Ingreso esperado por venta de la existencia actual (0.0 si es servicio/mano de obra) */
    val totalInventoryRetailUSD: Double
        get() = if (isService) {
            0.0
        } else if (variants.isNotEmpty()) {
            variants.sumOf { v ->
                val effectivePrice = if (v.priceUSD > 0.0) v.priceUSD else priceUSD
                v.stockQuantity * effectivePrice
            }
        } else {
            stockQuantity * priceUSD
        }

    /** Comisión unitaria en USD calculada por porcentaje y/o tarifa fija */
    fun calculateUnitCommissionUSD(effectiveUnitPriceUSD: Double = priceUSD): Double {
        val percentPart = if (commissionPercent > 0.0) {
            effectiveUnitPriceUSD * (commissionPercent / 100.0)
        } else {
            0.0
        }
        return percentPart + commissionFixedUSD
    }
}