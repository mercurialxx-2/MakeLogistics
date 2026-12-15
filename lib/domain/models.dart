enum TipoJornada {
  interna('Interna'),
  externa('Externa');

  const TipoJornada(this.apiValue);
  final String apiValue;

  static TipoJornada fromApi(Object? value) => TipoJornada.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => TipoJornada.externa,
      );
}

enum EstadoManifiesto {
  abierto('Abierto'),
  cerrado('Cerrado');

  const EstadoManifiesto(this.apiValue);
  final String apiValue;

  static EstadoManifiesto fromApi(Object? value) =>
      EstadoManifiesto.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => EstadoManifiesto.abierto,
      );
}

enum TipoItem {
  reutilizable('Reutilizable'),
  consumible('Consumible');

  const TipoItem(this.apiValue);
  final String apiValue;

  static TipoItem fromApi(Object? value) => TipoItem.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => TipoItem.reutilizable,
      );
}

enum EstatusEquipo {
  operativo('Operativo'),
  enEvento('En Evento'),
  danado('Dañado'),
  mantenimiento('Mantenimiento');

  const EstatusEquipo(this.apiValue);
  final String apiValue;

  static EstatusEquipo fromApi(Object? value) =>
      EstatusEquipo.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => EstatusEquipo.operativo,
      );
}

enum EstadoRetorno {
  pendiente('Pendiente'),
  devuelto('Devuelto');

  const EstadoRetorno(this.apiValue);
  final String apiValue;

  static EstadoRetorno fromApi(Object? value) =>
      EstadoRetorno.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => EstadoRetorno.pendiente,
      );
}

enum CondicionRetorno {
  operativo('Operativo'),
  danado('Dañado');

  const CondicionRetorno(this.apiValue);
  final String apiValue;

  static CondicionRetorno fromApi(Object? value) =>
      CondicionRetorno.values.firstWhere(
        (item) => item.apiValue.toLowerCase() == '$value'.toLowerCase(),
        orElse: () => CondicionRetorno.operativo,
      );
}

class InventoryItem {
  const InventoryItem({
    required this.id,
    required this.idSerial,
    required this.material,
    required this.serial,
    required this.descripcion,
    required this.tipo,
    required this.estatus,
    this.stockDisponible = 1,
    this.unidadMedida = 'uds',
  });

  final String id;
  final String idSerial;
  final String material;
  final String serial;
  final String descripcion;
  final TipoItem tipo;
  final EstatusEquipo estatus;
  final int stockDisponible;
  final String unidadMedida;

  String get qrLookupCode =>
      serial.isNotEmpty ? serial : (idSerial.isNotEmpty ? idSerial : id);

  factory InventoryItem.fromJson(Map<String, dynamic> json) => InventoryItem(
        id: '${json['id'] ?? ''}',
        idSerial: '${json['idSerial'] ?? ''}',
        material: '${json['material'] ?? ''}',
        serial: '${json['serial'] ?? ''}',
        descripcion: '${json['descripcion'] ?? ''}',
        tipo: TipoItem.fromApi(json['tipo']),
        estatus: EstatusEquipo.fromApi(json['estatus']),
        stockDisponible: _asInt(json['stockDisponible'], fallback: 1),
        unidadMedida: '${json['unidadMedida'] ?? 'uds'}',
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'idSerial': idSerial,
        'material': material,
        'serial': serial,
        'descripcion': descripcion,
        'tipo': tipo.apiValue,
        'estatus': estatus.apiValue,
        'stockDisponible': stockDisponible,
        'unidadMedida': unidadMedida,
      };

  InventoryItem copyWith({
    String? id,
    String? idSerial,
    String? material,
    String? serial,
    String? descripcion,
    TipoItem? tipo,
    EstatusEquipo? estatus,
    int? stockDisponible,
    String? unidadMedida,
  }) =>
      InventoryItem(
        id: id ?? this.id,
        idSerial: idSerial ?? this.idSerial,
        material: material ?? this.material,
        serial: serial ?? this.serial,
        descripcion: descripcion ?? this.descripcion,
        tipo: tipo ?? this.tipo,
        estatus: estatus ?? this.estatus,
        stockDisponible: stockDisponible ?? this.stockDisponible,
        unidadMedida: unidadMedida ?? this.unidadMedida,
      );
}

class ManifestItem {
  const ManifestItem({
    required this.itemId,
    required this.idSerial,
    required this.material,
    required this.serial,
    required this.descripcion,
    required this.tipo,
    this.cantidadSalida = 1,
    this.cantidadDevuelta = 0,
    this.estadoRetorno = EstadoRetorno.pendiente,
    this.condicionRetorno = CondicionRetorno.operativo,
    this.notaRetorno = '',
  });

  final String itemId;
  final String idSerial;
  final String material;
  final String serial;
  final String descripcion;
  final TipoItem tipo;
  final int cantidadSalida;
  final int cantidadDevuelta;
  final EstadoRetorno estadoRetorno;
  final CondicionRetorno condicionRetorno;
  final String notaRetorno;

  bool matchesCode(String code) {
    final normalized = code.trim().toLowerCase();
    return normalized == serial.toLowerCase() ||
        normalized == idSerial.toLowerCase() ||
        normalized == itemId.toLowerCase();
  }

  factory ManifestItem.fromJson(Map<String, dynamic> json) => ManifestItem(
        itemId: '${json['itemId'] ?? ''}',
        idSerial: '${json['idSerial'] ?? ''}',
        material: '${json['material'] ?? ''}',
        serial: '${json['serial'] ?? ''}',
        descripcion: '${json['descripcion'] ?? ''}',
        tipo: TipoItem.fromApi(json['tipo']),
        cantidadSalida: _asInt(json['cantidadSalida'], fallback: 1),
        cantidadDevuelta: _asInt(json['cantidadDevuelta']),
        estadoRetorno: EstadoRetorno.fromApi(json['estadoRetorno']),
        condicionRetorno: CondicionRetorno.fromApi(json['condicionRetorno']),
        notaRetorno: '${json['notaRetorno'] ?? ''}',
      );

  Map<String, dynamic> toJson() => {
        'itemId': itemId,
        'idSerial': idSerial,
        'material': material,
        'serial': serial,
        'descripcion': descripcion,
        'tipo': tipo.apiValue,
        'cantidadSalida': cantidadSalida,
        'cantidadDevuelta': cantidadDevuelta,
        'estadoRetorno': estadoRetorno.apiValue,
        'condicionRetorno': condicionRetorno.apiValue,
        'notaRetorno': notaRetorno,
      };

  ManifestItem copyWith({
    int? cantidadDevuelta,
    EstadoRetorno? estadoRetorno,
    CondicionRetorno? condicionRetorno,
    String? notaRetorno,
  }) =>
      ManifestItem(
        itemId: itemId,
        idSerial: idSerial,
        material: material,
        serial: serial,
        descripcion: descripcion,
        tipo: tipo,
        cantidadSalida: cantidadSalida,
        cantidadDevuelta: cantidadDevuelta ?? this.cantidadDevuelta,
        estadoRetorno: estadoRetorno ?? this.estadoRetorno,
        condicionRetorno: condicionRetorno ?? this.condicionRetorno,
        notaRetorno: notaRetorno ?? this.notaRetorno,
      );
}

class LogisticsManifest {
  const LogisticsManifest({
    required this.id,
    required this.numeroManifiesto,
    required this.tipo,
    required this.nombreEvento,
    required this.fechaSalida,
    required this.responsableNombre,
    required this.responsableEmail,
    required this.estado,
    required this.reutilizablesCount,
    required this.consumiblesCount,
    this.jornadaOpcional,
    this.fechaCierre,
    this.observaciones = '',
    this.items = const [],
    this.pendingSync = false,
  });

  final String id;
  final String numeroManifiesto;
  final TipoJornada tipo;
  final String? jornadaOpcional;
  final String nombreEvento;
  final String fechaSalida;
  final String? fechaCierre;
  final String responsableNombre;
  final String responsableEmail;
  final String observaciones;
  final EstadoManifiesto estado;
  final int reutilizablesCount;
  final int consumiblesCount;
  final List<ManifestItem> items;
  final bool pendingSync;

  factory LogisticsManifest.fromJson(Map<String, dynamic> json) =>
      LogisticsManifest(
        id: '${json['id'] ?? ''}',
        numeroManifiesto: '${json['numeroManifiesto'] ?? json['id'] ?? ''}',
        tipo: TipoJornada.fromApi(json['tipo']),
        jornadaOpcional: json['jornadaOpcional'] as String?,
        nombreEvento: '${json['nombreEvento'] ?? ''}',
        fechaSalida: '${json['fechaSalida'] ?? ''}',
        fechaCierre: json['fechaCierre'] as String?,
        responsableNombre: '${json['responsableNombre'] ?? ''}',
        responsableEmail: '${json['responsableEmail'] ?? ''}',
        observaciones: '${json['observaciones'] ?? ''}',
        estado: EstadoManifiesto.fromApi(json['estado']),
        reutilizablesCount: _asInt(json['reutilizablesCount']),
        consumiblesCount: _asInt(json['consumiblesCount']),
        items: (json['items'] as List<dynamic>? ?? [])
            .whereType<Map<String, dynamic>>()
            .map(ManifestItem.fromJson)
            .toList(),
        pendingSync: json['pendingSync'] == true,
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'numeroManifiesto': numeroManifiesto,
        'tipo': tipo.apiValue,
        'jornadaOpcional': jornadaOpcional,
        'nombreEvento': nombreEvento,
        'fechaSalida': fechaSalida,
        'fechaCierre': fechaCierre,
        'responsableNombre': responsableNombre,
        'responsableEmail': responsableEmail,
        'observaciones': observaciones,
        'estado': estado.apiValue,
        'reutilizablesCount': reutilizablesCount,
        'consumiblesCount': consumiblesCount,
        'items': items.map((item) => item.toJson()).toList(),
        'pendingSync': pendingSync,
      };

  LogisticsManifest copyWith({
    String? id,
    String? numeroManifiesto,
    TipoJornada? tipo,
    String? jornadaOpcional,
    String? nombreEvento,
    String? fechaSalida,
    String? fechaCierre,
    String? responsableNombre,
    String? responsableEmail,
    String? observaciones,
    EstadoManifiesto? estado,
    int? reutilizablesCount,
    int? consumiblesCount,
    List<ManifestItem>? items,
    bool? pendingSync,
  }) =>
      LogisticsManifest(
        id: id ?? this.id,
        numeroManifiesto: numeroManifiesto ?? this.numeroManifiesto,
        tipo: tipo ?? this.tipo,
        jornadaOpcional: jornadaOpcional ?? this.jornadaOpcional,
        nombreEvento: nombreEvento ?? this.nombreEvento,
        fechaSalida: fechaSalida ?? this.fechaSalida,
        fechaCierre: fechaCierre ?? this.fechaCierre,
        responsableNombre: responsableNombre ?? this.responsableNombre,
        responsableEmail: responsableEmail ?? this.responsableEmail,
        observaciones: observaciones ?? this.observaciones,
        estado: estado ?? this.estado,
        reutilizablesCount: reutilizablesCount ?? this.reutilizablesCount,
        consumiblesCount: consumiblesCount ?? this.consumiblesCount,
        items: items ?? this.items,
        pendingSync: pendingSync ?? this.pendingSync,
      );
}

class JornadaOption {
  const JornadaOption({
    required this.id,
    required this.nombre,
    required this.tipo,
    required this.fecha,
    this.ubicacion = '',
  });

  final String id;
  final String nombre;
  final TipoJornada tipo;
  final String fecha;
  final String ubicacion;

  factory JornadaOption.fromJson(Map<String, dynamic> json) => JornadaOption(
        id: '${json['id'] ?? ''}',
        nombre: '${json['nombre'] ?? ''}',
        tipo: TipoJornada.fromApi(json['tipo']),
        fecha: '${json['fecha'] ?? ''}',
        ubicacion: '${json['ubicacion'] ?? ''}',
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'nombre': nombre,
        'tipo': tipo.apiValue,
        'fecha': fecha,
        'ubicacion': ubicacion,
      };
}

int _asInt(Object? value, {int fallback = 0}) =>
    value is int ? value : int.tryParse('$value') ?? fallback;
