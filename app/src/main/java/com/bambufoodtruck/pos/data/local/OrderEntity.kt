package com.bambufoodtruck.pos.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.OrderItem

@Entity(
    tableName = "orders",
    indices = [
        Index(value = ["profileKey"]),
        Index(value = ["shiftId"])
    ]
)
data class OrderEntity(
    @PrimaryKey val id: String,
    val totalUSD: Double,
    val exchangeRateVES: Double,
    val paidUsdCash: Double,
    val paidVesCash: Double,
    val paidVesCard: Double,
    val paidVesPagoMovil: Double,
    val customerName: String,
    val customerPhone: String,
    val timestamp: Long,
    val isCancelled: Boolean = false,
    val isSynced: Boolean = false,
    val deliveryType: String = "NONE",
    val deliverySettlementMode: String = "NONE",
    val deliveryProviderName: String = "",
    val deliveryFeeUSD: Double = 0.0,
    val deliveryAddress: String = "",
    val profileType: String = "NONE",
    val profileKey: String = "",
    val profileSnapshotJson: String = "",
    val shiftId: String = "",
    val createdByUserId: String = "",
    val createdByUserName: String = ""
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["orderId"])]
)
data class OrderItemEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val productId: String,
    val variantId: String?,
    val productName: String,
    val priceUSD: Double,
    val quantity: Double,
    val isService: Boolean = false,
    val staffName: String = "",
    val commissionUSD: Double = 0.0
)

data class OrderWithItems(
    @Embedded val order: OrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val items: List<OrderItemEntity>
)

fun OrderItemEntity.toDomain(): OrderItem = OrderItem(
    id = id,
    productId = productId,
    productName = productName,
    priceUSD = priceUSD,
    quantity = quantity,
    variantId = variantId,
    isService = isService,
    staffName = staffName,
    commissionUSD = commissionUSD
)

fun OrderItem.toEntity(parentOrderId: String): OrderItemEntity = OrderItemEntity(
    id = id,
    orderId = parentOrderId,
    productId = productId,
    variantId = variantId,
    productName = productName,
    priceUSD = priceUSD,
    quantity = quantity,
    isService = isService,
    staffName = staffName,
    commissionUSD = commissionUSD
)

fun OrderEntity.toDomain(items: List<OrderItem> = emptyList()): Order {
    return Order(
        id = id,
        totalUSD = totalUSD,
        exchangeRateVES = exchangeRateVES,
        paidUsdCash = paidUsdCash,
        paidVesCash = paidVesCash,
        paidVesCard = paidVesCard,
        paidVesPagoMovil = paidVesPagoMovil,
        customerName = customerName,
        customerPhone = customerPhone,
        timestamp = timestamp,
        isCancelled = isCancelled,
        deliveryType = deliveryType,
        deliverySettlementMode = deliverySettlementMode,
        deliveryProviderName = deliveryProviderName,
        deliveryFeeUSD = deliveryFeeUSD,
        deliveryAddress = deliveryAddress,
        profileType = profileType,
        profileKey = profileKey,
        profileSnapshotJson = profileSnapshotJson,
        shiftId = shiftId,
        createdByUserId = createdByUserId,
        createdByUserName = createdByUserName,
        items = items
    )
}

fun OrderWithItems.toDomain(): Order = order.toDomain(
    items = items.map { it.toDomain() }
)

fun Order.toEntity(): OrderEntity {
    return OrderEntity(
        id = id,
        totalUSD = totalUSD,
        exchangeRateVES = exchangeRateVES,
        paidUsdCash = paidUsdCash,
        paidVesCash = paidVesCash,
        paidVesCard = paidVesCard,
        paidVesPagoMovil = paidVesPagoMovil,
        customerName = customerName,
        customerPhone = customerPhone,
        timestamp = timestamp,
        isCancelled = isCancelled,
        deliveryType = deliveryType,
        deliverySettlementMode = deliverySettlementMode,
        deliveryProviderName = deliveryProviderName,
        deliveryFeeUSD = deliveryFeeUSD,
        deliveryAddress = deliveryAddress,
        profileType = profileType,
        profileKey = profileKey,
        profileSnapshotJson = profileSnapshotJson,
        shiftId = shiftId,
        createdByUserId = createdByUserId,
        createdByUserName = createdByUserName
    )
}