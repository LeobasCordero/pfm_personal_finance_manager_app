# Tasks

## 1. Dominio de metas de ahorro (`pfm-domain`)

- [x] 1.1 Crear modelos (`SavingsGoal`, `GoalContribution`, `GoalPlan`, `GoalProgress`), repositorio `SavingsGoalRepository` y casos de uso (`SaveSavingsGoalUseCase`, `DeactivateSavingsGoalUseCase`, `RecordGoalContributionUseCase`, `ObserveSavingsGoalsUseCase`) en `app/src/main/java/app/pfm/finance/domain/`; agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/` y verificar con `./gradlew detekt :app:testDebugUnitTest`

## 2. Persistencia local Room v1 → v2 (`pfm-data`)

- [x] 2.1 Crear `SavingsGoalEntity`, `GoalContributionEntity`, `SavingsGoalDao`, `SavingsGoalMapper`, `RoomSavingsGoalRepository` y `PfmDatabaseMigrations.MIGRATION_1_2`; actualizar `PfmDatabase` a `version = 2`, conectar en `DataModule.kt` y `RepositoryModule.kt`, generar `app/schemas/.../2.json` con `./gradlew :app:kspDebugKotlin` y agregar pruebas unitarias de mappers en `SavingsGoalMapperTest.kt`

## 3. Pantalla de Metas y navegación (`pfm-goals`)

- [x] 3.1 Crear `GoalsViewModel`, `GoalsScreen`, `GoalFormSection` y `GoalCardSection` en `app/src/main/java/app/pfm/finance/presentation/goals/` con alta/edición de metas, plan basado en datos locales, recordatorio si el periodo mensual no tiene abono, registro e historial de abonos y baja lógica; conectar `GoalsRoute` en `PfmApp.kt`, agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y pruebas unitarias en `GoalsViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `savings-goals` hacia `main` sin fusionarlo.
- Archivar el cambio `savings-goals` una vez revisado y fusionado el PR.
