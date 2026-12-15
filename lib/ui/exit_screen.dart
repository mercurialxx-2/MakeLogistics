import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';

import '../domain/models.dart';
import '../domain/qr_code_parser.dart';
import '../data/logistics_api.dart';
import '../state/app_controller.dart';
import 'qr_scanner_panel.dart';

class ExitScreen extends StatefulWidget {
  const ExitScreen({super.key});

  @override
  State<ExitScreen> createState() => _ExitScreenState();
}

class _ExitScreenState extends State<ExitScreen> {
  final _event = TextEditingController();
  final _email = TextEditingController();
  final _notes = TextEditingController();
  final _manualCode = TextEditingController();
  final _emailFocus = FocusNode();
  final List<({InventoryItem item, int quantity})> _items = [];
  final Set<String> _shifts = {'Tarde'};
  TipoJornada _type = TipoJornada.externa;
  String? _selectedJornadaId;
  DateTime _date = DateTime.now();
  bool _isSubmitting = false;
  bool _isProcessingScan = false;

  JornadaOption? get _selectedJornada {
    for (final jornada in context.read<AppController>().jornadas) {
      if (jornada.id == _selectedJornadaId) return jornada;
    }
    return null;
  }

  @override
  void initState() {
    super.initState();
    final controller = context.read<AppController>();
    if (controller.emailHistory.isNotEmpty) {
      _email.text = controller.emailHistory.first;
    }
  }

  @override
  void dispose() {
    _event.dispose();
    _email.dispose();
    _notes.dispose();
    _manualCode.dispose();
    _emailFocus.dispose();
    super.dispose();
  }

  String get _shiftLabel {
    final selectedJornada = _selectedJornada;
    if (selectedJornada != null) return selectedJornada.nombre;
    const order = ['Mañana', 'Tarde', 'Noche'];
    final values = order.where(_shifts.contains).toList();
    if (values.length == 1) return values.single;
    if (values.length == 2) return '${values[0]} y ${values[1]}';
    return 'Mañana, Tarde y Noche';
  }

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    return Scaffold(
      appBar: AppBar(
        title: const Text('Nuevo manifiesto de salida'),
        leading: IconButton(
          icon: const Icon(Icons.arrow_back),
          onPressed: () => Navigator.pop(context),
        ),
        actions: [
          TextButton.icon(
            onPressed: () => controller.setDemoMode(!controller.isDemoMode),
            icon: Icon(controller.isDemoMode ? Icons.wifi_off : Icons.cloud),
            label: Text(controller.isDemoMode ? 'Prueba' : 'API real'),
          ),
        ],
      ),
      body: SafeArea(
        child: LayoutBuilder(
          builder: (context, constraints) {
            if (constraints.maxWidth >= 900) {
              return Padding(
                padding: const EdgeInsets.all(16),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Expanded(
                      flex: 5,
                      child: SingleChildScrollView(
                        child: _buildFormColumn(controller),
                      ),
                    ),
                    const SizedBox(width: 16),
                    Expanded(
                      flex: 6,
                      child: _buildItemsPanel(controller, expanded: true),
                    ),
                  ],
                ),
              );
            }
            return ListView(
              padding: const EdgeInsets.all(14),
              children: [
                _buildFormColumn(controller),
                const SizedBox(height: 16),
                _buildItemsPanel(controller),
              ],
            );
          },
        ),
      ),
    );
  }

  Widget _buildFormColumn(AppController controller) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Card(
            clipBehavior: Clip.antiAlias,
            child: Column(
              children: [
                QrScannerPanel(
                  height: 220,
                  onDetected: _processScan,
                ),
                Padding(
                  padding: const EdgeInsets.all(12),
                  child: Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: _manualCode,
                          textInputAction: TextInputAction.search,
                          decoration: const InputDecoration(
                            labelText: 'Ingresar código manualmente',
                            prefixIcon: Icon(Icons.qr_code),
                          ),
                          onSubmitted: (value) {
                            _manualCode.clear();
                            _processScan(value);
                          },
                        ),
                      ),
                      const SizedBox(width: 8),
                      IconButton.filledTonal(
                        tooltip: 'Buscar en inventario',
                        onPressed: _openManualSearch,
                        icon: const Icon(Icons.search),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(
                    'Datos del despacho',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 12),
                  SegmentedButton<TipoJornada>(
                    segments: const [
                      ButtonSegment(
                        value: TipoJornada.externa,
                        label: Text('Externa'),
                        icon: Icon(Icons.event),
                      ),
                      ButtonSegment(
                        value: TipoJornada.interna,
                        label: Text('Interna'),
                        icon: Icon(Icons.business),
                      ),
                    ],
                    selected: {_type},
                    onSelectionChanged: (value) =>
                        setState(() => _type = value.first),
                  ),
                  const SizedBox(height: 12),
                  Text('Franja horaria'),
                  const SizedBox(height: 6),
                  Wrap(
                    spacing: 8,
                    children: [
                      for (final shift in ['Mañana', 'Tarde', 'Noche'])
                        FilterChip(
                          label: Text(shift),
                          selected: _shifts.contains(shift),
                          onSelected: (selected) {
                            setState(() {
                              if (selected) {
                                _shifts.add(shift);
                                _selectedJornadaId = null;
                              } else if (_shifts.length > 1) {
                                _shifts.remove(shift);
                                _selectedJornadaId = null;
                              }
                            });
                          },
                        ),
                    ],
                  ),
                  if (controller.jornadas.isNotEmpty) ...[
                    const SizedBox(height: 8),
                    DropdownButtonFormField<JornadaOption>(
                      value: _selectedJornada,
                      decoration:
                          const InputDecoration(labelText: 'Jornada guardada'),
                      items: [
                        for (final jornada in controller.jornadas)
                          DropdownMenuItem(
                            value: jornada,
                            child: Text(jornada.nombre),
                          ),
                      ],
                      onChanged: (value) {
                        setState(() {
                          _selectedJornadaId = value?.id;
                          if (value != null) {
                            _type = value.tipo;
                            _shifts
                              ..clear()
                              ..addAll(_shiftsFromName(value.nombre));
                          }
                        });
                      },
                    ),
                  ],
                  const SizedBox(height: 12),
                  TextField(
                    controller: _event,
                    textCapitalization: TextCapitalization.sentences,
                    decoration: const InputDecoration(
                      labelText: 'Nombre del evento o actividad *',
                      prefixIcon: Icon(Icons.celebration_outlined),
                    ),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _email,
                    focusNode: _emailFocus,
                    keyboardType: TextInputType.emailAddress,
                    decoration: InputDecoration(
                      labelText: 'Correo del responsable *',
                      prefixIcon: const Icon(Icons.alternate_email),
                      suffixIcon: controller.emailHistory.isEmpty
                          ? null
                          : PopupMenuButton<String>(
                              tooltip: 'Correos recientes',
                              icon: const Icon(Icons.history),
                              onSelected: (email) => setState(() {
                                _email.text = email;
                              }),
                              itemBuilder: (context) => [
                                for (final email in controller.emailHistory)
                                  PopupMenuItem(
                                    value: email,
                                    child: Text(email),
                                  ),
                              ],
                            ),
                      errorText:
                          _email.text.isNotEmpty && !isValidEmail(_email.text)
                              ? 'Correo inválido'
                              : null,
                    ),
                    onChanged: (_) => setState(() {}),
                  ),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    onPressed: _pickDate,
                    icon: const Icon(Icons.calendar_today_outlined),
                    label: Text('Fecha de salida: ${_formatDate(_date)}'),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _notes,
                    minLines: 2,
                    maxLines: 4,
                    decoration: const InputDecoration(
                      labelText: 'Observaciones',
                      alignLabelWithHint: true,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      );

  Widget _buildItemsPanel(AppController controller, {bool expanded = false}) {
    final content = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                'Artículos (${_items.length})',
                style: Theme.of(context).textTheme.titleMedium,
              ),
            ),
            Text(
              '${_items.where((entry) => entry.item.tipo == TipoItem.reutilizable).length} equipos · '
              '${_items.where((entry) => entry.item.tipo == TipoItem.consumible).length} consumibles',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
        const SizedBox(height: 8),
        if (_items.isEmpty)
          const Card(
            child: Padding(
              padding: EdgeInsets.all(20),
              child: Text(
                'Escanea un QR o busca artículos para agregarlos al manifiesto.',
                textAlign: TextAlign.center,
              ),
            ),
          )
        else
          for (final entry in _items)
            Card(
              child: ListTile(
                leading: CircleAvatar(
                  child: Icon(entry.item.tipo == TipoItem.reutilizable
                      ? Icons.devices_other
                      : Icons.inventory_2_outlined),
                ),
                title: Text(entry.item.descripcion),
                subtitle: Text(
                  '${entry.item.serial} · ${entry.item.estatus.apiValue}'
                  '${entry.item.tipo == TipoItem.consumible ? ' · Stock ${entry.item.stockDisponible}' : ''}',
                ),
                trailing: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    if (entry.item.tipo == TipoItem.consumible) ...[
                      IconButton(
                        tooltip: 'Reducir cantidad',
                        onPressed: entry.quantity <= 1
                            ? null
                            : () => _changeQuantity(entry.item.id, -1),
                        icon: const Icon(Icons.remove_circle_outline),
                      ),
                      Text('${entry.quantity}'),
                      IconButton(
                        tooltip: 'Aumentar cantidad',
                        onPressed: entry.quantity >= entry.item.stockDisponible
                            ? null
                            : () => _changeQuantity(entry.item.id, 1),
                        icon: const Icon(Icons.add_circle_outline),
                      ),
                    ],
                    IconButton(
                      tooltip: 'Quitar artículo',
                      onPressed: () => setState(() => _items.removeWhere(
                            (item) => item.item.id == entry.item.id,
                          )),
                      icon: const Icon(Icons.delete_outline),
                    ),
                  ],
                ),
              ),
            ),
        const SizedBox(height: 8),
        FilledButton.icon(
          onPressed: _isSubmitting ? null : () => _submit(controller),
          icon: _isSubmitting
              ? const SizedBox.square(
                  dimension: 18,
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : const Icon(Icons.send_outlined),
          label:
              Text(_isSubmitting ? 'Guardando…' : 'Crear y notificar salida'),
        ),
        const SizedBox(height: 10),
        Text(
          'El responsable recibirá el manifiesto por correo cuando el servicio esté disponible. Si no hay conexión, queda en SQLite para sincronizar.',
          style: Theme.of(context).textTheme.bodySmall,
        ),
      ],
    );
    if (!expanded) return content;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: SingleChildScrollView(child: content),
      ),
    );
  }

  Future<void> _processScan(String rawValue) async {
    if (_isProcessingScan || _isSubmitting) return;
    final code = extractQrCode(rawValue);
    if (code.isEmpty) return;
    setState(() => _isProcessingScan = true);
    try {
      final item = await context.read<AppController>().scanItem(rawValue);
      if (!mounted) return;
      await _addItem(item);
    } on ApiException catch (error) {
      if (!mounted) return;
      if (error.statusCode == null || error.statusCode == 404) {
        await _offerRegisterUnknown(code, error.message);
      } else {
        _showMessage(error.message, error: true);
      }
    } finally {
      if (mounted) setState(() => _isProcessingScan = false);
    }
  }

  Future<void> _addItem(InventoryItem item) async {
    if (item.tipo == TipoItem.reutilizable) {
      if (item.estatus != EstatusEquipo.operativo) {
        _showMessage(
          '${item.descripcion} no está disponible (${item.estatus.apiValue}).',
          error: true,
        );
        return;
      }
      if (_items.any((entry) => entry.item.id == item.id)) {
        _showMessage('${item.descripcion} ya está agregado.', error: true);
        return;
      }
      HapticFeedback.selectionClick();
      setState(() => _items.insert(0, (item: item, quantity: 1)));
      _showMessage('Agregado: ${item.descripcion}');
      return;
    }
    if (item.stockDisponible <= 0) {
      _showMessage('No hay stock disponible de ${item.descripcion}.',
          error: true);
      return;
    }
    final existingEntries = _items.where((entry) => entry.item.id == item.id);
    final existing = existingEntries.isEmpty ? null : existingEntries.first;
    final existingQuantity = existing?.quantity ?? 0;
    final remaining = item.stockDisponible - existingQuantity;
    if (remaining <= 0) {
      _showMessage('Ya agregaste todo el stock de ${item.descripcion}.',
          error: true);
      return;
    }
    final quantity = await _askQuantity(
      title: item.descripcion,
      maxQuantity: remaining,
    );
    if (quantity == null || quantity <= 0 || !mounted) return;
    setState(() {
      final index = _items.indexWhere((entry) => entry.item.id == item.id);
      if (index >= 0) {
        _items[index] =
            (item: item, quantity: _items[index].quantity + quantity);
      } else {
        _items.insert(0, (item: item, quantity: quantity));
      }
    });
    HapticFeedback.selectionClick();
    _showMessage('Consumible agregado: ${item.descripcion} ($quantity).');
  }

  Future<void> _offerRegisterUnknown(String code, String message) async {
    final shouldRegister = await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: const Text('Código no registrado'),
            content: Text(
                '$message\n\n¿Quieres registrar "$code" en el inventario local?'),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Cancelar'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('Registrar'),
              ),
            ],
          ),
        ) ??
        false;
    if (!shouldRegister || !mounted) return;
    final details =
        await showDialog<({String description, TipoItem type, int stock})>(
      context: context,
      builder: (_) => const _RegisterUnknownItemDialog(),
    );
    if (details == null || !mounted) return;
    final item = await context.read<AppController>().addInventoryItem(
          serial: code,
          description: details.description.isEmpty
              ? 'Artículo QR $code'
              : details.description,
          material:
              details.type == TipoItem.reutilizable ? 'equipo' : 'consumible',
          type: details.type,
          stock: details.stock,
        );
    if (mounted) await _addItem(item);
  }

  Future<int?> _askQuantity({
    required String title,
    required int maxQuantity,
  }) async {
    final controller = TextEditingController(text: '1');
    final result = await showDialog<int>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Cantidad: $title'),
        content: TextField(
          controller: controller,
          autofocus: true,
          keyboardType: TextInputType.number,
          decoration: InputDecoration(
            labelText: 'Cantidad',
            helperText: 'Máximo disponible: $maxQuantity',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: () {
              final quantity = int.tryParse(controller.text) ?? 0;
              if (quantity < 1 || quantity > maxQuantity) return;
              Navigator.pop(context, quantity);
            },
            child: const Text('Agregar'),
          ),
        ],
      ),
    );
    controller.dispose();
    return result;
  }

  Future<void> _openManualSearch() async {
    final item = await showDialog<InventoryItem>(
      context: context,
      builder: (_) => const _ManualSearchDialog(),
    );
    if (item != null && mounted) await _addItem(item);
  }

  void _changeQuantity(String itemId, int delta) {
    setState(() {
      final index = _items.indexWhere((entry) => entry.item.id == itemId);
      if (index < 0) return;
      final entry = _items[index];
      final quantity =
          (entry.quantity + delta).clamp(1, entry.item.stockDisponible).toInt();
      _items[index] = (item: entry.item, quantity: quantity);
    });
  }

  Future<void> _pickDate() async {
    final selected = await showDatePicker(
      context: context,
      initialDate: _date,
      firstDate: DateTime(2020),
      lastDate: DateTime(2100),
    );
    if (selected != null) setState(() => _date = selected);
  }

  Future<void> _submit(AppController controller) async {
    if (_event.text.trim().isEmpty) {
      _showMessage('Indica el nombre del evento o actividad.', error: true);
      return;
    }
    if (!isValidEmail(_email.text)) {
      _showMessage('Ingresa un correo válido para el responsable.',
          error: true);
      return;
    }
    if (_items.isEmpty) {
      _showMessage('Agrega al menos un equipo o consumible.', error: true);
      return;
    }
    setState(() => _isSubmitting = true);
    try {
      final result = await controller.submitExit(
        tipoJornada: _type,
        jornada: _shiftLabel,
        nombreEvento: _event.text,
        email: _email.text,
        fechaSalida: _date.toIso8601String().substring(0, 10),
        observaciones: _notes.text,
        items: List.of(_items),
      );
      if (!mounted) return;
      await showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          icon: Icon(
            result.isOffline ? Icons.cloud_off : Icons.check_circle_outline,
            color: Theme.of(context).colorScheme.primary,
          ),
          title: Text(result.manifest.numeroManifiesto),
          content: Text(result.message),
          actions: [
            FilledButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Aceptar'),
            ),
          ],
        ),
      );
      if (mounted) Navigator.pop(context);
    } on ApiException catch (error) {
      _showMessage(error.message, error: true);
    } finally {
      if (mounted) setState(() => _isSubmitting = false);
    }
  }

  void _showMessage(String message, {bool error = false}) {
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(message),
          backgroundColor: error ? Theme.of(context).colorScheme.error : null,
        ),
      );
  }

  List<String> _shiftsFromName(String name) {
    final shifts = <String>[
      if (name.contains('Mañana')) 'Mañana',
      if (name.contains('Tarde')) 'Tarde',
      if (name.contains('Noche')) 'Noche',
    ];
    return shifts.isEmpty ? ['Tarde'] : shifts;
  }

  String _formatDate(DateTime date) =>
      '${date.day.toString().padLeft(2, '0')}/${date.month.toString().padLeft(2, '0')}/${date.year}';
}

class _ManualSearchDialog extends StatefulWidget {
  const _ManualSearchDialog();

  @override
  State<_ManualSearchDialog> createState() => _ManualSearchDialogState();
}

class _ManualSearchDialogState extends State<_ManualSearchDialog> {
  final _query = TextEditingController();
  TipoItem? _type;
  List<InventoryItem> _results = [];
  bool _loading = false;
  String? _error;

  @override
  void dispose() {
    _query.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: const Text('Buscar en inventario'),
        content: SizedBox(
          width: 520,
          height: 420,
          child: Column(
            children: [
              TextField(
                controller: _query,
                autofocus: true,
                decoration: InputDecoration(
                  labelText: 'Serial, código o descripción',
                  suffixIcon: IconButton(
                    onPressed: _search,
                    icon: const Icon(Icons.search),
                  ),
                ),
                onSubmitted: (_) => _search(),
              ),
              const SizedBox(height: 8),
              DropdownButtonFormField<TipoItem?>(
                value: _type,
                decoration:
                    const InputDecoration(labelText: 'Tipo de artículo'),
                items: const [
                  DropdownMenuItem<TipoItem?>(
                      value: null, child: Text('Todos')),
                  DropdownMenuItem(
                    value: TipoItem.reutilizable,
                    child: Text('Reutilizable'),
                  ),
                  DropdownMenuItem(
                    value: TipoItem.consumible,
                    child: Text('Consumible'),
                  ),
                ],
                onChanged: (value) {
                  setState(() => _type = value);
                  _search();
                },
              ),
              if (_loading) const LinearProgressIndicator(),
              if (_error != null)
                Padding(
                  padding: const EdgeInsets.all(8),
                  child: Text(
                    _error!,
                    style:
                        TextStyle(color: Theme.of(context).colorScheme.error),
                  ),
                ),
              Expanded(
                child: ListView.builder(
                  itemCount: _results.length,
                  itemBuilder: (context, index) {
                    final item = _results[index];
                    return ListTile(
                      title: Text(item.descripcion),
                      subtitle:
                          Text('${item.serial} · ${item.estatus.apiValue}'),
                      trailing: const Icon(Icons.add_circle_outline),
                      onTap: () => Navigator.pop(context, item),
                    );
                  },
                ),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cerrar'),
          ),
        ],
      );

  Future<void> _search() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final results =
          await context.read<AppController>().searchItems(_query.text, _type);
      if (mounted) setState(() => _results = results);
    } on ApiException catch (error) {
      if (mounted) setState(() => _error = error.message);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }
}

class _RegisterUnknownItemDialog extends StatefulWidget {
  const _RegisterUnknownItemDialog();

  @override
  State<_RegisterUnknownItemDialog> createState() =>
      _RegisterUnknownItemDialogState();
}

class _RegisterUnknownItemDialogState
    extends State<_RegisterUnknownItemDialog> {
  final _description = TextEditingController();
  final _stock = TextEditingController(text: '1');
  TipoItem _type = TipoItem.reutilizable;

  @override
  void dispose() {
    _description.dispose();
    _stock.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: const Text('Registrar código QR'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: _description,
              decoration: const InputDecoration(labelText: 'Descripción'),
            ),
            const SizedBox(height: 10),
            DropdownButtonFormField<TipoItem>(
              value: _type,
              decoration: const InputDecoration(labelText: 'Tipo'),
              items: TipoItem.values
                  .map((type) => DropdownMenuItem(
                        value: type,
                        child: Text(type.apiValue),
                      ))
                  .toList(),
              onChanged: (value) {
                if (value != null) setState(() => _type = value);
              },
            ),
            if (_type == TipoItem.consumible) ...[
              const SizedBox(height: 10),
              TextField(
                controller: _stock,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Stock inicial'),
              ),
            ],
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(
              context,
              (
                description: _description.text.trim(),
                type: _type,
                stock: int.tryParse(_stock.text) ?? 1,
              ),
            ),
            child: const Text('Registrar'),
          ),
        ],
      );
}
