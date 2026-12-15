# MakeLogistcs

Aplicación Flutter multiplataforma para gestionar inventario, manifiestos de salida y reingreso, jornadas y códigos QR en Android, iOS y Web.

## Requisitos

- Flutter 3.27 o superior
- Android Studio y Android SDK para Android
- macOS con Xcode para compilar iOS

## Ejecutar en Web

```powershell
flutter pub get
dart run sqflite_common_ffi_web:setup
flutter run -d chrome
```

La configuración de SQLite Web genera `web\sqlite3.wasm` y `web\sqflite_sw.js`; deben incluirse al publicar la app.

## Abrir en Android Studio

1. Instala los plugins **Flutter** y **Dart** en Android Studio.
2. Usa **File > Open** y selecciona la carpeta raíz `MakeTicketLogistics` (la que contiene `pubspec.yaml`).
3. Espera a que termine `flutter pub get`, selecciona un dispositivo y pulsa **Run**.

Abre la carpeta raíz, no únicamente `android`, para editar y ejecutar la app Flutter completa.

## Descargar APK

Las versiones instalables para Android se publican en [GitHub Releases](https://github.com/mercurialxx-2/MakeLogistics/releases/latest). Descarga el archivo APK desde la tablet y ábrelo para instalarlo.

## Ejecutar y compilar

```powershell
flutter run
flutter build apk
flutter build web
```

La URL base de la API se configura con `--dart-define=API_BASE_URL=https://administrador.maketicket.com.ve/`. El modo API real intenta conectarse al servicio y utiliza el respaldo local SQLite si el servicio o una ruta aún no están disponibles. Las salidas y reingresos hechos sin conexión permanecen en una cola para sincronizarse más tarde.

La cámara requiere permiso en Android/iOS y un contexto seguro (HTTPS o localhost) en Web. iOS solo se puede compilar en macOS con Xcode.

## Colaboración

Trabaja en una rama propia y abre un pull request hacia `main` para revisar los cambios antes de integrarlos.
