package com.bambufoodtruck.pos.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.bambufoodtruck.pos.R
import com.bambufoodtruck.pos.domain.Product
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InventoryExportHelper {

    fun exportAndOpenInventoryPdf(
        context: Context,
        businessName: String,
        businessTaxId: String,
        products: List<Product>,
        totalCostUSD: Double,
        totalRetailUSD: Double,
        logoUriString: String? = null
    ) {
        try {
            val pdfDocument = PdfDocument()
            val pageWidth = 792 // Tamaño Carta Horizontal (Landscape)
            val pageHeight = 612
            val margin = 36f
            var pageNumber = 1

            var page = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(25, 65, 45)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cardValuePaint = Paint().apply {
                color = Color.rgb(25, 65, 45)
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val profitValuePaint = Paint().apply {
                color = Color.rgb(22, 101, 52)
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 9.5f
            }
            val cardBgPaint = Paint().apply {
                color = Color.rgb(240, 244, 242)
                style = Paint.Style.FILL
            }
            val profitCardBgPaint = Paint().apply {
                color = Color.rgb(226, 244, 232)
                style = Paint.Style.FILL
            }
            val headerBgPaint = Paint().apply {
                color = Color.rgb(46, 107, 78)
                style = Paint.Style.FILL
            }
            val headerTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rowTextPaint = Paint().apply {
                color = Color.BLACK
                textSize = 8.5f
            }
            val profitRowPaint = Paint().apply {
                color = Color.rgb(22, 101, 52)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val lossRowPaint = Paint().apply {
                color = Color.rgb(185, 28, 28)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val boldRowPaint = Paint().apply {
                color = Color.BLACK
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            val dateStr = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date())

            // Encabezado Principal
            canvas.drawText("REPORTE DE VALORACIÓN DE INVENTARIO", margin, 44f, titlePaint)
            canvas.drawText(
                "$businessName  |  RIF: $businessTaxId  |  Generado: $dateStr",
                margin,
                62f,
                subtitlePaint
            )

            // Sello / Logo del Comercio estilo membrete (esquina superior derecha)
            val logoBitmap = loadLogoBitmap(context, logoUriString)
            if (logoBitmap != null) {
                val centerX = 728f
                val centerY = 44f
                val radius = 25f
                val destRect = RectF(
                    centerX - radius,
                    centerY - radius,
                    centerX + radius,
                    centerY + radius
                )
                val srcSize = minOf(logoBitmap.width, logoBitmap.height)
                val srcLeft = (logoBitmap.width - srcSize) / 2
                val srcTop = (logoBitmap.height - srcSize) / 2
                val srcRect = Rect(srcLeft, srcTop, srcLeft + srcSize, srcTop + srcSize)

                val clipPath = Path().apply {
                    addCircle(centerX, centerY, radius, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(
                    logoBitmap,
                    srcRect,
                    destRect,
                    Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                )
                canvas.restore()

                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(46, 107, 78)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                }
                canvas.drawCircle(centerX, centerY, radius, ringPaint)
            }

            // 3 Tarjetas Resumen: Capital Invertido | Valor en Venta | Ganancia Proyectada (%)
            val totalProfitUSD = totalRetailUSD - totalCostUSD
            val globalMarginText = if (totalCostUSD > 0.0) {
                val pct = (totalProfitUSD / totalCostUSD) * 100.0
                " (${String.format(Locale.US, "%.1f", pct)}%)"
            } else {
                ""
            }

            // Tarjeta 1: Capital Invertido
            canvas.drawRoundRect(36f, 76f, 266f, 122f, 8f, 8f, cardBgPaint)
            canvas.drawText("CAPITAL INVERTIDO", 48f, 94f, subtitlePaint)
            canvas.drawText(
                "$${String.format(Locale.US, "%.2f", totalCostUSD)} USD",
                48f,
                113f,
                cardValuePaint
            )

            // Tarjeta 2: Valor Estimado en Venta
            canvas.drawRoundRect(281f, 76f, 511f, 122f, 8f, 8f, cardBgPaint)
            canvas.drawText("VALOR ESTIMADO EN VENTA", 293f, 94f, subtitlePaint)
            canvas.drawText(
                "$${String.format(Locale.US, "%.2f", totalRetailUSD)} USD",
                293f,
                113f,
                cardValuePaint
            )

            // Tarjeta 3: Ganancia Proyectada y Porcentaje
            canvas.drawRoundRect(526f, 76f, 756f, 122f, 8f, 8f, profitCardBgPaint)
            canvas.drawText("GANANCIA PROYECTADA", 538f, 94f, subtitlePaint)
            canvas.drawText(
                "+$${String.format(Locale.US, "%.2f", totalProfitUSD)}$globalMarginText",
                538f,
                113f,
                profitValuePaint
            )

            fun drawTableHeader(targetCanvas: android.graphics.Canvas, topY: Float): Float {
                targetCanvas.drawRect(margin, topY, pageWidth - margin, topY + 22f, headerBgPaint)
                val textY = topY + 15f
                targetCanvas.drawText("SKU", 40f, textY, headerTextPaint)
                targetCanvas.drawText("PRODUCTO", 94f, textY, headerTextPaint)
                targetCanvas.drawText("CATEGORÍA", 236f, textY, headerTextPaint)
                targetCanvas.drawText("CANT.", 306f, textY, headerTextPaint)
                targetCanvas.drawText("COSTO U.", 360f, textY, headerTextPaint)
                targetCanvas.drawText("INVERSIÓN", 416f, textY, headerTextPaint)
                targetCanvas.drawText("P. VENTA", 478f, textY, headerTextPaint)
                targetCanvas.drawText("VAL. VENTA", 536f, textY, headerTextPaint)
                targetCanvas.drawText("GAN. NETA", 602f, textY, headerTextPaint)
                targetCanvas.drawText("% GAN.", 678f, textY, headerTextPaint)
                return topY + 38f
            }

            var yPos = drawTableHeader(canvas, 136f)

            for (product in products) {
                if (yPos > pageHeight - 55f) {
                    pdfDocument.finishPage(page)
                    pageNumber++
                    page = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    canvas = page.canvas
                    yPos = drawTableHeader(canvas, 40f)
                }

                val skuText = (product.barcode ?: "-").take(8)
                val nameText = if (product.variants.isNotEmpty()) {
                    "${product.name} (${product.variants.size} var.)"
                } else {
                    product.name
                }.take(21)
                val catText = product.category.take(10)
                val qtyDisplay = if (product.variants.isNotEmpty()) {
                    "${product.variants.sumOf { it.stockQuantity }.toInt()} ${product.unitOfMeasure}"
                } else if (product.trackStock) {
                    "${product.stockQuantity.toInt()} ${product.unitOfMeasure}"
                } else {
                    "Sin ctrl."
                }

                val netProfit = product.totalInventoryRetailUSD - product.totalInventoryCostUSD
                val netProfitText = when {
                    netProfit > 0.0 -> "+$${String.format(Locale.US, "%.2f", netProfit)}"
                    netProfit < 0.0 -> "-$${String.format(Locale.US, "%.2f", kotlin.math.abs(netProfit))}"
                    else -> "$0.00"
                }
                val netProfitPaint = when {
                    netProfit > 0.0 -> profitRowPaint
                    netProfit < 0.0 -> lossRowPaint
                    else -> rowTextPaint
                }

                val effectiveCost = if (product.totalInventoryCostUSD > 0.0) product.totalInventoryCostUSD else product.unitCostUSD
                val effectiveRetail = if (product.totalInventoryRetailUSD > 0.0) product.totalInventoryRetailUSD else product.priceUSD
                val marginText = if (effectiveCost > 0.0 && effectiveRetail > 0.0) {
                    val pct = ((effectiveRetail - effectiveCost) / effectiveCost) * 100.0
                    "${String.format(Locale.US, "%.1f", pct)}%"
                } else {
                    "-"
                }

                canvas.drawText(skuText, 40f, yPos, rowTextPaint)
                canvas.drawText(nameText, 94f, yPos, rowTextPaint)
                canvas.drawText(catText, 236f, yPos, rowTextPaint)
                canvas.drawText(qtyDisplay, 306f, yPos, rowTextPaint)
                canvas.drawText("$${String.format(Locale.US, "%.2f", product.unitCostUSD)}", 360f, yPos, rowTextPaint)
                canvas.drawText("$${String.format(Locale.US, "%.2f", product.totalInventoryCostUSD)}", 416f, yPos, rowTextPaint)
                canvas.drawText("$${String.format(Locale.US, "%.2f", product.priceUSD)}", 478f, yPos, rowTextPaint)
                canvas.drawText("$${String.format(Locale.US, "%.2f", product.totalInventoryRetailUSD)}", 536f, yPos, rowTextPaint)
                canvas.drawText(netProfitText, 602f, yPos, netProfitPaint)
                canvas.drawText(marginText, 678f, yPos, if (marginText != "-") profitRowPaint else rowTextPaint)

                canvas.drawLine(margin, yPos + 5f, pageWidth - margin, yPos + 5f, linePaint)
                yPos += 20f
            }

            // Fila de Totales Finales
            yPos += 6f
            val totalNetProfitText = when {
                totalProfitUSD > 0.0 -> "+$${String.format(Locale.US, "%.2f", totalProfitUSD)}"
                totalProfitUSD < 0.0 -> "-$${String.format(Locale.US, "%.2f", kotlin.math.abs(totalProfitUSD))}"
                else -> "$0.00"
            }
            val totalMarginSummary = if (totalCostUSD > 0.0) {
                "${String.format(Locale.US, "%.1f", (totalProfitUSD / totalCostUSD) * 100.0)}%"
            } else {
                "-"
            }
            canvas.drawText("TOTALES GENERALES (${products.size} productos):", 40f, yPos, boldRowPaint)
            canvas.drawText("$${String.format(Locale.US, "%.2f", totalCostUSD)}", 416f, yPos, boldRowPaint)
            canvas.drawText("$${String.format(Locale.US, "%.2f", totalRetailUSD)}", 536f, yPos, boldRowPaint)
            canvas.drawText(totalNetProfitText, 602f, yPos, profitRowPaint)
            canvas.drawText(totalMarginSummary, 678f, yPos, profitRowPaint)

            pdfDocument.finishPage(page)

            val pdfFile = File(context.cacheDir, "Reporte_Inventario_BambuPOS.pdf")
            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            try {
                context.startActivity(viewIntent)
            } catch (_: ActivityNotFoundException) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Abrir o Compartir Reporte PDF"))
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Error al generar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadLogoBitmap(context: Context, logoUriString: String?): Bitmap? {
        if (!logoUriString.isNullOrBlank()) {
            try {
                val uri = logoUriString.toUri()
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (decoded != null) return decoded
            } catch (_: Exception) {
                // Si el permiso del URI expiró, continúa hacia el logo predeterminado
            }
        }
        return try {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_bambu_logo) ?: return null
            val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 120
            val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 120
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val tempCanvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, tempCanvas.width, tempCanvas.height)
            drawable.draw(tempCanvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun exportAndShareCsvTemplate(context: Context, csvContent: String) {
        shareCsvFile(
            context = context,
            fileName = "Plantilla_Inventario_Excel.csv",
            subject = "Plantilla de Inventario Bambú POS",
            chooserTitle = "Abrir en Excel / Sheets o Compartir Plantilla",
            csvContent = csvContent
        )
    }

    fun exportAndShareCsvBackup(context: Context, csvContent: String) {
        shareCsvFile(
            context = context,
            fileName = "Respaldo_Inventario_BambuPOS.csv",
            subject = "Respaldo de Inventario Bambú POS",
            chooserTitle = "Guardar o Enviar Respaldo CSV",
            csvContent = csvContent
        )
    }

    private fun shareCsvFile(
        context: Context,
        fileName: String,
        subject: String,
        chooserTitle: String,
        csvContent: String
    ) {
        try {
            val csvFile = File(context.cacheDir, fileName)
            csvFile.writeText(csvContent, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                csvFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        } catch (e: Exception) {
            Toast.makeText(context, "Error al generar CSV: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}