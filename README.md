# MakeLogistics

Aplicacion Android para apoyar la gestion de manifiestos logisticos.

## Requisitos

- Android Studio
- JDK 17
- Android SDK 35

## Abrir y compilar

1. Clona el repositorio y abre la carpeta en Android Studio.
2. Deja que Android Studio sincronice Gradle y configure `local.properties` para tu equipo.
3. Ejecuta la aplicacion desde Android Studio o usa estos comandos en Windows:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

La URL del servicio se configura en `app/build.gradle.kts`. No agregues credenciales ni archivos locales al repositorio.

## Colaboracion

Trabaja en una rama propia y abre un pull request hacia `main` para revisar los cambios antes de integrarlos.
