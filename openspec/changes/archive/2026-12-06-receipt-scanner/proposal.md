# Proposal

## Why

La pantalla de alta de movimientos (`TransactionEntryScreen`) todavía exige capturar manualmente el monto, la fecha y el concepto de cada recibo. Según `AGENTS.md` (`pfm-scanner`) y `openapi/pfm.openapi.yaml`, la app debe permitir capturar un ticket desde cámara o galería manteniendo la imagen únicamente en memoria (sin guardarla en disco), extraer sugerencias con OCR/análisis local por defecto, y ofrecer análisis con Gemini únicamente cuando la persona ha guardado su propia clave de API en el teléfono (sin valor por defecto, nunca en git ni en respaldos).

## What Changes

- **Dominio del escáner y clave Gemini (`pfm-domain`)**:
  - Nuevos modelos `ReceiptDraft` (`amount: BigDecimal?`, `date: LocalDate?`, `concept: String?`, `rawText: String?`, `source: ReceiptExtractionSource`), `ReceiptExtractionSource` (`LOCAL_OCR`, `GEMINI`), `ReceiptScanResult` y `ScannerErrorReason` (`NO_API_KEY`, `INVALID_IMAGE`, `NETWORK`, `SERVICE_UNAVAILABLE`, `INVALID_RESPONSE`, `NO_DATA_EXTRACTED`).
  - Parser puro `ReceiptTextParser`: extrae monto total positivo, fecha (`YYYY-MM-DD`, `DD/MM/YYYY`, `DD-MM-YYYY`) y concepto limpio (recortado a 120 caracteres según `CaptureLimits`) desde texto OCR o respuesta de texto.
  - Nuevos repositorios `GeminiKeyRepository` (solo clave cifrada en el teléfono, sin valor por defecto) y `ReceiptAnalysisRepository` (análisis en memoria con Gemini usando el contrato `openapi/pfm.openapi.yaml`).
  - Nuevos casos de uso `ManageGeminiKeyUseCase`, `ParseReceiptTextUseCase` y `AnalyzeReceiptWithGeminiUseCase` (verifica que exista clave local antes de invocar red; si no existe devuelve `NO_API_KEY` sin hacer llamadas).
- **Cliente Gemini y almacenamiento cifrado (`pfm-data`)**:
  - `KeystoreGeminiKeyRepository`: almacena la clave de Gemini cifrada con `AndroidKeystoreSecretStore` (clave `"gemini_api_key"`), fuera de `AppPreferencesDataStore` y completamente excluida de `.pfmbackup`.
  - `GeminiReceiptClient`: implementa `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={key}` enviando los bytes JPEG mantenidos solo en memoria (`inline_data` en Base64) y extrayendo monto, fecha y concepto (con respaldo en `ReceiptTextParser`), sin persistir jamás la imagen ni la clave en disco.
  - Pruebas unitarias con `MockWebServer` verificando la petición a Gemini, parseo de respuesta, manejo de errores `400`/`5xx` y que `.pfmbackup` sigue sin incluir la clave de Gemini.
- **Escáner en memoria en Alta, clave Gemini en Opciones y documentación (`pfm-scanner`, `pfm-transactions`, `pfm-settings`, `pfm-platform`)**:
  - `ReceiptScannerViewModel` + `ReceiptScannerSheet.kt` + `InMemoryImageLoader.kt`: captura desde cámara (`TakePicturePreview`, `Bitmap` en memoria sin archivo temporal) o galería (`GetContent`, decodificado y comprimido a `ByteArray` en memoria y reciclado inmediatamente), extracción local con `ParseReceiptTextUseCase`, botón «Analizar con IA» habilitado únicamente si hay clave Gemini configurada, y botón «Usar en movimiento» que prellena monto, fecha y concepto en `TransactionEntryViewModel` y descarta los bytes de la imagen.
  - `GeminiKeyViewModel` + `OptionsGeminiKeyCard.kt` en Opciones para guardar/eliminar la clave de Gemini en el teléfono (entrada enmascarada, sin valor por defecto, aviso explícito de que no entra al respaldo ni a git).
  - Cadenas en `values/strings.xml` y `values-en/strings.xml`, y actualización de `README.md` y `README.en.md`.

## Capabilities

### New Capabilities

- `receipt-scanner`: captura en memoria de tickets desde cámara o galería sin guardar la imagen, extracción local de monto/fecha/concepto para prellenar el alta y análisis opcional con Gemini solo si la persona configuró su propia clave en el teléfono.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/repository`, `domain/usecase`, `data/remote`, `data/repository`, `di`, `presentation/scanner`, `presentation/transactions`, `presentation/options`, `res/values*/strings.xml`, pruebas en `app/src/test`), `README.md` y `README.en.md`.
- Sin nuevas dependencias propietarias (cumple estrictamente licencias Apache 2.0 / MIT / BSD; no agrega ML Kit propietario).
- Sin cambios de esquema en Room (`version = 3`).
