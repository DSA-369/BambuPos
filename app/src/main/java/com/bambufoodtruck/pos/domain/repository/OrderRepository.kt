package com.bambufoodtruck.pos.domain.repository

import com.bambufoodtruck.pos.domain.Order
import kotlinx.coroutines.flow.Flow

interface OrderRepository {
    fun getTodayOrders(): Flow<List<Order>>
    fun getOrdersInRange(startOfDayMillis: Long, endOfDayMillis: Long): Flow<List<Order>>
    fun getAllOrders(): Flow<List<Order>>
    suspend fun getAllOrdersOnce(): List<Order>
    suspend fun insertOrder(order: Order)
    suspend fun replaceAllOrders(orders: List<Order>)
    suspend fun cancelOrder(orderId: String)
    suspend fun updateProfileKey(profileType: String, oldKey: String, newKey: String)
    fun getOrdersByShiftId(shiftId: String): Flow<List<Order>>
    suspend fun getOrdersByShiftIdOnce(shiftId: String): List<Order>
}