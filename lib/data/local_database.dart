import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:path/path.dart' as p;
import 'package:sqflite/sqflite.dart';

import '../domain/models.dart';
import 'sample_data.dart';

class LocalDatabase {
  LocalDatabase._();

  static final LocalDatabase instance = LocalDatabase._();
  Database? _database;

  Future<Database> get database async {
    final existing = _database;
    if (existing != null) return existing;

    final dbPath = p.join(await getDatabasesPath(), 'makelogistcs.db');
    final opened = await openDatabase(
      dbPath,
      version: 2,
      onCreate: (db, version) async {
        await db.execute(
          'CREATE TABLE inventory (id TEXT PRIMARY KEY, payload TEXT NOT NULL)',
        );
        await db.execute(
          'CREATE TABLE jornadas (id TEXT PRIMARY KEY, payload TEXT NOT NULL)',
        );
        await db.execute(
          'CREATE TABLE manifests (id TEXT PRIMARY KEY, payload TEXT NOT NULL)',
        );
        await db.execute(
          'CREATE TABLE email_history (email TEXT PRIMARY KEY, used_at INTEGER NOT NULL)',
        );
        await db.execute('''
          CREATE TABLE pending_actions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            action_type TEXT NOT NULL,
            target_id TEXT NOT NULL,
            payload_json TEXT NOT NULL
          )
        ''');
        await db.execute(
          'CREATE TABLE app_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)',
        );
      },
      onUpgrade: (db, oldVersion, newVersion) async {
        if (oldVersion < 2) {
          await db.execute(
            'CREATE TABLE app_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)',
          );
        }
      },
    );
    _database = opened;
    return opened;
  }

  Future<void> ensureSeeded() async {
    final db = await database;
    await _migrateLegacyAndroidDatabase(db);
    if (await _count(db, 'inventory') == 0) {
      await upsertInventory(SampleData.inventory);
    }
    if (await _count(db, 'jornadas') == 0) {
      await upsertJornadas(SampleData.jornadas);
    }
    if (await _count(db, 'manifests') == 0) {
      for (final manifest in SampleData.manifests) {
        await saveManifest(manifest);
      }
    }
    if (await _count(db, 'email_history') == 0) {
      for (var i = 0; i < SampleData.emails.length; i++) {
        await saveEmail(
          SampleData.emails[i],
          usedAt: SampleData.emails.length - i,
        );
      }
    }
  }

  Future<void> _migrateLegacyAndroidDatabase(Database target) async {
    if (kIsWeb || defaultTargetPlatform != TargetPlatform.android) return;
    final marker = await target.query(
      'app_meta',
      where: 'key = ?',
      whereArgs: ['legacy_room_migrated'],
      limit: 1,
    );
    if (marker.isNotEmpty) return;

    final legacyPath = p.join(
      await getDatabasesPath(),
      'maketicket_logistics.db',
    );
    if (!await databaseExists(legacyPath)) {
      await _markLegacyMigrationComplete(target);
      return;
    }

    final legacy = await openDatabase(legacyPath, readOnly: true);
    try {
      final tables = (await legacy.rawQuery(
        "SELECT name FROM sqlite_master WHERE type = 'table'",
      ))
          .map((row) => row['name']! as String)
          .toSet();
      if (!tables.contains('inventory_items') &&
          !tables.contains('manifests')) {
        await _markLegacyMigrationComplete(target);
        return;
      }

      final inventoryRows = tables.contains('inventory_items')
          ? await legacy.query('inventory_items')
          : <Map<String, Object?>>[];
      final jornadaRows = tables.contains('jornadas')
          ? await legacy.query('jornadas')
          : <Map<String, Object?>>[];
      final manifestRows = tables.contains('manifests')
          ? await legacy.query('manifests')
          : <Map<String, Object?>>[];
      final emailRows = tables.contains('email_history')
          ? await legacy.query('email_history')
          : <Map<String, Object?>>[];
      final pendingRows = tables.contains('pending_sync_actions')
          ? await legacy.query('pending_sync_actions')
          : <Map<String, Object?>>[];

      final manifests = <LogisticsManifest>[];
      for (final row in manifestRows) {
        final itemRows = tables.contains('manifest_items')
            ? await legacy.query(
                'manifest_items',
                where: 'manifestId = ?',
                whereArgs: [row['id']],
              )
            : <Map<String, Object?>>[];
        final json = Map<String, dynamic>.from(row)
          ..['items'] = itemRows.map(Map<String, dynamic>.from).toList()
          ..['pendingSync'] = _asBool(row['pendingSync']);
        manifests.add(LogisticsManifest.fromJson(json));
      }

      await target.transaction((txn) async {
        final batch = txn.batch();
        for (final row in inventoryRows) {
          final item = InventoryItem.fromJson(Map<String, dynamic>.from(row));
          batch.insert(
            'inventory',
            {'id': item.id, 'payload': jsonEncode(item.toJson())},
            conflictAlgorithm: ConflictAlgorithm.replace,
          );
        }
        for (final row in jornadaRows) {
          final jornada = JornadaOption.fromJson(
            Map<String, dynamic>.from(row),
          );
          batch.insert(
            'jornadas',
            {'id': jornada.id, 'payload': jsonEncode(jornada.toJson())},
            conflictAlgorithm: ConflictAlgorithm.replace,
          );
        }
        for (final manifest in manifests) {
          batch.insert(
            'manifests',
            {'id': manifest.id, 'payload': jsonEncode(manifest.toJson())},
            conflictAlgorithm: ConflictAlgorithm.replace,
          );
        }
        for (final row in emailRows) {
          batch.insert(
            'email_history',
            {
              'email': row['email'],
              'used_at': row['lastUsedAt'] ?? 0,
            },
            conflictAlgorithm: ConflictAlgorithm.replace,
          );
        }
        for (final row in pendingRows) {
          final payload = jsonDecode(row['payloadJson']! as String);
          if (payload is! Map<String, dynamic>) {
            throw const FormatException(
              'La acción local pendiente contiene un payload inválido.',
            );
          }
          batch.insert('pending_actions', {
            'action_type': row['actionType'],
            'target_id': row['targetManifestId'],
            'payload_json': jsonEncode(payload),
          });
        }
        await batch.commit(noResult: true);
        await txn.insert(
          'app_meta',
          {'key': 'legacy_room_migrated', 'value': '1'},
          conflictAlgorithm: ConflictAlgorithm.replace,
        );
      });
    } finally {
      await legacy.close();
    }
  }

  Future<void> _markLegacyMigrationComplete(Database db) async {
    await db.insert(
      'app_meta',
      {'key': 'legacy_room_migrated', 'value': '1'},
      conflictAlgorithm: ConflictAlgorithm.replace,
    );
  }

  bool _asBool(Object? value) => value == true || value == 1;

  Future<int> _count(Database db, String table) async {
    final result = await db.rawQuery('SELECT COUNT(*) AS count FROM $table');
    return Sqflite.firstIntValue(result) ?? 0;
  }

  Future<List<InventoryItem>> getInventory() async {
    final db = await database;
    final rows = await db.query('inventory');
    return rows
        .map((row) => InventoryItem.fromJson(
            jsonDecode(row['payload']! as String) as Map<String, dynamic>))
        .toList();
  }

  Future<void> upsertInventory(Iterable<InventoryItem> items) async {
    final db = await database;
    final batch = db.batch();
    for (final item in items) {
      batch.insert(
        'inventory',
        {'id': item.id, 'payload': jsonEncode(item.toJson())},
        conflictAlgorithm: ConflictAlgorithm.replace,
      );
    }
    await batch.commit(noResult: true);
  }

  Future<InventoryItem?> findInventoryByCode(String code) async {
    final normalized = code.trim().toLowerCase();
    if (normalized.isEmpty) return null;
    final items = await getInventory();
    for (final item in items) {
      if (item.serial.toLowerCase() == normalized ||
          item.idSerial.toLowerCase() == normalized ||
          item.id.toLowerCase() == normalized) {
        return item;
      }
    }
    return null;
  }

  Future<List<InventoryItem>> searchInventory(
      String query, TipoItem? type) async {
    final normalized = query.trim().toLowerCase();
    final items = await getInventory();
    return items.where((item) {
      final matchesType = type == null || item.tipo == type;
      final matchesQuery = normalized.isEmpty ||
          item.idSerial.toLowerCase().contains(normalized) ||
          item.serial.toLowerCase().contains(normalized) ||
          item.descripcion.toLowerCase().contains(normalized) ||
          item.material.toLowerCase().contains(normalized) ||
          item.id.toLowerCase().contains(normalized);
      return matchesType && matchesQuery;
    }).toList();
  }

  Future<void> saveManifest(LogisticsManifest manifest) async {
    final db = await database;
    await db.insert(
      'manifests',
      {'id': manifest.id, 'payload': jsonEncode(manifest.toJson())},
      conflictAlgorithm: ConflictAlgorithm.replace,
    );
  }

  Future<List<LogisticsManifest>> getManifests() async {
    final db = await database;
    final rows = await db.query('manifests');
    final manifests = rows
        .map((row) => LogisticsManifest.fromJson(
            jsonDecode(row['payload']! as String) as Map<String, dynamic>))
        .toList();
    manifests.sort((a, b) => b.numeroManifiesto.compareTo(a.numeroManifiesto));
    return manifests;
  }

  Future<LogisticsManifest?> getManifest(String id) async {
    final db = await database;
    final rows = await db.query(
      'manifests',
      where: 'id = ?',
      whereArgs: [id],
      limit: 1,
    );
    if (rows.isEmpty) return null;
    return LogisticsManifest.fromJson(
      jsonDecode(rows.first['payload']! as String) as Map<String, dynamic>,
    );
  }

  Future<void> deleteManifest(String id) async {
    final db = await database;
    await db.delete('manifests', where: 'id = ?', whereArgs: [id]);
  }

  Future<void> deleteSyncedManifests() async {
    final db = await database;
    final manifests = await getManifests();
    final batch = db.batch();
    for (final manifest in manifests.where((item) => !item.pendingSync)) {
      batch.delete('manifests', where: 'id = ?', whereArgs: [manifest.id]);
    }
    await batch.commit(noResult: true);
  }

  Future<void> upsertJornadas(Iterable<JornadaOption> jornadas) async {
    final db = await database;
    final batch = db.batch();
    for (final jornada in jornadas) {
      batch.insert(
        'jornadas',
        {'id': jornada.id, 'payload': jsonEncode(jornada.toJson())},
        conflictAlgorithm: ConflictAlgorithm.replace,
      );
    }
    await batch.commit(noResult: true);
  }

  Future<List<JornadaOption>> getJornadas() async {
    final db = await database;
    final rows = await db.query('jornadas');
    return rows
        .map((row) => JornadaOption.fromJson(
            jsonDecode(row['payload']! as String) as Map<String, dynamic>))
        .toList();
  }

  Future<void> deleteJornada(String id) async {
    final db = await database;
    await db.delete('jornadas', where: 'id = ?', whereArgs: [id]);
  }

  Future<void> saveEmail(String email, {int? usedAt}) async {
    final db = await database;
    await db.insert(
      'email_history',
      {
        'email': email,
        'used_at': usedAt ?? DateTime.now().millisecondsSinceEpoch
      },
      conflictAlgorithm: ConflictAlgorithm.replace,
    );
  }

  Future<List<String>> getEmailHistory() async {
    final db = await database;
    final rows = await db.query('email_history', orderBy: 'used_at DESC');
    return rows.map((row) => row['email']! as String).toList();
  }

  Future<int> pendingCount() async {
    final db = await database;
    return _count(db, 'pending_actions');
  }

  Future<List<Map<String, Object?>>> getPendingActions() async {
    final db = await database;
    return db.query('pending_actions', orderBy: 'id ASC');
  }

  Future<void> addPendingAction({
    required String actionType,
    required String targetId,
    required Map<String, dynamic> payload,
  }) async {
    final db = await database;
    await db.insert('pending_actions', {
      'action_type': actionType,
      'target_id': targetId,
      'payload_json': jsonEncode(payload),
    });
  }

  Future<void> deletePendingAction(int id) async {
    final db = await database;
    await db.delete('pending_actions', where: 'id = ?', whereArgs: [id]);
  }

  Future<void> resetSampleData() async {
    final db = await database;
    await db.transaction((txn) async {
      await txn.delete('pending_actions');
      await txn.delete('manifests');
      await txn.delete('inventory');
      await txn.delete('jornadas');
    });
    await upsertInventory(SampleData.inventory);
    await upsertJornadas(SampleData.jornadas);
    for (final manifest in SampleData.manifests) {
      await saveManifest(manifest);
    }
    for (var i = 0; i < SampleData.emails.length; i++) {
      await saveEmail(
        SampleData.emails[i],
        usedAt: SampleData.emails.length - i,
      );
    }
  }
}
