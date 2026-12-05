# account-ledger Specification

## Purpose

Gestiona el catálogo local de cuentas y créditos, sus reglas de identidad y su baja lógica sin perder historial de movimientos.

## Requirements

### Requirement: Account identity follows type rules
The system SHALL require a non-empty name and alias within 60 characters for every account. Last four digits SHALL be accepted only for debit and credit card accounts, and MUST be empty or exactly four numeric digits.

#### Scenario: Last four digits on cash account
- **WHEN** the person saves a cash account with last four digits
- **THEN** the system rejects the save because only debit and credit card accounts accept last four digits

#### Scenario: Valid credit card with last four digits
- **WHEN** the person saves a credit card account with a name, alias and four numeric digits
- **THEN** the account is persisted and can be queried as active

### Requirement: Account balances and dates stay non-negative and in range
The system SHALL reject negative initial or current balances, negative debts, negative minimum payments or negative annual interest rates. Optional cutoff day and payment due day MUST stay between 1 and 31.

#### Scenario: Negative initial debt
- **WHEN** the person attempts to save an account with a negative initial debt
- **THEN** the system rejects the operation

#### Scenario: Cutoff day outside valid range
- **WHEN** the person attempts to save a credit card with cutoff day 32
- **THEN** the system rejects the operation

### Requirement: Deactivating an account preserves history
The system SHALL deactivate an account by marking it inactive instead of deleting it, keeping existing movements linked to that account intact.

#### Scenario: Deactivate account with movements
- **WHEN** an active account with recorded movements is deactivated
- **THEN** the account is excluded from active account lists while its historical movements remain readable
