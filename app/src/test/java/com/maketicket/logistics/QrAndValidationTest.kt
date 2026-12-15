package com.maketicket.logistics

import com.maketicket.logistics.util.EmailValidator
import com.maketicket.logistics.util.QrCodeGenerator
import com.maketicket.logistics.util.QrCodeParser
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.maketicket.logistics.domain.model.EstatusEquipo
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.TipoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrAndValidationTest {

    @Test
    fun `extracts plain serial and numeric id`() {
        assertEquals("TK08863-001", QrCodeParser.extractCode("TK08863-001"))
        assertEquals("3367", QrCodeParser.extractCode("  3367  "))
        assertEquals("HA21FJ64", QrCodeParser.extractCode("HA21FJ64"))
    }

    @Test
    fun `extracts code from urls with path segments or query params`() {
        assertEquals(
            "TK08863-001",
            QrCodeParser.extractCode("https://administrador.maketicket.com.ve/logistics/items/TK08863-001")
        )
        assertEquals(
            "3367",
            QrCodeParser.extractCode("https://maketicket.com.ve/qr/3367/")
        )
        assertEquals(
            "HA21FJ64",
            QrCodeParser.extractCode("https://administrador.maketicket.com.ve/scan?codigo=HA21FJ64")
        )
    }

    @Test
    fun `extracts code from json payload`() {
        assertEquals("TK08863-001", QrCodeParser.extractCode("""{"serial":"TK08863-001"}"""))
    }

    @Test
    fun `generated QR decodes to the inventory lookup code`() {
        val code = "CONS-PREC-01"
        val matrix = QrCodeGenerator.encode(code)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            val x = index % matrix.width
            val y = index / matrix.width
            if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))

        assertEquals(code, decoded.text)
    }

    @Test
    fun `qr lookup code falls back to the inventory primary key`() {
        val item = InventoryItem(
            id = "inventory-42",
            idSerial = "",
            material = "equipo",
            serial = "",
            descripcion = "Equipo sin serial",
            tipo = TipoItem.REUTILIZABLE,
            estatus = EstatusEquipo.OPERATIVO
        )

        assertEquals("inventory-42", item.qrLookupCode)
    }

    @Test
    fun `validates email format correctly`() {
        assertTrue(EmailValidator.isValid("delvinson.jimenez@maketicket.com.ve"))
        assertTrue(EmailValidator.isValid("operaciones+1@maketicket.com"))
        assertFalse(EmailValidator.isValid("correo_sin_arroba"))
        assertFalse(EmailValidator.isValid("usuario@"))
        assertFalse(EmailValidator.isValid(""))
    }
}
