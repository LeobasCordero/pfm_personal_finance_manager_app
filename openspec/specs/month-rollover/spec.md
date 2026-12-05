# month-rollover Specification

## Purpose

Detecta el inicio de un nuevo mes calendario frente al último mes conciliado y permite confirmar los saldos y deudas reales desde el panel financiero.

## Requirements

### Requirement: Month rollover detects unreconciled calendar month
The system SHALL flag a pending month rollover whenever at least one active account exists and the last reconciled year-month is absent or earlier than the current calendar year-month.

#### Scenario: New calendar month with active accounts
- **WHEN** active accounts exist and the last reconciled month is earlier than the current month
- **THEN** the dashboard displays a month-rollover reconciliation banner

#### Scenario: Current month already reconciled
- **WHEN** the last reconciled month equals the current calendar month
- **THEN** no month-rollover banner is shown

### Requirement: Confirming reconciliation persists the current year-month
The system SHALL allow confirming the current account balances and debts for the month, persisting the current year-month as the last reconciled month in local preferences.

#### Scenario: Person confirms current balances
- **WHEN** the person confirms the month-rollover banner on the dashboard
- **THEN** the current year-month is saved in local preferences and the banner disappears
