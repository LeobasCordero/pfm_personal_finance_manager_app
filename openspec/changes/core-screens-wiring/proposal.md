# Proposal

## Why

La capa de dominio y la persistencia local en Room y DataStore (`domain-local-persistence`) ya están implementadas y probadas, pero las pantallas del shell (`Alta`, `Cuentas`, `Panel`, `Opciones`) siguen desacopladas y solo validan formato en memoria. Hace falta conectar las cuatro pantallas principales a los casos de uso y repositorios reales para que la persona pueda dar de alta cuentas, registrar y consultar movimientos con filtros, ver su liquidez y deuda real en el panel, y persistir sus preferencias locales.

## What Changes

- **Panel (`pfm-dashboard` + `pfm-domain`)**: Nuevo caso de uso `ObserveDashboardSummaryUseCase` que calcula liquidez total en MXN (débito + efectivo + inversión, convirtiendo USD con `usdExchangeRate`), deuda total en MXN (crédito + préstamo + hipoteca), balance neto y totales de ingresos y gastos del mes actual excluyendo `TRANSFER` para evitar doble conteo. Nueva pantalla `DashboardScreen` y `DashboardViewModel` reemplazando el placeholder del panel.
- **Cuentas (`pfm-accounts`)**: Evolución de `AccountsScreen` y `AccountsViewModel` para listar cuentas activas con saldo/deuda actual, crear o editar cuentas (nombre, alias obligatorio, tipo, moneda, saldo o deuda inicial, últimos 4 dígitos visibles y aceptados solo en débito y crédito, día de corte, día límite de pago, pago mínimo y tasa anual) y dar de baja cuentas conservando el historial.
- **Movimientos (`pfm-transactions`)**: Evolución de `TransactionEntryScreen` y `TransactionEntryViewModel` para elegir tipo (`EXPENSE`, `INCOME`, `TRANSFER`), cuenta origen, cuenta destino (en traspasos), categoría activa filtrada por tipo, fecha editable (valor inicial hoy, permitiendo registros atrasados), monto y concepto, guardando vía `AddTransactionUseCase`. Incorporación de lista de movimientos con filtros combinados (tipo, cuenta, categoría y búsqueda en concepto) respaldada por `QueryTransactionsUseCase`.
- **Opciones (`pfm-settings`)**: Conexión de `OptionsViewModel` y `OptionsScreen` con `PreferencesRepository` y `UpdatePreferencesUseCase` para persistir el tema (`Paper`, `Ink`, `Carbon`), ingreso mensual y tipo de cambio USD/MXN en DataStore, reflejando el tema guardado en `PfmTheme` al iniciar la app.
- **i18n y pruebas**: Textos visibles nuevos en `values/strings.xml` y `values-en/strings.xml`, y pruebas unitarias para `ObserveDashboardSummaryUseCase` y los ViewModels conectados.

## Capabilities

### New Capabilities

- `financial-dashboard`: cálculo y presentación del resumen financiero (liquidez total, deuda total, balance neto y resumen mensual de ingresos y gastos sin mezclar traspasos) a partir de cuentas activas, movimientos y tipo de cambio vigente.

### Modified Capabilities

- `ledger-shell`: el tema seleccionado persiste en DataStore entre sesiones y el panel financiero reemplaza la sección pendiente en el índice principal.

## Impact

- Módulos afectados: `:app` (paquetes `domain/model`, `domain/usecase`, `presentation/dashboard`, `presentation/accounts`, `presentation/transactions`, `presentation/options`, `presentation/PfmApp.kt`, `MainActivity.kt`, `res/values*/strings.xml` y pruebas unitarias en `app/src/test`).
- Sin nuevas dependencias externas ni cambios de esquema en Room (`version = 1` se mantiene intacta).
- Sin cambios en instalación, arranque, CI ni MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
