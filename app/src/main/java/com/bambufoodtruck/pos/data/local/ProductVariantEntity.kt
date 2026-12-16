package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bambufoodtruck.pos.domain.ProductVariant

@Entity(
    tableName = "product_variants",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["productId"])]
)
data class ProductVariantEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val name: String,
    val sku: String? = null,
    val unitCostUSD: Double = 0.0,
    val priceUSD: Double,
    val trackStock: Boolean,
    val stockQuantity: Double
)

fun ProductVariantEntity.toDomain(): ProductVariant = ProductVariant(
    id = id,
    productId = productId,
    name = name,
    sku = sku,
    unitCostUSD = unitCostUSD,
    priceUSD = priceUSD,
    trackStock = trackStock,
    stockQuantity = stockQuantity
)

fun ProductVariant.toEntity(parentProductId: String): ProductVariantEntity = ProductVariantEntity(
    id = id,
    productId = parentProductId,
    name = name,
    sku = sku,
    unitCostUSD = unitCostUSD,
    priceUSD = priceUSD,
    trackStock = trackStock,
    stockQuantity = stockQuantity
)