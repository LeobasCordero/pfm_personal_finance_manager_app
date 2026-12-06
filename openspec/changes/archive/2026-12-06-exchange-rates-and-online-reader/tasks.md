# Tasks

## 1. Plataforma y dependencias de red (`pfm-platform`)

- [x] 1.1 Agregar `okhttp` y `okhttp-mockwebserver` (Apache 2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts`, y declarar `android.permission.INTERNET` en `app/src/main/AndroidManifest.xml`

## 2. Dominio de tipo de cambio y lector educativo (`pfm-domain`)

- [x] 2.1 Ampliar `AppPreferences` y `PreferencesRepository` con snapshot de tasas (`usdPerMxn`, `jpyPerMxn`, `cadPerMxn`, `exchangeRateDate`), crear `ExchangeRateModels.kt`, `EducationalReaderModels.kt`, `ExchangeRateRepository`, `EducationalReaderRepository`, `RefreshExchangeRatesUseCase`, `GetEducationalSourcesUseCase` y `ReadEducationalSourceUseCase`, actualizar `FakeRepositories.kt` y agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/`

## 3. Capa de red y persistencia de preferencias (`pfm-data`)

- [x] 3.1 Actualizar `DataStorePreferencesRepository` para persistir el snapshot de tasas, crear `NetworkModule`, `FrankfurterExchangeRateClient`, `AllowlistedEducationalReaderClient`, `HtmlTextExtractor`, enlazar repositorios en `RepositoryModule` y agregar pruebas con `MockWebServer` en `app/src/test/java/app/pfm/finance/data/`

## 4. Worker diario y pantalla de Opciones (`pfm-platform`, `pfm-settings`)

- [x] 4.1 Crear `ExchangeRateSyncWorker` y `ExchangeRateWorkScheduler` (programado diariamente en `PfmApplication`), extraer `OptionsUiModels.kt` de `OptionsViewModel.kt`, conectar el refresco manual y visualización del snapshot `USD`/`JPY`/`CAD` en `OptionsScreen`, actualizar cadenas en `values/strings.xml` y `values-en/strings.xml`, actualizar `README.md` y `README.en.md`, y ampliar `OptionsViewModelTest.kt`

## 5. Lector en línea de lista cerrada en Estrategias (`pfm-recommendations`)

- [x] 5.1 Ampliar `StrategiesViewModel` y `StrategiesScreen` con `EducationalReaderSection.kt` (lista cerrada de fuentes educativas, diálogo/hoja de lectura en la app con carga/contenido/error/reintento y aviso visible de material educativo), agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y pruebas en `StrategiesViewModelTest.kt`

## 6. Verificación integral

- [x] 6.1 Ejecutar `openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `exchange-rates-and-online-reader` hacia `main` sin fusionarlo.
- Archivar el cambio `exchange-rates-and-online-reader` una vez revisado y fusionado el PR.
