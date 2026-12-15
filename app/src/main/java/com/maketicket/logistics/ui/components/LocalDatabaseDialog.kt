package com.maketicket.logistics.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.maketicket.logistics.domain.model.EstatusEquipo
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.JornadaOption
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.domain.model.TipoJornada
import com.maketicket.logistics.ui.theme.MakeTicketBlue
import com.maketicket.logistics.ui.theme.MakeTicketRed
import com.maketicket.logistics.ui.theme.StatusAmberBadge
import com.maketicket.logistics.ui.theme.StatusGreen
import com.maketicket.logistics.ui.theme.StatusOrange
import com.maketicket.logistics.ui.theme.StatusRed
import com.maketicket.logistics.util.DateUtils
import com.maketicket.logistics.util.QrCodeGenerator

/**
 * Diálogo rápido para registrar una nueva Jornada (Interna o Externa) en la base de datos local.
 */
@Composable
fun NewJornadaDialog(
    initialTipo: TipoJornada,
    onCreate: (nombre: String, tipo: TipoJornada, fecha: String, ubicacion: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf(initialTipo) }
    var fecha by remember { mutableStateOf(DateUtils.todayIso()) }
    var ubicacion by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Event, contentDescription = null, tint = MakeTicketBlue)
                Spacer(Modifier.width(8.dp))
                Text("Nueva Jornada", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tipo == TipoJornada.EXTERNA,
                        onClick = { tipo = TipoJornada.EXTERNA },
                        label = { Text("Jornada Externa") }
                    )
                    FilterChip(
                        selected = tipo == TipoJornada.INTERNA,
                        onClick = { tipo = TipoJornada.INTERNA },
                        label = { Text("Jornada Interna") }
                    )
                }

                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre de la Jornada / Evento *") },
                    placeholder = { Text("Ej: Concierto Rock Caracas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ubicacion,
                    onValueChange = { ubicacion = it },
                    label = { Text("Ubicación / Sede (opcional)") },
                    placeholder = { Text("Ej: Poliedro / Oficina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = fecha,
                    onValueChange = { fecha = it },
                    label = { Text("Fecha (AAAA-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(nombre, tipo, fecha.ifBlank { DateUtils.todayIso() }, ubicacion) },
                enabled = nombre.isNotBlank()
            ) {
                Text("Guardar Jornada")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Inspector y gestor de la Base de Datos SQLite local (Jornadas, Inventario de Ejemplos y Reset).
 */
@Composable
fun LocalDatabaseManagerDialog(
    jornadas: List<JornadaOption>,
    inventory: List<InventoryItem>,
    manifestsCount: Int,
    onAddJornada: (nombre: String, tipo: TipoJornada, fecha: String, ubicacion: String) -> Unit,
    onDeleteJornada: (String) -> Unit,
    onAddInventoryExample: (serial: String, descripcion: String, material: String, tipo: TipoItem, stock: Int) -> Unit,
    onResetSampleDatabase: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewJornada by remember { mutableStateOf(false) }
    var showNewItem by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 600.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = MakeTicketBlue)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Base de Datos Local (SQLite)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${jornadas.size} jornadas • ${inventory.size} artículos • $manifestsCount manifiestos",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Spacer(Modifier.height(8.dp))

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Jornadas (${jornadas.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Inventario (${inventory.size})") }
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (selectedTab == 0) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Jornadas registradas para Salidas:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showNewJornada = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Agregar")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(jornadas, key = { it.id }) { jornada ->
                            val isExterna = jornada.tipo == TipoJornada.EXTERNA
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = if (isExterna) StatusAmberBadge else MakeTicketBlue,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = jornada.tipo.apiValue,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = jornada.nombre,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "Fecha: ${DateUtils.isoToDisplay(jornada.fecha)} • ID: ${jornada.id}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteJornada(jornada.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar jornada",
                                            tint = StatusRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Equipos y consumibles en SQLite:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showNewItem = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Agregar")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(inventory, key = { it.id }) { item ->
                            val statusColor = when (item.estatus) {
                                EstatusEquipo.OPERATIVO -> StatusGreen
                                EstatusEquipo.EN_EVENTO -> StatusOrange
                                EstatusEquipo.DANADO, EstatusEquipo.MANTENIMIENTO -> StatusRed
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.descripcion} (${item.material})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Código QR: ${item.qrLookupCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Serial: ${item.serial} • ID: ${item.idSerial}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        InventoryQrImage(item.qrLookupCode)
                                        Surface(color = statusColor, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = if (item.tipo == TipoItem.REUTILIZABLE) {
                                                    item.estatus.apiValue
                                                } else {
                                                    "Stock: ${item.stockDisponible}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onResetSampleDatabase,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MakeTicketRed),
                    border = BorderStroke(1.dp, MakeTicketRed.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Restablecer Datos de Ejemplo en SQLite", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showNewJornada) {
        NewJornadaDialog(
            initialTipo = TipoJornada.EXTERNA,
            onCreate = { nombre, tipo, fecha, ubicacion ->
                onAddJornada(nombre, tipo, fecha, ubicacion)
                showNewJornada = false
            },
            onDismiss = { showNewJornada = false }
        )
    }

    if (showNewItem) {
        NewInventoryExampleDialog(
            onCreate = { serial, descripcion, material, tipo, stock ->
                onAddInventoryExample(serial, descripcion, material, tipo, stock)
                showNewItem = false
            },
            onDismiss = { showNewItem = false }
        )
    }
}

@Composable
private fun InventoryQrImage(code: String) {
    val bitmap = remember(code) {
        val matrix = QrCodeGenerator.encode(code)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            val x = index % matrix.width
            val y = index / matrix.width
            if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Código QR: $code",
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(72.dp)
    )
}

@Composable
private fun NewInventoryExampleDialog(
    onCreate: (serial: String, descripcion: String, material: String, tipo: TipoItem, stock: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var serial by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var material by remember { mutableStateOf("tableta") }
    var tipo by remember { mutableStateOf(TipoItem.REUTILIZABLE) }
    var stockText by remember { mutableStateOf("50") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Inventory2, contentDescription = null, tint = MakeTicketBlue)
                Spacer(Modifier.width(8.dp))
                Text("Nuevo Artículo de Ejemplo")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    value = serial,
                    onValueChange = { serial = it },
                    label = { Text("Serial / Código QR *") },
                    placeholder = { Text("Ej: TK09999-001") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción *") },
                    placeholder = { Text("Ej: Redmi Pad 2 Pro") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = material,
                    onValueChange = { material = it },
                    label = { Text("Categoría / Material") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (tipo == TipoItem.CONSUMIBLE) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Stock Inicial") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        serial,
                        descripcion,
                        material,
                        tipo,
                        stockText.toIntOrNull() ?: 1
                    )
                },
                enabled = serial.isNotBlank() && descripcion.isNotBlank()
            ) {
                Text("Guardar en SQLite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
