package com.maketicket.logistics.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

object QrCodeGenerator {
    fun encode(payload: String, size: Int = 256): BitMatrix {
        require(payload.isNotBlank()) { "El contenido del código QR no puede estar vacío." }
        require(size > 0) { "El tamaño del código QR debe ser mayor que cero." }

        return MultiFormatWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(EncodeHintType.MARGIN to 4, EncodeHintType.CHARACTER_SET to "UTF-8")
        )
    }
}
