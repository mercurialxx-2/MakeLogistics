package com.maketicket.logistics.data.remote

import com.maketicket.logistics.data.remote.dto.CloseEntryManifestRequest
import com.maketicket.logistics.data.remote.dto.CloseEntryManifestResponse
import com.maketicket.logistics.data.remote.dto.CreateExitManifestRequest
import com.maketicket.logistics.data.remote.dto.CreateExitManifestResponse
import com.maketicket.logistics.data.remote.dto.InventoryItemDto
import com.maketicket.logistics.data.remote.dto.JornadaDto
import com.maketicket.logistics.data.remote.dto.ManifestDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato REST de MakeTicket Logistics.
 * Todas las rutas son relativas a BuildConfig.BASE_URL (configurada en app/build.gradle.kts).
 */
interface MakeTicketApiService {

    @GET("api/logistics/manifests")
    suspend fun getManifests(
        @Query("estado") estado: String? = null,
        @Query("q") query: String? = null
    ): List<ManifestDto>

    @GET("api/logistics/manifests/{id}")
    suspend fun getManifestDetail(
        @Path("id") id: String
    ): ManifestDto

    @GET("api/logistics/jornadas")
    suspend fun getJornadas(): List<JornadaDto>

    @GET("api/logistics/items/scan/{codigoQr}")
    suspend fun scanItem(
        @Path("codigoQr") codigoQr: String
    ): InventoryItemDto

    @GET("api/logistics/items/search")
    suspend fun searchItems(
        @Query("q") query: String,
        @Query("tipo") tipo: String? = null
    ): List<InventoryItemDto>

    @POST("api/logistics/exit-manifest")
    suspend fun createExitManifest(
        @Body request: CreateExitManifestRequest
    ): CreateExitManifestResponse

    @POST("api/logistics/entry-manifest/{id}")
    suspend fun closeEntryManifest(
        @Path("id") id: String,
        @Body request: CloseEntryManifestRequest
    ): CloseEntryManifestResponse
}
