import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:qr_flutter/qr_flutter.dart';

import '../domain/models.dart';
import '../state/app_controller.dart';
import 'entry_screen.dart';
import 'exit_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tabIndex = 0;
  String _inventoryQuery = '';
  TipoItem? _inventoryType;

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    return Scaffold(
      appBar: AppBar(
        title: const Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('MakeLogistcs', style: TextStyle(fontWeight: FontWeight.w700)),
            Text(
              'Gestión de inventario y manifiestos',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.normal),
            ),
          ],
        ),
        actions: [
          Tooltip(
            message:
                controller.isDemoMode ? 'Modo de prueba local' : 'API real',
            child: Row(
              children: [
                const Icon(Icons.cloud_outlined, size: 19),
                Switch(
                  value: controller.isDemoMode,
                  onChanged: controller.setDemoMode,
                  activeColor: Theme.of(context).colorScheme.primary,
                ),
              ],
            ),
          ),
          if (controller.pendingSyncCount > 0)
            IconButton(
              tooltip: 'Sincronizar pendientes',
              onPressed: controller.syncPending,
              icon: Badge(
                label: Text('${controller.pendingSyncCount}'),
                child: const Icon(Icons.cloud_sync_outlined),
              ),
            ),
          PopupMenuButton<String>(
            tooltip: 'Más opciones',
            onSelected: (value) async {
              if (value == 'refresh') {
                await controller.refresh();
              } else if (value == 'reset') {
                final confirmed = await showDialog<bool>(
                      context: context,
                      builder: (context) => AlertDialog(
                        title: const Text('Restablecer datos de ejemplo'),
                        content: const Text(
                          'Se reemplazarán los datos locales y se eliminarán las acciones pendientes.',
                        ),
                        actions: [
                          TextButton(
                            onPressed: () => Navigator.pop(context, false),
                            child: const Text('Cancelar'),
                          ),
                          FilledButton(
                            onPressed: () => Navigator.pop(context, true),
                            child: const Text('Restablecer'),
                          ),
                        ],
                      ),
                    ) ??
                    false;
                if (confirmed && context.mounted) {
                  await controller.resetSampleData();
                }
              }
            },
            itemBuilder: (context) => const [
              PopupMenuItem(
                value: 'refresh',
                child: ListTile(
                  leading: Icon(Icons.refresh),
                  title: Text('Actualizar'),
                  contentPadding: EdgeInsets.zero,
                ),
              ),
              PopupMenuItem(
                value: 'reset',
                child: ListTile(
                  leading: Icon(Icons.restart_alt),
                  title: Text('Restablecer datos de ejemplo'),
                  contentPadding: EdgeInsets.zero,
                ),
              ),
            ],
          ),
        ],
      ),
      body: Column(
        children: [
          if (controller.isLoading) const LinearProgressIndicator(),
          if (controller.bannerMessage?.isNotEmpty == true)
            MaterialBanner(
              content: Text(controller.bannerMessage!),
              leading: const Icon(Icons.info_outline),
              actions: [
                TextButton(
                  onPressed: controller.dismissBanner,
                  child: const Text('Cerrar'),
                ),
              ],
            ),
          Expanded(
            child: IndexedStack(
              index: _tabIndex,
              children: [
                _buildManifestTab(controller),
                _buildInventoryTab(controller),
                _buildJornadasTab(controller),
              ],
            ),
          ),
        ],
      ),
      floatingActionButton: _tabIndex == 0
          ? FloatingActionButton.extended(
              onPressed: () => Navigator.of(context).push(
                MaterialPageRoute<void>(
                  builder: (_) => const ExitScreen(),
                ),
              ),
              icon: const Icon(Icons.add),
              label: const Text('Nueva salida'),
            )
          : null,
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tabIndex,
        onDestinationSelected: (index) => setState(() => _tabIndex = index),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.assignment_outlined),
            selectedIcon: Icon(Icons.assignment),
            label: 'Manifiestos',
          ),
          NavigationDestination(
            icon: Icon(Icons.inventory_2_outlined),
            selectedIcon: Icon(Icons.inventory_2),
            label: 'Inventario',
          ),
          NavigationDestination(
            icon: Icon(Icons.event_note_outlined),
            selectedIcon: Icon(Icons.event_note),
            label: 'Jornadas',
          ),
        ],
      ),
    );
  }

  Widget _buildManifestTab(AppController controller) {
    final manifests = controller.filteredManifests;
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
          child: Column(
            children: [
              TextField(
                onChanged: controller.setSearchQuery,
                decoration: const InputDecoration(
                  prefixIcon: Icon(Icons.search),
                  hintText: 'Buscar por evento, manifiesto o responsable',
                ),
              ),
              const SizedBox(height: 10),
              _buildFilterRow(
                label: 'Estado',
                choices: const ['Todos', 'Abierto', 'Cerrado'],
                selected: controller.statusFilter,
                onSelected: controller.setStatusFilter,
              ),
              const SizedBox(height: 6),
              _buildFilterRow(
                label: 'Tipo',
                choices: const ['Todos', 'Externa', 'Interna'],
                selected: controller.typeFilter,
                onSelected: controller.setTypeFilter,
              ),
            ],
          ),
        ),
        if (controller.pendingSyncCount > 0)
          Card(
            color: Theme.of(context).colorScheme.tertiaryContainer,
            margin: const EdgeInsets.fromLTRB(16, 0, 16, 8),
            child: ListTile(
              leading: const Icon(Icons.cloud_off_outlined),
              title: Text(
                '${controller.pendingSyncCount} acción(es) offline pendiente(s)',
              ),
              trailing: TextButton(
                onPressed: controller.syncPending,
                child: const Text('Sincronizar'),
              ),
            ),
          ),
        Expanded(
          child: manifests.isEmpty
              ? const _EmptyState(
                  icon: Icons.assignment_outlined,
                  message: 'No hay manifiestos que coincidan.',
                )
              : ListView.builder(
                  padding: const EdgeInsets.fromLTRB(16, 4, 16, 90),
                  itemCount: manifests.length,
                  itemBuilder: (context, index) {
                    final manifest = manifests[index];
                    return _ManifestCard(
                      manifest: manifest,
                      onTap: () => _openManifest(manifest),
                    );
                  },
                ),
        ),
      ],
    );
  }

  Widget _buildFilterRow({
    required String label,
    required List<String> choices,
    required String selected,
    required ValueChanged<String> onSelected,
  }) =>
      SingleChildScrollView(
        scrollDirection: Axis.horizontal,
        child: Row(
          children: [
            Text('$label: '),
            for (final choice in choices)
              Padding(
                padding: const EdgeInsets.only(right: 6),
                child: ChoiceChip(
                  label: Text(choice),
                  selected: selected == choice,
                  onSelected: (_) => onSelected(choice),
                ),
              ),
          ],
        ),
      );

  Widget _buildInventoryTab(AppController controller) {
    final query = _inventoryQuery.trim().toLowerCase();
    final items = controller.inventory.where((item) {
      final matchesType = _inventoryType == null || item.tipo == _inventoryType;
      final matchesQuery = query.isEmpty ||
          item.serial.toLowerCase().contains(query) ||
          item.idSerial.toLowerCase().contains(query) ||
          item.descripcion.toLowerCase().contains(query) ||
          item.material.toLowerCase().contains(query);
      return matchesType && matchesQuery;
    }).toList();
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
          child: Column(
            children: [
              Row(
                children: [
                  Expanded(
                    child: TextField(
                      onChanged: (value) =>
                          setState(() => _inventoryQuery = value),
                      decoration: const InputDecoration(
                        prefixIcon: Icon(Icons.search),
                        hintText: 'Buscar equipo, serial o código',
                      ),
                    ),
                  ),
                  const SizedBox(width: 8),
                  IconButton.filledTonal(
                    tooltip: 'Agregar artículo',
                    onPressed: () => showDialog<void>(
                      context: context,
                      builder: (_) => const _AddInventoryDialog(),
                    ),
                    icon: const Icon(Icons.add),
                  ),
                ],
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                children: [
                  FilterChip(
                    label: const Text('Todos'),
                    selected: _inventoryType == null,
                    onSelected: (_) => setState(() => _inventoryType = null),
                  ),
                  for (final type in TipoItem.values)
                    FilterChip(
                      label: Text(type.apiValue),
                      selected: _inventoryType == type,
                      onSelected: (_) => setState(() => _inventoryType = type),
                    ),
                ],
              ),
            ],
          ),
        ),
        Expanded(
          child: items.isEmpty
              ? const _EmptyState(
                  icon: Icons.inventory_2_outlined,
                  message: 'No hay artículos en el inventario.',
                )
              : ListView.builder(
                  padding: const EdgeInsets.fromLTRB(12, 4, 12, 16),
                  itemCount: items.length,
                  itemBuilder: (context, index) => _InventoryCard(
                    item: items[index],
                    onTap: () => _showQr(items[index]),
                  ),
                ),
        ),
      ],
    );
  }

  Widget _buildJornadasTab(AppController controller) => Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
            child: Row(
              children: [
                const Expanded(
                  child: Text(
                    'Jornadas disponibles',
                    style: TextStyle(fontSize: 18, fontWeight: FontWeight.w600),
                  ),
                ),
                FilledButton.icon(
                  onPressed: () => showDialog<void>(
                    context: context,
                    builder: (_) => const _AddJornadaDialog(),
                  ),
                  icon: const Icon(Icons.add),
                  label: const Text('Agregar'),
                ),
              ],
            ),
          ),
          Expanded(
            child: controller.jornadas.isEmpty
                ? const _EmptyState(
                    icon: Icons.event_busy_outlined,
                    message: 'No hay jornadas registradas.',
                  )
                : ListView(
                    padding: const EdgeInsets.fromLTRB(16, 4, 16, 16),
                    children: [
                      for (final jornada in controller.jornadas)
                        Card(
                          child: ListTile(
                            leading: const CircleAvatar(
                              child: Icon(Icons.schedule),
                            ),
                            title: Text(jornada.nombre),
                            subtitle: Text(
                              '${jornada.tipo.apiValue} · ${jornada.fecha}'
                              '${jornada.ubicacion.isEmpty ? '' : ' · ${jornada.ubicacion}'}',
                            ),
                            trailing: IconButton(
                              tooltip: 'Eliminar jornada local',
                              icon: const Icon(Icons.delete_outline),
                              onPressed: () =>
                                  controller.deleteJornada(jornada.id),
                            ),
                          ),
                        ),
                    ],
                  ),
          ),
        ],
      );

  Future<void> _openManifest(LogisticsManifest manifest) async {
    if (manifest.estado == EstadoManifiesto.abierto) {
      await Navigator.of(context).push(
        MaterialPageRoute<void>(
          builder: (_) => EntryScreen(manifestId: manifest.id),
        ),
      );
      return;
    }
    if (!mounted) return;
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(manifest.numeroManifiesto),
        content: SizedBox(
          width: 480,
          child: SingleChildScrollView(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(manifest.nombreEvento,
                    style: const TextStyle(fontWeight: FontWeight.w600)),
                const SizedBox(height: 8),
                Text('Responsable: ${manifest.responsableNombre}'),
                Text('Correo: ${manifest.responsableEmail}'),
                Text('Salida: ${manifest.fechaSalida}'),
                if (manifest.fechaCierre != null)
                  Text('Cierre: ${manifest.fechaCierre}'),
                const Divider(),
                for (final item in manifest.items)
                  ListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    title: Text(item.descripcion),
                    subtitle: Text('${item.serial} · ${item.tipo.apiValue}'),
                    trailing:
                        Text('${item.cantidadDevuelta}/${item.cantidadSalida}'),
                  ),
              ],
            ),
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cerrar'),
          ),
        ],
      ),
    );
  }

  Future<void> _showQr(InventoryItem item) async {
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(item.descripcion),
        content: SizedBox(
          width: 260,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              QrImageView(
                data: item.qrLookupCode,
                size: 210,
                backgroundColor: Colors.white,
              ),
              const SizedBox(height: 12),
              SelectableText(item.qrLookupCode),
              Text('ID interno: ${item.id}'),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Listo'),
          ),
        ],
      ),
    );
  }
}

class _ManifestCard extends StatelessWidget {
  const _ManifestCard({required this.manifest, required this.onTap});

  final LogisticsManifest manifest;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isOpen = manifest.estado == EstadoManifiesto.abierto;
    return Card(
      clipBehavior: Clip.antiAlias,
      child: ListTile(
        onTap: onTap,
        leading: CircleAvatar(
          backgroundColor: isOpen
              ? Theme.of(context).colorScheme.tertiaryContainer
              : Theme.of(context).colorScheme.primaryContainer,
          child: Icon(isOpen ? Icons.local_shipping_outlined : Icons.task_alt),
        ),
        title: Row(
          children: [
            Expanded(
              child: Text(
                manifest.numeroManifiesto,
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
            ),
            if (manifest.pendingSync)
              const Tooltip(
                message: 'Pendiente de sincronización',
                child: Icon(Icons.cloud_off, size: 18),
              ),
          ],
        ),
        subtitle: Padding(
          padding: const EdgeInsets.only(top: 4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(manifest.nombreEvento,
                  maxLines: 1, overflow: TextOverflow.ellipsis),
              Text(
                '${manifest.responsableNombre} · ${manifest.fechaSalida}',
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
              Text(
                '${manifest.reutilizablesCount} equipos · ${manifest.consumiblesCount} consumibles · ${manifest.estado.apiValue}',
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
            ],
          ),
        ),
        trailing: const Icon(Icons.chevron_right),
        isThreeLine: true,
      ),
    );
  }
}

class _InventoryCard extends StatelessWidget {
  const _InventoryCard({required this.item, required this.onTap});

  final InventoryItem item;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Card(
        child: ListTile(
          onTap: onTap,
          leading: SizedBox(
            width: 68,
            height: 68,
            child: QrImageView(
              data: item.qrLookupCode,
              backgroundColor: Colors.white,
              padding: const EdgeInsets.all(4),
            ),
          ),
          title: Text(item.descripcion,
              maxLines: 2, overflow: TextOverflow.ellipsis),
          subtitle: Text(
            '${item.serial} · ID ${item.id} · ${item.tipo.apiValue}\n'
            '${item.estatus.apiValue}${item.tipo == TipoItem.consumible ? ' · Stock ${item.stockDisponible} ${item.unidadMedida}' : ''}',
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
          ),
          trailing: const Icon(Icons.qr_code_2),
          isThreeLine: true,
        ),
      );
}

class _EmptyState extends StatelessWidget {
  const _EmptyState({required this.icon, required this.message});

  final IconData icon;
  final String message;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(28),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon,
                  size: 48, color: Theme.of(context).colorScheme.outline),
              const SizedBox(height: 12),
              Text(message, textAlign: TextAlign.center),
            ],
          ),
        ),
      );
}

class _AddInventoryDialog extends StatefulWidget {
  const _AddInventoryDialog();

  @override
  State<_AddInventoryDialog> createState() => _AddInventoryDialogState();
}

class _AddInventoryDialogState extends State<_AddInventoryDialog> {
  final _serial = TextEditingController();
  final _description = TextEditingController();
  final _material = TextEditingController(text: 'equipo');
  final _stock = TextEditingController(text: '1');
  TipoItem _type = TipoItem.reutilizable;
  bool _saving = false;

  @override
  void dispose() {
    _serial.dispose();
    _description.dispose();
    _material.dispose();
    _stock.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: const Text('Agregar artículo al inventario local'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: _serial,
                decoration:
                    const InputDecoration(labelText: 'Serial / código QR'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _description,
                decoration: const InputDecoration(labelText: 'Descripción'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _material,
                decoration: const InputDecoration(labelText: 'Material'),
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
        ),
        actions: [
          TextButton(
            onPressed: _saving ? null : () => Navigator.pop(context),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: _saving
                ? const SizedBox.square(
                    dimension: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Text('Guardar'),
          ),
        ],
      );

  Future<void> _save() async {
    if (_serial.text.trim().isEmpty || _description.text.trim().isEmpty) return;
    setState(() => _saving = true);
    await context.read<AppController>().addInventoryItem(
          serial: _serial.text,
          description: _description.text,
          material: _material.text,
          type: _type,
          stock: int.tryParse(_stock.text) ?? 1,
        );
    if (mounted) Navigator.pop(context);
  }
}

class _AddJornadaDialog extends StatefulWidget {
  const _AddJornadaDialog();

  @override
  State<_AddJornadaDialog> createState() => _AddJornadaDialogState();
}

class _AddJornadaDialogState extends State<_AddJornadaDialog> {
  final _name = TextEditingController();
  final _schedule = TextEditingController();
  final _location = TextEditingController();
  TipoJornada _type = TipoJornada.externa;

  @override
  void dispose() {
    _name.dispose();
    _schedule.dispose();
    _location.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: const Text('Agregar jornada local'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: _name,
                decoration: const InputDecoration(labelText: 'Nombre'),
                onChanged: (_) => setState(() {}),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<TipoJornada>(
                value: _type,
                decoration: const InputDecoration(labelText: 'Tipo'),
                items: TipoJornada.values
                    .map((type) => DropdownMenuItem(
                          value: type,
                          child: Text(type.apiValue),
                        ))
                    .toList(),
                onChanged: (value) {
                  if (value != null) setState(() => _type = value);
                },
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _schedule,
                decoration: const InputDecoration(labelText: 'Horario / fecha'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _location,
                decoration: const InputDecoration(labelText: 'Ubicación'),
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
            onPressed: _name.text.trim().isEmpty
                ? null
                : () async {
                    await context.read<AppController>().addJornada(
                          nombre: _name.text,
                          tipo: _type,
                          fecha: _schedule.text,
                          ubicacion: _location.text,
                        );
                    if (context.mounted) Navigator.pop(context);
                  },
            child: const Text('Guardar'),
          ),
        ],
      );
}
