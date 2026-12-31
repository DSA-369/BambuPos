package com.bambufoodtruck.pos.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.bambufoodtruck.pos.data.local.CashShiftEntity
import com.bambufoodtruck.pos.data.local.RoleEntity
import com.bambufoodtruck.pos.data.local.UserEntity
import com.bambufoodtruck.pos.domain.CashMovement
import com.bambufoodtruck.pos.domain.HeldOrder
import com.bambufoodtruck.pos.domain.HeldOrderItem
import com.bambufoodtruck.pos.domain.HeldOrderStatus
import com.bambufoodtruck.pos.domain.Order
import com.bambufoodtruck.pos.domain.OrderItem
import com.bambufoodtruck.pos.domain.TechnicalProfileRecord
import com.bambufoodtruck.pos.domain.TechnicalProfileType
import com.bambufoodtruck.pos.presentation.pos.PosUiState
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RestoredBusinessConfig(
    val businessName: String,
    val businessTaxId: String,
    val businessPhone: String,
    val businessInstagram: String,
    val businessAddress: String,
    val adminPassword: String,
    val logoUri: String?,
    val themeMode: String = "SYSTEM",
    val brandPalette: String = "BAMBU_GREEN",
    val blindShiftCloseEnabled: Boolean = false
)

data class RestoredBackupBundle(
    val csvContent: String,
    val imageUriMap: Map<String, String>,
    val businessConfig: RestoredBusinessConfig?,
    val technicalProfiles: List<TechnicalProfileRecord> = emptyList(),
    val heldOrders: List<HeldOrder> = emptyList(),
    val orders: List<Order> = emptyList(),
    val cashMovements: List<CashMovement> = emptyList(),
    val isZipArchive: Boolean = false,
    val hasTechnicalProfilesFile: Boolean = false,
    val hasHeldOrdersFile: Boolean = false,
    val hasOrdersFile: Boolean = false,
    val hasCashMovementsFile: Boolean = false,
    val roles: List<RoleEntity> = emptyList(),
    val users: List<UserEntity> = emptyList(),
    val cashShifts: List<CashShiftEntity> = emptyList(),
    val hasRolesFile: Boolean = false,
    val hasUsersFile: Boolean = false,
    val hasCashShiftsFile: Boolean = false
)

object BackupHelper {

    fun exportAndShareFullBackupZip(
        context: Context,
        state: PosUiState,
        orders: List<Order> = emptyList(),
        cashMovements: List<CashMovement> = emptyList(),
        technicalProfiles: List<TechnicalProfileRecord> = state.savedTechnicalProfiles,
        roles: List<RoleEntity> = emptyList(),
        users: List<UserEntity> = emptyList(),
        cashShifts: List<CashShiftEntity> = emptyList(),
        blindShiftCloseEnabled: Boolean = false
    ) {
        try {
            val zipFile = File(context.cacheDir, "Respaldo_Completo_BambuPOS.zip")
            val addedZipEntries = mutableSetOf<String>()
            val petPhotoUriToZipEntry = mutableMapOf<String, String>()
            val petPhotoCounter = intArrayOf(0)

            ZipOutputStream(FileOutputStream(zipFile)).use { zipOut ->
                // 1. Empaquetar Logo del Comercio (si es local; si es URL de Supabase se conserva)
                val logoRef = addImageToZipIfLocal(
                    context = context,
                    uriString = state.logoUri,
                    zipEntryPath = "images/business_logo.jpg",
                    zipOut = zipOut,
                    addedEntries = addedZipEntries
                )

                // 2. Guardar Configuración del Comercio en config_comercio.json
                val configJson = JSONObject().apply {
                    put("businessName", state.businessName)
                    put("businessTaxId", state.businessTaxId)
                    put("businessPhone", state.businessPhone)
                    put("businessInstagram", state.businessInstagram)
                    put("businessAddress", state.businessAddress)
                    put(
                        "adminPassword",
                        state.editAdminPassword.ifBlank {
                            state.adminPassword.ifBlank { SeedDataHelper.DEFAULT_ADMIN_PASSWORD }
                        }
                    )
                    put("logoFile", logoRef)
                    put("themeMode", state.themeMode.name)
                    put("brandPalette", state.brandPalette.name)
                    put("blindShiftCloseEnabled", blindShiftCloseEnabled)
                }
                zipOut.putNextEntry(ZipEntry("config_comercio.json"))
                zipOut.write(configJson.toString(2).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 3. Construir inventario.csv y empaquetar fotos reales de productos
                val csvBuilder = StringBuilder()
                csvBuilder.append('\uFEFF')
                csvBuilder.appendLine(
                    "Nombre;SKU;Categoria;Unidad;Costo Unitario;Precio Venta;Cantidad;Controlar Stock;Variante;SKU Variante;Costo Variante;Precio Variante;Stock Variante;Ubicacion;Stock Minimo;Proveedor;Imagen"
                )

                state.products.forEach { p ->
                    val imageRef = addImageToZipIfLocal(
                        context = context,
                        uriString = p.imageUrl,
                        zipEntryPath = "images/prod_${p.id}.jpg",
                        zipOut = zipOut,
                        addedEntries = addedZipEntries
                    )

                    if (p.variants.isNotEmpty()) {
                        p.variants.forEach { v ->
                            csvBuilder.appendLine(
                                listOf(
                                    p.name.replace(";", ","),
                                    p.barcode.orEmpty(),
                                    p.category.replace(";", ","),
                                    p.unitOfMeasure,
                                    String.format(Locale.US, "%.2f", p.unitCostUSD),
                                    String.format(Locale.US, "%.2f", p.priceUSD),
                                    "0",
                                    "NO",
                                    v.name.replace(";", ","),
                                    v.sku.orEmpty(),
                                    String.format(Locale.US, "%.2f", v.unitCostUSD),
                                    String.format(Locale.US, "%.2f", v.priceUSD),
                                    String.format(Locale.US, "%.2f", v.stockQuantity),
                                    p.location.replace(";", ","),
                                    String.format(Locale.US, "%.2f", p.minStockAlert),
                                    p.supplierName.replace(";", ","),
                                    imageRef
                                ).joinToString(";")
                            )
                        }
                    } else {
                        csvBuilder.appendLine(
                            listOf(
                                p.name.replace(";", ","),
                                p.barcode.orEmpty(),
                                p.category.replace(";", ","),
                                p.unitOfMeasure,
                                String.format(Locale.US, "%.2f", p.unitCostUSD),
                                String.format(Locale.US, "%.2f", p.priceUSD),
                                String.format(Locale.US, "%.2f", p.stockQuantity),
                                if (p.trackStock) "SI" else "NO",
                                "",
                                "",
                                "",
                                "",
                                "",
                                p.location.replace(";", ","),
                                String.format(Locale.US, "%.2f", p.minStockAlert),
                                p.supplierName.replace(";", ","),
                                imageRef
                            ).joinToString(";")
                        )
                    }
                }

                zipOut.putNextEntry(ZipEntry("inventario.csv"))
                zipOut.write(csvBuilder.toString().toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 4. Guardar Fichas Técnicas maestras + fotos de perfil/referencia (technical_profiles.json)
                val remappedProfiles = technicalProfiles.map { rec ->
                    val remappedJson = remapPetPhotosForZip(
                        context = context,
                        profileType = rec.profileType,
                        rawJson = rec.profileJson,
                        zipOut = zipOut,
                        addedEntries = addedZipEntries,
                        uriToZipEntry = petPhotoUriToZipEntry,
                        counterRef = petPhotoCounter
                    )
                    if (remappedJson != rec.profileJson) rec.copy(profileJson = remappedJson) else rec
                }
                zipOut.putNextEntry(ZipEntry("technical_profiles.json"))
                zipOut.write(technicalProfilesToJson(remappedProfiles).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 5. Guardar Cuentas en Espera + fotos referenciadas (held_orders.json)
                val remappedHeldOrders = state.heldOrders.map { held ->
                    val remappedJson = remapPetPhotosForZip(
                        context = context,
                        profileType = held.profileType,
                        rawJson = held.profileSnapshotJson,
                        zipOut = zipOut,
                        addedEntries = addedZipEntries,
                        uriToZipEntry = petPhotoUriToZipEntry,
                        counterRef = petPhotoCounter
                    )
                    if (remappedJson != held.profileSnapshotJson) held.copy(profileSnapshotJson = remappedJson) else held
                }
                zipOut.putNextEntry(ZipEntry("held_orders.json"))
                zipOut.write(heldOrdersToJson(remappedHeldOrders).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 6. Guardar Historial de Órdenes + fotos referenciadas (orders.json)
                val remappedOrders = orders.map { order ->
                    val remappedJson = remapPetPhotosForZip(
                        context = context,
                        profileType = order.profileType,
                        rawJson = order.profileSnapshotJson,
                        zipOut = zipOut,
                        addedEntries = addedZipEntries,
                        uriToZipEntry = petPhotoUriToZipEntry,
                        counterRef = petPhotoCounter
                    )
                    if (remappedJson != order.profileSnapshotJson) order.copy(profileSnapshotJson = remappedJson) else order
                }
                zipOut.putNextEntry(ZipEntry("orders.json"))
                zipOut.write(ordersToJson(remappedOrders).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 7. Guardar Movimientos de Caja (cash_movements.json)
                zipOut.putNextEntry(ZipEntry("cash_movements.json"))
                zipOut.write(cashMovementsToJson(cashMovements).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()

                // 8. Guardar Roles (roles.json), solo si hay registros
                if (roles.isNotEmpty()) {
                    zipOut.putNextEntry(ZipEntry("roles.json"))
                    zipOut.write(rolesToJson(roles).toByteArray(Charsets.UTF_8))
                    zipOut.closeEntry()
                }

                // 9. Guardar Usuarios con hash de PIN (users.json), solo si hay registros
                if (users.isNotEmpty()) {
                    zipOut.putNextEntry(ZipEntry("users.json"))
                    zipOut.write(usersToJson(users).toByteArray(Charsets.UTF_8))
                    zipOut.closeEntry()
                }

                // 10. Guardar Turnos / Arqueos Z (cash_shifts.json)
                zipOut.putNextEntry(ZipEntry("cash_shifts.json"))
                zipOut.write(cashShiftsToJson(cashShifts).toByteArray(Charsets.UTF_8))
                zipOut.closeEntry()
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_SUBJECT, "Respaldo Completo Bambú POS (.ZIP)")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "Guardar o Enviar Respaldo Completo (.ZIP)")
            )
        } catch (e: Exception) {
            Toast.makeText(context, "Error al crear respaldo ZIP: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun addImageToZipIfLocal(
        context: Context,
        uriString: String?,
        zipEntryPath: String,
        zipOut: ZipOutputStream,
        addedEntries: MutableSet<String>
    ): String {
        if (uriString.isNullOrBlank()) return ""
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) {
            return uriString
        }
        return try {
            val targetUri = if (uriString.startsWith("/")) {
                Uri.fromFile(File(uriString))
            } else {
                uriString.toUri()
            }
            val bytes = context.contentResolver.openInputStream(targetUri)?.use {
                it.readBytes()
            } ?: return ""

            if (addedEntries.add(zipEntryPath)) {
                zipOut.putNextEntry(ZipEntry(zipEntryPath))
                zipOut.write(bytes)
                zipOut.closeEntry()
            }
            zipEntryPath
        } catch (_: Exception) {
            ""
        }
    }

    private fun remapPetPhotosForZip(
        context: Context,
        profileType: String,
        rawJson: String,
        zipOut: ZipOutputStream,
        addedEntries: MutableSet<String>,
        uriToZipEntry: MutableMap<String, String>,
        counterRef: IntArray
    ): String {
        if (!profileType.equals(TechnicalProfileType.PET.code, ignoreCase = true) || rawJson.isBlank()) {
            return rawJson
        }
        return try {
            val obj = JSONObject(rawJson)
            var changed = false
            for (field in listOf("profilePhotoUri", "referencePhotoUri")) {
                val rawUri = obj.optString(field, "").trim()
                if (rawUri.isNotBlank() && !rawUri.startsWith("http://") && !rawUri.startsWith("https://")) {
                    val cachedEntry = uriToZipEntry[rawUri]
                    val resolvedRef = if (cachedEntry != null) {
                        cachedEntry
                    } else {
                        counterRef[0] += 1
                        val entryPath = "images/pet_${counterRef[0]}.jpg"
                        val packed = addImageToZipIfLocal(
                            context = context,
                            uriString = rawUri,
                            zipEntryPath = entryPath,
                            zipOut = zipOut,
                            addedEntries = addedEntries
                        )
                        if (packed.isNotBlank()) {
                            uriToZipEntry[rawUri] = packed
                        }
                        packed
                    }
                    if (resolvedRef != rawUri) {
                        obj.put(field, resolvedRef)
                        changed = true
                    }
                }
            }
            if (changed) obj.toString() else rawJson
        } catch (_: Exception) {
            rawJson
        }
    }

    private fun remapPetPhotosFromZip(
        profileType: String,
        rawJson: String,
        extractedImages: Map<String, String>
    ): String {
        if (!profileType.equals(TechnicalProfileType.PET.code, ignoreCase = true) || rawJson.isBlank()) {
            return rawJson
        }
        return try {
            val obj = JSONObject(rawJson)
            var changed = false
            for (field in listOf("profilePhotoUri", "referencePhotoUri")) {
                val rawRef = obj.optString(field, "").trim()
                when {
                    rawRef.isBlank() || rawRef.startsWith("http://") || rawRef.startsWith("https://") -> Unit
                    extractedImages.containsKey(rawRef) -> {
                        obj.put(field, extractedImages[rawRef]!!)
                        changed = true
                    }
                    rawRef.startsWith("images/") -> {
                        obj.put(field, "")
                        changed = true
                    }
                }
            }
            if (changed) obj.toString() else rawJson
        } catch (_: Exception) {
            rawJson
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri): RestoredBackupBundle {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use {
            it.readBytes()
        } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")

        // 0. Bloqueo de archivo vacío
        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("El archivo seleccionado está vacío. Sube un .CSV (UTF-8) o un respaldo .ZIP.")
        }

        // 1. Bloqueo inmediato si el usuario selecciona un PDF (%PDF-)
        val isPdf = rawBytes.size >= 4 &&
                rawBytes[0] == 0x25.toByte() &&
                rawBytes[1] == 0x50.toByte() &&
                rawBytes[2] == 0x44.toByte() &&
                rawBytes[3] == 0x46.toByte()
        if (isPdf) {
            throw IllegalArgumentException("Seleccionaste un archivo PDF. Sube únicamente un archivo .CSV o un respaldo .ZIP.")
        }

        // 2. Detectar archivo ZIP por firma completa de 4 bytes
        val isZip = rawBytes.size >= 4 &&
                rawBytes[0] == 0x50.toByte() &&
                rawBytes[1] == 0x4B.toByte() &&
                (
                        (rawBytes[2] == 0x03.toByte() && rawBytes[3] == 0x04.toByte()) ||
                                (rawBytes[2] == 0x05.toByte() && rawBytes[3] == 0x06.toByte()) ||
                                (rawBytes[2] == 0x07.toByte() && rawBytes[3] == 0x08.toByte())
                        )
        if (!isZip) {
            val decodedCsv = rawBytes.toString(Charsets.UTF_8)
            val sample = decodedCsv.take(1000)
            val invalidChars = sample.count { it == '\u0000' || it == '\uFFFD' }
            if (decodedCsv.isBlank() || sample.contains('\u0000') || (sample.isNotEmpty() && invalidChars.toDouble() / sample.length > 0.05)) {
                throw IllegalArgumentException("El archivo no es un CSV válido. Verifica que esté guardado en formato .CSV (UTF-8) o .ZIP.")
            }
            return RestoredBackupBundle(
                csvContent = decodedCsv,
                imageUriMap = emptyMap(),
                businessConfig = null,
                isZipArchive = false
            )
        }

        val imagesDir = File(context.filesDir, "bambu_images")
        if (!imagesDir.exists()) imagesDir.mkdirs()

        val extractedImages = mutableMapOf<String, String>()
        val extractedImageFiles = mutableListOf<File>()
        var csvText = ""
        var configJsonText: String? = null
        var profilesJsonText: String? = null
        var heldOrdersJsonText: String? = null
        var ordersJsonText: String? = null
        var cashMovementsJsonText: String? = null
        var rolesJsonText: String? = null
        var usersJsonText: String? = null
        var cashShiftsJsonText: String? = null
        var looksLikeOfficeDoc = false

        try {
            ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zipIn ->
                var entry = zipIn.nextEntry
                while (entry != null) {
                    val entryName = entry.name
                    if (!entry.isDirectory) {
                        when {
                            entryName.equals("[Content_Types].xml", ignoreCase = true) ||
                                    entryName.startsWith("xl/", ignoreCase = true) ||
                                    entryName.startsWith("word/", ignoreCase = true) ||
                                    entryName.startsWith("ppt/", ignoreCase = true) -> {
                                looksLikeOfficeDoc = true
                            }
                            entryName.startsWith("images/") -> {
                                val destFile = File(imagesDir, "restored_${UUID.randomUUID()}.jpg")
                                FileOutputStream(destFile).use { out ->
                                    zipIn.copyTo(out)
                                }
                                extractedImageFiles.add(destFile)
                                extractedImages[entryName] = Uri.fromFile(destFile).toString()
                            }
                            entryName.equals("inventario.csv", ignoreCase = true) ||
                                    entryName.endsWith("/inventario.csv", ignoreCase = true) -> {
                                csvText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("config_comercio.json", ignoreCase = true) ||
                                    entryName.endsWith("/config_comercio.json", ignoreCase = true) -> {
                                configJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("technical_profiles.json", ignoreCase = true) ||
                                    entryName.endsWith("/technical_profiles.json", ignoreCase = true) -> {
                                profilesJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("held_orders.json", ignoreCase = true) ||
                                    entryName.endsWith("/held_orders.json", ignoreCase = true) -> {
                                heldOrdersJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("orders.json", ignoreCase = true) ||
                                    entryName.endsWith("/orders.json", ignoreCase = true) -> {
                                ordersJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("cash_movements.json", ignoreCase = true) ||
                                    entryName.endsWith("/cash_movements.json", ignoreCase = true) -> {
                                cashMovementsJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("roles.json", ignoreCase = true) ||
                                    entryName.endsWith("/roles.json", ignoreCase = true) -> {
                                rolesJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("users.json", ignoreCase = true) ||
                                    entryName.endsWith("/users.json", ignoreCase = true) -> {
                                usersJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                            entryName.equals("cash_shifts.json", ignoreCase = true) ||
                                    entryName.endsWith("/cash_shifts.json", ignoreCase = true) -> {
                                cashShiftsJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                            }
                        }
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
            }
        } catch (e: Exception) {
            extractedImageFiles.forEach { it.delete() }
            throw e
        }

        // 3. Bloquear documentos de Office (.xlsx/.docx/.pptx) o ZIP ajenos
        if (looksLikeOfficeDoc) {
            extractedImageFiles.forEach { it.delete() }
            throw IllegalArgumentException("Seleccionaste un archivo de Office (.xlsx/.docx/.pptx). Sube únicamente un .CSV (UTF-8) o un respaldo .ZIP de Bambú POS.")
        }
        if (csvText.isBlank() &&
            configJsonText == null &&
            profilesJsonText == null &&
            heldOrdersJsonText == null &&
            ordersJsonText == null &&
            cashMovementsJsonText == null &&
            rolesJsonText == null &&
            usersJsonText == null &&
            cashShiftsJsonText == null
        ) {
            extractedImageFiles.forEach { it.delete() }
            throw IllegalArgumentException("El archivo .ZIP no es un respaldo válido de Bambú POS.")
        }

        val restoredConfig = configJsonText?.let { rawJson ->
            try {
                val obj = JSONObject(rawJson)
                val rawLogo = obj.optString("logoFile", "")
                val resolvedLogo = when {
                    rawLogo.startsWith("http://") || rawLogo.startsWith("https://") -> rawLogo
                    extractedImages.containsKey(rawLogo) -> extractedImages[rawLogo]
                    else -> null
                }
                RestoredBusinessConfig(
                    businessName = obj.optString("businessName", "BAMBU POS"),
                    businessTaxId = obj.optString("businessTaxId", ""),
                    businessPhone = obj.optString("businessPhone", ""),
                    businessInstagram = obj.optString("businessInstagram", ""),
                    businessAddress = obj.optString("businessAddress", ""),
                    adminPassword = obj.optString("adminPassword", SeedDataHelper.DEFAULT_ADMIN_PASSWORD)
                        .ifBlank { SeedDataHelper.DEFAULT_ADMIN_PASSWORD },
                    logoUri = resolvedLogo,
                    themeMode = obj.optString("themeMode", "SYSTEM"),
                    brandPalette = obj.optString("brandPalette", "BAMBU_GREEN"),
                    blindShiftCloseEnabled = obj.optBoolean("blindShiftCloseEnabled", false)
                )
            } catch (_: Exception) {
                null
            }
        }

        val restoredProfiles = profilesJsonText?.let { raw ->
            technicalProfilesFromJson(raw).map { rec ->
                val remapped = remapPetPhotosFromZip(rec.profileType, rec.profileJson, extractedImages)
                if (remapped != rec.profileJson) rec.copy(profileJson = remapped) else rec
            }
        } ?: emptyList()

        val restoredHeldOrders = heldOrdersJsonText?.let { raw ->
            heldOrdersFromJson(raw).map { held ->
                val remapped = remapPetPhotosFromZip(held.profileType, held.profileSnapshotJson, extractedImages)
                if (remapped != held.profileSnapshotJson) held.copy(profileSnapshotJson = remapped) else held
            }
        } ?: emptyList()

        val restoredOrders = ordersJsonText?.let { raw ->
            ordersFromJson(raw).map { order ->
                val remapped = remapPetPhotosFromZip(order.profileType, order.profileSnapshotJson, extractedImages)
                if (remapped != order.profileSnapshotJson) order.copy(profileSnapshotJson = remapped) else order
            }
        } ?: emptyList()

        val restoredCashMovements = cashMovementsJsonText?.let { raw ->
            cashMovementsFromJson(raw)
        } ?: emptyList()

        return RestoredBackupBundle(
            csvContent = csvText,
            imageUriMap = extractedImages,
            businessConfig = restoredConfig,
            technicalProfiles = restoredProfiles,
            heldOrders = restoredHeldOrders,
            orders = restoredOrders,
            cashMovements = restoredCashMovements,
            isZipArchive = true,
            hasTechnicalProfilesFile = profilesJsonText != null,
            hasHeldOrdersFile = heldOrdersJsonText != null,
            hasOrdersFile = ordersJsonText != null,
            hasCashMovementsFile = cashMovementsJsonText != null,
            roles = rolesJsonText?.let { rolesFromJson(it) } ?: emptyList(),
            users = usersJsonText?.let { usersFromJson(it) } ?: emptyList(),
            cashShifts = cashShiftsJsonText?.let { cashShiftsFromJson(it) } ?: emptyList(),
            hasRolesFile = rolesJsonText != null,
            hasUsersFile = usersJsonText != null,
            hasCashShiftsFile = cashShiftsJsonText != null
        )
    }

    fun technicalProfilesToJson(profiles: List<TechnicalProfileRecord>): String {
        val array = JSONArray()
        profiles.forEach { rec ->
            val obj = JSONObject().apply {
                put("id", rec.id)
                put("profileType", rec.profileType)
                put("profileKey", rec.profileKey)
                put("displayName", rec.displayName)
                put("ownerName", rec.ownerName)
                put("ownerPhone", rec.ownerPhone)
                put("profileJson", rec.profileJson)
                put("alertDate", rec.alertDate)
                put("alertKm", rec.alertKm)
                put("createdAt", rec.createdAt)
                put("updatedAt", rec.updatedAt)
                put("isSynced", rec.isSynced)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun technicalProfilesFromJson(rawJson: String): List<TechnicalProfileRecord> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<TechnicalProfileRecord>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val pType = obj.optString("profileType", "").trim()
                val pKey = obj.optString("profileKey", "").trim()
                if (pType.isBlank() || pType.equals(TechnicalProfileType.NONE.code, ignoreCase = true) || pKey.isBlank()) {
                    continue
                }
                val now = System.currentTimeMillis()
                list.add(
                    TechnicalProfileRecord(
                        id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        profileType = pType,
                        profileKey = pKey,
                        displayName = obj.optString("displayName", ""),
                        ownerName = obj.optString("ownerName", ""),
                        ownerPhone = obj.optString("ownerPhone", ""),
                        profileJson = obj.optString("profileJson", ""),
                        alertDate = obj.optString("alertDate", ""),
                        alertKm = obj.optString("alertKm", ""),
                        createdAt = obj.optLong("createdAt", now),
                        updatedAt = obj.optLong("updatedAt", now),
                        isSynced = obj.optBoolean("isSynced", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun heldOrdersToJson(orders: List<HeldOrder>): String {
        val array = JSONArray()
        orders.forEach { order ->
            val itemsArray = JSONArray()
            order.items.forEach { item ->
                val itemObj = JSONObject().apply {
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
            val orderObj = JSONObject().apply {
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
        return array.toString(2)
    }

    fun heldOrdersFromJson(rawJson: String): List<HeldOrder> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<HeldOrder>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemsJson = obj.optJSONArray("items") ?: JSONArray()
                val itemsList = mutableListOf<HeldOrderItem>()
                for (j in 0 until itemsJson.length()) {
                    val itemObj = itemsJson.getJSONObject(j)
                    itemsList.add(
                        HeldOrderItem(
                            productId = itemObj.optString("productId", ""),
                            productName = itemObj.optString("productName", ""),
                            variantId = itemObj.optString("variantId", "").ifBlank { null },
                            variantName = itemObj.optString("variantName", "").ifBlank { null },
                            unitPriceUSD = itemObj.optDouble("unitPriceUSD", 0.0),
                            quantity = itemObj.optDouble("quantity", 1.0),
                            notes = itemObj.optString("notes", ""),
                            assignedStaffName = itemObj.optString("assignedStaffName", "")
                        )
                    )
                }
                val now = System.currentTimeMillis()
                list.add(
                    HeldOrder(
                        id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        label = obj.optString("label", ""),
                        customerName = obj.optString("customerName", ""),
                        customerPhone = obj.optString("customerPhone", ""),
                        status = obj.optString("status", HeldOrderStatus.WAITING.code),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", now),
                        updatedAt = obj.optLong("updatedAt", now),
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
    }

    fun ordersToJson(orders: List<Order>): String {
        val array = JSONArray()
        orders.forEach { order ->
            val itemsArray = JSONArray()
            order.items.forEach { item ->
                val itemObj = JSONObject().apply {
                    put("id", item.id)
                    put("productId", item.productId)
                    put("productName", item.productName)
                    put("priceUSD", item.priceUSD)
                    put("quantity", item.quantity)
                    put("variantId", item.variantId ?: "")
                    put("isService", item.isService)
                    put("staffName", item.staffName)
                    put("commissionUSD", item.commissionUSD)
                }
                itemsArray.put(itemObj)
            }
            val orderObj = JSONObject().apply {
                put("id", order.id)
                put("totalUSD", order.totalUSD)
                put("exchangeRateVES", order.exchangeRateVES)
                put("paidUsdCash", order.paidUsdCash)
                put("paidVesCash", order.paidVesCash)
                put("paidVesCard", order.paidVesCard)
                put("paidVesPagoMovil", order.paidVesPagoMovil)
                put("customerName", order.customerName)
                put("customerPhone", order.customerPhone)
                put("timestamp", order.timestamp)
                put("isCancelled", order.isCancelled)
                put("deliveryType", order.deliveryType)
                put("deliverySettlementMode", order.deliverySettlementMode)
                put("deliveryProviderName", order.deliveryProviderName)
                put("deliveryFeeUSD", order.deliveryFeeUSD)
                put("deliveryAddress", order.deliveryAddress)
                put("shiftId", order.shiftId)
                put("createdByUserId", order.createdByUserId)
                put("createdByUserName", order.createdByUserName)
                put("profileType", order.profileType)
                put("profileKey", order.profileKey)
                put("profileSnapshotJson", order.profileSnapshotJson)
                put("items", itemsArray)
            }
            array.put(orderObj)
        }
        return array.toString(2)
    }

    fun ordersFromJson(rawJson: String): List<Order> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<Order>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemsJson = obj.optJSONArray("items") ?: JSONArray()
                val itemsList = mutableListOf<OrderItem>()
                for (j in 0 until itemsJson.length()) {
                    val itemObj = itemsJson.getJSONObject(j)
                    itemsList.add(
                        OrderItem(
                            id = itemObj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                            productId = itemObj.optString("productId", ""),
                            productName = itemObj.optString("productName", ""),
                            priceUSD = itemObj.optDouble("priceUSD", 0.0),
                            quantity = itemObj.optDouble("quantity", 1.0),
                            variantId = itemObj.optString("variantId", "").ifBlank { null },
                            isService = itemObj.optBoolean("isService", false),
                            staffName = itemObj.optString("staffName", ""),
                            commissionUSD = itemObj.optDouble("commissionUSD", 0.0)
                        )
                    )
                }
                list.add(
                    Order(
                        id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        totalUSD = obj.optDouble("totalUSD", 0.0),
                        exchangeRateVES = obj.optDouble("exchangeRateVES", 0.0),
                        paidUsdCash = obj.optDouble("paidUsdCash", 0.0),
                        paidVesCash = obj.optDouble("paidVesCash", 0.0),
                        paidVesCard = obj.optDouble("paidVesCard", 0.0),
                        paidVesPagoMovil = obj.optDouble("paidVesPagoMovil", 0.0),
                        customerName = obj.optString("customerName", ""),
                        customerPhone = obj.optString("customerPhone", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        isCancelled = obj.optBoolean("isCancelled", false),
                        deliveryType = obj.optString("deliveryType", "NONE"),
                        deliverySettlementMode = obj.optString("deliverySettlementMode", "NONE"),
                        deliveryProviderName = obj.optString("deliveryProviderName", ""),
                        deliveryFeeUSD = obj.optDouble("deliveryFeeUSD", 0.0),
                        deliveryAddress = obj.optString("deliveryAddress", ""),
                        shiftId = obj.optString("shiftId", ""),
                        createdByUserId = obj.optString("createdByUserId", ""),
                        createdByUserName = obj.optString("createdByUserName", ""),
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
    }

    fun cashMovementsToJson(movements: List<CashMovement>): String {
        val array = JSONArray()
        movements.forEach { m ->
            val obj = JSONObject().apply {
                put("id", m.id)
                put("timestamp", m.timestamp)
                put("type", m.type)
                put("orderId", m.orderId ?: "")
                put("referenceLabel", m.referenceLabel)
                put("paymentMethod", m.paymentMethod)
                put("amountUSD", m.amountUSD)
                put("amountVES", m.amountVES)
                put("exchangeRateVES", m.exchangeRateVES)
                put("isCancelled", m.isCancelled)
                put("isSynced", m.isSynced)
                put("shiftId", m.shiftId)
                put("userId", m.userId)
                put("userName", m.userName)
                put("recipientId", m.recipientId)
                put("recipientName", m.recipientName)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun cashMovementsFromJson(rawJson: String): List<CashMovement> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<CashMovement>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    CashMovement(
                        id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        type = obj.optString("type", "MANUAL_EXPENSE"),
                        orderId = obj.optString("orderId", "").ifBlank { null },
                        referenceLabel = obj.optString("referenceLabel", ""),
                        paymentMethod = obj.optString("paymentMethod", "USD_CASH"),
                        amountUSD = obj.optDouble("amountUSD", 0.0),
                        amountVES = obj.optDouble("amountVES", 0.0),
                        exchangeRateVES = obj.optDouble("exchangeRateVES", 0.0),
                        isCancelled = obj.optBoolean("isCancelled", false),
                        isSynced = obj.optBoolean("isSynced", false),
                        shiftId = obj.optString("shiftId", ""),
                        userId = obj.optString("userId", ""),
                        userName = obj.optString("userName", ""),
                        recipientId = obj.optString("recipientId", ""),
                        recipientName = obj.optString("recipientName", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun rolesToJson(roles: List<RoleEntity>): String {
        val array = JSONArray()
        roles.forEach { role ->
            val obj = JSONObject().apply {
                put("id", role.id)
                put("name", role.name)
                put("permissionsCsv", role.permissionsCsv)
                put("isSystemRole", role.isSystemRole)
                put("isSynced", role.isSynced)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun rolesFromJson(rawJson: String): List<RoleEntity> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<RoleEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isBlank() || name.isBlank()) continue
                list.add(
                    RoleEntity(
                        id = id,
                        name = name,
                        permissionsCsv = obj.optString("permissionsCsv", ""),
                        isSystemRole = obj.optBoolean("isSystemRole", false),
                        isSynced = obj.optBoolean("isSynced", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun usersToJson(users: List<UserEntity>): String {
        val array = JSONArray()
        users.forEach { user ->
            val obj = JSONObject().apply {
                put("id", user.id)
                put("name", user.name)
                put("pinHash", user.pinHash)
                put("roleId", user.roleId)
                put("isActive", user.isActive)
                put("createdAt", user.createdAt)
                put("updatedAt", user.updatedAt)
                put("isSynced", user.isSynced)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun usersFromJson(rawJson: String): List<UserEntity> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<UserEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val pinHash = obj.optString("pinHash", "").trim()
                if (id.isBlank() || pinHash.isBlank()) continue
                val now = System.currentTimeMillis()
                list.add(
                    UserEntity(
                        id = id,
                        name = obj.optString("name", "").ifBlank { "Usuario" },
                        pinHash = pinHash,
                        roleId = obj.optString("roleId", "role_cashier"),
                        isActive = obj.optBoolean("isActive", true),
                        createdAt = obj.optLong("createdAt", now),
                        updatedAt = obj.optLong("updatedAt", now),
                        isSynced = obj.optBoolean("isSynced", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun cashShiftsToJson(shifts: List<CashShiftEntity>): String {
        val array = JSONArray()
        shifts.forEach { s ->
            val obj = JSONObject().apply {
                put("id", s.id)
                put("shiftNumber", s.shiftNumber)
                put("status", s.status)
                put("openedAt", s.openedAt)
                if (s.closedAt != null) put("closedAt", s.closedAt) else put("closedAt", JSONObject.NULL)
                put("openedByUserId", s.openedByUserId)
                put("openedByUserName", s.openedByUserName)
                put("closedByUserId", s.closedByUserId)
                put("closedByUserName", s.closedByUserName)
                put("openingUsdCash", s.openingUsdCash)
                put("openingVesCash", s.openingVesCash)
                put("expectedUsdCash", s.expectedUsdCash)
                put("expectedVesCash", s.expectedVesCash)
                put("expectedVesCard", s.expectedVesCard)
                put("expectedVesPagoMovil", s.expectedVesPagoMovil)
                put("countedUsdCash", s.countedUsdCash)
                put("countedVesCash", s.countedVesCash)
                put("countedVesCard", s.countedVesCard)
                put("countedVesPagoMovil", s.countedVesPagoMovil)
                put("diffUsdCash", s.diffUsdCash)
                put("diffVesCash", s.diffVesCash)
                put("diffVesCard", s.diffVesCard)
                put("diffVesPagoMovil", s.diffVesPagoMovil)
                put("totalSalesUSD", s.totalSalesUSD)
                put("totalSurplusUSD", s.totalSurplusUSD)
                put("totalTipsUSD", s.totalTipsUSD)
                put("totalExpensesUSD", s.totalExpensesUSD)
                put("ordersCount", s.ordersCount)
                put("wasBlindClose", s.wasBlindClose)
                put("notes", s.notes)
                put("isSynced", s.isSynced)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun cashShiftsFromJson(rawJson: String): List<CashShiftEntity> {
        return try {
            val array = JSONArray(rawJson)
            val list = mutableListOf<CashShiftEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) continue
                val closedAtVal = if (obj.has("closedAt") && !obj.isNull("closedAt")) {
                    obj.optLong("closedAt")
                } else {
                    null
                }
                list.add(
                    CashShiftEntity(
                        id = id,
                        shiftNumber = obj.optInt("shiftNumber", 0),
                        status = obj.optString("status", "CLOSED"),
                        openedAt = obj.optLong("openedAt", System.currentTimeMillis()),
                        closedAt = closedAtVal,
                        openedByUserId = obj.optString("openedByUserId", ""),
                        openedByUserName = obj.optString("openedByUserName", ""),
                        closedByUserId = obj.optString("closedByUserId", ""),
                        closedByUserName = obj.optString("closedByUserName", ""),
                        openingUsdCash = obj.optDouble("openingUsdCash", 0.0),
                        openingVesCash = obj.optDouble("openingVesCash", 0.0),
                        expectedUsdCash = obj.optDouble("expectedUsdCash", 0.0),
                        expectedVesCash = obj.optDouble("expectedVesCash", 0.0),
                        expectedVesCard = obj.optDouble("expectedVesCard", 0.0),
                        expectedVesPagoMovil = obj.optDouble("expectedVesPagoMovil", 0.0),
                        countedUsdCash = obj.optDouble("countedUsdCash", 0.0),
                        countedVesCash = obj.optDouble("countedVesCash", 0.0),
                        countedVesCard = obj.optDouble("countedVesCard", 0.0),
                        countedVesPagoMovil = obj.optDouble("countedVesPagoMovil", 0.0),
                        diffUsdCash = obj.optDouble("diffUsdCash", 0.0),
                        diffVesCash = obj.optDouble("diffVesCash", 0.0),
                        diffVesCard = obj.optDouble("diffVesCard", 0.0),
                        diffVesPagoMovil = obj.optDouble("diffVesPagoMovil", 0.0),
                        totalSalesUSD = obj.optDouble("totalSalesUSD", 0.0),
                        totalSurplusUSD = obj.optDouble("totalSurplusUSD", 0.0),
                        totalTipsUSD = obj.optDouble("totalTipsUSD", 0.0),
                        totalExpensesUSD = obj.optDouble("totalExpensesUSD", 0.0),
                        ordersCount = obj.optInt("ordersCount", 0),
                        wasBlindClose = obj.optBoolean("wasBlindClose", false),
                        notes = obj.optString("notes", ""),
                        isSynced = obj.optBoolean("isSynced", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}