# Proposal

## Why

El repositorio solo tiene el plan y el gitignore. Hace falta una base que compile, fije el JDK y deje el alta de movimiento como primera pantalla, con los topes de captura ya aplicados.

## What Changes

- Proyecto Gradle con Hilt vacío, `:core:util`, temas, navegación e icono.
- JDK fijado en Temurin 17.0.21.1 y CI que comprueba esa versión, valida OpenSpec y el OpenAPI, corre Detekt y pruebas, arma el APK de depuración y lo borra.
- Campos compartidos que rechazan negativos, decimales de más y texto que pasa el máximo.
- OpenSpec, reglas y agentes del proyecto para Cursor y Antigravity. Las skills de terceros y GSD se instalan en local y no se versionan.
- README en español y en inglés para la instalación local. No hay publicación en Google Play.

## Capabilities

### New Capabilities

- `capture-limits`: topes de texto, montos, enteros y últimos 4 dígitos, y la conversión de dinero a unidades menores.
- `ledger-shell`: arranque en el alta, índice de secciones, tres temas y el nombre visible Personal Financial Manager.

### Modified Capabilities

- Ninguna. No hay specs previos.

## Impact

- Módulos `:app` y `:core:util`.
- `applicationId` `app.pfm.finance`. `compileSdk` 37.2 y `targetSdk` 36.
- CI en GitHub Actions, sin subir APK ni AAB.
- El esqueleto OpenAPI cubre tipo de cambio, Drive, Gemini y el MCP del teléfono. El comportamiento de producto sigue en OpenSpec.
