# Design

## Context

`openapi/pfm.openapi.yaml` define el contrato de Google Drive con dos operaciones centrales: `POST /upload/drive/v3/files?uploadType=multipart` para subir el archivo de respaldo (`YYYY-MM-DD.pfmbackup`) en `/backup-mpf/` y `DELETE /drive/v3/files/{fileId}` para borrar el respaldo anterior de modo que la carpeta conserve siempre un único archivo. Las reglas del repositorio prohíben incluir cualquier clave (como la futura clave de Gemini), token o contraseña en el respaldo, en DataStore en claro o en git.

## Goals / Non-Goals

- **Goals**:
  - Generar un snapshot JSON determinístico (`schemaVersion = 1`) con todas las entidades de Room (`accounts`, `categories`, `transactions`, `savingsGoals`, `goalContributions`, `transactionTemplates`) y preferencias no sensibles, verificando mediante pruebas que ningún campo de secreto aparezca en el respaldo.
  - Mantener un solo archivo `.pfmbackup` en `/backup-mpf/`: subir primero el nuevo archivo y solo después eliminar los archivos `.pfmbackup` anteriores para evitar pérdida de datos si la subida falla.
  - Restaurar de forma atómica con `PfmDatabase.withTransaction` (validando previamente versión de esquema e integridad del JSON).
  - Guardar el token OAuth de Drive únicamente cifrado con `AndroidKeyStore` (AES-GCM) y nunca exponerlo en DataStore en claro ni en logs.
  - Programar `DriveBackupWorker` respetando `backupScheduleEnabled`, `backupHour` y `backupMinute` ya persistidos en `AppPreferences`.
- **Non-Goals**:
  - Integración de Google Play Services / librerías propietarias cerradas de Google (restricción estricta de licencias Apache 2.0 / MIT / BSD); el usuario puede proporcionar o refrescar su token OAuth en el dispositivo desde Opciones sin depender de SDKs propietarios.
  - Escáner de tickets con Gemini/OCR y servidor MCP local (se implementan en fases posteriores).

## Decisions

1. **Orden seguro de reemplazo (upload-then-delete)**:
   - `RunDriveBackupUseCase` primero lista los archivos `.pfmbackup` existentes en `/backup-mpf/`, sube el nuevo `YYYY-MM-DD.pfmbackup`, y solo cuando la subida devuelve `200` elimina los `fileId` previos mediante `DELETE /drive/v3/files/{fileId}` (tolerando `404` como éxito). Si falla la subida, el respaldo anterior permanece intacto.
2. **Almacenamiento cifrado nativo sin dependencias adicionales**:
   - `AndroidKeystoreSecretStore` usa `KeyStore.getInstance("AndroidKeyStore")` con clave AES-256-GCM y guarda el IV + texto cifrado en Base64 dentro de un `SharedPreferences` privado (`pfm_secure_secrets`). Esto evita depender de librerías deprecadas o licencias no libres y cumple el requisito de no guardar tokens en DataStore en claro.
3. **Respeto del límite de 500 líneas (`Detekt LargeClass`)**:
   - `OptionsViewModel.kt` (435 líneas) y `OptionsBackupSection.kt` se mantienen modulares: la lógica de estado/acciones de respaldo Drive se delega a un coordinador ligero o helper (`OptionsDriveBackupHelper.kt`) o un ViewModel dedicado si fuera necesario, y la UI de Drive vive en un composable separado (`OptionsDriveBackupCard.kt`) para que ninguna clase se acerque a 500 líneas.
4. **Restauración segura y limpia**:
   - Antes de borrar filas existentes en Room, `RoomBackupSnapshotRepository` deserializa y valida `schemaVersion == 1` y la consistencia básica del snapshot. La escritura ocurre dentro de `withTransaction` en orden compatible con llaves foráneas (`delete` en orden inverso de dependencias, `insert` en orden: `categories` y `accounts` primero, luego `transactions`, `savingsGoals`, `goalContributions`, `transactionTemplates`).

## Risks / Trade-offs

- **Token OAuth caducado (`401 Unauthorized`)**: `GoogleDriveBackupClient` detecta `401`, devuelve `BackupErrorReason.UNAUTHORIZED` sin modificar datos locales ni remotos, y la UI indica claramente que la sesión de Drive venció o falta.
- **Reemplazo total al restaurar**: la acción «Restaurar último respaldo» en Opciones muestra un diálogo de confirmación antes de sobrescribir los datos locales con el respaldo de `/backup-mpf/`.
