# Spec Delta

## Purpose

Amplía el registro de movimientos para distinguir ventas, bonos y préstamos, asegurando que los préstamos nunca se mezclen con el ingreso operativo.

## MODIFIED Requirements

### Requirement: Recording a movement validates limits and updates balances atomically
The system SHALL reject a movement with a non-positive amount, an invalid currency scale, a concept longer than 120 characters, or an inactive account. Saving an expense or income SHALL update the source account balance or debt atomically with the movement record. Movements SHALL support explicit kinds (`STANDARD`, `SALE`, `BONUS`, `LOAN`) and SHALL exclude `LOAN` movements from operating income totals in reports, charts and savings analyses.

#### Scenario: Expense on debit account
- **WHEN** a positive expense is recorded on an active debit account
- **THEN** the movement is stored and the account current balance decreases by the movement amount

#### Scenario: Expense on credit card account
- **WHEN** a positive expense is recorded on an active credit card account
- **THEN** the movement is stored and the account current debt increases by the movement amount

#### Scenario: Non-positive movement amount
- **WHEN** a movement with amount zero is submitted
- **THEN** the system rejects the movement and leaves account balances unchanged

#### Scenario: Loan disbursement updates balance without inflating operating income
- **WHEN** a loan movement (`kind = LOAN`) is recorded on an active debit account
- **THEN** the debit current balance increases while operating income totals in reports and charts remain unchanged
