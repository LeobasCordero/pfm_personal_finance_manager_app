# Tasks

## 1. Dependencias y configuración Gradle (`pfm-platform`)

- [x] 1.1 Agregar Room (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing`), DataStore (`datastore-preferences`), `kotlinx-datetime` y `kotlinx-coroutines-test` con licencias Apache 2.0 anotadas en `gradle/libs.versions.toml` y conectarlos en `app/build.gradle.kts` con `ksp` y exportación de esquemas Room en `app/schemas`; verificar sincronización con `./gradlew :app:dependencies --configuration debugCompileClasspath`

## 2. Capa de dominio (`pfm-domain`)

- [x] 2.1 Definir los modelos de dominio (`Account`, `AccountType`, `Transaction`, `TransactionType`, `Category`, `CategoryType`, `TransactionFilter`, `AppPreferences`, `YearMonthKey`) y las interfaces de repositorio (`AccountRepository`, `CategoryRepository`, `TransactionRepository`, `PreferencesRepository`) en `app/src/main/java/app/pfm/finance/domain/`; verificar compilación con `./gradlew :app:compileDebugKotlin`
- [x] 2.2 Implementar los casos de uso (`SaveAccountUseCase`, `DeactivateAccountUseCase`, `SaveCategoryUseCase`, `AddTransactionUseCase`, `QueryTransactionsUseCase`, `UpdatePreferencesUseCase`) validando con `CaptureValidator` y `MoneyConverter` de `:core:util`, junto con sus pruebas unitarias cubriendo alias, últimos 4 dígitos solo en débito/crédito, montos positivos, traspasos y preferencias inválidas; verificar con `./gradlew :app:testDebugUnitTest`

## 3. Persistencia local en Room y DataStore (`pfm-data`)

- [x] 3.1 Crear las entidades Room (`AccountEntity`, `CategoryEntity`, `TransactionEntity`), `TypeConverter`s para fechas/enums, `PfmDatabase` (versión 1, `exportSchema = true`, sin `fallbackToDestructiveMigration`), y el callback de semilla inicial de categorías en `data/local/`; verificar generación de esquema en `app/schemas` con `./gradlew :app:kspDebugKotlin`
- [x] 3.2 Implementar `AccountDao`, `CategoryDao` y `TransactionDao` (incluyendo consulta dinámica `@RawQuery` con `SimpleSQLiteQuery` parametrizado y pruebas unitarias del constructor de queries); verificar con `./gradlew :app:testDebugUnitTest`
- [x] 3.3 Implementar `AppPreferencesDataStore` (tema, ingreso mensual, tipo de cambio USD/MXN, última actualización y último mes conciliado, sin secretos), los mappers y las implementaciones de repositorio con actualización atómica `withTransaction` y bindings en `di/DataModule.kt` y `di/DomainModule.kt`; verificar con pruebas unitarias de mappers y `./gradlew :app:testDebugUnitTest`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `domain-local-persistence` hacia `main` sin fusionarlo.
- Archivar el cambio `domain-local-persistence` una vez revisado y fusionado el PR.
