package com.bambufoodtruck.pos.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.bambufoodtruck.pos.domain.Product

/**
 * Tabla "products" dentro de la base de datos local SQLite (Room).
 */
@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val unitCostUSD: Double = 0.0,
    val priceUSD: Double,
    val category: String,
    val unitOfMeasure: String = "Und",
    val barcode: String?,
    val imageUrl: String?,
    val isAvailable: Boolean,
    val trackStock: Boolean,
    val stockQuantity: Double,
    val isSoldByWeight: Boolean,
    val location: String = "",
    val minStockAlert: Double = 0.0,
    val expirationDate: String? = null,
    val supplierName: String = "",
    val paymentStatus: String = "CONTADO",
    val creditDays: Int = 0,
    val isService: Boolean = false,
    val commissionPercent: Double = 0.0,
    val commissionFixedUSD: Double = 0.0,
    val isSynced: Boolean = false
)

fun ProductEntity.toDomain(): Product = Product(
    id = id,
    name = name,
    description = description,
    unitCostUSD = unitCostUSD,
    priceUSD = priceUSD,
    category = category,
    unitOfMeasure = unitOfMeasure,
    barcode = barcode,
    imageUrl = imageUrl,
    isAvailable = isAvailable,
    trackStock = trackStock,
    stockQuantity = stockQuantity,
    isSoldByWeight = isSoldByWeight,
    location = location,
    minStockAlert = minStockAlert,
    expirationDate = expirationDate,
    supplierName = supplierName,
    paymentStatus = paymentStatus,
    creditDays = creditDays,
    isService = isService,
    commissionPercent = commissionPercent,
    commissionFixedUSD = commissionFixedUSD
)

fun Product.toEntity(): ProductEntity = ProductEntity(
    id = id,
    name = name,
    description = description,
    unitCostUSD = unitCostUSD,
    priceUSD = priceUSD,
    category = category,
    unitOfMeasure = unitOfMeasure,
    barcode = barcode,
    imageUrl = imageUrl,
    isAvailable = isAvailable,
    trackStock = trackStock,
    stockQuantity = stockQuantity,
    isSoldByWeight = isSoldByWeight,
    location = location,
    minStockAlert = minStockAlert,
    expirationDate = expirationDate,
    supplierName = supplierName,
    paymentStatus = paymentStatus,
    creditDays = creditDays,
    isService = isService,
    commissionPercent = commissionPercent,
    commissionFixedUSD = commissionFixedUSD,
    isSynced = false
)

data class ProductWithVariants(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "productId"
    )
    val variants: List<ProductVariantEntity>
)

fun ProductWithVariants.toDomain(): Product = product.toDomain().copy(
    variants = variants.map { it.toDomain() }
)