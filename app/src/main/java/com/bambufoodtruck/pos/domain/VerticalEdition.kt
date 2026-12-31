package com.bambufoodtruck.pos.domain

/**
 * Ediciones verticales especializadas de Bambú P.O.S.
 * Permiten adaptar la interfaz y herramientas según el tipo de establecimiento contratante.
 */
enum class VerticalEdition(
    val code: String,
    val displayName: String,
    val subtitle: String,
    val badgeIcon: String
) {
    RETAIL(
        code = "RETAIL",
        displayName = "Comercio & Gastronomía",
        subtitle = "Food trucks, cafeterías, bodegas, minimarkets y fruterías",
        badgeIcon = "🏪"
    ),
    AUTOMOTRIZ(
        code = "AUTOMOTRIZ",
        displayName = "Automotriz & Movilidad",
        subtitle = "Motolavados, autolavados, talleres mecánicos ligeros y caucheras",
        badgeIcon = "🏍️"
    ),
    PET_VET(
        code = "PET_VET",
        displayName = "Mascotas & Bienestar Animal",
        subtitle = "Groomers, peluquería canina y clínicas veterinarias",
        badgeIcon = "🐾"
    );

    /**
     * Módulos activados por defecto al seleccionar esta edición vertical.
     */
    fun defaultModules(): Set<PosModule> = when (this) {
        RETAIL -> setOf(
            PosModule.INVENTORY_STOCK,
            PosModule.PRODUCT_VARIANTS,
            PosModule.WEIGHT_SCALE,
            PosModule.BARCODE_SCANNER,
            PosModule.THERMAL_PRINTER,
            PosModule.WHATSAPP_ALERTS
        )
        AUTOMOTRIZ -> setOf(
            PosModule.INVENTORY_STOCK,
            PosModule.SERVICES_CATALOG,
            PosModule.SERVICE_COMMISSIONS,
            PosModule.OPEN_WORK_ORDERS,
            PosModule.VEHICLE_PROFILE,
            PosModule.BARCODE_SCANNER,
            PosModule.THERMAL_PRINTER,
            PosModule.WHATSAPP_ALERTS
        )
        PET_VET -> setOf(
            PosModule.INVENTORY_STOCK,
            PosModule.SERVICES_CATALOG,
            PosModule.SERVICE_COMMISSIONS,
            PosModule.OPEN_WORK_ORDERS,
            PosModule.PET_PROFILE,
            PosModule.THERMAL_PRINTER,
            PosModule.WHATSAPP_ALERTS
        )
    }

    companion object {
        fun fromCode(code: String?): VerticalEdition {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RETAIL
        }
    }
}

/**
 * Módulos funcionales activables individualmente según el contrato del cliente.
 */
enum class PosModule(
    val code: String,
    val label: String,
    val description: String
) {
    INVENTORY_STOCK(
        code = "INVENTORY_STOCK",
        label = "Inventario y Control de Stock",
        description = "Control de existencias, costos, márgenes y alertas de stock bajo"
    ),
    PRODUCT_VARIANTS(
        code = "PRODUCT_VARIANTS",
        label = "Variantes y Tamaños",
        description = "Opciones múltiples por producto (tamaños, sabores, presentaciones)"
    ),
    WEIGHT_SCALE(
        code = "WEIGHT_SCALE",
        label = "Venta Fraccionada por Peso (Kg / g)",
        description = "Calculadora automática de pesaje para charcutería, frutería o granel"
    ),
    BARCODE_SCANNER(
        code = "BARCODE_SCANNER",
        label = "Escáner de Códigos / SKU",
        description = "Lectura por cámara o pistola USB/Bluetooth en caja e inventario"
    ),
    THERMAL_PRINTER(
        code = "THERMAL_PRINTER",
        label = "Impresión Térmica Bluetooth",
        description = "Tickets en impresoras ESC/POS (58/80mm) y mini impresoras BLE (MX10)"
    ),
    SERVICES_CATALOG(
        code = "SERVICES_CATALOG",
        label = "Catálogo de Servicios / Mano de Obra",
        description = "Ítems sin descuento de inventario combinables con productos físicos"
    ),
    SERVICE_COMMISSIONS(
        code = "SERVICE_COMMISSIONS",
        label = "Modalidad Casa / Empresa y Comisiones",
        description = "Separa ingresos propios de servicios por comisión en empresa o local"
    ),
    OPEN_WORK_ORDERS(
        code = "OPEN_WORK_ORDERS",
        label = "Órdenes Abiertas y Tablero de Estados",
        description = "Cuentas en espera/proceso antes del cobro final"
    ),
    VEHICLE_PROFILE(
        code = "VEHICLE_PROFILE",
        label = "Ficha Técnica de Vehículo / Moto",
        description = "Registro de placa, tipo, modelo, kilometraje e historial"
    ),
    PET_PROFILE(
        code = "PET_PROFILE",
        label = "Ficha Técnica de Mascota",
        description = "Perfil físico, preferencias de grooming, comportamiento y alertas estéticas"
    ),
    VET_CLINIC(
        code = "VET_CLINIC",
        label = "Clínica Veterinaria (Opcional)",
        description = "Activa reseña médica, vacunas, desparasitación y consulta SOAP dentro de la ficha"
    ),
    WHATSAPP_ALERTS(
        code = "WHATSAPP_ALERTS",
        label = "Avisos y Recibos por WhatsApp",
        description = "Envío directo de comprobantes digitales y aviso de servicio listo"
    );

    companion object {
        fun fromCode(code: String?): PosModule? {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Configuración activa del contrato del establecimiento.
 * Serializa en texto plano para compatibilidad Offline-First y futura sincronización con Supabase.
 */
data class EditionContractConfig(
    val edition: VerticalEdition = VerticalEdition.RETAIL,
    val enabledModules: Set<PosModule> = VerticalEdition.RETAIL.defaultModules()
) {
    fun isModuleEnabled(module: PosModule): Boolean = enabledModules.contains(module)

    fun switchEdition(newEdition: VerticalEdition): EditionContractConfig {
        return EditionContractConfig(
            edition = newEdition,
            enabledModules = newEdition.defaultModules()
        )
    }

    fun toggleModule(module: PosModule): EditionContractConfig {
        val updated = if (enabledModules.contains(module)) {
            enabledModules - module
        } else {
            enabledModules + module
        }
        return copy(enabledModules = updated)
    }

    fun serializeModules(): String {
        return enabledModules.joinToString(",") { it.code }
    }

    companion object {
        fun fromStorage(editionCode: String?, serializedModules: String?): EditionContractConfig {
            val edition = VerticalEdition.fromCode(editionCode)
            if (serializedModules.isNullOrBlank()) {
                return EditionContractConfig(edition = edition, enabledModules = edition.defaultModules())
            }
            val parsed = serializedModules
                .split(",")
                .mapNotNull { PosModule.fromCode(it) }
                .toSet()
            return EditionContractConfig(
                edition = edition,
                enabledModules = if (parsed.isEmpty()) edition.defaultModules() else parsed
            )
        }
    }
}