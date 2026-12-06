# Proposal

## Why

Actualmente el tipo de cambio USD/MXN solo puede capturarse manualmente en Opciones y no existe cliente HTTP para consultar el snapshot diario de Frankfurter (`USD`, `JPY`, `CAD` frente a `MXN`) definido en `openapi/pfm.openapi.yaml`. Además, la sección de Estrategias solo muestra recomendaciones locales y aún carece del lector en línea de fuentes educativas de lista cerrada exigido por `AGENTS.md` (`pfm-recommendations`).

## What Changes

- **Capa de red y dependencias (`pfm-platform`, `pfm-data`)**:
  - Incorporar OkHttp (Apache 2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts`, y declarar el permiso `android.permission.INTERNET` en `AndroidManifest.xml`.
  - Crear `NetworkModule` (Hilt) con `OkHttpClient` con timeouts explícitos y `Json` tolerante a campos desconocidos.
  - Implementar `FrankfurterExchangeRateClient` contra `GET https://api.frankfurter.app/latest?from=MXN&to=USD,JPY,CAD` validando el contrato `ExchangeRateSnapshot` (`base == "MXN"`, `date`, tasas positivas `USD`, `JPY`, `CAD`) y calculando la tasa `1 USD -> MXN` para mantener compatibilidad con los cálculos existentes.
  - Ampliar `AppPreferences` y `DataStorePreferencesRepository` para persistir las tasas `USD`, `JPY` y `CAD` respecto a `MXN` junto con `exchangeRateDate` y `lastExchangeRateUpdate`. Si la consulta de red falla, se conserva el último snapshot guardado sin sobrescribirlo.
  - Implementar `AllowlistedEducationalReaderClient` con lista cerrada de hosts educativos autorizados, extracción de texto legible desde HTML y rechazo estricto de cualquier URL fuera de la lista cerrada.
- **Dominio (`pfm-domain`)**:
  - Nuevos modelos `ExchangeRateSnapshot`, `EducationalSource`, `EducationalArticle` y `OnlineFetchResult`.
  - Nuevos repositorios `ExchangeRateRepository` y `EducationalReaderRepository`.
  - Nuevos casos de uso `RefreshExchangeRatesUseCase` (consulta Frankfurter y persiste el snapshot si es válido, manteniendo el anterior en caso de fallo), `GetEducationalSourcesUseCase` y `ReadEducationalSourceUseCase` (valida que la fuente pertenezca a la lista cerrada antes de leer).
- **Worker diario y Opciones (`pfm-platform`, `pfm-settings`)**:
  - Crear `ExchangeRateSyncWorker` (`HiltWorker`) y programarlo diariamente con WorkManager (`NetworkType.CONNECTED`) desde `ExchangeRateWorkScheduler` y `PfmApplication`.
  - Ampliar `OptionsScreen` y `OptionsViewModel` (extrayendo modelos/helpers a `OptionsUiModels.kt` para respetar el límite de 500 líneas) con botón manual «Actualizar tipo de cambio», estado de carga, visualización de tasas `USD`, `JPY` y `CAD` con fecha del snapshot y mensaje de respaldo si la consulta falla.
- **Lector en línea en Estrategias (`pfm-recommendations`)**:
  - Crear `EducationalReaderSection.kt` dentro de `StrategiesScreen` y extender `StrategiesViewModel` con la lista cerrada de lecturas educativas y un diálogo/hoja de lectura en la app (cargando, contenido legible con fuente y fecha, error sin red con reintento) manteniendo visible el aviso de que es material educativo y no asesoría financiera personalizada.
- **Documentación e i18n**:
  - Cadenas nuevas en `values/strings.xml` y `values-en/strings.xml`.
  - Actualizar `README.md` y `README.en.md` en la sección de Opciones para documentar la actualización diaria y manual de tipo de cambio vía Frankfurter.

## Capabilities

### New Capabilities

- `exchange-rates`: consulta diaria y manual de tasas `USD`, `JPY` y `CAD` frente a `MXN` mediante Frankfurter, con persistencia del snapshot más reciente y respaldo automático al snapshot anterior ante fallos de red.
- `educational-reader`: lector en línea dentro de Estrategias restringido a una lista cerrada de fuentes educativas de finanzas personales, con aviso explícito de material educativo y manejo sin conexión.

### Modified Capabilities

- `local-preferences`: persiste el snapshot completo de tipo de cambio (`USD`, `JPY`, `CAD` y fecha de cotización) junto a la tasa `USD/MXN` y su marca de tiempo.
- `debt-and-savings-strategies`: incorpora el acceso al lector en línea de lista cerrada manteniendo el aviso visible de material educativo.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/repository`, `domain/usecase`, `data/remote`, `data/preferences`, `data/repository`, `di`, `worker`, `presentation/options`, `presentation/recommendations`, `res/values*/strings.xml`, `AndroidManifest.xml`, `build.gradle.kts`, pruebas en `app/src/test`), `gradle/libs.versions.toml`, `README.md` y `README.en.md`.
- Sin cambios de esquema en Room (se mantiene `version = 3`).
- Nueva dependencia libre verificada: `com.squareup.okhttp3:okhttp` (Apache 2.0) y `com.squareup.okhttp3:mockwebserver` solo para `testImplementation` (Apache 2.0).
