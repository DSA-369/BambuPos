package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Transaction
    @Query("SELECT * FROM orders WHERE timestamp >= :startOfDayMillis AND timestamp < :endOfDayMillis ORDER BY timestamp DESC")
    fun getTodayOrders(startOfDayMillis: Long, endOfDayMillis: Long): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE timestamp >= :startOfDayMillis AND timestamp < :endOfDayMillis ORDER BY timestamp DESC")
    fun getOrdersInRange(startOfDayMillis: Long, endOfDayMillis: Long): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    fun getAllOrders(): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    suspend fun getAllOrdersOnce(): List<OrderWithItems>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrders(orders: List<OrderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Transaction
    suspend fun insertOrderWithItems(order: OrderEntity, items: List<OrderItemEntity>) {
        insertOrder(order)
        if (items.isNotEmpty()) {
            insertOrderItems(items)
        }
    }

    @Query("DELETE FROM order_items")
    suspend fun deleteAllOrderItems()

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Transaction
    suspend fun replaceAllOrders(orders: List<OrderEntity>, items: List<OrderItemEntity>) {
        deleteAllOrderItems()
        deleteAllOrders()
        if (orders.isNotEmpty()) {
            insertOrders(orders)
        }
        if (items.isNotEmpty()) {
            insertOrderItems(items)
        }
    }

    @Query("UPDATE orders SET isCancelled = 1, isSynced = 0 WHERE id = :orderId")
    suspend fun cancelOrder(orderId: String)

    @Query("UPDATE orders SET profileKey = :newKey, isSynced = 0 WHERE profileType = :profileType AND profileKey = :oldKey AND profileKey != ''")
    suspend fun updateProfileKey(profileType: String, oldKey: String, newKey: String)

    @Transaction
    @Query("SELECT * FROM orders WHERE profileKey = :profileKey AND profileKey != '' ORDER BY timestamp DESC")
    fun getOrdersByProfileKey(profileKey: String): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE shiftId = :shiftId ORDER BY timestamp DESC")
    fun getOrdersByShiftId(shiftId: String): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE shiftId = :shiftId ORDER BY timestamp DESC")
    suspend fun getOrdersByShiftIdOnce(shiftId: String): List<OrderWithItems>
}