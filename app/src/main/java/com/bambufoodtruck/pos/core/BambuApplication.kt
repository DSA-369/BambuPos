package com.bambufoodtruck.pos.core

import android.app.Application
import androidx.room.Room
import com.bambufoodtruck.pos.data.local.AppDatabase
import com.bambufoodtruck.pos.data.repository.OrderRepositoryImpl
import com.bambufoodtruck.pos.data.repository.ProductRepositoryImpl
import com.bambufoodtruck.pos.domain.repository.OrderRepository
import com.bambufoodtruck.pos.domain.repository.ProductRepository

class BambuApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var productRepository: ProductRepository
        private set

    lateinit var orderRepository: OrderRepository
        private set

    override fun onCreate() {
        super.onCreate()

        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "bambu_pos_db"
        )
            .addMigrations(
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14,
                AppDatabase.MIGRATION_14_15,
                AppDatabase.MIGRATION_15_16,
                AppDatabase.MIGRATION_16_17
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

        productRepository = ProductRepositoryImpl(database.productDao())
        orderRepository = OrderRepositoryImpl(database.orderDao())
    }
}