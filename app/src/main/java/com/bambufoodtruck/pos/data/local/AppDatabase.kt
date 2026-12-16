package com.bambufoodtruck.pos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        ProductVariantEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        BusinessConfigEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun orderDao(): OrderDao
    abstract fun businessConfigDao(): BusinessConfigDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_variants` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `priceUSD` REAL NOT NULL,
                        `trackStock` INTEGER NOT NULL,
                        `stockQuantity` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_product_variants_productId` ON `product_variants` (`productId`)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `orders` ADD COLUMN `isSynced` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `order_items` (
                        `id` TEXT NOT NULL,
                        `orderId` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `variantId` TEXT,
                        `productName` TEXT NOT NULL,
                        `priceUSD` REAL NOT NULL,
                        `quantity` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`orderId`) REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_order_items_orderId` ON `order_items` (`orderId`)"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `unitCostUSD` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `unitOfMeasure` TEXT NOT NULL DEFAULT 'Und'")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `minStockAlert` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `expirationDate` TEXT")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `supplierName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `paymentStatus` TEXT NOT NULL DEFAULT 'CONTADO'")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `creditDays` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `isSynced` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `product_variants` ADD COLUMN `sku` TEXT")
                db.execSQL("ALTER TABLE `product_variants` ADD COLUMN `unitCostUSD` REAL NOT NULL DEFAULT 0.0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `deliveryType` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `deliveryProviderName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `deliveryFeeUSD` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `deliveryAddress` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `deliverySettlementMode` TEXT NOT NULL DEFAULT 'NONE'")
            }
        }
    }
}