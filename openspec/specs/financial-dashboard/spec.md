# financial-dashboard Specification

## Purpose

Calcula y presenta el resumen financiero principal con liquidez total, deuda total, balance neto y totales mensuales de ingresos y gastos sin mezclar traspasos.

## Requirements

### Requirement: Dashboard computes liquidity and debt in MXN
The system SHALL compute total liquidity from active debit, cash and investment accounts and total debt from active credit card, loan and mortgage accounts, converting USD balances and debts to MXN using the persisted exchange rate.

#### Scenario: Mixed MXN and USD active accounts
- **WHEN** active accounts include a MXN debit account, a USD cash account and a MXN credit card with debt
- **THEN** total liquidity equals the MXN debit balance plus the USD cash balance multiplied by the exchange rate, and total debt equals the credit card debt

#### Scenario: No active accounts
- **WHEN** there are no active accounts stored
- **THEN** the dashboard displays zero liquidity, zero debt and an empty-state message

### Requirement: Monthly summary excludes transfers from income and expenses
The system SHALL aggregate current-month income and expense totals exclusively from income and expense movements, excluding transfers so that transfers and credit card payments are never counted as income or operating expenses.

#### Scenario: Month with income, expense and credit card transfer
- **WHEN** the current month contains an income, an expense and a transfer from debit to credit card
- **THEN** monthly income includes only the income movement and monthly expense includes only the expense movement
