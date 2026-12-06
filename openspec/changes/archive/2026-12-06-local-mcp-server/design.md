# Design

## Context

`openapi/pfm.openapi.yaml` especifica el endpoint `POST http://127.0.0.1:8765/mcp` protegido por `deviceToken` (`Authorization: Bearer <token>`) con cuerpo `{ "name": "add_transaction" | "get_account_balances" | "get_debt_recommendations" | "list_categories", "arguments": { ... } }`, respondiendo `200` con el resultado JSON o `401` si el token no coincide. `AGENTS.md` y `README.md` exigen que exista solo en compilaciones `debug`, escuche únicamente en `127.0.0.1`, permanezca apagado hasta que la persona lo encienda en el mismo teléfono y nunca escriba el token en git ni en archivos del repositorio.

## Goals / Non-Goals

- **Goals**:
  - Aislar completamente Ktor CIO en `debugImplementation` y en el source set `src/debug/`, con una implementación `NoOpLocalMcpController` en `src/release/` para garantizar que `release` compile limpio y sin código de servidor.
  - Enlazar el socket exclusivamente a `127.0.0.1` (nunca `0.0.0.0`).
  - Validar siempre el encabezado `Authorization: Bearer <token>` en tiempo constante antes de despachar cualquier herramienta.
  - Reutilizar los casos de uso de dominio (`AddTransactionUseCase`, `GetDebtPaymentRecommendationsUseCase`) y repositorios (`AccountRepository`, `CategoryRepository`) para aplicar las mismas reglas de negocio y límites de captura que la UI.
  - Ofrecer en Opciones (solo `debug`) un bloque JSON listo para copiar y pegar en el cliente de IA local, sin persistir el token en DataStore ni incluirlo en respaldos `.pfmbackup`.
- **Non-Goals**:
  - Exponer el servidor en la red Wi-Fi (`0.0.0.0`) o fuera del teléfono.
  - Habilitar MCP en compilaciones `release`.

## Decisions

1. **Separación por variantes (`src/main`, `src/debug`, `src/release`)**:
   - `src/main/.../mcp/LocalMcpContract.kt`: define `LocalMcpStatus`, `LocalMcpController` (`isAvailable`, `status: StateFlow<LocalMcpStatus>`, `start()`, `stop()`, `regenerateToken()`, `buildClientConfigSnippet()`) y constantes (`LOCAL_MCP_HOST = "127.0.0.1"`, `LOCAL_MCP_DEFAULT_PORT = 8765`).
   - `src/debug/.../mcp/`: `McpToolDispatcher.kt`, `KtorLocalMcpController.kt` y `src/debug/.../di/McpModule.kt`.
   - `src/release/.../mcp/`: `NoOpLocalMcpController.kt` y `src/release/.../di/McpModule.kt`.
2. **Protocolo JSON limpio sin plugins pesados extra**:
   - Con `ktor-server-core` + `ktor-server-cio` y `kotlinx.serialization.json` (ya presente en el proyecto), leemos el cuerpo con `call.receiveText()`, parseamos `McpCallRequest` y respondemos con `call.respondText(..., ContentType.Application.Json, status)` evitando dependencias adicionales de content-negotiation.
3. **Token efímero generado en el dispositivo**:
   - `SecureRandom` genera 24 bytes codificados en hexadecimal (48 caracteres) al iniciar el servidor o al pulsar «Regenerar token». Vive solo en memoria mientras el servidor está encendido y se borra al apagarlo; nunca se guarda en DataStore, Room, `.pfmbackup` ni git.

## Risks / Trade-offs

- **Detekt sobre source sets `debug`**: se verifica explícitamente `./gradlew detekt` para asegurar que tanto `src/main` como `src/debug` cumplan todas las reglas (`LargeClass < 500`, `ReturnCount <= 2`, líneas `<= 120`, sin magic numbers).
- **Puerto ocupado en el dispositivo**: si `8765` estuviera ocupado al encender el servidor, `KtorLocalMcpController.start()` captura el `IOException` y expone un estado de error controlado sin crashear la app.
