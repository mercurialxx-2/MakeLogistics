package com.maketicket.logistics.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.maketicket.logistics.domain.model.CondicionRetorno
import com.maketicket.logistics.domain.model.InventoryItem
import com.maketicket.logistics.domain.model.ManifestItem
import com.maketicket.logistics.domain.model.TipoItem
import com.maketicket.logistics.ui.exit.ScanAlert
import com.maketicket.logistics.ui.theme.MakeTicketBlue
import com.maketicket.logistics.ui.theme.StatusGreen
import com.maketicket.logistics.ui.theme.StatusGreenContainer
import com.maketicket.logistics.ui.theme.StatusOrange
import com.maketicket.logistics.ui.theme.StatusRed
import com.maketicket.logistics.ui.theme.StatusRedContainer

@Composable
fun ScanAlertBanner(
    alert: ScanAlert?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = alert != null, modifier = modifier) {
        if (alert != null) {
            val bg = if (alert.isError) StatusRedContainer else StatusGreenContainer
            val fg = if (alert.isError) StatusRed else StatusGreen
            Surface(
                color = bg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (alert.isError) Icons.Default.Error else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = fg
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar alerta",
                            tint = fg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Diálogo numérico grande para seleccionar cantidad a descontar de un consumible.
 */
@Composable
fun ConsumableQuantityDialog(
    item: InventoryItem,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var quantityText by remember(item.id) { mutableStateOf("1") }
    val parsedQty = quantityText.toIntOrNull() ?: 0
    val isValid = parsedQty in 1..item.stockDisponible

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Cantidad de Consumible",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = item.descripcion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Stock disponible: ${item.stockDisponible} ${item.unidadMedida}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Selector numérico grande con botones + / -
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusRedContainer,
                        modifier = Modifier
                            .size(56.dp)
                            .clickable {
                                val next = (parsedQty - 1).coerceAtLeast(1)
                                quantityText = next.toString()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Remove, contentDescription = "Restar", tint = StatusRed)
                        }
                    }

                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            quantityText = digits
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            textAlign = TextAlign.Center,
                            fontSize = 28.sp
                        ),
                        modifier = Modifier.width(120.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusGreenContainer,
                        modifier = Modifier
                            .size(56.dp)
                            .clickable {
                                val next = (parsedQty + 1).coerceAtMost(item.stockDisponible)
                                quantityText = next.toString()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Sumar", tint = StatusGreen)
                        }
                    }
                }

                // Atajos rápidos para despacho veloz en almacén
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 25, 50).forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                val next = preset.coerceAtMost(item.stockDisponible)
                                quantityText = next.toString()
                            },
                            enabled = item.stockDisponible >= preset
                        ) {
                            Text("+$preset")
                        }
                    }
                }

                if (!isValid && quantityText.isNotEmpty()) {
                    Text(
                        text = "Ingresa una cantidad entre 1 y ${item.stockDisponible}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedQty) },
                enabled = isValid
            ) {
                Text("Agregar ($parsedQty ${item.unidadMedida})")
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
 * Diálogo de Búsqueda Manual (por ID, nombre o serial) como respaldo si la etiqueta QR está dañada.
 */
@Composable
fun ManualItemSearchDialog(
    query: String,
    tipoFilter: TipoItem?,
    results: List<InventoryItem>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onTipoChange: (TipoItem?) -> Unit,
    onSearch: () -> Unit,
    onSelectItem: (InventoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Búsqueda Manual de Equipos",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("Buscar por ID, nombre o serial...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = onSearch) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Buscar")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tipoFilter == null,
                        onClick = { onTipoChange(null) },
                        label = { Text("Todos") }
                    )
                    FilterChip(
                        selected = tipoFilter == TipoItem.REUTILIZABLE,
                        onClick = { onTipoChange(TipoItem.REUTILIZABLE) },
                        label = { Text("Reutilizables") }
                    )
                    FilterChip(
                        selected = tipoFilter == TipoItem.CONSUMIBLE,
                        onClick = { onTipoChange(TipoItem.CONSUMIBLE) },
                        label = { Text("Consumibles") }
                    )
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (results.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No se encontraron artículos con ese criterio.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(top = 8.dp)
                    ) {
                        items(results, key = { it.id }) { item ->
                            val canAdd = item.tipo == TipoItem.CONSUMIBLE || item.isOperativo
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
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "ID: ${item.idSerial}  |  Serial: ${item.serial}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (item.tipo == TipoItem.REUTILIZABLE) {
                                                "Estatus: ${item.estatus.apiValue}"
                                            } else {
                                                "Consumible • Stock: ${item.stockDisponible} ${item.unidadMedida}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (canAdd) StatusGreen else StatusRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Button(
                                        onClick = { onSelectItem(item) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (canAdd) MakeTicketBlue else StatusOrange
                                        )
                                    ) {
                                        Text("Agregar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Diálogo para editar estado de retorno de un ítem en el Manifiesto de Entrada:
 * - Reutilizable: Operativo (verde) vs Dañado (rojo, mantenimiento) + nota.
 * - Consumible: Cantidad sobrante que reingresa al inventario.
 */
@Composable
fun EntryItemConditionDialog(
    item: ManifestItem,
    onSave: (devuelto: Boolean, condicion: CondicionRetorno, cantidadDevuelta: Int, nota: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCondicion by remember(item.itemId) { mutableStateOf(item.condicionRetorno) }
    var nota by remember(item.itemId) { mutableStateOf(item.notaRetorno) }
    var devuelto by remember(item.itemId) { mutableStateOf(true) }
    var cantidadSobrante by remember(item.itemId) {
        mutableIntStateOf(
            if (item.tipo == TipoItem.CONSUMIBLE) item.cantidadDevuelta else 1
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (item.tipo == TipoItem.REUTILIZABLE) {
                        "Estado de Retorno del Equipo"
                    } else {
                        "Reingreso de Consumible Sobrante"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${item.descripcion} • ${item.serial}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (item.tipo == TipoItem.REUTILIZABLE) {
                    Text(
                        text = "Selecciona la condición física al reingresar a oficina:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedCondicion == CondicionRetorno.OPERATIVO) {
                                StatusGreenContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (selectedCondicion == CondicionRetorno.OPERATIVO) 2.dp else 1.dp,
                                color = if (selectedCondicion == CondicionRetorno.OPERATIVO) {
                                    StatusGreen
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedCondicion = CondicionRetorno.OPERATIVO
                                    devuelto = true
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusGreen)
                                Spacer(Modifier.height(4.dp))
                                Text("Operativo", fontWeight = FontWeight.Bold, color = StatusGreen)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedCondicion == CondicionRetorno.DANADO) {
                                StatusRedContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (selectedCondicion == CondicionRetorno.DANADO) 2.dp else 1.dp,
                                color = if (selectedCondicion == CondicionRetorno.DANADO) {
                                    StatusRed
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedCondicion = CondicionRetorno.DANADO
                                    devuelto = true
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = StatusRed)
                                Spacer(Modifier.height(4.dp))
                                Text("Dañado", fontWeight = FontWeight.Bold, color = StatusRed)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nota,
                        onValueChange = { nota = it },
                        label = { Text("Nota de mantenimiento / observación (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                } else {
                    Text(
                        text = "Cantidad despachada: ${item.cantidadSalida}. Indica cuántas unidades sobraron para reponer al stock:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { if (cantidadSobrante > 0) cantidadSobrante-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "Restar")
                        }
                        Text(
                            text = cantidadSobrante.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        IconButton(onClick = { if (cantidadSobrante < item.cantidadSalida) cantidadSobrante++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Sumar")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(devuelto, selectedCondicion, cantidadSobrante, nota)
                }
            ) {
                Text("Guardar Estado")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
