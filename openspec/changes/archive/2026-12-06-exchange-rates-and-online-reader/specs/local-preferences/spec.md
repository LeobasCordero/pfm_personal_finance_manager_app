# Spec Delta

## Purpose

Amplía las preferencias locales para conservar las tasas `USD`, `JPY`, `CAD` y la fecha del último snapshot de tipo de cambio.

## MODIFIED Requirements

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
