package com.maketicket.logistics.data.repository

import com.google.gson.Gson
import com.maketicket.logistics.data.local.AppDatabase
import com.maketicket.logistics.data.local.DatabaseSeeder
import com.maketicket.logistics.data.local.EmailHistoryEntity
import com.maketicket.logistics.data.local.InventoryItemEntity
import com.maketicket.logistics.data.local.JornadaEntity
import com.maketicket.logistics.data.local.PendingSyncActionEntity
import com.maketicket.logistics.data.local.toDomain
import com.maketicket.logistics.data.local.toEntity
import com.maketicket.logistics.data.remote.MakeTicketApiService
import com.maketicket.logistics.data.remote.dto.ApiErrorResponse
import com.maketicket.logistics.data.remote.dto.CloseEntryManifestRequest
import com.maketicket.logistics.data.remote.dto.CreateExitManifestRequest
import com.maketicket.logistics.data.remote.dto.EntryItemReturnPayload
import com.maketicket.logistics.data.remote.dto.ExitItemPayload
import com.maketicket.logistics.data.remote.dto.toDomain
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.EstadoManifiesto
import com.maketicket.logistics.domain.model.EstadoRetorno
import com.maketicket.logistics.domain.model.EstatusEquipo
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.ManifestItem
import com.maketicket.logistics.domain.model.ScannedExitItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada
import com.maketicket.logistics.util.DateUtils
import com.maketicket.logistics.util.EmailValidator
import com.maketicket.logistics.util.QrCodeParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

sealed interface RepoResult<out T> {
    data class Success<T>(
        val data: T,
        val message: String? = null,
        val isOfflineFallback: Boolean = false
    ) : RepoResult<T>

    data class Error(
        val message: String,
        val isNotFound: Boolean = false
    ) : RepoResult<Nothing>
}

class LogisticsRepository(
    private val api: MakeTicketApiService,
    private val database: AppDatabase,
    private val gson: Gson = Gson()
) {
    private val manifestDao = database.manifestDao()
    private val inventoryDao = database.inventoryDao()
    private val jornadaDao = database.jornadaDao()
    private val emailHistoryDao = database.emailHistoryDao()
    private val pendingSyncDao = database.pendingSyncDao()

    fun observeManifests(): Flow<List<Manifest>> =
        manifestDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeJornadas(): Flow<List<JornadaOption>> =
        jornadaDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeInventory(): Flow<List<InventoryItem>> =
        inventoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeEmailHistory(): Flow<List<String>> =
        emailHistoryDao.observeRecentEmails().map { entries -> entries.map { it.email } }

    fun observePendingSyncCount(): Flow<Int> = pendingSyncDao.observePendingCount()

    suspend fun ensureSeeded() {
        DatabaseSeeder.seedIfEmpty(database)
    }

    suspend fun resetSampleDatabase() {
        DatabaseSeeder.resetToSampleData(database)
    }

    suspend fun addLocalJornada(
        nombre: String,
        tipo: TipoJornada,
        fecha: String,
        ubicacion: String = ""
    ): JornadaOption {
        val id = "JOR-${UUID.randomUUID().toString().take(6).uppercase()}"
        val entity = JornadaEntity(
            id = id,
            nombre = nombre.trim(),
            tipo = tipo.apiValue,
            fecha = fecha,
            ubicacion = ubicacion.trim()
        )
        jornadaDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun deleteLocalJornada(id: String) {
        jornadaDao.deleteById(id)
    }

    suspend fun addLocalInventoryExample(
        serial: String,
        descripcion: String,
        material: String,
        tipo: TipoItem,
        stock: Int = 1
    ): InventoryItem {
        val cleanSerial = serial.trim()
        val numericId = ((1000..9999).random()).toString()
        val entity = InventoryItemEntity(
            id = cleanSerial,
            idSerial = numericId,
            material = material.trim().lowercase().ifBlank { "equipo" },
            serial = cleanSerial,
            descripcion = descripcion.trim(),
            tipo = tipo.apiValue,
            estatus = EstatusEquipo.OPERATIVO.apiValue,
            stockDisponible = if (tipo == TipoItem.REUTILIZABLE) 1 else stock.coerceAtLeast(1),
            unidadMedida = "uds"
        )
        inventoryDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun refreshManifests(): RepoResult<List<Manifest>> {
        ensureSeeded()
        return try {
            val remoteList = api.getManifests().map { it.toDomain() }
            manifestDao.deleteSyncedManifests()
            for (manifest in remoteList) {
                manifestDao.saveManifestWithItems(
                    manifest = manifest.toEntity(),
                    items = manifest.items.map { it.toEntity(manifest.id) }
                )
            }
            runCatching {
                val catalog = api.searchItems(query = "", tipo = null).map { it.toDomain() }
                if (catalog.isNotEmpty()) {
                    inventoryDao.upsertAll(catalog.map { it.toEntity() })
                }
            }
            runCatching {
                val remoteJornadas = api.getJornadas().map { it.toDomain() }
                if (remoteJornadas.isNotEmpty()) {
                    jornadaDao.upsertAll(remoteJornadas.map { it.toEntity() })
                }
            }
            RepoResult.Success(remoteList)
        } catch (e: IOException) {
            val localList = manifestDao.getAll().map { it.toDomain() }
            RepoResult.Success(
                data = localList,
                message = "Sin conexión a internet. Mostrando inventario y manifiestos locales SQLite.",
                isOfflineFallback = true
            )
        } catch (e: HttpException) {
            // Si la API real devuelve HTTP 404 (endpoint aún no desplegado), usamos la BD ficticia local
            val localList = manifestDao.getAll().map { it.toDomain() }
            RepoResult.Success(
                data = localList,
                message = "API remota respondió HTTP ${e.code()}. Trabajando con base de datos ficticia local (SQLite).",
                isOfflineFallback = true
            )
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "Error inesperado al cargar manifiestos")
        }
    }

    suspend fun getManifestDetail(id: String): RepoResult<Manifest> {
        ensureSeeded()
        return try {
            val remote = api.getManifestDetail(id).toDomain()
            manifestDao.saveManifestWithItems(
                manifest = remote.toEntity(),
                items = remote.items.map { it.toEntity(remote.id) }
            )
            RepoResult.Success(remote)
        } catch (e: IOException) {
            val cached = manifestDao.getById(id)
            if (cached != null) {
                val items = manifestDao.getItemsForManifest(id).map { it.toDomain() }
                RepoResult.Success(cached.toDomain(items), isOfflineFallback = true)
            } else {
                RepoResult.Error("Sin conexión y el manifiesto no está en la base de datos local.")
            }
        } catch (e: HttpException) {
            val cached = manifestDao.getById(id)
            if (cached != null) {
                val items = manifestDao.getItemsForManifest(id).map { it.toDomain() }
                RepoResult.Success(cached.toDomain(items), isOfflineFallback = true)
            } else {
                RepoResult.Error(parseHttpError(e, "No se pudo cargar el manifiesto"))
            }
        }
    }

    suspend fun refreshJornadas(): List<JornadaOption> {
        ensureSeeded()
        return runCatching {
            val remote = api.getJornadas().map { it.toDomain() }
            if (remote.isNotEmpty()) {
                jornadaDao.upsertAll(remote.map { it.toEntity() })
            }
            jornadaDao.getAll().map { it.toDomain() }
        }.getOrElse {
            jornadaDao.getAll().map { it.toDomain() }
        }
    }

    suspend fun scanItem(rawQr: String): RepoResult<InventoryItem> {
        ensureSeeded()
        val code = QrCodeParser.extractCode(rawQr)
        if (code.isBlank()) {
            return RepoResult.Error("Código QR vacío o inválido")
        }

        // Primero consultamos API/Mock y ante cualquier fallo de red o 404 consultamos SQLite local
        return try {
            val item = api.scanItem(code).toDomain()
            inventoryDao.upsert(item.toEntity())
            RepoResult.Success(item)
        } catch (e: IOException) {
            val cached = inventoryDao.findByCode(code)?.toDomain()
            if (cached != null) {
                RepoResult.Success(cached, isOfflineFallback = true)
            } else {
                RepoResult.Error("Código '$code' no registrado en inventario local.", isNotFound = true)
            }
        } catch (e: HttpException) {
            val cached = inventoryDao.findByCode(code)?.toDomain()
            if (cached != null) {
                RepoResult.Success(cached, isOfflineFallback = true)
            } else {
                RepoResult.Error(
                    message = "Código '$code' no encontrado en inventario.",
                    isNotFound = true
                )
            }
        }
    }

    suspend fun searchItems(query: String, tipo: TipoItem?): RepoResult<List<InventoryItem>> {
        ensureSeeded()
        return try {
            val items = api.searchItems(query = query, tipo = tipo?.apiValue).map { it.toDomain() }
            if (items.isNotEmpty()) {
                inventoryDao.upsertAll(items.map { it.toEntity() })
            }
            RepoResult.Success(items)
        } catch (e: IOException) {
            val cached = inventoryDao.search(query, tipo?.apiValue).map { it.toDomain() }
            RepoResult.Success(cached, isOfflineFallback = true)
        } catch (e: HttpException) {
            // Respaldo automático con el inventario ficticio SQLite si el backend devuelve 404
            val cached = inventoryDao.search(query, tipo?.apiValue).map { it.toDomain() }
            RepoResult.Success(
                data = cached,
                message = "Mostrando inventario ficticio local (API HTTP ${e.code()}).",
                isOfflineFallback = true
            )
        }
    }

    suspend fun submitExitManifest(
        tipoJornada: TipoJornada,
        jornadaOpcional: String?,
        nombreEvento: String,
        emailResponsable: String,
        fechaSalida: String,
        observaciones: String,
        items: List<ScannedExitItem>
    ): RepoResult<Manifest> {
        val cleanEmail = emailResponsable.trim()
        emailHistoryDao.upsert(
            EmailHistoryEntity(
                email = cleanEmail,
                displayName = EmailValidator.extractDisplayNameFromEmail(cleanEmail),
                lastUsedAt = System.currentTimeMillis()
            )
        )

        val request = CreateExitManifestRequest(
            tipoJornada = tipoJornada.apiValue,
            jornadaOpcional = jornadaOpcional?.takeIf { it.isNotBlank() },
            nombreEvento = nombreEvento.trim(),
            emailResponsable = cleanEmail,
            fechaSalida = fechaSalida,
            observaciones = observaciones.trim(),
            enviarCorreo = true,
            items = items.map {
                ExitItemPayload(
                    itemId = it.inventoryItem.id,
                    serial = it.inventoryItem.qrLookupCode,
                    tipo = it.inventoryItem.tipo.apiValue,
                    cantidad = it.cantidad
                )
            }
        )

        return try {
            val response = api.createExitManifest(request)
            val created = response.manifiesto.toDomain()
            manifestDao.saveManifestWithItems(
                manifest = created.toEntity(),
                items = created.items.map { it.toEntity(created.id) }
            )
            for (scanned in items) {
                val inv = scanned.inventoryItem
                val updatedInv = if (inv.tipo == TipoItem.REUTILIZABLE) {
                    inv.copy(estatus = EstatusEquipo.EN_EVENTO)
                } else {
                    inv.copy(stockDisponible = (inv.stockDisponible - scanned.cantidad).coerceAtLeast(0))
                }
                inventoryDao.upsert(updatedInv.toEntity())
            }
            RepoResult.Success(created, message = response.message)
        } catch (e: IOException) {
            saveOfflineExitManifest(
                tipoJornada, jornadaOpcional, nombreEvento, cleanEmail, fechaSalida, observaciones, items, request,
                reason = "Sin conexión"
            )
        } catch (e: HttpException) {
            saveOfflineExitManifest(
                tipoJornada, jornadaOpcional, nombreEvento, cleanEmail, fechaSalida, observaciones, items, request,
                reason = "Servidor HTTP ${e.code()}"
            )
        }
    }

    private suspend fun saveOfflineExitManifest(
        tipoJornada: TipoJornada,
        jornadaOpcional: String?,
        nombreEvento: String,
        cleanEmail: String,
        fechaSalida: String,
        observaciones: String,
        items: List<ScannedExitItem>,
        request: CreateExitManifestRequest,
        reason: String
    ): RepoResult<Manifest> {
        val offlineId = "MAN-L${(100..999).random()}"
        val manifestItems = items.map { scanned ->
            val inv = scanned.inventoryItem
            ManifestItem(
                itemId = inv.id,
                idSerial = inv.idSerial,
                material = inv.material,
                serial = inv.serial,
                descripcion = inv.descripcion,
                tipo = inv.tipo,
                cantidadSalida = scanned.cantidad,
                cantidadDevuelta = 0,
                estadoRetorno = EstadoRetorno.PENDIENTE,
                condicionRetorno = CondicionRetorno.OPERATIVO
            )
        }
        val offlineManifest = Manifest(
            id = offlineId,
            numeroManifiesto = offlineId,
            tipo = tipoJornada,
            jornadaOpcional = jornadaOpcional,
            nombreEvento = nombreEvento.ifBlank { jornadaOpcional ?: "Evento Local" },
            fechaSalida = fechaSalida,
            fechaCierre = null,
            responsableNombre = EmailValidator.extractDisplayNameFromEmail(cleanEmail),
            responsableEmail = cleanEmail,
            observaciones = observaciones,
            estado = EstadoManifiesto.ABIERTO,
            reutilizablesCount = manifestItems.count { it.tipo == TipoItem.REUTILIZABLE },
            consumiblesCount = manifestItems.count { it.tipo == TipoItem.CONSUMIBLE },
            items = manifestItems,
            pendingSync = true
        )
        manifestDao.saveManifestWithItems(
            manifest = offlineManifest.toEntity(),
            items = manifestItems.map { it.toEntity(offlineId) }
        )
        for (scanned in items) {
            val inv = scanned.inventoryItem
            val updatedInv = if (inv.tipo == TipoItem.REUTILIZABLE) {
                inv.copy(estatus = EstatusEquipo.EN_EVENTO)
            } else {
                inv.copy(stockDisponible = (inv.stockDisponible - scanned.cantidad).coerceAtLeast(0))
            }
            inventoryDao.upsert(updatedInv.toEntity())
        }
        pendingSyncDao.insert(
            PendingSyncActionEntity(
                actionType = ACTION_EXIT_MANIFEST,
                targetManifestId = offlineId,
                payloadJson = gson.toJson(request)
            )
        )
        return RepoResult.Success(
            data = offlineManifest,
            message = "$reason: Manifiesto guardado en SQLite ($offlineId) y encolado para sincronización.",
            isOfflineFallback = true
        )
    }

    suspend fun submitEntryManifest(
        manifest: Manifest,
        items: List<ManifestItem>,
        observacionesCierre: String
    ): RepoResult<Manifest> {
        val request = CloseEntryManifestRequest(
            observacionesCierre = observacionesCierre.trim(),
            enviarCorreo = true,
            items = items.map { item ->
                EntryItemReturnPayload(
                    itemId = item.itemId,
                    serial = item.serial,
                    devuelto = item.estadoRetorno == EstadoRetorno.DEVUELTO,
                    condicionRetorno = item.condicionRetorno.apiValue,
                    cantidadDevuelta = item.cantidadDevuelta,
                    notaRetorno = item.notaRetorno
                )
            }
        )

        return try {
            val response = api.closeEntryManifest(manifest.id, request)
            val closed = response.manifiesto.toDomain()
            manifestDao.saveManifestWithItems(
                manifest = closed.toEntity(),
                items = closed.items.map { it.toEntity(closed.id) }
            )
            RepoResult.Success(closed, message = response.message)
        } catch (e: IOException) {
            saveOfflineEntryManifest(manifest, items, request, "Sin conexión")
        } catch (e: HttpException) {
            saveOfflineEntryManifest(manifest, items, request, "Servidor HTTP ${e.code()}")
        }
    }

    private suspend fun saveOfflineEntryManifest(
        manifest: Manifest,
        items: List<ManifestItem>,
        request: CloseEntryManifestRequest,
        reason: String
    ): RepoResult<Manifest> {
        val offlineClosed = manifest.copy(
            estado = EstadoManifiesto.CERRADO,
            fechaCierre = DateUtils.todayIso(),
            items = items,
            pendingSync = true
        )
        manifestDao.saveManifestWithItems(
            manifest = offlineClosed.toEntity(),
            items = items.map { it.toEntity(offlineClosed.id) }
        )
        pendingSyncDao.insert(
            PendingSyncActionEntity(
                actionType = ACTION_ENTRY_MANIFEST,
                targetManifestId = manifest.id,
                payloadJson = gson.toJson(request)
            )
        )
        return RepoResult.Success(
            data = offlineClosed,
            message = "$reason: Cierre guardado en SQLite y encolado para sincronización.",
            isOfflineFallback = true
        )
    }

    suspend fun syncPendingActions(): Int {
        val pending = pendingSyncDao.getAll()
        var syncedCount = 0
        for (action in pending) {
            try {
                when (action.actionType) {
                    ACTION_EXIT_MANIFEST -> {
                        val req = gson.fromJson(action.payloadJson, CreateExitManifestRequest::class.java)
                        val response = api.createExitManifest(req)
                        val synced = response.manifiesto.toDomain()
                        manifestDao.deleteManifestById(action.targetManifestId)
                        manifestDao.saveManifestWithItems(
                            manifest = synced.toEntity(),
                            items = synced.items.map { it.toEntity(synced.id) }
                        )
                        pendingSyncDao.deleteById(action.id)
                        syncedCount++
                    }

                    ACTION_ENTRY_MANIFEST -> {
                        val req = gson.fromJson(action.payloadJson, CloseEntryManifestRequest::class.java)
                        val response = api.closeEntryManifest(action.targetManifestId, req)
                        val synced = response.manifiesto.toDomain()
                        manifestDao.saveManifestWithItems(
                            manifest = synced.toEntity(),
                            items = synced.items.map { it.toEntity(synced.id) }
                        )
                        pendingSyncDao.deleteById(action.id)
                        syncedCount++
                    }
                }
            } catch (_: Exception) {
                // Conservamos la acción pendiente en cola si sigue fallando
            }
        }
        return syncedCount
    }

    private fun parseHttpError(exception: HttpException, fallback: String): String {
        val raw = runCatching { exception.response()?.errorBody()?.string() }.getOrNull()
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { gson.fromJson(raw, ApiErrorResponse::class.java) }.getOrNull()
            val msg = parsed?.message ?: parsed?.error
            if (!msg.isNullOrBlank()) return msg
        }
        return "$fallback (HTTP ${exception.code()})"
    }

    companion object {
        private const val ACTION_EXIT_MANIFEST = "EXIT_MANIFEST"
        private const val ACTION_ENTRY_MANIFEST = "ENTRY_MANIFEST"
    }
}
