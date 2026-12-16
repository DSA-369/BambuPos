package com.bambufoodtruck.pos.data.repository

import com.bambufoodtruck.pos.data.local.OrderDao
import com.bambufoodtruck.pos.data.local.toDomain
import com.bambufoodtruck.pos.data.local.toEntity
import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.repository.OrderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OrderRepositoryImpl(
    private val orderDao: OrderDao
) : OrderRepository {

    override fun getTodayOrders(): Flow<List<Order>> {
        return orderDao.getTodayOrders().map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getAllOrders(): Flow<List<Order>> {
        return orderDao.getAllOrders().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun insertOrder(order: Order) {
        orderDao.insertOrderWithItems(
            order = order.toEntity(),
            items = order.items.map { it.toEntity(order.id) }
        )
    }

    override suspend fun cancelOrder(orderId: String) {
        orderDao.cancelOrder(orderId)
    }
}