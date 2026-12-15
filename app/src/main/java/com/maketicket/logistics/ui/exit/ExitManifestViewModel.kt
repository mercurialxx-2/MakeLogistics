package com.maketicket.logistics.ui.exit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.maketicket.logistics.data.repository.LogisticsRepository
import com.maketicket.logistics.data.repository.RepoResult
import com.maketicket.logistics.domain.model.EstatusEquipo
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.ScannedExitItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada
import com.maketicket.logistics.util.DateUtils
import com.maketicket.logistics.util.EmailValidator
import com.maketicket.logistics.util.QrCodeParser
import com.maketicket.logistics.util.ScanFeedbackHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanAlert(
    val message: String,
    val isError: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

enum class FranjaHoraria(val label: String) {
    MANANA("Mañana"),
    TARDE("Tarde"),
    NOCHE("Noche")
}

data class ExitManifestUiState(
    val tipoJornada: TipoJornada = TipoJornada.EXTERNA,
    val jornadas: List<JornadaOption> = emptyList(),
    val selectedJornada: JornadaOption? = null,
    val selectedFranjas: Set<FranjaHoraria> = setOf(FranjaHoraria.TARDE),
    val nombreEvento: String = "",
    val emailResponsable: String = "",
    val emailError: String? = null,
    val emailHistory: List<String> = emptyList(),
    val fechaSalida: String = DateUtils.todayIso(),
    val observaciones: String = "",
    val scannedItems: List<ScannedExitItem> = emptyList(),
    val pendingConsumableForDialog: InventoryItem? = null,
    val unregisteredQrCode: String? = null,
    val alertBanner: ScanAlert? = null,
    val isProcessingScan: Boolean = false,
    val showManualSearchDialog: Boolean = false,
    val manualSearchQuery: String = "",
    val manualSearchTipoFilter: TipoItem? = null,
    val manualSearchResults: List<InventoryItem> = emptyList(),
    val isSearchingManual: Boolean = false,
    val isSubmitting: Boolean = false,
    val createdManifest: Manifest? = null,
    val submitResultMessage: String? = null
) {
    val reutilizablesCount: Int
        get() = scannedItems.count { it.inventoryItem.tipo == TipoItem.REUTILIZABLE }

    val consumiblesCount: Int
        get() = scannedItems.count { it.inventoryItem.tipo == TipoItem.CONSUMIBLE }

    val consumiblesTotalUnits: Int
        get() = scannedItems
            .filter { it.inventoryItem.tipo == TipoItem.CONSUMIBLE }
            .sumOf { it.cantidad }

    val canSubmit: Boolean
        get() = !isSubmitting &&
            scannedItems.isNotEmpty() &&
            EmailValidator.isValid(emailResponsable) &&
            nombreEvento.isNotBlank()
}

class ExitManifestViewModel(
    private val repository: LogisticsRepository,
    private val feedbackHelper: ScanFeedbackHelper
) : ViewModel() {

    private val _state = MutableStateFlow(ExitManifestUiState())

    val uiState: StateFlow<ExitManifestUiState> = combine(
        _state,
        repository.observeEmailHistory(),
        repository.observeJornadas()
    ) { state, emails, jornadas ->
        val syncedSelected = state.selectedJornada
            ?: jornadas.firstOrNull { it.nombre.equals(combinationNameFor(state.selectedFranjas), ignoreCase = true) }
        state.copy(
            emailHistory = emails,
            jornadas = jornadas,
            selectedJornada = syncedSelected
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExitManifestUiState()
    )

    private var lastScanProcessedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.refreshJornadas()
        }
    }

    fun selectTipoJornada(tipo: TipoJornada) {
        _state.update { it.copy(tipoJornada = tipo) }
    }

    fun toggleFranja(franja: FranjaHoraria) {
        _state.update { current ->
            val next = current.selectedFranjas.toMutableSet()
            if (next.contains(franja)) {
                if (next.size > 1) next.remove(franja)
            } else {
                next.add(franja)
            }
            val targetName = combinationNameFor(next)
            val matched = current.jornadas.firstOrNull { it.nombre.equals(targetName, ignoreCase = true) }
                ?: JornadaOption(
                    id = "JOR-CUSTOM",
                    nombre = targetName,
                    tipo = current.tipoJornada,
                    fecha = scheduleDescriptionFor(next)
                )
            current.copy(
                selectedFranjas = next,
                selectedJornada = matched
            )
        }
    }

    fun selectJornada(jornada: JornadaOption?) {
        _state.update { current ->
            val franjas = if (jornada != null) franjasFromName(jornada.nombre) else current.selectedFranjas
            current.copy(
                selectedJornada = jornada,
                selectedFranjas = franjas
            )
        }
    }

    fun updateNombreEvento(value: String) {
        _state.update { it.copy(nombreEvento = value) }
    }

    fun updateEmailResponsable(value: String) {
        val trimmed = value.trim()
        val error = when {
            trimmed.isEmpty() -> "El email del responsable es obligatorio"
            !EmailValidator.isValid(trimmed) -> "Formato de correo inválido (ej: usuario@maketicket.com.ve)"
            else -> null
        }
        _state.update { it.copy(emailResponsable = value, emailError = error) }
    }

    fun updateFechaSalida(isoDate: String) {
        _state.update { it.copy(fechaSalida = isoDate) }
    }

    fun updateObservaciones(value: String) {
        _state.update { it.copy(observaciones = value) }
    }

    fun onQrDetected(rawQr: String, bypassCooldown: Boolean = false) {
        val now = System.currentTimeMillis()
        val currentState = _state.value

        if (currentState.isProcessingScan ||
            currentState.pendingConsumableForDialog != null ||
            currentState.unregisteredQrCode != null
        ) {
            return
        }

        if (!bypassCooldown && (now - lastScanProcessedAtMs) < SCAN_COOLDOWN_MS) {
            return
        }

        val extractedCode = QrCodeParser.extractCode(rawQr)
        if (extractedCode.isBlank()) return

        lastScanProcessedAtMs = now
        processScannedCode(extractedCode)
    }

    private fun processScannedCode(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(isProcessingScan = true) }

            when (val res = repository.scanItem(code)) {
                is RepoResult.Error -> {
                    _state.update {
                        it.copy(
                            isProcessingScan = false,
                            unregisteredQrCode = if (res.isNotFound) code else null,
                            alertBanner = if (res.isNotFound) null else ScanAlert(res.message, isError = true)
                        )
                    }
                    if (!res.isNotFound) {
                        feedbackHelper.playError()
                    }
                }

                is RepoResult.Success -> {
                    _state.update { it.copy(isProcessingScan = false) }
                    handleFoundItem(res.data)
                }
            }
        }
    }

    fun registerAndAddScannedQr(code: String, descripcion: String, tipo: TipoItem, stock: Int = 50) {
        viewModelScope.launch {
            val newItem = repository.addLocalInventoryExample(
                serial = code,
                descripcion = descripcion.ifBlank { "Equipo QR $code" },
                material = if (tipo == TipoItem.REUTILIZABLE) "equipo" else "consumible",
                tipo = tipo,
                stock = stock
            )
            _state.update { it.copy(unregisteredQrCode = null) }
            handleFoundItem(newItem)
        }
    }

    fun dismissUnregisteredQrDialog() {
        _state.update { it.copy(unregisteredQrCode = null) }
    }

    fun handleFoundItem(item: InventoryItem) {
        val currentItems = _state.value.scannedItems
        if (item.tipo == TipoItem.REUTILIZABLE) {
            if (item.estatus != EstatusEquipo.OPERATIVO) {
                feedbackHelper.playError()
                _state.update {
                    it.copy(
                        alertBanner = ScanAlert(
                            message = "Rechazado: ${item.descripcion} (${item.serial}) tiene estatus '${item.estatus.apiValue}', debe estar 'Operativo'.",
                            isError = true
                        )
                    )
                }
                return
            }

            val alreadyAdded = currentItems.any {
                it.inventoryItem.id == item.id ||
                    it.inventoryItem.serial.equals(item.serial, ignoreCase = true)
            }
            if (alreadyAdded) {
                feedbackHelper.playError()
                _state.update {
                    it.copy(
                        alertBanner = ScanAlert(
                            message = "Duplicado: ${item.descripcion} (${item.serial}) ya está en el manifiesto.",
                            isError = true
                        )
                    )
                }
                return
            }

            feedbackHelper.playSuccess()
            _state.update {
                it.copy(
                    scannedItems = listOf(ScannedExitItem(item, 1)) + it.scannedItems,
                    alertBanner = ScanAlert(
                        message = "Agregado: ${item.descripcion} (${item.serial})",
                        isError = false
                    )
                )
            }
        } else {
            if (item.stockDisponible <= 0) {
                feedbackHelper.playError()
                _state.update {
                    it.copy(
                        alertBanner = ScanAlert(
                            message = "Sin stock disponible para ${item.descripcion}.",
                            isError = true
                        )
                    )
                }
                return
            }

            _state.update { it.copy(pendingConsumableForDialog = item) }
        }
    }

    fun confirmConsumableQuantity(item: InventoryItem, quantity: Int) {
        val existingQty = _state.value.scannedItems
            .firstOrNull { it.inventoryItem.id == item.id }
            ?.cantidad ?: 0
        val newTotal = (existingQty + quantity).coerceAtMost(item.stockDisponible)

        if (quantity <= 0 || newTotal <= 0) {
            dismissConsumableDialog()
            return
        }

        feedbackHelper.playSuccess()
        _state.update { current ->
            val withoutItem = current.scannedItems.filterNot { it.inventoryItem.id == item.id }
            val updatedList = listOf(ScannedExitItem(item, newTotal)) + withoutItem
            current.copy(
                scannedItems = updatedList,
                pendingConsumableForDialog = null,
                alertBanner = ScanAlert(
                    message = "Consumible agregado: ${item.descripcion} ($newTotal ${item.unidadMedida})",
                    isError = false
                )
            )
        }
    }

    fun dismissConsumableDialog() {
        _state.update { it.copy(pendingConsumableForDialog = null) }
    }

    fun removeScannedItem(itemId: String) {
        _state.update { current ->
            current.copy(
                scannedItems = current.scannedItems.filterNot { it.inventoryItem.id == itemId }
            )
        }
    }

    fun openManualSearch() {
        _state.update { it.copy(showManualSearchDialog = true) }
        executeManualSearch()
    }

    fun closeManualSearch() {
        _state.update { it.copy(showManualSearchDialog = false) }
    }

    fun updateManualSearchQuery(query: String) {
        _state.update { it.copy(manualSearchQuery = query) }
        executeManualSearch()
    }

    fun updateManualSearchTipo(tipo: TipoItem?) {
        _state.update { it.copy(manualSearchTipoFilter = tipo) }
        executeManualSearch()
    }

    fun executeManualSearch() {
        val query = _state.value.manualSearchQuery
        val tipo = _state.value.manualSearchTipoFilter
        viewModelScope.launch {
            _state.update { it.copy(isSearchingManual = true) }
            when (val res = repository.searchItems(query, tipo)) {
                is RepoResult.Success -> {
                    _state.update {
                        it.copy(
                            manualSearchResults = res.data,
                            isSearchingManual = false
                        )
                    }
                }
                is RepoResult.Error -> {
                    _state.update {
                        it.copy(
                            isSearchingManual = false,
                            alertBanner = ScanAlert(res.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    fun dismissAlertBanner() {
        _state.update { it.copy(alertBanner = null) }
    }

    fun submitExitManifest() {
        val s = _state.value
        if (!EmailValidator.isValid(s.emailResponsable)) {
            _state.update {
                it.copy(emailError = "Ingresa un email válido para enviar el manifiesto")
            }
            return
        }
        if (s.nombreEvento.isBlank()) {
            _state.update {
                it.copy(
                    alertBanner = ScanAlert("Indica el Nombre del Evento o actividad.", isError = true)
                )
            }
            return
        }
        if (s.scannedItems.isEmpty()) {
            _state.update {
                it.copy(
                    alertBanner = ScanAlert("Escanea o agrega al menos un equipo o consumible.", isError = true)
                )
            }
            return
        }

        val jornadaLabel = s.selectedJornada?.nombre ?: combinationNameFor(s.selectedFranjas)

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true) }
            val result = repository.submitExitManifest(
                tipoJornada = s.tipoJornada,
                jornadaOpcional = jornadaLabel,
                nombreEvento = s.nombreEvento,
                emailResponsable = s.emailResponsable,
                fechaSalida = s.fechaSalida,
                observaciones = s.observaciones,
                items = s.scannedItems
            )
            when (result) {
                is RepoResult.Success -> {
                    feedbackHelper.playSuccess()
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            createdManifest = result.data,
                            submitResultMessage = result.message
                                ?: "Manifiesto ${result.data.numeroManifiesto} confirmado y notificado."
                        )
                    }
                }

                is RepoResult.Error -> {
                    feedbackHelper.playError()
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            alertBanner = ScanAlert(result.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val SCAN_COOLDOWN_MS = 1800L

        fun combinationNameFor(franjas: Set<FranjaHoraria>): String {
            val ordered = FranjaHoraria.entries.filter { franjas.contains(it) }
            return when (ordered.size) {
                0 -> FranjaHoraria.TARDE.label
                1 -> ordered[0].label
                2 -> "${ordered[0].label} y ${ordered[1].label}"
                else -> "Mañana, Tarde y Noche"
            }
        }

        fun scheduleDescriptionFor(franjas: Set<FranjaHoraria>): String {
            return when (combinationNameFor(franjas)) {
                "Mañana" -> "07:00 - 12:00"
                "Tarde" -> "12:00 - 18:00"
                "Noche" -> "18:00 - 02:00"
                "Mañana y Tarde" -> "07:00 - 18:00"
                "Tarde y Noche" -> "12:00 - 02:00"
                "Mañana y Noche" -> "07:00-12:00 / 18:00-02:00"
                else -> "24 Horas / Jornada Completa"
            }
        }

        fun franjasFromName(name: String): Set<FranjaHoraria> {
            val found = mutableSetOf<FranjaHoraria>()
            if (name.contains("Mañana", ignoreCase = true)) found.add(FranjaHoraria.MANANA)
            if (name.contains("Tarde", ignoreCase = true)) found.add(FranjaHoraria.TARDE)
            if (name.contains("Noche", ignoreCase = true)) found.add(FranjaHoraria.NOCHE)
            return found.ifEmpty { setOf(FranjaHoraria.TARDE) }
        }
    }

    class Factory(
        private val repository: LogisticsRepository,
        private val feedbackHelper: ScanFeedbackHelper
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExitManifestViewModel(repository, feedbackHelper) as T
        }
    }
}
