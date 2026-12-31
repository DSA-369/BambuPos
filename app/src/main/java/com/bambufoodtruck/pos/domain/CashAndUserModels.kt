package com.bambufoodtruck.pos.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Tipos extra guardados en CashMovementEntity.type (String) sin migrar Room.
 */
object ExtraCashMovementTypes {
    const val OPENING_FLOAT = "OPENING_FLOAT"
    const val TIP = "TIP"
    const val ROUNDING_SURPLUS = "ROUNDING_SURPLUS"
}

enum class ChangeResolutionMode(val label: String) {
    RETURN_CHANGE("Entregar vuelto"),
    TIP("Propina"),
    ROUNDING_SURPLUS("Ajuste por redondeo")
}

enum class UserRole(val code: String, val label: String) {
    ADMIN("ADMIN", "Administrador"),
    SUPERVISOR("SUPERVISOR", "Supervisor"),
    CASHIER("CASHIER", "Cajero");

    val canOpenSettings: Boolean get() = this == ADMIN
    val canManageUsers: Boolean get() = this == ADMIN
    val canManageBackup: Boolean get() = this == ADMIN
    val canManageInventory: Boolean get() = this == ADMIN || this == SUPERVISOR
    val canCancelOrders: Boolean get() = this == ADMIN || this == SUPERVISOR
    val canViewTheoreticalReport: Boolean get() = this == ADMIN || this == SUPERVISOR

    companion object {
        fun fromCode(code: String?): UserRole =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CASHIER
    }
}

object PinHasher {
    private val random = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verify(rawPin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        return hashPin(rawPin, salt) == expectedHash
    }
}

data class PosUser(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: UserRole = UserRole.CASHIER,
    val pinSalt: String,
    val pinHash: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun verifyPin(rawPin: String): Boolean = PinHasher.verify(rawPin, pinSalt, pinHash)

    companion object {
        fun create(name: String, role: UserRole, rawPin: String): PosUser {
            val salt = PinHasher.generateSalt()
            return PosUser(
                name = name.trim(),
                role = role,
                pinSalt = salt,
                pinHash = PinHasher.hashPin(rawPin, salt)
            )
        }
    }
}

data class CashSession(
    val id: String = UUID.randomUUID().toString(),
    val openedAt: Long = System.currentTimeMillis(),
    val openedByUserId: String = "",
    val openedByUserName: String = "",
    val openingUsdCash: Double = 0.0,
    val openingVesCash: Double = 0.0,
    val openingVesPagoMovil: Double = 0.0,
    val openingExchangeRateVES: Double = 0.0,
    val notes: String = "",
    val isOpen: Boolean = true,
    val closedAt: Long? = null,
    val closedByUserName: String = ""
)

data class ZCloseReport(
    val id: String = UUID.randomUUID().toString(),
    val sequenceNumber: Int,
    val sessionId: String,
    val openedAt: Long,
    val closedAt: Long = System.currentTimeMillis(),
    val closedByUserId: String,
    val closedByUserName: String,
    val wasBlindClose: Boolean,
    val exchangeRateVES: Double,
    val validOrdersCount: Int,
    val cancelledOrdersCount: Int,
    val salesTotalUSD: Double,
    val tipsTotalUSD: Double,
    val roundingSurplusTotalUSD: Double,
    val legacyDiffTotalUSD: Double,
    val manualExpensesTotalUSD: Double,
    val deliveryAndCommissionsTotalUSD: Double,
    val openingUsdCash: Double,
    val openingVesCash: Double,
    val openingVesPagoMovil: Double,
    val expectedUsdCash: Double,
    val expectedVesCash: Double,
    val expectedVesPagoMovil: Double,
    val expectedVesCard: Double,
    val expectedTotalUSDHistorical: Double,
    val declaredUsdCash: Double,
    val declaredVesCash: Double,
    val declaredVesPagoMovil: Double,
    val declaredVesCard: Double,
    val diffUsdCash: Double,
    val diffVesCash: Double,
    val diffVesPagoMovil: Double,
    val diffVesCard: Double,
    val notes: String = ""
)

data class TipUserSource(
    val id: String,
    val name: String,
    val roleId: String
)

data class TipRecipientOption(
    val id: String,
    val name: String,
    val roleLabel: String,
    val isFromUsers: Boolean = false
) {
    val chipLabel: String
        get() = when {
            name.isBlank() -> "Sin asignar"
            roleLabel.isBlank() -> name
            else -> "$name · $roleLabel"
        }

    companion object {
        val UNASSIGNED = TipRecipientOption(
            id = "",
            name = "",
            roleLabel = "",
            isFromUsers = false
        )
    }
}

fun userRoleLabelFromRoleId(roleId: String): String = when (roleId.trim().lowercase()) {
    "role_admin", "admin" -> "Administrador"
    "role_supervisor", "supervisor" -> "Supervisor"
    "role_cashier", "cashier" -> "Cajero"
    else -> roleId
        .removePrefix("role_")
        .removePrefix("ROLE_")
        .replace('_', ' ')
        .trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        .ifBlank { "Usuario" }
}

fun buildTipRecipientOptions(
    activeUsers: List<TipUserSource>,
    fixedServiceStaff: List<String>
): List<TipRecipientOption> {
    val userNamesLower = mutableSetOf<String>()
    val staffNamesLower = mutableSetOf<String>()
    val result = mutableListOf<TipRecipientOption>()

    // Prioriza usuarios activos de la tabla `users` (traen su rol real)
    activeUsers.forEach { user ->
        val cleanName = user.name.trim()
        if (cleanName.isNotEmpty()) {
            userNamesLower.add(cleanName.lowercase())
            result.add(
                TipRecipientOption(
                    id = user.id,
                    name = cleanName,
                    roleLabel = userRoleLabelFromRoleId(user.roleId),
                    isFromUsers = true
                )
            )
        }
    }

    // Agrega especialistas de `fixedServiceStaff` sin duplicar nombres ya presentes en `users`
    fixedServiceStaff.forEach { staffName ->
        val cleanName = staffName.trim()
        val key = cleanName.lowercase()
        if (cleanName.isNotEmpty() && key !in userNamesLower && staffNamesLower.add(key)) {
            result.add(
                TipRecipientOption(
                    id = "staff:$key",
                    name = cleanName,
                    roleLabel = "Especialista",
                    isFromUsers = false
                )
            )
        }
    }

    return result
}

fun resolveTipMovementRecipientLabel(recipientName: String, referenceLabel: String): String {
    val direct = recipientName.trim()
    if (direct.isNotEmpty()) return direct
    val parts = referenceLabel.split(" · ")
    return if (parts.size >= 2) {
        parts.drop(1).joinToString(" · ").trim().ifBlank { "Sin asignar" }
    } else {
        "Sin asignar"
    }
}