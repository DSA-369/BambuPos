package com.bambufoodtruck.pos.domain.repository

import com.bambufoodtruck.pos.domain.Product
import kotlinx.coroutines.flow.Flow

interface ProductRepository {
    fun getAllProducts(): Flow<List<Product>>
    suspend fun insertProduct(product: Product)
    suspend fun updateProduct(product: Product)
    suspend fun deleteProduct(product: Product)
    suspend fun reduceStock(productId: String, amount: Double)
    suspend fun reduceVariantStock(variantId: String, amount: Double)
    suspend fun upsertProductsBatch(products: List<Product>)
}