# Tareas

- [x] 1. `:core:util` (`MoneyFormatter`) y dominio (`pfm-domain`): `GoalKind`, `TransactionType.SAVINGS`, `AppPreferences.preferredCurrency`, `CurrencyConversion.convertCurrency`, `AddTransactionUseCase`, `RecordGoalContributionUseCase`, `ObserveSavingsGoalsUseCase`, `ObserveFinancialChartsUseCase` (detalle diario + proyección ≥ 3 meses), `GenerateMonthlyHealthTipsUseCase`.
- [x] 2. Datos (`pfm-data`): Room v4 → v5, entities, mappers, DAOs, repositorios, DataStore y backup snapshot.
- [x] 3. Componentes monetarios globales: `CurrencyAmountVisualTransformation`, `AmountField` unificado, `FormattedAmountText` siempre 2 decimales.
- [x] 4. Pantallas UI: `Transactions` (3 tabs, selects, tipo `Ahorro`, cuenta visible), `Goals` (4 tabs: Crear, Metas, Ahorros, Historial + espaciado + abono multimoneda con cuenta), `Accounts` (sin título repetitivo), `Dashboard` (3 tabs), `Charts` (filtro mensual diario + proyección), `Reports` (tips de salud mensual + exportadores), `Options` (moneda preferida).
- [x] 5. Plataforma (`pfm-platform`): nombre APK en Gradle, strings `es`/`en`, READMEs, Detekt, unit tests y APK local.
