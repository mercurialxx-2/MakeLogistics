import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../data/logistics_repository.dart';
import '../data/logistics_api.dart';
import '../domain/models.dart';
import '../domain/qr_code_parser.dart';

class AppController extends ChangeNotifier {
  AppController(this._repository);

  final LogisticsRepository _repository;

  List<LogisticsManifest> manifests = [];
  List<InventoryItem> inventory = [];
  List<JornadaOption> jornadas = [];
  List<String> emailHistory = [];
  bool isLoading = false;
  bool isDemoMode = false;
  String searchQuery = '';
  String statusFilter = 'Todos';
  String typeFilter = 'Todos';
  String? bannerMessage;
  int pendingSyncCount = 0;

  List<LogisticsManifest> get filteredManifests {
    final query = searchQuery.trim().toLowerCase();
    return manifests.where((manifest) {
      final matchesStatus =
          statusFilter == 'Todos' || manifest.estado.apiValue == statusFilter;
      final matchesType =
          typeFilter == 'Todos' || manifest.tipo.apiValue == typeFilter;
      final matchesQuery = query.isEmpty ||
          manifest.numeroManifiesto.toLowerCase().contains(query) ||
          manifest.nombreEvento.toLowerCase().contains(query) ||
          (manifest.jornadaOpcional ?? '').toLowerCase().contains(query) ||
          manifest.responsableNombre.toLowerCase().contains(query) ||
          manifest.responsableEmail.toLowerCase().contains(query);
      return matchesStatus && matchesType && matchesQuery;
    }).toList();
  }

  Future<void> initialize() async {
    isLoading = true;
    notifyListeners();
    try {
      final preferences = await SharedPreferences.getInstance();
      isDemoMode = preferences.getBool('demo_mode') ?? false;
      await _repository.initialize();
      await refresh();
    } catch (error) {
      bannerMessage = 'No se pudieron inicializar los datos locales: $error';
      isLoading = false;
      notifyListeners();
    }
  }

  Future<void> refresh() async {
    isLoading = true;
    notifyListeners();
    try {
      final result = await _repository.refreshManifests(demoMode: isDemoMode);
      manifests = result.manifests;
      jornadas = await _repository.refreshJornadas(demoMode: isDemoMode);
      inventory = await _repository.getInventory();
      emailHistory = await _repository.getEmailHistory();
      pendingSyncCount = await _repository.getPendingCount();
      bannerMessage = result.message;
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<void> setDemoMode(bool enabled) async {
    isDemoMode = enabled;
    final preferences = await SharedPreferences.getInstance();
    await preferences.setBool('demo_mode', enabled);
    await refresh();
  }

  void setSearchQuery(String value) {
    searchQuery = value;
    notifyListeners();
  }

  void setStatusFilter(String value) {
    statusFilter = value;
    notifyListeners();
  }

  void setTypeFilter(String value) {
    typeFilter = value;
    notifyListeners();
  }

  void dismissBanner() {
    bannerMessage = null;
    notifyListeners();
  }

  Future<LogisticsManifest> loadManifest(String id) =>
      _repository.getManifest(id, demoMode: isDemoMode);

  Future<InventoryItem> scanItem(String rawQr) {
    final code = extractQrCode(rawQr);
    if (code.isEmpty) {
      throw const ApiException('Código QR vacío o inválido.');
    }
    return _repository.scanItem(code, demoMode: isDemoMode);
  }

  Future<List<InventoryItem>> searchItems(String query, TipoItem? type) =>
      _repository.searchItems(query, type, demoMode: isDemoMode);

  Future<SubmitResult> submitExit({
    required TipoJornada tipoJornada,
    required String? jornada,
    required String nombreEvento,
    required String email,
    required String fechaSalida,
    required String observaciones,
    required List<({InventoryItem item, int quantity})> items,
  }) async {
    final result = await _repository.submitExit(
      tipoJornada: tipoJornada,
      jornada: jornada,
      nombreEvento: nombreEvento,
      email: email,
      fechaSalida: fechaSalida,
      observaciones: observaciones,
      items: items,
      demoMode: isDemoMode,
    );
    bannerMessage = result.message;
    await refresh();
    return result;
  }

  Future<SubmitResult> submitEntry({
    required LogisticsManifest manifest,
    required List<ManifestItem> items,
    required String observacionesCierre,
  }) async {
    final result = await _repository.submitEntry(
      manifest: manifest,
      items: items,
      observacionesCierre: observacionesCierre,
      demoMode: isDemoMode,
    );
    bannerMessage = result.message;
    await refresh();
    return result;
  }

  Future<int> syncPending() async {
    final count = await _repository.syncPendingActions();
    pendingSyncCount = await _repository.getPendingCount();
    final message = count > 0
        ? 'Se sincronizaron $count acción(es) pendiente(s).'
        : 'No se pudieron sincronizar los pendientes. Verifica tu conexión.';
    await refresh();
    bannerMessage = message;
    notifyListeners();
    return count;
  }

  Future<InventoryItem> addInventoryItem({
    required String serial,
    required String description,
    required String material,
    required TipoItem type,
    required int stock,
  }) async {
    final item = await _repository.addInventoryItem(
      serial: serial,
      description: description,
      material: material,
      type: type,
      stock: stock,
    );
    inventory = await _repository.getInventory();
    notifyListeners();
    return item;
  }

  Future<void> addJornada({
    required String nombre,
    required TipoJornada tipo,
    required String fecha,
    required String ubicacion,
  }) async {
    await _repository.addJornada(
      nombre: nombre,
      tipo: tipo,
      fecha: fecha,
      ubicacion: ubicacion,
    );
    jornadas = await _repository.refreshJornadas(demoMode: true);
    notifyListeners();
  }

  Future<void> deleteJornada(String id) async {
    await _repository.deleteJornada(id);
    jornadas = await _repository.refreshJornadas(demoMode: true);
    notifyListeners();
  }

  Future<void> resetSampleData() async {
    await _repository.resetSampleData();
    bannerMessage =
        'Base de datos local restablecida con los datos de ejemplo.';
    await refresh();
  }
}
