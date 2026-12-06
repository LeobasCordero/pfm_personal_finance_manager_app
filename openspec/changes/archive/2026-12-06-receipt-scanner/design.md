# Design

## Context

`AGENTS.md` establece para `pfm-scanner`: «Cámara o galería. La imagen no se guarda. Gemini solo si la clave está en el teléfono; si no, OCR local.» Además, `pfm-conventions.md` exige que solo se incorporen librerías Apache 2.0 / MIT / BSD y que la clave de Gemini no tenga valor por defecto ni entre a git ni al respaldo `/backup-mpf/`. `openapi/pfm.openapi.yaml` define el contrato `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={key}` para interpretar una imagen de recibo mantenida únicamente en memoria.

## Goals / Non-Goals

- **Goals**:
  - Garantizar que ninguna imagen de cámara o galería se escriba en almacenamiento interno, externo o caché de archivos: `TakePicturePreview` entrega `Bitmap` directo en memoria y `GetContent` lee el `InputStream` hacia un `ByteArray` JPEG comprimido en memoria, liberando el `Bitmap` inmediatamente y limpiando el `ByteArray` al cerrar o aplicar el escáner.
  - Extraer monto positivo, fecha y concepto (máximo 120 caracteres) de forma determinística con `ReceiptTextParser` sin depender de servicios de red.
  - Invocar Gemini exclusivamente cuando `ManageGeminiKeyUseCase.hasKey()` es verdadero y la persona pulsa «Analizar con IA».
  - Mantener la clave de Gemini cifrada en `AndroidKeystoreSecretStore` (`"gemini_api_key"`), totalmente separada de `AppPreferencesDataStore` y de `BackupSnapshotSerializer`.
  - Respetar `Detekt LargeClass` (< 500 líneas) aislando el escáner en `presentation/scanner/` y la configuración de clave en `OptionsGeminiKeyCard.kt` + `GeminiKeyViewModel.kt`.
- **Non-Goals**:
  - Incorporar Google ML Kit propietario (sus términos de servicio no son Apache 2.0 / MIT / BSD).
  - Guardar fotos de recibos adjuntas a los movimientos.
  - Servidor MCP local (se implementa en la fase siguiente).

## Decisions

1. **Imagen estrictamente en memoria (`InMemoryImageLoader`)**:
   - Cámara usa `ActivityResultContracts.TakePicturePreview()` (no crea `FileProvider` ni archivos en disco).
   - Galería usa `ActivityResultContracts.GetContent()` (`"image/*"`), decodifica con `BitmapFactory.decodeStream` escalado a un lado máximo de 1280 px, comprime a JPEG en un `ByteArrayOutputStream` en memoria y recicla el `Bitmap` inmediatamente en `finally`.
2. **Extracción local + IA opcional**:
   - Siempre disponible sin red: `ReceiptTextParser` analiza texto de ticket con expresiones regulares para total/monto (`TOTAL`, `IMPORTE`, `$`, `MXN`, `USD`), fecha (`YYYY-MM-DD`, `DD/MM/YYYY`, `DD-MM-YYYY`) y comercio/concepto (primera línea legible no numérica).
   - Opcional con clave local: `GeminiReceiptClient` llama a `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=<apiKey>` enviando la imagen JPEG en memoria como `inline_data` en Base64 y solicitando JSON `{ "amount", "date", "concept" }`, con fallback automático a `ReceiptTextParser` si la respuesta viene en texto plano.
3. **Prefill no destructivo en `TransactionEntryViewModel`**:
   - Se agrega `applyScannedDraft(draft: ReceiptDraft)` en `TransactionEntryViewModel`, que aplica `amount` (sanitizado según `CaptureValidator`), `date` y `concept` (recortado a `CaptureLimits.CONCEPT_MAX_LENGTH = 120`) sin guardar el movimiento automáticamente, para que la persona revise y confirme antes de guardar.

## Risks / Trade-offs

- **Sin SDK OCR propietario en el APK**: la captura de cámara/galería sin clave Gemini ofrece análisis local de texto (`ReceiptTextParser`) y permite pegar o ajustar el texto reconocido localmente; cuando la persona configura su propia clave Gemini, la imagen en memoria se interpreta directamente con IA.
- **Imágenes grandes de galería**: `InMemoryImageLoader` limita la resolución en memoria a 1280 px y calidad JPEG 80 para evitar `OutOfMemoryError` y payloads excesivos.
