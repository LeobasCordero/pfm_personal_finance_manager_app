# financial-charts Specification

## Purpose

Muestra gráficos Vico del estado financiero local (flujo mensual de ingresos vs. gastos, liquidez vs. deuda y gastos por categoría) y un estado vacío cuando no hay datos registrados.

## Requirements

### Requirement: Charts display an empty state when no financial data exists
The system SHALL display an empty state message instead of chart canvases when there are no non-zero account balances or debts and no operating income or expense transactions in the selected range.

#### Scenario: Fresh database with no balances or transactions
- **WHEN** the person opens the charts section with no active balances, debts or operating transactions
- **THEN** the screen displays the empty state message and no chart series are rendered

### Requirement: Monthly cash flow chart separates income and expenses without transfers
The system SHALL compute monthly income and operating expense totals in MXN for the selected range (6 or 12 months), converting USD amounts with the configured exchange rate and excluding transfers from both series.

#### Scenario: Transfer between accounts does not inflate income or expenses
- **WHEN** a transfer transaction exists alongside income and expense transactions in a month
- **THEN** the monthly cash flow series includes only operating income and expenses and ignores the transfer

### Requirement: Balance versus debt and category expense breakdowns reflect local data
The system SHALL compute total liquidity versus total debt in MXN across active accounts and rank operating expenses by category with amounts and percentages for the selected period.

#### Scenario: Expenses across multiple categories
- **WHEN** operating expenses exist in two or more categories during the selected period
- **THEN** the category breakdown orders categories by descending MXN amount and calculates each category share
