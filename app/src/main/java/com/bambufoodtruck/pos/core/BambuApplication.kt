package com.bambufoodtruck.pos.core

import android.app.Application
import androidx.room.Room
import com.bambufoodtruck.pos.data.local.AppDatabase
import com.bambufoodtruck.pos.data.repository.OrderRepositoryImpl
import com.bambufoodtruck.pos.data.repository.ProductRepositoryImpl
import com.bambufoodtruck.pos.domain.repository.OrderRepository
import com.bambufoodtruck.pos.domain.repository.ProductRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BambuApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var productRepository: ProductRepository
        private set

    lateinit var orderRepository: OrderRepository
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
                AppDatabase.MIGRATION_10_11
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

        productRepository = ProductRepositoryImpl(database.productDao())
        orderRepository = OrderRepositoryImpl(database.orderDao())

        applicationScope.launch {
            SeedDataHelper.seedIfNeeded(applicationContext, database, productRepository)
        }
    }
}