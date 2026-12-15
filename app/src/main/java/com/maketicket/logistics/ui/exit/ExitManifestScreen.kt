package com.maketicket.logistics.ui.exit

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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.ScannedExitItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada
import com.maketicket.logistics.ui.components.ConsumableQuantityDialog
import com.maketicket.logistics.ui.components.DemoQrPreset
import com.maketicket.logistics.ui.components.LogisticsTopBar
import com.maketicket.logistics.ui.components.ManualItemSearchDialog
import com.maketicket.logistics.ui.components.QrScannerView
import com.maketicket.logistics.ui.components.ScanAlertBanner
import com.maketicket.logistics.ui.theme.MakeTicketBlue
import com.maketicket.logistics.ui.theme.MakeTicketBlueLight
import com.maketicket.logistics.ui.theme.StatusAmberBadge
import com.maketicket.logistics.ui.theme.StatusGreen
import com.maketicket.logistics.ui.theme.StatusGreenContainer
import com.maketicket.logistics.ui.theme.StatusOrangeContainer
import com.maketicket.logistics.ui.theme.StatusRed
import com.maketicket.logistics.util.DateUtils

private val exitDemoPresets = listOf(
    DemoQrPreset("Redmi Pad (TK08863-001)", "https://administrador.maketicket.com.ve/qr/TK08863-001"),
    DemoQrPreset("Lenovo (HA21FJ64)", "HA21FJ64"),
    DemoQrPreset("Zebra QR (ZB-4410)", "ZB-4410"),
    DemoQrPreset("Sunmi PDA (PDA-101)", "PDA-101"),
    DemoQrPreset("Precintos (Consumible)", "CONS-PREC-01"),
    DemoQrPreset("Rollos Térmicos", "CONS-ROLL-01"),
    DemoQrPreset("En Evento (Alerta)", "TK08801-009")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExitManifestScreen(
    viewModel: ExitManifestViewModel,
    isDemoMode: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    onBack: () -> Unit,
    onManifestCreated: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var compactTabIndex by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LogisticsTopBar(
                title = "Nuevo Manifiesto de Salida",
                subtitle = "Despacho de equipos y consumibles",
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
                        label = { Text("Escáner (${state.scannedItems.size})") }
                    )
                    NavigationBarItem(
                        selected = compactTabIndex == 1,
                        onClick = { compactTabIndex = 1 },
                        icon = { Icon(Icons.Default.Description, contentDescription = null) },
                        label = { Text("Formulario") }
                    )
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isSplitPane = maxWidth >= 600.dp || widthSizeClass != WindowWidthSizeClass.Compact

            if (isSplitPane) {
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
                            height = 210.dp,
                            isDemoMode = isDemoMode,
                            demoPresets = exitDemoPresets,
                            onQrDetected = viewModel::onQrDetected
                        )

                        ExitManifestFormSection(
                            state = state,
                            onSelectTipo = viewModel::selectTipoJornada,
                            onToggleFranja = viewModel::toggleFranja,
                            onSelectJornada = viewModel::selectJornada,
                            onNombreEventoChange = viewModel::updateNombreEvento,
                            onEmailChange = viewModel::updateEmailResponsable,
                            onOpenDatePicker = { showDatePicker = true },
                            onObservacionesChange = viewModel::updateObservaciones
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    ) {
                        ExitScannedItemsColumn(
                            state = state,
                            onDismissAlert = viewModel::dismissAlertBanner,
                            onOpenManualSearch = viewModel::openManualSearch,
                            onRemoveItem = viewModel::removeScannedItem,
                            onSubmit = viewModel::submitExitManifest,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    if (compactTabIndex == 0) {
                        QrScannerView(
                            height = 200.dp,
                            isDemoMode = isDemoMode,
                            demoPresets = exitDemoPresets,
                            onQrDetected = viewModel::onQrDetected
                        )
                        Spacer(Modifier.height(10.dp))
                        ExitScannedItemsColumn(
                            state = state,
                            onDismissAlert = viewModel::dismissAlertBanner,
                            onOpenManualSearch = viewModel::openManualSearch,
                            onRemoveItem = viewModel::removeScannedItem,
                            onSubmit = viewModel::submitExitManifest,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            ExitManifestFormSection(
                                state = state,
                                onSelectTipo = viewModel::selectTipoJornada,
                                onToggleFranja = viewModel::toggleFranja,
                                onSelectJornada = viewModel::selectJornada,
                                onNombreEventoChange = viewModel::updateNombreEvento,
                                onEmailChange = viewModel::updateEmailResponsable,
                                onOpenDatePicker = { showDatePicker = true },
                                onObservacionesChange = viewModel::updateObservaciones
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { compactTabIndex = 0 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ir al Escáner QR (${state.scannedItems.size} ítems)")
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.isoToUtcMillis(state.fechaSalida)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            viewModel.updateFechaSalida(DateUtils.millisToIso(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    state.pendingConsumableForDialog?.let { consumable ->
        ConsumableQuantityDialog(
            item = consumable,
            onConfirm = { qty -> viewModel.confirmConsumableQuantity(consumable, qty) },
            onDismiss = viewModel::dismissConsumableDialog
        )
    }

    // Diálogo si escaneas con la cámara un QR físico nuevo que aún no estaba en el catálogo ficticio
    state.unregisteredQrCode?.let { scannedCode ->
        RegisterScannedQrDialog(
            scannedCode = scannedCode,
            onRegister = { desc, tipo ->
                viewModel.registerAndAddScannedQr(scannedCode, desc, tipo)
            },
            onDismiss = viewModel::dismissUnregisteredQrDialog
        )
    }

    if (state.showManualSearchDialog) {
        ManualItemSearchDialog(
            query = state.manualSearchQuery,
            tipoFilter = state.manualSearchTipoFilter,
            results = state.manualSearchResults,
            isSearching = state.isSearchingManual,
            onQueryChange = viewModel::updateManualSearchQuery,
            onTipoChange = viewModel::updateManualSearchTipo,
            onSearch = viewModel::executeManualSearch,
            onSelectItem = { item ->
                viewModel.closeManualSearch()
                viewModel.handleFoundItem(item)
            },
            onDismiss = viewModel::closeManualSearch
        )
    }

    if (state.createdManifest != null) {
        AlertDialog(
            onDismissRequest = onManifestCreated,
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = StatusGreen,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text("Manifiesto ${state.createdManifest?.numeroManifiesto} Confirmado")
            },
            text = {
                Text(state.submitResultMessage.orEmpty())
            },
            confirmButton = {
                Button(onClick = onManifestCreated) {
                    Text("Volver al Listado")
                }
            }
        )
    }
}

@Composable
private fun RegisterScannedQrDialog(
    scannedCode: String,
    onRegister: (descripcion: String, tipo: TipoItem) -> Unit,
    onDismiss: () -> Unit
) {
    var descripcion by remember(scannedCode) { mutableStateOf("Equipo QR $scannedCode") }
    var tipo by remember(scannedCode) { mutableStateOf(TipoItem.REUTILIZABLE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.QrCode2, contentDescription = null, tint = MakeTicketBlue, modifier = Modifier.size(32.dp))
        },
        title = {
            Text("QR Escaneado: $scannedCode", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Este código QR no estaba en el inventario ficticio. Puedes registrarlo en SQLite y agregarlo al manifiesto ahora mismo:",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tipo == TipoItem.REUTILIZABLE,
                        onClick = { tipo = TipoItem.REUTILIZABLE },
                        label = { Text("Reutilizable") }
                    )
                    FilterChip(
                        selected = tipo == TipoItem.CONSUMIBLE,
                        onClick = { tipo = TipoItem.CONSUMIBLE },
                        label = { Text("Consumible") }
                    )
                }
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción del artículo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onRegister(descripcion, tipo) }) {
                Text("Registrar y Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExitManifestFormSection(
    state: ExitManifestUiState,
    onSelectTipo: (TipoJornada) -> Unit,
    onToggleFranja: (FranjaHoraria) -> Unit,
    onSelectJornada: (JornadaOption?) -> Unit,
    onNombreEventoChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onObservacionesChange: (String) -> Unit
) {
    var jornadaExpanded by remember { mutableStateOf(false) }
    var emailHistoryExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = "Tipo de Operación",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TipoJornadaCard(
                    tipo = TipoJornada.INTERNA,
                    selected = state.tipoJornada == TipoJornada.INTERNA,
                    onClick = { onSelectTipo(TipoJornada.INTERNA) },
                    modifier = Modifier.weight(1f)
                )
                TipoJornadaCard(
                    tipo = TipoJornada.EXTERNA,
                    selected = state.tipoJornada == TipoJornada.EXTERNA,
                    onClick = { onSelectTipo(TipoJornada.EXTERNA) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Horario de Jornada (Mañana, Tarde, Noche y sus 7 combinaciones)
            Text(
                text = "Jornada (Horario del día)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FranjaHoraria.entries.forEach { franja ->
                    val selected = state.selectedFranjas.contains(franja)
                    val icon = when (franja) {
                        FranjaHoraria.MANANA -> Icons.Default.WbSunny
                        FranjaHoraria.TARDE -> Icons.Default.WbTwilight
                        FranjaHoraria.NOCHE -> Icons.Default.NightsStay
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleFranja(franja) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = franja.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = jornadaExpanded,
                onExpandedChange = { jornadaExpanded = it }
            ) {
                val activeLabel = state.selectedJornada?.let { "${it.nombre} (${it.fecha})" }
                    ?: ExitManifestViewModel.combinationNameFor(state.selectedFranjas)

                OutlinedTextField(
                    value = activeLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Combinación de Horario") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = jornadaExpanded) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = jornadaExpanded,
                    onDismissRequest = { jornadaExpanded = false }
                ) {
                    state.jornadas.forEach { jornada ->
                        DropdownMenuItem(
                            text = { Text("${jornada.nombre} • ${jornada.fecha}") },
                            onClick = {
                                onSelectJornada(jornada)
                                jornadaExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.nombreEvento,
                onValueChange = onNombreEventoChange,
                label = { Text("Nombre del Evento *") },
                placeholder = { Text("Ej: Fiesta Fin de Año Banplus") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.emailResponsable,
                    onValueChange = onEmailChange,
                    label = { Text("Email del Responsable *") },
                    placeholder = { Text("correo@ejemplo.com") },
                    isError = state.emailError != null,
                    supportingText = state.emailError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    trailingIcon = {
                        if (state.emailHistory.isNotEmpty()) {
                            IconButton(onClick = { emailHistoryExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.PersonSearch,
                                    contentDescription = "Historial de correos"
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = emailHistoryExpanded,
                    onDismissRequest = { emailHistoryExpanded = false }
                ) {
                    state.emailHistory.forEach { savedEmail ->
                        DropdownMenuItem(
                            text = { Text(savedEmail) },
                            onClick = {
                                onEmailChange(savedEmail)
                                emailHistoryExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = DateUtils.isoToDisplay(state.fechaSalida),
                onValueChange = {},
                readOnly = true,
                label = { Text("Fecha de Salida *") },
                trailingIcon = {
                    IconButton(onClick = onOpenDatePicker) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Seleccionar fecha")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDatePicker)
            )

            OutlinedTextField(
                value = state.observaciones,
                onValueChange = onObservacionesChange,
                label = { Text("Observaciones") },
                placeholder = { Text("Observaciones generales...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TipoJornadaCard(
    tipo: TipoJornada,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = if (tipo == TipoJornada.EXTERNA) StatusAmberBadge else MakeTicketBlue
    val bgColor = if (selected) {
        if (tipo == TipoJornada.EXTERNA) StatusOrangeContainer else MakeTicketBlueLight
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) activeColor else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(10.dp)
        ) {
            Icon(
                imageVector = if (tipo == TipoJornada.INTERNA) Icons.Default.Apartment else Icons.Default.Event,
                contentDescription = null,
                tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tipo.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = tipo.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExitScannedItemsColumn(
    state: ExitManifestUiState,
    onDismissAlert: () -> Unit,
    onOpenManualSearch: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = MakeTicketBlueLight, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Reutilizables: ${state.reutilizablesCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MakeTicketBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(color = StatusGreenContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Consumibles: ${state.consumiblesCount} (${state.consumiblesTotalUnits} uds)",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            OutlinedButton(onClick = onOpenManualSearch) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Inventario")
            }
        }

        Spacer(Modifier.height(8.dp))

        ScanAlertBanner(
            alert = state.alertBanner,
            onDismiss = onDismissAlert
        )

        if (state.alertBanner != null) {
            Spacer(Modifier.height(8.dp))
        }

        if (state.scannedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Escanea un código QR o toca 'Inventario' para agregar equipos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(state.scannedItems, key = { it.inventoryItem.id }) { scanned ->
                    ScannedExitItemRow(
                        scanned = scanned,
                        onRemove = { onRemoveItem(scanned.inventoryItem.id) }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Surface(
            color = MakeTicketBlueLight.copy(alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(10.dp)
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MakeTicketBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Al confirmar: reutilizables pasarán a 'En Evento', consumibles descontarán stock y se enviará el correo al responsable.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF1E3A8A)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = onSubmit,
            enabled = state.canSubmit,
            colors = ButtonDefaults.buttonColors(containerColor = MakeTicketBlue),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Confirmando Manifiesto...")
            } else {
                Text(
                    text = "Confirmar Salida y Enviar Manifiesto (${state.scannedItems.size})",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ScannedExitItemRow(
    scanned: ScannedExitItem,
    onRemove: () -> Unit
) {
    val item = scanned.inventoryItem
    val isReusable = item.tipo == TipoItem.REUTILIZABLE

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isReusable) MakeTicketBlue else StatusGreen,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (isReusable) "Reutilizable" else "Consumible",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = item.descripcion,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (isReusable) {
                        "ID: ${item.idSerial} • Serial: ${item.serial} • ${item.material}"
                    } else {
                        "Código: ${item.serial} • Cantidad a despachar: ${scanned.cantidad} ${item.unidadMedida}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Quitar artículo",
                    tint = StatusRed
                )
            }
        }
    }
}
