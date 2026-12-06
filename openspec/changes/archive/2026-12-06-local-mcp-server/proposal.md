# Proposal

## Why

Hasta ahora la sección MCP de `README.md` y `openapi/pfm.openapi.yaml` documenta el servidor MCP local como pendiente. Según `AGENTS.md` (`pfm-mcp`) y `openapi/pfm.openapi.yaml`, en compilaciones `debug` la app debe incluir un servidor Ktor CIO embebido en `127.0.0.1:8765`, apagado por defecto hasta que la persona lo encienda manualmente en el mismo teléfono, protegido por un token generado en el dispositivo y con las herramientas `add_transaction`, `get_account_balances`, `get_debt_recommendations` y `list_categories`.

## What Changes

- **Dependencias solo debug y contrato compartido (`pfm-platform`, `pfm-mcp`)**:
  - Agregar `ktor-server-core` y `ktor-server-cio` (Apache 2.0) en `gradle/libs.versions.toml` y enlazarlos exclusivamente como `debugImplementation` en `app/build.gradle.kts` para que las compilaciones `release` no incluyan el servidor.
  - Definir el contrato compartido `LocalMcpController` y `LocalMcpStatus` en `app/src/main/java/app/pfm/finance/mcp/` junto con la implementación no-op (`NoOpLocalMcpController`) en `app/src/release/java/app/pfm/finance/mcp/` (donde `isAvailable = false`).
- **Servidor Ktor CIO solo en `debug` (`pfm-mcp`)**:
  - Implementar `KtorLocalMcpController` y `McpToolDispatcher` en `app/src/debug/java/app/pfm/finance/mcp/` enlazados por `McpModule` en `app/src/debug/java/app/pfm/finance/di/`:
    - Enlace estricto a `host = "127.0.0.1"`, `port = 8765`, apagado por defecto (`isRunning = false`).
    - Token Bearer aleatorio generado en el dispositivo con `SecureRandom` al encender (y regenerable bajo demanda), comparado en tiempo constante (`MessageDigest.isEqual`); cualquier llamada sin token válido responde `401 Unauthorized`.
    - Endpoint `POST /mcp` conforme a `openapi/pfm.openapi.yaml` con las 4 herramientas: `add_transaction` (vía `AddTransactionUseCase`), `get_account_balances`, `get_debt_recommendations` (vía `GetDebtPaymentRecommendationsUseCase`) y `list_categories`.
  - Pruebas unitarias en `app/src/testDebug/java/app/pfm/finance/mcp/LocalMcpServerTest.kt` (o `app/src/test/java/app/pfm/finance/mcp/`) levantando el servidor real Ktor CIO en `127.0.0.1` en puerto efímero y verificando `401` sin/con token inválido y `200` para las 4 herramientas.
- **Control en Opciones y documentación (`pfm-settings`, `pfm-platform`)**:
  - Crear `LocalMcpViewModel` y `OptionsMcpCard.kt` visibles únicamente cuando `localMcpController.isAvailable == true` (solo `debug`): interruptor encendido/apagado, dirección `http://127.0.0.1:8765/mcp`, token generado en el dispositivo con botón de regenerar y copiar, y bloque JSON listo para pegar en el cliente de IA instalado en ese mismo teléfono.
  - Actualizar `values/strings.xml`, `values-en/strings.xml`, `README.md` y `README.en.md` (sección `## MCP`).

## Capabilities

### New Capabilities

- `local-mcp`: servidor MCP embebido Ktor CIO en `127.0.0.1:8765`, exclusivo de compilaciones `debug`, apagado por defecto, protegido con token Bearer generado en el dispositivo y con las herramientas `add_transaction`, `get_account_balances`, `get_debt_recommendations` y `list_categories`.

## Impact

- Módulos afectados: `:app` (`src/main/java/.../mcp`, `src/debug/java/.../mcp`, `src/debug/java/.../di`, `src/release/java/.../mcp`, `src/release/java/.../di`, `presentation/options`, `res/values*/strings.xml`, `build.gradle.kts`, pruebas en `app/src/test`), `gradle/libs.versions.toml`, `README.md` y `README.en.md`.
- Nuevas dependencias libres verificadas (solo `debugImplementation`): `io.ktor:ktor-server-core` y `io.ktor:ktor-server-cio` (Apache 2.0).
- Sin cambios de esquema en Room (`version = 3`).
