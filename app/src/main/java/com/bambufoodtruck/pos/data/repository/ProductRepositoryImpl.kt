package com.bambufoodtruck.pos.data.repository

import com.bambufoodtruck.pos.data.local.ProductDao
import com.bambufoodtruck.pos.data.local.toDomain
import com.bambufoodtruck.pos.data.local.toEntity
import com.bambufoodtruck.pos.domain.Product
import com.bambufoodtruck.pos.domain.repository.ProductRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProductRepositoryImpl(
    private val productDao: ProductDao
) : ProductRepository {

    override fun getAllProducts(): Flow<List<Product>> {
        return productDao.getAllProductsWithVariants().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun insertProduct(product: Product) {
        productDao.saveProductWithVariants(
            product = product.toEntity(),
            variants = product.variants.map { it.toEntity(product.id) }
        )
    }

    override suspend fun updateProduct(product: Product) {
        productDao.saveProductWithVariants(
            product = product.toEntity(),
            variants = product.variants.map { it.toEntity(product.id) }
        )
    }

    override suspend fun deleteProduct(product: Product) {
        productDao.deleteProduct(product.toEntity())
    }

    override suspend fun reduceStock(productId: String, amount: Double) {
        productDao.reduceStock(productId, amount)
    }

    override suspend fun reduceVariantStock(variantId: String, amount: Double) {
        productDao.reduceVariantStock(variantId, amount)
    }

    override suspend fun upsertProductsBatch(products: List<Product>) {
        if (products.isNotEmpty()) {
            productDao.insertProductsBatch(products.map { it.toEntity() })
        }
    }
}