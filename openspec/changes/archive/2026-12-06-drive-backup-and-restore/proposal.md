# Proposal

## Why

Actualmente Opciones permite configurar un horario de respaldo (`backupScheduleEnabled`, `backupHour`, `backupMinute`), pero todavía no existe el motor de respaldo/restauración ni el cliente de Google Drive para subir y reemplazar el archivo único `.pfmbackup` dentro de `/backup-mpf/`, ni el `WorkManager` que lo ejecuta en el horario configurado. Según `AGENTS.md` (`pfm-data`) y `openapi/pfm.openapi.yaml`, el respaldo debe vivir en `/backup-mpf/`, mantener un único archivo `.pfmbackup` eliminando el anterior, y nunca incluir secretos ni la clave de Gemini.

## What Changes

- **Dominio de respaldo y restauración (`pfm-domain`)**:
  - Nuevos modelos `BackupSnapshot`, `BackupPreferencesData`, `DriveFileMetadata`, `BackupOperationResult`, `RestoreOperationResult` y `BackupErrorReason` (`MISSING_SESSION`, `UNAUTHORIZED`, `NETWORK`, `SERVICE_UNAVAILABLE`, `INVALID_BACKUP`, `NOT_FOUND`).
  - Nuevos repositorios `BackupSnapshotRepository` (exportación/restauración atómica local de Room + preferencias no sensibles), `DriveBackupRepository` (operaciones contra `/backup-mpf/`) y `DriveSessionRepository` (almacenamiento seguro del token OAuth en el dispositivo, fuera de DataStore en claro).
  - Nuevos casos de uso `RunDriveBackupUseCase` (verifica sesión Drive, genera snapshot sin secretos con nombre `YYYY-MM-DD.pfmbackup`, sube el nuevo respaldo en `/backup-mpf/` y elimina archivos `.pfmbackup` anteriores para conservar un solo archivo), `RestoreDriveBackupUseCase` (descarga el último `.pfmbackup` de `/backup-mpf/`, valida integridad y restaura atómicamente Room y preferencias no sensibles) y `ManageDriveSessionUseCase` (guardar, consultar estado y cerrar sesión de Drive).
- **Motor local, almacenamiento cifrado de sesión y cliente Drive v3 (`pfm-data`)**:
  - `AndroidKeystoreSecretStore`: cifrado AES-256-GCM con `AndroidKeyStore` nativo (sin dependencias propietarias) para guardar el token de acceso OAuth de Drive fuera de `AppPreferencesDataStore`.
  - `RoomBackupSnapshotRepository`: serializa y restaura atómicamente (dentro de `database.withTransaction`) cuentas, categorías, movimientos, metas, abonos, plantillas y preferencias no sensibles mediante `kotlinx.serialization.json`, excluyendo explícitamente cualquier secreto o clave de API.
  - `GoogleDriveBackupClient`: implementa el contrato de `openapi/pfm.openapi.yaml` contra Google Drive REST API v3 (`/backup-mpf/`, `POST /upload/drive/v3/files?uploadType=multipart`, `DELETE /drive/v3/files/{fileId}`, listado/creación de carpeta y descarga `?alt=media`).
  - Pruebas unitarias con `MockWebServer` verificando subida multipart, eliminación del respaldo anterior, manejo de `401` sin sesión, restauración y ausencia total de secretos en el JSON generado.
- **Worker programado, Opciones y documentación (`pfm-platform`, `pfm-settings`)**:
  - `DriveBackupWorker` (`HiltWorker`) y `DriveBackupWorkScheduler` programado a la hora configurada (`backupHour:backupMinute`) con `NetworkType.CONNECTED` cuando el respaldo automático está activo, y cancelado al desactivarlo.
  - Ampliar la sección de respaldo en Opciones (`OptionsBackupSection.kt` / `OptionsViewModel`) para conectar/desconectar el token de sesión de Google Drive, ejecutar «Respaldar ahora», ejecutar «Restaurar último respaldo» con confirmación y mostrar el resultado de la operación y nombre del último archivo respaldado.
  - Actualizar `values/strings.xml`, `values-en/strings.xml`, `README.md` y `README.en.md`.

## Capabilities

### New Capabilities

- `drive-backup`: respaldo y restauración de datos financieros locales hacia `/backup-mpf/` en Google Drive manteniendo un único archivo `.pfmbackup`, con ejecución programada y bajo demanda, sesión cifrada en el dispositivo y exclusión estricta de secretos y claves de API.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/repository`, `domain/usecase`, `data/local/dao`, `data/remote`, `data/security`, `data/repository`, `di`, `worker`, `presentation/options`, `res/values*/strings.xml`, pruebas en `app/src/test`), `README.md` y `README.en.md`.
- Sin cambios de esquema en Room (`version = 3` se mantiene; solo se agregan consultas de lectura/reemplazo en DAOs existentes si hace falta).
- Sin nuevas dependencias externas (usa OkHttp, Kotlinx Serialization, WorkManager y `AndroidKeyStore` ya disponibles).
