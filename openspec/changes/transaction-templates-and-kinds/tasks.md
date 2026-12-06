# Tasks

## 1. Dominio de modalidades y plantillas (`pfm-domain`)

- [x] 1.1 Agregar `TransactionKind` (`STANDARD`, `SALE`, `BONUS`, `LOAN`) en `Transaction`, excluir `LOAN` de ingresos operativos en reportes/gráficos/sugerencias, crear `TransactionTemplateModels.kt`, `TransactionTemplateRepository`, `SaveTransactionTemplateUseCase`, `DeactivateTransactionTemplateUseCase`, `ObserveTransactionTemplatesUseCase` y `ApplyTransactionTemplateUseCase`, actualizar `FakeRepositories.kt` y agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/`

## 2. Persistencia local Room v2 → v3 (`pfm-data`)

- [x] 2.1 Agregar columna `kind` a `TransactionEntity` y `TransactionMapper`, crear `TransactionTemplateEntity`, `TransactionTemplateDao`, `TransactionTemplateMapper`, `RoomTransactionTemplateRepository` y `MIGRATION_2_3` en `PfmDatabaseMigrations`; actualizar `PfmDatabase` a `version = 3`, enlazar en `DataModule` y `RepositoryModule`, generar `app/schemas/.../3.json` con `./gradlew :app:kspDebugKotlin` y agregar pruebas en `TransactionTemplateMapperTest.kt`

## 3. Alta con modalidades y plantillas (`pfm-transactions`)

- [x] 3.1 Ampliar `TransactionEntryViewModel`, `TransactionFormSection` y `TransactionListSection` con modalidades (`Estándar`, `Venta`, `Bono`, `Préstamo`) y crear `TransactionTemplatesSection` (guardar, prellenar, aplicar y desactivar plantillas `Una vez` / `Frecuente` / `Recurrente`); agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y pruebas en `TransactionEntryViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `transaction-templates-and-kinds` hacia `main` sin fusionarlo.
- Archivar el cambio `transaction-templates-and-kinds` una vez revisado y fusionado el PR.
