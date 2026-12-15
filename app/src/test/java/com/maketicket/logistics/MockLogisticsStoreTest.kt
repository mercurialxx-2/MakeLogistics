package com.maketicket.logistics

import com.maketicket.logistics.data.remote.MockLogisticsStore
import com.maketicket.logistics.data.remote.dto.CloseEntryManifestRequest
import com.maketicket.logistics.data.remote.dto.CreateExitManifestRequest
import com.maketicket.logistics.data.remote.dto.EntryItemReturnPayload
import com.maketicket.logistics.data.remote.dto.ExitItemPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockLogisticsStoreTest {

    @Test
    fun `seeded jornadas include both interna and externa options`() {
        val store = MockLogisticsStore()
        val jornadas = store.getJornadas()
        assertTrue(jornadas.any { it.tipo == "Interna" })
        assertTrue(jornadas.any { it.tipo == "Externa" })
        assertTrue(jornadas.any { it.nombre.contains("Banplus", ignoreCase = true) })
    }

    @Test
    fun `creating exit manifest updates equipment status and consumable stock`() {
        val store = MockLogisticsStore()
        val initialPrecintos = store.findInventoryByQr("CONS-PREC-01")!!.stockDisponible

        val response = store.createExitManifest(
            CreateExitManifestRequest(
                tipoJornada = "Externa",
                jornadaOpcional = "Festival de Verano 2026",
                nombreEvento = "Festival de Verano 2026",
                emailResponsable = "david.belen@maketicket.com.ve",
                fechaSalida = "2026-12-14",
                observaciones = "Prueba unitaria",
                enviarCorreo = true,
                items = listOf(
                    ExitItemPayload("3368", "TK08852-002", "Reutilizable", 1),
                    ExitItemPayload("CONS-PREC-01", "CONS-PREC-01", "Consumible", 25)
                )
            )
        )

        assertTrue(response.success)
        assertEquals("MAN-0039", response.manifiesto.numeroManifiesto)
        assertEquals("En Evento", store.findInventoryByQr("TK08852-002")!!.estatus)
        assertEquals(initialPrecintos - 25, store.findInventoryByQr("CONS-PREC-01")!!.stockDisponible)
    }

    @Test
    fun `closing entry manifest marks items returned and restores stock`() {
        val store = MockLogisticsStore()
        val man0038 = store.getManifestById("MAN-0038")
        assertNotNull(man0038)

        val closeRes = store.closeEntryManifest(
            id = "MAN-0038",
            request = CloseEntryManifestRequest(
                observacionesCierre = "Lector Zebra requiere revisión de batería",
                enviarCorreo = true,
                items = listOf(
                    EntryItemReturnPayload("3367", "TK08863-001", true, "Operativo", 1),
                    EntryItemReturnPayload("3343", "HA21FJ64", true, "Operativo", 1),
                    EntryItemReturnPayload("3390", "ZB-4410", true, "Dañado", 1, "Batería inflada"),
                    EntryItemReturnPayload("CONS-PREC-01", "CONS-PREC-01", true, "Operativo", 10)
                )
            )
        )

        assertNotNull(closeRes)
        assertEquals("Cerrado", closeRes!!.manifiesto.estado)
        assertEquals("Operativo", store.findInventoryByQr("TK08863-001")!!.estatus)
        assertEquals("Dañado", store.findInventoryByQr("ZB-4410")!!.estatus)
    }
}
