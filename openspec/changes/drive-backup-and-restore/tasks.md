# Tasks

## 1. Dominio de respaldo y restauración (`pfm-domain`)

- [x] 1.1 Crear `BackupModels.kt`, `BackupSnapshotRepository`, `DriveBackupRepository`, `DriveSessionRepository`, `RunDriveBackupUseCase`, `RestoreDriveBackupUseCase` y `ManageDriveSessionUseCase`; actualizar `FakeRepositories.kt` y agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/DriveBackupUseCasesTest.kt`

## 2. Motor local de snapshot, sesión cifrada y cliente Drive v3 (`pfm-data`)

- [x] 2.1 Agregar consultas de lectura/reemplazo necesarias en los DAOs de Room sin cambiar `version = 3`, crear `AndroidKeystoreSecretStore`, `KeystoreDriveSessionRepository`, `BackupSnapshotSerializer`, `RoomBackupSnapshotRepository` y `GoogleDriveBackupClient`, enlazarlos en `RepositoryModule`, y agregar pruebas en `app/src/test/java/app/pfm/finance/data/DriveBackupDataTest.kt` (con `MockWebServer` y verificación de ausencia de secretos)

## 3. Worker programado, UI de Opciones y documentación (`pfm-platform`, `pfm-settings`)

- [x] 3.1 Crear `DriveBackupWorker` y `DriveBackupWorkScheduler`, enlazarlos en `WorkerModule` y `PfmApplication`, y actualizar `README.md` y `README.en.md`
- [x] 3.2 Conectar `DriveBackupScheduler`, `ManageDriveSessionUseCase`, `RunDriveBackupUseCase` y `RestoreDriveBackupUseCase` en Opciones (con `OptionsDriveBackupCard.kt` / delegación limpia para mantener clases < 500 líneas), agregar diálogo de confirmación de restauración, cadenas en `values/strings.xml` y `values-en/strings.xml`, y pruebas en `OptionsViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `drive-backup-and-restore` hacia `main` sin fusionarlo.
- Archivar el cambio `drive-backup-and-restore` una vez revisado y fusionado el PR.
