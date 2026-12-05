# Design

## Context

`domain-local-persistence` entregó `AccountRepository`, `CategoryRepository`, `TransactionRepository`, `PreferencesRepository` y los casos de uso de escritura/consulta en `:app`. Las pantallas actuales (`TransactionEntryScreen`, `AccountIdentityScreen`, `OptionsScreen`) solo mantienen estado local efímero y `DashboardRoute` muestra `PendingSection`. Este diseño conecta esas cuatro secciones manteniendo Clean Architecture, MVVM con `StateFlow`, el límite de 500 líneas por clase de Detekt y la separación de responsabilidades por agente (`pfm-domain`, `pfm-dashboard`, `pfm-accounts`, `pfm-transactions`, `pfm-settings`).

## Goals / Non-Goals

**Goals:**
- Calcular el resumen financiero del panel en un caso de uso puro (`ObserveDashboardSummaryUseCase`) combinando cuentas activas, movimientos del mes actual y preferencias (`usdExchangeRate`), sin incluir `TRANSFER` en ingresos ni en gastos operativos.
- Conectar `OptionsViewModel` a `PreferencesRepository` y `UpdatePreferencesUseCase` para que el tema, el ingreso mensual y el tipo de cambio USD/MXN persistan en DataStore.
- Conectar `AccountsViewModel` y `AccountsScreen` a `AccountRepository`, `SaveAccountUseCase` y `DeactivateAccountUseCase`, mostrando últimos 4 dígitos solo para `DEBIT` y `CREDIT_CARD`.
- Conectar `TransactionEntryViewModel` y `TransactionEntryScreen` a `AccountRepository`, `CategoryRepository`, `AddTransactionUseCase` y `QueryTransactionsUseCase` con formulario completo de alta y listado filtrable de movimientos.
- Mantener la navegación en `PfmApp.kt` iniciando siempre en `TransactionEntryRoute` y con cada clase por debajo de 500 líneas.

**Non-Goals:**
- Gráficos Vico (`ChartsRoute`), exportación PDF/CSV/xlsx (`ReportsRoute`), estrategias Avalancha/Bola de nieve (`StrategiesRoute`), metas de ahorro (`GoalsRoute`), escáner de tickets, Google Drive, WorkManager ni servidor MCP.
- Edición o borrado de movimientos ya registrados (se abordará en un cambio posterior si aplica).
- Cambio de esquema Room ni migraciones.

## Decisions

- **Cálculo de liquidez y deuda en `ObserveDashboardSummaryUseCase`**: Combina `AccountRepository.observeActiveAccounts()`, `TransactionRepository.observeTransactions(currentMonthFilter)` y `PreferencesRepository.observePreferences()`. Las cuentas `DEBIT`, `CASH` e `INVESTMENT` suman `currentBalance` a `totalLiquidityMxn`; las cuentas `CREDIT_CARD`, `LOAN` y `MORTGAGE` suman `currentDebt` a `totalDebtMxn`. Los saldos en `USD` se convierten a `MXN` multiplicando por `usdExchangeRate` (escala 2, `RoundingMode.HALF_UP`); otras monedas sin tasa configurada conservan su valor numérico y se muestran en el desglose por cuenta. Los totales mensuales suman solo `INCOME` y `EXPENSE`, excluyendo explícitamente `TRANSFER`.
- **Mapeo directo entre `ThemeMode` y `AppThemeMode`**: `OptionsViewModel` traduce entre el enum de UI (`ThemeMode`) y el de dominio (`AppThemeMode`), observando `PreferencesRepository.observePreferences()` en `viewModelScope` para hidratar el estado inicial y mantener sincronizado `PfmTheme` en `MainActivity`.
- **Separación de componentes UI para respetar el límite de 500 líneas**: Cada pantalla compleja (`AccountsScreen`, `TransactionEntryScreen`, `DashboardScreen`, `OptionsScreen`) se divide en pantalla principal + componentes auxiliares cuando sea necesario (`AccountFormSection`, `TransactionListSection`, etc.), y los ViewModels se inyectan con `hiltViewModel()` dentro de cada ruta en `PfmApp.kt` (excepto `OptionsViewModel` compartido con `MainActivity` para el tema global) para evitar firmas gigantes en `PfmApp`.
- **Fecha de movimiento en `TransactionEntryScreen`**: Campo de fecha en formato `YYYY-MM-DD` inicializado con la fecha local actual (`Clock.System.todayIn(TimeZone.currentSystemDefault())` de `kotlinx-datetime`), editable para permitir registros atrasados con validación de formato ISO.
- **Textos y errores de dominio localizados**: Un helper compartido (`DomainErrorText.kt`) mapea `DomainError` a recursos de `strings.xml` / `values-en/strings.xml`, sin textos hardcodeados en Kotlin.

## Risks / Trade-offs

- **Crecer `PfmApp.kt` al agregar más pantallas** → Inyectar `DashboardViewModel`, `AccountsViewModel` y `TransactionEntryViewModel` dentro de cada `composable<Route>` con `hiltViewModel()`, manteniendo `PfmApp` enfocado en navegación y tema.
- **Pruebas unitarias de ViewModels con `viewModelScope` en JVM** → Usar `kotlinx-coroutines-test` con `StandardTestDispatcher` / `UnconfinedTestDispatcher` y regla `MainDispatcherRule` en `app/src/test`.
- **Estado vacío cuando aún no hay cuentas creadas** → En `TransactionEntryScreen` mostrar un aviso claro indicando que primero debe crear una cuenta en la sección Cuentas, deshabilitando el guardado hasta que exista una cuenta seleccionada.
