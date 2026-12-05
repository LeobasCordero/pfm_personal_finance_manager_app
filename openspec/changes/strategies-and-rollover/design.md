# Design

## Context

`core-screens-wiring` conectó cuentas, movimientos, panel y preferencias locales. Este cambio agrega inteligencia financiera local sin dependencias externas: priorización de deudas, sugerencias de ahorro y detección de cambio de mes calendario, completando los casos de uso base de `PLAN.md` y conectando `StrategiesRoute` en `PfmApp.kt`.

## Goals / Non-Goals

**Goals:**
- Implementar `GetDebtPaymentRecommendationsUseCase` con soporte para `DebtStrategy.AVALANCHE` y `DebtStrategy.SNOWBALL`, convirtiendo deudas en USD a MXN con `usdToMxnRate` para una comparación homogénea.
- Implementar `GenerateSavingsSuggestionsUseCase` calculando obligaciones (pagos mínimos + gastos del mes excluyendo `TRANSFER`), ahorro viable (`max(0, monthlyIncome - totalObligations)`), tasa de ahorro estimada y top categorías de gasto.
- Implementar `CheckMonthRolloverUseCase` para observar si el mes actual requiere conciliación (`lastReconciledMonth == null || currentMonth > lastReconciledMonth` cuando existen cuentas activas) y ofrecer `confirmCurrentBalances(currentMonth)` que actualiza `lastReconciledMonth` en `PreferencesRepository`.
- Crear `StrategiesViewModel` y `StrategiesScreen` con selector Avalancha/Bola de nieve, lista de deudas priorizadas, bloque de sugerencias de ahorro y aviso explícito de que es material educativo.
- Integrar el banner de conciliación mensual en `DashboardViewModel` y `DashboardScreen` con botón para confirmar saldos actuales.

**Non-Goals:**
- Lector en línea de artículos o feeds externos (se implementará en un cambio posterior con capa de red).
- WorkManager o notificaciones locales programadas de cierre de mes (próxima iteración).
- Gráficos Vico, exportación PDF/CSV/xlsx o metas de ahorro.

## Decisions

- **Ordenamiento Avalancha y Bola de nieve**:
  - Solo entran cuentas activas de tipo pasivo (`CREDIT_CARD`, `LOAN`, `MORTGAGE`) con `currentDebt > 0`.
  - **Avalancha**: primero las cuentas con `annualInterestRate != null` ordenadas de mayor a menor tasa; las que no tienen tasa van después ordenadas de mayor a menor `minimumMonthlyPayment` (en MXN), desempatando por mayor `currentDebt` en MXN.
  - **Bola de nieve**: ordenadas de menor a mayor `currentDebt` en MXN, desempatando por mayor `annualInterestRate` (nulos al final).
- **Cálculo de sugerencias de ahorro**:
  - Toma `monthlyIncome` de `AppPreferences`, los gastos `TransactionType.EXPENSE` del mes actual (excluyendo `TRANSFER`) agrupados por categoría (en MXN), y la suma de `minimumMonthlyPayment` de cuentas pasivas activas con deuda > 0 (en MXN).
  - Calcula `totalMonthlyExpensesMxn`, `totalMinimumPaymentsMxn`, `viableSavingsMxn = (monthlyIncome - totalMonthlyExpensesMxn - totalMinimumPaymentsMxn).coerceAtLeast(BigDecimal.ZERO)` y `topExpenseCategories` ordenadas de mayor a menor gasto con su porcentaje sobre el gasto total.
  - Si `monthlyIncome <= 0`, indica explícitamente que hace falta configurar el ingreso mensual en Opciones.
- **Conciliación de cambio de mes (`CheckMonthRolloverUseCase`)**:
  - Observa cuentas activas y `AppPreferences.lastReconciledMonth`.
  - Requiere conciliación si hay al menos una cuenta activa y `lastReconciledMonth` es `null` o menor que el `YearMonthKey` actual (comparando año y luego mes).
  - Al confirmar desde el Panel, llama a `preferencesRepository.updateLastReconciledMonth(currentMonth)` y el banner desaparece reactivamente.
- **Aviso educativo obligatorio**: `StrategiesScreen` muestra siempre una nota visible indicando que las estrategias y sugerencias son material educativo y no asesoría financiera personalizada.

## Risks / Trade-offs

- **Deudas sin tasa anual capturada** → El criterio de desempate por pago mínimo en Avalancha garantiza un orden determinista sin exigir tasa obligatoria al crear la cuenta.
- **Mantener clases bajo 500 líneas** → Separar modelos en `domain/model/StrategyModels.kt` y `domain/model/MonthRolloverStatus.kt`, y dividir `StrategiesScreen.kt` en componentes pequeños.
