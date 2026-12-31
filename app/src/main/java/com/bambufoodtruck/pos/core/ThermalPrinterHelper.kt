package com.bambufoodtruck.pos.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

data class PrintLineItem(
    val name: String,
    val quantity: Double,
    val unitPriceUSD: Double,
    val subtotalUSD: Double,
    val isWeightItem: Boolean = false
)

data class TicketPrintPayload(
    val businessName: String,
    val taxId: String,
    val phone: String,
    val instagram: String,
    val address: String,
    val orderShortId: String,
    val formattedDate: String,
    val customerName: String,
    val items: List<PrintLineItem>,
    val paymentLines: List<Pair<String, String>>,
    val totalUSD: Double,
    val exchangeRateVES: Double,
    val totalVES: Double,
    val isCancelled: Boolean = false,
    val paperWidthMm: Int = 58,
    val deliveryType: String = "NONE",
    val deliverySettlementMode: String = "NONE",
    val deliveryProviderName: String = "",
    val deliveryFeeUSD: Double = 0.0,
    val deliveryAddress: String = "",
    val technicalProfileLines: List<String> = emptyList(),
    val footerReminderLines: List<String> = emptyList(),
    val changeLines: List<Pair<String, String>> = emptyList(),
    val tipUSD: Double = 0.0,
    val shiftLabel: String = "",
    val cashierName: String = ""
)

object ThermalPrinterHelper {

    const val SIMULATOR_ADDRESS = "SIMULATOR"
    const val SIMULATOR_NAME = "Simulador en Pantalla (Sin Impresora)"

    // UUID estándar Serial Port Profile (SPP) para impresoras térmicas ESC/POS
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // UUIDs GATT BLE para mini impresoras térmicas MX10 / Cat-Printer
    private val CAT_SERVICE_PRIMARY: UUID = UUID.fromString("0000ae30-0000-1000-8000-00805f9b34fb")
    private val CAT_CHAR_WRITE_PRIMARY: UUID = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
    private val CAT_SERVICE_ALT: UUID = UUID.fromString("0000ff30-0000-1000-8000-00805f9b34fb")
    private val CAT_CHAR_WRITE_ALT: UUID = UUID.fromString("0000ff02-0000-1000-8000-00805f9b34fb")

    // Comandos ESC/POS estándar
    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val CMD_TEXT_NORMAL = byteArrayOf(0x1D, 0x21, 0x00)
    private val CMD_TEXT_DOUBLE = byteArrayOf(0x1D, 0x21, 0x11)
    private val CMD_FEED_AND_CUT = byteArrayOf(0x1B, 0x64, 0x04, 0x1D, 0x56, 0x42, 0x00)

    fun hasBluetoothPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): List<PairedPrinterDevice> {
        if (!hasBluetoothPermissions(context)) return emptyList()
        val adapter = getBluetoothAdapter(context) ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        return adapter.bondedDevices
            ?.map { device ->
                PairedPrinterDevice(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Dispositivo Bluetooth",
                    address = device.address
                )
            }
            ?.sortedBy { it.name.lowercase(Locale.getDefault()) }
            ?: emptyList()
    }

    /**
     * Genera la vista previa exacta en texto monoespaciado (32 col para 58mm / 48 col para 80mm).
     */
    fun buildTicketPreviewText(payload: TicketPrintPayload): String {
        val cols = if (payload.paperWidthMm >= 80) 48 else 32
        val sb = StringBuilder()

        fun addCentered(text: String) {
            wrapText(text, cols).forEach { line ->
                val pad = ((cols - line.length) / 2).coerceAtLeast(0)
                sb.appendLine(" ".repeat(pad) + line)
            }
        }

        fun addLine(text: String = "") {
            sb.appendLine(sanitizeForEscPos(text))
        }

        addCentered(payload.businessName.ifBlank { "BAMBU POS" }.uppercase(Locale.US))
        if (payload.taxId.isNotBlank()) addCentered("RIF: ${payload.taxId}")
        if (payload.phone.isNotBlank()) addCentered("Tel: ${payload.phone}")
        if (payload.instagram.isNotBlank()) addCentered("IG: ${payload.instagram}")
        if (payload.address.isNotBlank()) addCentered(payload.address)

        addLine(divider(cols))
        addCentered("NOTA DE ENTREGA / CONTROL INTERNO")
        val headerOrder = "ORDEN #${payload.orderShortId.uppercase(Locale.US)}"
        addLine(formatTwoColumns(headerOrder, payload.formattedDate, cols))
        if (payload.customerName.isNotBlank()) {
            wrapText("Cliente: ${payload.customerName}", cols).forEach { addLine(it) }
        }
        if (payload.shiftLabel.isNotBlank() || payload.cashierName.isNotBlank()) {
            val shiftPart = payload.shiftLabel.takeIf { it.isNotBlank() }?.let { "Turno $it" }
            val cashierPart = payload.cashierName.takeIf { it.isNotBlank() }?.let { "Cajero: $it" }
            val metaLine = listOfNotNull(shiftPart, cashierPart).joinToString(" | ")
            wrapText(metaLine, cols).forEach { addLine(it) }
        }
        if (payload.deliveryType != "NONE" && payload.deliveryType.isNotBlank()) {
            addLine("Modalidad: DELIVERY")
            if (payload.deliveryProviderName.isNotBlank()) {
                val roleLabel = if (payload.deliveryType == "IN_HOUSE") "Repartidor" else "App Delivery"
                wrapText("$roleLabel: ${payload.deliveryProviderName}", cols).forEach { addLine(it) }
            }
            if (payload.deliveryAddress.isNotBlank()) {
                wrapText("Dir: ${payload.deliveryAddress}", cols).forEach { addLine(it) }
            }
        }
        if (payload.technicalProfileLines.isNotEmpty()) {
            addLine(divider(cols))
            payload.technicalProfileLines.forEach { profileLine ->
                wrapText(profileLine, cols).forEach { addLine(it) }
            }
        }
        addLine(divider(cols))

        payload.items.forEach { item ->
            val isWeighted = item.isWeightItem || (item.quantity % 1.0 != 0.0)
            val qtyPrefix = if (isWeighted) {
                if (item.quantity < 1.0) {
                    "${kotlin.math.round(item.quantity * 1000.0).toInt()} g:"
                } else {
                    "${String.format(Locale.US, "%.3f", item.quantity)} Kg:"
                }
            } else {
                "x${item.quantity.toInt()}:"
            }

            wrapText("$qtyPrefix ${item.name}", cols).forEach { addLine(it) }

            val unitDetail = if (isWeighted) {
                "  Precio x kilo: $${String.format(Locale.US, "%.2f", item.unitPriceUSD)}"
            } else {
                "  ($${String.format(Locale.US, "%.2f", item.unitPriceUSD)}/u)"
            }
            val subtotalStr = "$${String.format(Locale.US, "%.2f", item.subtotalUSD)}"
            addLine(formatTwoColumns(unitDetail, subtotalStr, cols))
        }

        addLine(divider(cols))
        if (payload.deliveryType != "NONE" && payload.deliveryType.isNotBlank()) {
            val subProd = (payload.totalUSD - payload.deliveryFeeUSD).coerceAtLeast(0.0)
            val feeLabel = when {
                payload.deliverySettlementMode == "CUSTOMER_PAYS" -> "PAGA CLIENTE"
                payload.deliveryFeeUSD > 0.0 -> "$${String.format(Locale.US, "%.2f", payload.deliveryFeeUSD)}"
                else -> "GRATIS ($0.00)"
            }
            addLine(formatTwoColumns("Subtotal Prod.:", "$${String.format(Locale.US, "%.2f", subProd)}", cols))
            addLine(formatTwoColumns("Envio Delivery:", feeLabel, cols))
        }
        addLine(formatTwoColumns("TOTAL USD:", "$${String.format(Locale.US, "%.2f", payload.totalUSD)}", cols))
        addLine(formatTwoColumns("TOTAL BS:", "Bs. ${String.format(Locale.US, "%.2f", payload.totalVES)}", cols))
        addLine(formatTwoColumns("Tasa BCV/Ref:", "Bs. ${String.format(Locale.US, "%.2f", payload.exchangeRateVES)}", cols))

        if (payload.paymentLines.isNotEmpty()) {
            addLine(divider(cols))
            addLine("Pagos:")
            payload.paymentLines.forEach { (label, amountStr) ->
                addLine(formatTwoColumns("- $label:", amountStr, cols))
            }
        }
        if (payload.changeLines.isNotEmpty()) {
            addLine("Vuelto entregado:")
            payload.changeLines.forEach { (label, amountStr) ->
                addLine(formatTwoColumns("- $label:", amountStr, cols))
            }
        }

        val statusText = if (payload.isCancelled) "ANULADA" else "PAGADO"
        addLine(formatTwoColumns("Estado:", statusText, cols))

        addLine(divider(cols))
        if (payload.tipUSD > 0.009) {
            addCentered("Gracias por tu propina de: $${String.format(Locale.US, "%.2f", payload.tipUSD)}")
        }
        addCentered("Gracias por su compra!")
        addCentered("Bambu POS")
        if (payload.footerReminderLines.isNotEmpty()) {
            addLine(divider(cols))
            payload.footerReminderLines.forEach { reminderLine ->
                addCentered(reminderLine)
            }
        }

        return sb.toString().trimEnd()
    }

    @SuppressLint("MissingPermission")
    suspend fun printTicket(
        context: Context,
        printerAddress: String,
        payload: TicketPrintPayload
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (printerAddress.isBlank() || printerAddress == SIMULATOR_ADDRESS) {
            return@withContext Result.failure(IllegalStateException("Modo simulador activo."))
        }
        if (!hasBluetoothPermissions(context)) {
            return@withContext Result.failure(SecurityException("Faltan permisos de Bluetooth para imprimir."))
        }

        val adapter = getBluetoothAdapter(context)
            ?: return@withContext Result.failure(IllegalStateException("Este dispositivo no soporta Bluetooth."))

        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("El Bluetooth está apagado. Enciéndelo para imprimir."))
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(printerAddress)
        } catch (_: Exception) {
            return@withContext Result.failure(IllegalArgumentException("Dirección MAC de impresora inválida."))
        }

        val devName = device.name.orEmpty().uppercase(Locale.US)
        val isBleMiniPrinter = devName.startsWith("MX") ||
                devName.startsWith("GB0") ||
                devName.startsWith("GT0") ||
                devName.startsWith("MPT") ||
                device.type == BluetoothDevice.DEVICE_TYPE_LE

        if (isBleMiniPrinter) {
            return@withContext printViaBleCatPrinter(context, device, payload)
        }

        val sppResult = printViaClassicSpp(context, adapter, device, payload)
        if (sppResult.isSuccess) {
            return@withContext sppResult
        }

        // Respaldo automático BLE si el dispositivo no respondió por Bluetooth Clásico
        printViaBleCatPrinter(context, device, payload)
    }

    @SuppressLint("MissingPermission")
    private fun printViaClassicSpp(
        context: Context,
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        payload: TicketPrintPayload
    ): Result<Unit> {
        var socket: BluetoothSocket? = null
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            ) {
                if (adapter.isDiscovering) {
                    adapter.cancelDiscovery()
                }
            }
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()

            val bytes = buildTicketBytes(payload)
            val outputStream = socket.outputStream
            outputStream.write(bytes)
            outputStream.flush()

            Thread.sleep(300)
            Result.success(Unit)
        } catch (_: IOException) {
            Result.failure(IOException("No se pudo conectar con ${device.name ?: device.address}. Verifica que esté encendida."))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }
    }

    /**
     * Controlador BLE para mini impresoras térmicas MX10 / Cat-Printer (384 px de ancho).
     */
    @SuppressLint("MissingPermission")
    private suspend fun printViaBleCatPrinter(
        context: Context,
        device: BluetoothDevice,
        payload: TicketPrintPayload
    ): Result<Unit> {
        val connectedDeferred = CompletableDeferred<Boolean>()
        val servicesDeferred = CompletableDeferred<Boolean>()
        val mtuDeferred = CompletableDeferred<Int>()
        var negotiatedMtu = 23
        var writeAckDeferred: CompletableDeferred<Boolean>? = null

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                    connectedDeferred.complete(true)
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    connectedDeferred.complete(false)
                    servicesDeferred.complete(false)
                    writeAckDeferred?.complete(false)
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    negotiatedMtu = mtu
                }
                mtuDeferred.complete(negotiatedMtu)
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                servicesDeferred.complete(status == BluetoothGatt.GATT_SUCCESS)
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                writeAckDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            }
        }

        val gatt: BluetoothGatt = try {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: Exception) {
            return Result.failure(IOException("Error iniciando BLE con ${device.name ?: "MX10"}: ${e.message}"))
        } ?: return Result.failure(IOException("No se pudo abrir canal BLE con ${device.name ?: "MX10"}."))

        return try {
            val isConnected = withTimeoutOrNull(8000L) { connectedDeferred.await() } == true
            if (!isConnected) {
                return Result.failure(
                    IOException("No se pudo conectar con ${device.name ?: "MX10"}. Verifica que esté encendida y cierra apps como Fun Print.")
                )
            }

            gatt.requestMtu(247)
            withTimeoutOrNull(1500L) { mtuDeferred.await() }

            gatt.discoverServices()
            val discovered = withTimeoutOrNull(5000L) { servicesDeferred.await() } == true
            if (!discovered) {
                return Result.failure(IOException("No se pudieron leer los servicios BLE de ${device.name ?: "MX10"}."))
            }

            val writeChar = findCatWriteCharacteristic(gatt)
                ?: return Result.failure(IOException("Impresora ${device.name ?: "MX10"} sin canal de impresión compatible."))

            val ticketText = buildTicketPreviewText(payload.copy(paperWidthMm = 58))
            val ticketBitmap = renderTicketBitmap384(ticketText)
            val streamBytes = buildCatPrinterCommandStream(ticketBitmap)
            ticketBitmap.recycle()

            val supportsNoResponse =
                (writeChar.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
            val writeType = if (supportsNoResponse) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }

            val chunkSize = (negotiatedMtu - 3).coerceIn(20, 180)
            var offset = 0
            while (offset < streamBytes.size) {
                val end = (offset + chunkSize).coerceAtMost(streamBytes.size)
                val chunk = streamBytes.copyOfRange(offset, end)

                val ack = CompletableDeferred<Boolean>()
                writeAckDeferred = ack

                val sent = writeCharacteristicCompat(gatt, writeChar, chunk, writeType)
                if (!sent) {
                    return Result.failure(IOException("Error enviando datos a ${device.name ?: "MX10"}."))
                }

                withTimeoutOrNull(500L) { ack.await() }
                if (supportsNoResponse) {
                    delay(8L)
                }
                offset = end
            }

            delay(450L)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                gatt.disconnect()
                gatt.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun findCatWriteCharacteristic(gatt: BluetoothGatt): BluetoothGattCharacteristic? {
        gatt.getService(CAT_SERVICE_PRIMARY)?.getCharacteristic(CAT_CHAR_WRITE_PRIMARY)?.let { return it }
        gatt.getService(CAT_SERVICE_ALT)?.getCharacteristic(CAT_CHAR_WRITE_ALT)?.let { return it }

        for (service in gatt.services) {
            for (characteristic in service.characteristics) {
                val uuidStr = characteristic.uuid.toString().lowercase(Locale.US)
                if (uuidStr.startsWith("0000ae01") || uuidStr.startsWith("0000ff02")) {
                    return characteristic
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun writeCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
        writeType: Int
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(characteristic, data, writeType) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        } else {
            characteristic.writeType = writeType
            characteristic.value = data
            gatt.writeCharacteristic(characteristic)
        }
    }

    /**
     * Renderiza el recibo monoespaciado de 32 columnas en un Bitmap de 384 px (ancho exacto MX10).
     */
    private fun renderTicketBitmap384(ticketText: String): Bitmap {
        val widthPx = 384
        val lines = ticketText.lines().ifEmpty { listOf("BAMBU POS") }

        val paint = Paint().apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 19.6f
            isAntiAlias = false
        }

        val lineHeight = 26
        val paddingTop = 14
        val paddingBottom = 18
        val totalHeight = (paddingTop + (lines.size * lineHeight) + paddingBottom).coerceAtLeast(64)

        val bitmap = Bitmap.createBitmap(widthPx, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var y = paddingTop + 20f
        for (line in lines) {
            // Micro-pasada horizontal y vertical para maximizar cobertura de puntos térmicos
            canvas.drawText(line, 2f, y, paint)
            canvas.drawText(line, 2.8f, y, paint)
            canvas.drawText(line, 2.4f, y + 0.5f, paint)
            y += lineHeight
        }
        return bitmap
    }

    private fun buildCatPrinterCommandStream(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()

        // 1. Calidad máxima (0xA4), energía térmica máxima (0xAF = 0x6800 LE), avance lento (0xBD) y modo gráfico (0xBE)
        out.write(buildCatPacket(0xA4.toByte(), byteArrayOf(0x35)))
        out.write(buildCatPacket(0xAF.toByte(), byteArrayOf(0x00, 0x68)))
        out.write(buildCatPacket(0xBD.toByte(), byteArrayOf(0x19)))
        out.write(buildCatPacket(0xBE.toByte(), byteArrayOf(0x00)))

        // 2. Inicio de trama térmica (0xA6)
        out.write(
            buildCatPacket(
                0xA6.toByte(),
                byteArrayOf(0xAA.toByte(), 0x55, 0x17, 0x38, 0x44, 0x5F, 0x5F, 0x5F, 0x44, 0x38, 0x2C)
            )
        )

        // 3. Conversión fila por fila (384 px = 48 bytes por línea, LSB-first)
        val width = bitmap.width
        val height = bitmap.height
        val rowPixels = IntArray(width)

        for (y in 0 until height) {
            bitmap.getPixels(rowPixels, 0, width, 0, y, width, 1)
            val lineBytes = ByteArray(48)
            for (x in 0 until 384) {
                val pixel = if (x < width) rowPixels[x] else Color.WHITE
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                val luminance = (r * 30 + g * 59 + b * 11) / 100
                if (luminance < 210) {
                    val byteIdx = x shr 3
                    val bitMask = 1 shl (x and 7)
                    lineBytes[byteIdx] = (lineBytes[byteIdx].toInt() or bitMask).toByte()
                }
            }
            out.write(buildCatPacket(0xA2.toByte(), lineBytes))
        }

        // 4. Avance de papel (0xA3) y cierre de trama (0xA6)
        repeat(3) {
            out.write(buildCatPacket(0xA3.toByte(), byteArrayOf(0x18, 0x00)))
        }
        out.write(
            buildCatPacket(
                0xA6.toByte(),
                byteArrayOf(0xAA.toByte(), 0x55, 0x17, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x17)
            )
        )

        return out.toByteArray()
    }

    private fun buildCatPacket(command: Byte, payload: ByteArray): ByteArray {
        val len = payload.size
        val packet = ByteArray(len + 8)
        packet[0] = 0x51
        packet[1] = 0x78
        packet[2] = command
        packet[3] = 0x00
        packet[4] = (len and 0xFF).toByte()
        packet[5] = ((len shr 8) and 0xFF).toByte()
        System.arraycopy(payload, 0, packet, 6, len)
        packet[len + 6] = computeCrc8(payload)
        packet[len + 7] = 0xFF.toByte()
        return packet
    }

    private fun computeCrc8(data: ByteArray): Byte {
        var crc = 0
        for (byte in data) {
            crc = crc xor (byte.toInt() and 0xFF)
            for (bit in 0 until 8) {
                crc = if ((crc and 0x80) != 0) {
                    ((crc shl 1) xor 0x07) and 0xFF
                } else {
                    (crc shl 1) and 0xFF
                }
            }
        }
        return crc.toByte()
    }

    fun buildSampleTestPayload(businessName: String, taxId: String, paperWidthMm: Int): TicketPrintPayload {
        return TicketPrintPayload(
            businessName = businessName.ifBlank { "BAMBU FOOD TRUCK" },
            taxId = taxId.ifBlank { "J-12345678-9" },
            phone = "0414-0000000",
            instagram = "@bambupos",
            address = "Prueba de Impresion ${paperWidthMm}mm",
            orderShortId = "TEST",
            formattedDate = "12/12/26 09:30 AM",
            customerName = "Cliente de Prueba",
            items = listOf(
                PrintLineItem("Yogurt Griego (Natural)", 1.0, 4.00, 4.00, isWeightItem = false),
                PrintLineItem("TOCINETA AHUMADA", 0.310, 12.99, 4.03, isWeightItem = true)
            ),
            paymentLines = listOf(
                "Efectivo USD" to "$5.00",
                "Punto de Venta" to "Bs. 2846.14"
            ),
            totalUSD = 8.03,
            exchangeRateVES = 939.32,
            totalVES = 7542.74,
            isCancelled = false,
            paperWidthMm = paperWidthMm
        )
    }

    private fun buildTicketBytes(payload: TicketPrintPayload): ByteArray {
        val cols = if (payload.paperWidthMm >= 80) 48 else 32
        val out = ByteArrayOutputStream()

        fun writeRaw(bytes: ByteArray) = out.write(bytes)
        fun writeLine(text: String = "") {
            val clean = sanitizeForEscPos(text)
            out.write((clean + "\n").toByteArray(Charsets.US_ASCII))
        }

        writeRaw(CMD_INIT)

        // Encabezado del Comercio
        writeRaw(CMD_ALIGN_CENTER)
        writeRaw(CMD_BOLD_ON)
        writeRaw(CMD_TEXT_DOUBLE)
        wrapText(payload.businessName.ifBlank { "BAMBU POS" }.uppercase(Locale.US), cols / 2).forEach { writeLine(it) }
        writeRaw(CMD_TEXT_NORMAL)
        writeRaw(CMD_BOLD_OFF)

        if (payload.taxId.isNotBlank()) writeLine("RIF: ${payload.taxId}")
        if (payload.phone.isNotBlank()) writeLine("Tel: ${payload.phone}")
        if (payload.instagram.isNotBlank()) writeLine("IG: ${payload.instagram}")
        if (payload.address.isNotBlank()) {
            wrapText(payload.address, cols).forEach { writeLine(it) }
        }

        writeLine(divider(cols))

        // Nota de Entrega + Orden + Fecha/Hora
        writeRaw(CMD_ALIGN_CENTER)
        writeLine("NOTA DE ENTREGA / CONTROL INTERNO")
        writeRaw(CMD_ALIGN_LEFT)
        writeRaw(CMD_BOLD_ON)
        writeLine(formatTwoColumns("ORDEN #${payload.orderShortId.uppercase(Locale.US)}", payload.formattedDate, cols))
        writeRaw(CMD_BOLD_OFF)
        if (payload.customerName.isNotBlank()) {
            wrapText("Cliente: ${payload.customerName}", cols).forEach { writeLine(it) }
        }
        if (payload.shiftLabel.isNotBlank() || payload.cashierName.isNotBlank()) {
            val shiftPart = payload.shiftLabel.takeIf { it.isNotBlank() }?.let { "Turno $it" }
            val cashierPart = payload.cashierName.takeIf { it.isNotBlank() }?.let { "Cajero: $it" }
            val metaLine = listOfNotNull(shiftPart, cashierPart).joinToString(" | ")
            wrapText(metaLine, cols).forEach { writeLine(it) }
        }
        if (payload.deliveryType != "NONE" && payload.deliveryType.isNotBlank()) {
            writeLine("Modalidad: DELIVERY")
            if (payload.deliveryProviderName.isNotBlank()) {
                val roleLabel = if (payload.deliveryType == "IN_HOUSE") "Repartidor" else "App Delivery"
                wrapText("$roleLabel: ${payload.deliveryProviderName}", cols).forEach { writeLine(it) }
            }
            if (payload.deliveryAddress.isNotBlank()) {
                wrapText("Dir: ${payload.deliveryAddress}", cols).forEach { writeLine(it) }
            }
        }
        if (payload.technicalProfileLines.isNotEmpty()) {
            writeLine(divider(cols))
            payload.technicalProfileLines.forEach { profileLine ->
                wrapText(profileLine, cols).forEach { writeLine(it) }
            }
        }

        writeLine(divider(cols))

        // Detalle de Productos (Unidades y Pesaje en gramos/Kg)
        payload.items.forEach { item ->
            val isWeighted = item.isWeightItem || (item.quantity % 1.0 != 0.0)
            val qtyPrefix = if (isWeighted) {
                if (item.quantity < 1.0) {
                    "${kotlin.math.round(item.quantity * 1000.0).toInt()} g:"
                } else {
                    "${String.format(Locale.US, "%.3f", item.quantity)} Kg:"
                }
            } else {
                "x${item.quantity.toInt()}:"
            }

            wrapText("$qtyPrefix ${item.name}", cols).forEach { addLineEscPos(out, it) }

            val unitDetail = if (isWeighted) {
                "  Precio x kilo: $${String.format(Locale.US, "%.2f", item.unitPriceUSD)}"
            } else {
                "  ($${String.format(Locale.US, "%.2f", item.unitPriceUSD)}/u)"
            }
            val subtotalStr = "$${String.format(Locale.US, "%.2f", item.subtotalUSD)}"
            writeLine(formatTwoColumns(unitDetail, subtotalStr, cols))
        }

        writeLine(divider(cols))

        if (payload.deliveryType != "NONE" && payload.deliveryType.isNotBlank()) {
            val subProd = (payload.totalUSD - payload.deliveryFeeUSD).coerceAtLeast(0.0)
            val feeLabel = when {
                payload.deliverySettlementMode == "CUSTOMER_PAYS" -> "PAGA CLIENTE"
                payload.deliveryFeeUSD > 0.0 -> "$${String.format(Locale.US, "%.2f", payload.deliveryFeeUSD)}"
                else -> "GRATIS ($0.00)"
            }
            writeLine(formatTwoColumns("Subtotal Prod.:", "$${String.format(Locale.US, "%.2f", subProd)}", cols))
            writeLine(formatTwoColumns("Envio Delivery:", feeLabel, cols))
        }

        // Totales Multimoneda y Tasa
        writeRaw(CMD_BOLD_ON)
        writeLine(formatTwoColumns("TOTAL USD:", "$${String.format(Locale.US, "%.2f", payload.totalUSD)}", cols))
        writeLine(formatTwoColumns("TOTAL BS:", "Bs. ${String.format(Locale.US, "%.2f", payload.totalVES)}", cols))
        writeRaw(CMD_BOLD_OFF)
        writeLine(formatTwoColumns("Tasa BCV/Ref:", "Bs. ${String.format(Locale.US, "%.2f", payload.exchangeRateVES)}", cols))

        // Desglose de Pagos y Estado
        if (payload.paymentLines.isNotEmpty()) {
            writeLine(divider(cols))
            writeLine("Pagos:")
            payload.paymentLines.forEach { (label, amountStr) ->
                writeLine(formatTwoColumns("- $label:", amountStr, cols))
            }
        }
        if (payload.changeLines.isNotEmpty()) {
            writeLine("Vuelto entregado:")
            payload.changeLines.forEach { (label, amountStr) ->
                writeLine(formatTwoColumns("- $label:", amountStr, cols))
            }
        }

        val statusText = if (payload.isCancelled) "ANULADA" else "PAGADO"
        writeRaw(CMD_BOLD_ON)
        writeLine(formatTwoColumns("Estado:", statusText, cols))
        writeRaw(CMD_BOLD_OFF)

        writeLine(divider(cols))
        writeRaw(CMD_ALIGN_CENTER)
        if (payload.tipUSD > 0.009) {
            wrapText("Gracias por tu propina de: $${String.format(Locale.US, "%.2f", payload.tipUSD)}", cols)
                .forEach { writeLine(it) }
        }
        writeLine("Gracias por su compra!")
        writeLine("Bambu POS")
        if (payload.footerReminderLines.isNotEmpty()) {
            writeLine(divider(cols))
            payload.footerReminderLines.forEach { reminderLine ->
                wrapText(reminderLine, cols).forEach { writeLine(it) }
            }
        }
        writeLine("")

        writeRaw(CMD_FEED_AND_CUT)
        return out.toByteArray()
    }

    private fun addLineEscPos(out: ByteArrayOutputStream, text: String) {
        val clean = sanitizeForEscPos(text)
        out.write((clean + "\n").toByteArray(Charsets.US_ASCII))
    }

    private fun divider(width: Int): String = "-".repeat(width)

    private fun formatTwoColumns(left: String, right: String, width: Int): String {
        val cleanLeft = sanitizeForEscPos(left)
        val cleanRight = sanitizeForEscPos(right)
        val maxLeftLen = (width - cleanRight.length - 1).coerceAtLeast(4)
        val trimmedLeft = if (cleanLeft.length > maxLeftLen) cleanLeft.take(maxLeftLen) else cleanLeft
        val spaces = (width - trimmedLeft.length - cleanRight.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + cleanRight
    }

    private fun wrapText(text: String, width: Int): List<String> {
        val clean = sanitizeForEscPos(text).trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= width) return listOf(clean)

        val lines = mutableListOf<String>()
        var remaining = clean
        while (remaining.length > width) {
            val breakIdx = remaining.lastIndexOf(' ', width).let { if (it <= 0) width else it }
            lines.add(remaining.substring(0, breakIdx).trim())
            remaining = remaining.substring(breakIdx).trim()
        }
        if (remaining.isNotEmpty()) {
            lines.add(remaining)
        }
        return lines
    }

    private fun sanitizeForEscPos(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
        val withoutAccents = normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return withoutAccents.map { ch ->
            if (ch.code in 32..126) ch else ' '
        }.joinToString("")
    }
}