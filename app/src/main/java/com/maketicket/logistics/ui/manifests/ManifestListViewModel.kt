package com.maketicket.logistics.ui.manifests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.maketicket.logistics.data.remote.DemoModeManager
import com.maketicket.logistics.data.repository.LogisticsRepository
import com.maketicket.logistics.data.repository.RepoResult
import com.maketicket.logistics.domain.model.EstadoManifiesto
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ManifestStatusFilter(val label: String) {
    TODOS("Todos"),
    ABIERTO("Abiertos"),
    CERRADO("Cerrados")
}

enum class ManifestTipoFilter(val label: String) {
    TODOS("Todos"),
    EXTERNA("Externa"),
    INTERNA("Interna")
}

data class ManifestListUiState(
    val manifests: List<Manifest> = emptyList(),
    val jornadas: List<JornadaOption> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val statusFilter: ManifestStatusFilter = ManifestStatusFilter.TODOS,
    val tipoFilter: ManifestTipoFilter = ManifestTipoFilter.TODOS,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isDemoMode: Boolean = true,
    val pendingSyncCount: Int = 0,
    val bannerMessage: String? = null,
    val selectedClosedManifestDetail: Manifest? = null,
    val showDatabaseDialog: Boolean = false
)

class ManifestListViewModel(
    private val repository: LogisticsRepository,
    private val demoModeManager: DemoModeManager
) : ViewModel() {

    private val statusFilter = MutableStateFlow(ManifestStatusFilter.TODOS)
    private val tipoFilter = MutableStateFlow(ManifestTipoFilter.TODOS)
    private val searchQuery = MutableStateFlow("")
    private val isLoading = MutableStateFlow(false)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private val selectedClosedDetail = MutableStateFlow<Manifest?>(null)
    private val showDatabaseDialog = MutableStateFlow(false)

    private val filtersFlow = combine(statusFilter, tipoFilter, searchQuery) { s, t, q ->
        Triple(s, t, q)
    }

    private val dbTablesFlow = combine(
        repository.observeManifests(),
        repository.observeJornadas(),
        repository.observeInventory()
    ) { manifests, jornadas, inventory ->
        Triple(manifests, jornadas, inventory)
    }

    private val metaFlow = combine(
        isLoading,
        demoModeManager.isDemoMode,
        repository.observePendingSyncCount(),
        bannerMessage,
        combine(selectedClosedDetail, showDatabaseDialog) { closed, dbDialog -> closed to dbDialog }
    ) { loading, demo, pendingCount, banner, (closedDetail, dbDialog) ->
        MetaState(loading, demo, pendingCount, banner, closedDetail, dbDialog)
    }

    val uiState: StateFlow<ManifestListUiState> = combine(
        dbTablesFlow,
        filtersFlow,
        metaFlow
    ) { (allManifests, jornadas, inventory), (status, tipo, query), meta ->
        val filtered = allManifests.filter { m ->
            val matchesStatus = when (status) {
                ManifestStatusFilter.TODOS -> true
                ManifestStatusFilter.ABIERTO -> m.estado == EstadoManifiesto.ABIERTO
                ManifestStatusFilter.CERRADO -> m.estado == EstadoManifiesto.CERRADO
            }
            val matchesTipo = when (tipo) {
                ManifestTipoFilter.TODOS -> true
                ManifestTipoFilter.EXTERNA -> m.tipo == TipoJornada.EXTERNA
                ManifestTipoFilter.INTERNA -> m.tipo == TipoJornada.INTERNA
            }
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                m.numeroManifiesto.contains(q, ignoreCase = true) ||
                m.nombreEvento.contains(q, ignoreCase = true) ||
                (m.jornadaOpcional?.contains(q, ignoreCase = true) == true) ||
                m.responsableNombre.contains(q, ignoreCase = true) ||
                m.responsableEmail.contains(q, ignoreCase = true)
            matchesStatus && matchesTipo && matchesQuery
        }

        ManifestListUiState(
            manifests = filtered,
            jornadas = jornadas,
            inventory = inventory,
            statusFilter = status,
            tipoFilter = tipo,
            searchQuery = query,
            isLoading = meta.loading,
            isDemoMode = meta.demo,
            pendingSyncCount = meta.pendingCount,
            bannerMessage = meta.banner,
            selectedClosedManifestDetail = meta.closedDetail,
            showDatabaseDialog = meta.showDatabaseDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ManifestListUiState(isLoading = true)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            isLoading.value = true
            when (val res = repository.refreshManifests()) {
                is RepoResult.Success -> bannerMessage.value = res.message
                is RepoResult.Error -> bannerMessage.value = res.message
            }
            isLoading.value = false
        }
    }

    fun setStatusFilter(filter: ManifestStatusFilter) {
        statusFilter.value = filter
    }

    fun setTipoFilter(filter: ManifestTipoFilter) {
        tipoFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setDemoMode(enabled: Boolean) {
        demoModeManager.setDemoMode(enabled)
        refresh()
    }

    fun syncPending() {
        viewModelScope.launch {
            isLoading.value = true
            val synced = repository.syncPendingActions()
            bannerMessage.value = if (synced > 0) {
                "Se sincronizaron $synced manifiesto(s) pendiente(s) con el servidor."
            } else {
                "No se pudieron sincronizar los pendientes. Verifica tu conexión."
            }
            refresh()
        }
    }

    fun openDatabaseDialog() {
        showDatabaseDialog.value = true
    }

    fun closeDatabaseDialog() {
        showDatabaseDialog.value = false
    }

    fun addJornada(nombre: String, tipo: TipoJornada, fecha: String, ubicacion: String) {
        if (nombre.isBlank()) return
        viewModelScope.launch {
            repository.addLocalJornada(nombre, tipo, fecha, ubicacion)
            bannerMessage.value = "Jornada '$nombre' guardada en SQLite."
        }
    }

    fun deleteJornada(id: String) {
        viewModelScope.launch {
            repository.deleteLocalJornada(id)
        }
    }

    fun addInventoryExample(serial: String, descripcion: String, material: String, tipo: TipoItem, stock: Int) {
        if (serial.isBlank() || descripcion.isBlank()) return
        viewModelScope.launch {
            repository.addLocalInventoryExample(serial, descripcion, material, tipo, stock)
            bannerMessage.value = "Equipo/Consumible '$serial' guardado en SQLite."
        }
    }

    fun resetSampleDatabase() {
        viewModelScope.launch {
            isLoading.value = true
            repository.resetSampleDatabase()
            bannerMessage.value = "Base de datos SQLite restablecida con los ejemplos iniciales."
            isLoading.value = false
        }
    }

    fun openClosedManifestDetail(manifestId: String) {
        viewModelScope.launch {
            when (val res = repository.getManifestDetail(manifestId)) {
                is RepoResult.Success -> selectedClosedDetail.value = res.data
                is RepoResult.Error -> bannerMessage.value = res.message
            }
        }
    }

    fun dismissClosedManifestDetail() {
        selectedClosedDetail.value = null
    }

    fun dismissBanner() {
        bannerMessage.value = null
    }

    private data class MetaState(
        val loading: Boolean,
        val demo: Boolean,
        val pendingCount: Int,
        val banner: String?,
        val closedDetail: Manifest?,
        val showDatabaseDialog: Boolean
    )

    class Factory(
        private val repository: LogisticsRepository,
        private val demoModeManager: DemoModeManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ManifestListViewModel(repository, demoModeManager) as T
        }
    }
}
