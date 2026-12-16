package com.bambufoodtruck.pos.core

import android.content.Context
import com.bambufoodtruck.pos.data.local.AppDatabase
import com.bambufoodtruck.pos.domain.Product
import com.bambufoodtruck.pos.domain.ProductVariant
import com.bambufoodtruck.pos.domain.repository.ProductRepository
import java.util.Locale
import java.util.UUID

object SeedDataHelper {

    private const val PREFS_NAME = "bambu_pos_prefs"
    private const val KEY_PRODUCTION_CLEAN_MODE = "production_clean_mode"

    fun isProductionCleanMode(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PRODUCTION_CLEAN_MODE, false)
    }

    suspend fun seedIfNeeded(
        context: Context,
        database: AppDatabase,
        productRepository: ProductRepository
    ) {
        if (isProductionCleanMode(context)) return

        val count = try {
            database.openHelper.readableDatabase
                .query("SELECT COUNT(*) FROM products")
                .use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) else 0
                }
        } catch (_: Exception) {
            0
        }

        if (count > 0) return

        insertMissingSampleProducts(database, productRepository)
    }

    suspend fun forceReloadSeedData(
        context: Context,
        database: AppDatabase,
        productRepository: ProductRepository
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PRODUCTION_CLEAN_MODE, false)
            .apply()

        insertMissingSampleProducts(database, productRepository)
    }

    private suspend fun insertMissingSampleProducts(
        database: AppDatabase,
        productRepository: ProductRepository
    ) {
        val existingNames = mutableSetOf<String>()
        try {
            database.openHelper.readableDatabase
                .query("SELECT LOWER(name) FROM products")
                .use { cursor ->
                    while (cursor.moveToNext()) {
                        existingNames.add(cursor.getString(0))
                    }
                }
        } catch (_: Exception) {
        }

        val cafeId = UUID.randomUUID().toString()
        val sampleProducts = listOf(
            Product(
                id = cafeId,
                name = "Café",
                description = "Café recién colado con opciones de tamaño",
                unitCostUSD = 0.40,
                priceUSD = 1.50,
                category = "Bebidas",
                unitOfMeasure = "Und",
                barcode = "CAFE-01",
                trackStock = false,
                stockQuantity = 0.0,
                variants = listOf(
                    ProductVariant(
                        id = UUID.randomUUID().toString(),
                        productId = cafeId,
                        name = "Pequeño (Espresso)",
                        sku = "CAFE-P",
                        unitCostUSD = 0.30,
                        priceUSD = 1.00,
                        trackStock = true,
                        stockQuantity = 20.0
                    ),
                    ProductVariant(
                        id = UUID.randomUUID().toString(),
                        productId = cafeId,
                        name = "Mediano (Americano)",
                        sku = "CAFE-M",
                        unitCostUSD = 0.40,
                        priceUSD = 1.50,
                        trackStock = true,
                        stockQuantity = 15.0
                    ),
                    ProductVariant(
                        id = UUID.randomUUID().toString(),
                        productId = cafeId,
                        name = "Grande (Latte)",
                        sku = "CAFE-G",
                        unitCostUSD = 0.65,
                        priceUSD = 2.20,
                        trackStock = true,
                        stockQuantity = 10.0
                    )
                )
            ),
            Product(
                name = "Yogurt Griego",
                description = "Yogurt griego artesanal natural",
                unitCostUSD = 3.00,
                priceUSD = 5.00,
                category = "Postres",
                unitOfMeasure = "Und",
                barcode = "YUALI",
                trackStock = true,
                stockQuantity = 10.0
            ),
            Product(
                name = "Waffle Especial",
                description = "Waffle crujiente con toppings",
                unitCostUSD = 1.50,
                priceUSD = 10.00,
                category = "Waffles",
                unitOfMeasure = "Und",
                barcode = "BAMBU",
                trackStock = true,
                stockQuantity = 8.0
            ),
            Product(
                name = "Yogur Natural",
                description = "Porción individual de yogur natural",
                unitCostUSD = 1.00,
                priceUSD = 3.00,
                category = "Yogurt",
                unitOfMeasure = "Und",
                barcode = "YOG-02",
                trackStock = true,
                stockQuantity = 4.0
            ),
            Product(
                name = "Sunday",
                description = "Copa de helado con sirope",
                unitCostUSD = 0.90,
                priceUSD = 3.00,
                category = "Helados",
                unitOfMeasure = "Und",
                barcode = "HEL-01",
                trackStock = true,
                stockQuantity = 12.0
            )
        )

        sampleProducts
            .filter { it.name.lowercase(Locale.getDefault()) !in existingNames }
            .forEach { product ->
                productRepository.insertProduct(product)
            }
    }

    fun resetForProduction(context: Context, database: AppDatabase) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PRODUCTION_CLEAN_MODE, true)
            .apply()

        ImageStorageHelper.clearAllSavedImages(context)
        database.clearAllTables()
    }
}