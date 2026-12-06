# local-preferences Specification

## Purpose

Persiste de forma local las preferencias generales de la aplicación sin exponer secretos ni claves de API en almacenamiento en claro.

## Requirements

### Requirement: General preferences persist locally
The system SHALL store and emit updates for theme mode, monthly income, USD to MXN exchange rate, latest Frankfurter snapshot rates (`USD`, `JPY`, `CAD` per `MXN`) and quote date, exchange rate update timestamp, last reconciled year-month, local reminder settings (enabled, lead days, hour and minute), backup schedule settings (enabled, hour and minute) and lock-on-resume state.

#### Scenario: Update theme and monthly income
- **WHEN** the theme mode and monthly income are updated
- **THEN** subsequent reads return the saved theme mode and monthly income

#### Scenario: Update reminder and backup schedule preferences
- **WHEN** the person enables reminders with 5 lead days at 08:30, sets a backup schedule at 22:00 and enables lock-on-resume
- **THEN** subsequent reads return the saved reminder, backup schedule and lock-on-resume values

#### Scenario: Persist Frankfurter exchange rate snapshot
- **WHEN** a valid Frankfurter snapshot with `USD`, `JPY`, `CAD` rates and a quote date is persisted
- **THEN** subsequent reads emit the saved snapshot rates, quote date, timestamp and derived `usdToMxnRate`

### Requirement: Numeric preferences reject invalid values
The system SHALL reject a negative monthly income, a zero or negative USD to MXN exchange rate, lead days outside 0 to 30, hours outside 0 to 23 and minutes outside 0 to 59.

#### Scenario: Zero exchange rate
- **WHEN** an attempt is made to save a USD exchange rate of zero
- **THEN** the system rejects the update and keeps the previous rate

#### Scenario: Lead days out of range
- **WHEN** an attempt is made to save payment reminder lead days greater than 30 or less than 0
- **THEN** the system rejects the update and keeps the previous configuration

### Requirement: Plain preferences never store secrets
The system SHALL NOT store API keys, tokens or passwords in the general preferences store.

#### Scenario: Preferences schema inspection
- **WHEN** general preferences are persisted
- **THEN** only non-sensitive configuration keys are written
