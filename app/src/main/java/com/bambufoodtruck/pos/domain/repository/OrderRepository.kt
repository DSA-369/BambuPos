package com.bambufoodtruck.pos.domain.repository

import com.bambufoodtruck.pos.domain.Order
import kotlinx.coroutines.flow.Flow

interface OrderRepository {
    fun getTodayOrders(): Flow<List<Order>>
    fun getAllOrders(): Flow<List<Order>>
    suspend fun insertOrder(order: Order)
    suspend fun cancelOrder(orderId: String)
}