# Proposal

## Why

Con las cuatro pantallas principales ya conectadas a Room y DataStore (`core-screens-wiring`), faltan los tres casos de uso de análisis y cierre mensual definidos en `PLAN.md`: priorización de pago de deudas (Avalancha y Bola de nieve), sugerencias de ahorro a partir del ingreso mensual y gastos por categoría, y detección/conciliación de cambio de mes calendario. Además, la sección `Estrategias` del índice sigue mostrando un placeholder pendiente.

## What Changes

- **Recomendaciones de pago de deuda (`pfm-domain`)**: Nuevo caso de uso `GetDebtPaymentRecommendationsUseCase` que ordena cuentas de pasivo activas con deuda mayor que cero según el método elegido: **Avalancha** (mayor tasa anual `annualInterestRate`, desempatando por mayor pago mínimo cuando falta la tasa) o **Bola de nieve** (menor saldo de deuda `currentDebt` en MXN).
- **Sugerencias de ahorro (`pfm-domain`)**: Nuevo caso de uso `GenerateSavingsSuggestionsUseCase` que cruza el ingreso mensual configurado (`monthlyIncome`), los gastos del mes actual por categoría (excluyendo `TRANSFER`) y la suma de pagos mínimos de deuda, calculando el ahorro mensual viable y señalando las categorías de mayor gasto (fugas).
- **Conciliación de cambio de mes (`pfm-domain` + `pfm-dashboard`)**: Nuevo caso de uso `CheckMonthRolloverUseCase` que compara el mes calendario actual (`YearMonthKey`) con `lastReconciledMonth` en DataStore cuando existen cuentas activas, permitiendo confirmar los saldos y deudas reales actuales (o ajustarlos) y marcar el mes como conciliado.
- **Pantalla de Estrategias (`pfm-recommendations`)**: Nueva `StrategiesScreen` y `StrategiesViewModel` reemplazando `PendingSection` en `StrategiesRoute`, con selector Avalancha / Bola de nieve, lista ordenada de deudas a priorizar, panel de sugerencias de ahorro y aviso visible indicando que el contenido es material educativo.
- **Banner de conciliación en el Panel (`pfm-dashboard`)**: Integración de `CheckMonthRolloverUseCase` en `DashboardViewModel` y `DashboardScreen` mostrando un banner accionable al iniciar un mes nuevo para confirmar saldos y deudas o ir a editarlos en Cuentas.
- **i18n y pruebas**: Textos en `values/strings.xml` y `values-en/strings.xml` y pruebas unitarias para los tres casos de uso y los ViewModels afectados.

## Capabilities

### New Capabilities

- `debt-and-savings-strategies`: priorización de deudas mediante Avalancha y Bola de nieve, análisis de ahorro viable frente a ingreso mensual, pagos mínimos y gastos por categoría, y presentación educativa en la sección Estrategias.
- `month-rollover`: detección de cambio de mes calendario frente al último mes conciliado y confirmación de saldos y deudas reales desde el Panel.

### Modified Capabilities

- `ledger-shell`: la sección Estrategias del índice muestra la pantalla conectada de estrategias de deuda y ahorro en lugar del mensaje pendiente.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/usecase`, `presentation/recommendations`, `presentation/dashboard`, `presentation/PfmApp.kt`, `res/values*/strings.xml` y pruebas unitarias en `app/src/test`).
- Sin nuevas dependencias externas ni cambios de esquema en Room (`version = 1` intacta).
- Sin cambios en instalación, arranque, CI ni MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
