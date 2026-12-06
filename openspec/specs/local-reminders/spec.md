# local-reminders Specification

## Purpose

Evalúa recordatorios financieros locales (vencimientos de pago, metas sin abono en el periodo y conciliación mensual), los programa con WorkManager mediante notificaciones locales y ofrece bloqueo al volver, About y tutorial en Opciones.

## Requirements

### Requirement: Due payment, goal and month-rollover reminders are evaluated locally
The system SHALL evaluate active accounts with positive debt and a configured payment due day within the configured lead days, active incomplete savings goals without a contribution in the current calendar month, and pending month rollover.

#### Scenario: Credit card payment due within lead days
- **WHEN** an active credit card with positive debt has a payment due day within the configured lead days from today
- **THEN** the reminder digest includes that account with the remaining days until due date

#### Scenario: Account without debt is excluded from payment reminders
- **WHEN** an active credit card has a payment due day tomorrow but zero current debt
- **THEN** the reminder digest excludes that account

### Requirement: Local reminders are scheduled with WorkManager without external push
The system SHALL schedule or cancel a daily local WorkManager check according to the persisted reminder toggle and time, and dispatch local Android notifications via NotificationManager when the digest has items.

#### Scenario: Disabling reminders cancels scheduled work
- **WHEN** the person disables local reminders in options
- **THEN** the periodic reminder work is cancelled

### Requirement: Options provide lock-on-resume, About and interactive tutorial
The system SHALL allow enabling lock-on-resume to guard the app after returning from background, viewing About information for Personal Financial Manager, and opening a step-by-step usage tutorial from options.

#### Scenario: Returning from background with lock-on-resume enabled
- **WHEN** lock-on-resume is enabled and the app returns from background
- **THEN** the app presents a lock overlay until unlocked
