# transaction-templates Specification

## Purpose

Permite guardar, prellenar, aplicar y desactivar plantillas de movimientos (una vez, frecuente o recurrente) respetando los límites de captura.

## Requirements

### Requirement: Transaction templates support one-time, frequent and recurring frequencies
The system SHALL allow saving active transaction templates with a non-empty name within 60 characters, a concept within 120 characters, a positive amount, a movement type and kind, a frequency (`ONE_TIME`, `FREQUENT`, `RECURRING`) and an optional day of month (1 to 31) for recurring templates.

#### Scenario: Save recurring template with valid day of month
- **WHEN** a recurring template is saved with a valid name, amount, account, category and day of month 15
- **THEN** the template is persisted and listed among active templates

#### Scenario: Reject template with invalid day of month
- **WHEN** a recurring template is saved with day of month 35
- **THEN** the system rejects the save and leaves persisted templates unchanged

### Requirement: Applying a template records the movement and deactivates one-time templates
The system SHALL record a movement via the standard transaction use case when a template is applied, and SHALL automatically deactivate the template if its frequency is `ONE_TIME` while keeping `FREQUENT` and `RECURRING` templates active.

#### Scenario: Apply one-time template
- **WHEN** an active one-time template is applied on a chosen date
- **THEN** the movement is recorded, account balances update atomically and the template is marked inactive

#### Scenario: Apply frequent template
- **WHEN** an active frequent template is applied
- **THEN** the movement is recorded and the template remains active for future use
