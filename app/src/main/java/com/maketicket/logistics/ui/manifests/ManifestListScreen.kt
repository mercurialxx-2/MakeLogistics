package com.maketicket.logistics.ui.manifests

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.EstadoManifiesto
import com.maketicket.logistics.domain.model.Manifest
import com.maketicket.logistics.domain.model.TipoJornada
import com.maketicket.logistics.ui.components.LocalDatabaseManagerDialog
import com.maketicket.logistics.ui.components.LogisticsTopBar
import com.maketicket.logistics.ui.theme.MakeTicketBlue
import com.maketicket.logistics.ui.theme.MakeTicketBlueLight
import com.maketicket.logistics.ui.theme.MakeTicketRed
import com.maketicket.logistics.ui.theme.StatusAmberBadge
import com.maketicket.logistics.ui.theme.StatusGreen
import com.maketicket.logistics.ui.theme.StatusGreenContainer
import com.maketicket.logistics.ui.theme.StatusOrangeContainer
import com.maketicket.logistics.ui.theme.StatusRed
import com.maketicket.logistics.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManifestListScreen(
    viewModel: ManifestListViewModel,
    widthSizeClass: WindowWidthSizeClass,
    onCreateExitManifest: () -> Unit,
    onOpenEntryManifest: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            LogisticsTopBar(
                title = "MakeTicket Logistics",
                subtitle = "Manifiestos de Salida y Reingreso",
                isDemoMode = state.isDemoMode,
                onToggleDemoMode = viewModel::setDemoMode
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateExitManifest,
                containerColor = MakeTicketBlue,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nuevo Manifiesto de Salida", fontWeight = FontWeight.Bold) }
            )
        },
        bottomBar = {
            if (widthSizeClass == WindowWidthSizeClass.Compact) {
                NavigationBar {
                    NavigationBarItem(
                        selected = true,
                        onClick = {},
                        icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
                        label = { Text("Manifiestos") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onCreateExitManifest,
                        icon = { Icon(Icons.Default.QrCode2, contentDescription = null) },
                        label = { Text("Nueva Salida") }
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
            val isWide = maxWidth >= 600.dp || widthSizeClass != WindowWidthSizeClass.Compact

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (state.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }

                // Aviso de sincronización offline si existen manifiestos creados sin internet
                if (state.pendingSyncCount > 0) {
                    Surface(
                        color = StatusOrangeContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color(0xFFB45309))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${state.pendingSyncCount} acción(es) offline pendiente(s) de sincronizar.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::syncPending) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sincronizar")
                            }
                        }
                    }
                }

                if (!state.bannerMessage.isNullOrBlank()) {
                    Surface(
                        color = MakeTicketBlueLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = state.bannerMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::dismissBanner,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Buscador + Botón de refresco
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("Buscar por N° Manifiesto, evento o responsable...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        IconButton(onClick = viewModel::refresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::openDatabaseDialog,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Jornadas y BD")
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Filtros por Estado (Abierto / Cerrado) y Tipo (Externa / Interna)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ManifestStatusFilter.entries) { filter ->
                        FilterChip(
                            selected = state.statusFilter == filter,
                            onClick = { viewModel.setStatusFilter(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .width(1.dp)
                                .height(20.dp)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                    items(ManifestTipoFilter.entries.filter { it != ManifestTipoFilter.TODOS }) { tipo ->
                        val selected = state.tipoFilter == tipo
                        FilterChip(
                            selected = selected,
                            onClick = {
                                viewModel.setTipoFilter(if (selected) ManifestTipoFilter.TODOS else tipo)
                            },
                            label = { Text(tipo.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (state.manifests.isEmpty() && !state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No hay manifiestos que coincidan con el filtro.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (isWide) {
                    // En tablets como Redmi Pad 2 9.7": grilla de 2 columnas para aprovechar el ancho
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.manifests, key = { it.id }) { manifest ->
                            ManifestCard(
                                manifest = manifest,
                                onClick = {
                                    if (manifest.estado == EstadoManifiesto.ABIERTO) {
                                        onOpenEntryManifest(manifest.id)
                                    } else {
                                        viewModel.openClosedManifestDetail(manifest.id)
                                    }
                                }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.manifests, key = { it.id }) { manifest ->
                            ManifestCard(
                                manifest = manifest,
                                onClick = {
                                    if (manifest.estado == EstadoManifiesto.ABIERTO) {
                                        onOpenEntryManifest(manifest.id)
                                    } else {
                                        viewModel.openClosedManifestDetail(manifest.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal de solo lectura para manifiestos Cerrados
    state.selectedClosedManifestDetail?.let { closed ->
        ClosedManifestDetailDialog(
            manifest = closed,
            onDismiss = viewModel::dismissClosedManifestDetail
        )
    }

    // Gestor de Base de Datos SQLite (Jornadas, Inventario de ejemplos y Reset)
    if (state.showDatabaseDialog) {
        LocalDatabaseManagerDialog(
            jornadas = state.jornadas,
            inventory = state.inventory,
            manifestsCount = state.manifests.size,
            onAddJornada = viewModel::addJornada,
            onDeleteJornada = viewModel::deleteJornada,
            onAddInventoryExample = viewModel::addInventoryExample,
            onResetSampleDatabase = viewModel::resetSampleDatabase,
            onDismiss = viewModel::closeDatabaseDialog
        )
    }
}

@Composable
private fun ManifestCard(
    manifest: Manifest,
    onClick: () -> Unit
) {
    val isAbierto = manifest.estado == EstadoManifiesto.ABIERTO
    val isExterna = manifest.tipo == TipoJornada.EXTERNA

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAbierto) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = manifest.numeroManifiesto,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    // Badge Tipo Externa / Interna
                    Surface(
                        color = if (isExterna) StatusAmberBadge else MakeTicketBlue,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = manifest.tipo.apiValue,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (manifest.pendingSync) {
                        Surface(
                            color = StatusOrangeContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB45309),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Badge Estado Abierto / Cerrado
                Surface(
                    color = if (isAbierto) StatusGreen else Color(0xFF64748B),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = manifest.estado.apiValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = manifest.nombreEvento,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!manifest.jornadaOpcional.isNullOrBlank() &&
                !manifest.jornadaOpcional.equals(manifest.nombreEvento, ignoreCase = true)
            ) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Jornada: ${manifest.jornadaOpcional}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MakeTicketBlue,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = DateUtils.isoToDisplay(manifest.fechaSalida),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = manifest.responsableNombre,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MakeTicketBlueLight,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Reutilizables: ${manifest.reutilizablesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MakeTicketBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = StatusGreenContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Consumibles: ${manifest.consumiblesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = if (isAbierto) "Tocar para Reingreso →" else "Ver acta",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAbierto) MakeTicketRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ClosedManifestDetailDialog(
    manifest: Manifest,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "${manifest.numeroManifiesto} • Cerrado",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 380.dp)
            ) {
                Text(manifest.nombreEvento, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Responsable: ${manifest.responsableNombre} (${manifest.responsableEmail})",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Salida: ${DateUtils.isoToDisplay(manifest.fechaSalida)}  •  Cierre: ${manifest.fechaCierre?.let(DateUtils::isoToDisplay) ?: "-"}",
                    style = MaterialTheme.typography.bodySmall
                )
                HorizontalDivider()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(manifest.items) { item ->
                        val isDamaged = item.condicionRetorno == CondicionRetorno.DANADO
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.descripcion, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(item.serial, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (isDamaged) "Dañado" else "Operativo",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDamaged) StatusRed else StatusGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
