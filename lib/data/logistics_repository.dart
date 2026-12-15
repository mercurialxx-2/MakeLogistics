import 'dart:convert';

import '../domain/models.dart';
import '../domain/qr_code_parser.dart';
import 'local_database.dart';
import 'logistics_api.dart';

class RefreshResult {
  const RefreshResult(this.manifests, {this.message, this.isOffline = false});

  final List<LogisticsManifest> manifests;
  final String? message;
  final bool isOffline;
}

class SubmitResult {
  const SubmitResult(
    this.manifest,
    this.message, {
    this.isOffline = false,
  });

  final LogisticsManifest manifest;
  final String message;
  final bool isOffline;
}

class LogisticsRepository {
  LogisticsRepository({
    LocalDatabase? database,
    LogisticsApi? api,
  })  : _db = database ?? LocalDatabase.instance,
        _api = api ?? LogisticsApi();

  final LocalDatabase _db;
  final LogisticsApi _api;

  Future<void> initialize() => _db.ensureSeeded();

  Future<RefreshResult> refreshManifests({required bool demoMode}) async {
    await initialize();
    if (demoMode) {
      return RefreshResult(await _db.getManifests());
    }

    try {
      final remote = await _api.getManifests();
      await _db.deleteSyncedManifests();
      for (final manifest in remote) {
        await _db.saveManifest(manifest);
      }
      try {
        final catalog = await _api.searchItems('', null);
        if (catalog.isNotEmpty) await _db.upsertInventory(catalog);
      } on ApiException {
        // The inventory endpoint is optional during a manifest refresh.
      }
      try {
        final jornadas = await _api.getJornadas();
        if (jornadas.isNotEmpty) await _db.upsertJornadas(jornadas);
      } on ApiException {
        // Keep the local schedule when the server does not expose this endpoint.
      }
      return RefreshResult(await _db.getManifests());
    } on ApiException catch (error) {
      return RefreshResult(
        await _db.getManifests(),
        message:
            'API no disponible (${error.message}). Mostrando los datos locales de SQLite.',
        isOffline: true,
      );
    }
  }

  Future<LogisticsManifest> getManifest(String id,
      {required bool demoMode}) async {
    await initialize();
    if (demoMode) {
      final local = await _db.getManifest(id);
      if (local == null) {
        throw const ApiException('Manifiesto no encontrado en SQLite.');
      }
      return local;
    }
    try {
      final remote = await _api.getManifest(id);
      await _db.saveManifest(remote);
      return remote;
    } on ApiException {
      final local = await _db.getManifest(id);
      if (local != null) return local;
      rethrow;
    }
  }

  Future<InventoryItem> scanItem(String code, {required bool demoMode}) async {
    await initialize();
    if (!demoMode) {
      try {
        final remote = await _api.scanItem(code);
        await _db.upsertInventory([remote]);
        return remote;
      } on ApiException catch (error) {
        if (!error.canFallbackOffline) rethrow;
      }
    }
    final local = await _db.findInventoryByCode(code);
    if (local != null) return local;
    throw ApiException('Código "$code" no registrado en el inventario local.');
  }

  Future<List<InventoryItem>> searchItems(
    String query,
    TipoItem? type, {
    required bool demoMode,
  }) async {
    await initialize();
    if (!demoMode) {
      try {
        final remote = await _api.searchItems(query, type);
        if (remote.isNotEmpty) await _db.upsertInventory(remote);
        return remote;
      } on ApiException catch (error) {
        if (!error.canFallbackOffline) rethrow;
      }
    }
    return _db.searchInventory(query, type);
  }

  Future<SubmitResult> submitExit({
    required TipoJornada tipoJornada,
    required String? jornada,
    required String nombreEvento,
    required String email,
    required String fechaSalida,
    required String observaciones,
    required List<({InventoryItem item, int quantity})> items,
    required bool demoMode,
  }) async {
    await initialize();
    await _db.saveEmail(email.trim());
    final request = <String, dynamic>{
      'tipoJornada': tipoJornada.apiValue,
      'jornadaOpcional': jornada,
      'nombreEvento': nombreEvento.trim(),
      'emailResponsable': email.trim(),
      'fechaSalida': fechaSalida,
      'observaciones': observaciones.trim(),
      'enviarCorreo': true,
      'items': items
          .map((entry) => {
                'itemId': entry.item.id,
                'serial': entry.item.qrLookupCode,
                'tipo': entry.item.tipo.apiValue,
                'cantidad': entry.quantity,
              })
          .toList(),
    };

    if (!demoMode) {
      try {
        final result = await _api.createExitManifest(request);
        await _db.saveManifest(result.manifest);
        await _applyExitInventory(items);
        return SubmitResult(result.manifest, result.message);
      } on ApiException catch (error) {
        if (!error.canFallbackOffline) rethrow;
        return _saveOfflineExit(request, items, 'API: ${error.message}');
      }
    }
    return _createLocalExit(request, items);
  }

  Future<SubmitResult> _createLocalExit(
    Map<String, dynamic> request,
    List<({InventoryItem item, int quantity})> items,
  ) async {
    final manifests = await _db.getManifests();
    final maxNumber = manifests
        .map((manifest) =>
            int.tryParse(manifest.numeroManifiesto.replaceFirst('MAN-', '')) ??
            38)
        .fold<int>(
            38, (previous, number) => number > previous ? number : previous);
    final id = 'MAN-${(maxNumber + 1).toString().padLeft(4, '0')}';
    final manifest = _manifestFromExitRequest(
      id,
      request,
      items,
      pendingSync: false,
    );
    await _db.saveManifest(manifest);
    await _applyExitInventory(items);
    return SubmitResult(
      manifest,
      'Manifiesto $id guardado en SQLite.',
    );
  }

  Future<SubmitResult> _saveOfflineExit(
    Map<String, dynamic> request,
    List<({InventoryItem item, int quantity})> items,
    String reason,
  ) async {
    final id = 'MAN-L${DateTime.now().millisecondsSinceEpoch % 1000000}';
    final manifest = _manifestFromExitRequest(
      id,
      request,
      items,
      pendingSync: true,
    );
    await _db.saveManifest(manifest);
    await _applyExitInventory(items);
    await _db.addPendingAction(
      actionType: 'EXIT_MANIFEST',
      targetId: id,
      payload: request,
    );
    return SubmitResult(
      manifest,
      '$reason. Manifiesto guardado en SQLite y pendiente de sincronización.',
      isOffline: true,
    );
  }

  LogisticsManifest _manifestFromExitRequest(
    String id,
    Map<String, dynamic> request,
    List<({InventoryItem item, int quantity})> scanned, {
    required bool pendingSync,
  }) {
    final manifestItems = scanned
        .map(
          (entry) => ManifestItem(
            itemId: entry.item.id,
            idSerial: entry.item.idSerial,
            material: entry.item.material,
            serial: entry.item.serial,
            descripcion: entry.item.descripcion,
            tipo: entry.item.tipo,
            cantidadSalida: entry.quantity,
          ),
        )
        .toList();
    final email = '${request['emailResponsable']}';
    return LogisticsManifest(
      id: id,
      numeroManifiesto: id,
      tipo: TipoJornada.fromApi(request['tipoJornada']),
      jornadaOpcional: request['jornadaOpcional'] as String?,
      nombreEvento: '${request['nombreEvento']}',
      fechaSalida: '${request['fechaSalida']}',
      responsableNombre: displayNameFromEmail(email),
      responsableEmail: email,
      observaciones: '${request['observaciones']}',
      estado: EstadoManifiesto.abierto,
      reutilizablesCount: manifestItems
          .where((item) => item.tipo == TipoItem.reutilizable)
          .length,
      consumiblesCount: manifestItems
          .where((item) => item.tipo == TipoItem.consumible)
          .length,
      items: manifestItems,
      pendingSync: pendingSync,
    );
  }

  Future<void> _applyExitInventory(
    List<({InventoryItem item, int quantity})> scanned,
  ) async {
    final current = await _db.getInventory();
    final byId = {for (final item in current) item.id: item};
    for (final entry in scanned) {
      final item = byId[entry.item.id] ?? entry.item;
      byId[item.id] = item.tipo == TipoItem.reutilizable
          ? item.copyWith(estatus: EstatusEquipo.enEvento)
          : item.copyWith(
              stockDisponible: (item.stockDisponible - entry.quantity)
                  .clamp(0, 1 << 30)
                  .toInt(),
            );
    }
    await _db.upsertInventory(byId.values);
  }

  Future<SubmitResult> submitEntry({
    required LogisticsManifest manifest,
    required List<ManifestItem> items,
    required String observacionesCierre,
    required bool demoMode,
  }) async {
    await initialize();
    final request = <String, dynamic>{
      'observacionesCierre': observacionesCierre.trim(),
      'enviarCorreo': true,
      'items': items
          .map((item) => {
                'itemId': item.itemId,
                'serial': item.serial,
                'devuelto': item.estadoRetorno == EstadoRetorno.devuelto,
                'condicionRetorno': item.condicionRetorno.apiValue,
                'cantidadDevuelta': item.cantidadDevuelta,
                'notaRetorno': item.notaRetorno,
              })
          .toList(),
    };

    if (!demoMode) {
      try {
        final result = await _api.closeEntryManifest(manifest.id, request);
        await _db.saveManifest(result.manifest);
        return SubmitResult(result.manifest, result.message);
      } on ApiException catch (error) {
        if (!error.canFallbackOffline) rethrow;
        return _saveOfflineEntry(manifest, items, request, error.message);
      }
    }
    return _saveLocalEntry(manifest, items, request, pendingSync: false);
  }

  Future<SubmitResult> _saveOfflineEntry(
    LogisticsManifest manifest,
    List<ManifestItem> items,
    Map<String, dynamic> request,
    String reason,
  ) async {
    final result =
        await _saveLocalEntry(manifest, items, request, pendingSync: true);
    await _db.addPendingAction(
      actionType: 'ENTRY_MANIFEST',
      targetId: manifest.id,
      payload: request,
    );
    return SubmitResult(
      result.manifest,
      'API: $reason. Cierre guardado en SQLite y pendiente de sincronización.',
      isOffline: true,
    );
  }

  Future<SubmitResult> _saveLocalEntry(
    LogisticsManifest manifest,
    List<ManifestItem> items,
    Map<String, dynamic> request, {
    required bool pendingSync,
  }) async {
    final note = '${request['observacionesCierre']}'.trim();
    final observations = [
      manifest.observaciones,
      if (note.isNotEmpty) 'Cierre: $note',
    ].where((value) => value.isNotEmpty).join('\n');
    final closed = manifest.copyWith(
      estado: EstadoManifiesto.cerrado,
      fechaCierre: todayIso(),
      observaciones: observations,
      items: items,
      pendingSync: pendingSync,
    );
    await _db.saveManifest(closed);
    await _applyEntryInventory(items);
    return SubmitResult(
      closed,
      'Manifiesto ${closed.numeroManifiesto} cerrado en SQLite.',
      isOffline: pendingSync,
    );
  }

  Future<void> _applyEntryInventory(List<ManifestItem> items) async {
    final inventory = await _db.getInventory();
    final byId = {for (final item in inventory) item.id: item};
    for (final returned in items) {
      InventoryItem? item = byId[returned.itemId];
      if (item == null) {
        for (final candidate in inventory) {
          if (candidate.serial == returned.serial) {
            item = candidate;
            break;
          }
        }
      }
      if (item == null) continue;
      if (returned.tipo == TipoItem.reutilizable) {
        byId[item.id] = item.copyWith(
          estatus: returned.condicionRetorno == CondicionRetorno.danado
              ? EstatusEquipo.danado
              : EstatusEquipo.operativo,
        );
      } else if (returned.cantidadDevuelta > 0) {
        byId[item.id] = item.copyWith(
          stockDisponible: item.stockDisponible + returned.cantidadDevuelta,
        );
      }
    }
    await _db.upsertInventory(byId.values);
  }

  Future<int> syncPendingActions() async {
    final pending = await _db.getPendingActions();
    var synced = 0;
    for (final action in pending) {
      final id = action['id']! as int;
      final type = action['action_type']! as String;
      final targetId = action['target_id']! as String;
      final payload =
          jsonDecode(action['payload_json']! as String) as Map<String, dynamic>;
      try {
        if (type == 'EXIT_MANIFEST') {
          final response = await _api.createExitManifest(payload);
          await _db.deleteManifest(targetId);
          await _db.saveManifest(response.manifest);
        } else if (type == 'ENTRY_MANIFEST') {
          final response = await _api.closeEntryManifest(targetId, payload);
          await _db.saveManifest(response.manifest);
        } else {
          throw StateError('Tipo de sincronización desconocido: $type');
        }
        await _db.deletePendingAction(id);
        synced++;
      } on ApiException {
        continue;
      }
    }
    return synced;
  }

  Future<List<JornadaOption>> refreshJornadas({required bool demoMode}) async {
    await initialize();
    if (!demoMode) {
      try {
        final remote = await _api.getJornadas();
        if (remote.isNotEmpty) await _db.upsertJornadas(remote);
      } on ApiException {
        // Local schedules remain available when the API is offline.
      }
    }
    return _db.getJornadas();
  }

  Future<List<InventoryItem>> getInventory() async {
    await initialize();
    return _db.getInventory();
  }

  Future<List<String>> getEmailHistory() async {
    await initialize();
    return _db.getEmailHistory();
  }

  Future<int> getPendingCount() => _db.pendingCount();

  Future<InventoryItem> addInventoryItem({
    required String serial,
    required String description,
    required String material,
    required TipoItem type,
    required int stock,
  }) async {
    await initialize();
    final cleanSerial = serial.trim();
    final item = InventoryItem(
      id: cleanSerial,
      idSerial: DateTime.now().microsecondsSinceEpoch.toString(),
      material: material.trim().toLowerCase().isEmpty
          ? 'equipo'
          : material.trim().toLowerCase(),
      serial: cleanSerial,
      descripcion: description.trim(),
      tipo: type,
      estatus: EstatusEquipo.operativo,
      stockDisponible:
          type == TipoItem.reutilizable ? 1 : stock.clamp(1, 1 << 30).toInt(),
    );
    await _db.upsertInventory([item]);
    return item;
  }

  Future<JornadaOption> addJornada({
    required String nombre,
    required TipoJornada tipo,
    required String fecha,
    required String ubicacion,
  }) async {
    await initialize();
    final jornada = JornadaOption(
      id: 'JOR-${DateTime.now().microsecondsSinceEpoch}',
      nombre: nombre.trim(),
      tipo: tipo,
      fecha: fecha,
      ubicacion: ubicacion.trim(),
    );
    await _db.upsertJornadas([jornada]);
    return jornada;
  }

  Future<void> deleteJornada(String id) => _db.deleteJornada(id);

  Future<void> resetSampleData() => _db.resetSampleData();
}
