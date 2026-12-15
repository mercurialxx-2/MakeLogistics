import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../domain/models.dart';

class ApiException implements Exception {
  const ApiException(this.message, {this.statusCode});

  final String message;
  final int? statusCode;

  bool get canFallbackOffline =>
      statusCode == null || statusCode == 404 || statusCode! >= 500;

  @override
  String toString() => message;
}

class LogisticsApi {
  LogisticsApi({http.Client? client})
      : _client = client ?? http.Client(),
        _baseUri = Uri.parse(
          const String.fromEnvironment(
            'API_BASE_URL',
            defaultValue: 'https://administrador.maketicket.com.ve/',
          ),
        );

  final http.Client _client;
  final Uri _baseUri;

  Uri _uri(String path, [Map<String, String>? query]) {
    final normalizedBase = _baseUri.toString().endsWith('/')
        ? _baseUri
        : Uri.parse('${_baseUri.toString()}/');
    final result = normalizedBase.resolve(path);
    return query == null ? result : result.replace(queryParameters: query);
  }

  Future<dynamic> _request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, dynamic>? body,
  }) async {
    try {
      final uri = _uri(path, query);
      final response = await switch (method) {
        'GET' => _client.get(uri, headers: _headers),
        'POST' => _client.post(uri, headers: _headers, body: jsonEncode(body)),
        _ => throw ArgumentError.value(method, 'method'),
      }
          .timeout(const Duration(seconds: 20));
      final decoded = response.body.isEmpty ? null : jsonDecode(response.body);
      if (response.statusCode < 200 || response.statusCode >= 300) {
        final message = decoded is Map<String, dynamic>
            ? (decoded['message'] ?? decoded['error'])?.toString()
            : null;
        throw ApiException(
          message?.isNotEmpty == true
              ? message!
              : 'La API respondió HTTP ${response.statusCode}.',
          statusCode: response.statusCode,
        );
      }
      return decoded;
    } on ApiException {
      rethrow;
    } on TimeoutException {
      throw const ApiException(
          'La solicitud a la API agotó el tiempo de espera.');
    } on FormatException {
      throw const ApiException('La API devolvió una respuesta JSON inválida.');
    } on http.ClientException {
      throw const ApiException('No se pudo conectar con la API.');
    }
  }

  static const _headers = {
    'Accept': 'application/json',
    'Content-Type': 'application/json',
  };

  Future<List<LogisticsManifest>> getManifests() async {
    final json = await _request('GET', 'api/logistics/manifests');
    if (json is! List) {
      throw const ApiException('La respuesta de manifiestos no es una lista.');
    }
    return json
        .whereType<Map<String, dynamic>>()
        .map(LogisticsManifest.fromJson)
        .toList();
  }

  Future<LogisticsManifest> getManifest(String id) async {
    final json = await _request(
      'GET',
      'api/logistics/manifests/${Uri.encodeComponent(id)}',
    );
    if (json is! Map<String, dynamic>) {
      throw const ApiException('La respuesta del manifiesto no es válida.');
    }
    return LogisticsManifest.fromJson(json);
  }

  Future<List<JornadaOption>> getJornadas() async {
    final json = await _request('GET', 'api/logistics/jornadas');
    if (json is! List) {
      throw const ApiException('La respuesta de jornadas no es una lista.');
    }
    return json
        .whereType<Map<String, dynamic>>()
        .map(JornadaOption.fromJson)
        .toList();
  }

  Future<List<InventoryItem>> searchItems(String query, TipoItem? type) async {
    final params = <String, String>{'q': query};
    if (type != null) params['tipo'] = type.apiValue;
    final json = await _request(
      'GET',
      'api/logistics/items/search',
      query: params,
    );
    if (json is! List) {
      throw const ApiException('La respuesta de inventario no es una lista.');
    }
    return json
        .whereType<Map<String, dynamic>>()
        .map(InventoryItem.fromJson)
        .toList();
  }

  Future<InventoryItem> scanItem(String code) async {
    final json = await _request(
      'GET',
      'api/logistics/items/scan/${Uri.encodeComponent(code)}',
    );
    if (json is! Map<String, dynamic>) {
      throw const ApiException('La respuesta del equipo no es válida.');
    }
    return InventoryItem.fromJson(json);
  }

  Future<({LogisticsManifest manifest, String message})> createExitManifest(
    Map<String, dynamic> payload,
  ) async {
    final json = await _request(
      'POST',
      'api/logistics/exit-manifest',
      body: payload,
    );
    if (json is! Map<String, dynamic> ||
        json['manifiesto'] is! Map<String, dynamic>) {
      throw const ApiException(
          'La respuesta de creación del manifiesto no es válida.');
    }
    return (
      manifest: LogisticsManifest.fromJson(
        json['manifiesto'] as Map<String, dynamic>,
      ),
      message: '${json['message'] ?? ''}',
    );
  }

  Future<({LogisticsManifest manifest, String message})> closeEntryManifest(
    String id,
    Map<String, dynamic> payload,
  ) async {
    final json = await _request(
      'POST',
      'api/logistics/entry-manifest/${Uri.encodeComponent(id)}',
      body: payload,
    );
    if (json is! Map<String, dynamic> ||
        json['manifiesto'] is! Map<String, dynamic>) {
      throw const ApiException(
          'La respuesta de cierre del manifiesto no es válida.');
    }
    return (
      manifest: LogisticsManifest.fromJson(
        json['manifiesto'] as Map<String, dynamic>,
      ),
      message: '${json['message'] ?? ''}',
    );
  }

  void close() => _client.close();
}
