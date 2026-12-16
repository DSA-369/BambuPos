package com.bambufoodtruck.pos.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.bambufoodtruck.pos.presentation.pos.PosUiState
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
    val brandPalette: String = "BAMBU_GREEN"
)

data class RestoredBackupBundle(
    val csvContent: String,
    val imageUriMap: Map<String, String>,
    val businessConfig: RestoredBusinessConfig?
)

object BackupHelper {

    fun exportAndShareFullBackupZip(context: Context, state: PosUiState) {
        try {
            val zipFile = File(context.cacheDir, "Respaldo_Completo_BambuPOS.zip")
            val addedZipEntries = mutableSetOf<String>()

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
                    put("adminPassword", state.editAdminPassword)
                    put("logoFile", logoRef)
                    put("themeMode", state.themeMode.name)
                    put("brandPalette", state.brandPalette.name)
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
            val bytes = context.contentResolver.openInputStream(uriString.toUri())?.use {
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

    fun readBackupFromUri(context: Context, uri: Uri): RestoredBackupBundle {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use {
            it.readBytes()
        } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")

        // 1. Bloqueo inmediato si el usuario selecciona un PDF (%PDF-)
        val isPdf = rawBytes.size >= 4 &&
                rawBytes[0] == 0x25.toByte() &&
                rawBytes[1] == 0x50.toByte() &&
                rawBytes[2] == 0x44.toByte() &&
                rawBytes[3] == 0x46.toByte()
        if (isPdf) {
            throw IllegalArgumentException("Seleccionaste un archivo PDF. Sube únicamente un archivo .CSV o un respaldo .ZIP.")
        }

        // 2. Detectar si es archivo ZIP (firma PK: 0x50 0x4B)
        val isZip = rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()
        if (!isZip) {
            val decodedCsv = rawBytes.toString(Charsets.UTF_8)
            val sample = decodedCsv.take(1000)
            val invalidChars = sample.count { it == '\u0000' || it == '\uFFFD' }
            if (sample.contains('\u0000') || (sample.isNotEmpty() && invalidChars.toDouble() / sample.length > 0.05)) {
                throw IllegalArgumentException("El archivo no es un CSV válido. Verifica que esté guardado en formato .CSV (UTF-8) o .ZIP.")
            }
            return RestoredBackupBundle(
                csvContent = decodedCsv,
                imageUriMap = emptyMap(),
                businessConfig = null
            )
        }

        val imagesDir = File(context.filesDir, "bambu_images")
        if (!imagesDir.exists()) imagesDir.mkdirs()

        val extractedImages = mutableMapOf<String, String>()
        var csvText = ""
        var configJsonText: String? = null

        ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zipIn ->
            var entry = zipIn.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory) {
                    when {
                        entryName.startsWith("images/") -> {
                            val destFile = File(imagesDir, "restored_${UUID.randomUUID()}.jpg")
                            FileOutputStream(destFile).use { out ->
                                zipIn.copyTo(out)
                            }
                            extractedImages[entryName] = Uri.fromFile(destFile).toString()
                        }
                        entryName.endsWith("inventario.csv", ignoreCase = true) -> {
                            csvText = zipIn.readBytes().toString(Charsets.UTF_8)
                        }
                        entryName.endsWith("config_comercio.json", ignoreCase = true) -> {
                            configJsonText = zipIn.readBytes().toString(Charsets.UTF_8)
                        }
                    }
                }
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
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
                    adminPassword = obj.optString("adminPassword", "1234"),
                    logoUri = resolvedLogo,
                    themeMode = obj.optString("themeMode", "SYSTEM"),
                    brandPalette = obj.optString("brandPalette", "BAMBU_GREEN")
                )
            } catch (_: Exception) {
                null
            }
        }

        return RestoredBackupBundle(
            csvContent = csvText,
            imageUriMap = extractedImages,
            businessConfig = restoredConfig
        )
    }
}