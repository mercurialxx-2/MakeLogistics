package com.maketicket.logistics.domain.model

enum class TipoJornada(
    val apiValue: String,
    val label: String,
    val subtitle: String
) {
    INTERNA(
        apiValue = "Interna",
        label = "Jornada Interna",
        subtitle = "Capacitaciones, reuniones, inventario físico"
    ),
    EXTERNA(
        apiValue = "Externa",
        label = "Jornada Externa",
        subtitle = "Producción de evento, gala, festival"
    );

    companion object {
        fun fromApi(value: String?): TipoJornada =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: EXTERNA
    }
}

enum class EstadoManifiesto(val apiValue: String) {
    ABIERTO("Abierto"),
    CERRADO("Cerrado");

    companion object {
        fun fromApi(value: String?): EstadoManifiesto =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: ABIERTO
    }
}

enum class TipoItem(val apiValue: String) {
    REUTILIZABLE("Reutilizable"),
    CONSUMIBLE("Consumible");

    companion object {
        fun fromApi(value: String?): TipoItem =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: REUTILIZABLE
    }
}

enum class EstatusEquipo(val apiValue: String) {
    OPERATIVO("Operativo"),
    EN_EVENTO("En Evento"),
    DANADO("Dañado"),
    MANTENIMIENTO("Mantenimiento");

    companion object {
        fun fromApi(value: String?): EstatusEquipo =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: OPERATIVO
    }
}

enum class EstadoRetorno(val apiValue: String) {
    PENDIENTE("Pendiente"),
    DEVUELTO("Devuelto");

    companion object {
        fun fromApi(value: String?): EstadoRetorno =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: PENDIENTE
    }
}

enum class CondicionRetorno(val apiValue: String) {
    OPERATIVO("Operativo"),
    DANADO("Dañado");

    companion object {
        fun fromApi(value: String?): CondicionRetorno =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: OPERATIVO
    }
}

data class InventoryItem(
    val id: String,
    val idSerial: String,
    val material: String,
    val serial: String,
    val descripcion: String,
    val tipo: TipoItem,
    val estatus: EstatusEquipo,
    val stockDisponible: Int = 1,
    val unidadMedida: String = "uds"
) {
    val isOperativo: Boolean
        get() = estatus == EstatusEquipo.OPERATIVO

    val qrLookupCode: String
        get() = serial.ifBlank { idSerial.ifBlank { id } }
}

data class ManifestItem(
    val itemId: String,
    val idSerial: String,
    val material: String,
    val serial: String,
    val descripcion: String,
    val tipo: TipoItem,
    val cantidadSalida: Int = 1,
    val cantidadDevuelta: Int = 0,
    val estadoRetorno: EstadoRetorno = EstadoRetorno.PENDIENTE,
    val condicionRetorno: CondicionRetorno = CondicionRetorno.OPERATIVO,
    val notaRetorno: String = ""
) {
    fun matchesQrCode(code: String): Boolean {
        val normalized = code.trim()
        return normalized.equals(serial, ignoreCase = true) ||
            normalized.equals(idSerial, ignoreCase = true) ||
            normalized.equals(itemId, ignoreCase = true)
    }
}

data class Manifest(
    val id: String,
    val numeroManifiesto: String,
    val tipo: TipoJornada,
    val jornadaOpcional: String?,
    val nombreEvento: String,
    val fechaSalida: String,
    val fechaCierre: String?,
    val responsableNombre: String,
    val responsableEmail: String,
    val observaciones: String,
    val estado: EstadoManifiesto,
    val reutilizablesCount: Int,
    val consumiblesCount: Int,
    val items: List<ManifestItem> = emptyList(),
    val pendingSync: Boolean = false
)

data class JornadaOption(
    val id: String,
    val nombre: String,
    val tipo: TipoJornada,
    val fecha: String
)

data class ScannedExitItem(
    val inventoryItem: InventoryItem,
    val cantidad: Int = 1
)

sealed interface ScanValidationResult {
    data class AddedReusable(val item: InventoryItem) : ScanValidationResult
    data class RequestConsumableQuantity(val item: InventoryItem) : ScanValidationResult
    data class Rejected(val message: String, val item: InventoryItem? = null) : ScanValidationResult
}
