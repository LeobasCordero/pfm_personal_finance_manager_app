# Proposal

## Why

Todas las pantallas principales del libro de cuentas ya están conectadas, pero `OptionsScreen` solo guarda tema, ingreso mensual y tipo de cambio; los días de anticipación de pagos aún no se persisten ni disparan recordatorios, no existe programación de workers locales (`WorkManager`), ni horario de respaldo, bloqueo al volver, sección About ni tutorial. Según `AGENTS.md`, `pfm-settings` y `pfm-platform` deben cubrir opciones, recordatorios, horario de respaldo, bloqueo al volver, About, tutorial, workers y actualización de ambos README.

## What Changes

- **Dominio de recordatorios y preferencias (`pfm-domain`)**:
  - Ampliar `AppPreferences` con configuración de recordatorios (`remindersEnabled`, `paymentReminderLeadDays`, `reminderHour`, `reminderMinute`), horario de respaldo (`backupScheduleEnabled`, `backupHour`, `backupMinute`) y `lockOnResumeEnabled`.
  - Nuevos métodos en `PreferencesRepository` y `UpdatePreferencesUseCase` validando rangos válidos (`leadDays` en `0..30`, horas en `0..23`, minutos en `0..59`).
  - Nuevo caso de uso `EvaluateDueRemindersUseCase` y modelos (`DuePaymentReminder`, `ReminderDigest`) que detectan cuentas activas con deuda cuyo `paymentDueDay` vence dentro de los días de anticipación configurados, metas activas incompletas sin abono en el mes actual y conciliación de cambio de mes pendiente.
- **Persistencia DataStore (`pfm-data`)**:
  - Persistir las nuevas claves no sensibles en `DataStorePreferencesRepository` manteniendo intacta la regla de no guardar claves ni secretos en DataStore.
- **WorkManager y Notificaciones locales (`pfm-platform`)**:
  - Agregar `androidx.work:work-runtime-ktx`, `androidx.hilt:hilt-work` y `androidx.hilt:hilt-compiler` (Apache-2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts`, y configurar `Configuration.Provider` con `HiltWorkerFactory` en `PfmApplication`.
  - Implementar `LocalNotificationDispatcher` (`NotificationManager` local sin push externo), `PaymentReminderWorker` (`@HiltWorker`) y `ReminderWorkScheduler` (programa o cancela el trabajo periódico diario según la hora configurada).
  - Declarar `POST_NOTIFICATIONS` en `AndroidManifest.xml` para Android 13+ y deshabilitar el inicializador por defecto de WorkManager para usar `HiltWorkerFactory`.
- **Opciones completas, Bloqueo al volver, About y Tutorial (`pfm-settings`)**:
  - Ampliar `OptionsViewModel` y `OptionsScreen` para configurar y persistir recordatorios locales (activar/desactivar, días de anticipación y hora), horario de respaldo, bloqueo al volver, tarjeta **About** (nombre `Personal Financial Manager`, versión, enfoque local y licencias libres) y **Tutorial** interactivo paso a paso reutilizable.
  - Implementar bloqueo al volver en `MainActivity` / `PfmApp` cuando `lockOnResumeEnabled` esté activo, usando `KeyguardManager` del sistema (credencial del dispositivo) con pantalla de bloqueo limpia y respaldo seguro si el dispositivo no tiene bloqueo configurado.
- **Documentación (`pfm-platform`)**:
  - Actualizar `README.md` y `README.en.md` juntos para documentar las nuevas opciones (recordatorios locales, horario de respaldo, bloqueo al volver, About y tutorial).

## Capabilities

### New Capabilities

- `local-reminders`: evaluación local de pagos próximos, metas sin abono en el periodo y cierre de mes pendiente, programación periódica con WorkManager, notificaciones locales y bloqueo al volver con opciones de About y tutorial.

### Modified Capabilities

- `local-preferences`: persiste además configuración de recordatorios locales, horario de respaldo y bloqueo al volver con validación de rangos.

## Impact

- Módulos afectados: `gradle/libs.versions.toml`, `README.md`, `README.en.md`, `:app` (`build.gradle.kts`, `AndroidManifest.xml`, `PfmApplication.kt`, `MainActivity.kt`, `domain/`, `data/preferences/`, `worker/`, `notification/`, `presentation/options/`, `presentation/PfmApp.kt`, `res/values*/strings.xml` y pruebas en `app/src/test`).
- Nuevas dependencias: `androidx.work:work-runtime-ktx` y `androidx.hilt:hilt-work` + `androidx.hilt:hilt-compiler` (Apache-2.0).
- Sin cambios de esquema Room ni de MCP.
