package com.bambufoodtruck.pos.presentation.pos

import com.bambufoodtruck.pos.domain.CashSession
import com.bambufoodtruck.pos.domain.ChangeResolutionMode
import com.bambufoodtruck.pos.domain.ExtraCashMovementTypes
import com.bambufoodtruck.pos.domain.MoneyMath
import com.bambufoodtruck.pos.domain.PosUser
import com.bambufoodtruck.pos.domain.UserRole
import com.bambufoodtruck.pos.domain.ZCloseReport
import com.bambufoodtruck.pos.domain.HeldOrder
import com.bambufoodtruck.pos.domain.HeldOrderStatus
import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.OrderItem
import com.bambufoodtruck.pos.domain.CashMovement
import com.bambufoodtruck.pos.domain.Product
import com.bambufoodtruck.pos.domain.ProductVariant
import com.bambufoodtruck.pos.domain.DeliverySettlementMode
import com.bambufoodtruck.pos.domain.DeliveryType
import com.bambufoodtruck.pos.domain.EditionContractConfig
import com.bambufoodtruck.pos.domain.LicenseInfo
import com.bambufoodtruck.pos.domain.LicensePlan
import com.bambufoodtruck.pos.domain.LicenseStatus
import com.bambufoodtruck.pos.domain.PosModule
import com.bambufoodtruck.pos.domain.TechnicalProfileRecord
import com.bambufoodtruck.pos.domain.TechnicalProfileSnapshot
import com.bambufoodtruck.pos.domain.TipRecipientOption
import com.bambufoodtruck.pos.domain.VerticalEdition
import com.bambufoodtruck.pos.data.local.CashMovementEntity
import com.bambufoodtruck.pos.data.local.toDomain
import com.bambufoodtruck.pos.ui.theme.BrandPalette
import com.bambufoodtruck.pos.ui.theme.ThemeMode
import java.util.UUID

/**
 * Representa un ítem dentro del carrito de compra (con o sin variante).
 */
data class CartItem(
    val product: Product,
    val variant: ProductVariant? = null,
    val quantity: Double = 1.0,
    val notes: String = "",
    val assignedStaffName: String = ""
) {
    val unitPriceUSD: Double get() = variant?.priceUSD ?: product.priceUSD
    val subtotalUSD: Double get() = MoneyMath.roundCents(unitPriceUSD * quantity)
    val displayName: String get() = if (variant != null) "${product.name} (${variant.name})" else product.name
    val isWeightItem: Boolean
        get() = variant == null && !product.isService && (product.isSoldByWeight || product.unitOfMeasure.equals("Kg", ignoreCase = true))
    val isServiceItem: Boolean get() = product.isService
    val unitCommissionUSD: Double
        get() = if (product.isService) product.calculateUnitCommissionUSD(unitPriceUSD) else 0.0
    val totalCommissionUSD: Double
        get() = unitCommissionUSD * quantity

}

/**
 * Modelo temporal para editar variantes dentro del formulario de producto.
 * El precio inicia vacío para que el usuario defina el valor exacto.
 */
data class VariantFormItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val sku: String = "",
    val unitCostUSD: String = "",
    val priceUSD: String = "",
    val trackStock: Boolean = false,
    val stockQuantity: String = ""
)

/**
 * Estado reactivo completo de la pantalla del TPV.
 */
data class DeliveryRiderWeeklySummary(
    val providerName: String,
    val isFixedRider: Boolean,
    val deliveryCount: Int,
    val totalFeesUSD: Double,
    val totalOrdersUSD: Double
)

data class StaffCommissionSummary(
    val staffName: String,
    val serviceCount: Int,
    val totalServicesRevenueUSD: Double,
    val totalCommissionUSD: Double
)

@Suppress("unused")
enum class PaymentMethod { CASH, PAGO_MOVIL, CARD, MIXED }
enum class PasswordTarget { SETTINGS, CASH_REPORT }

enum class ReportPeriodPreset(val label: String) {
    TODAY("Hoy"),
    YESTERDAY("Ayer"),
    LAST_7_DAYS("Últimos 7d"),
    SINGLE_DAY("Fecha"),
    CUSTOM_RANGE("Rango")
}

enum class ReportPaymentMethod(val code: String, val label: String) {
    USD_CASH("USD_CASH", "Efectivo ($ USD)"),
    VES_CASH("VES_CASH", "Efectivo (Bs.)"),
    VES_PAGO_MOVIL("VES_PAGO_MOVIL", "Pago Móvil"),
    VES_CARD("VES_CARD", "Punto de Venta")
}
enum class TipDistributionMode(val code: String, val label: String, val description: String) {
    SHARED_POOL(
        code = "SHARED_POOL",
        label = "Compartida",
        description = "Muestra un monto acumulado único de propinas."
    ),
    INDIVIDUAL(
        code = "INDIVIDUAL",
        label = "Individual",
        description = "Asigna propinas por especialista o cajero."
    );

    companion object {
        fun fromCode(code: String?): TipDistributionMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SHARED_POOL
    }
}

data class PosUiState(
    val products: List<Product> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val exchangeRateVES: Double = 36.5,
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val isCheckoutDialogVisible: Boolean = false,
    val isReportDialogVisible: Boolean = false,
    val selectedPaymentMethod: PaymentMethod = PaymentMethod.MIXED,
    val activeUsersForTips: List<TipRecipientOption> = emptyList(),
    val selectedTipRecipientId: String = "",
    val selectedTipRecipientName: String = "",
    val selectedTipRecipientLabel: String = "",

    // Desglose de pagos mixtos
    val paidUsdCash: Double = 0.0,
    val paidVesCash: Double = 0.0,
    val paidVesCard: Double = 0.0,
    val paidVesPagoMovil: Double = 0.0,
    // Distribución de vuelto mixto y chip "Sin vuelto / Propina / Redondeo"
    val isChangeWaived: Boolean = false,
    val changeResolutionMode: ChangeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
    val changeUsdCash: Double = 0.0,
    val changeVesCash: Double = 0.0,
    val changeVesPagoMovil: Double = 0.0,

    // Configuración de Marca Blanca del Comercio
    val businessName: String = "BAMBÚ POS",
    val businessTaxId: String = "J-00000000-0",
    val businessPhone: String = "+584243440461",
    val businessInstagram: String = "@bambu_pos",
    val businessAddress: String = "Caracas, Venezuela",
    val adminPassword: String = "bambupos",
    val logoUri: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val brandPalette: BrandPalette = BrandPalette.BAMBU_GREEN,
    val contractConfig: EditionContractConfig = EditionContractConfig(),
    val deviceFingerprint: String = "",
    val licenseInfo: LicenseInfo = LicenseInfo(),
    val licenseInputKey: String = "",
    val licenseFeedbackMessage: String? = null,
    val licenseFeedbackIsError: Boolean = false,
    val masterDeveloperKeyInput: String = "",
    val isMasterGeneratorUnlocked: Boolean = false,
    val generatedLicenseKey: String = "",
    val genLicenseEdition: VerticalEdition = VerticalEdition.RETAIL,
    val genLicensePlan: LicensePlan = LicensePlan.DEMO_15,
    val genLicenseTaxId: String = "",
    val genLicenseDeviceId: String = "",
    val printerAddress: String = com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS,
    val printerName: String = com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_NAME,
    val printerPaperWidthMm: Int = 58,
    val simulatedTicketText: String? = null,

    // Diálogos de Ajustes y Clave de Seguridad
    val isPasswordDialogVisible: Boolean = false,
    val pendingPasswordTarget: PasswordTarget = PasswordTarget.SETTINGS,
    val requireReportPassword: Boolean = true,
    val editRequireReportPassword: Boolean = true,
    val tipDistributionMode: TipDistributionMode = TipDistributionMode.SHARED_POOL,
    val editTipDistributionMode: TipDistributionMode = TipDistributionMode.SHARED_POOL,
    val isSettingsDialogVisible: Boolean = false,
    val passwordInput: String = "",
    val passwordError: Boolean = false,

    // Campos editables de Ajustes
    val editBusinessName: String = "",
    val editBusinessTaxId: String = "",
    val editBusinessPhone: String = "",
    val editBusinessInstagram: String = "",
    val editBusinessAddress: String = "",
    val editAdminPassword: String = "",
    val editLogoUri: String? = null,
    val editThemeMode: ThemeMode = ThemeMode.SYSTEM,
    val editBrandPalette: BrandPalette = BrandPalette.BAMBU_GREEN,
    val editContractConfig: EditionContractConfig = EditionContractConfig(),
    val editPrinterAddress: String = com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS,
    val editPrinterName: String = com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_NAME,
    val editPrinterPaperWidthMm: Int = 58,
    // Gestión de Inventario y Formulario de Productos
    val isInventoryDialogVisible: Boolean = false,
    val isProductFormDialogVisible: Boolean = false,
    val editingProduct: Product? = null,
    val productFormName: String = "",
    val productFormPriceUSD: String = "",
    val productFormCategory: String = "",
    val productFormUnitOfMeasure: String = "Und",
    val productFormUnitCostUSD: String = "",
    val productFormTotalCostUSD: String = "",
    val productFormMarginPercent: String = "",
    val productFormSku: String = "",
    val productFormStock: String = "",
    val productFormTrackStock: Boolean = false,
    val productFormImageUri: String? = null,
    val productFormLocation: String = "",
    val productFormMinStockAlert: String = "",
    val productFormHasExpiration: Boolean = false,
    val productFormExpirationDate: String = "",
    val productFormDescription: String = "",
    val productFormPaymentStatus: String = "CONTADO",
    val productFormSupplierName: String = "",
    val productFormCreditDays: String = "",
    val productFormIsService: Boolean = false,
    val productFormCommissionPercent: String = "",
    val productFormCommissionFixedUSD: String = "",
    val productFormVariants: List<VariantFormItem> = emptyList(),
    val productForVariantSelection: Product? = null,
    val productForWeightCalculation: Product? = null,
    val isScannerDialogVisible: Boolean = false,

    // Módulo de Servicios y Comisiones por Trabajador
    val fixedServiceStaff: List<String> = emptyList(),
    val newServiceStaffInput: String = "",
    val defaultServiceStaffName: String = "",

    // Módulo Universal de Delivery
    val deliveryType: DeliveryType = DeliveryType.NONE,
    val deliverySettlementMode: DeliverySettlementMode = DeliverySettlementMode.NONE,
    val deliveryFeeUSD: Double = 0.0,
    val deliveryProviderName: String = "",
    val deliveryAddress: String = "",
    val fixedDeliveryRiders: List<String> = emptyList(),
    val newFixedRiderInput: String = "",

    // Opciones de recibo
    val shouldPrintReceipt: Boolean = true,
    val shouldSendWhatsApp: Boolean = false,
    val customerPhone: String = "",
    val customerName: String = "",

    // Módulo de Órdenes Abiertas / Cuentas en Espera (Bloque B)
    val heldOrders: List<HeldOrder> = emptyList(),
    val isHeldOrdersDialogVisible: Boolean = false,
    val isHoldOrderFormVisible: Boolean = false,
    val activeHeldOrderId: String? = null,
    val holdFormLabel: String = "",
    val holdFormCustomerName: String = "",
    val holdFormCustomerPhone: String = "",
    val holdFormStatus: HeldOrderStatus = HeldOrderStatus.WAITING,
    val holdFormNotes: String = "",

    // Módulo de Fichas Técnicas (Vehículo / Mascota / Clínica Vet - Bloque C1)
    val activeTechnicalProfile: TechnicalProfileSnapshot = TechnicalProfileSnapshot(),
    val activeTechnicalProfileId: String? = null,
    val isTechnicalProfileDialogVisible: Boolean = false,
    val savedTechnicalProfiles: List<TechnicalProfileRecord> = emptyList(),

    // Historial General de Ventas y Anulación
    val todayOrders: List<Order> = emptyList(),
    val todayCashMovements: List<CashMovementEntity> = emptyList(),
    val allOrders: List<Order> = emptyList(),
    val selectedOrderForDetail: Order? = null,
    val isHistoryDialogVisible: Boolean = false,
    val orderToCancel: Order? = null,
    val orderSearchQuery: String = "",
    val reportPeriodPreset: ReportPeriodPreset = ReportPeriodPreset.TODAY,
    val reportStartDateMillis: Long = 0L,
    val reportEndDateMillis: Long = 0L,
    val reportOrders: List<Order> = emptyList(),
    val reportCashMovements: List<CashMovementEntity> = emptyList()
) {
    val safeExchangeRateVES: Double get() = if (exchangeRateVES > 0.0) exchangeRateVES else 1.0

    val productsSubtotalUSD: Double get() = MoneyMath.fromCents(cart.sumOf { MoneyMath.toCents(it.subtotalUSD) })
    val activeDeliveryFeeUSD: Double
        get() = when {
            deliveryType == DeliveryType.NONE -> 0.0
            deliveryType == DeliveryType.EXTERNAL_APP &&
                    deliverySettlementMode == DeliverySettlementMode.CUSTOMER_PAYS_DIRECT -> 0.0
            else -> MoneyMath.roundCents(deliveryFeeUSD.coerceAtLeast(0.0))
        }
    val totalCents: Long get() = MoneyMath.toCents(productsSubtotalUSD) + MoneyMath.toCents(activeDeliveryFeeUSD)
    val totalUSD: Double get() = MoneyMath.fromCents(totalCents)
    val totalVES: Double get() = MoneyMath.roundCents(totalUSD * safeExchangeRateVES)

    val paidVesTotal: Double get() = MoneyMath.roundCents(paidVesCash + paidVesCard + paidVesPagoMovil)
    val totalPaidCents: Long
        get() = MoneyMath.toCents(paidUsdCash) +
                MoneyMath.vesToUsdCents(paidVesTotal, safeExchangeRateVES)
    val totalPaidUSD: Double get() = MoneyMath.fromCents(totalPaidCents)
    val remainingCents: Long get() = (totalCents - totalPaidCents).coerceAtLeast(0L)
    val remainingUSD: Double get() = MoneyMath.fromCents(remainingCents)
    val remainingVES: Double get() = MoneyMath.roundCents(remainingUSD * safeExchangeRateVES)

    val changeCents: Long get() = (totalPaidCents - totalCents).coerceAtLeast(0L)
    val changeUSD: Double get() = MoneyMath.fromCents(changeCents)
    val changeVES: Double get() = MoneyMath.roundCents(changeUSD * safeExchangeRateVES)

    val isPaymentComplete: Boolean get() = totalPaidCents >= totalCents

    val allocatedChangeCents: Long
        get() = MoneyMath.toCents(changeUsdCash) +
                MoneyMath.vesToUsdCents(changeVesCash + changeVesPagoMovil, safeExchangeRateVES)

    val allocatedChangeUSD: Double
        get() = MoneyMath.fromCents(allocatedChangeCents)

    val unallocatedChangeCents: Long
        get() = if (changeResolutionMode != ChangeResolutionMode.RETURN_CHANGE || isChangeWaived) {
            0L
        } else {
            (changeCents - allocatedChangeCents).coerceAtLeast(0L)
        }

    val unallocatedChangeUSD: Double
        get() = MoneyMath.fromCents(unallocatedChangeCents)

    val unallocatedChangeVES: Double
        get() = MoneyMath.roundCents(unallocatedChangeUSD * safeExchangeRateVES)

    val overAllocatedChangeCents: Long
        get() = if (changeResolutionMode != ChangeResolutionMode.RETURN_CHANGE || isChangeWaived) {
            0L
        } else {
            (allocatedChangeCents - changeCents).coerceAtLeast(0L)
        }

    val overAllocatedChangeUSD: Double
        get() = MoneyMath.fromCents(overAllocatedChangeCents)

    val isChangeBalanced: Boolean
        get() = changeCents <= 0L ||
                changeResolutionMode != ChangeResolutionMode.RETURN_CHANGE ||
                isChangeWaived ||
                allocatedChangeCents == changeCents

    val canCompleteCheckout: Boolean
        get() = isPaymentComplete && isChangeBalanced

    val predominantPaymentMethod: ReportPaymentMethod
        get() {
            val candidates = listOf(
                ReportPaymentMethod.USD_CASH to MoneyMath.toCents(paidUsdCash),
                ReportPaymentMethod.VES_CASH to MoneyMath.vesToUsdCents(paidVesCash, safeExchangeRateVES),
                ReportPaymentMethod.VES_PAGO_MOVIL to MoneyMath.vesToUsdCents(paidVesPagoMovil, safeExchangeRateVES),
                ReportPaymentMethod.VES_CARD to MoneyMath.vesToUsdCents(paidVesCard, safeExchangeRateVES)
            )
            return candidates.filter { it.second > 0L }.maxByOrNull { it.second }?.first
                ?: ReportPaymentMethod.USD_CASH
        }

    // Métricas reactivas de Arqueo por Día o Rango (USD principal con tasa actual)
    val validReportOrders: List<Order> get() = reportOrders.filter { !it.isCancelled }
    val reportTotalUSD: Double get() = validReportOrders.sumOf { it.totalUSD }
    val reportUsdCash: Double get() = validReportOrders.sumOf { it.paidUsdCash }
    val reportVesCash: Double get() = validReportOrders.sumOf { it.paidVesCash }
    val reportVesCard: Double get() = validReportOrders.sumOf { it.paidVesCard }
    val reportVesPagoMovil: Double get() = validReportOrders.sumOf { it.paidVesPagoMovil }

    val validReportCashMovements: List<CashMovementEntity>
        get() = reportCashMovements.filter { !it.isCancelled }

    val reportManualExpenseMovements: List<CashMovementEntity>
        get() = validReportCashMovements.filter { it.type.equals("MANUAL_EXPENSE", ignoreCase = true) }

    val reportDeliveryAndCommissionMovements: List<CashMovementEntity>
        get() = validReportCashMovements.filter {
            it.type.equals("DELIVERY_IMMEDIATE", ignoreCase = true) ||
                    it.type.equals("COMMISSION_PAYOUT", ignoreCase = true)
        }

    val reportChangeMovements: List<CashMovementEntity>
        get() = validReportCashMovements.filter { it.type.equals("CHANGE", ignoreCase = true) }
    val reportRoundingSurplusMovements: List<CashMovementEntity>
        get() = validReportCashMovements.filter {
            it.type.equals(ExtraCashMovementTypes.ROUNDING_SURPLUS, ignoreCase = true)
        }

    val reportTipMovements: List<CashMovementEntity>
        get() = validReportCashMovements.filter {
            it.type.equals(ExtraCashMovementTypes.TIP, ignoreCase = true)
        }

    val reportRoundingSurplusUSD: Double
        get() = reportRoundingSurplusMovements.sumOf { it.amountUSD }

    val reportTipsUSD: Double
        get() = reportTipMovements.sumOf { it.amountUSD }

    val reportManualExpensesUSD: Double
        get() = reportManualExpenseMovements.sumOf { it.amountUSD }

    val reportDeliveryAndCommissionsUSD: Double
        get() = reportDeliveryAndCommissionMovements.sumOf { it.amountUSD }

    val reportNetRealCashUSD: Double
        get() = reportTotalUSD + reportRoundingSurplusUSD + reportTipsUSD -
                reportManualExpensesUSD - reportDeliveryAndCommissionsUSD

    val reportManualExpensesUsdCash: Double
        get() = reportManualExpenseMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val reportDeliveryCommissionsUsdCash: Double
        get() = reportDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val reportChangeUsdCash: Double
        get() = reportChangeMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val reportNetUsdCash: Double
        get() = reportUsdCash - reportChangeUsdCash - reportManualExpensesUsdCash - reportDeliveryCommissionsUsdCash

    val reportManualExpensesVesCash: Double
        get() = reportManualExpenseMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportDeliveryCommissionsVesCash: Double
        get() = reportDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportChangeVesCash: Double
        get() = reportChangeMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportNetVesCash: Double
        get() = reportVesCash - reportChangeVesCash - reportManualExpensesVesCash - reportDeliveryCommissionsVesCash
    val reportNetVesCashInUSD: Double
        get() = reportNetVesCash / safeExchangeRateVES

    val reportManualExpensesVesPagoMovil: Double
        get() = reportManualExpenseMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportDeliveryCommissionsVesPagoMovil: Double
        get() = reportDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportChangeVesPagoMovil: Double
        get() = reportChangeMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportNetVesPagoMovil: Double
        get() = reportVesPagoMovil - reportChangeVesPagoMovil - reportManualExpensesVesPagoMovil - reportDeliveryCommissionsVesPagoMovil
    val reportNetVesPagoMovilInUSD: Double
        get() = reportNetVesPagoMovil / safeExchangeRateVES

    val reportVesCardInUSD: Double
        get() = reportVesCard / safeExchangeRateVES
    val reportRoundingSurplusUsdCash: Double
        get() = reportRoundingSurplusMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.USD_CASH.code, ignoreCase = true) }
            .sumOf { it.amountUSD }

    val reportTipsUsdCash: Double
        get() = reportTipMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.USD_CASH.code, ignoreCase = true) }
            .sumOf { it.amountUSD }

    val reportRoundingSurplusVesCash: Double
        get() = reportRoundingSurplusMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_CASH.code, ignoreCase = true) }
            .sumOf { it.amountVES }

    val reportTipsVesCash: Double
        get() = reportTipMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_CASH.code, ignoreCase = true) }
            .sumOf { it.amountVES }

    val reportRoundingSurplusVesPagoMovil: Double
        get() = reportRoundingSurplusMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_PAGO_MOVIL.code, ignoreCase = true) }
            .sumOf { it.amountVES }

    val reportTipsVesPagoMovil: Double
        get() = reportTipMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_PAGO_MOVIL.code, ignoreCase = true) }
            .sumOf { it.amountVES }

    val reportRoundingSurplusVesCard: Double
        get() = reportRoundingSurplusMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_CARD.code, ignoreCase = true) }
            .sumOf { it.amountVES }

    val reportTipsVesCard: Double
        get() = reportTipMovements
            .filter { it.paymentMethod.equals(ReportPaymentMethod.VES_CARD.code, ignoreCase = true) }
            .sumOf { it.amountVES }
    val reportTipsCount: Int
        get() = reportTipMovements.size

    val reportTipsVesTotal: Double
        get() = reportTipsVesCash + reportTipsVesPagoMovil + reportTipsVesCard

    val reportTipsVesEquivUSD: Double
        get() = reportTipMovements
            .filterNot { it.paymentMethod.equals(ReportPaymentMethod.USD_CASH.code, ignoreCase = true) }
            .sumOf { it.amountUSD }

    val reportTipBreakdown: List<TipBreakdownRow>
        get() = groupTipsByRecipient(reportTipMovements.map { it.toDomain() })

    val availableTipRecipients: List<TipRecipientOption>
        get() {
            val result = mutableListOf<TipRecipientOption>()
            val seenNames = mutableSetOf<String>()

            // 1. Prioridad a usuarios activos de la tabla users
            for (user in activeUsersForTips) {
                val cleanName = user.name.trim()
                if (cleanName.isNotEmpty() && seenNames.add(cleanName.lowercase())) {
                    result.add(user.copy(name = cleanName))
                }
            }

            // 2. Especialistas de fixedServiceStaff que no estén en users (sin duplicar)
            for (rawStaff in fixedServiceStaff) {
                val cleanName = rawStaff.trim()
                if (cleanName.isNotEmpty() && seenNames.add(cleanName.lowercase())) {
                    result.add(
                        TipRecipientOption(
                            id = "staff:${cleanName.lowercase()}",
                            name = cleanName,
                            roleLabel = "Especialista",
                            isFromUsers = false
                        )
                    )
                }
            }

            return result
        }

    val reportDeliveryOrders: List<Order> get() = validReportOrders.filter { it.hasDelivery }
    val reportDeliveryCount: Int get() = reportDeliveryOrders.size
    val reportDeliveryFeesUSD: Double get() = reportDeliveryOrders.sumOf { it.deliveryFeeUSD }
    val reportImmediateDeliveryCount: Int
        get() = reportDeliveryOrders.count {
            it.deliveryType == DeliveryType.EXTERNAL_APP.code ||
                    it.deliverySettlementMode == DeliverySettlementMode.IMMEDIATE_PER_TRIP.code
        }

    val reportServiceItems: List<OrderItem>
        get() = validReportOrders.flatMap { order -> order.items.filter { it.isService } }
    val reportServicesRevenueUSD: Double
        get() = reportServiceItems.sumOf { it.priceUSD * it.quantity }
    val reportTotalCommissionsUSD: Double
        get() = reportServiceItems.sumOf { it.commissionUSD }
    val reportNetAfterCommissionsUSD: Double
        get() = (reportTotalUSD - reportTotalCommissionsUSD).coerceAtLeast(0.0)
    val reportStaffCommissionSummaries: List<StaffCommissionSummary>
        get() = reportServiceItems
            .groupBy { item -> item.staffName.trim().ifBlank { "Sin Asignar" } }
            .map { (staff, items) ->
                StaffCommissionSummary(
                    staffName = staff,
                    serviceCount = items.size,
                    totalServicesRevenueUSD = items.sumOf { it.priceUSD * it.quantity },
                    totalCommissionUSD = items.sumOf { it.commissionUSD }
                )
            }
            .sortedByDescending { it.totalCommissionUSD }
    // Métricas para Arqueo de Caja en Tiempo Real (Excluyendo ventas anuladas)
    val validTodayOrders: List<Order> get() = todayOrders.filter { !it.isCancelled }
    val todayTotalUSD: Double get() = validTodayOrders.sumOf { it.totalUSD }
    val todayUsdCash: Double get() = validTodayOrders.sumOf { it.paidUsdCash }
    val todayVesCash: Double get() = validTodayOrders.sumOf { it.paidVesCash }
    val todayVesCard: Double get() = validTodayOrders.sumOf { it.paidVesCard }
    val todayVesPagoMovil: Double get() = validTodayOrders.sumOf { it.paidVesPagoMovil }
    // Métricas de Movimientos de Caja (Hoy, excluyendo anulados)
    val validTodayCashMovements: List<CashMovementEntity>
        get() = todayCashMovements.filter { !it.isCancelled }

    val todayManualExpenseMovements: List<CashMovementEntity>
        get() = validTodayCashMovements.filter { it.type.equals("MANUAL_EXPENSE", ignoreCase = true) }

    val todayDeliveryAndCommissionMovements: List<CashMovementEntity>
        get() = validTodayCashMovements.filter {
            it.type.equals("DELIVERY_IMMEDIATE", ignoreCase = true) ||
                    it.type.equals("COMMISSION_PAYOUT", ignoreCase = true)
        }

    val todayChangeMovements: List<CashMovementEntity>
        get() = validTodayCashMovements.filter { it.type.equals("CHANGE", ignoreCase = true) }
    val todayRoundingSurplusMovements: List<CashMovementEntity>
        get() = validTodayCashMovements.filter {
            it.type.equals(ExtraCashMovementTypes.ROUNDING_SURPLUS, ignoreCase = true)
        }

    val todayTipMovements: List<CashMovementEntity>
        get() = validTodayCashMovements.filter {
            it.type.equals(ExtraCashMovementTypes.TIP, ignoreCase = true)
        }

    val todayRoundingSurplusUSD: Double
        get() = todayRoundingSurplusMovements.sumOf { it.amountUSD }

    val todayTipsUSD: Double
        get() = todayTipMovements.sumOf { it.amountUSD }

    // Resumen general en USD (no se resta CHANGE porque todayTotalUSD ya es la venta exacta)
    val todayManualExpensesUSD: Double
        get() = todayManualExpenseMovements.sumOf { it.amountUSD }

    val todayDeliveryAndCommissionsUSD: Double
        get() = todayDeliveryAndCommissionMovements.sumOf { it.amountUSD }

    // Sin coerceAtLeast(0.0) para que muestre saldo negativo si los egresos superan las ventas del día
    val todayNetRealCashUSD: Double
        get() = todayTotalUSD + todayRoundingSurplusUSD + todayTipsUSD -
                todayManualExpensesUSD - todayDeliveryAndCommissionsUSD

    // Desglose por gaveta / método de pago
    val todayManualExpensesUsdCash: Double
        get() = todayManualExpenseMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val todayDeliveryCommissionsUsdCash: Double
        get() = todayDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val todayChangeUsdCash: Double
        get() = todayChangeMovements
            .filter { it.paymentMethod.equals("USD_CASH", ignoreCase = true) }
            .sumOf { it.amountUSD }
    val todayNetUsdCash: Double
        get() = todayUsdCash - todayChangeUsdCash - todayManualExpensesUsdCash - todayDeliveryCommissionsUsdCash

    val todayManualExpensesVesCash: Double
        get() = todayManualExpenseMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayDeliveryCommissionsVesCash: Double
        get() = todayDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayChangeVesCash: Double
        get() = todayChangeMovements
            .filter { it.paymentMethod.equals("VES_CASH", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayNetVesCash: Double
        get() = todayVesCash - todayChangeVesCash - todayManualExpensesVesCash - todayDeliveryCommissionsVesCash

    val todayManualExpensesVesPagoMovil: Double
        get() = todayManualExpenseMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayDeliveryCommissionsVesPagoMovil: Double
        get() = todayDeliveryAndCommissionMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayChangeVesPagoMovil: Double
        get() = todayChangeMovements
            .filter { it.paymentMethod.equals("VES_PAGO_MOVIL", ignoreCase = true) }
            .sumOf { it.amountVES }
    val todayNetVesPagoMovil: Double
        get() = todayVesPagoMovil - todayChangeVesPagoMovil - todayManualExpensesVesPagoMovil - todayDeliveryCommissionsVesPagoMovil

    // Métricas de Delivery (Hoy y Liquidación Semanal solo de Repartidores Fijos Acumulados)
    val todayDeliveryOrders: List<Order> get() = validTodayOrders.filter { it.hasDelivery }
    val todayDeliveryCount: Int get() = todayDeliveryOrders.size
    val todayDeliveryFeesUSD: Double get() = todayDeliveryOrders.sumOf { it.deliveryFeeUSD }
    val todayImmediateDeliveryCount: Int
        get() = todayDeliveryOrders.count {
            it.deliveryType == DeliveryType.EXTERNAL_APP.code ||
                    it.deliverySettlementMode == DeliverySettlementMode.IMMEDIATE_PER_TRIP.code
        }

    val weeklyDeliverySummaries: List<DeliveryRiderWeeklySummary>
        get() {
            val sevenDaysAgo = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
            val weeklyAccumulatedOrders = allOrders.filter { order ->
                !order.isCancelled &&
                        order.deliveryType == DeliveryType.IN_HOUSE_RIDER.code &&
                        (order.deliverySettlementMode == DeliverySettlementMode.WEEKLY_ACCUMULATED.code ||
                                order.deliverySettlementMode == DeliverySettlementMode.NONE.code ||
                                order.deliverySettlementMode.isBlank()) &&
                        order.timestamp >= sevenDaysAgo
            }
            return weeklyAccumulatedOrders
                .groupBy { order ->
                    order.deliveryProviderName.trim().ifBlank { "Repartidor Sin Asignar" }
                }
                .map { (riderName, orders) ->
                    DeliveryRiderWeeklySummary(
                        providerName = riderName,
                        isFixedRider = true,
                        deliveryCount = orders.size,
                        totalFeesUSD = orders.sumOf { it.deliveryFeeUSD },
                        totalOrdersUSD = orders.sumOf { it.totalUSD }
                    )
                }
                .sortedByDescending { it.deliveryCount }
        }

    val weeklyTotalDeliveries: Int get() = weeklyDeliverySummaries.sumOf { it.deliveryCount }
    val weeklyTotalDeliveryFeesUSD: Double get() = weeklyDeliverySummaries.sumOf { it.totalFeesUSD }

    // Métricas de Servicios y Comisiones del Día (Excluyendo anuladas)
    val todayServiceItems: List<OrderItem>
        get() = validTodayOrders.flatMap { order -> order.items.filter { it.isService } }
    val todayServicesRevenueUSD: Double
        get() = todayServiceItems.sumOf { it.priceUSD * it.quantity }
    val todayTotalCommissionsUSD: Double
        get() = todayServiceItems.sumOf { it.commissionUSD }
    val todayNetAfterCommissionsUSD: Double
        get() = (todayTotalUSD - todayTotalCommissionsUSD).coerceAtLeast(0.0)
    val todayStaffCommissionSummaries: List<StaffCommissionSummary>
        get() = todayServiceItems
            .groupBy { item -> item.staffName.trim().ifBlank { "Sin Asignar" } }
            .map { (staff, items) ->
                StaffCommissionSummary(
                    staffName = staff,
                    serviceCount = items.size,
                    totalServicesRevenueUSD = items.sumOf { it.priceUSD * it.quantity },
                    totalCommissionUSD = items.sumOf { it.commissionUSD }
                )
            }
            .sortedByDescending { it.totalCommissionUSD }

    // Contadores de Cuentas en Espera
    val heldOrdersCount: Int get() = heldOrders.size
    val heldOrdersTotalUSD: Double get() = heldOrders.sumOf { it.totalUSD }

    // Contadores de Valoración del Inventario
    val totalInventoryCostUSD: Double get() = products.sumOf { it.totalInventoryCostUSD }
    val totalInventoryRetailUSD: Double get() = products.sumOf { it.totalInventoryRetailUSD }
    // Helpers de Edición Vertical, Módulos Contratados y Licencia
    val activeEdition: VerticalEdition get() = contractConfig.edition
    fun isModuleEnabled(module: PosModule): Boolean = contractConfig.isModuleEnabled(module)
    val isPosSoftLocked: Boolean get() = !licenseInfo.isMaster && licenseInfo.status == LicenseStatus.SOFT_LOCKED
    val canSwitchEditionsFreely: Boolean get() = licenseInfo.isMaster

    // Helpers de Fichas Técnicas (Vehículo / Mascota / Clínica Vet)
    val canUseVehicleProfile: Boolean
        get() = isModuleEnabled(PosModule.VEHICLE_PROFILE)
    val canUsePetProfile: Boolean
        get() = isModuleEnabled(PosModule.PET_PROFILE) || isModuleEnabled(PosModule.VET_CLINIC)
    val hasAnyProfileModuleEnabled: Boolean
        get() = canUseVehicleProfile || canUsePetProfile
    // Helpers de Propinas Individuales
    val todayTipsByRecipient: List<TipBreakdownRow>
        get() = groupTipsByRecipient(todayTipMovements.map { it.toDomain() })
}
data class TipBreakdownRow(
    val recipientLabel: String,
    val totalUSD: Double,
    val count: Int
)

fun groupTipsByRecipient(tipMovements: List<CashMovement>): List<TipBreakdownRow> {
    if (tipMovements.isEmpty()) return emptyList()
    return tipMovements
        .groupBy { mov ->
            mov.recipientName.trim().ifBlank {
                val ref = mov.referenceLabel.trim()
                if (ref.contains(" · ")) ref.substringAfter(" · ").trim().ifBlank { "Sin asignar" }
                else "Sin asignar"
            }
        }
        .map { (label, list) ->
            TipBreakdownRow(
                recipientLabel = label,
                totalUSD = list.sumOf { it.amountUSD },
                count = list.size
            )
        }
        .sortedWith(
            compareByDescending<TipBreakdownRow> { it.recipientLabel != "Sin asignar" }
                .thenByDescending { it.totalUSD }
        )
}