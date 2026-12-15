import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../data/logistics_api.dart';
import '../domain/models.dart';
import '../state/app_controller.dart';
import 'qr_scanner_panel.dart';

class EntryScreen extends StatefulWidget {
  const EntryScreen({required this.manifestId, super.key});

  final String manifestId;

  @override
  State<EntryScreen> createState() => _EntryScreenState();
}

class _EntryScreenState extends State<EntryScreen> {
  final _notes = TextEditingController();
  LogisticsManifest? _manifest;
  List<ManifestItem> _items = [];
  bool _loading = true;
  bool _submitting = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _notes.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final manifest =
          await context.read<AppController>().loadManifest(widget.manifestId);
      if (!mounted) return;
      setState(() {
        _manifest = manifest;
        _items = List.of(manifest.items);
        _loading = false;
      });
    } on ApiException catch (error) {
      if (!mounted) return;
      setState(() => _loading = false);
      _showMessage(error.message, error: true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final manifest = _manifest;
    final isClosed = manifest?.estado == EstadoManifiesto.cerrado;
    final returnedCount = _items
        .where((item) => item.estadoRetorno == EstadoRetorno.devuelto)
        .length;
    return Scaffold(
      appBar: AppBar(
        title: Text(manifest == null
            ? 'Reingreso de manifiesto'
            : 'Reingreso ${manifest.numeroManifiesto}'),
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : manifest == null
              ? const Center(child: Text('No se pudo cargar el manifiesto.'))
              : SafeArea(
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
                                  child: _buildInfoAndScanner(
                                    manifest,
                                    isClosed: isClosed,
                                  ),
                                ),
                              ),
                              const SizedBox(width: 16),
                              Expanded(
                                flex: 6,
                                child: _buildItemPanel(
                                  manifest,
                                  returnedCount,
                                  isClosed: isClosed,
                                  expanded: true,
                                ),
                              ),
                            ],
                          ),
                        );
                      }
                      return ListView(
                        padding: const EdgeInsets.all(14),
                        children: [
                          _buildInfoAndScanner(manifest, isClosed: isClosed),
                          const SizedBox(height: 14),
                          _buildItemPanel(
                            manifest,
                            returnedCount,
                            isClosed: isClosed,
                          ),
                        ],
                      );
                    },
                  ),
                ),
    );
  }

  Widget _buildInfoAndScanner(
    LogisticsManifest manifest, {
    required bool isClosed,
  }) =>
      Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    manifest.nombreEvento,
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                  const SizedBox(height: 8),
                  Text('Responsable: ${manifest.responsableNombre}'),
                  Text('Correo: ${manifest.responsableEmail}'),
                  Text(
                      'Jornada: ${manifest.jornadaOpcional ?? manifest.tipo.apiValue}'),
                  Text('Fecha de salida: ${manifest.fechaSalida}'),
                  if (manifest.fechaCierre != null)
                    Text('Fecha de cierre: ${manifest.fechaCierre}'),
                  Text('Estado: ${manifest.estado.apiValue}'),
                  if (manifest.observaciones.isNotEmpty) ...[
                    const Divider(),
                    Text(manifest.observaciones),
                  ],
                ],
              ),
            ),
          ),
          if (!isClosed) ...[
            const SizedBox(height: 10),
            Card(
              clipBehavior: Clip.antiAlias,
              child: QrScannerPanel(
                height: 230,
                onDetected: _onScan,
              ),
            ),
          ],
        ],
      );

  Widget _buildItemPanel(
    LogisticsManifest manifest,
    int returnedCount, {
    required bool isClosed,
    bool expanded = false,
  }) {
    final body = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(
          isClosed
              ? 'Artículos del manifiesto'
              : 'Reingresos: $returnedCount/${_items.length}',
          style: Theme.of(context).textTheme.titleMedium,
        ),
        const SizedBox(height: 8),
        for (final item in _items)
          Card(
            child: ListTile(
              onTap: isClosed ? null : () => _editItem(item),
              leading: CircleAvatar(
                backgroundColor: item.estadoRetorno == EstadoRetorno.devuelto
                    ? Theme.of(context).colorScheme.primaryContainer
                    : Theme.of(context).colorScheme.surfaceContainerHighest,
                child: Icon(
                  item.estadoRetorno == EstadoRetorno.devuelto
                      ? Icons.check
                      : item.tipo == TipoItem.reutilizable
                          ? Icons.devices_other
                          : Icons.inventory_2_outlined,
                ),
              ),
              title: Text(item.descripcion),
              subtitle: Text(
                '${item.serial} · ${item.estadoRetorno.apiValue} · '
                '${item.cantidadDevuelta}/${item.cantidadSalida}'
                '${item.condicionRetorno == CondicionRetorno.danado ? ' · Dañado' : ''}',
              ),
              trailing:
                  isClosed ? null : const Icon(Icons.edit_outlined, size: 20),
              isThreeLine: true,
            ),
          ),
        if (!isClosed) ...[
          const SizedBox(height: 8),
          TextField(
            controller: _notes,
            minLines: 2,
            maxLines: 4,
            decoration: const InputDecoration(
              labelText: 'Observaciones del cierre',
              alignLabelWithHint: true,
            ),
          ),
          const SizedBox(height: 10),
          FilledButton.icon(
            onPressed: _submitting ? null : () => _close(manifest),
            icon: _submitting
                ? const SizedBox.square(
                    dimension: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.assignment_turned_in_outlined),
            label: Text(
                _submitting ? 'Guardando…' : 'Cerrar manifiesto y notificar'),
          ),
        ],
      ],
    );
    if (!expanded) return body;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: SingleChildScrollView(child: body),
      ),
    );
  }

  Future<void> _onScan(String raw) async {
    final manifest = _manifest;
    if (manifest == null ||
        manifest.estado == EstadoManifiesto.cerrado ||
        !mounted) {
      return;
    }
    try {
      final parsed = await context.read<AppController>().scanItem(raw);
      final normalized = parsed.qrLookupCode.toLowerCase();
      final index = _items.indexWhere((item) =>
          item.matchesCode(raw) ||
          item.matchesCode(normalized) ||
          item.matchesCode(parsed.id) ||
          item.matchesCode(parsed.idSerial));
      if (index < 0) {
        _showMessage(
          'El código "${parsed.qrLookupCode}" no pertenece a ${manifest.numeroManifiesto}.',
          error: true,
        );
        return;
      }
      final item = _items[index];
      if (item.tipo == TipoItem.consumible) {
        await _editItem(item);
        return;
      }
      setState(() {
        _items[index] = item.copyWith(
          estadoRetorno: EstadoRetorno.devuelto,
          cantidadDevuelta: item.cantidadSalida,
        );
      });
      _showMessage('Reingreso confirmado: ${item.descripcion}.');
    } on ApiException catch (error) {
      _showMessage(error.message, error: true);
    }
  }

  Future<void> _editItem(ManifestItem item) async {
    final updated = await showDialog<ManifestItem>(
      context: context,
      builder: (_) => _ReturnItemDialog(item: item),
    );
    if (updated == null || !mounted) return;
    setState(() {
      final index = _items.indexWhere((entry) => entry.itemId == item.itemId);
      if (index >= 0) _items[index] = updated;
    });
  }

  Future<void> _close(LogisticsManifest manifest) async {
    final confirmed = await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: const Text('Cerrar manifiesto'),
            content: const Text(
              'Se guardará el reingreso y se notificará al responsable cuando el servicio esté disponible.',
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Seguir revisando'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('Cerrar'),
              ),
            ],
          ),
        ) ??
        false;
    if (!confirmed || !mounted) return;
    setState(() => _submitting = true);
    try {
      final result = await context.read<AppController>().submitEntry(
            manifest: manifest,
            items: List.of(_items),
            observacionesCierre: _notes.text,
          );
      if (!mounted) return;
      await showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(Icons.check_circle_outline),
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
      if (mounted) setState(() => _submitting = false);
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
}

class _ReturnItemDialog extends StatefulWidget {
  const _ReturnItemDialog({required this.item});

  final ManifestItem item;

  @override
  State<_ReturnItemDialog> createState() => _ReturnItemDialogState();
}

class _ReturnItemDialogState extends State<_ReturnItemDialog> {
  late bool _returned;
  late CondicionRetorno _condition;
  late int _quantity;
  late final TextEditingController _note;

  @override
  void initState() {
    super.initState();
    _returned = widget.item.estadoRetorno == EstadoRetorno.devuelto;
    _condition = widget.item.condicionRetorno;
    _quantity = widget.item.cantidadDevuelta;
    _note = TextEditingController(text: widget.item.notaRetorno);
  }

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final item = widget.item;
    return AlertDialog(
      title: Text(item.descripcion),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text('${item.serial} · ${item.tipo.apiValue}'),
            const SizedBox(height: 12),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Recibido en almacén'),
              value: _returned,
              onChanged: (value) => setState(() {
                _returned = value;
                if (!value) _quantity = 0;
                if (value && _quantity == 0) _quantity = 1;
              }),
            ),
            if (item.tipo == TipoItem.reutilizable) ...[
              const SizedBox(height: 8),
              DropdownButtonFormField<CondicionRetorno>(
                value: _condition,
                decoration: const InputDecoration(labelText: 'Condición'),
                items: CondicionRetorno.values
                    .map((condition) => DropdownMenuItem(
                          value: condition,
                          child: Text(condition.apiValue),
                        ))
                    .toList(),
                onChanged: (value) {
                  if (value != null) setState(() => _condition = value);
                },
              ),
            ] else ...[
              const SizedBox(height: 8),
              Row(
                children: [
                  const Expanded(child: Text('Unidades devueltas')),
                  IconButton(
                    onPressed: !_returned || _quantity <= 0
                        ? null
                        : () => setState(() => _quantity--),
                    icon: const Icon(Icons.remove_circle_outline),
                  ),
                  Text('$_quantity/${item.cantidadSalida}'),
                  IconButton(
                    onPressed: !_returned || _quantity >= item.cantidadSalida
                        ? null
                        : () => setState(() => _quantity++),
                    icon: const Icon(Icons.add_circle_outline),
                  ),
                ],
              ),
            ],
            const SizedBox(height: 8),
            TextField(
              controller: _note,
              minLines: 2,
              maxLines: 3,
              decoration: const InputDecoration(
                labelText: 'Nota de retorno',
                alignLabelWithHint: true,
              ),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Cancelar'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(
            context,
            item.copyWith(
              estadoRetorno:
                  _returned ? EstadoRetorno.devuelto : EstadoRetorno.pendiente,
              condicionRetorno: _condition,
              cantidadDevuelta: item.tipo == TipoItem.reutilizable
                  ? (_returned ? 1 : 0)
                  : _quantity,
              notaRetorno: _note.text.trim(),
            ),
          ),
          child: const Text('Guardar'),
        ),
      ],
    );
  }
}
