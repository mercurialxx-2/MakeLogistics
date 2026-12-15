package com.maketicket.logistics

import android.app.Application
import com.maketicket.logistics.data.local.AppDatabase
import com.maketicket.logistics.data.local.DatabaseSeeder
import com.maketicket.logistics.data.remote.DemoModeManager
import com.maketicket.logistics.data.remote.NetworkModule
import com.maketicket.logistics.data.repository.LogisticsRepository
import com.maketicket.logistics.util.ScanFeedbackHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val demoModeManager = DemoModeManager(application)
    val database = AppDatabase.getInstance(application)
    private val okHttpClient = NetworkModule.createOkHttpClient(demoModeManager, database)
    private val apiService = NetworkModule.createApiService(okHttpClient)

    val repository = LogisticsRepository(
        api = apiService,
        database = database
    )

    val feedbackHelper = ScanFeedbackHelper(application)
}

class MakeTicketApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Garantiza la carga inicial de ejemplos en SQLite (Jornadas, Inventario, Manifiestos, Emails)
        appScope.launch {
            DatabaseSeeder.seedIfEmpty(container.database)
        }
    }
}
