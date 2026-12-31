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
        val (startOfDayMillis, endOfDayMillis) = getLocalDayBoundsMillis(System.currentTimeMillis())
        return getOrdersInRange(startOfDayMillis, endOfDayMillis)
    }

    override fun getOrdersInRange(startOfDayMillis: Long, endOfDayMillis: Long): Flow<List<Order>> {
        return orderDao.getOrdersInRange(startOfDayMillis, endOfDayMillis).map { list ->
            list.map { it.toDomain() }
        }
    }

    private fun getLocalDayBoundsMillis(referenceMillis: Long): Pair<Long, Long> {
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = referenceMillis
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        val startOfDay = calendar.timeInMillis
        calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
        val endOfDay = calendar.timeInMillis
        return startOfDay to endOfDay
    }

    override fun getAllOrders(): Flow<List<Order>> {
        return orderDao.getAllOrders().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getAllOrdersOnce(): List<Order> {
        return orderDao.getAllOrdersOnce().map { it.toDomain() }
    }

    override suspend fun insertOrder(order: Order) {
        orderDao.insertOrderWithItems(
            order = order.toEntity(),
            items = order.items.map { it.toEntity(order.id) }
        )
    }

    override suspend fun replaceAllOrders(orders: List<Order>) {
        val orderEntities = orders.map { it.toEntity() }
        val itemEntities = orders.flatMap { order ->
            order.items.map { item -> item.toEntity(order.id) }
        }
        orderDao.replaceAllOrders(orderEntities, itemEntities)
    }

    override suspend fun cancelOrder(orderId: String) {
        orderDao.cancelOrder(orderId)
    }

    override suspend fun updateProfileKey(profileType: String, oldKey: String, newKey: String) {
        orderDao.updateProfileKey(profileType, oldKey, newKey)
    }

    override fun getOrdersByShiftId(shiftId: String): Flow<List<Order>> {
        return orderDao.getOrdersByShiftId(shiftId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getOrdersByShiftIdOnce(shiftId: String): List<Order> {
        return orderDao.getOrdersByShiftIdOnce(shiftId).map { it.toDomain() }
    }
}