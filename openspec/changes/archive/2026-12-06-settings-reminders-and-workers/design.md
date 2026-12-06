# Design

## Context

La app ya cuenta con persistencia en Room v2, DataStore en `DataStorePreferencesRepository`, todas las pantallas principales conectadas y pruebas unitarias con TestNG + Detekt (límite de 500 líneas por clase). `OptionsScreen` actualmente solo valida `leadDays` en memoria sin persistirlo ni programar recordatorios.

## Goals / Non-Goals

- **Goals**:
  - Persistir en DataStore las preferencias de recordatorios, horario de respaldo y bloqueo al volver, validando rangos en dominio.
  - Evaluar recordatorios en dominio puro (`EvaluateDueRemindersUseCase`) para probar vencimientos de pago, cruce de fin de mes, metas sin abono y conciliación mensual con TestNG.
  - Ejecutar la comprobación diaria con `WorkManager` + `@HiltWorker` y emitir notificaciones locales mediante `NotificationManager` (sin push externo).
  - Proteger el regreso a la app cuando `lockOnResumeEnabled` esté activo mediante credencial del dispositivo (`KeyguardManager`) y pantalla de bloqueo.
  - Incluir secciones **About** y **Tutorial** en Opciones y actualizar `README.md` y `README.en.md`.
- **Non-Goals**:
  - No implementar todavía la sincronización remota con Google Drive `/backup-mpf/` (el horario de respaldo se configura y persiste ahora para reutilizarse en la fase de Drive).
  - No agregar Firebase ni mensajería push externa.

## Decisions

1. **WorkManager con Hilt**:
   - Se usa `androidx.work:work-runtime-ktx` (`2.10.1`, Apache-2.0) y `androidx.hilt:hilt-work` + `androidx.hilt:hilt-compiler` (`1.2.0` o la versión compatible con `androidxHilt = 1.4.0`, Apache-2.0).
   - `PfmApplication` implementa `Configuration.Provider` devolviendo `HiltWorkerFactory`, y `AndroidManifest.xml` desactiva `androidx.work.WorkManagerInitializer` vía `tools:node="remove"` en `androidx.startup.InitializationProvider`.
2. **Cálculo de vencimientos en dominio**:
   - `EvaluateDueRemindersUseCase` calcula los días restantes hasta el próximo `paymentDueDay` (ajustando días > último día del mes al último día del mes calendario) para cuentas activas con `currentDebt > 0`.
   - Incluye metas activas incompletas sin abono en el mes actual y bandera `monthRolloverPending` vía `CheckMonthRolloverUseCase`.
3. **Bloqueo al volver sin dependencias propietarias**:
   - Se usa `KeyguardManager` nativo de Android (API 24+) junto con un overlay Compose de pantalla bloqueada al volver desde segundo plano (`Lifecycle.Event.ON_STOP` → `ON_START`) cuando `lockOnResumeEnabled == true`.
   - Si el dispositivo tiene PIN/patrón/huella, se lanza la confirmación de credencial del dispositivo; si no tiene seguridad configurada, el usuario puede desbloquear desde el botón de continuar o desactivar la opción.
4. **Descomposición modular de `OptionsScreen`**:
   - Dividir en `OptionsScreen.kt`, `OptionsReminderBackupSection.kt` y `OptionsAboutTutorialSection.kt` para mantener cada archivo muy por debajo de las 500 líneas de Detekt.

## Risks / Trade-offs

- **Permiso de notificaciones en Android 13+**: `LocalNotificationDispatcher` verifica `POST_NOTIFICATIONS` antes de notificar (en API < 33 no requiere permiso en tiempo de ejecución) y `OptionsScreen` solicita el permiso cuando la persona activa recordatorios en Android 13+.
- **Compatibilidad `androidx.hilt:hilt-work` con `androidxHilt = 1.4.0`**: `pfm-platform` verificará la resolución exacta en Maven/Google Maven y compilará con `./gradlew :app:compileDebugKotlin`.
