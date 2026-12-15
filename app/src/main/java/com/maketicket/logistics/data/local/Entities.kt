package com.maketicket.logistics.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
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

@Entity(tableName = "manifests")
data class ManifestEntity(
    @PrimaryKey val id: String,
    val numeroManifiesto: String,
    val tipo: String,
    val jornadaOpcional: String?,
    val nombreEvento: String,
    val fechaSalida: String,
    val fechaCierre: String?,
    val responsableNombre: String,
    val responsableEmail: String,
    val observaciones: String,
    val estado: String,
    val reutilizablesCount: Int,
    val consumiblesCount: Int,
    val pendingSync: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manifest_items",
    primaryKeys = ["manifestId", "itemId"]
)
data class ManifestItemEntity(
    val manifestId: String,
    val itemId: String,
    val idSerial: String,
    val material: String,
    val serial: String,
    val descripcion: String,
    val tipo: String,
    val cantidadSalida: Int,
    val cantidadDevuelta: Int,
    val estadoRetorno: String,
    val condicionRetorno: String,
    val notaRetorno: String
)

@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
    @PrimaryKey val id: String,
    val idSerial: String,
    val material: String,
    val serial: String,
    val descripcion: String,
    val tipo: String,
    val estatus: String,
    val stockDisponible: Int,
    val unidadMedida: String
)

@Entity(tableName = "jornadas")
data class JornadaEntity(
    @PrimaryKey val id: String,
    val nombre: String,
    val tipo: String,
    val fecha: String,
    val ubicacion: String = ""
)

@Entity(tableName = "email_history")
data class EmailHistoryEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val lastUsedAt: Long
)

@Entity(tableName = "pending_sync_actions")
data class PendingSyncActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionType: String, // "EXIT_MANIFEST" | "ENTRY_MANIFEST"
    val targetManifestId: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

fun ManifestEntity.toDomain(items: List<ManifestItem> = emptyList()): Manifest = Manifest(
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
    items = items,
    pendingSync = pendingSync
)

fun Manifest.toEntity(): ManifestEntity = ManifestEntity(
    id = id,
    numeroManifiesto = numeroManifiesto,
    tipo = tipo.apiValue,
    jornadaOpcional = jornadaOpcional,
    nombreEvento = nombreEvento,
    fechaSalida = fechaSalida,
    fechaCierre = fechaCierre,
    responsableNombre = responsableNombre,
    responsableEmail = responsableEmail,
    observaciones = observaciones,
    estado = estado.apiValue,
    reutilizablesCount = reutilizablesCount,
    consumiblesCount = consumiblesCount,
    pendingSync = pendingSync
)

fun ManifestItemEntity.toDomain(): ManifestItem = ManifestItem(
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

fun ManifestItem.toEntity(manifestId: String): ManifestItemEntity = ManifestItemEntity(
    manifestId = manifestId,
    itemId = itemId,
    idSerial = idSerial,
    material = material,
    serial = serial,
    descripcion = descripcion,
    tipo = tipo.apiValue,
    cantidadSalida = cantidadSalida,
    cantidadDevuelta = cantidadDevuelta,
    estadoRetorno = estadoRetorno.apiValue,
    condicionRetorno = condicionRetorno.apiValue,
    notaRetorno = notaRetorno
)

fun InventoryItemEntity.toDomain(): InventoryItem = InventoryItem(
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

fun InventoryItem.toEntity(): InventoryItemEntity = InventoryItemEntity(
    id = id,
    idSerial = idSerial,
    material = material,
    serial = serial,
    descripcion = descripcion,
    tipo = tipo.apiValue,
    estatus = estatus.apiValue,
    stockDisponible = stockDisponible,
    unidadMedida = unidadMedida
)

fun JornadaEntity.toDomain(): JornadaOption = JornadaOption(
    id = id,
    nombre = nombre,
    tipo = TipoJornada.fromApi(tipo),
    fecha = fecha
)

fun JornadaOption.toEntity(ubicacion: String = ""): JornadaEntity = JornadaEntity(
    id = id,
    nombre = nombre,
    tipo = tipo.apiValue,
    fecha = fecha,
    ubicacion = ubicacion
)
