# Tasks

## 1. Dependencia Ktor CIO solo debug y contrato compartido (`pfm-platform`, `pfm-mcp`)

- [x] 1.1 Agregar `ktor = "3.1.1" # Apache-2.0` (`ktor-server-core`, `ktor-server-cio`) en `gradle/libs.versions.toml` y agregarlos como `debugImplementation` en `app/build.gradle.kts`, y actualizar la sección `## MCP` en `README.md` y `README.en.md`

## 2. Contrato MCP, servidor Ktor CIO en `debug` y stub en `release` (`pfm-mcp`)

- [x] 2.1 Crear `LocalMcpContract.kt` en `app/src/main/java/app/pfm/finance/mcp/`, `NoOpLocalMcpController.kt` + `McpModule.kt` en `app/src/release/java/app/pfm/finance/`, y `McpToolDispatcher.kt` + `KtorLocalMcpController.kt` + `McpModule.kt` en `app/src/debug/java/app/pfm/finance/` con pruebas reales contra `127.0.0.1` en `app/src/testDebug/java/app/pfm/finance/mcp/LocalMcpServerTest.kt`

## 3. Control MCP en Opciones (solo debug) e i18n (`pfm-settings`)

- [x] 3.1 Crear `LocalMcpViewModel.kt` y `OptionsMcpCard.kt`, integrarlo en `OptionsScreen.kt` (visible solo cuando `isAvailable == true`), agregar cadenas `options_mcp_*` en `values/strings.xml` y `values-en/strings.xml`, y agregar pruebas en `app/src/test/java/app/pfm/finance/presentation/LocalMcpViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `local-mcp-server` hacia `main` sin fusionarlo.
- Archivar el cambio `local-mcp-server` una vez revisado y fusionado el PR.
