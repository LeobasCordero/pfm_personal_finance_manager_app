# Tasks

## 1. Dependencias WorkManager + Hilt Work (`pfm-platform`)

- [x] 1.1 Agregar `androidx.work:work-runtime-ktx`, `androidx.hilt:hilt-work` y `androidx.hilt:hilt-compiler` (Apache-2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts` y verificar resolución con Gradle

## 2. Preferencias ampliadas y evaluación de recordatorios (`pfm-domain`)

- [x] 2.1 Ampliar `AppPreferences`, `PreferencesRepository`, `UpdatePreferencesUseCase` y `DomainField` con recordatorios, horario de respaldo y bloqueo al volver; crear `ReminderModels.kt` y `EvaluateDueRemindersUseCase.kt` con pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/`

## 3. Persistencia DataStore y Workers locales (`pfm-data`, `pfm-platform`)

- [x] 3.1 Persistir las nuevas preferencias en `DataStorePreferencesRepository` (actualizando `FakeRepositories.kt` y pruebas existentes si aplica)
- [x] 3.2 Crear `LocalNotificationDispatcher`, `PaymentReminderWorker` (`@HiltWorker`), `ReminderWorkScheduler`, configurar `HiltWorkerFactory` en `PfmApplication` y actualizar `AndroidManifest.xml` (`POST_NOTIFICATIONS` y deshabilitación del inicializador por defecto de WorkManager)

## 4. Opciones completas, Bloqueo al volver, About, Tutorial y README (`pfm-settings`, `pfm-platform`)

- [x] 4.1 Ampliar `OptionsViewModel`, `OptionsScreen` (recordatorios, horario de respaldo, bloqueo al volver, About y tutorial), integrar bloqueo al volver en `MainActivity` / `PfmApp`, agregar cadenas en `values/strings.xml` y `values-en/strings.xml`, y pruebas unitarias en `OptionsViewModelTest.kt`
- [x] 4.2 Actualizar `README.md` y `README.en.md` con las nuevas opciones de recordatorios, horario de respaldo, bloqueo al volver, About y tutorial

## 5. Verificación integral

- [x] 5.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `settings-reminders-and-workers` hacia `main` sin fusionarlo.
- Archivar el cambio `settings-reminders-and-workers` una vez revisado y fusionado el PR.
