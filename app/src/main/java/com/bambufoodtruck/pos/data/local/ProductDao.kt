package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Transaction
    @Query("SELECT * FROM products ORDER BY category ASC, name ASC")
    fun getAllProductsWithVariants(): Flow<List<ProductWithVariants>>

    @Query("SELECT * FROM products")
    suspend fun getAllProductEntities(): List<ProductEntity>

    @Query("SELECT * FROM product_variants")
    suspend fun getAllVariantEntities(): List<ProductVariantEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductsBatch(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariants(variants: List<ProductVariantEntity>)

    @Query("DELETE FROM product_variants WHERE productId = :productId")
    suspend fun deleteVariantsByProductId(productId: String)

    @Query("DELETE FROM product_variants")
    suspend fun deleteAllVariants()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Transaction
    suspend fun saveProductWithVariants(
        product: ProductEntity,
        variants: List<ProductVariantEntity>
    ) {
        insertProduct(product)
        deleteVariantsByProductId(product.id)
        if (variants.isNotEmpty()) {
            insertVariants(variants)
        }
    }

    @Transaction
    suspend fun replaceAllCatalog(
        products: List<ProductEntity>,
        variants: List<ProductVariantEntity>
    ) {
        deleteAllVariants()
        deleteAllProducts()
        if (products.isNotEmpty()) {
            insertProductsBatch(products)
        }
        if (variants.isNotEmpty()) {
            insertVariants(variants)
        }
    }

    @Query("UPDATE products SET stockQuantity = MAX(0.0, stockQuantity - :amount), isSynced = 0 WHERE id = :productId AND trackStock = 1")
    suspend fun reduceStock(productId: String, amount: Double)

    @Query("UPDATE product_variants SET stockQuantity = MAX(0.0, stockQuantity - :amount) WHERE id = :variantId AND trackStock = 1")
    suspend fun reduceVariantStock(variantId: String, amount: Double)
}