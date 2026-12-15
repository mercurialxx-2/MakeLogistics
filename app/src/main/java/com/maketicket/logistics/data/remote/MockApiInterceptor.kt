package com.maketicket.logistics.data.remote

import com.google.gson.Gson
import com.maketicket.logistics.data.local.AppDatabase
import com.maketicket.logistics.data.local.DatabaseSeeder
import com.maketicket.logistics.data.local.ManifestEntity
import com.maketicket.logistics.data.local.ManifestItemEntity
import com.maketicket.logistics.data.remote.dto.ApiErrorResponse
import com.maketicket.logistics.data.remote.dto.CloseEntryManifestRequest
import com.maketicket.logistics.data.remote.dto.CloseEntryManifestResponse
import com.maketicket.logistics.data.remote.dto.CreateExitManifestRequest
import com.maketicket.logistics.data.remote.dto.CreateExitManifestResponse
import com.maketicket.logistics.data.remote.dto.InventoryItemDto
import com.maketicket.logistics.data.remote.dto.JornadaDto
import com.maketicket.logistics.data.remote.dto.ManifestDto
import com.maketicket.logistics.data.remote.dto.ManifestItemDto
import com.maketicket.logistics.util.DateUtils
import com.maketicket.logistics.util.EmailValidator
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

interface MockStorageAdapter {
    fun getJornadas(): List<JornadaDto>
    fun getManifests(estado: String?, query: String?): List<ManifestDto>
    fun getManifestById(id: String): ManifestDto?
    fun findInventoryByQr(code: String): InventoryItemDto?
    fun searchInventory(query: String, tipo: String?): List<InventoryItemDto>
    fun createExitManifest(request: CreateExitManifestRequest): CreateExitManifestResponse
    fun closeEntryManifest(id: String, request: CloseEntryManifestRequest): CloseEntryManifestResponse?
}

/**
 * Adaptador persistente respaldado por Room SQLite ([AppDatabase]).
 * Todas las operaciones de ejemplo en Modo Prueba Offline leen y escriben directamente
 * en la base de datos local `maketicket_logistics.db`.
 */
class RoomMockStorageAdapter(private val db: AppDatabase) : MockStorageAdapter {

    private fun ensureSeeded() {
        runBlocking {
            DatabaseSeeder.seedIfEmpty(db)
        }
    }

    @Synchronized
    override fun getJornadas(): List<JornadaDto> = runBlocking {
        ensureSeeded()
        db.jornadaDao().getAll().map {
            JornadaDto(id = it.id, nombre = it.nombre, tipo = it.tipo, fecha = it.fecha)
        }
    }

    @Synchronized
    override fun getManifests(estado: String?, query: String?): List<ManifestDto> = runBlocking {
        ensureSeeded()
        val q = query?.trim().orEmpty()
        db.manifestDao().getAll()
            .filter { m ->
                val matchesEstado = estado.isNullOrBlank() || m.estado.equals(estado, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    m.numeroManifiesto.contains(q, ignoreCase = true) ||
                    m.nombreEvento.contains(q, ignoreCase = true) ||
                    m.responsableNombre.contains(q, ignoreCase = true) ||
                    m.responsableEmail.contains(q, ignoreCase = true)
                matchesEstado && matchesQuery
            }
            .map { entity ->
                val items = db.manifestDao().getItemsForManifest(entity.id).map { it.toDto() }
                entity.toDto(items)
            }
    }

    @Synchronized
    override fun getManifestById(id: String): ManifestDto? = runBlocking {
        ensureSeeded()
        val entity = db.manifestDao().getById(id) ?: return@runBlocking null
        val items = db.manifestDao().getItemsForManifest(entity.id).map { it.toDto() }
        entity.toDto(items)
    }

    @Synchronized
    override fun findInventoryByQr(code: String): InventoryItemDto? = runBlocking {
        ensureSeeded()
        db.inventoryDao().findByCode(code.trim())?.toDto()
    }

    @Synchronized
    override fun searchInventory(query: String, tipo: String?): List<InventoryItemDto> = runBlocking {
        ensureSeeded()
        db.inventoryDao().search(query.trim(), tipo).map { it.toDto() }
    }

    @Synchronized
    override fun createExitManifest(request: CreateExitManifestRequest): CreateExitManifestResponse = runBlocking {
        ensureSeeded()
        val existingNumbers = db.manifestDao().getAll()
            .mapNotNull { it.numeroManifiesto.removePrefix("MAN-").toIntOrNull() }
        val nextNumber = (existingNumbers.maxOrNull() ?: 38) + 1
        val numero = "MAN-%04d".format(nextNumber)

        val itemDtos = mutableListOf<ManifestItemDto>()
        val itemEntities = mutableListOf<ManifestItemEntity>()

        for (payload in request.items) {
            val inv = db.inventoryDao().findByCode(payload.serial)
                ?: db.inventoryDao().findByCode(payload.itemId)
                ?: continue

            if (inv.tipo.equals("Reutilizable", ignoreCase = true)) {
                db.inventoryDao().upsert(inv.copy(estatus = "En Evento"))
            } else {
                val remaining = (inv.stockDisponible - payload.cantidad).coerceAtLeast(0)
                db.inventoryDao().upsert(inv.copy(stockDisponible = remaining))
            }

            val mItem = ManifestItemEntity(
                manifestId = numero,
                itemId = inv.id,
                idSerial = inv.idSerial,
                material = inv.material,
                serial = inv.serial,
                descripcion = inv.descripcion,
                tipo = inv.tipo,
                cantidadSalida = payload.cantidad,
                cantidadDevuelta = 0,
                estadoRetorno = "Pendiente",
                condicionRetorno = "Operativo",
                notaRetorno = ""
            )
            itemEntities.add(mItem)
            itemDtos.add(mItem.toDto())
        }

        val manifestEntity = ManifestEntity(
            id = numero,
            numeroManifiesto = numero,
            tipo = request.tipoJornada,
            jornadaOpcional = request.jornadaOpcional,
            nombreEvento = request.nombreEvento.ifBlank { request.jornadaOpcional ?: "Jornada Logística" },
            fechaSalida = request.fechaSalida,
            fechaCierre = null,
            responsableNombre = EmailValidator.extractDisplayNameFromEmail(request.emailResponsable),
            responsableEmail = request.emailResponsable,
            observaciones = request.observaciones,
            estado = "Abierto",
            reutilizablesCount = itemEntities.count { it.tipo.equals("Reutilizable", ignoreCase = true) },
            consumiblesCount = itemEntities.count { it.tipo.equals("Consumible", ignoreCase = true) },
            pendingSync = false
        )

        db.manifestDao().saveManifestWithItems(manifestEntity, itemEntities)

        CreateExitManifestResponse(
            success = true,
            message = "Manifiesto $numero guardado en SQLite y enviado a ${request.emailResponsable}",
            manifiesto = manifestEntity.toDto(itemDtos)
        )
    }

    @Synchronized
    override fun closeEntryManifest(
        id: String,
        request: CloseEntryManifestRequest
    ): CloseEntryManifestResponse? = runBlocking {
        ensureSeeded()
        val existing = db.manifestDao().getById(id) ?: return@runBlocking null
        val existingItems = db.manifestDao().getItemsForManifest(existing.id)
        val updatesById = request.items.associateBy { it.itemId }

        val updatedEntities = existingItems.map { item ->
            val upd = updatesById[item.itemId]
            if (upd != null) {
                val inv = db.inventoryDao().findByCode(item.itemId)
                    ?: db.inventoryDao().findByCode(item.serial)
                if (inv != null) {
                    if (item.tipo.equals("Reutilizable", ignoreCase = true)) {
                        val newEstatus = if (upd.condicionRetorno.equals("Dañado", ignoreCase = true)) {
                            "Dañado"
                        } else {
                            "Operativo"
                        }
                        db.inventoryDao().upsert(inv.copy(estatus = newEstatus))
                    } else if (upd.cantidadDevuelta > 0) {
                        db.inventoryDao().upsert(inv.copy(stockDisponible = inv.stockDisponible + upd.cantidadDevuelta))
                    }
                }
                item.copy(
                    estadoRetorno = if (upd.devuelto) "Devuelto" else "Pendiente",
                    condicionRetorno = upd.condicionRetorno,
                    cantidadDevuelta = upd.cantidadDevuelta,
                    notaRetorno = upd.notaRetorno
                )
            } else {
                item
            }
        }

        val updatedObs = buildString {
            append(existing.observaciones)
            if (request.observacionesCierre.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("Cierre: ").append(request.observacionesCierre)
            }
        }

        val closedEntity = existing.copy(
            estado = "Cerrado",
            fechaCierre = DateUtils.todayIso(),
            observaciones = updatedObs,
            updatedAt = System.currentTimeMillis()
        )
        db.manifestDao().saveManifestWithItems(closedEntity, updatedEntities)

        CloseEntryManifestResponse(
            success = true,
            message = "Manifiesto ${closedEntity.numeroManifiesto} cerrado en SQLite y acta enviada a ${closedEntity.responsableEmail}",
            manifiesto = closedEntity.toDto(updatedEntities.map { it.toDto() })
        )
    }

    private fun com.maketicket.logistics.data.local.InventoryItemEntity.toDto() = InventoryItemDto(
        id = id,
        idSerial = idSerial,
        material = material,
        serial = serial,
        descripcion = descripcion,
        tipo = tipo,
        estatus = estatus,
        stockDisponible = stockDisponible,
        unidadMedida = unidadMedida
    )

    private fun ManifestItemEntity.toDto() = ManifestItemDto(
        itemId = itemId,
        idSerial = idSerial,
        material = material,
        serial = serial,
        descripcion = descripcion,
        tipo = tipo,
        cantidadSalida = cantidadSalida,
        cantidadDevuelta = cantidadDevuelta,
        estadoRetorno = estadoRetorno,
        condicionRetorno = condicionRetorno,
        notaRetorno = notaRetorno
    )

    private fun ManifestEntity.toDto(items: List<ManifestItemDto>) = ManifestDto(
        id = id,
        numeroManifiesto = numeroManifiesto,
        tipo = tipo,
        jornadaOpcional = jornadaOpcional,
        nombreEvento = nombreEvento,
        fechaSalida = fechaSalida,
        fechaCierre = fechaCierre,
        responsableNombre = responsableNombre,
        responsableEmail = responsableEmail,
        observaciones = observaciones,
        estado = estado,
        reutilizablesCount = reutilizablesCount,
        consumiblesCount = consumiblesCount,
        items = items
    )
}

/**
 * Implementación en memoria utilizada en pruebas unitarias rápidas sin contexto Android.
 */
class MockLogisticsStore : MockStorageAdapter {

    private var nextManifestSeq = 39

    private val jornadas = DatabaseSeeder.sampleJornadas().map {
        JornadaDto(it.id, it.nombre, it.tipo, it.fecha)
    }

    private val inventory = DatabaseSeeder.sampleInventory().map {
        InventoryItemDto(it.id, it.idSerial, it.material, it.serial, it.descripcion, it.tipo, it.estatus, it.stockDisponible, it.unidadMedida)
    }.toMutableList()

    private val manifests = DatabaseSeeder.sampleManifestsWithItems().map { (m, items) ->
        ManifestDto(
            id = m.id,
            numeroManifiesto = m.numeroManifiesto,
            tipo = m.tipo,
            jornadaOpcional = m.jornadaOpcional,
            nombreEvento = m.nombreEvento,
            fechaSalida = m.fechaSalida,
            fechaCierre = m.fechaCierre,
            responsableNombre = m.responsableNombre,
            responsableEmail = m.responsableEmail,
            observaciones = m.observaciones,
            estado = m.estado,
            reutilizablesCount = m.reutilizablesCount,
            consumiblesCount = m.consumiblesCount,
            items = items.map {
                ManifestItemDto(it.itemId, it.idSerial, it.material, it.serial, it.descripcion, it.tipo, it.cantidadSalida, it.cantidadDevuelta, it.estadoRetorno, it.condicionRetorno, it.notaRetorno)
            }
        )
    }.toMutableList()

    @Synchronized
    override fun getJornadas(): List<JornadaDto> = jornadas

    @Synchronized
    override fun getManifests(estado: String?, query: String?): List<ManifestDto> {
        return manifests.filter { m ->
            val matchesEstado = estado.isNullOrBlank() || m.estado.equals(estado, ignoreCase = true)
            val q = query?.trim().orEmpty()
            val matchesQuery = q.isEmpty() ||
                m.numeroManifiesto.contains(q, ignoreCase = true) ||
                m.nombreEvento.contains(q, ignoreCase = true) ||
                m.responsableNombre.contains(q, ignoreCase = true) ||
                m.responsableEmail.contains(q, ignoreCase = true)
            matchesEstado && matchesQuery
        }
    }

    @Synchronized
    override fun getManifestById(id: String): ManifestDto? =
        manifests.firstOrNull { it.id.equals(id, ignoreCase = true) || it.numeroManifiesto.equals(id, ignoreCase = true) }

    @Synchronized
    override fun findInventoryByQr(code: String): InventoryItemDto? {
        val normalized = code.trim()
        return inventory.firstOrNull {
            it.serial.equals(normalized, ignoreCase = true) ||
                it.idSerial.equals(normalized, ignoreCase = true) ||
                it.id.equals(normalized, ignoreCase = true)
        }
    }

    @Synchronized
    override fun searchInventory(query: String, tipo: String?): List<InventoryItemDto> {
        val q = query.trim()
        return inventory.filter { item ->
            val matchesTipo = tipo.isNullOrBlank() || item.tipo.equals(tipo, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                item.idSerial.contains(q, ignoreCase = true) ||
                item.serial.contains(q, ignoreCase = true) ||
                item.descripcion.contains(q, ignoreCase = true) ||
                item.material.contains(q, ignoreCase = true)
            matchesTipo && matchesQuery
        }
    }

    @Synchronized
    override fun createExitManifest(request: CreateExitManifestRequest): CreateExitManifestResponse {
        val numero = "MAN-%04d".format(nextManifestSeq++)
        val manifestItems = mutableListOf<ManifestItemDto>()

        for (payload in request.items) {
            val invIndex = inventory.indexOfFirst {
                it.id.equals(payload.itemId, ignoreCase = true) ||
                    it.serial.equals(payload.serial, ignoreCase = true)
            }
            if (invIndex >= 0) {
                val item = inventory[invIndex]
                if (item.tipo.equals("Reutilizable", ignoreCase = true)) {
                    inventory[invIndex] = item.copy(estatus = "En Evento")
                } else {
                    val remaining = (item.stockDisponible - payload.cantidad).coerceAtLeast(0)
                    inventory[invIndex] = item.copy(stockDisponible = remaining)
                }
                manifestItems.add(
                    ManifestItemDto(
                        itemId = item.id,
                        idSerial = item.idSerial,
                        material = item.material,
                        serial = item.serial,
                        descripcion = item.descripcion,
                        tipo = item.tipo,
                        cantidadSalida = payload.cantidad,
                        cantidadDevuelta = 0,
                        estadoRetorno = "Pendiente",
                        condicionRetorno = "Operativo"
                    )
                )
            }
        }

        val created = ManifestDto(
            id = numero,
            numeroManifiesto = numero,
            tipo = request.tipoJornada,
            jornadaOpcional = request.jornadaOpcional,
            nombreEvento = request.nombreEvento.ifBlank { request.jornadaOpcional ?: "Jornada Logística" },
            fechaSalida = request.fechaSalida,
            fechaCierre = null,
            responsableNombre = EmailValidator.extractDisplayNameFromEmail(request.emailResponsable),
            responsableEmail = request.emailResponsable,
            observaciones = request.observaciones,
            estado = "Abierto",
            reutilizablesCount = manifestItems.count { it.tipo.equals("Reutilizable", ignoreCase = true) },
            consumiblesCount = manifestItems.count { it.tipo.equals("Consumible", ignoreCase = true) },
            items = manifestItems
        )

        manifests.add(0, created)

        return CreateExitManifestResponse(
            success = true,
            message = "Manifiesto $numero creado y enviado a ${request.emailResponsable}",
            manifiesto = created
        )
    }

    @Synchronized
    override fun closeEntryManifest(id: String, request: CloseEntryManifestRequest): CloseEntryManifestResponse? {
        val mIndex = manifests.indexOfFirst { it.id.equals(id, ignoreCase = true) }
        if (mIndex < 0) return null

        val existing = manifests[mIndex]
        val updatesById = request.items.associateBy { it.itemId }

        val updatedItems = existing.items.map { item ->
            val upd = updatesById[item.itemId]
            if (upd != null) {
                val invIndex = inventory.indexOfFirst { it.id.equals(item.itemId, ignoreCase = true) }
                if (invIndex >= 0) {
                    val inv = inventory[invIndex]
                    if (item.tipo.equals("Reutilizable", ignoreCase = true)) {
                        val newEstatus = if (upd.condicionRetorno.equals("Dañado", ignoreCase = true)) {
                            "Dañado"
                        } else {
                            "Operativo"
                        }
                        inventory[invIndex] = inv.copy(estatus = newEstatus)
                    } else if (upd.cantidadDevuelta > 0) {
                        inventory[invIndex] = inv.copy(stockDisponible = inv.stockDisponible + upd.cantidadDevuelta)
                    }
                }
                item.copy(
                    estadoRetorno = if (upd.devuelto) "Devuelto" else "Pendiente",
                    condicionRetorno = upd.condicionRetorno,
                    cantidadDevuelta = upd.cantidadDevuelta,
                    notaRetorno = upd.notaRetorno
                )
            } else {
                item
            }
        }

        val updatedObs = buildString {
            append(existing.observaciones)
            if (request.observacionesCierre.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("Cierre: ").append(request.observacionesCierre)
            }
        }

        val closed = existing.copy(
            estado = "Cerrado",
            fechaCierre = DateUtils.todayIso(),
            observaciones = updatedObs,
            items = updatedItems
        )
        manifests[mIndex] = closed

        return CloseEntryManifestResponse(
            success = true,
            message = "Manifiesto ${closed.numeroManifiesto} cerrado y acta enviada a ${closed.responsableEmail}",
            manifiesto = closed
        )
    }
}

/**
 * Interceptor OkHttp para Modo Demo / Pruebas Offline respaldado por SQLite.
 * Cuando [DemoModeManager.isDemoMode] es true, responde usando [storage] (Room en Android).
 * Cuando es false, deja pasar la petición hacia la URL real configurada en BuildConfig.BASE_URL.
 */
class MockApiInterceptor(
    private val demoModeManager: DemoModeManager,
    private val storage: MockStorageAdapter = MockLogisticsStore(),
    private val gson: Gson = Gson()
) : Interceptor {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!demoModeManager.isDemoMode.value) {
            return chain.proceed(request)
        }

        runCatching { Thread.sleep(80L) }

        val path = request.url.encodedPath
        val method = request.method.uppercase()

        return when {
            method == "GET" && path.endsWith("/api/logistics/manifests") -> {
                val estado = request.url.queryParameter("estado")
                val q = request.url.queryParameter("q")
                jsonResponse(request, 200, gson.toJson(storage.getManifests(estado, q)))
            }

            method == "GET" && path.contains("/api/logistics/manifests/") -> {
                val id = decodeSegment(path.substringAfterLast("/"))
                val manifest = storage.getManifestById(id)
                if (manifest != null) {
                    jsonResponse(request, 200, gson.toJson(manifest))
                } else {
                    errorResponse(request, 404, "Manifiesto $id no encontrado")
                }
            }

            method == "GET" && path.endsWith("/api/logistics/jornadas") -> {
                jsonResponse(request, 200, gson.toJson(storage.getJornadas()))
            }

            method == "GET" && path.contains("/api/logistics/items/scan/") -> {
                val code = decodeSegment(path.substringAfterLast("/"))
                val item = storage.findInventoryByQr(code)
                if (item != null) {
                    jsonResponse(request, 200, gson.toJson(item))
                } else {
                    errorResponse(request, 404, "Código QR '$code' no encontrado en inventario MakeTicket")
                }
            }

            method == "GET" && path.endsWith("/api/logistics/items/search") -> {
                val query = request.url.queryParameter("q").orEmpty()
                val tipo = request.url.queryParameter("tipo")
                jsonResponse(request, 200, gson.toJson(storage.searchInventory(query, tipo)))
            }

            method == "POST" && path.endsWith("/api/logistics/exit-manifest") -> {
                val bodyStr = readRequestBody(request)
                val payload = gson.fromJson(bodyStr, CreateExitManifestRequest::class.java)
                val result = storage.createExitManifest(payload)
                jsonResponse(request, 201, gson.toJson(result))
            }

            method == "POST" && path.contains("/api/logistics/entry-manifest/") -> {
                val id = decodeSegment(path.substringAfterLast("/"))
                val bodyStr = readRequestBody(request)
                val payload = gson.fromJson(bodyStr, CloseEntryManifestRequest::class.java)
                val result = storage.closeEntryManifest(id, payload)
                if (result != null) {
                    jsonResponse(request, 200, gson.toJson(result))
                } else {
                    errorResponse(request, 404, "Manifiesto $id no encontrado")
                }
            }

            else -> errorResponse(request, 404, "Endpoint mock no soportado: $method $path")
        }
    }

    private fun decodeSegment(segment: String): String =
        URLDecoder.decode(segment, StandardCharsets.UTF_8.name())

    private fun readRequestBody(request: okhttp3.Request): String {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun jsonResponse(request: okhttp3.Request, code: Int, json: String): Response {
        return Response.Builder()
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .body(json.toResponseBody(jsonMediaType))
            .build()
    }

    private fun errorResponse(request: okhttp3.Request, code: Int, message: String): Response {
        val json = gson.toJson(ApiErrorResponse(error = message, message = message))
        return jsonResponse(request, code, json)
    }
}
