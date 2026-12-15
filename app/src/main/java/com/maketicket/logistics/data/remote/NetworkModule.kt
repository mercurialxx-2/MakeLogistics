package com.maketicket.logistics.data.remote

import com.maketicket.logistics.BuildConfig
import com.maketicket.logistics.data.local.AppDatabase
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Proveedor de red Retrofit 2 + OkHttp para MakeTicket Logistics.
 *
 * CONFIGURACIÓN DE URL BASE:
 * La constante [BuildConfig.BASE_URL] se define en `app/build.gradle.kts`
 * (por defecto "https://administrador.maketicket.com.ve/").
 * Para apuntar a un servidor local o staging, actualiza `buildConfigField("String", "BASE_URL", ...)`
 * en `app/build.gradle.kts` y desactiva el switch "Modo Prueba Offline" en la barra superior.
 */
object NetworkModule {

    fun createOkHttpClient(
        demoModeManager: DemoModeManager,
        database: AppDatabase
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.BASIC
            }
        }

        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            // MockApiInterceptor lee y escribe en SQLite (Room) cuando DemoModeManager.isDemoMode es true
            .addInterceptor(MockApiInterceptor(demoModeManager, RoomMockStorageAdapter(database)))
            .addInterceptor(loggingInterceptor)
            .build()
    }

    fun createApiService(okHttpClient: OkHttpClient): MakeTicketApiService {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MakeTicketApiService::class.java)
    }
}
