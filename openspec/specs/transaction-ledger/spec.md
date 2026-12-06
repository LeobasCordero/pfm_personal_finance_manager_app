# transaction-ledger Specification

## Purpose

Registra movimientos financieros con actualización atómica de saldos y deudas, mantiene categorías editables y permite consultas con filtros combinados.

## Requirements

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

### Requirement: Transfers update both accounts without double-counting expenses
The system SHALL require distinct active source and target accounts for a transfer. Recording a transfer SHALL decrease the source account balance and increase the target balance or reduce the target debt in a single atomic operation, marked as a transfer rather than an operating expense.

#### Scenario: Credit card payment from debit account
- **WHEN** a transfer is recorded from a debit account to a credit card account
- **THEN** the debit current balance decreases and the credit card current debt decreases by the transfer amount

#### Scenario: Transfer to the same account
- **WHEN** a transfer specifies the same account as source and target
- **THEN** the system rejects the transfer

### Requirement: Categories are seeded and editable without breaking history
The system SHALL provide an initial set of active expense and income categories on first database creation and SHALL allow creating, editing and deactivating categories within the 60-character name limit.

#### Scenario: First database creation
- **WHEN** the local store is initialized for the first time
- **THEN** default expense and income categories are available for selection

#### Scenario: Deactivate category in use
- **WHEN** a category referenced by existing movements is deactivated
- **THEN** the category is hidden from active pickers while existing movements retain their category reference

### Requirement: Movements support combined filters
The system SHALL filter stored movements by any combination of date range, account, category, movement type, amount range and concept substring, ordered by date descending.

#### Scenario: Filter by account, type and concept text
- **WHEN** a query specifies an account, expense type and a concept fragment
- **THEN** only matching movements are returned in reverse chronological order
