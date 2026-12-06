# exchange-rates Specification

## Purpose

Obtiene y persiste un snapshot diario de tasas de cambio (`USD`, `JPY`, `CAD` frente a `MXN`) desde Frankfurter, conservando siempre el último snapshot válido ante fallos de red.

## Requirements

### Requirement: Daily and manual Frankfurter exchange rate sync
The system SHALL fetch latest exchange rates for `USD`, `JPY` and `CAD` against `MXN` from `https://api.frankfurter.app/latest?from=MXN&to=USD,JPY,CAD` via a daily WorkManager job and via a manual refresh action in Options. When a valid snapshot is returned, the system SHALL persist the rates, quote date, timestamp and derived positive `USD` to `MXN` rate.

#### Scenario: Successful Frankfurter snapshot refresh
- **WHEN** a manual or scheduled refresh receives a valid HTTP 200 payload with `base = MXN`, a quote date, and positive `USD`, `JPY` and `CAD` rates
- **THEN** the system persists the snapshot rates, quote date, update timestamp and derived `usdToMxnRate`

#### Scenario: Network or service error preserves previous snapshot
- **WHEN** the Frankfurter request fails with a network error, HTTP 503, or malformed payload
- **THEN** the system keeps the previously persisted exchange rate snapshot unchanged and reports a non-destructive refresh failure
