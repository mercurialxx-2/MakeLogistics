package com.maketicket.logistics

import com.maketicket.logistics.util.EmailValidator
import com.maketicket.logistics.util.QrCodeParser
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
    fun `validates email format correctly`() {
        assertTrue(EmailValidator.isValid("delvinson.jimenez@maketicket.com.ve"))
        assertTrue(EmailValidator.isValid("operaciones+1@maketicket.com"))
        assertFalse(EmailValidator.isValid("correo_sin_arroba"))
        assertFalse(EmailValidator.isValid("usuario@"))
        assertFalse(EmailValidator.isValid(""))
    }
}
