package com.maketicket.logistics.data.remote.dto

import com.google.gson.annotations.SerializedName
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.EstadoManifiesto
import com.maketicket.logistics.domain.model.EstadoRetorno
import com.maketicket.logistics.domain.model.EstatusEquipo
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.ManifestItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada

data class InventoryItemDto(
    @SerializedName("id") val id: String,
    @SerializedName("idSerial") val idSerial: String,
    @SerializedName("material") val material: String,
    @SerializedName("serial") val serial: String,
    @SerializedName("descripcion") val descripcion: String,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("estatus") val estatus: String,
    @SerializedName("stockDisponible") val stockDisponible: Int = 1,
    @SerializedName("unidadMedida") val unidadMedida: String = "uds"
)

data class ManifestItemDto(
    @SerializedName("itemId") val itemId: String,
    @SerializedName("idSerial") val idSerial: String,
    @SerializedName("material") val material: String,
    @SerializedName("serial") val serial: String,
    @SerializedName("descripcion") val descripcion: String,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("cantidadSalida") val cantidadSalida: Int = 1,
    @SerializedName("cantidadDevuelta") val cantidadDevuelta: Int = 0,
    @SerializedName("estadoRetorno") val estadoRetorno: String = "Pendiente",
    @SerializedName("condicionRetorno") val condicionRetorno: String = "Operativo",
    @SerializedName("notaRetorno") val notaRetorno: String = ""
)

data class ManifestDto(
    @SerializedName("id") val id: String,
    @SerializedName("numeroManifiesto") val numeroManifiesto: String,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("jornadaOpcional") val jornadaOpcional: String? = null,
    @SerializedName("nombreEvento") val nombreEvento: String,
    @SerializedName("fechaSalida") val fechaSalida: String,
    @SerializedName("fechaCierre") val fechaCierre: String? = null,
    @SerializedName("responsableNombre") val responsableNombre: String,
    @SerializedName("responsableEmail") val responsableEmail: String,
    @SerializedName("observaciones") val observaciones: String = "",
    @SerializedName("estado") val estado: String,
    @SerializedName("reutilizablesCount") val reutilizablesCount: Int,
    @SerializedName("consumiblesCount") val consumiblesCount: Int,
    @SerializedName("items") val items: List<ManifestItemDto> = emptyList()
)

data class JornadaDto(
    @SerializedName("id") val id: String,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("fecha") val fecha: String
)

data class ExitItemPayload(
    @SerializedName("itemId") val itemId: String,
    @SerializedName("serial") val serial: String,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("cantidad") val cantidad: Int
)

data class CreateExitManifestRequest(
    @SerializedName("tipoJornada") val tipoJornada: String,
    @SerializedName("jornadaOpcional") val jornadaOpcional: String?,
    @SerializedName("nombreEvento") val nombreEvento: String,
    @SerializedName("emailResponsable") val emailResponsable: String,
    @SerializedName("fechaSalida") val fechaSalida: String,
    @SerializedName("observaciones") val observaciones: String,
    @SerializedName("enviarCorreo") val enviarCorreo: Boolean = true,
    @SerializedName("items") val items: List<ExitItemPayload>
)

data class CreateExitManifestResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("manifiesto") val manifiesto: ManifestDto
)

data class EntryItemReturnPayload(
    @SerializedName("itemId") val itemId: String,
    @SerializedName("serial") val serial: String,
    @SerializedName("devuelto") val devuelto: Boolean,
    @SerializedName("condicionRetorno") val condicionRetorno: String,
    @SerializedName("cantidadDevuelta") val cantidadDevuelta: Int,
    @SerializedName("notaRetorno") val notaRetorno: String = ""
)

data class CloseEntryManifestRequest(
    @SerializedName("observacionesCierre") val observacionesCierre: String = "",
    @SerializedName("enviarCorreo") val enviarCorreo: Boolean = true,
    @SerializedName("items") val items: List<EntryItemReturnPayload>
)

data class CloseEntryManifestResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("manifiesto") val manifiesto: ManifestDto
)

data class ApiErrorResponse(
    @SerializedName("error") val error: String? = null,
    @SerializedName("message") val message: String? = null
)

fun InventoryItemDto.toDomain(): InventoryItem = InventoryItem(
    id = id,
    idSerial = idSerial,
    material = material,
    serial = serial,
    descripcion = descripcion,
    tipo = TipoItem.fromApi(tipo),
    estatus = EstatusEquipo.fromApi(estatus),
    stockDisponible = stockDisponible,
    unidadMedida = unidadMedida
)

fun ManifestItemDto.toDomain(): ManifestItem = ManifestItem(
    itemId = itemId,
    idSerial = idSerial,
    material = material,
    serial = serial,
    descripcion = descripcion,
    tipo = TipoItem.fromApi(tipo),
    cantidadSalida = cantidadSalida,
    cantidadDevuelta = cantidadDevuelta,
    estadoRetorno = EstadoRetorno.fromApi(estadoRetorno),
    condicionRetorno = CondicionRetorno.fromApi(condicionRetorno),
    notaRetorno = notaRetorno
)

fun ManifestDto.toDomain(): Manifest = Manifest(
    id = id,
    numeroManifiesto = numeroManifiesto,
    tipo = TipoJornada.fromApi(tipo),
    jornadaOpcional = jornadaOpcional,
    nombreEvento = nombreEvento,
    fechaSalida = fechaSalida,
    fechaCierre = fechaCierre,
    responsableNombre = responsableNombre,
    responsableEmail = responsableEmail,
    observaciones = observaciones,
    estado = EstadoManifiesto.fromApi(estado),
    reutilizablesCount = reutilizablesCount,
    consumiblesCount = consumiblesCount,
    items = items.map { it.toDomain() }
)

fun JornadaDto.toDomain(): JornadaOption = JornadaOption(
    id = id,
    nombre = nombre,
    tipo = TipoJornada.fromApi(tipo),
    fecha = fecha
)
