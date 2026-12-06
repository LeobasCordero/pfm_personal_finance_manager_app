# Design

## Context

`PfmDatabase` está actualmente en `version = 2` con migración explícita `MIGRATION_1_2` y exportación de esquemas habilitada (`app/schemas/`). `Transaction` solo tiene `TransactionType` (`EXPENSE`, `INCOME`, `TRANSFER`). `ObserveFinancialReportUseCase`, `ObserveFinancialChartsUseCase` y `GenerateSavingsSuggestionsUseCase` agregan movimientos `INCOME` como ingreso operativo.

## Goals / Non-Goals

- **Goals**:
  - Añadir `TransactionKind` (`STANDARD`, `SALE`, `BONUS`, `LOAN`) sin romper la compatibilidad con los movimientos existentes.
  - Garantizar que `TransactionKind.LOAN` actualiza el saldo de la cuenta pero nunca se suma al ingreso operativo en reportes, gráficos ni sugerencias.
  - Persistir plantillas (`ONE_TIME`, `FREQUENT`, `RECURRING`) en Room v3 con `MIGRATION_2_3` explícita y esquema `3.json`.
  - Integrar la selección de modalidad y el flujo de plantillas (guardar, prellenar, aplicar, desactivar) en `presentation/transactions/` manteniendo cada archivo por debajo de 500 líneas.
- **Non-Goals**:
  - No ejecutar creación automática silenciosa de movimientos recurrentes en segundo plano sin confirmación del usuario (las plantillas recurrentes se aplican desde el alta o sirven como plantilla rápida).

## Decisions

1. **Separación de `TransactionType` y `TransactionKind`**:
   - `TransactionType` (`EXPENSE`, `INCOME`, `TRANSFER`) sigue gobernando el efecto contable sobre los saldos/deudas de cuenta.
   - `TransactionKind` (`STANDARD`, `SALE`, `BONUS`, `LOAN`) clasifica la naturaleza financiera del movimiento. Un préstamo recibido (`INCOME` + `LOAN`) incrementa el saldo de la cuenta destino pero se excluye explícitamente del ingreso operativo (`transaction.isOperatingIncome`: `type == INCOME && kind != LOAN`).
2. **Migración Room `MIGRATION_2_3`**:
   - `ALTER TABLE transactions ADD COLUMN kind TEXT NOT NULL DEFAULT 'STANDARD'`
   - `CREATE TABLE IF NOT EXISTS transaction_templates (...)` con llaves foráneas a `accounts` y `categories` e índices consistentes con `TransactionEntity`.
3. **Plantillas `ONE_TIME`**:
   - `ApplyTransactionTemplateUseCase` delega la creación del movimiento en `AddTransactionUseCase` y, solo si el alta resulta `DomainResult.Success` y `template.frequency == TemplateFrequency.ONE_TIME`, marca la plantilla como inactiva.

## Risks / Trade-offs

- **Consultas `@RawQuery` existentes en `TransactionDao`**: al agregar la columna `kind` con `DEFAULT 'STANDARD'` en `transactions`, las consultas `SELECT * FROM transactions ...` leen automáticamente la nueva columna y el `PfmTypeConverters` la mapea a `TransactionKind`.
