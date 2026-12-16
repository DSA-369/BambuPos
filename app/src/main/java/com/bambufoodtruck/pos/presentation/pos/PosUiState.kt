package com.bambufoodtruck.pos.presentation.pos

import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.Product
import com.bambufoodtruck.pos.domain.ProductVariant
import com.bambufoodtruck.pos.domain.DeliverySettlementMode
import com.bambufoodtruck.pos.domain.DeliveryType
import com.bambufoodtruck.pos.domain.EditionContractConfig
import com.bambufoodtruck.pos.domain.LicenseInfo
import com.bambufoodtruck.pos.domain.LicensePlan
import com.bambufoodtruck.pos.domain.LicenseStatus
import com.bambufoodtruck.pos.domain.PosModule
import com.bambufoodtruck.pos.domain.VerticalEdition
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
    val notes: String = ""
) {
    val unitPriceUSD: Double get() = variant?.priceUSD ?: product.priceUSD
    val subtotalUSD: Double get() = unitPriceUSD * quantity
    val displayName: String get() = if (variant != null) "${product.name} (${variant.name})" else product.name
    val isWeightItem: Boolean
        get() = variant == null && (product.isSoldByWeight || product.unitOfMeasure.equals("Kg", ignoreCase = true))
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

@Suppress("unused")
enum class PaymentMethod { CASH, PAGO_MOVIL, CARD, MIXED }

data class PosUiState(
    val products: List<Product> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val exchangeRateVES: Double = 36.5,
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val isCheckoutDialogVisible: Boolean = false,
    val isReportDialogVisible: Boolean = false,
    val selectedPaymentMethod: PaymentMethod = PaymentMethod.MIXED,

    // Desglose de pagos mixtos
    val paidUsdCash: Double = 0.0,
    val paidVesCash: Double = 0.0,
    val paidVesCard: Double = 0.0,
    val paidVesPagoMovil: Double = 0.0,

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
    val productFormVariants: List<VariantFormItem> = emptyList(),
    val productForVariantSelection: Product? = null,
    val productForWeightCalculation: Product? = null,
    val isScannerDialogVisible: Boolean = false,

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

    // Historial General de Ventas y Anulación
    val todayOrders: List<Order> = emptyList(),
    val allOrders: List<Order> = emptyList(),
    val selectedOrderForDetail: Order? = null,
    val isHistoryDialogVisible: Boolean = false,
    val orderToCancel: Order? = null,
    val orderSearchQuery: String = ""
) {
    val productsSubtotalUSD: Double get() = cart.sumOf { it.subtotalUSD }
    val activeDeliveryFeeUSD: Double
        get() = when {
            deliveryType == DeliveryType.NONE -> 0.0
            deliveryType == DeliveryType.EXTERNAL_APP &&
                    deliverySettlementMode == DeliverySettlementMode.CUSTOMER_PAYS_DIRECT -> 0.0
            else -> deliveryFeeUSD.coerceAtLeast(0.0)
        }
    val totalUSD: Double get() = productsSubtotalUSD + activeDeliveryFeeUSD
    val totalVES: Double get() = totalUSD * exchangeRateVES

    val totalPaidUSD: Double get() = paidUsdCash + ((paidVesCash + paidVesCard + paidVesPagoMovil) / exchangeRateVES)
    val remainingUSD: Double get() = (totalUSD - totalPaidUSD).coerceAtLeast(0.0)
    val remainingVES: Double get() = remainingUSD * exchangeRateVES

    val changeUSD: Double get() = (totalPaidUSD - totalUSD).coerceAtLeast(0.0)
    val changeVES: Double get() = changeUSD * exchangeRateVES

    val isPaymentComplete: Boolean get() = totalPaidUSD >= (totalUSD - 0.001)

    // Métricas para Arqueo de Caja en Tiempo Real (Excluyendo ventas anuladas)
    val validTodayOrders: List<Order> get() = todayOrders.filter { !it.isCancelled }
    val todayTotalUSD: Double get() = validTodayOrders.sumOf { it.totalUSD }
    val todayUsdCash: Double get() = validTodayOrders.sumOf { it.paidUsdCash }
    val todayVesCash: Double get() = validTodayOrders.sumOf { it.paidVesCash }
    val todayVesCard: Double get() = validTodayOrders.sumOf { it.paidVesCard }
    val todayVesPagoMovil: Double get() = validTodayOrders.sumOf { it.paidVesPagoMovil }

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

    // Contadores de Valoración del Inventario
    val totalInventoryCostUSD: Double get() = products.sumOf { it.totalInventoryCostUSD }
    val totalInventoryRetailUSD: Double get() = products.sumOf { it.totalInventoryRetailUSD }
    // Helpers de Edición Vertical, Módulos Contratados y Licencia
    val activeEdition: VerticalEdition get() = contractConfig.edition
    fun isModuleEnabled(module: PosModule): Boolean = contractConfig.isModuleEnabled(module)
    val isPosSoftLocked: Boolean get() = !licenseInfo.isMaster && licenseInfo.status == LicenseStatus.SOFT_LOCKED
    val canSwitchEditionsFreely: Boolean get() = licenseInfo.isMaster
}