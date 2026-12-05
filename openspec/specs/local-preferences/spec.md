# local-preferences Specification

## Purpose

Persiste de forma local las preferencias generales de la aplicación sin exponer secretos ni claves de API en almacenamiento en claro.

## Requirements

### Requirement: General preferences persist locally
The system SHALL store and emit updates for theme mode, monthly income, USD to MXN exchange rate, exchange rate update timestamp and last reconciled year-month.

#### Scenario: Update theme and monthly income
- **WHEN** the theme mode and monthly income are updated
- **THEN** subsequent reads return the saved theme mode and monthly income

### Requirement: Numeric preferences reject invalid values
The system SHALL reject a negative monthly income and SHALL reject a zero or negative USD to MXN exchange rate.

#### Scenario: Zero exchange rate
- **WHEN** an attempt is made to save a USD exchange rate of zero
- **THEN** the system rejects the update and keeps the previous rate

### Requirement: Plain preferences never store secrets
The system SHALL NOT store API keys, tokens or passwords in the general preferences store.

#### Scenario: Preferences schema inspection
- **WHEN** general preferences are persisted
- **THEN** only non-sensitive configuration keys are written
