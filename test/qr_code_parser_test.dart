import 'package:flutter_test/flutter_test.dart';
import 'package:logistics/data/sample_data.dart';
import 'package:logistics/domain/qr_code_parser.dart';

void main() {
  group('extractQrCode', () {
    test('keeps plain serials intact', () {
      expect(extractQrCode('  HA21FJ64  '), 'HA21FJ64');
    });

    test('extracts a code from a URL path with a trailing slash', () {
      expect(
        extractQrCode('https://maketicket.com.ve/items/3367/'),
        '3367',
      );
    });

    test('prefers known URL query parameters', () {
      expect(
        extractQrCode(
          'https://maketicket.com.ve/scan?codigo=TK08863-001',
        ),
        'TK08863-001',
      );
    });

    test('extracts identifiers from JSON payloads', () {
      expect(extractQrCode('{"serial":"ZB-4410"}'), 'ZB-4410');
    });
  });

  test('sample inventory provides a stable QR lookup code for every item', () {
    expect(SampleData.inventory, isNotEmpty);
    for (final item in SampleData.inventory) {
      expect(item.qrLookupCode, isNotEmpty);
      expect(item.qrLookupCode, item.serial);
    }
  });
}
