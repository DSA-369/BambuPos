package com.bambufoodtruck.pos.presentation.pos

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.bambufoodtruck.pos.R
import com.bambufoodtruck.pos.domain.Product
import java.net.URLEncoder
import java.util.Locale

@Composable
fun PosScreen(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    LaunchedEffect(Unit) {
        val fingerprint = com.bambufoodtruck.pos.domain.LicenseManager.getDeviceFingerprint(context)
        viewModel.registerDeviceFingerprint(fingerprint)
    }

    val filteredProducts = state.products.filter { product ->
        val q = state.searchQuery.trim()
        q.isEmpty() ||
                product.name.contains(q, ignoreCase = true) ||
                product.category.contains(q, ignoreCase = true) ||
                (product.barcode?.contains(q, ignoreCase = true) == true) ||
                product.variants.any { v ->
                    v.name.contains(q, ignoreCase = true) ||
                            (v.sku?.contains(q, ignoreCase = true) == true)
                }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Encabezado Superior Global
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BusinessLogoImage(
                    logoUriString = state.logoUri,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = state.businessName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    val editionBadge = if (state.licenseInfo.isMaster) {
                        "${state.activeEdition.badgeIcon} ${state.activeEdition.displayName} • 🔑 MASTER"
                    } else {
                        "${state.activeEdition.badgeIcon} ${state.activeEdition.displayName}"
                    }
                    Text(
                        text = editionBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val isCurrentlyDark = when (state.themeMode) {
                com.bambufoodtruck.pos.ui.theme.ThemeMode.DARK -> true
                com.bambufoodtruck.pos.ui.theme.ThemeMode.LIGHT -> false
                com.bambufoodtruck.pos.ui.theme.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.toggleDarkMode(isCurrentlyDark) }) {
                    Text(
                        text = if (isCurrentlyDark) "☀️" else "🌙",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(onClick = { viewModel.openPasswordDialog() }) {
                    Text("⚙️", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Button(onClick = { viewModel.openReportDialog() }) {
                    Text("Arqueo de Caja")
                }
            }
        }

        // Aviso preventivo de Licencia, Gracia o Bloqueo Suave
        if (!state.licenseInfo.isMaster) {
            val lic = state.licenseInfo
            val bannerText: String? = when {
                lic.clockTampered -> "⚠️ Fecha del dispositivo alterada. Restaura el reloj real del sistema."
                lic.status == com.bambufoodtruck.pos.domain.LicenseStatus.SOFT_LOCKED ->
                    "🔒 Licencia vencida (${lic.formattedExpiration}). Solo consulta activa: ingresa tu clave en ⚙️ Ajustes."
                lic.status == com.bambufoodtruck.pos.domain.LicenseStatus.GRACE_PERIOD ->
                    "⏳ Período de gracia activo (${lic.graceDaysLeft} día(s) restante(s)). Renueva en ⚙️ Ajustes."
                lic.status == com.bambufoodtruck.pos.domain.LicenseStatus.EXPIRING_SOON ->
                    "🔔 Tu ${lic.plan.displayName} vence en ${lic.daysRemaining} día(s) (${lic.formattedExpiration})."
                else -> null
            }

            if (bannerText != null) {
                val isCritical = lic.clockTampered ||
                        lic.status == com.bambufoodtruck.pos.domain.LicenseStatus.SOFT_LOCKED
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCritical) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clickable { viewModel.openPasswordDialog() }
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCritical) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (isPortrait) {
            // Distribución Adaptativa en Modo Vertical (Portrait)
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxWidth()
            ) {
                CatalogSection(
                    searchQuery = state.searchQuery,
                    onSearchChange = { viewModel.onSearchQueryChanged(it) },
                    onBarcodeSubmitted = { code ->
                        viewModel.processScannedBarcode(code) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenCameraScanner = { viewModel.openScannerDialog() },
                    products = filteredProducts,
                    onAddToCart = { viewModel.addToCart(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxWidth()
            ) {
                OrderSection(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Distribución Adaptativa en Modo Horizontal (Landscape)
            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                CatalogSection(
                    searchQuery = state.searchQuery,
                    onSearchChange = { viewModel.onSearchQueryChanged(it) },
                    onBarcodeSubmitted = { code ->
                        viewModel.processScannedBarcode(code) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenCameraScanner = { viewModel.openScannerDialog() },
                    products = filteredProducts,
                    onAddToCart = { viewModel.addToCart(it) },
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                )

                Spacer(modifier = Modifier.width(16.dp))

                OrderSection(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                )
            }
        }
    }

    if (state.isCheckoutDialogVisible) {
        CheckoutDialog(
            state = state,
            onDismiss = { viewModel.closeCheckoutDialog() },
            onUsdCashChanged = { viewModel.updatePaidUsdCash(it) },
            onVesCashChanged = { viewModel.updatePaidVesCash(it) },
            onVesCardChanged = { viewModel.updatePaidVesCard(it) },
            onVesPagoMovilChanged = { viewModel.updatePaidVesPagoMovil(it) },
            onAutoFillVesCash = { viewModel.autoFillRemainingVesCash() },
            onAutoFillVesCard = { viewModel.autoFillRemainingVesCard() },
            onAutoFillVesPagoMovil = { viewModel.autoFillRemainingVesPagoMovil() },
            onTogglePrint = { viewModel.togglePrintReceipt(it) },
            onToggleWhatsApp = { viewModel.toggleSendWhatsApp(it) },
            onPhoneChanged = { viewModel.updateCustomerPhone(it) },
            onNameChanged = { viewModel.updateCustomerName(it) },
            onDeliveryTypeChanged = { viewModel.updateDeliveryType(it) },
            onDeliverySettlementModeChanged = { viewModel.updateDeliverySettlementMode(it) },
            onDeliveryFeeChanged = { viewModel.updateDeliveryFeeUSD(it) },
            onDeliveryProviderChanged = { viewModel.updateDeliveryProviderName(it) },
            onDeliveryAddressChanged = { viewModel.updateDeliveryAddress(it) },
            onNewFixedRiderInputChanged = { viewModel.onNewFixedRiderInputChanged(it) },
            onAddFixedRider = { viewModel.addFixedDeliveryRider() },
            onRemoveFixedRider = { viewModel.removeFixedDeliveryRider(it) },
            onConfirmPayment = {
                viewModel.completeTransaction(
                    onWhatsAppMessageReady = { phone, message ->
                        val cleanPhone = phone.replace("+", "").replace(" ", "").trim()
                        val encodedMsg = URLEncoder.encode(message, "UTF-8")
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            "whatsapp://send?phone=$cleanPhone&text=$encodedMsg".toUri()
                        )

                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "WhatsApp no está instalado en este dispositivo. Orden cobrada con éxito.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onPrintReceiptReady = { order ->
                        viewModel.printOrderTicket(context, order)
                    }
                )
            }
        )
    }

    if (state.isReportDialogVisible) {
        SalesReportDialog(
            state = state,
            onDismiss = { viewModel.closeReportDialog() },
            onSearchQueryChanged = { viewModel.onOrderSearchQueryChanged(it) },
            onSelectOrder = { viewModel.selectOrderForDetail(it) },
            onShareWeeklyDeliveryReport = {
                val reportMsg = viewModel.buildWeeklyDeliveryWhatsAppReport(state)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Liquidacion Semanal Delivery")
                    putExtra(Intent.EXTRA_TEXT, reportMsg)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartir Liquidación Delivery"))
            }
        )
    }

    if (state.isPasswordDialogVisible) {
        PasswordAuthDialog(
            state = state,
            onDismiss = { viewModel.closePasswordDialog() },
            onPasswordChanged = { viewModel.onPasswordInputChanged(it) },
            onConfirm = { viewModel.verifyPasswordAndOpenSettings() }
        )
    }

    if (state.isSettingsDialogVisible) {
        BusinessSettingsDialog(
            state = state,
            onDismiss = { viewModel.closeSettingsDialog() },
            onNameChanged = { viewModel.updateEditBusinessName(it) },
            onTaxIdChanged = { viewModel.updateEditBusinessTaxId(it) },
            onPhoneChanged = { viewModel.updateEditBusinessPhone(it) },
            onInstagramChanged = { viewModel.updateEditBusinessInstagram(it) },
            onAddressChanged = { viewModel.updateEditBusinessAddress(it) },
            onPasswordChanged = { viewModel.updateEditAdminPassword(it) },
            onLogoSelected = { viewModel.updateEditLogoUri(it) },
            onThemeModeChanged = { viewModel.updateEditThemeMode(it) },
            onBrandPaletteChanged = { viewModel.updateEditBrandPalette(it) },
            onVerticalEditionChanged = { viewModel.updateEditVerticalEdition(it) },
            onToggleContractModule = { viewModel.toggleEditContractModule(it) },
            onLicenseInputKeyChanged = { viewModel.onLicenseInputKeyChanged(it) },
            onActivateLicenseKey = { viewModel.activateLicenseKey() },
            onMasterDevPinChanged = { viewModel.onMasterDeveloperKeyChanged(it) },
            onGenLicenseEditionChanged = { viewModel.updateGenLicenseEdition(it) },
            onGenLicensePlanChanged = { viewModel.updateGenLicensePlan(it) },
            onGenLicenseTaxIdChanged = { viewModel.updateGenLicenseTaxId(it) },
            onGenLicenseDeviceIdChanged = { viewModel.updateGenLicenseDeviceId(it) },
            onGenerateMasterLicense = { viewModel.generateMasterLicenseKey() },
            onPrinterSelected = { addr, name -> viewModel.updateEditPrinter(addr, name) },
            onPrinterPaperWidthChanged = { viewModel.updateEditPrinterPaperWidth(it) },
            onPrintTestTicket = { viewModel.printTestTicket(context) },
            onOpenInventory = { viewModel.openInventoryDialog() },
            onOpenHistory = { viewModel.openHistoryDialog() },
            onRestoreBackupBundle = { bundle ->
                bundle.businessConfig?.let { cfg ->
                    viewModel.restoreBusinessConfigFromBackup(cfg)
                }
                if (bundle.csvContent.isNotBlank()) {
                    viewModel.importProductsFromCsv(
                        csvContent = bundle.csvContent,
                        imageUriMap = bundle.imageUriMap
                    ) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(context, "✅ Configuración del comercio restaurada", Toast.LENGTH_LONG).show()
                }
            },
            onSave = { viewModel.saveBusinessSettings() }
        )
    }

    if (state.isHistoryDialogVisible) {
        OrderHistoryDialog(
            state = state,
            onDismiss = { viewModel.closeHistoryDialog() },
            onSearchQueryChanged = { viewModel.onOrderSearchQueryChanged(it) },
            onSelectOrder = { viewModel.selectOrderForDetail(it) },
            onRequestCancel = { viewModel.requestCancelOrder(it) }
        )
    }

    if (state.orderToCancel != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCancelConfirmation() },
            title = { Text("⚠️ Confirmar Anulación") },
            text = { Text("¿Estás seguro de anular la orden #${state.orderToCancel?.id?.take(4)}? Se descontará del dinero recaudado en caja.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmCancelOrder() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Anular Venta")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissCancelConfirmation() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (state.isInventoryDialogVisible) {
        val importCsvLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                kotlin.concurrent.thread {
                    try {
                        val bundle = com.bambufoodtruck.pos.core.BackupHelper.readBackupFromUri(context, uri)
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            bundle.businessConfig?.let { cfg ->
                                viewModel.restoreBusinessConfigFromBackup(cfg)
                            }
                            viewModel.importProductsFromCsv(
                                csvContent = bundle.csvContent,
                                imageUriMap = bundle.imageUriMap
                            ) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    } catch (e: Exception) {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            Toast.makeText(context, "⚠️ ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

        InventoryManagementDialog(
            state = state,
            onDismiss = { viewModel.closeInventoryDialog() },
            onAddProduct = { viewModel.openProductForm(null) },
            onEditProduct = { viewModel.openProductForm(it) },
            onDeleteProduct = { viewModel.deleteProduct(it) },
            onImportCsv = {
                importCsvLauncher.launch(
                    arrayOf(
                        "text/csv",
                        "text/comma-separated-values",
                        "application/csv",
                        "text/plain",
                        "application/zip",
                        "application/x-zip-compressed"
                    )
                )
            },
            onExportCsvBackup = {
                com.bambufoodtruck.pos.core.InventoryExportHelper.exportAndShareCsvBackup(
                    context = context,
                    csvContent = viewModel.buildInventoryReportCsvText()
                )
            },
            onDownloadTemplate = {
                com.bambufoodtruck.pos.core.InventoryExportHelper.exportAndShareCsvTemplate(
                    context = context,
                    csvContent = viewModel.buildCsvTemplateText()
                )
            },
            onDownloadReport = {
                com.bambufoodtruck.pos.core.InventoryExportHelper.exportAndOpenInventoryPdf(
                    context = context,
                    businessName = state.businessName,
                    businessTaxId = state.businessTaxId,
                    products = state.products,
                    totalCostUSD = state.totalInventoryCostUSD,
                    totalRetailUSD = state.totalInventoryRetailUSD,
                    logoUriString = state.logoUri
                )
            }
        )
    }

    if (state.isProductFormDialogVisible) {
        ProductFormDialog(
            state = state,
            onDismiss = { viewModel.closeProductForm() },
            onNameChanged = { viewModel.onProductFormNameChanged(it) },
            onUnitChanged = { viewModel.onProductFormUnitChanged(it) },
            onUnitCostChanged = { viewModel.onProductFormUnitCostChanged(it) },
            onTotalCostChanged = { viewModel.onProductFormTotalCostChanged(it) },
            onPriceChanged = { viewModel.onProductFormPriceChanged(it) },
            onMarginChanged = { viewModel.onProductFormMarginChanged(it) },
            onCategoryChanged = { viewModel.onProductFormCategoryChanged(it) },
            onSkuChanged = { viewModel.onProductFormSkuChanged(it) },
            onStockChanged = { viewModel.onProductFormStockChanged(it) },
            onTrackStockChanged = { viewModel.onProductFormTrackStockChanged(it) },
            onImageChanged = { viewModel.onProductFormImageChanged(it) },
            onLocationChanged = { viewModel.onProductFormLocationChanged(it) },
            onMinStockChanged = { viewModel.onProductFormMinStockChanged(it) },
            onHasExpirationChanged = { viewModel.onProductFormHasExpirationChanged(it) },
            onExpirationChanged = { viewModel.onProductFormExpirationChanged(it) },
            onDescriptionChanged = { viewModel.onProductFormDescriptionChanged(it) },
            onPaymentStatusChanged = { viewModel.onProductFormPaymentStatusChanged(it) },
            onSupplierChanged = { viewModel.onProductFormSupplierChanged(it) },
            onCreditDaysChanged = { viewModel.onProductFormCreditDaysChanged(it) },
            onAddVariant = { viewModel.onAddVariantFormRow() },
            onRemoveVariant = { viewModel.onRemoveVariantFormRow(it) },
            onVariantNameChanged = { id, name -> viewModel.onVariantNameChanged(id, name) },
            onVariantSkuChanged = { id, sku -> viewModel.onVariantSkuChanged(id, sku) },
            onVariantUnitCostChanged = { id, cost -> viewModel.onVariantUnitCostChanged(id, cost) },
            onVariantPriceChanged = { id, price -> viewModel.onVariantPriceChanged(id, price) },
            onVariantTrackStockChanged = { id, track -> viewModel.onVariantTrackStockChanged(id, track) },
            onVariantStockChanged = { id, stock -> viewModel.onVariantStockChanged(id, stock) },
            onSave = { viewModel.saveProduct() }
        )
    }

    if (state.productForVariantSelection != null) {
        VariantSelectionDialog(
            product = state.productForVariantSelection!!,
            cart = state.cart,
            onDismiss = { viewModel.dismissVariantSelection() },
            onSelectVariant = { variant ->
                viewModel.addToCart(state.productForVariantSelection!!, variant)
            }
        )
    }

    if (state.productForWeightCalculation != null) {
        WeightCalculatorDialog(
            product = state.productForWeightCalculation!!,
            exchangeRateVES = state.exchangeRateVES,
            onDismiss = { viewModel.dismissWeightCalculation() },
            onConfirmWeight = { weightKg ->
                viewModel.addWeightedProductToCart(state.productForWeightCalculation!!, weightKg)
            }
        )
    }

    if (state.isScannerDialogVisible) {
        BarcodeScannerDialog(
            onDismiss = { viewModel.closeScannerDialog() },
            onBarcodeScanned = { code ->
                viewModel.processScannedBarcode(code) { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Modal Global de Detalle de Orden
    if (state.selectedOrderForDetail != null) {
        OrderDetailDialog(
            order = state.selectedOrderForDetail!!,
            onDismiss = { viewModel.selectOrderForDetail(null) },
            onReprintTicket = { selectedOrder ->
                viewModel.printOrderTicket(context, selectedOrder)
            }
        )
    }

    // Modal Simulador / Vista Previa de Ticket Térmico (58mm / 80mm)
    if (state.simulatedTicketText != null) {
        ThermalTicketSimulatorDialog(
            ticketText = state.simulatedTicketText!!,
            paperWidthMm = if (state.isSettingsDialogVisible) state.editPrinterPaperWidthMm else state.printerPaperWidthMm,
            onDismiss = { viewModel.dismissSimulatedTicket() }
        )
    }
}

@Composable
fun CatalogSection(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBarcodeSubmitted: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    products: List<Product>,
    onAddToCart: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { rawInput ->
                if (rawInput.endsWith("\n") || rawInput.endsWith("\r")) {
                    onBarcodeSubmitted(rawInput.trim())
                } else {
                    onSearchChange(rawInput)
                }
            },
            label = { Text("Buscar producto, categoría o SKU...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { onBarcodeSubmitted(searchQuery) }
            ),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Text("✕")
                        }
                    }
                    IconButton(onClick = onOpenCameraScanner) {
                        Text("📷", style = MaterialTheme.typography.titleMedium)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        onBarcodeSubmitted(searchQuery)
                        true
                    } else {
                        false
                    }
                }
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 130.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(products) { product ->
                ProductCard(
                    product = product,
                    onClick = { onAddToCart(product) }
                )
            }
        }
    }
}

@Composable
fun OrderSection(
    state: PosUiState,
    viewModel: PosViewModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.imePadding()
    ) {
        // 1. Tarjeta Contenedora de la Orden (Ocupa el mayor espacio disponible)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                Text(
                    text = "Orden Actual 🛒",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (state.cart.isEmpty()) {
                    Text(
                        text = "Carrito vacío",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(state.cart) { item ->
                            CartItemRow(
                                item = item,
                                onIncrease = { viewModel.addToCart(item.product, item.variant) },
                                onDecrease = { viewModel.decreaseQuantity(item.product.id, item.variant?.id) },
                                onRemove = { viewModel.removeFromCart(item.product.id, item.variant?.id) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Tasa de Cambio y Botones Alineados al Extremo Inferior Derecho (Ancho ~60%)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            PaymentAmountTextField(
                amount = state.exchangeRateVES,
                onAmountChanged = { newRate ->
                    if (newRate > 0.0) {
                        viewModel.updateExchangeRate(newRate)
                    }
                },
                label = "Tasa de Cambio (Bs./USD)",
                modifier = Modifier.fillMaxWidth(0.60f)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Total USD: $${String.format(Locale.US, "%.2f", state.totalUSD)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Total VES: Bs. ${String.format(Locale.US, "%.2f", state.totalVES)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(0.60f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.clearCart() },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    enabled = state.cart.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Limpiar", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = { viewModel.openCheckoutDialog() },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    enabled = state.cart.isNotEmpty() && !state.isPosSoftLocked
                ) {
                    Text(
                        text = if (state.isPosSoftLocked) "🔒 Vencida" else "Cobrar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SalesReportDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectOrder: (com.bambufoodtruck.pos.domain.Order?) -> Unit,
    onShareWeeklyDeliveryReport: () -> Unit = {}
) {
    val cleanQuery = state.orderSearchQuery.trim().removePrefix("#")
    val filteredOrders = remember(state.todayOrders, cleanQuery) {
        if (cleanQuery.isBlank()) {
            state.todayOrders
        } else {
            state.todayOrders.filter { order ->
                order.id.contains(cleanQuery, ignoreCase = true) ||
                        order.customerName.contains(cleanQuery, ignoreCase = true) ||
                        order.items.any { it.productName.contains(cleanQuery, ignoreCase = true) }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arqueo y Cierre de Caja (Día)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Ventas Totales: ${state.todayOrders.size} órdenes", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "RECAUDADO: $${String.format(Locale.US, "%.2f", state.todayTotalUSD)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Desglose por Formas de Pago:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))

                Text("• Efectivo ($ USD): $${String.format(Locale.US, "%.2f", state.todayUsdCash)}")
                Text("• Efectivo (Bs. VES): Bs. ${String.format(Locale.US, "%.2f", state.todayVesCash)}")
                Text("• Punto de Venta: Bs. ${String.format(Locale.US, "%.2f", state.todayVesCard)}")
                Text("• Pago Móvil: Bs. ${String.format(Locale.US, "%.2f", state.todayVesPagoMovil)}")
                if (state.todayDeliveryCount > 0) {
                    Text(
                        text = "• Deliverys Hoy: ${state.todayDeliveryCount} envío(s) — Envíos en factura: $${String.format(Locale.US, "%.2f", state.todayDeliveryFeesUSD)} (${state.todayImmediateDeliveryCount} inmediato/app)",
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Tarjeta de Liquidación Semanal (Solo Repartidores Fijos Acumulados en últimos 7 días)
                if (state.weeklyTotalDeliveries > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "🛵 Liquidación Semanal Repartidores (7d)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                TextButton(onClick = onShareWeeklyDeliveryReport) {
                                    Text("📤 Compartir", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                text = "Acumulado por pagar: ${state.weeklyTotalDeliveries} envío(s) • $${String.format(Locale.US, "%.2f", state.weeklyTotalDeliveryFeesUSD)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            state.weeklyDeliverySummaries.forEach { rider ->
                                val feeBs = rider.totalFeesUSD * state.exchangeRateVES
                                Text(
                                    text = "👤 ${rider.providerName}: ${rider.deliveryCount} envío(s) → $${String.format(Locale.US, "%.2f", rider.totalFeesUSD)} (Bs. ${String.format(Locale.US, "%.2f", feeBs)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                OutlinedTextField(
                    value = state.orderSearchQuery,
                    onValueChange = onSearchQueryChanged,
                    label = { Text("Buscar por #código, cliente o producto...") },
                    singleLine = true,
                    trailingIcon = if (state.orderSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Text("✕")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Últimas Ventas Registradas (Toca para ver detalle):", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))

                if (state.todayOrders.isEmpty()) {
                    Text("No hay ventas registradas el día de hoy.", style = MaterialTheme.typography.bodySmall)
                } else if (filteredOrders.isEmpty()) {
                    Text(
                        text = "No se encontraron órdenes para \"${state.orderSearchQuery}\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                } else {
                    filteredOrders.forEach { order ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onSelectOrder(order) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val itemsPreview = when {
                                        order.items.isEmpty() -> "Sin artículos"
                                        order.items.size == 1 -> order.items[0].productName
                                        order.items.size == 2 -> "${order.items[0].productName}, ${order.items[1].productName}"
                                        else -> "${order.items[0].productName}, ${order.items[1].productName} (+${order.items.size - 2})"
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "#${order.id.take(4)} - $itemsPreview",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            textDecoration = if (order.isCancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                            color = if (order.isCancelled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (order.isCancelled) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "[ANULADA]",
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(formatOrderTimestamp(order.timestamp))
                                            if (order.customerName.isNotBlank()) {
                                                append(" • ${order.customerName}")
                                            }
                                            if (order.hasDelivery) {
                                                val tag = order.deliveryProviderName.ifBlank { "Delivery" }
                                                append(" • 🛵 $tag")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (order.isCancelled) "Excluida del arqueo" else "Toca para desglosar pedido 🔎",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (order.isCancelled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = "$${String.format(Locale.US, "%.2f", order.totalUSD)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = if (order.isCancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                    color = if (order.isCancelled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun CheckoutDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onUsdCashChanged: (Double) -> Unit,
    onVesCashChanged: (Double) -> Unit,
    onVesCardChanged: (Double) -> Unit,
    onVesPagoMovilChanged: (Double) -> Unit,
    onAutoFillVesCash: () -> Unit,
    onAutoFillVesCard: () -> Unit,
    onAutoFillVesPagoMovil: () -> Unit,
    onTogglePrint: (Boolean) -> Unit,
    onToggleWhatsApp: (Boolean) -> Unit,
    onPhoneChanged: (String) -> Unit,
    onNameChanged: (String) -> Unit,
    onDeliveryTypeChanged: (com.bambufoodtruck.pos.domain.DeliveryType) -> Unit = {},
    onDeliverySettlementModeChanged: (com.bambufoodtruck.pos.domain.DeliverySettlementMode) -> Unit = {},
    onDeliveryFeeChanged: (Double) -> Unit = {},
    onDeliveryProviderChanged: (String) -> Unit = {},
    onDeliveryAddressChanged: (String) -> Unit = {},
    onNewFixedRiderInputChanged: (String) -> Unit = {},
    onAddFixedRider: () -> Unit = {},
    onRemoveFixedRider: (String) -> Unit = {},
    onConfirmPayment: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Bloqueado para evitar cierre accidental */ },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("Cobro Mixto Multimoneda") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                            Text(
                                text = "Productos: $${String.format(Locale.US, "%.2f", state.productsSubtotalUSD)} + Delivery: $${String.format(Locale.US, "%.2f", state.activeDeliveryFeeUSD)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = "Total Orden: $${String.format(Locale.US, "%.2f", state.totalUSD)} | Bs. ${String.format(Locale.US, "%.2f", state.totalVES)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (state.remainingUSD > 0.001) {
                            Text(
                                text = "RESTANTE: $${String.format(Locale.US, "%.2f", state.remainingUSD)} / Bs. ${String.format(Locale.US, "%.2f", state.remainingVES)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = "¡Monto Cubierto!",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // SECCIÓN UNIVERSAL DE DELIVERY
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🛵 Modalidad de Entrega:",
                            style = MaterialTheme.typography.labelLarge
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val options = listOf(
                                com.bambufoodtruck.pos.domain.DeliveryType.NONE to "🏪 Local",
                                com.bambufoodtruck.pos.domain.DeliveryType.IN_HOUSE_RIDER to "🛵 Propio",
                                com.bambufoodtruck.pos.domain.DeliveryType.EXTERNAL_APP to "📱 App Ext."
                            )
                            options.forEach { (typeOption, label) ->
                                val isSel = state.deliveryType == typeOption
                                if (isSel) {
                                    Button(
                                        onClick = { onDeliveryTypeChanged(typeOption) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = { onDeliveryTypeChanged(typeOption) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (state.deliveryType != com.bambufoodtruck.pos.domain.DeliveryType.NONE) {
                            // Selector de liquidación del envío según canal (App Externa vs. Repartidor Propio)
                            val settlementOptions = if (state.deliveryType == com.bambufoodtruck.pos.domain.DeliveryType.EXTERNAL_APP) {
                                listOf(
                                    com.bambufoodtruck.pos.domain.DeliverySettlementMode.COMPANY_PAYS to "🏢 Paga Empresa",
                                    com.bambufoodtruck.pos.domain.DeliverySettlementMode.CUSTOMER_PAYS_DIRECT to "🙋 Paga Cliente"
                                )
                            } else {
                                listOf(
                                    com.bambufoodtruck.pos.domain.DeliverySettlementMode.WEEKLY_ACCUMULATED to "📅 Acumular Sem.",
                                    com.bambufoodtruck.pos.domain.DeliverySettlementMode.IMMEDIATE_PER_TRIP to "💵 Pago Inmediato"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                settlementOptions.forEach { (modeOpt, modeLabel) ->
                                    val isModeSel = state.deliverySettlementMode == modeOpt
                                    if (isModeSel) {
                                        Button(
                                            onClick = { onDeliverySettlementModeChanged(modeOpt) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(modeLabel, style = MaterialTheme.typography.labelSmall)
                                        }
                                    } else {
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { onDeliverySettlementModeChanged(modeOpt) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(modeLabel, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            val isCustomerPaysDirect = state.deliveryType == com.bambufoodtruck.pos.domain.DeliveryType.EXTERNAL_APP &&
                                    state.deliverySettlementMode == com.bambufoodtruck.pos.domain.DeliverySettlementMode.CUSTOMER_PAYS_DIRECT

                            if (isCustomerPaysDirect) {
                                Text(
                                    text = "ℹ️ El cliente paga el envío directo al motorizado de la app al recibir ($0.00 en factura).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                // Costo de envío desde $0.00 en adelante + accesos rápidos
                                PaymentAmountTextField(
                                    amount = state.deliveryFeeUSD,
                                    onAmountChanged = onDeliveryFeeChanged,
                                    label = "Tarifa Delivery ($ USD - $0.00 = Gratis)",
                                    maxDecimals = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(0.0 to "Gratis", 1.0 to "$1", 2.0 to "$2", 3.0 to "$3", 5.0 to "$5").forEach { (presetFee, presetLabel) ->
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { onDeliveryFeeChanged(presetFee) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(presetLabel, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            if (state.deliveryType == com.bambufoodtruck.pos.domain.DeliveryType.IN_HOUSE_RIDER) {
                                Text(
                                    text = "Repartidor Fijo del Local:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (state.fixedDeliveryRiders.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        state.fixedDeliveryRiders.forEach { rider ->
                                            val isSelectedRider = state.deliveryProviderName.equals(rider, ignoreCase = true)
                                            Card(
                                                onClick = { onDeliveryProviderChanged(rider) },
                                                colors = CardDefaults.cardColors(
                                                    containerColor = if (isSelectedRider) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surface
                                                    }
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = (if (isSelectedRider) "✓ " else "👤 ") + rider,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    Text(
                                                        text = "✕",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier
                                                            .clickable { onRemoveFixedRider(rider) }
                                                            .padding(4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = state.newFixedRiderInput,
                                        onValueChange = onNewFixedRiderInputChanged,
                                        label = { Text("Agregar repartidor fijo...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = onAddFixedRider,
                                        enabled = state.newFixedRiderInput.isNotBlank()
                                    ) {
                                        Text("+")
                                    }
                                }
                            } else {
                                // Apps Externas (sin liquidación semanal de repartidor)
                                Text(
                                    text = "Plataforma / App Externa:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("Yummy", "Ridery", "Yango", "PedidosYa").forEach { appName ->
                                        val isSelApp = state.deliveryProviderName.equals(appName, ignoreCase = true)
                                        if (isSelApp) {
                                            Button(
                                                onClick = { onDeliveryProviderChanged(appName) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(appName, style = MaterialTheme.typography.labelSmall)
                                            }
                                        } else {
                                            androidx.compose.material3.OutlinedButton(
                                                onClick = { onDeliveryProviderChanged(appName) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(appName, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = state.deliveryProviderName,
                                    onValueChange = onDeliveryProviderChanged,
                                    label = { Text("Nombre App / Servicio Externo") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedTextField(
                                value = state.deliveryAddress,
                                onValueChange = onDeliveryAddressChanged,
                                label = { Text("Dirección / Referencia (Opcional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                PaymentAmountTextField(
                    amount = state.paidUsdCash,
                    onAmountChanged = onUsdCashChanged,
                    label = "Efectivo ($ USD)",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                PaymentAmountTextField(
                    amount = state.paidVesCash,
                    onAmountChanged = onVesCashChanged,
                    label = "Efectivo (Bs. VES)",
                    modifier = Modifier.fillMaxWidth(),
                    trailingButton = if (state.remainingVES > 0.01) {
                        { TextButton(onClick = onAutoFillVesCash) { Text("+ Restante") } }
                    } else null
                )

                Spacer(modifier = Modifier.height(8.dp))

                PaymentAmountTextField(
                    amount = state.paidVesCard,
                    onAmountChanged = onVesCardChanged,
                    label = "Tarjeta / Punto (Bs. VES)",
                    modifier = Modifier.fillMaxWidth(),
                    trailingButton = if (state.remainingVES > 0.01) {
                        { TextButton(onClick = onAutoFillVesCard) { Text("+ Restante") } }
                    } else null
                )

                Spacer(modifier = Modifier.height(8.dp))

                PaymentAmountTextField(
                    amount = state.paidVesPagoMovil,
                    onAmountChanged = onVesPagoMovilChanged,
                    label = "Pago Móvil (Bs. VES)",
                    modifier = Modifier.fillMaxWidth(),
                    trailingButton = if (state.remainingVES > 0.01) {
                        { TextButton(onClick = onAutoFillVesPagoMovil) { Text("+ Restante") } }
                    } else null
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (state.changeUSD > 0.01) {
                    Text("Vuelto USD: $${String.format(Locale.US, "%.2f", state.changeUSD)}", style = MaterialTheme.typography.bodyLarge)
                    Text("Vuelto VES: Bs. ${String.format(Locale.US, "%.2f", state.changeVES)}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                val canPrintThermal = state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.THERMAL_PRINTER)
                val canSendWhatsApp = state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.WHATSAPP_ALERTS)
                if (canPrintThermal || canSendWhatsApp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (canPrintThermal) {
                            Checkbox(checked = state.shouldPrintReceipt, onCheckedChange = onTogglePrint)
                            Text("Ticket Térmico")
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (canSendWhatsApp) {
                            Checkbox(checked = state.shouldSendWhatsApp, onCheckedChange = onToggleWhatsApp)
                            Text("WhatsApp")
                        }
                    }
                }

                if (state.shouldSendWhatsApp) {
                    OutlinedTextField(
                        value = state.customerName,
                        onValueChange = onNameChanged,
                        label = { Text("Nombre Cliente") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = state.customerPhone,
                        onValueChange = onPhoneChanged,
                        label = { Text("Teléfono WhatsApp (+58...)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmPayment,
                enabled = state.isPaymentComplete
            ) {
                Text("Finalizar y Cobrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

/**
 * Componente para permitir la entrada de números decimales de forma fluida.
 */
@Composable
fun PaymentAmountTextField(
    amount: Double,
    onAmountChanged: (Double) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    trailingButton: @Composable (() -> Unit)? = null,
    maxDecimals: Int = 3
) {
    fun formatCleanRate(value: Double): String {
        if (value == 0.0) return ""
        val raw = String.format(Locale.US, "%.${maxDecimals}f", value)
        return if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
    }

    var textValue by remember { mutableStateOf(formatCleanRate(amount)) }

    LaunchedEffect(amount) {
        val currentParsed = textValue.replace(',', '.').toDoubleOrNull() ?: 0.0
        if (kotlin.math.abs(currentParsed - amount) > 0.0005) {
            textValue = formatCleanRate(amount)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        OutlinedTextField(
            value = textValue,
            onValueChange = { input ->
                val sanitized = input.replace(',', '.')
                if (sanitized.isEmpty() || sanitized.matches(Regex("^\\d*\\.?\\d{0,$maxDecimals}$"))) {
                    textValue = sanitized
                    val parsed = sanitized.toDoubleOrNull() ?: 0.0
                    onAmountChanged(parsed)
                }
            },
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        trailingButton?.invoke()
    }
}

@Composable
fun ProductCard(product: Product, onClick: () -> Unit) {
    val hasVariants = product.variants.isNotEmpty()
    val isWeightProduct = !hasVariants &&
            (product.isSoldByWeight || product.unitOfMeasure.equals("Kg", ignoreCase = true))

    val isOutOfStock = if (hasVariants) {
        product.variants.all { it.trackStock && it.stockQuantity <= 0.0 }
    } else {
        product.trackStock && product.stockQuantity <= 0.0
    }

    val isLowStock = !hasVariants && !isOutOfStock &&
            product.trackStock && product.minStockAlert > 0.0 &&
            product.stockQuantity <= product.minStockAlert

    val stockDisplay = if (isWeightProduct || product.stockQuantity % 1.0 != 0.0) {
        "${String.format(Locale.US, "%.2f", product.stockQuantity).trimEnd('0').trimEnd('.')} Kg"
    } else {
        "${product.stockQuantity.toInt()}"
    }

    val priceLabel = when {
        hasVariants -> {
            val minPrice = product.variants.minOfOrNull { it.priceUSD } ?: product.priceUSD
            "Desde $${minPrice}"
        }
        isWeightProduct -> "$${product.priceUSD}/Kg"
        else -> "$${product.priceUSD}"
    }

    Card(
        onClick = { if (!isOutOfStock) onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isOutOfStock) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Fila superior: Precio (Izquierda) y Disponibilidad / Opciones (Derecha)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = priceLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isOutOfStock) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                )

                if (isOutOfStock) {
                    Text(
                        text = "Agotado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (hasVariants) {
                    Text(
                        text = "${product.variants.size} opc.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else if (isLowStock) {
                    Text(
                        text = "⚠️ $stockDisplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (product.trackStock) {
                    Text(
                        text = "Disp: $stockDisplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (isWeightProduct) {
                    Text(
                        text = "⚖️ Peso",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // 2. Imagen central (Toma el espacio restante automáticamente)
            ProductImage(
                imageUriString = product.imageUrl,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )

            // 3. Nombre del producto en la base
            Text(
                text = product.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ProductImage(
    imageUriString: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = imageUriString
    ) {
        value = if (!imageUriString.isNullOrBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    if (imageUriString.startsWith("http://") || imageUriString.startsWith("https://")) {
                        java.net.URL(imageUriString).openStream().use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    } else {
                        context.contentResolver.openInputStream(imageUriString.toUri())?.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }
                } catch (_: Exception) {
                    null
                }
            }
        } else null
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "Imagen Producto",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.ic_bambu_logo),
            contentDescription = "Sin Imagen",
            contentScale = ContentScale.Fit,
            modifier = modifier,
            alpha = 0.2f
        )
    }
}

@Composable
fun CartItemRow(
    item: CartItem,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.displayName, style = MaterialTheme.typography.bodyMedium)
            Text(text = "$${String.format(Locale.US, "%.2f", item.subtotalUSD)}", style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrease) { Text("-", style = MaterialTheme.typography.titleMedium) }
            val qtyBadge = if (item.isWeightItem || item.quantity % 1.0 != 0.0) {
                "${String.format(Locale.US, "%.3f", item.quantity)} Kg"
            } else {
                "${item.quantity.toInt()}"
            }
            Text(text = qtyBadge, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = onIncrease) { Text("+", style = MaterialTheme.typography.titleMedium) }
            IconButton(onClick = onRemove) { Text("✕", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
fun PasswordAuthDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔒 Clave de Administración") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Ingresa la contraseña de administrador para configurar la información del negocio:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.passwordInput,
                    onValueChange = onPasswordChanged,
                    label = { Text("Contraseña") },
                    singleLine = true,
                    isError = state.passwordError,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.passwordError) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Contraseña incorrecta. Intenta de nuevo.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Ingresar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun BusinessLogoImage(
    logoUriString: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = logoUriString
    ) {
        value = if (!logoUriString.isNullOrBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    if (logoUriString.startsWith("http://") || logoUriString.startsWith("https://")) {
                        java.net.URL(logoUriString).openStream().use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    } else {
                        context.contentResolver.openInputStream(logoUriString.toUri())?.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }
                } catch (_: Exception) {
                    null
                }
            }
        } else null
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "Logo Comercio",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(CircleShape)
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.ic_bambu_logo),
            contentDescription = "Logo Predeterminado",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(CircleShape)
        )
    }
}
@Composable
fun BusinessSettingsDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onNameChanged: (String) -> Unit,
    onTaxIdChanged: (String) -> Unit,
    onPhoneChanged: (String) -> Unit,
    onInstagramChanged: (String) -> Unit,
    onAddressChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLogoSelected: (String?) -> Unit,
    onThemeModeChanged: (com.bambufoodtruck.pos.ui.theme.ThemeMode) -> Unit = {},
    onBrandPaletteChanged: (com.bambufoodtruck.pos.ui.theme.BrandPalette) -> Unit = {},
    onVerticalEditionChanged: (com.bambufoodtruck.pos.domain.VerticalEdition) -> Unit = {},
    onToggleContractModule: (com.bambufoodtruck.pos.domain.PosModule) -> Unit = {},
    onLicenseInputKeyChanged: (String) -> Unit = {},
    onActivateLicenseKey: () -> Unit = {},
    onMasterDevPinChanged: (String) -> Unit = {},
    onGenLicenseEditionChanged: (com.bambufoodtruck.pos.domain.VerticalEdition) -> Unit = {},
    onGenLicensePlanChanged: (com.bambufoodtruck.pos.domain.LicensePlan) -> Unit = {},
    onGenLicenseTaxIdChanged: (String) -> Unit = {},
    onGenLicenseDeviceIdChanged: (String) -> Unit = {},
    onGenerateMasterLicense: () -> Unit = {},
    onPrinterSelected: (String, String) -> Unit = { _, _ -> },
    onPrinterPaperWidthChanged: (Int) -> Unit = {},
    onPrintTestTicket: () -> Unit = {},
    onOpenInventory: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onRestoreBackupBundle: (com.bambufoodtruck.pos.core.RestoredBackupBundle) -> Unit = {},
    onSave: () -> Unit
) {
    val settingsContext = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }
    var pairedPrinters by remember {
        mutableStateOf(com.bambufoodtruck.pos.core.ThermalPrinterHelper.getPairedPrinters(settingsContext))
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val connectGranted = permissions[Manifest.permission.BLUETOOTH_CONNECT] == true ||
                com.bambufoodtruck.pos.core.ThermalPrinterHelper.hasBluetoothPermissions(settingsContext)
        if (connectGranted) {
            pairedPrinters = com.bambufoodtruck.pos.core.ThermalPrinterHelper.getPairedPrinters(settingsContext)
            Toast.makeText(settingsContext, "✅ Permiso Bluetooth concedido", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(settingsContext, "⚠️ Permiso Bluetooth requerido para ver impresoras", Toast.LENGTH_SHORT).show()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val savedLogoUri = com.bambufoodtruck.pos.core.ImageStorageHelper.copyUriToInternalStorage(
                context = settingsContext,
                sourceUri = it,
                prefix = "logo"
            )
            onLogoSelected(savedLogoUri ?: it.toString())
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            kotlin.concurrent.thread {
                try {
                    val bundle = com.bambufoodtruck.pos.core.BackupHelper.readBackupFromUri(settingsContext, uri)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        onRestoreBackupBundle(bundle)
                    }
                } catch (e: Exception) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(
                            settingsContext,
                            "⚠️ ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⚙️ Ajustes del Comercio") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BusinessLogoImage(
                        logoUriString = state.editLogoUri,
                        modifier = Modifier.size(60.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(onClick = { launcher.launch("image/*") }) {
                        Text("Cambiar Logo")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onOpenInventory,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📦 Gestionar Catálogo e Inventario")
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onOpenHistory,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📜 Historial Completo y Anulación de Ventas")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // TARJETA DE LICENCIA Y SUSCRIPCIÓN
                Text("🔐 Licencia y Suscripción:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val lic = state.licenseInfo
                        Text(
                            text = "Plan: ${lic.plan.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Vencimiento: ${lic.formattedExpiration}" +
                                    if (!lic.isMaster) " (${lic.daysRemaining} día(s))" else "",
                            style = MaterialTheme.typography.labelSmall
                        )

                        // ID único de este equipo para Demos de 15 días
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ID Equipo: ${state.deviceFingerprint.ifBlank { "..." }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    val clipboard = settingsContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("DeviceID", state.deviceFingerprint))
                                    Toast.makeText(settingsContext, "📋 ID de equipo copiado", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("📋 Copiar ID", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        OutlinedTextField(
                            value = state.licenseInputKey,
                            onValueChange = onLicenseInputKeyChanged,
                            label = { Text("Clave de Licencia (BAMBU-...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = onActivateLicenseKey,
                            enabled = state.licenseInputKey.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("🔑 Activar / Validar Licencia")
                        }

                        if (state.licenseFeedbackMessage != null) {
                            Text(
                                text = state.licenseFeedbackMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.licenseFeedbackIsError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                var isModulesExpanded by remember { mutableStateOf(false) }

                Text("🏢 Edición Vertical del Contrato:", style = MaterialTheme.typography.titleSmall)
                if (!state.canSwitchEditionsFreely) {
                    Text(
                        text = "Fijada por tu licencia activa. Licencia MASTER permite cambiar libremente.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.bambufoodtruck.pos.domain.VerticalEdition.entries.forEach { edition ->
                        val isSelected = state.editContractConfig.edition == edition
                        val isAllowed = state.canSwitchEditionsFreely || isSelected
                        Card(
                            onClick = {
                                if (isAllowed) {
                                    onVerticalEditionChanged(edition)
                                } else {
                                    Toast.makeText(
                                        settingsContext,
                                        "🔒 Edición bloqueada por tu licencia actual.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else if (isAllowed) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${edition.badgeIcon} ${edition.displayName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else if (isAllowed) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    )
                                    Text(
                                        text = edition.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "✓ Activo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (!isAllowed) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "🔒",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isModulesExpanded = !isModulesExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔧 Módulos Activos (${state.editContractConfig.enabledModules.size})",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(if (isModulesExpanded) "▲" else "▼")
                        }

                        if (isModulesExpanded) {
                            Spacer(modifier = Modifier.height(6.dp))
                            com.bambufoodtruck.pos.domain.PosModule.entries.forEach { module ->
                                val isEnabled = state.editContractConfig.isModuleEnabled(module)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleContractModule(module) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isEnabled,
                                        onCheckedChange = { onToggleContractModule(module) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = module.label, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = module.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text("🎨 Apariencia y Marca:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.bambufoodtruck.pos.ui.theme.BrandPalette.entries.forEach { palette ->
                        val isSelected = state.editBrandPalette == palette
                        Card(
                            onClick = { onBrandPaletteChanged(palette) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    androidx.compose.material3.Surface(
                                        shape = CircleShape,
                                        color = palette.previewColor,
                                        modifier = Modifier.size(22.dp)
                                    ) {}
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = palette.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                if (isSelected) {
                                    Text(
                                        text = "✓ Activo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                OutlinedTextField(
                    value = state.editBusinessName,
                    onValueChange = onNameChanged,
                    label = { Text("Nombre del Comercio") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.editBusinessTaxId,
                    onValueChange = onTaxIdChanged,
                    label = { Text("RIF / Identificación Fiscal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.editBusinessPhone,
                    onValueChange = onPhoneChanged,
                    label = { Text("Teléfono de Contacto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.editBusinessInstagram,
                    onValueChange = onInstagramChanged,
                    label = { Text("Instagram (@usuario)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.editBusinessAddress,
                    onValueChange = onAddressChanged,
                    label = { Text("Dirección Física") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text("🖨️ Impresora Térmica Bluetooth:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))

                // Selector de ancho de rollo: 58 mm vs 80 mm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(58 to "58 mm (32 col)", 80 to "80 mm (48 col)").forEach { (widthMm, label) ->
                        val isSelected = state.editPrinterPaperWidthMm == widthMm
                        if (isSelected) {
                            Button(
                                onClick = { onPrinterPaperWidthChanged(widthMm) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onPrinterPaperWidthChanged(widthMm) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Opción Simulador en Pantalla (Sin Impresora física)
                val isSimSelected = state.editPrinterAddress == com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS
                Card(
                    onClick = {
                        onPrinterSelected(
                            com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_ADDRESS,
                            com.bambufoodtruck.pos.core.ThermalPrinterHelper.SIMULATOR_NAME
                        )
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSimSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🧪 Simulador en Pantalla (Sin Impresora)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSimSelected) {
                            Text("✓ Activo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Lista de Impresoras Bluetooth Vinculadas
                pairedPrinters.forEach { device ->
                    Spacer(modifier = Modifier.height(6.dp))
                    val isSelected = state.editPrinterAddress == device.address
                    Card(
                        onClick = { onPrinterSelected(device.address, device.name) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "🖨️ ${device.name}", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Text("✓ Activa", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            if (com.bambufoodtruck.pos.core.ThermalPrinterHelper.hasBluetoothPermissions(settingsContext)) {
                                pairedPrinters = com.bambufoodtruck.pos.core.ThermalPrinterHelper.getPairedPrinters(settingsContext)
                                if (pairedPrinters.isEmpty()) {
                                    Toast.makeText(
                                        settingsContext,
                                        "No hay impresoras vinculadas. Vincula la impresora en Ajustes Bluetooth de Android.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        settingsContext,
                                        "✅ ${pairedPrinters.size} dispositivo(s) encontrado(s)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                btPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                        Manifest.permission.BLUETOOTH_SCAN
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🔄 Buscar BT", style = MaterialTheme.typography.labelSmall)
                    }

                    Button(
                        onClick = onPrintTestTicket,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🧾 Probar Ticket", style = MaterialTheme.typography.labelSmall)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text("Seguridad:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = state.editAdminPassword,
                    onValueChange = onPasswordChanged,
                    label = { Text("Nueva Contraseña de Administración") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text("Respaldo y Restauración Total:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        com.bambufoodtruck.pos.core.BackupHelper.exportAndShareFullBackupZip(
                            context = settingsContext,
                            state = state
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📦 Exportar Respaldo Completo (.ZIP + Fotos)")
                }

                Spacer(modifier = Modifier.height(6.dp))

                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        restoreBackupLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/csv",
                                "text/plain",
                                "application/zip",
                                "application/x-zip-compressed"
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("♻️ Restaurar desde Respaldo (.ZIP / .CSV)")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text("Base de Datos y Pruebas:", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))

                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        val app = settingsContext.applicationContext as com.bambufoodtruck.pos.core.BambuApplication
                        kotlin.concurrent.thread {
                            kotlinx.coroutines.runBlocking {
                                com.bambufoodtruck.pos.core.SeedDataHelper.forceReloadSeedData(
                                    context = settingsContext,
                                    database = app.database,
                                    productRepository = app.productRepository
                                )
                            }
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                Toast.makeText(
                                    settingsContext,
                                    "✅ Datos de prueba cargados (Café con variantes, Yogurt, Waffles)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🧪 Cargar Datos de Prueba (Seed Data)")
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🧹 Limpiar BD (Iniciar Producción)")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // PANEL GENERADOR MAESTRO DE LICENCIAS (SOLO DESARROLLADOR / MASTER)
                var isMasterPanelExpanded by remember { mutableStateOf(state.isMasterGeneratorUnlocked) }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isMasterPanelExpanded = !isMasterPanelExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🛠️ Generador Maestro de Licencias",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(if (isMasterPanelExpanded) "▲" else "▼")
                        }

                        if (isMasterPanelExpanded) {
                            if (!state.isMasterGeneratorUnlocked) {
                                OutlinedTextField(
                                    value = state.masterDeveloperKeyInput,
                                    onValueChange = onMasterDevPinChanged,
                                    label = { Text("PIN Maestro de Desarrollador") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = "1. Selecciona el Plan:",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                com.bambufoodtruck.pos.domain.LicensePlan.issuablePlans().forEach { plan ->
                                    val selectedPlan = state.genLicensePlan == plan
                                    Card(
                                        onClick = { onGenLicensePlanChanged(plan) },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (selectedPlan) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(plan.displayName, style = MaterialTheme.typography.bodySmall)
                                            if (selectedPlan) {
                                                Text("✓", color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }

                                if (state.genLicensePlan != com.bambufoodtruck.pos.domain.LicensePlan.MASTER) {
                                    Text(
                                        text = "2. Edición del Cliente:",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        com.bambufoodtruck.pos.domain.VerticalEdition.entries.forEach { ed ->
                                            val selEd = state.genLicenseEdition == ed
                                            if (selEd) {
                                                Button(
                                                    onClick = { onGenLicenseEditionChanged(ed) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(ed.badgeIcon, style = MaterialTheme.typography.labelSmall)
                                                }
                                            } else {
                                                androidx.compose.material3.OutlinedButton(
                                                    onClick = { onGenLicenseEditionChanged(ed) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(ed.badgeIcon, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = state.genLicenseTaxId,
                                        onValueChange = onGenLicenseTaxIdChanged,
                                        label = { Text("RIF del Comercio (ej: J-12345678-9)") },
                                        singleLine = true,
                                        trailingIcon = {
                                            TextButton(onClick = {
                                                onGenLicenseTaxIdChanged(state.editBusinessTaxId.ifBlank { state.businessTaxId })
                                            }) {
                                                Text("Usar actual", style = MaterialTheme.typography.labelSmall)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (state.genLicensePlan == com.bambufoodtruck.pos.domain.LicensePlan.DEMO_15) {
                                    OutlinedTextField(
                                        value = state.genLicenseDeviceId,
                                        onValueChange = onGenLicenseDeviceIdChanged,
                                        label = { Text("ID del Equipo (8 caracteres)") },
                                        singleLine = true,
                                        trailingIcon = {
                                            TextButton(onClick = {
                                                onGenLicenseDeviceIdChanged(state.deviceFingerprint)
                                            }) {
                                                Text("Este equipo", style = MaterialTheme.typography.labelSmall)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Button(
                                    onClick = onGenerateMasterLicense,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("⚡ Generar Clave Firmada")
                                }

                                if (state.generatedLicenseKey.isNotBlank()) {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = state.generatedLicenseKey,
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                androidx.compose.material3.OutlinedButton(
                                                    onClick = {
                                                        val clipboard = settingsContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("LicenciaBambuPOS", state.generatedLicenseKey))
                                                        Toast.makeText(settingsContext, "📋 Clave copiada", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("📋 Copiar", style = MaterialTheme.typography.labelSmall)
                                                }

                                                androidx.compose.material3.OutlinedButton(
                                                    onClick = {
                                                        val msg = "Hola, aquí tienes tu licencia de *Bambú P.O.S.* (${state.genLicensePlan.displayName}):\n\n*${state.generatedLicenseKey}*\n\nIngrésala en ⚙️ Ajustes -> Licencia y Suscripción."
                                                        val encoded = URLEncoder.encode(msg, "UTF-8")
                                                        val waIntent = Intent(Intent.ACTION_VIEW, "whatsapp://send?text=$encoded".toUri())
                                                        try {
                                                            settingsContext.startActivity(waIntent)
                                                        } catch (_: ActivityNotFoundException) {
                                                            Toast.makeText(settingsContext, "WhatsApp no instalado", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("📲 WhatsApp", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }

                                            Button(
                                                onClick = {
                                                    onLicenseInputKeyChanged(state.generatedLicenseKey)
                                                    onActivateLicenseKey()
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("✅ Aplicar en este equipo", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onSave) {
                Text("Guardar Cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("⚠️ Iniciar Modo Producción") },
            text = {
                Text("Se borrarán todos los productos de prueba, ventas e imágenes temporales para dejar Bambú POS listo para un inventario real. ¿Continuar?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val app = settingsContext.applicationContext as com.bambufoodtruck.pos.core.BambuApplication
                        kotlin.concurrent.thread {
                            com.bambufoodtruck.pos.core.SeedDataHelper.resetForProduction(
                                settingsContext,
                                app.database
                            )
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                Toast.makeText(
                                    settingsContext,
                                    "✅ BD limpia para producción (Clave reiniciada a 1234)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                        showResetConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sí, borrar todo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun OrderHistoryDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectOrder: (com.bambufoodtruck.pos.domain.Order?) -> Unit,
    onRequestCancel: (com.bambufoodtruck.pos.domain.Order) -> Unit
) {
    val cleanQuery = state.orderSearchQuery.trim().removePrefix("#")
    val filteredOrders = remember(state.allOrders, cleanQuery) {
        if (cleanQuery.isBlank()) {
            state.allOrders
        } else {
            state.allOrders.filter { order ->
                order.id.contains(cleanQuery, ignoreCase = true) ||
                        order.customerName.contains(cleanQuery, ignoreCase = true) ||
                        order.items.any { it.productName.contains(cleanQuery, ignoreCase = true) }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📜 Historial General de Ventas") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.orderSearchQuery,
                    onValueChange = onSearchQueryChanged,
                    label = { Text("Buscar por #código, cliente o producto...") },
                    singleLine = true,
                    trailingIcon = if (state.orderSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Text("✕")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (state.allOrders.isEmpty()) {
                        Text("No hay órdenes registradas.")
                    } else if (filteredOrders.isEmpty()) {
                        Text(
                            text = "No se encontraron órdenes para \"${state.orderSearchQuery}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    } else {
                        filteredOrders.forEach { order ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable { onSelectOrder(order) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "#${order.id.take(4)} - $${String.format(Locale.US, "%.2f", order.totalUSD)}",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            if (order.isCancelled) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "[ANULADA]",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatOrderTimestamp(order.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (order.customerName.isNotBlank()) "Cliente: ${order.customerName}" else "Cliente General",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    if (!order.isCancelled) {
                                        Button(
                                            onClick = { onRequestCancel(order) },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Text("Anular", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
@Composable
fun InventoryManagementDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onImportCsv: () -> Unit,
    onExportCsvBackup: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onDownloadReport: () -> Unit
) {
    var inventorySearchQuery by remember { mutableStateOf("") }
    var isInventoryScannerOpen by remember { mutableStateOf(false) }

    val filteredInventoryProducts = remember(state.products, inventorySearchQuery) {
        val q = inventorySearchQuery.trim()
        if (q.isEmpty()) {
            state.products
        } else {
            state.products.filter { product ->
                product.name.contains(q, ignoreCase = true) ||
                        product.category.contains(q, ignoreCase = true) ||
                        (product.barcode?.contains(q, ignoreCase = true) == true) ||
                        product.variants.any { v ->
                            v.name.contains(q, ignoreCase = true) ||
                                    (v.sku?.contains(q, ignoreCase = true) == true)
                        }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📦 Inventario (${state.products.size})")
                Button(onClick = onAddProduct) {
                    Text("+ Nuevo")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Contadores de Valoración del Inventario (Inversión vs Venta Esperada)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Capital Invertido",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", state.totalInventoryCostUSD)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Valor en Venta",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", state.totalInventoryRetailUSD)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Barra de Carga Masiva CSV, Respaldo y Reportes
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onImportCsv,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📥 Importar CSV", style = MaterialTheme.typography.labelSmall)
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onExportCsvBackup,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("💾 Respaldo CSV", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onDownloadTemplate,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📄 Plantilla", style = MaterialTheme.typography.labelSmall)
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onDownloadReport,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📊 Reporte PDF", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Buscador Rápido de Inventario (Nombre, Categoría, SKU o Cámara)
                OutlinedTextField(
                    value = inventorySearchQuery,
                    onValueChange = { inventorySearchQuery = it },
                    label = { Text("Buscar por nombre, categoría o SKU...") },
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (inventorySearchQuery.isNotEmpty()) {
                                IconButton(onClick = { inventorySearchQuery = "" }) {
                                    Text("✕")
                                }
                            }
                            IconButton(onClick = { isInventoryScannerOpen = true }) {
                                Text("📷", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (state.products.isEmpty()) {
                    Text("No hay productos registrados en el catálogo.")
                } else if (filteredInventoryProducts.isEmpty()) {
                    Text(
                        text = "No se encontraron productos para \"$inventorySearchQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    ) {
                        items(
                            items = filteredInventoryProducts,
                            key = { it.id }
                        ) { product ->
                            val isLowStock = product.trackStock &&
                                    product.minStockAlert > 0.0 &&
                                    product.stockQuantity <= product.minStockAlert
                            val formattedStock = if (product.stockQuantity % 1.0 != 0.0) {
                                String.format(Locale.US, "%.2f", product.stockQuantity).trimEnd('0').trimEnd('.')
                            } else {
                                "${product.stockQuantity.toInt()}"
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = product.name, style = MaterialTheme.typography.bodyLarge)
                                            if (!product.barcode.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "[${product.barcode}]",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append("${product.category} • Venta: $${String.format(Locale.US, "%.2f", product.priceUSD)}")
                                                if (product.unitCostUSD > 0.0) {
                                                    append(" | Costo: $${String.format(Locale.US, "%.2f", product.unitCostUSD)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (product.trackStock) {
                                            Text(
                                                text = "Existencia: $formattedStock ${product.unitOfMeasure}" +
                                                        if (isLowStock) " ⚠️ Stock bajo" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = { onEditProduct(product) }) {
                                            Text("✏️")
                                        }
                                        IconButton(onClick = { onDeleteProduct(product) }) {
                                            Text("🗑️")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )

    if (isInventoryScannerOpen) {
        BarcodeScannerDialog(
            onDismiss = { isInventoryScannerOpen = false },
            onBarcodeScanned = { scannedCode ->
                inventorySearchQuery = scannedCode
                isInventoryScannerOpen = false
            }
        )
    }
}

@Composable
fun ProductFormDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onNameChanged: (String) -> Unit,
    onUnitChanged: (String) -> Unit,
    onUnitCostChanged: (String) -> Unit,
    onTotalCostChanged: (String) -> Unit,
    onPriceChanged: (String) -> Unit,
    onMarginChanged: (String) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onSkuChanged: (String) -> Unit,
    onStockChanged: (String) -> Unit,
    onTrackStockChanged: (Boolean) -> Unit,
    onImageChanged: (String?) -> Unit,
    onLocationChanged: (String) -> Unit,
    onMinStockChanged: (String) -> Unit,
    onHasExpirationChanged: (Boolean) -> Unit,
    onExpirationChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onPaymentStatusChanged: (String) -> Unit,
    onSupplierChanged: (String) -> Unit,
    onCreditDaysChanged: (String) -> Unit,
    onAddVariant: () -> Unit,
    onRemoveVariant: (String) -> Unit,
    onVariantNameChanged: (String, String) -> Unit,
    onVariantSkuChanged: (String, String) -> Unit,
    onVariantUnitCostChanged: (String, String) -> Unit,
    onVariantPriceChanged: (String, String) -> Unit,
    onVariantTrackStockChanged: (String, Boolean) -> Unit,
    onVariantStockChanged: (String, String) -> Unit,
    onSave: () -> Unit
) {
    val isEditing = state.editingProduct != null
    val hasVariants = state.productFormVariants.isNotEmpty()
    var isVariationsExpanded by remember { mutableStateOf(hasVariants) }
    var isAdvancedExpanded by remember { mutableStateOf(false) }
    var isPaymentExpanded by remember { mutableStateOf(false) }
    val unitsList = listOf("Und", "Kg", "Lt", "Paq", "Caja")

    val formContext = androidx.compose.ui.platform.LocalContext.current
    // null = cerrado | "MAIN" = SKU producto principal | variant.id = SKU de esa variante
    var scanningTarget by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val savedUri = com.bambufoodtruck.pos.core.ImageStorageHelper.copyUriToInternalStorage(
                context = formContext,
                sourceUri = it,
                prefix = "prod"
            )
            if (savedUri != null) {
                onImageChanged(savedUri)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            val savedUri = com.bambufoodtruck.pos.core.ImageStorageHelper.copyUriToInternalStorage(
                context = formContext,
                sourceUri = capturedUri,
                prefix = "prod"
            )
            if (savedUri != null) {
                onImageChanged(savedUri)
                Toast.makeText(formContext, "✅ Foto guardada", Toast.LENGTH_SHORT).show()
            }
        }
        pendingCameraUri = null
    }

    val launchCameraCapture = {
        try {
            val tempFile = File(formContext.cacheDir, "cam_prod_${System.currentTimeMillis()}.jpg")
            val photoUri = FileProvider.getUriForFile(
                formContext,
                "${formContext.packageName}.fileprovider",
                tempFile
            )
            pendingCameraUri = photoUri
            takePictureLauncher.launch(photoUri)
        } catch (e: Exception) {
            Toast.makeText(formContext, "⚠️ Error al abrir cámara: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(formContext, "⚠️ Permiso de cámara requerido para tomar fotos", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "✏️ Editar en Inventario" else "➕ Agregar al Inventario") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Imagen del Producto (Galería o Cámara directa)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BusinessLogoImage(
                        logoUriString = state.productFormImageUri,
                        modifier = Modifier.size(68.dp)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Button(
                            onClick = { launcher.launch("image/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("🖼️ Subir de Galería", style = MaterialTheme.typography.labelMedium)
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                val hasCamPermission = ContextCompat.checkSelfPermission(
                                    formContext,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCamPermission) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("📸 Tomar Foto", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // SECCIÓN 1: GENERAL
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("📦 General", style = MaterialTheme.typography.titleSmall)

                        OutlinedTextField(
                            value = state.productFormName,
                            onValueChange = onNameChanged,
                            label = { Text("Nombre *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!hasVariants) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = state.productFormStock,
                                    onValueChange = onStockChanged,
                                    label = { Text("Cantidad") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        val nextIdx = (unitsList.indexOf(state.productFormUnitOfMeasure) + 1) % unitsList.size
                                        onUnitChanged(unitsList[nextIdx])
                                    }
                                ) {
                                    Text("Unidad: ${state.productFormUnitOfMeasure} ▾")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.productFormUnitCostUSD,
                                    onValueChange = onUnitCostChanged,
                                    label = { Text("Costo unitario ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = state.productFormTotalCostUSD,
                                    onValueChange = onTotalCostChanged,
                                    label = { Text("Costo total ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.productFormPriceUSD,
                                onValueChange = onPriceChanged,
                                label = { Text(if (hasVariants) "Precio base ($)" else "Precio de venta ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.productFormMarginPercent,
                                onValueChange = onMarginChanged,
                                label = { Text("Ganancia (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.productFormCategory,
                                onValueChange = onCategoryChanged,
                                label = { Text("Categoría") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.productFormSku,
                                onValueChange = onSkuChanged,
                                label = { Text("Código (SKU)") },
                                singleLine = true,
                                trailingIcon = {
                                    IconButton(onClick = { scanningTarget = "MAIN" }) {
                                        Text("📷", style = MaterialTheme.typography.titleMedium)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!hasVariants) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = state.productFormTrackStock,
                                    onCheckedChange = onTrackStockChanged
                                )
                                Text("Descontar inventario al vender", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // SECCIÓN 2: AGREGAR VARIACIONES (Desplegable)
                if (state.isModuleEnabled(com.bambufoodtruck.pos.domain.PosModule.PRODUCT_VARIANTS) || hasVariants) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isVariationsExpanded = !isVariationsExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("✅ Agregar Variaciones (Opcional)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tamaños, colores, modelos o sabores",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(if (isVariationsExpanded) "▲" else "▼")
                        }

                        if (isVariationsExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onAddVariant) {
                                Text("+ Añadir fila de variación")
                            }

                            state.productFormVariants.forEach { variant ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = variant.name,
                                                onValueChange = { onVariantNameChanged(variant.id, it) },
                                                label = { Text("Nombre variación *") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { onRemoveVariant(variant.id) }) {
                                                Text("🗑️")
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = variant.stockQuantity,
                                                onValueChange = { onVariantStockChanged(variant.id, it) },
                                                label = { Text("Cantidad") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = variant.sku,
                                                onValueChange = { onVariantSkuChanged(variant.id, it) },
                                                label = { Text("SKU (Opcional)") },
                                                singleLine = true,
                                                trailingIcon = {
                                                    IconButton(onClick = { scanningTarget = variant.id }) {
                                                        Text("📷", style = MaterialTheme.typography.titleMedium)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = variant.unitCostUSD,
                                                onValueChange = { onVariantUnitCostChanged(variant.id, it) },
                                                label = { Text("Costo unit. ($)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = variant.priceUSD,
                                                onValueChange = { onVariantPriceChanged(variant.id, it) },
                                                label = { Text("Precio venta ($)") },
                                                placeholder = { Text("Igual al base") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = variant.trackStock,
                                                onCheckedChange = { onVariantTrackStockChanged(variant.id, it) }
                                            )
                                            Text("Controlar stock propio", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }

                // SECCIÓN 3: CAMPOS AVANZADOS (Desplegable)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isAdvancedExpanded = !isAdvancedExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("⚙️ Campos Avanzados (Opcional)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Ubicación, stock mínimo y vencimiento",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(if (isAdvancedExpanded) "▲" else "▼")
                        }

                        if (isAdvancedExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = state.productFormHasExpiration,
                                    onCheckedChange = onHasExpirationChanged
                                )
                                Text("Este producto tiene fecha de expiración", style = MaterialTheme.typography.bodySmall)
                            }

                            OutlinedTextField(
                                value = state.productFormLocation,
                                onValueChange = onLocationChanged,
                                label = { Text("Ubicación (ej: Estante A-2)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = state.productFormMinStockAlert,
                                    onValueChange = onMinStockChanged,
                                    label = { Text("Stock seguridad") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.productFormHasExpiration) {
                                    OutlinedTextField(
                                        value = state.productFormExpirationDate,
                                        onValueChange = onExpirationChanged,
                                        label = { Text("Expiración (yyyy-mm-dd)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = state.productFormDescription,
                                onValueChange = onDescriptionChanged,
                                label = { Text("Descripción / Notas") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // SECCIÓN 4: INFORMACIÓN DE PAGO A PROVEEDOR (Desplegable)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isPaymentExpanded = !isPaymentExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("💳 Información de Pago (Opcional)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Pago de contado o cuenta por pagar a proveedor",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(if (isPaymentExpanded) "▲" else "▼")
                        }

                        if (isPaymentExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPaymentStatusChanged("CONTADO") },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (state.productFormPaymentStatus == "CONTADO") {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pago de Contado", style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = { onPaymentStatusChanged("POR_PAGAR") },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (state.productFormPaymentStatus == "POR_PAGAR") {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cuenta por Pagar", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = state.productFormSupplierName,
                                    onValueChange = onSupplierChanged,
                                    label = { Text("Proveedor") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.productFormPaymentStatus == "POR_PAGAR") {
                                    OutlinedTextField(
                                        value = state.productFormCreditDays,
                                        onValueChange = onCreditDaysChanged,
                                        label = { Text("Días expiración") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val isValidSimple = !hasVariants && state.productFormPriceUSD.isNotBlank()
            val isValidWithVariants = hasVariants && state.productFormVariants.any { it.name.isNotBlank() }
            Button(
                onClick = onSave,
                enabled = state.productFormName.isNotBlank() && (isValidSimple || isValidWithVariants)
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (scanningTarget != null) {
        BarcodeScannerDialog(
            onDismiss = { scanningTarget = null },
            onBarcodeScanned = { scannedCode ->
                val target = scanningTarget
                if (target == "MAIN") {
                    onSkuChanged(scannedCode)
                } else if (target != null) {
                    onVariantSkuChanged(target, scannedCode)
                }
                Toast.makeText(
                    formContext,
                    "✅ Código capturado: $scannedCode",
                    Toast.LENGTH_SHORT
                ).show()
                scanningTarget = null
            }
        )
    }
}

@Composable
fun VariantSelectionDialog(
    product: Product,
    cart: List<CartItem>,
    onDismiss: () -> Unit,
    onSelectVariant: (com.bambufoodtruck.pos.domain.ProductVariant) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selecciona una opción: ${product.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                product.variants.forEach { variant ->
                    val inCartQty = cart.firstOrNull {
                        it.product.id == product.id && it.variant?.id == variant.id
                    }?.quantity ?: 0.0

                    val remainingStock = variant.stockQuantity - inCartQty
                    val isUnavailable = variant.trackStock && remainingStock <= 0.0

                    Card(
                        onClick = { if (!isUnavailable) onSelectVariant(variant) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUnavailable) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = variant.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isUnavailable) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                                )
                                if (isUnavailable) {
                                    Text(
                                        text = "Agotado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else if (variant.trackStock) {
                                    Text(
                                        text = "Disp: ${remainingStock.toInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "$${String.format(Locale.US, "%.2f", variant.priceUSD)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isUnavailable) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun OrderDetailDialog(
    order: com.bambufoodtruck.pos.domain.Order,
    onDismiss: () -> Unit,
    onReprintTicket: (com.bambufoodtruck.pos.domain.Order) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detalle de Orden #${order.id.take(4)}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Total Cobrado: $${String.format(Locale.US, "%.2f", order.totalUSD)} (Tasa: Bs. ${String.format(Locale.US, "%.2f", order.exchangeRateVES)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Fecha: ${formatOrderTimestamp(order.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (order.customerName.isNotBlank()) {
                    Text(
                        text = "Cliente: ${order.customerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (order.hasDelivery) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val roleTitle = if (order.deliveryType == com.bambufoodtruck.pos.domain.DeliveryType.IN_HOUSE_RIDER.code) {
                        "Repartidor Fijo"
                    } else {
                        "App Externa"
                    }
                    val settlementMode = com.bambufoodtruck.pos.domain.DeliverySettlementMode.fromCode(order.deliverySettlementMode)
                    val feeStr = when {
                        settlementMode == com.bambufoodtruck.pos.domain.DeliverySettlementMode.CUSTOMER_PAYS_DIRECT ->
                            "Paga Cliente ($0.00)"
                        order.deliveryFeeUSD > 0.0 ->
                            "$${String.format(Locale.US, "%.2f", order.deliveryFeeUSD)} (${settlementMode.label})"
                        else -> "GRATIS ($0.00)"
                    }
                    Text(
                        text = "🛵 Delivery ($roleTitle: ${order.deliveryProviderName.ifBlank { "N/A" }}) — $feeStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (order.deliveryAddress.isNotBlank()) {
                        Text(
                            text = "Dirección: ${order.deliveryAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                val itemsCountLabel = if (order.items.size == 1) "1 ítem" else "${order.items.size} ítems"
                Text("Productos Vendidos ($itemsCountLabel):", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))

                order.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val detailQty = if (item.quantity % 1.0 != 0.0) {
                            "${String.format(Locale.US, "%.3f", item.quantity)} Kg"
                        } else {
                            "x${item.quantity.toInt()}"
                        }
                        Text("• ${item.productName} $detailQty")
                        Text("$${String.format(Locale.US, "%.2f", item.priceUSD * item.quantity)}")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text("Métodos de Pago:", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))

                if (order.paidUsdCash > 0) Text("• Efectivo USD: $${String.format(Locale.US, "%.2f", order.paidUsdCash)}")
                if (order.paidVesCash > 0) Text("• Efectivo Bs.: Bs. ${String.format(Locale.US, "%.2f", order.paidVesCash)}")
                if (order.paidVesCard > 0) Text("• Punto de Venta: Bs. ${String.format(Locale.US, "%.2f", order.paidVesCard)}")
                if (order.paidVesPagoMovil > 0) Text("• Pago Móvil: Bs. ${String.format(Locale.US, "%.2f", order.paidVesPagoMovil)}")
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Volver")
            }
        },
        dismissButton = {
            androidx.compose.material3.OutlinedButton(onClick = { onReprintTicket(order) }) {
                Text("🖨️ Reimprimir Ticket")
            }
        }
    )
}

@Composable
fun ThermalTicketSimulatorDialog(
    ticketText: String,
    paperWidthMm: Int,
    onDismiss: () -> Unit
) {
    val simContext = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🧾 Simulador Ticket (${paperWidthMm} mm)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFFFAFAFA)
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = ticketText,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        style = if (paperWidthMm >= 80) {
                            MaterialTheme.typography.labelSmall
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        color = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        },
        dismissButton = {
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Ticket Bambu POS")
                        putExtra(Intent.EXTRA_TEXT, ticketText)
                    }
                    simContext.startActivity(Intent.createChooser(shareIntent, "Compartir Ticket"))
                }
            ) {
                Text("📤 Compartir")
            }
        }
    )
}

fun formatOrderTimestamp(timestamp: Long): String {
    val formatter = java.text.SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
    return formatter.format(java.util.Date(timestamp))
}