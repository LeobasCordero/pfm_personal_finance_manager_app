# Diseño Técnico

## Modelo y Persistencia (Room v4 → v5)
- `GoalKind` (`GOAL`, `SAVINGS`) en `SavingsGoal` / `savings_goals.kind`.
- `GoalContribution` / `goal_contributions`: columnas `currency`, `converted_amount_minor`, `account_id`, `transaction_id`.
- `TransactionType.SAVINGS`: movimiento origen → destino vinculado a `goalId`, excluido de ingresos/gastos operativos.
- `AppPreferences.preferredCurrency` (`CurrencyCode`, default `MXN`) en DataStore y BackupSnapshot.

## Formato Monetario (`:core:util` y UI)
- `MoneyFormatter.formatAmount(amount)`: siempre 2 decimales con separadores de miles.
- `CurrencyAmountVisualTransformation` en `AmountField` con prefijo de moneda notablemente más pequeño que el monto.
- `FormattedAmountText`: escala de moneda `0.68f` y formato `MoneyFormatter`.

## Gráficos y Reportes
- `ChartRange.SINGLE_MONTH`: agrega `DailyCashFlowPoint` por cada día del mes seleccionado.
- `FinancialProjection`: con ≥ 3 meses registrados calcula promedios y proyección a 3 y 6 meses; con < 3 muestra avance motivacional.
- `GenerateMonthlyHealthTipsUseCase`: reglas determinísticas locales para el resumen mensual.

## Empaquetado APK
- En `app/build.gradle.kts`, tarea/variante que produce `pfm_ver<versionName>.apk` si cambió `versionName` respecto a `main` o `pfm_ver<versionName>_<yyyyMMdd>.apk` si no cambió.
