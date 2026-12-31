package com.bambufoodtruck.pos.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "business_config")
data class BusinessConfigEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "BAMBÚ POS",
    val taxId: String = "J-00000000-0",
    val phone: String = "+584243440461",
    val instagram: String = "@bambu_pos",
    val address: String = "Caracas, Venezuela",
    val receiptHeader: String = "¡Gracias por preferirnos!",
    val receiptFooter: String = "¡Vuelve pronto!",
    val logoUri: String? = null,
    val blindShiftCloseEnabled: Boolean = false
)