# Tasks

## 1. Dominio del panel (`pfm-domain`)

- [x] 1.1 Crear `DashboardSummary` en `domain/model/` y `ObserveDashboardSummaryUseCase` en `domain/usecase/` que combine cuentas activas, movimientos del mes actual y preferencias (`usdExchangeRate`) para calcular liquidez total, deuda total, balance neto e ingresos/gastos mensuales excluyendo `TRANSFER`; agregar pruebas unitarias en `app/src/test` y verificar con `./gradlew :app:testDebugUnitTest`

## 2. Opciones y preferencias persistentes (`pfm-settings`)

- [x] 2.1 Conectar `OptionsViewModel` y `OptionsScreen` con `PreferencesRepository` y `UpdatePreferencesUseCase` para persistir tema (`Paper`/`Ink`/`Carbon`), ingreso mensual y tipo de cambio USD/MXN en DataStore, manteniendo el tema global en `MainActivity`; agregar recursos de texto en `values/strings.xml` y `values-en/strings.xml` y pruebas unitarias de `OptionsViewModel`

## 3. Gestión de cuentas (`pfm-accounts`)

- [x] 3.1 Evolucionar `AccountsViewModel` y `AccountsScreen` (reemplazando `AccountIdentityScreen`) para listar cuentas activas con saldo/deuda, crear/editar cuentas respetando alias obligatorio y últimos 4 dígitos solo en débito y crédito, y desactivar cuentas sin borrar historial; agregar pruebas unitarias de `AccountsViewModel`

## 4. Alta y consulta filtrable de movimientos (`pfm-transactions`)

- [x] 4.1 Evolucionar `TransactionEntryViewModel` y `TransactionEntryScreen` para registrar ingresos, gastos y traspasos con fecha editable, cuenta origen/destino y categoría activa vía `AddTransactionUseCase`, y mostrar la lista de movimientos filtrable por tipo, cuenta, categoría y texto en concepto vía `QueryTransactionsUseCase`; agregar pruebas unitarias de `TransactionEntryViewModel`

## 5. Panel financiero y navegación (`pfm-dashboard`)

- [x] 5.1 Crear `DashboardViewModel` y `DashboardScreen` mostrando liquidez total, deuda total, balance neto, resumen mensual sin traspasos y listado resumido de cuentas activas con estado vacío cuando no haya cuentas; conectar todas las pantallas en `PfmApp.kt` y `MainActivity.kt` y agregar pruebas unitarias de `DashboardViewModel`

## 6. Verificación integral

- [x] 6.1 Ejecutar `npx openspec validate --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `core-screens-wiring` hacia `main` sin fusionarlo.
- Archivar el cambio `core-screens-wiring` una vez revisado y fusionado el PR.
