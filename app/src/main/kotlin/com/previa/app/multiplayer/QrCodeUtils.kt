package com.previa.app.multiplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeUtils {
    fun buildJoinUri(
        transportType: RoomTransportType = RoomTransportType.WIFI_QR,
        code: String,
        ip: String = "",
        port: Int = WifiRoomTransport.DEFAULT_PORT,
        candidateIps: List<String> = emptyList(),
        btDeviceName: String = ""
    ): String {
        val cleanCode = code.trim().uppercase()
        return when (transportType) {
            RoomTransportType.WIFI_QR -> {
                val extras = candidateIps
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != ip }
                    .distinct()
                val base = "previaapp://join?t=wifi&ip=${Uri.encode(ip)}&port=$port&code=${Uri.encode(cleanCode)}"
                if (extras.isNotEmpty()) {
                    "$base&ips=${Uri.encode(extras.joinToString(","))}"
                } else {
                    base
                }
            }
            RoomTransportType.ONLINE -> {
                "previaapp://join?t=online&code=${Uri.encode(cleanCode)}"
            }
            RoomTransportType.NEARBY -> {
                "previaapp://join?t=nearby&code=${Uri.encode(cleanCode)}"
            }
            RoomTransportType.BLUETOOTH_CLASSIC -> {
                "previaapp://join?t=bt&code=${Uri.encode(cleanCode)}&name=${Uri.encode(btDeviceName.trim())}"
            }
        }
    }

    fun parseJoinUri(raw: String): QrJoinPayload? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val uri = Uri.parse(trimmed)
            if (uri.scheme.equals("previaapp", ignoreCase = true) && uri.host.equals("join", ignoreCase = true)) {
                val tParam = uri.getQueryParameter("t")?.trim()?.lowercase().orEmpty()
                val code = uri.getQueryParameter("code")?.trim().orEmpty().uppercase()

                when (tParam) {
                    "online" -> {
                        if (code.length >= 3) {
                            QrJoinPayload(
                                transportType = RoomTransportType.ONLINE,
                                code = code
                            )
                        } else null
                    }
                    "nearby" -> {
                        if (code.length >= 3) {
                            QrJoinPayload(
                                transportType = RoomTransportType.NEARBY,
                                code = code
                            )
                        } else null
                    }
                    "bt", "bluetooth" -> {
                        val btName = uri.getQueryParameter("name")?.trim().orEmpty()
                        if (btName.isNotEmpty() || code.length >= 3) {
                            QrJoinPayload(
                                transportType = RoomTransportType.BLUETOOTH_CLASSIC,
                                code = code,
                                btDeviceName = btName
                            )
                        } else null
                    }
                    else -> {
                        // Wi-Fi + QR (compatible con QR anteriores sin parámetro t=)
                        val ip = uri.getQueryParameter("ip")?.trim().orEmpty()
                        val port = uri.getQueryParameter("port")?.toIntOrNull() ?: WifiRoomTransport.DEFAULT_PORT
                        val extras = uri.getQueryParameter("ips")
                            ?.split(",")
                            ?.map { it.trim() }
                            ?.filter { it.isNotEmpty() }
                            .orEmpty()
                        val allIps = (listOf(ip) + extras).filter { it.isNotEmpty() }.distinct()
                        if (ip.isNotEmpty()) {
                            QrJoinPayload(
                                transportType = RoomTransportType.WIFI_QR,
                                ip = ip,
                                port = port,
                                code = code,
                                candidateIps = allIps
                            )
                        } else null
                    }
                }
            } else {
                // Fallback por si escriben "192.168.1.10:28970"
                val parts = trimmed.split(":")
                val ip = parts.getOrNull(0)?.trim().orEmpty()
                val port = parts.getOrNull(1)?.toIntOrNull() ?: WifiRoomTransport.DEFAULT_PORT
                if (ip.count { it == '.' } == 3) {
                    QrJoinPayload(
                        transportType = RoomTransportType.WIFI_QR,
                        ip = ip,
                        port = port,
                        code = "",
                        candidateIps = listOf(ip)
                    )
                } else null
            }
        }.getOrNull()
    }

    /**
     * Lanza el escáner oficial de Google Play Services (GmsBarcodeScanning),
     * igual que en nfc-bridge-android: cero permisos de cámara y sin peso extra en el APK.
     */
    fun launchRoomQrScanner(
        context: Context,
        onPayloadScanned: (QrJoinPayload) -> Unit,
        onInvalidQr: () -> Unit,
        onCanceled: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()

        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (!raw.isNullOrBlank()) {
                    val payload = parseJoinUri(raw)
                    if (payload != null) {
                        onPayloadScanned(payload)
                    } else {
                        onInvalidQr()
                    }
                } else {
                    onCanceled()
                }
            }
            .addOnCanceledListener {
                onCanceled()
            }
            .addOnFailureListener { e ->
                val isUserCancelOrBack = (e is MlKitException && (
                    e.errorCode == MlKitException.CODE_SCANNER_CANCELLED ||
                        e.errorCode == MlKitException.CANCELLED ||
                        e.errorCode == MlKitException.ABORTED
                    )) ||
                    e.message?.contains("Failed to scan code", ignoreCase = true) == true ||
                    e.message?.contains("cancel", ignoreCase = true) == true

                if (isUserCancelOrBack) {
                    onCanceled()
                } else {
                    onError(e)
                }
            }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()
}
