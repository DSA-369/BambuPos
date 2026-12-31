package com.bambufoodtruck.pos.presentation.pos

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bambufoodtruck.pos.domain.HeldOrder
import com.bambufoodtruck.pos.domain.ChangeResolutionMode
import com.bambufoodtruck.pos.domain.ExtraCashMovementTypes
import com.bambufoodtruck.pos.domain.HeldOrderItem
import com.bambufoodtruck.pos.domain.HeldOrderStatus
import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.OrderItem
import com.bambufoodtruck.pos.domain.Product
import com.bambufoodtruck.pos.data.local.toDomain
import com.bambufoodtruck.pos.data.local.toEntity
import com.bambufoodtruck.pos.domain.MoneyMath
import com.bambufoodtruck.pos.domain.ProductVariant
import com.bambufoodtruck.pos.domain.TechnicalProfileRecord
import com.bambufoodtruck.pos.domain.TechnicalProfileSnapshot
import com.bambufoodtruck.pos.domain.TechnicalProfileType
import com.bambufoodtruck.pos.domain.TipRecipientOption
import com.bambufoodtruck.pos.domain.repository.OrderRepository
import com.bambufoodtruck.pos.domain.repository.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel encargado de la lógica del Módulo TPV Core.
 */
class PosViewModel(
    private val productRepository: ProductRepository,
    private val orderRepository: OrderRepository,
    private val businessConfigDao: com.bambufoodtruck.pos.data.local.BusinessConfigDao,
    private val technicalProfileDao: com.bambufoodtruck.pos.data.local.TechnicalProfileDao,
    private val cashMovementDao: com.bambufoodtruck.pos.data.local.CashMovementDao,
    private val userDao: com.bambufoodtruck.pos.data.local.UserDao,
    private val sharedPreferences: SharedPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    private var todayOrdersJob: kotlinx.coroutines.Job? = null
    private var loadedOrdersDayKey: String = ""
    private var todayCashMovementsJob: kotlinx.coroutines.Job? = null
    private var loadedCashMovementsDayKey: String = ""
    private var reportOrdersJob: kotlinx.coroutines.Job? = null
    private var reportCashMovementsJob: kotlinx.coroutines.Job? = null

    init {
        loadSavedExchangeRate()
        loadSavedAppearance()
        loadSavedHeldOrders()
        loadSavedTechnicalProfiles()
        loadProducts()
        loadTodayOrders()
        loadTodayCashMovements()
        loadAllOrders()
        loadBusinessConfig()
        loadActiveUsersForTips()
    }

    private fun loadSavedAppearance() {
        val savedTheme = sharedPreferences.getString(
            "theme_mode",
            com.bambufoodtruck.pos.ui.theme.ThemeMode.SYSTEM.name
        ).orEmpty()
        val savedPalette = sharedPreferences.getString(
            "brand_palette",
            com.bambufoodtruck.pos.ui.theme.BrandPalette.BAMBU_GREEN.name
        ).orEmpty()
        val savedPrinterAddr = sharedPreferences.getString(
            "printer_address",
            com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS
        ).orEmpty()
        val savedPrinterName = sharedPreferences.getString(
            "printer_name",
            com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_NAME
        ).orEmpty()
        val savedPaperWidth = sharedPreferences.getInt("printer_paper_width", 58)
        val savedAdminPassword = sharedPreferences.getString(
            "admin_password",
            com.bambufoodtruck.pos.core.SeedDataHelper.DEFAULT_ADMIN_PASSWORD
        )?.ifBlank {
            com.bambufoodtruck.pos.core.SeedDataHelper.DEFAULT_ADMIN_PASSWORD
        } ?: com.bambufoodtruck.pos.core.SeedDataHelper.DEFAULT_ADMIN_PASSWORD
        val savedEdition = sharedPreferences.getString(
            "contract_edition",
            com.bambufoodtruck.pos.domain.VerticalEdition.RETAIL.code
        )
        val savedModules = sharedPreferences.getString("contract_modules", null)
        val loadedContract = com.bambufoodtruck.pos.domain.EditionContractConfig.fromStorage(
            savedEdition,
            savedModules
        )
        val effectiveNow = getAntiTamperNowMillis()
        var trialStart = sharedPreferences.getLong("trial_start_millis", 0L)
        if (trialStart == 0L) {
            trialStart = effectiveNow
            sharedPreferences.edit { putLong("trial_start_millis", trialStart) }
        }
        val cachedDeviceId = sharedPreferences.getString("cached_device_id", "").orEmpty()
        val storedLicenseKey = sharedPreferences.getString("active_license_key", "").orEmpty()
        val initialLicense = com.bambufoodtruck.pos.domain.LicenseManager.evaluateStoredLicense(
            storedKey = storedLicenseKey,
            trialStartMillis = trialStart,
            currentTaxId = _uiState.value.businessTaxId,
            currentDeviceId = cachedDeviceId,
            effectiveNowMillis = effectiveNow,
            clockTampered = isClockTampered()
        )

        val effectiveContract = if (initialLicense.isMaster) {
            loadedContract
        } else {
            loadedContract.switchEdition(initialLicense.edition)
        }

        val savedRiders = sharedPreferences.getString("fixed_delivery_riders", "")
            .orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val savedStaff = sharedPreferences.getString("fixed_service_staff", "")
            .orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val hasPrinter =
            effectiveContract.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.THERMAL_PRINTER)
        val defaultWhatsApp =
            !hasPrinter || effectiveContract.edition == com.bambufoodtruck.pos.domain.VerticalEdition.PET_VET
        val savedRequireReportPwd = sharedPreferences.getBoolean("require_report_password", true)
        val savedTipMode = sharedPreferences.getString(
            "tip_distribution_mode",
            TipDistributionMode.SHARED_POOL.code
        )
        val loadedTipMode = TipDistributionMode.fromCode(savedTipMode)
        _uiState.update {
            it.copy(
                themeMode = com.bambufoodtruck.pos.ui.theme.ThemeMode.fromName(savedTheme),
                adminPassword = savedAdminPassword,
                fixedDeliveryRiders = savedRiders,
                fixedServiceStaff = savedStaff,
                defaultServiceStaffName = savedStaff.firstOrNull().orEmpty(),
                brandPalette = com.bambufoodtruck.pos.ui.theme.BrandPalette.fromName(savedPalette),
                contractConfig = effectiveContract,
                editContractConfig = effectiveContract,
                deviceFingerprint = cachedDeviceId,
                licenseInfo = initialLicense,
                licenseInputKey = storedLicenseKey,
                isMasterGeneratorUnlocked = initialLicense.isMaster,
                shouldPrintReceipt = hasPrinter,
                shouldSendWhatsApp = defaultWhatsApp,
                printerAddress = savedPrinterAddr.ifBlank { com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS },
                printerName = savedPrinterName.ifBlank { com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_NAME },
                printerPaperWidthMm = if (savedPaperWidth >= 80) 80 else 58,
                requireReportPassword = savedRequireReportPwd,
                editRequireReportPassword = savedRequireReportPwd,
                tipDistributionMode = loadedTipMode,
                editTipDistributionMode = loadedTipMode
            )
        }
    }

    private fun getAntiTamperNowMillis(): Long {
        val systemNow = System.currentTimeMillis()
        val maxSeen = sharedPreferences.getLong("max_seen_timestamp_millis", 0L)
        val effective = maxOf(systemNow, maxSeen)
        if (effective > maxSeen) {
            sharedPreferences.edit { putLong("max_seen_timestamp_millis", effective) }
        }
        return effective
    }

    private fun isClockTampered(): Boolean {
        val systemNow = System.currentTimeMillis()
        val maxSeen = sharedPreferences.getLong("max_seen_timestamp_millis", 0L)
        return maxSeen > 0L && (systemNow + 3_600_000L) < maxSeen
    }

    fun registerDeviceFingerprint(fingerprint: String) {
        if (fingerprint.isBlank()) return
        sharedPreferences.edit { putString("cached_device_id", fingerprint) }
        _uiState.update { it.copy(deviceFingerprint = fingerprint) }
        refreshLicenseEvaluation()
    }

    private fun loadBusinessConfig() {
        viewModelScope.launch {
            businessConfigDao.getConfig().collect { config ->
                if (config != null) {
                    _uiState.update {
                        it.copy(
                            businessName = config.businessName,
                            businessTaxId = config.taxId,
                            businessPhone = config.phone,
                            businessInstagram = config.instagram,
                            businessAddress = config.address,
                            logoUri = config.logoUri
                        )
                    }
                    refreshLicenseEvaluation()
                } else {
                    businessConfigDao.saveConfig(
                        com.bambufoodtruck.pos.data.local.BusinessConfigEntity()
                    )
                }
            }
        }
    }
    private fun loadActiveUsersForTips() {
        viewModelScope.launch {
            userDao.getActiveUsers().collect { users ->
                _uiState.update { state ->
                    state.copy(
                        activeUsersForTips = users.map { user ->
                            TipRecipientOption(
                                id = user.id,
                                name = user.name,
                                roleLabel = "Usuario POS"
                            )
                        }
                    )
                }
            }
        }
    }
    private fun loadSavedExchangeRate() {
        val savedRate = sharedPreferences.getFloat("last_exchange_rate", 36.5f).toDouble()
        _uiState.update { it.copy(exchangeRateVES = savedRate) }
    }

    private fun loadProducts() {
        viewModelScope.launch {
            productRepository.getAllProducts().collect { productList ->
                _uiState.update { it.copy(products = productList) }
            }
        }
    }

    private fun currentLocalDayKey(): String {
        val calendar = java.util.Calendar.getInstance()
        return "${calendar.get(java.util.Calendar.YEAR)}-${calendar.get(java.util.Calendar.DAY_OF_YEAR)}"
    }

    private fun loadTodayOrders(forceRefresh: Boolean = false) {
        val todayKey = currentLocalDayKey()
        if (!forceRefresh && todayKey == loadedOrdersDayKey && todayOrdersJob?.isActive == true) {
            return
        }
        loadedOrdersDayKey = todayKey
        todayOrdersJob?.cancel()
        todayOrdersJob = viewModelScope.launch {
            orderRepository.getTodayOrders().collect { orders ->
                _uiState.update { it.copy(todayOrders = orders) }
            }
        }
    }

    private fun loadTodayCashMovements(forceRefresh: Boolean = false) {
        val todayKey = currentLocalDayKey()
        if (!forceRefresh && todayKey == loadedCashMovementsDayKey && todayCashMovementsJob?.isActive == true) {
            return
        }
        loadedCashMovementsDayKey = todayKey
        val startCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 59)
            set(java.util.Calendar.SECOND, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }
        todayCashMovementsJob?.cancel()
        todayCashMovementsJob = viewModelScope.launch {
            cashMovementDao.getMovementsInRange(
                startOfDayMillis = startCal.timeInMillis,
                endOfDayMillis = endCal.timeInMillis
            ).collect { movements ->
                _uiState.update { it.copy(todayCashMovements = movements) }
            }
        }
    }

    private fun localDayStartMillis(referenceMillis: Long): Long {
        return java.util.Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun localDayEndInclusiveMillis(dayStartMillis: Long): Long {
        return java.util.Calendar.getInstance().apply {
            timeInMillis = dayStartMillis
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 59)
            set(java.util.Calendar.SECOND, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    private fun resolvePresetBounds(
        preset: ReportPeriodPreset,
        state: PosUiState
    ): Pair<Long, Long> {
        val todayStart = localDayStartMillis(System.currentTimeMillis())
        return when (preset) {
            ReportPeriodPreset.TODAY -> todayStart to todayStart
            ReportPeriodPreset.YESTERDAY -> {
                val y = java.util.Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    add(java.util.Calendar.DAY_OF_YEAR, -1)
                }.timeInMillis
                y to y
            }

            ReportPeriodPreset.LAST_7_DAYS -> {
                val start7 = java.util.Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    add(java.util.Calendar.DAY_OF_YEAR, -6)
                }.timeInMillis
                start7 to todayStart
            }

            ReportPeriodPreset.SINGLE_DAY -> {
                val day =
                    if (state.reportStartDateMillis > 0L) localDayStartMillis(state.reportStartDateMillis) else todayStart
                day to day
            }

            ReportPeriodPreset.CUSTOM_RANGE -> {
                val rawStart =
                    if (state.reportStartDateMillis > 0L) localDayStartMillis(state.reportStartDateMillis) else todayStart
                val rawEnd =
                    if (state.reportEndDateMillis > 0L) localDayStartMillis(state.reportEndDateMillis) else rawStart
                if (rawEnd < rawStart) rawEnd to rawStart else rawStart to rawEnd
            }
        }
    }

    private fun loadReportForBounds(startDayMillis: Long, endDayMillis: Long) {
        val startMillis = localDayStartMillis(startDayMillis)
        val endInclusiveMillis = localDayEndInclusiveMillis(localDayStartMillis(endDayMillis))
        val endExclusiveMillis = endInclusiveMillis + 1L

        reportOrdersJob?.cancel()
        reportOrdersJob = viewModelScope.launch {
            orderRepository.getOrdersInRange(startMillis, endExclusiveMillis).collect { orders ->
                _uiState.update { it.copy(reportOrders = orders) }
            }
        }

        reportCashMovementsJob?.cancel()
        reportCashMovementsJob = viewModelScope.launch {
            cashMovementDao.getMovementsInRange(startMillis, endInclusiveMillis)
                .collect { movements ->
                    _uiState.update { it.copy(reportCashMovements = movements) }
                }
        }
    }

    fun selectReportPeriodPreset(preset: ReportPeriodPreset) {
        val (startDay, endDay) = resolvePresetBounds(preset, _uiState.value)
        _uiState.update {
            it.copy(
                reportPeriodPreset = preset,
                reportStartDateMillis = startDay,
                reportEndDateMillis = endDay
            )
        }
        loadReportForBounds(startDay, endDay)
    }

    fun setReportSingleDate(dayMillis: Long) {
        val cleanDay = localDayStartMillis(dayMillis)
        _uiState.update {
            it.copy(
                reportPeriodPreset = ReportPeriodPreset.SINGLE_DAY,
                reportStartDateMillis = cleanDay,
                reportEndDateMillis = cleanDay
            )
        }
        loadReportForBounds(cleanDay, cleanDay)
    }

    fun setReportCustomRange(startMillis: Long, endMillis: Long) {
        val s = localDayStartMillis(startMillis)
        val e = localDayStartMillis(endMillis)
        val (finalStart, finalEnd) = if (e < s) e to s else s to e
        _uiState.update {
            it.copy(
                reportPeriodPreset = ReportPeriodPreset.CUSTOM_RANGE,
                reportStartDateMillis = finalStart,
                reportEndDateMillis = finalEnd
            )
        }
        loadReportForBounds(finalStart, finalEnd)
    }

    private fun loadAllOrders() {
        viewModelScope.launch {
            orderRepository.getAllOrders().collect { orders ->
                _uiState.update { it.copy(allOrders = orders) }
            }
        }
    }

    private fun roundToThreeDecimals(value: Double): Double {
        return kotlin.math.round(value * 1000.0) / 1000.0
    }

    fun addToCart(product: Product, variant: ProductVariant? = null) {
        // Si el producto tiene variantes y aún no se eligió una, abre el selector rápido
        if (product.variants.isNotEmpty() && variant == null) {
            _uiState.update { it.copy(productForVariantSelection = product) }
            return
        }

        // Si se vende por peso (Kg) y no es servicio, abre la calculadora de pesaje
        val isWeightProduct = variant == null && !product.isService &&
                (product.isSoldByWeight || product.unitOfMeasure.equals("Kg", ignoreCase = true))
        if (isWeightProduct) {
            _uiState.update { it.copy(productForWeightCalculation = product) }
            return
        }

        _uiState.update { currentState ->
            val existingIndex = currentState.cart.indexOfFirst {
                it.product.id == product.id && it.variant?.id == variant?.id
            }
            val currentQtyInCart =
                if (existingIndex >= 0) currentState.cart[existingIndex].quantity else 0.0

            // Barrera lógica de inventario (los servicios no descuentan inventario físico)
            val hasStockLimit = !product.isService && (variant?.trackStock ?: product.trackStock)
            val availableStock = variant?.stockQuantity ?: product.stockQuantity
            if (hasStockLimit && (currentQtyInCart + 1.0) > (availableStock + 0.0001)) {
                return@update currentState
            }

            val updatedCart = if (existingIndex >= 0) {
                currentState.cart.mapIndexed { index, item ->
                    if (index == existingIndex) item.copy(quantity = item.quantity + 1.0) else item
                }
            } else {
                val initialStaff =
                    if (product.isService) currentState.defaultServiceStaffName else ""
                currentState.cart + CartItem(
                    product = product,
                    variant = variant,
                    assignedStaffName = initialStaff
                )
            }
            currentState.copy(
                cart = updatedCart,
                productForVariantSelection = null
            )
        }
    }

    fun addWeightedProductToCart(product: Product, weightKg: Double) {
        val cleanWeight = roundToThreeDecimals(weightKg)
        if (cleanWeight < 0.001) return

        _uiState.update { currentState ->
            val existingIndex = currentState.cart.indexOfFirst {
                it.product.id == product.id && it.variant == null
            }
            val currentQtyInCart =
                if (existingIndex >= 0) currentState.cart[existingIndex].quantity else 0.0
            val newTotalWeight = roundToThreeDecimals(currentQtyInCart + cleanWeight)

            if (product.trackStock && newTotalWeight > (product.stockQuantity + 0.0001)) {
                return@update currentState
            }

            val updatedCart = if (existingIndex >= 0) {
                currentState.cart.mapIndexed { index, item ->
                    if (index == existingIndex) item.copy(quantity = newTotalWeight) else item
                }
            } else {
                currentState.cart + CartItem(product = product, quantity = cleanWeight)
            }

            currentState.copy(
                cart = updatedCart,
                productForWeightCalculation = null
            )
        }
    }

    fun adjustWeightInCart(productId: String, deltaKg: Double) {
        _uiState.update { currentState ->
            val updatedCart = currentState.cart.mapNotNull { item ->
                if (item.product.id == productId && item.variant == null) {
                    val nextQty = roundToThreeDecimals(item.quantity + deltaKg)
                    if (nextQty < 0.001) {
                        null
                    } else if (item.product.trackStock && nextQty > (item.product.stockQuantity + 0.0001)) {
                        item
                    } else {
                        item.copy(quantity = nextQty)
                    }
                } else {
                    item
                }
            }
            currentState.copy(cart = updatedCart)
        }
    }

    fun dismissWeightCalculation() {
        _uiState.update { it.copy(productForWeightCalculation = null) }
    }

    fun openScannerDialog() {
        _uiState.update { it.copy(isScannerDialogVisible = true) }
    }

    fun closeScannerDialog() {
        _uiState.update { it.copy(isScannerDialogVisible = false) }
    }

    fun processScannedBarcode(rawCode: String, onFeedback: (String) -> Unit) {
        val code = rawCode.trim()
        if (code.isBlank()) return

        val allProducts = _uiState.value.products

        // 1. Buscar coincidencia exacta en el SKU de alguna variante
        for (product in allProducts) {
            val matchedVariant = product.variants.firstOrNull {
                !it.sku.isNullOrBlank() && it.sku.equals(code, ignoreCase = true)
            }
            if (matchedVariant != null) {
                if (matchedVariant.trackStock && matchedVariant.stockQuantity <= 0.0) {
                    onFeedback("⚠️ Agotado: ${product.name} (${matchedVariant.name})")
                } else {
                    addToCart(product, matchedVariant)
                    _uiState.update { it.copy(searchQuery = "", isScannerDialogVisible = false) }
                    onFeedback("✅ Agregado: ${product.name} (${matchedVariant.name})")
                }
                return
            }
        }

        // 2. Buscar coincidencia exacta en el SKU / Código de barras del producto principal
        val matchedProduct = allProducts.firstOrNull {
            !it.barcode.isNullOrBlank() && it.barcode.equals(code, ignoreCase = true)
        }

        if (matchedProduct != null) {
            val isWeightProduct = matchedProduct.variants.isEmpty() &&
                    (matchedProduct.isSoldByWeight || matchedProduct.unitOfMeasure.equals(
                        "Kg",
                        ignoreCase = true
                    ))

            when {
                matchedProduct.variants.isNotEmpty() -> {
                    _uiState.update {
                        it.copy(
                            productForVariantSelection = matchedProduct,
                            searchQuery = "",
                            isScannerDialogVisible = false
                        )
                    }
                    onFeedback("🔎 Selecciona opción para ${matchedProduct.name}")
                }

                isWeightProduct -> {
                    _uiState.update {
                        it.copy(
                            productForWeightCalculation = matchedProduct,
                            searchQuery = "",
                            isScannerDialogVisible = false
                        )
                    }
                    onFeedback("⚖️ Ingresa el peso de ${matchedProduct.name}")
                }

                matchedProduct.trackStock && matchedProduct.stockQuantity <= 0.0 -> {
                    onFeedback("⚠️ Producto agotado: ${matchedProduct.name}")
                }

                else -> {
                    addToCart(matchedProduct)
                    _uiState.update { it.copy(searchQuery = "", isScannerDialogVisible = false) }
                    onFeedback("✅ Agregado: ${matchedProduct.name}")
                }
            }
        } else {
            onFeedback("⚠️ Código no encontrado: $code")
        }
    }

    fun dismissVariantSelection() {
        _uiState.update { it.copy(productForVariantSelection = null) }
    }

    fun decreaseQuantity(productId: String, variantId: String? = null) {
        _uiState.update { currentState ->
            val updatedCart = currentState.cart.mapNotNull { item ->
                if (item.product.id == productId && item.variant?.id == variantId) {
                    val step = if (item.isWeightItem) 0.1 else 1.0
                    val nextQty = roundToThreeDecimals(item.quantity - step)
                    if (nextQty >= 0.001) item.copy(quantity = nextQty) else null
                } else item
            }
            currentState.copy(cart = updatedCart)
        }
    }

    fun removeFromCart(productId: String, variantId: String? = null) {
        _uiState.update { currentState ->
            currentState.copy(
                cart = currentState.cart.filterNot {
                    it.product.id == productId && it.variant?.id == variantId
                }
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateExchangeRate(newRate: Double) {
        _uiState.update { it.copy(exchangeRateVES = newRate) }
        sharedPreferences.edit {
            putFloat("last_exchange_rate", newRate.toFloat())
        }
    }

    fun clearCart() {
        _uiState.update {
            it.copy(
                cart = emptyList(),
                activeHeldOrderId = null,
                holdFormLabel = "",
                holdFormCustomerName = "",
                holdFormCustomerPhone = "",
                holdFormNotes = "",
                customerName = "",
                customerPhone = "",
                activeTechnicalProfile = TechnicalProfileSnapshot(),
                activeTechnicalProfileId = null,
                deliveryType = com.bambufoodtruck.pos.domain.DeliveryType.NONE,
                deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE,
                deliveryFeeUSD = 0.0,
                deliveryProviderName = "",
                deliveryAddress = "",
                newFixedRiderInput = "",
                selectedTipRecipientId = "",
                selectedTipRecipientName = "",
                selectedTipRecipientLabel = ""
            )
        }
    }
    // --- GESTIÓN Y PERSISTENCIA DE CUENTAS EN ESPERA (BLOQUE B) ---

    private fun persistHeldOrders(orders: List<HeldOrder>) {
        val array = org.json.JSONArray()
        orders.forEach { order ->
            val itemsArray = org.json.JSONArray()
            order.items.forEach { item ->
                val itemObj = org.json.JSONObject().apply {
                    put("productId", item.productId)
                    put("productName", item.productName)
                    put("variantId", item.variantId ?: "")
                    put("variantName", item.variantName ?: "")
                    put("unitPriceUSD", item.unitPriceUSD)
                    put("quantity", item.quantity)
                    put("notes", item.notes)
                    put("assignedStaffName", item.assignedStaffName)
                }
                itemsArray.put(itemObj)
            }
            val orderObj = org.json.JSONObject().apply {
                put("id", order.id)
                put("label", order.label)
                put("customerName", order.customerName)
                put("customerPhone", order.customerPhone)
                put("status", order.status)
                put("notes", order.notes)
                put("createdAt", order.createdAt)
                put("updatedAt", order.updatedAt)
                put("profileType", order.profileType)
                put("profileKey", order.profileKey)
                put("profileSnapshotJson", order.profileSnapshotJson)
                put("items", itemsArray)
            }
            array.put(orderObj)
        }
        sharedPreferences.edit {
            putString("saved_held_orders_json", array.toString())
        }
    }

    private fun loadSavedHeldOrders() {
        val rawJson = sharedPreferences.getString("saved_held_orders_json", null) ?: return
        val parsed = try {
            val array = org.json.JSONArray(rawJson)
            val list = mutableListOf<HeldOrder>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemsJson = obj.optJSONArray("items") ?: org.json.JSONArray()
                val itemsList = mutableListOf<HeldOrderItem>()
                for (j in 0 until itemsJson.length()) {
                    val itemObj = itemsJson.getJSONObject(j)
                    val vId = itemObj.optString("variantId", "").ifBlank { null }
                    val vName = itemObj.optString("variantName", "").ifBlank { null }
                    itemsList.add(
                        HeldOrderItem(
                            productId = itemObj.optString("productId", ""),
                            productName = itemObj.optString("productName", ""),
                            variantId = vId,
                            variantName = vName,
                            unitPriceUSD = itemObj.optDouble("unitPriceUSD", 0.0),
                            quantity = itemObj.optDouble("quantity", 1.0),
                            notes = itemObj.optString("notes", ""),
                            assignedStaffName = itemObj.optString("assignedStaffName", "")
                        )
                    )
                }
                list.add(
                    HeldOrder(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        label = obj.optString("label", ""),
                        customerName = obj.optString("customerName", ""),
                        customerPhone = obj.optString("customerPhone", ""),
                        status = obj.optString("status", HeldOrderStatus.WAITING.code),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        profileType = obj.optString("profileType", TechnicalProfileType.NONE.code),
                        profileKey = obj.optString("profileKey", ""),
                        profileSnapshotJson = obj.optString("profileSnapshotJson", ""),
                        items = itemsList
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
        _uiState.update { it.copy(heldOrders = parsed) }
    }

    fun openHoldOrderForm() {
        val state = _uiState.value
        if (state.cart.isEmpty()) return
        val suggestedLabel = state.holdFormLabel.ifBlank {
            state.customerName.trim().ifBlank { "Cuenta #${state.heldOrders.size + 1}" }
        }
        _uiState.update {
            it.copy(
                isHoldOrderFormVisible = true,
                holdFormLabel = suggestedLabel,
                holdFormCustomerName = it.customerName,
                holdFormCustomerPhone = it.customerPhone,
                holdFormStatus = HeldOrderStatus.WAITING
            )
        }
    }

    fun closeHoldOrderForm() {
        _uiState.update { it.copy(isHoldOrderFormVisible = false) }
    }

    fun onHoldFormLabelChanged(value: String) {
        _uiState.update { it.copy(holdFormLabel = value) }
    }

    fun onHoldFormCustomerNameChanged(value: String) {
        _uiState.update { it.copy(holdFormCustomerName = value) }
    }

    fun onHoldFormCustomerPhoneChanged(value: String) {
        _uiState.update { it.copy(holdFormCustomerPhone = value) }
    }

    fun onHoldFormStatusChanged(status: HeldOrderStatus) {
        _uiState.update { it.copy(holdFormStatus = status) }
    }

    fun onHoldFormNotesChanged(value: String) {
        _uiState.update { it.copy(holdFormNotes = value) }
    }

    fun confirmHoldCurrentOrder() {
        val state = _uiState.value
        if (state.cart.isEmpty()) return

        val finalLabel = state.holdFormLabel.trim().ifBlank {
            state.holdFormCustomerName.trim().ifBlank { "Cuenta #${state.heldOrders.size + 1}" }
        }
        val heldItems = state.cart.map { item ->
            HeldOrderItem(
                productId = item.product.id,
                productName = item.product.name,
                variantId = item.variant?.id,
                variantName = item.variant?.name,
                unitPriceUSD = item.unitPriceUSD,
                quantity = item.quantity,
                notes = item.notes,
                assignedStaffName = item.assignedStaffName
            )
        }

        val now = System.currentTimeMillis()
        val activeSnapshot = state.activeTechnicalProfile
        val finalOwnerName = state.holdFormCustomerName.trim()
        val finalOwnerPhone = state.holdFormCustomerPhone.trim()

        val newHeldOrder = HeldOrder(
            id = state.activeHeldOrderId ?: java.util.UUID.randomUUID().toString(),
            label = finalLabel,
            customerName = finalOwnerName,
            customerPhone = finalOwnerPhone,
            status = state.holdFormStatus.code,
            notes = state.holdFormNotes.trim(),
            createdAt = now,
            updatedAt = now,
            profileType = if (activeSnapshot.isPresent) activeSnapshot.type.code else TechnicalProfileType.NONE.code,
            profileKey = activeSnapshot.buildProfileKey(finalOwnerPhone),
            profileSnapshotJson = activeSnapshot.toJson(),
            items = heldItems
        )

        if (activeSnapshot.isPresent) {
            val activeProfileId = state.activeTechnicalProfileId
            viewModelScope.launch {
                upsertTechnicalProfileFromSnapshot(
                    snapshot = activeSnapshot,
                    ownerName = finalOwnerName,
                    ownerPhone = finalOwnerPhone,
                    existingProfileId = activeProfileId
                )
            }
        }

        val updatedList =
            listOf(newHeldOrder) + state.heldOrders.filterNot { it.id == newHeldOrder.id }
        persistHeldOrders(updatedList)

        _uiState.update {
            it.copy(
                heldOrders = updatedList,
                cart = emptyList(),
                activeHeldOrderId = null,
                activeTechnicalProfile = TechnicalProfileSnapshot(),
                activeTechnicalProfileId = null,
                isHoldOrderFormVisible = false,
                holdFormLabel = "",
                holdFormCustomerName = "",
                holdFormCustomerPhone = "",
                holdFormNotes = "",
                customerName = "",
                customerPhone = ""
            )
        }
    }

    fun openHeldOrdersDialog() {
        _uiState.update { it.copy(isHeldOrdersDialogVisible = true) }
    }

    fun closeHeldOrdersDialog() {
        _uiState.update { it.copy(isHeldOrdersDialogVisible = false) }
    }

    fun updateHeldOrderStatus(orderId: String, newStatus: HeldOrderStatus) {
        val state = _uiState.value
        val updatedList = state.heldOrders.map { order ->
            if (order.id == orderId) {
                order.copy(status = newStatus.code, updatedAt = System.currentTimeMillis())
            } else {
                order
            }
        }
        persistHeldOrders(updatedList)
        _uiState.update { it.copy(heldOrders = updatedList) }
    }

    fun resumeHeldOrder(orderId: String) {
        val state = _uiState.value
        val target = state.heldOrders.firstOrNull { it.id == orderId } ?: return

        val restoredCart = target.items.map { hItem ->
            val catalogProduct = state.products.firstOrNull { it.id == hItem.productId }
                ?: Product(
                    id = hItem.productId,
                    name = hItem.productName,
                    priceUSD = hItem.unitPriceUSD,
                    category = "General"
                )
            val catalogVariant = if (hItem.variantId != null) {
                catalogProduct.variants.firstOrNull { it.id == hItem.variantId }
                    ?: ProductVariant(
                        id = hItem.variantId,
                        productId = catalogProduct.id,
                        name = hItem.variantName ?: "Opción",
                        priceUSD = hItem.unitPriceUSD
                    )
            } else null

            CartItem(
                product = catalogProduct,
                variant = catalogVariant,
                quantity = hItem.quantity,
                notes = hItem.notes,
                assignedStaffName = hItem.assignedStaffName
            )
        }

        val restoredProfile = TechnicalProfileSnapshot.fromJson(
            target.profileType,
            target.profileSnapshotJson
        )
        val matchedProfileId = if (restoredProfile.isPresent) {
            state.savedTechnicalProfiles.firstOrNull {
                it.profileType.equals(target.profileType, ignoreCase = true) &&
                        it.profileKey.equals(target.profileKey, ignoreCase = true)
            }?.id
        } else {
            null
        }

        // Se mantiene en heldOrders hasta que se cobre o se elimine manualmente (Ajuste c)
        _uiState.update {
            it.copy(
                cart = restoredCart,
                activeHeldOrderId = target.id,
                activeTechnicalProfile = restoredProfile,
                activeTechnicalProfileId = matchedProfileId,
                holdFormLabel = target.label,
                holdFormNotes = target.notes,
                customerName = target.customerName,
                customerPhone = target.customerPhone,
                isHeldOrdersDialogVisible = false
            )
        }
    }

    fun deleteHeldOrder(orderId: String) {
        val state = _uiState.value
        val updatedList = state.heldOrders.filterNot { it.id == orderId }
        persistHeldOrders(updatedList)
        _uiState.update {
            it.copy(
                heldOrders = updatedList,
                activeHeldOrderId = if (it.activeHeldOrderId == orderId) null else it.activeHeldOrderId
            )
        }
    }

    // --- GESTIÓN DE FICHAS TÉCNICAS Y TABLA MAESTRA (BLOQUE C1) ---

    private fun loadSavedTechnicalProfiles() {
        viewModelScope.launch {
            technicalProfileDao.getAllProfiles().collect { entities ->
                _uiState.update {
                    it.copy(savedTechnicalProfiles = entities.map { entity -> entity.toDomain() })
                }
            }
        }
    }

    private suspend fun upsertTechnicalProfileFromSnapshot(
        snapshot: TechnicalProfileSnapshot,
        ownerName: String,
        ownerPhone: String,
        existingProfileId: String? = null
    ): String? {
        if (!snapshot.isPresent) return null
        val key = snapshot.buildProfileKey(ownerPhone).trim()
        if (key.isBlank()) return null

        val typeCode = snapshot.type.code
        val byId = existingProfileId?.let { technicalProfileDao.getById(it) }
            ?.takeIf { it.profileType.equals(typeCode, ignoreCase = true) }
        val byKey = technicalProfileDao.getByKey(typeCode, key)

        // Protección: si se edita una ficha y la nueva clave ya pertenece a OTRA distinta,
        // evitamos sobrescribir o eliminar el otro registro silenciosamente.
        if (byId != null && byKey != null && byKey.id != byId.id) {
            return null
        }

        val existing = byId ?: byKey
        val now = System.currentTimeMillis()
        val displayName = when (snapshot.type) {
            TechnicalProfileType.VEHICLE -> snapshot.vehicle?.displayTitle.orEmpty()
            TechnicalProfileType.PET -> snapshot.pet?.displayTitle.orEmpty()
            TechnicalProfileType.NONE -> ""
        }
        val (alertDate, alertKm) = snapshot.toAlertFields()

        // Preserva id y createdAt: si cambió placa o teléfono, actualiza el mismo registro
        val record = TechnicalProfileRecord(
            id = existing?.id ?: java.util.UUID.randomUUID().toString(),
            profileType = typeCode,
            profileKey = key,
            displayName = displayName.ifBlank { existing?.displayName.orEmpty() },
            ownerName = ownerName.trim().ifBlank { existing?.ownerName.orEmpty() },
            ownerPhone = ownerPhone.trim().ifBlank { existing?.ownerPhone.orEmpty() },
            profileJson = snapshot.toJson(),
            alertDate = alertDate,
            alertKm = alertKm,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            isSynced = false
        )
        technicalProfileDao.upsert(record.toEntity())

        if (existing != null && existing.profileKey.isNotBlank() && existing.profileKey != key) {
            orderRepository.updateProfileKey(typeCode, existing.profileKey, key)
        }
        return record.id
    }

    fun openTechnicalProfileDialog() {
        if (!_uiState.value.hasAnyProfileModuleEnabled) return
        _uiState.update { it.copy(isTechnicalProfileDialogVisible = true) }
    }

    fun closeTechnicalProfileDialog() {
        _uiState.update { it.copy(isTechnicalProfileDialogVisible = false) }
    }

    fun saveTechnicalProfile(
        snapshot: TechnicalProfileSnapshot,
        ownerName: String,
        ownerPhone: String,
        existingProfileId: String? = _uiState.value.activeTechnicalProfileId
    ) {
        val cleanName = ownerName.trim()
        val cleanPhone = ownerPhone.trim()
        val targetKey = snapshot.buildProfileKey(cleanPhone).trim()
        val hasKeyCollision = existingProfileId != null && targetKey.isNotBlank() &&
                _uiState.value.savedTechnicalProfiles.any { rec ->
                    rec.profileType.equals(snapshot.type.code, ignoreCase = true) &&
                            rec.profileKey.equals(targetKey, ignoreCase = true) &&
                            rec.id != existingProfileId
                }
        if (hasKeyCollision) return

        _uiState.update { state ->
            state.copy(
                activeTechnicalProfile = snapshot,
                activeTechnicalProfileId = existingProfileId,
                isTechnicalProfileDialogVisible = false,
                customerName = cleanName.ifBlank { state.customerName },
                customerPhone = cleanPhone.ifBlank { state.customerPhone },
                holdFormCustomerName = if (state.isHoldOrderFormVisible) {
                    cleanName.ifBlank { state.holdFormCustomerName }
                } else state.holdFormCustomerName,
                holdFormCustomerPhone = if (state.isHoldOrderFormVisible) {
                    cleanPhone.ifBlank { state.holdFormCustomerPhone }
                } else state.holdFormCustomerPhone
            )
        }
        if (snapshot.isPresent) {
            viewModelScope.launch {
                val savedId = upsertTechnicalProfileFromSnapshot(
                    snapshot = snapshot,
                    ownerName = cleanName,
                    ownerPhone = cleanPhone,
                    existingProfileId = existingProfileId
                )
                if (savedId != null) {
                    _uiState.update { it.copy(activeTechnicalProfileId = savedId) }
                }
            }
        }
    }

    fun clearTechnicalProfile() {
        _uiState.update {
            it.copy(
                activeTechnicalProfile = TechnicalProfileSnapshot(),
                activeTechnicalProfileId = null,
                isTechnicalProfileDialogVisible = false
            )
        }
    }

    fun openCheckoutDialog() {
        _uiState.update {
            it.copy(
                isCheckoutDialogVisible = true,
                paidUsdCash = 0.0,
                paidVesCash = 0.0,
                paidVesCard = 0.0,
                paidVesPagoMovil = 0.0,
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeUsdCash = 0.0,
                changeVesCash = 0.0,
                changeVesPagoMovil = 0.0,
                selectedTipRecipientId = "",
                selectedTipRecipientName = "",
                selectedTipRecipientLabel = "",
                deliveryType = com.bambufoodtruck.pos.domain.DeliveryType.NONE,
                deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE,
                deliveryFeeUSD = 0.0,
                deliveryProviderName = "",
                deliveryAddress = "",
                newFixedRiderInput = ""
            )
        }
    }

    fun closeCheckoutDialog() {
        _uiState.update { it.copy(isCheckoutDialogVisible = false) }
    }

    private fun openReportDialogDirectly() {
        loadTodayOrders()
        loadTodayCashMovements()
        val current = _uiState.value
        val preset = current.reportPeriodPreset
        val (startDay, endDay) = resolvePresetBounds(preset, current)
        _uiState.update {
            it.copy(
                isReportDialogVisible = true,
                selectedOrderForDetail = null,
                orderSearchQuery = "",
                reportStartDateMillis = startDay,
                reportEndDateMillis = endDay
            )
        }
        loadReportForBounds(startDay, endDay)
    }

    fun openReportDialog() {
        if (_uiState.value.requireReportPassword) {
            openPasswordDialog(PasswordTarget.CASH_REPORT)
        } else {
            openReportDialogDirectly()
        }
    }

    fun closeReportDialog() {
        _uiState.update {
            it.copy(
                isReportDialogVisible = false,
                selectedOrderForDetail = null,
                orderSearchQuery = ""
            )
        }
    }

    fun onOrderSearchQueryChanged(query: String) {
        _uiState.update { it.copy(orderSearchQuery = query) }
    }

    fun selectOrderForDetail(order: Order?) {
        _uiState.update { it.copy(selectedOrderForDetail = order) }
    }

    fun openHistoryDialog() {
        _uiState.update {
            it.copy(
                isHistoryDialogVisible = true,
                orderSearchQuery = ""
            )
        }
    }

    fun closeHistoryDialog() {
        _uiState.update {
            it.copy(
                isHistoryDialogVisible = false,
                orderSearchQuery = ""
            )
        }
    }

    fun requestCancelOrder(order: Order) {
        _uiState.update { it.copy(orderToCancel = order) }
    }

    fun dismissCancelConfirmation() {
        _uiState.update { it.copy(orderToCancel = null) }
    }

    fun confirmCancelOrder() {
        val order = _uiState.value.orderToCancel ?: return
        viewModelScope.launch {
            orderRepository.cancelOrder(order.id)
            cashMovementDao.cancelMovementsByOrderId(order.id)
            _uiState.update { it.copy(orderToCancel = null) }
        }
    }

    // Funciones para Gestión de Inventario y CRUD de Productos
    fun openInventoryDialog() {
        _uiState.update { it.copy(isInventoryDialogVisible = true) }
    }

    fun closeInventoryDialog() {
        _uiState.update { it.copy(isInventoryDialogVisible = false) }
    }

    private fun formatCleanDecimal(value: Double): String {
        if (value <= 0.0) return ""
        return String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }

    fun openProductForm(product: Product? = null) {
        val initCost = product?.unitCostUSD ?: 0.0
        val initPrice = product?.priceUSD ?: 0.0
        val initStock = product?.stockQuantity ?: 0.0
        val initTotalCost = initCost * initStock
        val initMargin = if (initCost > 0.0 && initPrice > 0.0) {
            ((initPrice - initCost) / initCost) * 100.0
        } else 0.0

        _uiState.update {
            it.copy(
                isProductFormDialogVisible = true,
                editingProduct = product,
                productFormName = product?.name ?: "",
                productFormUnitOfMeasure = product?.unitOfMeasure ?: "Und",
                productFormUnitCostUSD = formatCleanDecimal(initCost),
                productFormTotalCostUSD = formatCleanDecimal(initTotalCost),
                productFormPriceUSD = formatCleanDecimal(initPrice),
                productFormMarginPercent = formatCleanDecimal(initMargin),
                productFormCategory = product?.category ?: "General",
                productFormSku = product?.barcode ?: "",
                productFormStock = formatCleanDecimal(initStock),
                productFormTrackStock = product?.trackStock ?: false,
                productFormImageUri = product?.imageUrl,
                productFormLocation = product?.location ?: "",
                productFormMinStockAlert = formatCleanDecimal(product?.minStockAlert ?: 0.0),
                productFormHasExpiration = !product?.expirationDate.isNullOrBlank(),
                productFormExpirationDate = product?.expirationDate ?: "",
                productFormDescription = product?.description ?: "",
                productFormPaymentStatus = product?.paymentStatus ?: "CONTADO",
                productFormSupplierName = product?.supplierName ?: "",
                productFormCreditDays = if ((product?.creditDays
                        ?: 0) > 0
                ) product?.creditDays.toString() else "",
                productFormIsService = product?.isService ?: false,
                productFormCommissionPercent = formatCleanDecimal(
                    product?.commissionPercent ?: 0.0
                ),
                productFormCommissionFixedUSD = formatCleanDecimal(
                    product?.commissionFixedUSD ?: 0.0
                ),
                productFormVariants = product?.variants?.map { v ->
                    VariantFormItem(
                        id = v.id,
                        name = v.name,
                        sku = v.sku ?: "",
                        unitCostUSD = formatCleanDecimal(v.unitCostUSD),
                        priceUSD = formatCleanDecimal(v.priceUSD),
                        trackStock = v.trackStock,
                        stockQuantity = formatCleanDecimal(v.stockQuantity)
                    )
                } ?: emptyList()
            )
        }
    }

    fun closeProductForm() {
        _uiState.update {
            it.copy(
                isProductFormDialogVisible = false,
                editingProduct = null,
                productFormName = "",
                productFormUnitOfMeasure = "Und",
                productFormUnitCostUSD = "",
                productFormTotalCostUSD = "",
                productFormPriceUSD = "",
                productFormMarginPercent = "",
                productFormCategory = "",
                productFormSku = "",
                productFormStock = "",
                productFormTrackStock = false,
                productFormImageUri = null,
                productFormLocation = "",
                productFormMinStockAlert = "",
                productFormHasExpiration = false,
                productFormExpirationDate = "",
                productFormDescription = "",
                productFormPaymentStatus = "CONTADO",
                productFormSupplierName = "",
                productFormCreditDays = "",
                productFormIsService = false,
                productFormCommissionPercent = "",
                productFormCommissionFixedUSD = "",
                productFormVariants = emptyList()
            )
        }
    }

    fun onProductFormIsServiceChanged(isService: Boolean) {
        _uiState.update {
            it.copy(
                productFormIsService = isService,
                productFormTrackStock = if (isService) false else it.productFormTrackStock,
                productFormStock = if (isService) "" else it.productFormStock
            )
        }
    }

    fun onProductFormCommissionPercentChanged(percent: String) {
        _uiState.update { it.copy(productFormCommissionPercent = percent) }
    }

    fun onProductFormCommissionFixedChanged(fixed: String) {
        _uiState.update { it.copy(productFormCommissionFixedUSD = fixed) }
    }

    fun onProductFormNameChanged(name: String) {
        _uiState.update { it.copy(productFormName = name) }
    }

    fun onProductFormUnitChanged(unit: String) {
        _uiState.update { it.copy(productFormUnitOfMeasure = unit) }
    }

    fun onProductFormCategoryChanged(category: String) {
        _uiState.update { it.copy(productFormCategory = category) }
    }

    fun onProductFormSkuChanged(sku: String) {
        _uiState.update { it.copy(productFormSku = sku) }
    }

    fun onProductFormTrackStockChanged(trackStock: Boolean) {
        _uiState.update { it.copy(productFormTrackStock = trackStock) }
    }

    fun onProductFormImageChanged(uri: String?) {
        _uiState.update { it.copy(productFormImageUri = uri) }
    }

    fun onProductFormLocationChanged(loc: String) {
        _uiState.update { it.copy(productFormLocation = loc) }
    }

    fun onProductFormMinStockChanged(min: String) {
        _uiState.update { it.copy(productFormMinStockAlert = min) }
    }

    fun onProductFormHasExpirationChanged(hasExp: Boolean) {
        _uiState.update { it.copy(productFormHasExpiration = hasExp) }
    }

    fun onProductFormExpirationChanged(date: String) {
        _uiState.update { it.copy(productFormExpirationDate = date) }
    }

    fun onProductFormDescriptionChanged(desc: String) {
        _uiState.update { it.copy(productFormDescription = desc) }
    }

    fun onProductFormPaymentStatusChanged(status: String) {
        _uiState.update { it.copy(productFormPaymentStatus = status) }
    }

    fun onProductFormSupplierChanged(supplier: String) {
        _uiState.update { it.copy(productFormSupplierName = supplier) }
    }

    fun onProductFormCreditDaysChanged(days: String) {
        _uiState.update { it.copy(productFormCreditDays = days) }
    }

    fun onProductFormStockChanged(stock: String) {
        _uiState.update { state ->
            val qty = stock.replace(',', '.').toDoubleOrNull() ?: 0.0
            val cost = state.productFormUnitCostUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
            val newTotal =
                if (qty > 0.0 && cost > 0.0) formatCleanDecimal(qty * cost) else state.productFormTotalCostUSD
            state.copy(
                productFormStock = stock,
                productFormTrackStock = if (qty > 0.0) true else state.productFormTrackStock,
                productFormTotalCostUSD = newTotal
            )
        }
    }

    fun onProductFormUnitCostChanged(costInput: String) {
        _uiState.update { state ->
            val cost = costInput.replace(',', '.').toDoubleOrNull() ?: 0.0
            val qty = state.productFormStock.replace(',', '.').toDoubleOrNull() ?: 0.0
            val price = state.productFormPriceUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
            val margin = state.productFormMarginPercent.replace(',', '.').toDoubleOrNull() ?: 0.0

            val newTotal =
                if (cost > 0.0 && qty > 0.0) formatCleanDecimal(cost * qty) else state.productFormTotalCostUSD
            val newPrice = if (cost > 0.0 && margin > 0.0) {
                formatCleanDecimal(cost * (1.0 + margin / 100.0))
            } else state.productFormPriceUSD
            val newMargin = if (cost > 0.0 && margin <= 0.0 && price > 0.0) {
                formatCleanDecimal(((price - cost) / cost) * 100.0)
            } else state.productFormMarginPercent

            state.copy(
                productFormUnitCostUSD = costInput,
                productFormTotalCostUSD = newTotal,
                productFormPriceUSD = newPrice,
                productFormMarginPercent = newMargin
            )
        }
    }

    fun onProductFormTotalCostChanged(totalInput: String) {
        _uiState.update { state ->
            val total = totalInput.replace(',', '.').toDoubleOrNull() ?: 0.0
            val qty = state.productFormStock.replace(',', '.').toDoubleOrNull() ?: 0.0
            val margin = state.productFormMarginPercent.replace(',', '.').toDoubleOrNull() ?: 0.0

            val newUnitCost = if (total > 0.0 && qty > 0.0) total / qty else 0.0
            val newPrice = if (newUnitCost > 0.0 && margin > 0.0) {
                formatCleanDecimal(newUnitCost * (1.0 + margin / 100.0))
            } else state.productFormPriceUSD

            state.copy(
                productFormTotalCostUSD = totalInput,
                productFormUnitCostUSD = if (newUnitCost > 0.0) formatCleanDecimal(newUnitCost) else state.productFormUnitCostUSD,
                productFormPriceUSD = newPrice
            )
        }
    }

    fun onProductFormPriceChanged(priceInput: String) {
        _uiState.update { state ->
            val price = priceInput.replace(',', '.').toDoubleOrNull() ?: 0.0
            val cost = state.productFormUnitCostUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
            val newMargin = if (price > 0.0 && cost > 0.0) {
                formatCleanDecimal(((price - cost) / cost) * 100.0)
            } else state.productFormMarginPercent

            state.copy(
                productFormPriceUSD = priceInput,
                productFormMarginPercent = newMargin
            )
        }
    }

    fun onProductFormMarginChanged(marginInput: String) {
        _uiState.update { state ->
            val margin = marginInput.replace(',', '.').toDoubleOrNull() ?: 0.0
            val cost = state.productFormUnitCostUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
            val newPrice = if (cost > 0.0 && margin >= 0.0 && marginInput.isNotBlank()) {
                formatCleanDecimal(cost * (1.0 + margin / 100.0))
            } else state.productFormPriceUSD

            state.copy(
                productFormMarginPercent = marginInput,
                productFormPriceUSD = newPrice
            )
        }
    }

    fun onAddVariantFormRow() {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants + VariantFormItem())
        }
    }

    fun onRemoveVariantFormRow(variantId: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.filterNot { v -> v.id == variantId })
        }
    }

    fun onVariantNameChanged(variantId: String, name: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                if (v.id == variantId) v.copy(name = name) else v
            })
        }
    }

    fun onVariantSkuChanged(variantId: String, sku: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                if (v.id == variantId) v.copy(sku = sku) else v
            })
        }
    }

    fun onVariantUnitCostChanged(variantId: String, cost: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                if (v.id == variantId) v.copy(unitCostUSD = cost) else v
            })
        }
    }

    fun onVariantPriceChanged(variantId: String, price: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                if (v.id == variantId) v.copy(priceUSD = price) else v
            })
        }
    }

    fun onVariantTrackStockChanged(variantId: String, track: Boolean) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                if (v.id == variantId) v.copy(trackStock = track) else v
            })
        }
    }

    fun onVariantStockChanged(variantId: String, stock: String) {
        _uiState.update {
            it.copy(productFormVariants = it.productFormVariants.map { v ->
                val qty = stock.replace(',', '.').toDoubleOrNull() ?: 0.0
                if (v.id == variantId) {
                    v.copy(
                        stockQuantity = stock,
                        trackStock = if (qty > 0.0) true else v.trackStock
                    )
                } else v
            })
        }
    }

    fun saveProduct() {
        val state = _uiState.value
        val name = state.productFormName.trim()
        val unitCost = state.productFormUnitCostUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
        val price = state.productFormPriceUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
        val category = state.productFormCategory.trim().ifBlank { "General" }
        val sku = state.productFormSku.trim().ifBlank { null }
        val stock = state.productFormStock.replace(',', '.').toDoubleOrNull() ?: 0.0
        val minStock = state.productFormMinStockAlert.replace(',', '.').toDoubleOrNull() ?: 0.0
        val expDate = if (state.productFormHasExpiration) state.productFormExpirationDate.trim()
            .ifBlank { null } else null
        val creditDays = state.productFormCreditDays.toIntOrNull() ?: 0
        val isService = state.productFormIsService
        val commPercent = if (isService) {
            (state.productFormCommissionPercent.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceIn(
                0.0,
                100.0
            )
        } else 0.0
        val commFixed = if (isService) {
            (state.productFormCommissionFixedUSD.replace(',', '.').toDoubleOrNull()
                ?: 0.0).coerceAtLeast(0.0)
        } else 0.0

        val parentId = state.editingProduct?.id ?: java.util.UUID.randomUUID().toString()
        val parsedVariants = state.productFormVariants
            .filter { it.name.isNotBlank() }
            .map { v ->
                val vCost = v.unitCostUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
                val vPrice = v.priceUSD.replace(',', '.').toDoubleOrNull() ?: 0.0
                val vStock = v.stockQuantity.replace(',', '.').toDoubleOrNull() ?: 0.0
                ProductVariant(
                    id = v.id,
                    productId = parentId,
                    name = v.name.trim(),
                    sku = v.sku.trim().ifBlank { null },
                    unitCostUSD = if (vCost > 0.0) vCost else unitCost,
                    priceUSD = if (vPrice > 0.0) vPrice else price,
                    trackStock = v.trackStock || vStock > 0.0,
                    stockQuantity = vStock
                )
            }

        if (name.isBlank() || (price <= 0.0 && parsedVariants.isEmpty())) return

        viewModelScope.launch {
            val effectiveTrackStock =
                if (isService || parsedVariants.isNotEmpty()) false else (state.productFormTrackStock || stock > 0.0)
            val effectiveStock = if (isService || parsedVariants.isNotEmpty()) 0.0 else stock
            val effectiveByWeight =
                !isService && parsedVariants.isEmpty() && state.productFormUnitOfMeasure.equals(
                    "Kg",
                    ignoreCase = true
                )

            if (state.editingProduct != null) {
                val updatedProduct = state.editingProduct.copy(
                    name = name,
                    description = state.productFormDescription.trim(),
                    unitCostUSD = unitCost,
                    priceUSD = price,
                    category = category,
                    unitOfMeasure = state.productFormUnitOfMeasure,
                    barcode = sku,
                    trackStock = effectiveTrackStock,
                    stockQuantity = effectiveStock,
                    isSoldByWeight = effectiveByWeight,
                    imageUrl = state.productFormImageUri,
                    location = state.productFormLocation.trim(),
                    minStockAlert = minStock,
                    expirationDate = expDate,
                    supplierName = state.productFormSupplierName.trim(),
                    paymentStatus = state.productFormPaymentStatus,
                    creditDays = creditDays,
                    isService = isService,
                    commissionPercent = commPercent,
                    commissionFixedUSD = commFixed,
                    variants = parsedVariants
                )
                productRepository.updateProduct(updatedProduct)
            } else {
                val newProduct = Product(
                    id = parentId,
                    name = name,
                    description = state.productFormDescription.trim(),
                    unitCostUSD = unitCost,
                    priceUSD = price,
                    category = category,
                    unitOfMeasure = state.productFormUnitOfMeasure,
                    barcode = sku,
                    trackStock = effectiveTrackStock,
                    stockQuantity = effectiveStock,
                    isSoldByWeight = effectiveByWeight,
                    imageUrl = state.productFormImageUri,
                    location = state.productFormLocation.trim(),
                    minStockAlert = minStock,
                    expirationDate = expDate,
                    supplierName = state.productFormSupplierName.trim(),
                    paymentStatus = state.productFormPaymentStatus,
                    creditDays = creditDays,
                    isService = isService,
                    commissionPercent = commPercent,
                    commissionFixedUSD = commFixed,
                    variants = parsedVariants
                )
                productRepository.insertProduct(newProduct)
            }
            closeProductForm()
        }
    }

    /**
     * Importa productos desde texto CSV (soporta delimitador ',' o ';').
     * Si el SKU o Nombre ya existe, suma la cantidad al stock actual y actualiza el costo.
     */
    fun restoreBusinessConfigFromBackup(config: com.bambufoodtruck.pos.core.RestoredBusinessConfig) {
        updateEditBusinessName(config.businessName)
        updateEditBusinessTaxId(config.businessTaxId)
        updateEditBusinessPhone(config.businessPhone)
        updateEditBusinessInstagram(config.businessInstagram)
        updateEditBusinessAddress(config.businessAddress)
        updateEditAdminPassword(config.adminPassword)
        updateEditLogoUri(config.logoUri)
        updateEditThemeMode(com.bambufoodtruck.pos.ui.theme.ThemeMode.fromName(config.themeMode))
        updateEditBrandPalette(com.bambufoodtruck.pos.ui.theme.BrandPalette.fromName(config.brandPalette))
        saveBusinessSettings(closeDialog = false)
    }

    fun restoreTechnicalProfilesFromBackup(
        profiles: List<TechnicalProfileRecord>,
        onDone: ((Int) -> Unit)? = null
    ) {
        if (profiles.isEmpty()) {
            onDone?.invoke(0)
            return
        }
        viewModelScope.launch {
            var restoredCount = 0
            profiles.forEach { rec ->
                val type = rec.profileType.trim()
                val key = rec.profileKey.trim()
                if (type.isBlank() || type.equals(
                        TechnicalProfileType.NONE.code,
                        ignoreCase = true
                    ) || key.isBlank()
                ) {
                    return@forEach
                }
                val existing = technicalProfileDao.getByKey(type, key)
                    ?: technicalProfileDao.getById(rec.id)
                val recordToSave = if (existing != null) {
                    rec.copy(
                        id = existing.id,
                        createdAt = minOf(existing.createdAt, rec.createdAt),
                        isSynced = false
                    )
                } else {
                    rec.copy(isSynced = false)
                }
                technicalProfileDao.upsert(recordToSave.toEntity())
                restoredCount++
            }
            onDone?.invoke(restoredCount)
        }
    }

    fun restoreHeldOrdersFromBackup(restored: List<HeldOrder>): Int {
        if (restored.isEmpty()) return 0
        val merged = linkedMapOf<String, HeldOrder>()
        _uiState.value.heldOrders.forEach { merged[it.id] = it }
        restored.forEach { merged[it.id] = it }
        val updatedList = merged.values.sortedByDescending { it.updatedAt }
        persistHeldOrders(updatedList)
        _uiState.update { it.copy(heldOrders = updatedList) }
        return restored.size
    }

    fun onProductionResetCompleted() {
        val defaultPwd = com.bambufoodtruck.pos.core.SeedDataHelper.DEFAULT_ADMIN_PASSWORD
        _uiState.update {
            it.copy(
                adminPassword = defaultPwd,
                editAdminPassword = defaultPwd,
                heldOrders = emptyList(),
                cart = emptyList(),
                activeHeldOrderId = null,
                activeTechnicalProfile = TechnicalProfileSnapshot(),
                activeTechnicalProfileId = null,
                holdFormLabel = "",
                holdFormCustomerName = "",
                holdFormCustomerPhone = "",
                holdFormNotes = "",
                customerName = "",
                customerPhone = "",
                deliveryType = com.bambufoodtruck.pos.domain.DeliveryType.NONE,
                deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE,
                deliveryFeeUSD = 0.0,
                deliveryProviderName = "",
                deliveryAddress = "",
                newFixedRiderInput = "",
                fixedDeliveryRiders = emptyList(),
                fixedServiceStaff = emptyList(),
                defaultServiceStaffName = "",
                selectedTipRecipientId = "",
                selectedTipRecipientName = "",
                selectedTipRecipientLabel = ""
            )
        }
    }

    fun importProductsFromCsv(
        csvContent: String,
        imageUriMap: Map<String, String> = emptyMap(),
        onResult: (String) -> Unit
    ) {
        if (csvContent.startsWith("%PDF-") || csvContent.contains('\u0000')) {
            onResult("⚠️ Archivo inválido: seleccionaste un PDF o archivo binario. Sube únicamente un .CSV o .ZIP.")
            return
        }

        val lines = csvContent.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) {
            onResult("⚠️ El archivo CSV está vacío o no tiene filas de datos.")
            return
        }

        val delimiter = if (lines.first().contains(';')) ';' else ','
        val headers = parseCsvLine(lines.first(), delimiter).map { normalizeHeader(it) }

        val hasValidHeader = headers.any { h ->
            h == "nombre" || h == "name" || h == "sku" || h == "codigo" ||
                    h.contains("categoria") || h.startsWith("precio") || h.startsWith("costo") ||
                    h == "cantidad" || h == "stock"
        }
        if (!hasValidHeader) {
            onResult("⚠️ Formato no reconocido: el archivo debe tener encabezados de inventario (Nombre, SKU, Costo, Precio, Cantidad).")
            return
        }

        val idxName =
            headers.indexOfFirst { it == "nombre" || it == "name" }.let { if (it >= 0) it else 0 }
        val idxSku = headers.indexOfFirst { it == "sku" || it == "codigo" || it == "barcode" }
            .let { if (it >= 0) it else 1 }
        val idxCategory = headers.indexOfFirst { it.contains("categoria") || it == "category" }
            .let { if (it >= 0) it else 2 }
        val idxUnit = headers.indexOfFirst { it == "unidad" || it == "unit" }
        val idxCost = headers.indexOfFirst { it.startsWith("costo") && !it.contains("variante") }
            .let { if (it >= 0) it else 3 }
        val idxPrice = headers.indexOfFirst { it.startsWith("precio") && !it.contains("variante") }
        val idxQty = headers.indexOfFirst { (it == "cantidad" || it == "stock" || it == "qty") }
            .let { if (it >= 0) it else 4 }
        val idxTrackStock =
            headers.indexOfFirst { it.contains("controlarstock") || it == "trackstock" }
        val idxTotalVal = headers.indexOfFirst { it.contains("valor") }

        // Columnas opcionales de Variaciones
        val idxVarName = headers.indexOfFirst { it == "variante" || it == "opcion" }
        val idxVarSku = headers.indexOfFirst { it == "skuvariante" }
        val idxVarCost = headers.indexOfFirst { it == "costovariante" }
        val idxVarPrice = headers.indexOfFirst { it == "preciovariante" }
        val idxVarStock = headers.indexOfFirst { it == "stockvariante" }

        // Columnas opcionales avanzadas e imagen (ZIP o Supabase URL)
        val idxLocation = headers.indexOfFirst { it.contains("ubicacion") }
        val idxMinStock =
            headers.indexOfFirst { it.contains("stockminimo") || it.contains("seguridad") }
        val idxSupplier = headers.indexOfFirst { it.contains("proveedor") }
        val idxImage =
            headers.indexOfFirst { it == "imagen" || it == "image" || it == "foto" || it == "imageurl" }

        val existingProducts = _uiState.value.products.toMutableList()
        val groupedRows = linkedMapOf<String, MutableList<List<String>>>()

        for (i in 1 until lines.size) {
            val cols = parseCsvLine(lines[i], delimiter)
            val rawName =
                cols.getOrNull(idxName)?.replace("\uFFFD", "")?.replace("\u0000", "")?.trim()
                    .orEmpty()
            if (rawName.isBlank() || rawName.length > 120 || rawName.equals(
                    "TOTALES",
                    ignoreCase = true
                )
            ) continue
            val key = rawName.lowercase(java.util.Locale.getDefault())
            groupedRows.getOrPut(key) { mutableListOf() }.add(cols)
        }

        if (groupedRows.isEmpty()) {
            onResult("⚠️ No se encontraron productos válidos en el respaldo.")
            return
        }

        val toInsert = mutableListOf<Product>()
        val toUpdate = mutableListOf<Product>()

        for ((_, rows) in groupedRows) {
            val first = rows.first()
            val name = first.getOrNull(idxName)?.replace("\uFFFD", "")?.trim().orEmpty()
            val sku = first.getOrNull(idxSku)?.trim().orEmpty()
            val category = first.getOrNull(idxCategory)?.trim().orEmpty().ifBlank { "General" }
            val unit = if (idxUnit >= 0) first.getOrNull(idxUnit)?.trim().orEmpty()
                .ifBlank { "Und" } else "Und"
            val qty = first.getOrNull(idxQty)?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
            val rawCost = first.getOrNull(idxCost)?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
            val rawTotalVal = if (idxTotalVal >= 0) first.getOrNull(idxTotalVal)?.replace(',', '.')
                ?.toDoubleOrNull() ?: 0.0 else 0.0
            val unitCost =
                if (rawCost > 0.0) rawCost else if (qty > 0.0 && rawTotalVal > 0.0) rawTotalVal / qty else 0.0
            val csvPrice =
                if (idxPrice >= 0) first.getOrNull(idxPrice)?.replace(',', '.')?.toDoubleOrNull()
                    ?: 0.0 else 0.0
            val location =
                if (idxLocation >= 0) first.getOrNull(idxLocation)?.trim().orEmpty() else ""
            val minStock = if (idxMinStock >= 0) first.getOrNull(idxMinStock)?.replace(',', '.')
                ?.toDoubleOrNull() ?: 0.0 else 0.0
            val supplier =
                if (idxSupplier >= 0) first.getOrNull(idxSupplier)?.trim().orEmpty() else ""

            val rawImageRef = if (idxImage >= 0) first.getOrNull(idxImage)?.trim().orEmpty() else ""
            val resolvedImageUri = when {
                rawImageRef.startsWith("http://") || rawImageRef.startsWith("https://") -> rawImageRef
                imageUriMap.containsKey(rawImageRef) -> imageUriMap[rawImageRef]
                else -> null
            }

            val explicitTrack = if (idxTrackStock >= 0) {
                val flag = first.getOrNull(idxTrackStock)?.trim().orEmpty()
                    .lowercase(java.util.Locale.getDefault())
                flag == "si" || flag == "sí" || flag == "true" || flag == "1"
            } else {
                qty > 0.0
            }

            val matchIndex = existingProducts.indexOfFirst { p ->
                (sku.isNotBlank() && p.barcode.equals(sku, ignoreCase = true)) ||
                        p.name.equals(name, ignoreCase = true)
            }
            val existing = if (matchIndex >= 0) existingProducts[matchIndex] else null
            val parentId = existing?.id ?: java.util.UUID.randomUUID().toString()

            val parsedVariants = mutableListOf<ProductVariant>()
            if (idxVarName >= 0) {
                rows.forEach { cols ->
                    val vName = cols.getOrNull(idxVarName)?.replace("\uFFFD", "")?.trim().orEmpty()
                    if (vName.isNotBlank()) {
                        val vSku = if (idxVarSku >= 0) cols.getOrNull(idxVarSku)?.trim().orEmpty()
                            .ifBlank { null } else null
                        val vCost =
                            if (idxVarCost >= 0) cols.getOrNull(idxVarCost)?.replace(',', '.')
                                ?.toDoubleOrNull() ?: unitCost else unitCost
                        val vPrice =
                            if (idxVarPrice >= 0) cols.getOrNull(idxVarPrice)?.replace(',', '.')
                                ?.toDoubleOrNull() ?: csvPrice else csvPrice
                        val vStock =
                            if (idxVarStock >= 0) cols.getOrNull(idxVarStock)?.replace(',', '.')
                                ?.toDoubleOrNull() ?: 0.0 else 0.0

                        val existingVariant = existing?.variants?.firstOrNull { ev ->
                            (vSku != null && ev.sku.equals(vSku, ignoreCase = true)) ||
                                    ev.name.equals(vName, ignoreCase = true)
                        }
                        val mergedVarStock = (existingVariant?.stockQuantity ?: 0.0) + vStock
                        parsedVariants.add(
                            ProductVariant(
                                id = existingVariant?.id ?: java.util.UUID.randomUUID().toString(),
                                productId = parentId,
                                name = vName,
                                sku = vSku ?: existingVariant?.sku,
                                unitCostUSD = if (vCost > 0.0) vCost else (existingVariant?.unitCostUSD
                                    ?: 0.0),
                                priceUSD = if (vPrice > 0.0) vPrice else (existingVariant?.priceUSD
                                    ?: 0.0),
                                trackStock = (existingVariant?.trackStock == true) || mergedVarStock > 0.0,
                                stockQuantity = mergedVarStock
                            )
                        )
                    }
                }
            }

            if (existing != null) {
                val mergedVariants =
                    if (parsedVariants.isNotEmpty()) parsedVariants else existing.variants
                val hasVars = mergedVariants.isNotEmpty()
                val updatedStock = if (hasVars) 0.0 else existing.stockQuantity + qty
                val updated = existing.copy(
                    barcode = sku.ifBlank { existing.barcode },
                    category = category.ifBlank { existing.category },
                    unitOfMeasure = unit,
                    unitCostUSD = if (unitCost > 0.0) unitCost else existing.unitCostUSD,
                    priceUSD = if (csvPrice > 0.0) csvPrice else existing.priceUSD,
                    trackStock = if (hasVars) false else (existing.trackStock || explicitTrack || updatedStock > 0.0),
                    stockQuantity = updatedStock,
                    imageUrl = resolvedImageUri ?: existing.imageUrl,
                    location = location.ifBlank { existing.location },
                    minStockAlert = if (minStock > 0.0) minStock else existing.minStockAlert,
                    supplierName = supplier.ifBlank { existing.supplierName },
                    variants = mergedVariants
                )
                existingProducts[matchIndex] = updated
                toUpdate.add(updated)
            } else {
                val hasVars = parsedVariants.isNotEmpty()
                val basePrice = if (csvPrice > 0.0) {
                    csvPrice
                } else {
                    parsedVariants.minOfOrNull { it.priceUSD } ?: unitCost
                }
                val created = Product(
                    id = parentId,
                    name = name,
                    barcode = sku.ifBlank { null },
                    category = category,
                    unitOfMeasure = unit,
                    unitCostUSD = unitCost,
                    priceUSD = basePrice,
                    trackStock = if (hasVars) false else (explicitTrack || qty > 0.0),
                    stockQuantity = if (hasVars) 0.0 else qty,
                    imageUrl = resolvedImageUri,
                    location = location,
                    minStockAlert = minStock,
                    supplierName = supplier,
                    variants = parsedVariants
                )
                existingProducts.add(created)
                toInsert.add(created)
            }
        }

        viewModelScope.launch {
            toInsert.forEach { productRepository.insertProduct(it) }
            toUpdate.forEach { productRepository.updateProduct(it) }
            onResult("✅ Restaurado: ${toInsert.size} nuevos, ${toUpdate.size} actualizados.")
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }

                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    private fun normalizeHeader(text: String): String {
        return text.lowercase(java.util.Locale.getDefault())
            .replace("á", "a")
            .replace("é", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ú", "u")
            .replace(" ", "")
            .trim()
    }

    fun buildCsvTemplateText(): String {
        return buildString {
            append('\uFEFF')
            appendLine("Nombre;SKU;Categoria;Unidad;Costo Unitario;Precio Venta;Cantidad;Controlar Stock;Variante;SKU Variante;Costo Variante;Precio Variante;Stock Variante;Ubicacion;Stock Minimo;Proveedor")
            appendLine("Café;CAFE-01;Bebidas;Und;0.40;1.50;0;NO;Pequeño;CAFE-P;0.30;1.00;20;;;")
            appendLine("Café;CAFE-01;Bebidas;Und;0.40;1.50;0;NO;Grande;CAFE-G;0.65;2.20;10;;;")
            appendLine("Waffle Especial;BAMBU;Waffles;Und;1.50;7.00;8;SI;;;;;;Cocina;2;")
        }
    }

    fun buildInventoryReportCsvText(): String {
        val state = _uiState.value
        return buildString {
            append('\uFEFF')
            appendLine("Nombre;SKU;Categoria;Unidad;Costo Unitario;Precio Venta;Cantidad;Controlar Stock;Variante;SKU Variante;Costo Variante;Precio Variante;Stock Variante;Ubicacion;Stock Minimo;Proveedor")
            state.products.forEach { p ->
                if (p.variants.isNotEmpty()) {
                    p.variants.forEach { v ->
                        appendLine(
                            listOf(
                                p.name.replace(";", ","),
                                p.barcode.orEmpty(),
                                p.category.replace(";", ","),
                                p.unitOfMeasure,
                                String.format(java.util.Locale.US, "%.2f", p.unitCostUSD),
                                String.format(java.util.Locale.US, "%.2f", p.priceUSD),
                                "0",
                                "NO",
                                v.name.replace(";", ","),
                                v.sku.orEmpty(),
                                String.format(java.util.Locale.US, "%.2f", v.unitCostUSD),
                                String.format(java.util.Locale.US, "%.2f", v.priceUSD),
                                String.format(java.util.Locale.US, "%.2f", v.stockQuantity),
                                p.location.replace(";", ","),
                                String.format(java.util.Locale.US, "%.2f", p.minStockAlert),
                                p.supplierName.replace(";", ",")
                            ).joinToString(";")
                        )
                    }
                } else {
                    appendLine(
                        listOf(
                            p.name.replace(";", ","),
                            p.barcode.orEmpty(),
                            p.category.replace(";", ","),
                            p.unitOfMeasure,
                            String.format(java.util.Locale.US, "%.2f", p.unitCostUSD),
                            String.format(java.util.Locale.US, "%.2f", p.priceUSD),
                            String.format(java.util.Locale.US, "%.2f", p.stockQuantity),
                            if (p.trackStock) "SI" else "NO",
                            "",
                            "",
                            "",
                            "",
                            "",
                            p.location.replace(";", ","),
                            String.format(java.util.Locale.US, "%.2f", p.minStockAlert),
                            p.supplierName.replace(";", ",")
                        ).joinToString(";")
                    )
                }
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            productRepository.deleteProduct(product)
        }
    }

    fun openPasswordDialog(target: PasswordTarget = PasswordTarget.SETTINGS) {
        _uiState.update {
            it.copy(
                isPasswordDialogVisible = true,
                pendingPasswordTarget = target,
                passwordInput = "",
                passwordError = false
            )
        }
    }

    fun closePasswordDialog() {
        _uiState.update {
            it.copy(
                isPasswordDialogVisible = false,
                passwordInput = "",
                passwordError = false
            )
        }
    }

    fun onPasswordInputChanged(input: String) {
        _uiState.update { it.copy(passwordInput = input, passwordError = false) }
    }

    fun verifyPasswordAndProceed() {
        val state = _uiState.value
        if (state.passwordInput == state.adminPassword) {
            when (state.pendingPasswordTarget) {
                PasswordTarget.SETTINGS -> {
                    _uiState.update {
                        it.copy(
                            isPasswordDialogVisible = false,
                            isSettingsDialogVisible = true,
                            editBusinessName = it.businessName,
                            editBusinessTaxId = it.businessTaxId,
                            editBusinessPhone = it.businessPhone,
                            editBusinessInstagram = it.businessInstagram,
                            editBusinessAddress = it.businessAddress,
                            editAdminPassword = it.adminPassword,
                            editLogoUri = it.logoUri,
                            editThemeMode = it.themeMode,
                            editBrandPalette = it.brandPalette,
                            editContractConfig = it.contractConfig,
                            editRequireReportPassword = it.requireReportPassword,
                            editTipDistributionMode = it.tipDistributionMode,
                            editPrinterAddress = it.printerAddress,
                            editPrinterName = it.printerName,
                            editPrinterPaperWidthMm = it.printerPaperWidthMm,
                            passwordInput = "",
                            passwordError = false
                        )
                    }
                }

                PasswordTarget.CASH_REPORT -> {
                    _uiState.update {
                        it.copy(
                            isPasswordDialogVisible = false,
                            passwordInput = "",
                            passwordError = false
                        )
                    }
                    openReportDialogDirectly()
                }
            }
        } else {
            _uiState.update { it.copy(passwordError = true) }
        }
    }

    fun closeSettingsDialog() {
        _uiState.update { it.copy(isSettingsDialogVisible = false) }
    }

    fun updateEditBusinessName(name: String) {
        _uiState.update { it.copy(editBusinessName = name) }
    }

    fun updateEditBusinessTaxId(taxId: String) {
        _uiState.update { it.copy(editBusinessTaxId = taxId) }
    }

    fun updateEditBusinessPhone(phone: String) {
        _uiState.update { it.copy(editBusinessPhone = phone) }
    }

    fun updateEditBusinessInstagram(insta: String) {
        _uiState.update { it.copy(editBusinessInstagram = insta) }
    }

    fun updateEditBusinessAddress(addr: String) {
        _uiState.update { it.copy(editBusinessAddress = addr) }
    }

    fun updateEditAdminPassword(pass: String) {
        _uiState.update { it.copy(editAdminPassword = pass) }
    }

    fun updateEditLogoUri(uriString: String?) {
        _uiState.update { it.copy(editLogoUri = uriString) }
    }

    fun updateEditPrinter(address: String, name: String) {
        _uiState.update { it.copy(editPrinterAddress = address, editPrinterName = name) }
    }

    fun updateEditPrinterPaperWidth(widthMm: Int) {
        _uiState.update { it.copy(editPrinterPaperWidthMm = if (widthMm >= 80) 80 else 58) }
    }

    fun dismissSimulatedTicket() {
        _uiState.update { it.copy(simulatedTicketText = null) }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val nextMode = if (currentlyDark) {
            com.bambufoodtruck.pos.ui.theme.ThemeMode.LIGHT
        } else {
            com.bambufoodtruck.pos.ui.theme.ThemeMode.DARK
        }
        sharedPreferences.edit {
            putString("theme_mode", nextMode.name)
        }
        _uiState.update {
            it.copy(
                themeMode = nextMode,
                editThemeMode = nextMode
            )
        }
    }

    fun updateEditThemeMode(mode: com.bambufoodtruck.pos.ui.theme.ThemeMode) {
        _uiState.update { it.copy(editThemeMode = mode) }
    }

    fun updateEditBrandPalette(palette: com.bambufoodtruck.pos.ui.theme.BrandPalette) {
        _uiState.update { it.copy(editBrandPalette = palette) }
    }

    fun updateEditVerticalEdition(edition: com.bambufoodtruck.pos.domain.VerticalEdition) {
        _uiState.update {
            it.copy(editContractConfig = it.editContractConfig.switchEdition(edition))
        }
    }

    fun toggleEditContractModule(module: com.bambufoodtruck.pos.domain.PosModule) {
        _uiState.update {
            it.copy(editContractConfig = it.editContractConfig.toggleModule(module))
        }
    }

    fun toggleEditRequireReportPassword() {
        _uiState.update { it.copy(editRequireReportPassword = !it.editRequireReportPassword) }
    }

    fun updateEditTipDistributionMode(mode: TipDistributionMode) {
        _uiState.update { it.copy(editTipDistributionMode = mode) }
    }

    fun refreshLicenseEvaluation() {
        val state = _uiState.value
        val effectiveNow = getAntiTamperNowMillis()
        val trialStart = sharedPreferences.getLong("trial_start_millis", effectiveNow)
        val storedKey = sharedPreferences.getString("active_license_key", "").orEmpty()
        val evaluated = com.bambufoodtruck.pos.domain.LicenseManager.evaluateStoredLicense(
            storedKey = storedKey,
            trialStartMillis = trialStart,
            currentTaxId = state.businessTaxId,
            currentDeviceId = state.deviceFingerprint,
            effectiveNowMillis = effectiveNow,
            clockTampered = isClockTampered()
        )
        val enforcedContract = if (evaluated.isMaster) {
            state.contractConfig
        } else {
            state.contractConfig.switchEdition(evaluated.edition)
        }
        _uiState.update {
            it.copy(
                licenseInfo = evaluated,
                contractConfig = enforcedContract,
                editContractConfig = if (it.isSettingsDialogVisible) it.editContractConfig else enforcedContract,
                isMasterGeneratorUnlocked = it.isMasterGeneratorUnlocked || evaluated.isMaster
            )
        }
    }

    fun onLicenseInputKeyChanged(input: String) {
        _uiState.update {
            it.copy(
                licenseInputKey = input.uppercase(java.util.Locale.US),
                licenseFeedbackMessage = null
            )
        }
    }

    fun activateLicenseKey() {
        val state = _uiState.value
        val activeTaxId =
            if (state.isSettingsDialogVisible) state.editBusinessTaxId else state.businessTaxId
        val effectiveNow = getAntiTamperNowMillis()
        val result = com.bambufoodtruck.pos.domain.LicenseManager.validateAndParse(
            rawKey = state.licenseInputKey,
            currentTaxId = activeTaxId,
            currentDeviceId = state.deviceFingerprint,
            effectiveNowMillis = effectiveNow,
            clockTampered = isClockTampered()
        )

        result.onSuccess { info ->
            if (!info.isMaster && info.status == com.bambufoodtruck.pos.domain.LicenseStatus.SOFT_LOCKED) {
                _uiState.update {
                    it.copy(
                        licenseFeedbackMessage = "⚠️ Esa licencia venció el ${info.formattedExpiration}. Solicita una clave vigente.",
                        licenseFeedbackIsError = true
                    )
                }
                return@onSuccess
            }

            val updatedContract = if (info.isMaster) {
                state.contractConfig
            } else {
                state.contractConfig.switchEdition(info.edition)
            }
            val hasPrinter =
                updatedContract.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.THERMAL_PRINTER)
            val defaultWhatsApp =
                !hasPrinter || updatedContract.edition == com.bambufoodtruck.pos.domain.VerticalEdition.PET_VET

            sharedPreferences.edit {
                putString("active_license_key", info.licenseKey)
                putString("contract_edition", updatedContract.edition.code)
                putString("contract_modules", updatedContract.serializeModules())
            }

            _uiState.update {
                it.copy(
                    licenseInfo = info,
                    contractConfig = updatedContract,
                    editContractConfig = updatedContract,
                    isMasterGeneratorUnlocked = it.isMasterGeneratorUnlocked || info.isMaster,
                    shouldPrintReceipt = hasPrinter,
                    shouldSendWhatsApp = defaultWhatsApp,
                    licenseFeedbackMessage = if (info.isMaster) {
                        "🔑 Licencia MASTER activada: Control total desbloqueado"
                    } else {
                        "✅ ${info.plan.displayName} (${info.edition.displayName}) activado hasta ${info.formattedExpiration}"
                    },
                    licenseFeedbackIsError = false
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    licenseFeedbackMessage = "❌ ${err.message}",
                    licenseFeedbackIsError = true
                )
            }
        }
    }

    fun onMasterDeveloperKeyChanged(input: String) {
        val unlocked =
            input.trim() == com.bambufoodtruck.pos.domain.LicenseManager.MASTER_DEV_PIN ||
                    _uiState.value.licenseInfo.isMaster
        _uiState.update {
            it.copy(
                masterDeveloperKeyInput = input,
                isMasterGeneratorUnlocked = unlocked
            )
        }
    }

    fun updateGenLicenseEdition(edition: com.bambufoodtruck.pos.domain.VerticalEdition) {
        _uiState.update { it.copy(genLicenseEdition = edition) }
    }

    fun updateGenLicensePlan(plan: com.bambufoodtruck.pos.domain.LicensePlan) {
        _uiState.update { it.copy(genLicensePlan = plan) }
    }

    fun updateGenLicenseTaxId(taxId: String) {
        _uiState.update { it.copy(genLicenseTaxId = taxId) }
    }

    fun updateGenLicenseDeviceId(deviceId: String) {
        _uiState.update { it.copy(genLicenseDeviceId = deviceId) }
    }

    fun generateMasterLicenseKey() {
        val state = _uiState.value
        val expDate = com.bambufoodtruck.pos.domain.LicenseManager.calculateExpirationDate(
            daysFromNow = state.genLicensePlan.durationDays,
            nowMillis = getAntiTamperNowMillis()
        )
        val key = com.bambufoodtruck.pos.domain.LicenseManager.generateLicenseKey(
            edition = state.genLicenseEdition,
            plan = state.genLicensePlan,
            taxId = state.genLicenseTaxId,
            deviceId = state.genLicenseDeviceId,
            expirationDateStr = expDate
        )
        _uiState.update { it.copy(generatedLicenseKey = key) }
    }

    fun saveBusinessSettings(closeDialog: Boolean = true) {
        val state = _uiState.value
        val newConfig = com.bambufoodtruck.pos.data.local.BusinessConfigEntity(
            id = 1,
            businessName = state.editBusinessName.ifBlank { "BAMBÚ POS" },
            taxId = state.editBusinessTaxId,
            phone = state.editBusinessPhone,
            instagram = state.editBusinessInstagram,
            address = state.editBusinessAddress,
            logoUri = state.editLogoUri
        )

        viewModelScope.launch {
            businessConfigDao.saveConfig(newConfig)
        }

        val newPassword = state.editAdminPassword.ifBlank {
            com.bambufoodtruck.pos.core.SeedDataHelper.DEFAULT_ADMIN_PASSWORD
        }
        val hasPrinter =
            state.editContractConfig.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.THERMAL_PRINTER)
        val defaultWhatsApp =
            !hasPrinter || state.editContractConfig.edition == com.bambufoodtruck.pos.domain.VerticalEdition.PET_VET
        sharedPreferences.edit {
            putString("admin_password", newPassword)
            putString("theme_mode", state.editThemeMode.name)
            putString("brand_palette", state.editBrandPalette.name)
            putString("contract_edition", state.editContractConfig.edition.code)
            putString("contract_modules", state.editContractConfig.serializeModules())
            putString("printer_address", state.editPrinterAddress)
            putString("printer_name", state.editPrinterName)
            putInt("printer_paper_width", state.editPrinterPaperWidthMm)
            putBoolean("require_report_password", state.editRequireReportPassword)
            putString("tip_distribution_mode", state.editTipDistributionMode.code)
        }

        _uiState.update {
            it.copy(
                businessName = newConfig.businessName,
                businessTaxId = newConfig.taxId,
                businessPhone = newConfig.phone,
                businessInstagram = newConfig.instagram,
                businessAddress = newConfig.address,
                logoUri = newConfig.logoUri,
                adminPassword = newPassword,
                themeMode = state.editThemeMode,
                brandPalette = state.editBrandPalette,
                contractConfig = state.editContractConfig,
                requireReportPassword = state.editRequireReportPassword,
                tipDistributionMode = state.editTipDistributionMode,
                shouldPrintReceipt = hasPrinter,
                shouldSendWhatsApp = defaultWhatsApp,
                printerAddress = state.editPrinterAddress,
                printerName = state.editPrinterName,
                printerPaperWidthMm = state.editPrinterPaperWidthMm,
                isSettingsDialogVisible = if (closeDialog) false else it.isSettingsDialogVisible
            )
        }
        refreshLicenseEvaluation()
    }


    fun updatePaidUsdCash(amount: Double) {
        _uiState.update { it.copy(paidUsdCash = amount) }
    }

    fun updatePaidVesCash(amount: Double) {
        _uiState.update { it.copy(paidVesCash = amount) }
    }

    fun updatePaidVesCard(amount: Double) {
        _uiState.update { it.copy(paidVesCard = amount) }
    }

    fun updatePaidVesPagoMovil(amount: Double) {
        _uiState.update { it.copy(paidVesPagoMovil = amount) }
    }

    fun autoFillRemainingVesCash() {
        _uiState.update { it.copy(paidVesCash = MoneyMath.roundCents(it.paidVesCash + it.remainingVES)) }
    }

    fun autoFillRemainingVesCard() {
        _uiState.update { it.copy(paidVesCard = MoneyMath.roundCents(it.paidVesCard + it.remainingVES)) }
    }

    fun autoFillRemainingVesPagoMovil() {
        _uiState.update { it.copy(paidVesPagoMovil = MoneyMath.roundCents(it.paidVesPagoMovil + it.remainingVES)) }
    }

    fun setChangeResolutionMode(mode: ChangeResolutionMode) {
        _uiState.update {
            if (mode == ChangeResolutionMode.RETURN_CHANGE) {
                it.copy(
                    isChangeWaived = false,
                    changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                    selectedTipRecipientId = "",
                    selectedTipRecipientName = "",
                    selectedTipRecipientLabel = ""
                )
            } else {
                it.copy(
                    isChangeWaived = true,
                    changeResolutionMode = mode,
                    changeUsdCash = 0.0,
                    changeVesCash = 0.0,
                    changeVesPagoMovil = 0.0,
                    selectedTipRecipientId = if (mode == ChangeResolutionMode.TIP) it.selectedTipRecipientId else "",
                    selectedTipRecipientName = if (mode == ChangeResolutionMode.TIP) it.selectedTipRecipientName else "",
                    selectedTipRecipientLabel = if (mode == ChangeResolutionMode.TIP) it.selectedTipRecipientLabel else ""
                )
            }
        }
    }

    fun selectTipRecipient(option: TipRecipientOption) {
        _uiState.update {
            it.copy(
                selectedTipRecipientId = option.id,
                selectedTipRecipientName = option.name,
                selectedTipRecipientLabel = if (option.name.isBlank()) "" else option.chipLabel
            )
        }
    }

    fun toggleChangeWaived(waived: Boolean) {
        setChangeResolutionMode(
            if (waived) ChangeResolutionMode.ROUNDING_SURPLUS
            else ChangeResolutionMode.RETURN_CHANGE
        )
    }

    fun updateChangeUsdCash(amount: Double) {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeUsdCash = amount.coerceAtLeast(0.0)
            )
        }
    }

    fun updateChangeVesCash(amount: Double) {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeVesCash = amount.coerceAtLeast(0.0)
            )
        }
    }

    fun updateChangeVesPagoMovil(amount: Double) {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeVesPagoMovil = amount.coerceAtLeast(0.0)
            )
        }
    }

    fun autoFillRemainingChangeUsdCash() {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeUsdCash = MoneyMath.roundCents(it.changeUsdCash + it.unallocatedChangeUSD)
            )
        }
    }

    fun autoFillRemainingChangeVesCash() {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeVesCash = MoneyMath.roundCents(it.changeVesCash + it.unallocatedChangeVES)
            )
        }
    }

    fun autoFillRemainingChangeVesPagoMovil() {
        _uiState.update {
            it.copy(
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeVesPagoMovil = MoneyMath.roundCents(it.changeVesPagoMovil + it.unallocatedChangeVES)
            )
        }
    }

    private fun buildChangeMovements(
        state: PosUiState,
        order: Order
    ): List<com.bambufoodtruck.pos.data.local.CashMovementEntity> {
        val rate = state.safeExchangeRateVES
        val ref = "Vuelto orden #${order.id.take(4).uppercase(java.util.Locale.US)}"
        val list = mutableListOf<com.bambufoodtruck.pos.data.local.CashMovementEntity>()
        if (state.changeUsdCash > 0.005) {
            list.add(
                com.bambufoodtruck.pos.data.local.CashMovementEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    timestamp = order.timestamp,
                    type = com.bambufoodtruck.pos.domain.CashMovementType.CHANGE.code,
                    orderId = order.id,
                    referenceLabel = ref,
                    paymentMethod = com.bambufoodtruck.pos.domain.CashOutMethod.USD_CASH.code,
                    amountUSD = MoneyMath.roundCents(state.changeUsdCash),
                    amountVES = MoneyMath.roundCents(state.changeUsdCash * rate),
                    exchangeRateVES = state.exchangeRateVES,
                    isCancelled = false,
                    isSynced = false
                )
            )
        }
        if (state.changeVesCash > 0.005) {
            list.add(
                com.bambufoodtruck.pos.data.local.CashMovementEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    timestamp = order.timestamp,
                    type = com.bambufoodtruck.pos.domain.CashMovementType.CHANGE.code,
                    orderId = order.id,
                    referenceLabel = ref,
                    paymentMethod = com.bambufoodtruck.pos.domain.CashOutMethod.VES_CASH.code,
                    amountUSD = MoneyMath.fromCents(MoneyMath.vesToUsdCents(state.changeVesCash, rate)),
                    amountVES = MoneyMath.roundCents(state.changeVesCash),
                    exchangeRateVES = state.exchangeRateVES,
                    isCancelled = false,
                    isSynced = false
                )
            )
        }
        if (state.changeVesPagoMovil > 0.005) {
            list.add(
                com.bambufoodtruck.pos.data.local.CashMovementEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    timestamp = order.timestamp,
                    type = com.bambufoodtruck.pos.domain.CashMovementType.CHANGE.code,
                    orderId = order.id,
                    referenceLabel = ref,
                    paymentMethod = com.bambufoodtruck.pos.domain.CashOutMethod.VES_PAGO_MOVIL.code,
                    amountUSD = MoneyMath.fromCents(MoneyMath.vesToUsdCents(state.changeVesPagoMovil, rate)),
                    amountVES = MoneyMath.roundCents(state.changeVesPagoMovil),
                    exchangeRateVES = state.exchangeRateVES,
                    isCancelled = false,
                    isSynced = false
                )
            )
        }
        return list
    }
    private fun buildSurplusOrTipMovement(
        state: PosUiState,
        order: Order,
        mode: ChangeResolutionMode
    ): com.bambufoodtruck.pos.data.local.CashMovementEntity? {
        if (state.changeCents <= 0L) return null
        val isIndividualTip = mode == ChangeResolutionMode.TIP &&
                state.tipDistributionMode == TipDistributionMode.INDIVIDUAL
        val recipientId = if (isIndividualTip) state.selectedTipRecipientId.trim() else ""
        val recipientName = if (isIndividualTip) state.selectedTipRecipientName.trim() else ""
        val recipientSuffix = if (recipientName.isNotBlank()) " · $recipientName" else ""
        val (movementType, refLabel) = when (mode) {
            ChangeResolutionMode.TIP ->
                ExtraCashMovementTypes.TIP to
                        "Propina orden #${order.id.take(4).uppercase(java.util.Locale.US)}$recipientSuffix"
            ChangeResolutionMode.ROUNDING_SURPLUS ->
                ExtraCashMovementTypes.ROUNDING_SURPLUS to
                        "Ajuste por redondeo orden #${order.id.take(4).uppercase(java.util.Locale.US)}"
            ChangeResolutionMode.RETURN_CHANGE -> return null
        }
        val predominantMethod = state.predominantPaymentMethod
        return com.bambufoodtruck.pos.data.local.CashMovementEntity(
            id = java.util.UUID.randomUUID().toString(),
            timestamp = order.timestamp,
            type = movementType,
            orderId = order.id,
            referenceLabel = refLabel,
            paymentMethod = predominantMethod.code,
            amountUSD = MoneyMath.fromCents(state.changeCents),
            amountVES = MoneyMath.roundCents(state.changeUSD * state.safeExchangeRateVES),
            exchangeRateVES = state.exchangeRateVES,
            isCancelled = false,
            isSynced = false,
            recipientId = recipientId,
            recipientName = recipientName
        )
    }

    private fun formatChangeMovementPair(
        movement: com.bambufoodtruck.pos.data.local.CashMovementEntity
    ): Pair<String, String> {
        return when (movement.paymentMethod.uppercase(java.util.Locale.US)) {
            com.bambufoodtruck.pos.domain.CashOutMethod.USD_CASH.code ->
                "Efectivo USD" to "$${String.format(java.util.Locale.US, "%.2f", movement.amountUSD)}"
            com.bambufoodtruck.pos.domain.CashOutMethod.VES_CASH.code ->
                "Efectivo Bs." to "Bs. ${String.format(java.util.Locale.US, "%.2f", movement.amountVES)}"
            com.bambufoodtruck.pos.domain.CashOutMethod.VES_PAGO_MOVIL.code ->
                "Pago Movil" to "Bs. ${String.format(java.util.Locale.US, "%.2f", movement.amountVES)}"
            else ->
                movement.paymentMethod to "$${String.format(java.util.Locale.US, "%.2f", movement.amountUSD)}"
        }
    }

    fun togglePrintReceipt(enabled: Boolean) {
        _uiState.update { it.copy(shouldPrintReceipt = enabled) }
    }

    fun toggleSendWhatsApp(enabled: Boolean) {
        _uiState.update { it.copy(shouldSendWhatsApp = enabled) }
    }

    fun updateCustomerPhone(phone: String) {
        _uiState.update { it.copy(customerPhone = phone) }
    }

    fun updateCustomerName(name: String) {
        _uiState.update { it.copy(customerName = name) }
    }

    fun updateDeliveryType(type: com.bambufoodtruck.pos.domain.DeliveryType) {
        _uiState.update { state ->
            when (type) {
                com.bambufoodtruck.pos.domain.DeliveryType.NONE -> state.copy(
                    deliveryType = type,
                    deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE,
                    deliveryFeeUSD = 0.0,
                    deliveryProviderName = "",
                    deliveryAddress = ""
                )

                com.bambufoodtruck.pos.domain.DeliveryType.IN_HOUSE_RIDER -> {
                    val defaultRider =
                        if (state.fixedDeliveryRiders.contains(state.deliveryProviderName)) {
                            state.deliveryProviderName
                        } else {
                            state.fixedDeliveryRiders.firstOrNull().orEmpty()
                        }
                    state.copy(
                        deliveryType = type,
                        deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.WEEKLY_ACCUMULATED,
                        deliveryProviderName = defaultRider
                    )
                }

                com.bambufoodtruck.pos.domain.DeliveryType.EXTERNAL_APP -> {
                    val externalApps = listOf("Yummy", "Ridery", "Yango", "PedidosYa")
                    val defaultApp = if (externalApps.any {
                            it.equals(
                                state.deliveryProviderName,
                                ignoreCase = true
                            )
                        }) {
                        state.deliveryProviderName
                    } else {
                        "Yummy"
                    }
                    state.copy(
                        deliveryType = type,
                        deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.COMPANY_PAYS,
                        deliveryProviderName = defaultApp
                    )
                }
            }
        }
    }

    fun updateDeliverySettlementMode(mode: com.bambufoodtruck.pos.domain.DeliverySettlementMode) {
        _uiState.update { state ->
            val adjustedFee =
                if (mode == com.bambufoodtruck.pos.domain.DeliverySettlementMode.CUSTOMER_PAYS_DIRECT) {
                    0.0
                } else {
                    state.deliveryFeeUSD
                }
            state.copy(
                deliverySettlementMode = mode,
                deliveryFeeUSD = adjustedFee
            )
        }
    }

    fun updateDeliveryFeeUSD(fee: Double) {
        _uiState.update { it.copy(deliveryFeeUSD = fee.coerceAtLeast(0.0)) }
    }

    fun updateDeliveryProviderName(name: String) {
        _uiState.update { it.copy(deliveryProviderName = name) }
    }

    fun updateDeliveryAddress(address: String) {
        _uiState.update { it.copy(deliveryAddress = address) }
    }

    fun onNewFixedRiderInputChanged(input: String) {
        _uiState.update { it.copy(newFixedRiderInput = input) }
    }

    fun addFixedDeliveryRider() {
        val state = _uiState.value
        val cleanName = state.newFixedRiderInput.trim().replace("|", "")
        if (cleanName.isBlank()) return

        val exists = state.fixedDeliveryRiders.any { it.equals(cleanName, ignoreCase = true) }
        val updatedList =
            if (exists) state.fixedDeliveryRiders else state.fixedDeliveryRiders + cleanName
        sharedPreferences.edit {
            putString("fixed_delivery_riders", updatedList.joinToString("|"))
        }
        _uiState.update {
            it.copy(
                fixedDeliveryRiders = updatedList,
                deliveryProviderName = cleanName,
                newFixedRiderInput = ""
            )
        }
    }

    fun removeFixedDeliveryRider(riderName: String) {
        val state = _uiState.value
        val updatedList =
            state.fixedDeliveryRiders.filterNot { it.equals(riderName, ignoreCase = true) }
        sharedPreferences.edit {
            putString("fixed_delivery_riders", updatedList.joinToString("|"))
        }
        _uiState.update {
            it.copy(
                fixedDeliveryRiders = updatedList,
                deliveryProviderName = if (it.deliveryProviderName.equals(
                        riderName,
                        ignoreCase = true
                    )
                ) {
                    updatedList.firstOrNull().orEmpty()
                } else {
                    it.deliveryProviderName
                }
            )
        }
    }

    fun onNewServiceStaffInputChanged(input: String) {
        _uiState.update { it.copy(newServiceStaffInput = input) }
    }

    fun addFixedServiceStaff() {
        val state = _uiState.value
        val cleanName = state.newServiceStaffInput.trim().replace("|", "")
        if (cleanName.isBlank()) return

        val exists = state.fixedServiceStaff.any { it.equals(cleanName, ignoreCase = true) }
        val updatedList =
            if (exists) state.fixedServiceStaff else state.fixedServiceStaff + cleanName
        sharedPreferences.edit {
            putString("fixed_service_staff", updatedList.joinToString("|"))
        }
        _uiState.update {
            it.copy(
                fixedServiceStaff = updatedList,
                defaultServiceStaffName = cleanName,
                newServiceStaffInput = "",
                cart = it.cart.map { item ->
                    if (item.isServiceItem && item.assignedStaffName.isBlank()) {
                        item.copy(assignedStaffName = cleanName)
                    } else item
                }
            )
        }
    }

    fun removeFixedServiceStaff(staffName: String) {
        val state = _uiState.value
        val updatedList =
            state.fixedServiceStaff.filterNot { it.equals(staffName, ignoreCase = true) }
        sharedPreferences.edit {
            putString("fixed_service_staff", updatedList.joinToString("|"))
        }
        _uiState.update {
            it.copy(
                fixedServiceStaff = updatedList,
                defaultServiceStaffName = if (it.defaultServiceStaffName.equals(
                        staffName,
                        ignoreCase = true
                    )
                ) {
                    updatedList.firstOrNull().orEmpty()
                } else {
                    it.defaultServiceStaffName
                }
            )
        }
    }

    fun assignStaffToCartItem(productId: String, variantId: String?, staffName: String) {
        _uiState.update { state ->
            state.copy(
                defaultServiceStaffName = staffName.ifBlank { state.defaultServiceStaffName },
                cart = state.cart.map { item ->
                    if (item.product.id == productId && item.variant?.id == variantId) {
                        item.copy(assignedStaffName = staffName)
                    } else item
                }
            )
        }
    }

    fun assignStaffToAllServicesInCart(staffName: String) {
        _uiState.update { state ->
            state.copy(
                defaultServiceStaffName = staffName,
                cart = state.cart.map { item ->
                    if (item.isServiceItem) item.copy(assignedStaffName = staffName) else item
                }
            )
        }
    }

    fun buildTipsWhatsAppReport(state: PosUiState, periodLabel: String): String {
        val modeLabel = if (state.tipDistributionMode == TipDistributionMode.SHARED_POOL) {
            "Compartida"
        } else {
            "Individual"
        }
        val countLabel = if (state.reportTipsCount == 1) "1 propina" else "${state.reportTipsCount} propinas"
        return buildString {
            appendLine("*REPORTE DE PROPINAS*")
            appendLine("*${state.businessName}*")
            appendLine("Periodo: $periodLabel")
            appendLine("Modalidad: $modeLabel")
            appendLine("Cantidad: $countLabel")
            appendLine("Total acumulado (equiv. USD): *$${String.format(java.util.Locale.US, "%.2f", state.reportTipsUSD)}*")
            appendLine()
            appendLine("*Desglose USD:*")
            appendLine("- Efectivo USD: $${String.format(java.util.Locale.US, "%.2f", state.reportTipsUsdCash)}")
            appendLine()
            appendLine("*Desglose Bolivares (Bs.):*")
            appendLine("- Efectivo Bs.: Bs. ${String.format(java.util.Locale.US, "%.2f", state.reportTipsVesCash)}")
            appendLine("- Pago Movil: Bs. ${String.format(java.util.Locale.US, "%.2f", state.reportTipsVesPagoMovil)}")
            appendLine("- Punto de Venta: Bs. ${String.format(java.util.Locale.US, "%.2f", state.reportTipsVesCard)}")
            appendLine("Subtotal Bs.: *Bs. ${String.format(java.util.Locale.US, "%.2f", state.reportTipsVesTotal)}* (equiv. $${String.format(java.util.Locale.US, "%.2f", state.reportTipsVesEquivUSD)})")
            if (state.tipDistributionMode == TipDistributionMode.INDIVIDUAL &&
                state.reportTipBreakdown.isNotEmpty()
            ) {
                appendLine()
                appendLine("*Desglose por Empleado:*")
                state.reportTipBreakdown.forEach { row ->
                    val rowCountLabel = if (row.count == 1) "1 propina" else "${row.count} propinas"
                    appendLine("- ${row.recipientLabel}: $${String.format(java.util.Locale.US, "%.2f", row.totalUSD)} ($rowCountLabel)")
                }
            }
        }.trim()
    }
    fun buildDailyCommissionsWhatsAppReport(state: PosUiState): String {
        return buildString {
            appendLine("*✂️ LIQUIDACIÓN DE SERVICIOS Y COMISIONES (HOY)*")
            appendLine("*${state.businessName}*")
            appendLine(
                "Facturado Servicios: *$${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.todayServicesRevenueUSD
                    )
                }*"
            )
            appendLine(
                "Total Comisiones: *$${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.todayTotalCommissionsUSD
                    )
                }*"
            )
            appendLine(
                "Neto Local: *$${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.todayNetAfterCommissionsUSD
                    )
                }*"
            )
            appendLine()
            state.todayStaffCommissionSummaries.forEach { s ->
                appendLine(
                    "• *${s.staffName}*: ${s.serviceCount} serv. — Generado: $${
                        String.format(
                            java.util.Locale.US,
                            "%.2f",
                            s.totalServicesRevenueUSD
                        )
                    } — *Comisión: $${
                        String.format(
                            java.util.Locale.US,
                            "%.2f",
                            s.totalCommissionUSD
                        )
                    }*"
                )
            }
        }.trim()
    }

    fun buildWeeklyDeliveryWhatsAppReport(state: PosUiState): String {
        val fixedList = state.weeklyDeliverySummaries.filter { it.isFixedRider }
        val appList = state.weeklyDeliverySummaries.filter { !it.isFixedRider }
        return buildString {
            appendLine("*🛵 REPORTE SEMANAL DE DELIVERY (Últimos 7 días)*")
            appendLine("*${state.businessName}*")
            appendLine(
                "Total envíos: *${state.weeklyTotalDeliveries}* | Recaudado envíos: *$${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.weeklyTotalDeliveryFeesUSD
                    )
                }*"
            )
            appendLine()
            if (fixedList.isNotEmpty()) {
                appendLine("*👤 Repartidores Fijos del Local (Liquidación):*")
                fixedList.forEach { r ->
                    appendLine(
                        "• *${r.providerName}*: ${r.deliveryCount} envío(s) — Envíos: *$${
                            String.format(
                                java.util.Locale.US,
                                "%.2f",
                                r.totalFeesUSD
                            )
                        }* (Pedidos: $${
                            String.format(
                                java.util.Locale.US,
                                "%.2f",
                                r.totalOrdersUSD
                            )
                        })"
                    )
                }
                appendLine()
            }
            if (appList.isNotEmpty()) {
                appendLine("*📱 Aplicaciones Externas:*")
                appList.forEach { a ->
                    appendLine(
                        "• *${a.providerName}*: ${a.deliveryCount} envío(s) — Envíos: $${
                            String.format(
                                java.util.Locale.US,
                                "%.2f",
                                a.totalFeesUSD
                            )
                        }"
                    )
                }
            }
        }.trim()
    }

    fun completeTransaction(
        onWhatsAppMessageReady: (String, String) -> Unit,
        onPrintReceiptReady: ((Order, Boolean) -> Unit)? = null
    ) {
        loadTodayOrders()
        loadTodayCashMovements()
        val state = _uiState.value
        if (!state.canCompleteCheckout) return

        val activeSnapshot = state.activeTechnicalProfile
        val newOrder = Order(
            totalUSD = state.totalUSD,
            exchangeRateVES = state.exchangeRateVES,
            paidUsdCash = state.paidUsdCash,
            paidVesCash = state.paidVesCash,
            paidVesCard = state.paidVesCard,
            paidVesPagoMovil = state.paidVesPagoMovil,
            customerName = state.customerName,
            customerPhone = state.customerPhone,
            deliveryType = state.deliveryType.code,
            deliverySettlementMode = if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                state.deliverySettlementMode.code
            } else {
                com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE.code
            },
            deliveryProviderName = if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                state.deliveryProviderName.trim()
            } else {
                ""
            },
            deliveryFeeUSD = state.activeDeliveryFeeUSD,
            deliveryAddress = if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                state.deliveryAddress.trim()
            } else {
                ""
            },
            profileType = if (activeSnapshot.isPresent) activeSnapshot.type.code else TechnicalProfileType.NONE.code,
            profileKey = activeSnapshot.buildProfileKey(state.customerPhone),
            profileSnapshotJson = activeSnapshot.toJson(),
            items = state.cart.map {
                OrderItem(
                    productId = it.product.id,
                    productName = it.displayName,
                    priceUSD = it.unitPriceUSD,
                    quantity = it.quantity,
                    variantId = it.variant?.id,
                    isService = it.isServiceItem,
                    staffName = if (it.isServiceItem) it.assignedStaffName.trim() else "",
                    commissionUSD = if (it.isServiceItem) it.totalCommissionUSD else 0.0
                )
            }
        )

        val hasSurplus = state.changeCents > 0L
        val effectiveChangeMode = if (hasSurplus) {
            state.changeResolutionMode
        } else {
            ChangeResolutionMode.RETURN_CHANGE
        }
        val receiptChangeMovements = if (effectiveChangeMode == ChangeResolutionMode.RETURN_CHANGE && hasSurplus) {
            buildChangeMovements(state, newOrder)
        } else {
            emptyList()
        }
        val internalSurplusOrTipMovement = if (hasSurplus && effectiveChangeMode != ChangeResolutionMode.RETURN_CHANGE) {
            buildSurplusOrTipMovement(state, newOrder, effectiveChangeMode)
        } else {
            null
        }
        val movementsToPersist = receiptChangeMovements + listOfNotNull(internalSurplusOrTipMovement)

// Solo Propina se informa al cliente; el sobrante de redondeo queda solo en Arqueo interno.
        val wasWaivedAsTip = effectiveChangeMode == ChangeResolutionMode.TIP && hasSurplus
        val shouldPrintNow = state.shouldPrintReceipt
        val waMessage = if (state.shouldSendWhatsApp && state.customerPhone.isNotBlank()) {
            buildWhatsAppReceiptText(state, receiptChangeMovements, wasWaivedAsTip)
        } else null
        val waPhone = state.customerPhone

        viewModelScope.launch {
            orderRepository.insertOrder(newOrder)
            if (movementsToPersist.isNotEmpty()) {
                cashMovementDao.insertAll(movementsToPersist)
            }

            if (activeSnapshot.isPresent) {
                upsertTechnicalProfileFromSnapshot(
                    snapshot = activeSnapshot,
                    ownerName = state.customerName,
                    ownerPhone = state.customerPhone,
                    existingProfileId = state.activeTechnicalProfileId
                )
            }

            // Descontar el inventario automáticamente solo para productos físicos (no servicios)
            state.cart.forEach { item ->
                if (!item.isServiceItem) {
                    if (item.variant != null) {
                        if (item.variant.trackStock) {
                            productRepository.reduceVariantStock(item.variant.id, item.quantity)
                        }
                    } else if (item.product.trackStock) {
                        productRepository.reduceStock(item.product.id, item.quantity)
                    }
                }
            }

            if (shouldPrintNow) {
                onPrintReceiptReady?.invoke(newOrder, wasWaivedAsTip)
            }
        }

        // Ajuste c): se elimina de Cuentas en Espera únicamente al concretarse el cobro
        val updatedHeldOrders = if (state.activeHeldOrderId != null) {
            state.heldOrders.filterNot { it.id == state.activeHeldOrderId }.also {
                persistHeldOrders(it)
            }
        } else {
            state.heldOrders
        }

        if (waMessage != null) {
            onWhatsAppMessageReady(waPhone, waMessage)
        }

        _uiState.update {
            it.copy(
                heldOrders = updatedHeldOrders,
                cart = emptyList(),
                activeHeldOrderId = null,
                activeTechnicalProfile = TechnicalProfileSnapshot(),
                activeTechnicalProfileId = null,
                holdFormLabel = "",
                holdFormNotes = "",
                isCheckoutDialogVisible = false,
                paidUsdCash = 0.0,
                paidVesCash = 0.0,
                paidVesCard = 0.0,
                paidVesPagoMovil = 0.0,
                isChangeWaived = false,
                changeResolutionMode = ChangeResolutionMode.RETURN_CHANGE,
                changeUsdCash = 0.0,
                changeVesCash = 0.0,
                changeVesPagoMovil = 0.0,
                selectedTipRecipientId = "",
                selectedTipRecipientName = "",
                selectedTipRecipientLabel = "",
                customerPhone = "",
                customerName = "",
                deliveryType = com.bambufoodtruck.pos.domain.DeliveryType.NONE,
                deliverySettlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.NONE,
                deliveryFeeUSD = 0.0,
                deliveryProviderName = "",
                deliveryAddress = "",
                newFixedRiderInput = ""
            )
        }
    }

    fun printOrderTicket(
        context: android.content.Context,
        order: Order,
        changeWaived: Boolean = false
    ) {
        val state = _uiState.value
        val dateFormat = java.text.SimpleDateFormat("dd/MM/yy hh:mm a", java.util.Locale.US)
        val formattedDate = dateFormat.format(java.util.Date(order.timestamp))

        val lineItems = order.items.map { item ->
            val catalogProduct = state.products.firstOrNull { it.id == item.productId }
            val isWeight = (catalogProduct?.isSoldByWeight == true ||
                    catalogProduct?.unitOfMeasure.equals("Kg", ignoreCase = true)) ||
                    (item.quantity % 1.0 != 0.0)
            com.bambufoodtruck.pos.core.PrintLineItem(
                name = item.productName,
                quantity = item.quantity,
                unitPriceUSD = item.priceUSD,
                subtotalUSD = item.priceUSD * item.quantity,
                isWeightItem = isWeight
            )
        }

        val payments = mutableListOf<Pair<String, String>>()
        if (order.paidUsdCash > 0.0) {
            payments.add(
                "Efectivo USD" to "$${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidUsdCash
                    )
                }"
            )
        }
        if (order.paidVesCash > 0.0) {
            payments.add(
                "Efectivo Bs." to "Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesCash
                    )
                }"
            )
        }
        if (order.paidVesCard > 0.0) {
            payments.add(
                "Punto de Venta" to "Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesCard
                    )
                }"
            )
        }
        if (order.paidVesPagoMovil > 0.0) {
            payments.add(
                "Pago Movil" to "Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesPagoMovil
                    )
                }"
            )
        }

        viewModelScope.launch {
            val orderMovements = cashMovementDao
                .getMovementsByOrderId(order.id)
                .filter { !it.isCancelled }
            val storedChange = orderMovements.filter {
                it.type.equals(com.bambufoodtruck.pos.domain.CashMovementType.CHANGE.code, ignoreCase = true)
            }
            val storedTipUSD = orderMovements
                .filter { it.type.equals(ExtraCashMovementTypes.TIP, ignoreCase = true) }
                .sumOf { it.amountUSD }
            val changeLinesList = when {
                storedChange.isNotEmpty() -> storedChange.map { formatChangeMovementPair(it) }
                changeWaived -> listOf("Sin vuelto" to "Propina")
                else -> emptyList()
            }
            val snapshot = TechnicalProfileSnapshot.fromJson(
                order.profileType,
                order.profileSnapshotJson
            )
            val includeVet = state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.VET_CLINIC)

            val payload = com.bambufoodtruck.pos.core.TicketPrintPayload(
                businessName = state.businessName,
                taxId = state.businessTaxId,
                phone = state.businessPhone,
                instagram = state.businessInstagram,
                address = state.businessAddress,
                orderShortId = order.id.take(4),
                formattedDate = formattedDate,
                customerName = order.customerName,
                items = lineItems,
                paymentLines = payments,
                totalUSD = order.totalUSD,
                exchangeRateVES = order.exchangeRateVES,
                totalVES = order.totalUSD * order.exchangeRateVES,
                isCancelled = order.isCancelled,
                paperWidthMm = state.printerPaperWidthMm,
                deliveryType = order.deliveryType,
                deliverySettlementMode = order.deliverySettlementMode,
                deliveryProviderName = order.deliveryProviderName,
                deliveryFeeUSD = order.deliveryFeeUSD,
                deliveryAddress = order.deliveryAddress,
                technicalProfileLines = snapshot.toTicketLines(includeVetClinic = includeVet),
                footerReminderLines = snapshot.toTicketReminderLines(includeVetClinic = includeVet),
                changeLines = changeLinesList,
                tipUSD = storedTipUSD
            )

            val targetAddress = state.printerAddress
            if (targetAddress.isBlank() || targetAddress == com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS) {
                val preview =
                    com.bambufoodtruck.pos.core.ThermalPrinterHelper.buildTicketPreviewText(payload)
                _uiState.update { it.copy(simulatedTicketText = preview) }
                return@launch
            }

            val result = com.bambufoodtruck.pos.core.ThermalPrinterHelper.printTicket(
                context = context,
                printerAddress = targetAddress,
                payload = payload
            )
            result.onSuccess {
                android.widget.Toast.makeText(
                    context,
                    "Ticket #${order.id.take(4).uppercase()} impreso",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    err.message ?: "Error al imprimir ticket",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun printTestTicket(context: android.content.Context) {
        val state = _uiState.value
        val activeAddress =
            if (state.isSettingsDialogVisible) state.editPrinterAddress else state.printerAddress
        val activeWidth =
            if (state.isSettingsDialogVisible) state.editPrinterPaperWidthMm else state.printerPaperWidthMm
        val activeName =
            if (state.isSettingsDialogVisible) state.editBusinessName else state.businessName
        val activeTax =
            if (state.isSettingsDialogVisible) state.editBusinessTaxId else state.businessTaxId

        val samplePayload = com.bambufoodtruck.pos.core.ThermalPrinterHelper.buildSampleTestPayload(
            businessName = activeName,
            taxId = activeTax,
            paperWidthMm = activeWidth
        )

        if (activeAddress.isBlank() || activeAddress == com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS) {
            val preview = com.bambufoodtruck.pos.core.ThermalPrinterHelper.buildTicketPreviewText(
                samplePayload
            )
            _uiState.update { it.copy(simulatedTicketText = preview) }
            return
        }

        viewModelScope.launch {
            val result = com.bambufoodtruck.pos.core.ThermalPrinterHelper.printTicket(
                context = context,
                printerAddress = activeAddress,
                payload = samplePayload
            )
            result.onSuccess {
                android.widget.Toast.makeText(
                    context,
                    "✅ Ticket de prueba impreso (${activeWidth}mm)",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    "⚠️ ${err.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun formatReceiptQuantity(quantity: Double, isWeight: Boolean = false): String {
        return if (isWeight || quantity % 1.0 != 0.0) {
            "${String.format(java.util.Locale.US, "%.3f", quantity)} Kg"
        } else {
            "x${quantity.toInt()}"
        }
    }

    fun buildOrderReceiptText(order: Order): String {
        val state = _uiState.value
        val dateFormat =
            java.text.SimpleDateFormat("dd/MM/yyyy hh:mm a", java.util.Locale.getDefault())
        val formattedDate = dateFormat.format(java.util.Date(order.timestamp))
        val includeVet = state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.VET_CLINIC)
        val snapshot =
            TechnicalProfileSnapshot.fromJson(order.profileType, order.profileSnapshotJson)
        val profileLines = snapshot.toTicketLines(includeVetClinic = includeVet)
        val reminderLines = snapshot.toTicketReminderLines(includeVetClinic = includeVet)
        val totalVES = order.totalUSD * order.exchangeRateVES

        return buildString {
            appendLine(state.businessName)
            appendLine("RIF: ${state.businessTaxId}")
            appendLine(state.businessAddress)
            appendLine("------------------------------")
            appendLine("TICKET #${order.id.take(4).uppercase()}")
            appendLine("Fecha: $formattedDate")
            if (order.customerName.isNotBlank()) appendLine("Cliente: ${order.customerName}")
            if (profileLines.isNotEmpty()) {
                appendLine("------------------------------")
                profileLines.forEach { appendLine(it) }
            }
            appendLine("------------------------------")
            if (order.items.isEmpty()) {
                appendLine("• Sin detalle registrado")
            } else {
                order.items.forEach { item ->
                    val qtyLabel = formatReceiptQuantity(item.quantity)
                    appendLine(
                        "• ${item.productName} $qtyLabel - $${
                            String.format(
                                java.util.Locale.US,
                                "%.2f",
                                item.priceUSD * item.quantity
                            )
                        }"
                    )
                }
            }
            appendLine("------------------------------")
            appendLine("Total USD: $${String.format(java.util.Locale.US, "%.2f", order.totalUSD)}")
            appendLine(
                "Total VES: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        totalVES
                    )
                } (Tasa: ${order.exchangeRateVES})"
            )
            if (order.paidUsdCash > 0) appendLine(
                "Efectivo USD: $${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidUsdCash
                    )
                }"
            )
            if (order.paidVesCash > 0) appendLine(
                "Efectivo Bs.: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesCash
                    )
                }"
            )
            if (order.paidVesCard > 0) appendLine(
                "Punto de Venta: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesCard
                    )
                }"
            )
            if (order.paidVesPagoMovil > 0) appendLine(
                "Pago Móvil: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        order.paidVesPagoMovil
                    )
                }"
            )
            appendLine("------------------------------")
            append("¡Gracias por su compra!")
            if (reminderLines.isNotEmpty()) {
                appendLine()
                appendLine("------------------------------")
                append(reminderLines.joinToString("\n"))
            }
        }
    }

    private fun buildWhatsAppReceiptText(
        state: PosUiState,
        changeMovements: List<com.bambufoodtruck.pos.data.local.CashMovementEntity> = emptyList(),
        changeWaived: Boolean = false
    ): String {
        val includeVet = state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.VET_CLINIC)
        val profileBlock =
            state.activeTechnicalProfile.toWhatsAppBlock(includeVetClinic = includeVet)
        val reminderLine =
            state.activeTechnicalProfile.toWhatsAppReminderLine(includeVetClinic = includeVet)

        return buildString {
            appendLine("*¡Gracias por tu compra en ${state.businessName}!*")
            appendLine()
            appendLine("*Resumen de la Orden:*")
            state.cart.forEach { item ->
                val qtyLabel = formatReceiptQuantity(item.quantity, item.isWeightItem)
                appendLine(
                    "• ${item.displayName} $qtyLabel - $${
                        String.format(
                            java.util.Locale.US,
                            "%.2f",
                            item.subtotalUSD
                        )
                    }"
                )
            }
            if (profileBlock.isNotBlank()) {
                appendLine()
                appendLine(profileBlock)
            }
            if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                val feeText = when {
                    state.deliverySettlementMode == com.bambufoodtruck.pos.domain.DeliverySettlementMode.CUSTOMER_PAYS_DIRECT ->
                        "Paga el cliente directo al delivery ($0.00 en factura)"

                    state.activeDeliveryFeeUSD > 0.0 ->
                        "$${String.format(java.util.Locale.US, "%.2f", state.activeDeliveryFeeUSD)}"

                    else -> "GRATIS ($0.00)"
                }
                appendLine()
                appendLine("*🛵 Servicio Delivery:* $feeText")
                if (state.deliveryProviderName.isNotBlank()) {
                    val role =
                        if (state.deliveryType == com.bambufoodtruck.pos.domain.DeliveryType.IN_HOUSE_RIDER) "Repartidor" else "Plataforma"
                    appendLine("• $role: ${state.deliveryProviderName}")
                }
                if (state.deliveryAddress.isNotBlank()) {
                    appendLine("• Dirección: ${state.deliveryAddress}")
                }
            }
            appendLine()
            appendLine(
                "*Total Pagado:* $${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.totalUSD
                    )
                } / Bs. ${String.format(java.util.Locale.US, "%.2f", state.totalVES)}"
            )
            appendLine()
            appendLine("*Desglose de Pago:*")
            if (state.paidUsdCash > 0) appendLine(
                "• Efectivo USD: $${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.paidUsdCash
                    )
                }"
            )
            if (state.paidVesCash > 0) appendLine(
                "• Efectivo Bs.: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.paidVesCash
                    )
                }"
            )
            if (state.paidVesCard > 0) appendLine(
                "• Punto de Venta: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.paidVesCard
                    )
                }"
            )
            if (state.paidVesPagoMovil > 0) appendLine(
                "• Pago Móvil: Bs. ${
                    String.format(
                        java.util.Locale.US,
                        "%.2f",
                        state.paidVesPagoMovil
                    )
                }"
            )
            if (changeMovements.isNotEmpty()) {
                appendLine()
                appendLine("*Vuelto Entregado:*")
                changeMovements.forEach { m ->
                    val (label, amountStr) = formatChangeMovementPair(m)
                    appendLine("- $label: $amountStr")
                }
            } else if (changeWaived && state.changeUSD > 0.00) {
                appendLine()
                appendLine("*Vuelto:* Propina ($${String.format(java.util.Locale.US, "%.2f", state.changeUSD)})")
            }
            appendLine()
            appendLine("¡Escanea nuestro QR en caja para acumular puntos de fidelidad!")
            if (state.businessInstagram.isNotBlank()) {
                appendLine()
                append("_Sigue nuestras promociones en Instagram: ${state.businessInstagram}_")
            }
            if (reminderLine.isNotBlank()) {
                appendLine()
                appendLine()
                append(reminderLine)
            }
        }.trimEnd()
    }
}
