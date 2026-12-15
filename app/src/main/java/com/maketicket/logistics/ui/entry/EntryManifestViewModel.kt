package com.maketicket.logistics.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.maketicket.logistics.data.repository.LogisticsRepository
import com.maketicket.logistics.data.repository.RepoResult
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.EstadoRetorno
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.ManifestItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.ui.exit.ExitManifestViewModel.Companion.SCAN_COOLDOWN_MS
import com.maketicket.logistics.ui.exit.ScanAlert
import com.maketicket.logistics.util.QrCodeParser
import com.maketicket.logistics.util.ScanFeedbackHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EntryManifestUiState(
    val manifest: Manifest? = null,
    val items: List<ManifestItem> = emptyList(),
    val observacionesCierre: String = "",
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val alertBanner: ScanAlert? = null,
    val editingItem: ManifestItem? = null,
    val closedManifest: Manifest? = null,
    val closeMessage: String? = null
) {
    val returnedCount: Int
        get() = items.count { it.estadoRetorno == EstadoRetorno.DEVUELTO }

    val totalCount: Int
        get() = items.size

    val damagedCount: Int
        get() = items.count {
            it.estadoRetorno == EstadoRetorno.DEVUELTO &&
                it.condicionRetorno == CondicionRetorno.DANADO
        }
}

class EntryManifestViewModel(
    private val manifestId: String,
    private val repository: LogisticsRepository,
    private val feedbackHelper: ScanFeedbackHelper
) : ViewModel() {

    private val _state = MutableStateFlow(EntryManifestUiState())
    val uiState: StateFlow<EntryManifestUiState> = _state.asStateFlow()

    private var lastScanProcessedAtMs: Long = 0L

    init {
        loadManifest()
    }

    fun loadManifest() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            when (val res = repository.getManifestDetail(manifestId)) {
                is RepoResult.Success -> {
                    _state.update {
                        it.copy(
                            manifest = res.data,
                            items = res.data.items,
                            isLoading = false
                        )
                    }
                }

                is RepoResult.Error -> {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            alertBanner = ScanAlert(res.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    fun onQrDetected(rawQr: String, bypassCooldown: Boolean = false) {
        val now = System.currentTimeMillis()
        val current = _state.value
        if (current.isLoading || current.editingItem != null) return
        if (!bypassCooldown && (now - lastScanProcessedAtMs) < SCAN_COOLDOWN_MS) return

        val code = QrCodeParser.extractCode(rawQr)
        if (code.isBlank()) return

        lastScanProcessedAtMs = now
        processScannedEntryCode(code)
    }

    private fun processScannedEntryCode(code: String) {
        val current = _state.value
        val manifest = current.manifest ?: return
        val matchedIndex = current.items.indexOfFirst { it.matchesQrCode(code) }

        if (matchedIndex < 0) {
            feedbackHelper.playError()
            _state.update {
                it.copy(
                    alertBanner = ScanAlert(
                        message = "Alerta: El código '$code' NO pertenece al manifiesto ${manifest.numeroManifiesto}.",
                        isError = true
                    )
                )
            }
            return
        }

        val matchedItem = current.items[matchedIndex]
        if (matchedItem.tipo == TipoItem.CONSUMIBLE) {
            // Para consumibles permitimos indicar cuántas unidades sobrantes regresan a almacén
            feedbackHelper.playSuccess()
            _state.update { it.copy(editingItem = matchedItem) }
            return
        }

        val alreadyReturned = matchedItem.estadoRetorno == EstadoRetorno.DEVUELTO
        val updatedItem = matchedItem.copy(
            estadoRetorno = EstadoRetorno.DEVUELTO,
            cantidadDevuelta = 1
        )
        val updatedList = current.items.toMutableList().apply { set(matchedIndex, updatedItem) }

        feedbackHelper.playSuccess()
        _state.update {
            it.copy(
                items = updatedList,
                alertBanner = ScanAlert(
                    message = if (alreadyReturned) {
                        "Ya registrado: ${matchedItem.descripcion} (${matchedItem.serial})"
                    } else {
                        "Reingreso confirmado: ${matchedItem.descripcion} (${matchedItem.serial})"
                    },
                    isError = false
                )
            )
        }
    }

    fun onItemClicked(item: ManifestItem) {
        _state.update { it.copy(editingItem = item) }
    }

    fun dismissEditDialog() {
        _state.update { it.copy(editingItem = null) }
    }

    fun updateItemReturnState(
        itemId: String,
        devuelto: Boolean,
        condicion: CondicionRetorno,
        cantidadDevuelta: Int,
        nota: String
    ) {
        _state.update { current ->
            val updated = current.items.map { item ->
                if (item.itemId == itemId) {
                    item.copy(
                        estadoRetorno = if (devuelto) EstadoRetorno.DEVUELTO else EstadoRetorno.PENDIENTE,
                        condicionRetorno = condicion,
                        cantidadDevuelta = cantidadDevuelta,
                        notaRetorno = nota
                    )
                } else {
                    item
                }
            }
            current.copy(items = updated, editingItem = null)
        }
    }

    fun updateObservacionesCierre(value: String) {
        _state.update { it.copy(observacionesCierre = value) }
    }

    fun dismissAlertBanner() {
        _state.update { it.copy(alertBanner = null) }
    }

    fun closeEntryAndNotify() {
        val manifest = _state.value.manifest ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (
                val res = repository.submitEntryManifest(
                    manifest = manifest,
                    items = _state.value.items,
                    observacionesCierre = _state.value.observacionesCierre
                )
            ) {
                is RepoResult.Success -> {
                    feedbackHelper.playSuccess()
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            closedManifest = res.data,
                            closeMessage = res.message
                                ?: "Manifiesto ${res.data.numeroManifiesto} cerrado y notificado."
                        )
                    }
                }

                is RepoResult.Error -> {
                    feedbackHelper.playError()
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            alertBanner = ScanAlert(res.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val manifestId: String,
        private val repository: LogisticsRepository,
        private val feedbackHelper: ScanFeedbackHelper
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EntryManifestViewModel(manifestId, repository, feedbackHelper) as T
        }
    }
}
