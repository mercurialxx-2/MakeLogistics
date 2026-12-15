package com.maketicket.logistics.ui.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.EstadoRetorno
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.ManifestItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.ui.components.DemoQrPreset
import com.maketicket.logistics.ui.components.EntryItemConditionDialog
import com.maketicket.logistics.ui.components.LogisticsTopBar
import com.maketicket.logistics.ui.components.QrScannerView
import com.maketicket.logistics.ui.components.ScanAlertBanner
import com.maketicket.logistics.ui.theme.MakeTicketBlue
import com.maketicket.logistics.ui.theme.StatusGreen
import com.maketicket.logistics.ui.theme.StatusGreenContainer
import com.maketicket.logistics.ui.theme.StatusOrange
import com.maketicket.logistics.ui.theme.StatusOrangeContainer
import com.maketicket.logistics.ui.theme.StatusRed
import com.maketicket.logistics.ui.theme.StatusRedContainer
import com.maketicket.logistics.util.DateUtils

@Composable
fun EntryManifestScreen(
    viewModel: EntryManifestViewModel,
    isDemoMode: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    onBack: () -> Unit,
    onManifestClosed: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var compactTabIndex by remember { mutableIntStateOf(0) } // 0 = Escáner y Lista, 1 = Resumen y Cierre

    val demoPresets = remember(state.items) {
        state.items.map { item ->
            DemoQrPreset(
                label = "${item.descripcion.take(14)} (${item.serial})",
                qrPayload = item.serial
            )
        } + DemoQrPreset("QR Ajeno (Alerta)", "NO-PERTENECE-999")
    }

    Scaffold(
        topBar = {
            LogisticsTopBar(
                title = state.manifest?.let { "Reingreso ${it.numeroManifiesto}" } ?: "Manifiesto de Entrada",
                subtitle = state.manifest?.nombreEvento ?: "Cargando manifiesto...",
                isDemoMode = isDemoMode,
                onToggleDemoMode = onToggleDemoMode,
                showBackButton = true,
                onBack = onBack
            )
        },
        bottomBar = {
            if (widthSizeClass == WindowWidthSizeClass.Compact) {
                NavigationBar {
                    NavigationBarItem(
                        selected = compactTabIndex == 0,
                        onClick = { compactTabIndex = 0 },
                        icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                        label = { Text("Reingreso (${state.returnedCount}/${state.totalCount})") }
                    )
                    NavigationBarItem(
                        selected = compactTabIndex == 1,
                        onClick = { compactTabIndex = 1 },
                        icon = { Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null) },
                        label = { Text("Cerrar Acta") }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isSplitPane = maxWidth >= 600.dp || widthSizeClass != WindowWidthSizeClass.Compact

            if (isSplitPane) {
                // Diseño Split-Pane para Redmi Pad 2 9.7": 45% Info + Cámara / 55% Ítems + Cierre
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        QrScannerView(
                            height = 220.dp,
                            isDemoMode = isDemoMode,
                            demoPresets = demoPresets,
                            onQrDetected = viewModel::onQrDetected
                        )

                        state.manifest?.let { manifest ->
                            EntryManifestInfoCard(
                                manifest = manifest,
                                observacionesCierre = state.observacionesCierre,
                                onObservacionesChange = viewModel::updateObservacionesCierre
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    ) {
                        EntryItemsColumn(
                            state = state,
                            onDismissAlert = viewModel::dismissAlertBanner,
                            onItemClick = viewModel::onItemClicked,
                            onCloseAndNotify = viewModel::closeEntryAndNotify,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                        )
                    }
                }
            } else {
                // Diseño Vertical Compacto (< 600dp): Visor cámara arriba (200dp) y lista debajo
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    if (compactTabIndex == 0) {
                        QrScannerView(
                            height = 200.dp,
                            isDemoMode = isDemoMode,
                            demoPresets = demoPresets,
                            onQrDetected = viewModel::onQrDetected
                        )
                        Spacer(Modifier.height(10.dp))
                        EntryItemsColumn(
                            state = state,
                            onDismissAlert = viewModel::dismissAlertBanner,
                            onItemClick = viewModel::onItemClicked,
                            onCloseAndNotify = viewModel::closeEntryAndNotify,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            state.manifest?.let { manifest ->
                                EntryManifestInfoCard(
                                    manifest = manifest,
                                    observacionesCierre = state.observacionesCierre,
                                    onObservacionesChange = viewModel::updateObservacionesCierre
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = viewModel::closeEntryAndNotify,
                            enabled = !state.isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Cerrar Entrada y Notificar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Diálogo para marcar Operativo / Dañado o unidades sobrantes de consumibles
    state.editingItem?.let { item ->
        EntryItemConditionDialog(
            item = item,
            onSave = { devuelto, condicion, cantidadDevuelta, nota ->
                viewModel.updateItemReturnState(
                    itemId = item.itemId,
                    devuelto = devuelto,
                    condicion = condicion,
                    cantidadDevuelta = cantidadDevuelta,
                    nota = nota
                )
            },
            onDismiss = viewModel::dismissEditDialog
        )
    }

    // Confirmación de cierre de manifiesto
    if (state.closedManifest != null) {
        AlertDialog(
            onDismissRequest = onManifestClosed,
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = StatusGreen,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text("Entrada Cerrada (${state.closedManifest?.numeroManifiesto})")
            },
            text = {
                Text(state.closeMessage.orEmpty())
            },
            confirmButton = {
                Button(onClick = onManifestClosed) {
                    Text("Volver al Listado")
                }
            }
        )
    }
}

@Composable
private fun EntryManifestInfoCard(
    manifest: Manifest,
    observacionesCierre: String,
    onObservacionesChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = "Datos del Manifiesto",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${manifest.numeroManifiesto} • ${manifest.nombreEvento}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Responsable: ${manifest.responsableNombre} (${manifest.responsableEmail})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Fecha Salida: ${DateUtils.isoToDisplay(manifest.fechaSalida)} • Tipo: ${manifest.tipo.apiValue}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (manifest.observaciones.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Obs. salida: ${manifest.observaciones}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            OutlinedTextField(
                value = observacionesCierre,
                onValueChange = onObservacionesChange,
                label = { Text("Observaciones de cierre / novedades") },
                placeholder = { Text("Ej: Todo en orden o detalle de equipo dañado...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EntryItemsColumn(
    state: EntryManifestUiState,
    onDismissAlert: () -> Unit,
    onItemClick: (ManifestItem) -> Unit,
    onCloseAndNotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (state.totalCount > 0) {
        state.returnedCount.toFloat() / state.totalCount.toFloat()
    } else {
        0f
    }

    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Devueltos: ${state.returnedCount} / ${state.totalCount}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (state.returnedCount == state.totalCount && state.totalCount > 0) {
                    StatusGreen
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            if (state.damagedCount > 0) {
                Surface(color = StatusRedContainer, shape = RoundedCornerShape(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = StatusRed, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Dañados: ${state.damagedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = StatusGreen,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Escanea cada QR o toca un ítem para indicar si regresa Operativo o Dañado.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        ScanAlertBanner(alert = state.alertBanner, onDismiss = onDismissAlert)
        if (state.alertBanner != null) Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(state.items, key = { it.itemId }) { item ->
                EntryItemRow(
                    item = item,
                    onClick = { onItemClick(item) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = onCloseAndNotify,
            enabled = !state.isSubmitting && state.manifest != null,
            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cerrando Manifiesto...")
            } else {
                Text("Cerrar Entrada y Notificar", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EntryItemRow(
    item: ManifestItem,
    onClick: () -> Unit
) {
    val isReturned = item.estadoRetorno == EstadoRetorno.DEVUELTO
    val isDamaged = item.condicionRetorno == CondicionRetorno.DANADO

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            isReturned && isDamaged -> StatusRedContainer.copy(alpha = 0.45f)
            isReturned -> StatusGreenContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isReturned && isDamaged -> StatusRed
                isReturned -> StatusGreen
                else -> StatusOrange.copy(alpha = 0.7f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.descripcion,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (item.tipo == TipoItem.REUTILIZABLE) {
                        "Serial: ${item.serial} • ID: ${item.idSerial}"
                    } else {
                        "Consumible • Salió: ${item.cantidadSalida} • Sobrante: ${item.cantidadDevuelta}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.notaRetorno.isNotBlank()) {
                    Text(
                        text = "Nota: ${item.notaRetorno}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusRed
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Badge visual: Pendiente (naranja) o Devuelto (verde)
                Surface(
                    color = if (isReturned) StatusGreen else StatusOrange,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = item.estadoRetorno.apiValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Condición de retorno si fue devuelto (reutilizable)
                if (isReturned && item.tipo == TipoItem.REUTILIZABLE) {
                    Surface(
                        color = if (isDamaged) StatusRed else MakeTicketBlue,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = item.condicionRetorno.apiValue,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
