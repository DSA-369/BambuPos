package com.bambufoodtruck.pos.domain

enum class PosPermission(
    val label: String,
    val category: String,
    val isImplemented: Boolean,
    val plannedPhase: String = ""
) {
    // --- Implementados actualmente en Bambú P.O.S. ---
    SELL_POS("Cobrar ventas en TPV", "Ventas", true),
    EDIT_EXCHANGE_RATE("Modificar tasa de cambio", "Ventas", true),
    HOLD_ORDERS("Guardar y retomar cuentas en espera", "Ventas", true),
    DELETE_HELD_ORDERS("Eliminar cuentas en espera", "Ventas", true),
    MANAGE_TECH_PROFILES("Crear/editar fichas técnicas", "Fichas", true),
    VIEW_CASH_REPORT("Ver Arqueo de Caja (Corte X)", "Caja y Turnos", true),
    CLOSE_SHIFT("Cerrar turno / Arqueo Z", "Caja y Turnos", true),
    VIEW_EXPECTED_ON_BLIND_CLOSE("Ver monto esperado durante arqueo ciego", "Caja y Turnos", true),
    OPEN_HISTORY("Ver historial de ventas y reimprimir", "Ventas", true),
    CANCEL_ORDERS("Anular ventas registradas", "Ventas", true),
    MANAGE_INVENTORY("Crear y editar productos/servicios", "Inventario", true),
    DELETE_PRODUCTS("Eliminar productos del catálogo", "Inventario", true),
    VIEW_COST_AND_MARGIN("Ver costos, márgenes y valor de inventario", "Inventario", true),
    IMPORT_EXPORT_INVENTORY("Importar/exportar CSV y reporte PDF", "Inventario", true),
    OPEN_SETTINGS("Acceder a Ajustes del comercio", "Administración", true),
    EXPORT_RESTORE_BACKUP("Exportar/restaurar respaldo ZIP", "Administración", true),
    RESET_DATABASE("Limpiar BD (Modo producción)", "Administración", true),
    MANAGE_USERS("Administrar usuarios, roles y PIN", "Administración", true),

    // --- Roadmap (ocultos al cliente; visibles solo en licencia MASTER) ---
    APPLY_DISCOUNTS("Aplicar descuentos manuales", "Ventas", false, "Próx."),
    EDIT_CART_PRICE("Editar precio unitario en carrito", "Ventas", false, "Próx."),
    PARTIAL_REFUNDS("Devoluciones parciales", "Ventas", false, "Próx."),
    REGISTER_CASH_DROPS("Sangrías / retiros y refuerzos de caja", "Caja y Turnos", false, "Turnos v2"),
    SUPERVISOR_PIN_OVERRIDE("Autorizar acciones con PIN de supervisor", "Administración", false, "Roles v2"),
    VIEW_AUDIT_LOG("Consultar bitácora de auditoría", "Administración", false, "Roles v2"),
    CREDIT_SALES("Ventas a crédito / cuentas por cobrar", "Ventas", false, "Próx."),
    VOICE_ASSISTANT("Asistente de voz (Hey Bambú)", "IA", false, "Fase 6");

    companion object {
        const val ROLE_ADMIN_ID = "role_admin"
        const val ROLE_SUPERVISOR_ID = "role_supervisor"
        const val ROLE_CASHIER_ID = "role_cashier"

        fun visiblePermissions(isMaster: Boolean): List<PosPermission> =
            values().filter { isMaster || it.isImplemented }

        fun allImplemented(): Set<PosPermission> =
            values().filter { it.isImplemented }.toSet()

        fun parseCsv(csv: String): Set<PosPermission> {
            if (csv.isBlank()) return emptySet()
            return csv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { token -> runCatching { valueOf(token) }.getOrNull() }
                .toSet()
        }

        fun toCsv(permissions: Set<PosPermission>): String =
            permissions.joinToString(",") { it.name }

        fun defaultRolePermissions(roleId: String): Set<PosPermission> = when (roleId) {
            ROLE_ADMIN_ID -> allImplemented()
            ROLE_SUPERVISOR_ID -> setOf(
                SELL_POS,
                EDIT_EXCHANGE_RATE,
                HOLD_ORDERS,
                DELETE_HELD_ORDERS,
                MANAGE_TECH_PROFILES,
                VIEW_CASH_REPORT,
                CLOSE_SHIFT,
                VIEW_EXPECTED_ON_BLIND_CLOSE,
                OPEN_HISTORY,
                CANCEL_ORDERS,
                MANAGE_INVENTORY,
                VIEW_COST_AND_MARGIN
            )
            ROLE_CASHIER_ID -> setOf(
                SELL_POS,
                HOLD_ORDERS,
                MANAGE_TECH_PROFILES,
                CLOSE_SHIFT,
                OPEN_HISTORY
            )
            else -> setOf(SELL_POS, HOLD_ORDERS, OPEN_HISTORY)
        }
    }
}