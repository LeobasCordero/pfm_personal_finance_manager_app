# Design

## Context

`openapi/pfm.openapi.yaml` especifica el contrato de tipo de cambio contra `https://api.frankfurter.app/latest?from=MXN&to=USD,JPY,CAD`, devolviendo `{ "base": "MXN", "date": "YYYY-MM-DD", "rates": { "USD": ..., "JPY": ..., "CAD": ... } }`, donde en caso de error `503` o fallo de red la app conserva el snapshot previo. Por su parte, `AGENTS.md` exige que `pfm-recommendations` ofrezca las estrategias locales y un lector en línea de lista cerrada indicando que se trata de material educativo.

## Goals / Non-Goals

- **Goals**:
  - Introducir una base HTTP limpia y testeable con OkHttp (Apache 2.0) + `kotlinx.serialization.json`.
  - Mantener la tasa `usdToMxnRate` (`1 USD = X MXN`, derivada como `1 / rates.USD` con redondeo financiero a 4 decimales y escala de presentación compatible) sincronizada con las cotizaciones `USD`, `JPY` y `CAD` por `1 MXN`.
  - Ejecutar la sincronización diaria de Frankfurter con WorkManager (`ExistingPeriodicWorkPolicy.KEEP` / `UPDATE`) solo cuando hay conectividad, además de permitir refresco manual desde Opciones.
  - Garantizar que el lector en línea únicamente acepte URLs cuya combinación exacta de identificador y host pertenezca a la lista cerrada definida en el repositorio.
  - Mantener todas las clases por debajo de 500 líneas (`Detekt LargeClass`) y todas las cadenas visibles en `values/strings.xml` y `values-en/strings.xml`.
- **Non-Goals**:
  - Respaldo en Google Drive (`/backup-mpf/`), escáner de tickets con CameraX/OCR/Gemini y servidor MCP local (se abordan en fases posteriores).
  - Navegador web abierto o carga de URLs arbitrarias introducidas por el usuario.

## Decisions

1. **OkHttp directo con `kotlinx.serialization` (sin Retrofit todavía)**:
   - OkHttp es Apache 2.0, liviano, y junto con `kotlinx.serialization` (ya presente en el proyecto) evita añadir múltiples artefactos innecesarios. `MockWebServer` (Apache 2.0) en `testImplementation` permite probar tanto `FrankfurterExchangeRateClient` como `AllowlistedEducationalReaderClient` sin red real.
2. **Inversión precisa de `MXN -> USD` a `USD -> MXN`**:
   - Frankfurter responde `1 MXN = r USD` (ej. `0.05`). Para no romper el dashboard, reportes ni gráficos que multiplican saldos USD por `usdToMxnRate`, `RefreshExchangeRatesUseCase` calcula `usdToMxnRate = 1 / r` con `BigDecimal.ONE.divide(usdPerMxn, 4, RoundingMode.HALF_UP)` (validando que `r > 0`) y guarda además `usdPerMxn`, `jpyPerMxn`, `cadPerMxn`, `exchangeRateDate` y `lastExchangeRateUpdate` en `AppPreferences`.
3. **Lista cerrada de fuentes educativas (`ClosedEducationalCatalog`)**:
   - Catálogo inmutable de 4 lecturas de finanzas personales provenientes de dominios institucionales educativos (por ejemplo `www.condusef.gob.mx`, `educa.banxico.org.mx`, `www.investor.gov`, `www.consumerfinance.gov`).
   - El cliente valida que la URL solicitada pertenezca al catálogo y que su host esté en el conjunto cerrado `ALLOWED_HOSTS`, y aplica un extractor HTML ligero (`HtmlTextExtractor`, sin librerías extra) que remueve `<script>`, `<style>`, etiquetas HTML y normaliza espacios y entidades básicas para mostrar un extracto limpio en un diálogo de lectura dentro de la app.
4. **Control de tamaño de clase en `OptionsViewModel`**:
   - `OptionsViewModel.kt` ronda las 460 líneas; se extraen `OptionsUiState`, `OptionsActions` y los helpers de formato/sanitización a `OptionsUiModels.kt` antes de incorporar el estado y acción de refresco de tipo de cambio.

## Risks / Trade-offs

- **Sitios externos que cambian estructura HTML o bloquean peticiones**: el cliente aplica timeout corto (10s), valida código HTTP 2xx, limita el tamaño máximo leído (256 KB) y, ante cualquier fallo o cuerpo vacío, devuelve un error controlado para que la UI muestre el aviso de fallo sin conexión y botón de reintentar, sin afectar las estrategias locales.
- **Formato de número manual vs automático en Opciones**: cuando el usuario refresca desde Frankfurter, el campo editable `usdExchangeRate` en `OptionsUiState` se actualiza al nuevo valor formateado; cuando el usuario edita manualmente, el snapshot manual actualiza `usdToMxnRate` y `lastExchangeRateUpdate`.
