import 'dart:convert';

String extractQrCode(String rawQr) {
  final value = rawQr.trim();
  if (value.isEmpty) return '';

  if (value.startsWith('{') && value.endsWith('}')) {
    try {
      final decoded = jsonDecode(value);
      if (decoded is Map<String, dynamic>) {
        for (final key in const ['serial', 'codigo', 'code', 'id']) {
          final candidate = decoded[key]?.toString().trim() ?? '';
          if (candidate.isNotEmpty) return candidate;
        }
      }
    } on FormatException {
      // Continue parsing as a plain string if the payload is not valid JSON.
    }
  }

  final isUrl = value.startsWith('http://') || value.startsWith('https://');
  if (isUrl) {
    final uri = Uri.tryParse(value);
    if (uri != null) {
      for (final key in const [
        'codigo',
        'code',
        'serial',
        'id',
        'qr',
        'item'
      ]) {
        final candidate = uri.queryParameters[key]?.trim() ?? '';
        if (candidate.isNotEmpty) return candidate;
      }
      final segments = uri.pathSegments.where((part) => part.isNotEmpty);
      if (segments.isNotEmpty) return Uri.decodeComponent(segments.last).trim();
    }
  }

  final cleaned = value.replaceFirst(RegExp(r'/+$'), '');
  return cleaned.contains('/') ? cleaned.split('/').last.trim() : cleaned;
}

bool isValidEmail(String value) =>
    RegExp(r'^[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}$', caseSensitive: false)
        .hasMatch(value.trim());

String displayNameFromEmail(String email) {
  final localPart = email.split('@').first.trim();
  return localPart.isEmpty ? email : localPart;
}

String todayIso() {
  final now = DateTime.now();
  final month = now.month.toString().padLeft(2, '0');
  final day = now.day.toString().padLeft(2, '0');
  return '${now.year}-$month-$day';
}
