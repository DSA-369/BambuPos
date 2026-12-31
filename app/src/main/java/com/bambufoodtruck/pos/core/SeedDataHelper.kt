package com.bambufoodtruck.pos.core

import android.content.Context
import com.bambufoodtruck.pos.data.local.AppDatabase

object SeedDataHelper {

    private const val PREFS_NAME = "bambu_pos_prefs"
    private const val KEY_ADMIN_PASSWORD = "admin_password"
    private const val KEY_HELD_ORDERS = "saved_held_orders_json"
    private const val KEY_FIXED_RIDERS = "fixed_delivery_riders"
    private const val KEY_FIXED_STAFF = "fixed_service_staff"
    const val DEFAULT_ADMIN_PASSWORD = "bambupos"

    fun resetForProduction(context: Context, database: AppDatabase) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADMIN_PASSWORD, DEFAULT_ADMIN_PASSWORD)
            .remove(KEY_HELD_ORDERS)
            .remove(KEY_FIXED_RIDERS)
            .remove(KEY_FIXED_STAFF)
            .apply()

        ImageStorageHelper.clearAllSavedImages(context)
        database.clearAllTables()
    }
}