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
        BusinessConfigEntity::class,
        TechnicalProfileEntity::class,
        CashMovementEntity::class,
        RoleEntity::class,
        UserEntity::class,
        CashShiftEntity::class
    ],
    version = 17,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun orderDao(): OrderDao
    abstract fun businessConfigDao(): BusinessConfigDao
    abstract fun technicalProfileDao(): TechnicalProfileDao
    abstract fun cashMovementDao(): CashMovementDao
    abstract fun roleDao(): RoleDao
    abstract fun userDao(): UserDao
    abstract fun cashShiftDao(): CashShiftDao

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

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `isService` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `commissionPercent` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `commissionFixedUSD` REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE `order_items` ADD COLUMN `isService` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `order_items` ADD COLUMN `staffName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `order_items` ADD COLUMN `commissionUSD` REAL NOT NULL DEFAULT 0.0")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Columnas snapshot en órdenes para historial y sincronización con Supabase
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `profileType` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `profileKey` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `profileSnapshotJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_orders_profileKey` ON `orders` (`profileKey`)")

                // Tabla maestra reutilizable de vehículos y mascotas
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `technical_profiles` (
                        `id` TEXT NOT NULL,
                        `profileType` TEXT NOT NULL,
                        `profileKey` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `ownerPhone` TEXT NOT NULL,
                        `profileJson` TEXT NOT NULL,
                        `alertDate` TEXT NOT NULL,
                        `alertKm` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_technical_profiles_profileType_profileKey` ON `technical_profiles` (`profileType`, `profileKey`)"
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_movements` (
                        `id` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `orderId` TEXT,
                        `referenceLabel` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `amountUSD` REAL NOT NULL,
                        `amountVES` REAL NOT NULL,
                        `exchangeRateVES` REAL NOT NULL,
                        `isCancelled` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_movements_timestamp` ON `cash_movements` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_movements_orderId` ON `cash_movements` (`orderId`)"
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Vincular órdenes existentes y nuevas a turno + usuario
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `shiftId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `createdByUserId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `createdByUserName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_orders_shiftId` ON `orders` (`shiftId`)")

                // 2. Vincular movimientos de caja a turno + usuario
                db.execSQL("ALTER TABLE `cash_movements` ADD COLUMN `shiftId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cash_movements` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cash_movements` ADD COLUMN `userName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_movements_shiftId` ON `cash_movements` (`shiftId`)")

                // 3. Tabla de roles y siembra inicial de los 3 roles del sistema
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `roles` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `permissionsCsv` TEXT NOT NULL,
                        `isSystemRole` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `roles` (`id`, `name`, `permissionsCsv`, `isSystemRole`, `isSynced`)
                    VALUES (
                        'role_admin',
                        'Administrador',
                        'SELL_POS,EDIT_EXCHANGE_RATE,HOLD_ORDERS,DELETE_HELD_ORDERS,MANAGE_TECH_PROFILES,VIEW_CASH_REPORT,CLOSE_SHIFT,VIEW_EXPECTED_ON_BLIND_CLOSE,OPEN_HISTORY,CANCEL_ORDERS,MANAGE_INVENTORY,DELETE_PRODUCTS,VIEW_COST_AND_MARGIN,IMPORT_EXPORT_INVENTORY,OPEN_SETTINGS,EXPORT_RESTORE_BACKUP,RESET_DATABASE,MANAGE_USERS',
                        1,
                        0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `roles` (`id`, `name`, `permissionsCsv`, `isSystemRole`, `isSynced`)
                    VALUES (
                        'role_supervisor',
                        'Supervisor',
                        'SELL_POS,EDIT_EXCHANGE_RATE,HOLD_ORDERS,DELETE_HELD_ORDERS,MANAGE_TECH_PROFILES,VIEW_CASH_REPORT,CLOSE_SHIFT,VIEW_EXPECTED_ON_BLIND_CLOSE,OPEN_HISTORY,CANCEL_ORDERS,MANAGE_INVENTORY,VIEW_COST_AND_MARGIN',
                        1,
                        0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `roles` (`id`, `name`, `permissionsCsv`, `isSystemRole`, `isSynced`)
                    VALUES (
                        'role_cashier',
                        'Cajero',
                        'SELL_POS,HOLD_ORDERS,MANAGE_TECH_PROFILES,CLOSE_SHIFT,OPEN_HISTORY',
                        1,
                        0
                    )
                    """.trimIndent()
                )

                // 4. Tabla de usuarios (PIN guardado como salt:hash)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `pinHash` TEXT NOT NULL,
                        `roleId` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_roleId` ON `users` (`roleId`)")

                // 5. Tabla de turnos / sesiones de caja (Fondo inicial + Arqueo ciego + Cierre Z)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_shifts` (
                        `id` TEXT NOT NULL,
                        `shiftNumber` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `openedAt` INTEGER NOT NULL,
                        `closedAt` INTEGER,
                        `openedByUserId` TEXT NOT NULL,
                        `openedByUserName` TEXT NOT NULL,
                        `closedByUserId` TEXT NOT NULL,
                        `closedByUserName` TEXT NOT NULL,
                        `openingUsdCash` REAL NOT NULL,
                        `openingVesCash` REAL NOT NULL,
                        `expectedUsdCash` REAL NOT NULL,
                        `expectedVesCash` REAL NOT NULL,
                        `expectedVesCard` REAL NOT NULL,
                        `expectedVesPagoMovil` REAL NOT NULL,
                        `countedUsdCash` REAL NOT NULL,
                        `countedVesCash` REAL NOT NULL,
                        `countedVesCard` REAL NOT NULL,
                        `countedVesPagoMovil` REAL NOT NULL,
                        `diffUsdCash` REAL NOT NULL,
                        `diffVesCash` REAL NOT NULL,
                        `diffVesCard` REAL NOT NULL,
                        `diffVesPagoMovil` REAL NOT NULL,
                        `totalSalesUSD` REAL NOT NULL,
                        `totalSurplusUSD` REAL NOT NULL,
                        `totalTipsUSD` REAL NOT NULL,
                        `totalExpensesUSD` REAL NOT NULL,
                        `ordersCount` INTEGER NOT NULL,
                        `wasBlindClose` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_shifts_status` ON `cash_shifts` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_shifts_openedAt` ON `cash_shifts` (`openedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_shifts_shiftNumber` ON `cash_shifts` (`shiftNumber`)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `business_config` ADD COLUMN `blindShiftCloseEnabled` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `cash_movements` ADD COLUMN `recipientId` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `cash_movements` ADD COLUMN `recipientName` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_movements_recipientId` ON `cash_movements` (`recipientId`)"
                )
            }
        }
    }
}