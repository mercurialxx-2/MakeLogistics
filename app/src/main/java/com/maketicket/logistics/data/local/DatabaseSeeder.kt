package com.maketicket.logistics.data.local

/**
 * Inicializador y semilla de datos ficticios en SQLite (Room) para probar MakeTicket Logistics:
 * - Horarios de Jornada (Mañana, Tarde, Noche y sus combinaciones)
 * - Inventario ficticio completo de equipos reutilizables y consumibles
 * - Manifiestos de ejemplo (Abiertos y Cerrados)
 * - Historial de correos de responsables
 */
object DatabaseSeeder {

    /**
     * Horarios del día: Mañana, Tarde, Noche y todas sus posibles combinaciones.
     */
    fun sampleJornadas(): List<JornadaEntity> = listOf(
        JornadaEntity("JOR-M", "Mañana", "Interna", "07:00 - 12:00", "Turno Mañana"),
        JornadaEntity("JOR-T", "Tarde", "Externa", "12:00 - 18:00", "Turno Tarde"),
        JornadaEntity("JOR-N", "Noche", "Externa", "18:00 - 02:00", "Turno Noche"),
        JornadaEntity("JOR-MT", "Mañana y Tarde", "Externa", "07:00 - 18:00", "Turno Diurno Completo"),
        JornadaEntity("JOR-TN", "Tarde y Noche", "Externa", "12:00 - 02:00", "Turno Vespertino - Nocturno"),
        JornadaEntity("JOR-MN", "Mañana y Noche", "Externa", "07:00-12:00 / 18:00-02:00", "Turno Dividido"),
        JornadaEntity("JOR-MTN", "Mañana, Tarde y Noche", "Externa", "24 Horas / Jornada Completa", "Jornada Completa")
    )

    /**
     * Inventario ficticio completo para pruebas de escaneo QR y búsqueda manual sin depender de API externa.
     */
    fun sampleInventory(): List<InventoryItemEntity> = listOf(
        // Tabletas
        InventoryItemEntity("3367", "3367", "tableta", "TK08863-001", "Redmi Pad 2 9.7", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3368", "3368", "tableta", "TK08852-002", "Redmi Pad 2 9.7", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3369", "3369", "tableta", "TK08852-003", "Redmi Pad 2 9.7", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3343", "3343", "tableta", "HA21FJ64", "Tablet Lenovo M10", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3344", "3344", "tableta", "HA21GDT9", "Tablet Lenovo M10", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3345", "3345", "tableta", "HA21KLM2", "Tablet Samsung Tab A9", "Reutilizable", "Operativo", 1, "uds"),

        // Lectores QR y Handhelds
        InventoryItemEntity("3390", "3390", "lector_qr", "ZB-4410", "Lector QR Zebra DS2278", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3391", "3391", "lector_qr", "ZB-4411", "Lector QR Zebra DS2278", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3392", "3392", "lector_qr", "ZB-4412", "Lector QR Honeywell Voyager", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3393", "3393", "handheld", "PDA-101", "Terminal PDA Sunmi V2s", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3394", "3394", "handheld", "PDA-102", "Terminal PDA Sunmi V2s", "Reutilizable", "Operativo", 1, "uds"),

        // Impresoras y Redes
        InventoryItemEntity("3395", "3395", "impresora", "PR-9012", "Impresora Térmica Epson TM-T20III", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3397", "3397", "impresora", "PR-9013", "Impresora Brazaletes Zebra ZD421", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3396", "3396", "router", "MK-7701", "Router MikroTik hAP ac2", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3398", "3398", "router", "ST-5001", "Starlink Kit Portátil V4", "Reutilizable", "Operativo", 1, "uds"),

        // Radios y Energía
        InventoryItemEntity("3410", "3410", "radio", "RAD-201", "Radio Motorola DEP450", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3411", "3411", "radio", "RAD-202", "Radio Motorola DEP450", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3412", "3412", "energia", "PWR-301", "Power Bank Anker 20000mAh", "Reutilizable", "Operativo", 1, "uds"),
        InventoryItemEntity("3413", "3413", "energia", "REG-401", "Regleta Industrial 6 Tomas", "Reutilizable", "Operativo", 1, "uds"),

        // Equipos no disponibles (para probar validaciones de alerta roja)
        InventoryItemEntity("3399", "3399", "tableta", "TK08801-009", "Redmi Pad 2 9.7 (En Evento)", "Reutilizable", "En Evento", 1, "uds"),
        InventoryItemEntity("3401", "3401", "router", "MNT-004", "Router MikroTik (En Revisión)", "Reutilizable", "Dañado", 1, "uds"),

        // Consumibles
        InventoryItemEntity("CONS-PREC-01", "5001", "consumible", "CONS-PREC-01", "Precintos de Seguridad", "Consumible", "Operativo", 500, "uds"),
        InventoryItemEntity("CONS-ROLL-01", "5002", "consumible", "CONS-ROLL-01", "Rollos Térmicos 80mm", "Consumible", "Operativo", 120, "rollos"),
        InventoryItemEntity("CONS-PULS-01", "5003", "consumible", "CONS-PULS-01", "Pulseras Tyvek Neón", "Consumible", "Operativo", 1000, "uds"),
        InventoryItemEntity("CONS-BATT-01", "5004", "consumible", "CONS-BATT-01", "Baterías AA Duracell", "Consumible", "Operativo", 64, "uds"),
        InventoryItemEntity("CONS-ETIQ-01", "5005", "consumible", "CONS-ETIQ-01", "Rollos Etiquetas QR Adhesivas", "Consumible", "Operativo", 40, "rollos"),
        InventoryItemEntity("CONS-CRED-01", "5006", "consumible", "CONS-CRED-01", "Lanyards + Porta Credenciales", "Consumible", "Operativo", 250, "uds")
    )

    fun sampleManifestsWithItems(): List<Pair<ManifestEntity, List<ManifestItemEntity>>> = listOf(
        ManifestEntity(
            id = "MAN-0038",
            numeroManifiesto = "MAN-0038",
            tipo = "Externa",
            jornadaOpcional = "Tarde y Noche",
            nombreEvento = "Fiesta Fin de Año Banplus",
            fechaSalida = "2026-12-11",
            fechaCierre = null,
            responsableNombre = "Delvinson.Jimenez",
            responsableEmail = "delvinson.jimenez@maketicket.com.ve",
            observaciones = "Equipos para control de acceso VIP y taquilla principal.",
            estado = "Abierto",
            reutilizablesCount = 3,
            consumiblesCount = 2
        ) to listOf(
            ManifestItemEntity("MAN-0038", "3367", "3367", "tableta", "TK08863-001", "Redmi Pad 2 9.7", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0038", "3343", "3343", "tableta", "HA21FJ64", "Tablet Lenovo M10", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0038", "3390", "3390", "lector_qr", "ZB-4410", "Lector QR Zebra DS2278", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0038", "CONS-PREC-01", "5001", "consumible", "CONS-PREC-01", "Precintos de Seguridad", "Consumible", 50, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0038", "CONS-ROLL-01", "5002", "consumible", "CONS-ROLL-01", "Rollos Térmicos 80mm", "Consumible", 10, 0, "Pendiente", "Operativo", "")
        ),
        ManifestEntity(
            id = "MAN-0037",
            numeroManifiesto = "MAN-0037",
            tipo = "Externa",
            jornadaOpcional = "Mañana, Tarde y Noche",
            nombreEvento = "Partai Control de Acceso (Poliedro de Caracas)",
            fechaSalida = "2026-12-10",
            fechaCierre = null,
            responsableNombre = "Delvinson.Jimenez",
            responsableEmail = "delvinson.jimenez@maketicket.com.ve",
            observaciones = "Despliegue de puertas norte y sur.",
            estado = "Abierto",
            reutilizablesCount = 3,
            consumiblesCount = 1
        ) to listOf(
            ManifestItemEntity("MAN-0037", "3368", "3368", "tableta", "TK08852-002", "Redmi Pad 2 9.7", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0037", "3344", "3344", "tableta", "HA21GDT9", "Tablet Lenovo M10", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0037", "3395", "3395", "impresora", "PR-9012", "Impresora Térmica Epson TM-T20III", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0037", "CONS-PULS-01", "5003", "consumible", "CONS-PULS-01", "Pulseras Tyvek Neón", "Consumible", 300, 0, "Pendiente", "Operativo", "")
        ),
        ManifestEntity(
            id = "MAN-0036",
            numeroManifiesto = "MAN-0036",
            tipo = "Externa",
            jornadaOpcional = "Noche",
            nombreEvento = "Chamanes en concierto (Taquilla San Antonio)",
            fechaSalida = "2026-12-10",
            fechaCierre = null,
            responsableNombre = "Delvinson.Jimenez",
            responsableEmail = "delvinson.jimenez@maketicket.com.ve",
            observaciones = "Taquilla auxiliar San Antonio.",
            estado = "Abierto",
            reutilizablesCount = 2,
            consumiblesCount = 1
        ) to listOf(
            ManifestItemEntity("MAN-0036", "3391", "3391", "lector_qr", "ZB-4411", "Lector QR Zebra DS2278", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0036", "3396", "3396", "router", "MK-7701", "Router MikroTik hAP ac2", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0036", "CONS-ROLL-01", "5002", "consumible", "CONS-ROLL-01", "Rollos Térmicos 80mm", "Consumible", 6, 0, "Pendiente", "Operativo", "")
        ),
        ManifestEntity(
            id = "MAN-0034",
            numeroManifiesto = "MAN-0034",
            tipo = "Externa",
            jornadaOpcional = "Mañana y Tarde",
            nombreEvento = "Freestyle word cup",
            fechaSalida = "2026-12-06",
            fechaCierre = null,
            responsableNombre = "Norca Rodriguez",
            responsableEmail = "norca.rodriguez@maketicket.com.ve",
            observaciones = "Sin novedades al despacho.",
            estado = "Abierto",
            reutilizablesCount = 1,
            consumiblesCount = 1
        ) to listOf(
            ManifestItemEntity("MAN-0034", "3344", "3344", "tableta", "HA21GDT9", "Tablet Lenovo M10", "Reutilizable", 1, 0, "Pendiente", "Operativo", ""),
            ManifestItemEntity("MAN-0034", "CONS-BATT-01", "5004", "consumible", "CONS-BATT-01", "Baterías AA Duracell", "Consumible", 16, 0, "Pendiente", "Operativo", "")
        ),
        ManifestEntity(
            id = "MAN-0032",
            numeroManifiesto = "MAN-0032",
            tipo = "Externa",
            jornadaOpcional = "Tarde y Noche",
            nombreEvento = "Liga Nacional de Danza Urbana (Tiuna el Fuerte)",
            fechaSalida = "2026-11-27",
            fechaCierre = "2026-11-28",
            responsableNombre = "Delvinson.Jimenez",
            responsableEmail = "delvinson.jimenez@maketicket.com.ve",
            observaciones = "Equipos reingresados en su totalidad.",
            estado = "Cerrado",
            reutilizablesCount = 2,
            consumiblesCount = 1
        ) to listOf(
            ManifestItemEntity("MAN-0032", "3367", "3367", "tableta", "TK08863-001", "Redmi Pad 2 9.7", "Reutilizable", 1, 1, "Devuelto", "Operativo", ""),
            ManifestItemEntity("MAN-0032", "3390", "3390", "lector_qr", "ZB-4410", "Lector QR Zebra DS2278", "Reutilizable", 1, 1, "Devuelto", "Operativo", ""),
            ManifestItemEntity("MAN-0032", "CONS-PREC-01", "5001", "consumible", "CONS-PREC-01", "Precintos de Seguridad", "Consumible", 30, 5, "Devuelto", "Operativo", "")
        ),
        ManifestEntity(
            id = "MAN-0030",
            numeroManifiesto = "MAN-0030",
            tipo = "Interna",
            jornadaOpcional = "Mañana",
            nombreEvento = "Auditoría Trimestral Sede Caracas",
            fechaSalida = "2026-11-20",
            fechaCierre = "2026-11-20",
            responsableNombre = "Norca Rodriguez",
            responsableEmail = "norca.rodriguez@maketicket.com.ve",
            observaciones = "Revisión interna de laboratorio técnico.",
            estado = "Cerrado",
            reutilizablesCount = 1,
            consumiblesCount = 0
        ) to listOf(
            ManifestItemEntity("MAN-0030", "3343", "3343", "tableta", "HA21FJ64", "Tablet Lenovo M10", "Reutilizable", 1, 1, "Devuelto", "Operativo", "")
        )
    )

    fun sampleEmails(): List<EmailHistoryEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            EmailHistoryEntity("delvinson.jimenez@maketicket.com.ve", "Delvinson.Jimenez", now),
            EmailHistoryEntity("norca.rodriguez@maketicket.com.ve", "Norca.Rodriguez", now - 1000L),
            EmailHistoryEntity("david.belen@maketicket.com.ve", "David.Belen", now - 2000L)
        )
    }

    suspend fun seedIfEmpty(db: AppDatabase) {
        if (db.jornadaDao().count() == 0) {
            db.jornadaDao().upsertAll(sampleJornadas())
        }
        if (db.inventoryDao().count() == 0) {
            db.inventoryDao().upsertAll(sampleInventory())
        }
        if (db.manifestDao().count() == 0) {
            for ((manifest, items) in sampleManifestsWithItems()) {
                db.manifestDao().saveManifestWithItems(manifest, items)
            }
        }
        if (db.emailHistoryDao().count() == 0) {
            db.emailHistoryDao().upsertAll(sampleEmails())
        }
    }

    suspend fun resetToSampleData(db: AppDatabase) {
        db.pendingSyncDao().deleteAll()
        db.manifestDao().deleteAllItems()
        db.manifestDao().deleteAllManifests()
        db.inventoryDao().deleteAll()
        db.jornadaDao().deleteAll()

        db.jornadaDao().upsertAll(sampleJornadas())
        db.inventoryDao().upsertAll(sampleInventory())
        for ((manifest, items) in sampleManifestsWithItems()) {
            db.manifestDao().saveManifestWithItems(manifest, items)
        }
        db.emailHistoryDao().upsertAll(sampleEmails())
    }
}
