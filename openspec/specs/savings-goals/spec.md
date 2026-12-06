# savings-goals Specification

## Purpose

Gestiona metas de ahorro locales con plan mensual basado en los datos financieros del dispositivo, historial de abonos y recordatorio cuando el periodo actual no tiene abono.

## Requirements

### Requirement: Savings goals enforce capture limits and preserve history on deactivation
The system SHALL require a non-empty goal name within 60 characters, an optional purpose within 120 characters, and a positive target amount valid for the goal currency. Deactivating a goal SHALL mark it inactive without deleting its contribution history.

#### Scenario: Create valid savings goal
- **WHEN** the person saves a goal with a valid name, purpose and positive target amount
- **THEN** the goal is persisted and shown in the active goals list

#### Scenario: Reject non-positive target amount
- **WHEN** the person attempts to save a goal with target amount zero
- **THEN** the system rejects the save and leaves persisted goals unchanged

#### Scenario: Deactivate goal with contributions
- **WHEN** an active goal with recorded contributions is deactivated
- **THEN** the goal disappears from active goals while its contribution records remain stored

### Requirement: Goal contributions track progress and period reminder
The system SHALL record positive contributions with an editable date and optional note within 120 characters, compute total saved amount, remaining amount and progress percentage, and flag a reminder whenever an active incomplete goal has no contribution in the current calendar month.

#### Scenario: Incomplete goal without contribution this month
- **WHEN** an active incomplete goal has no contribution dated in the current calendar month
- **THEN** the system flags a period contribution reminder for that goal

#### Scenario: Recording a contribution in the current month clears the reminder
- **WHEN** a positive contribution dated in the current calendar month is recorded for that goal
- **THEN** saved amount increases, progress updates and the period reminder is cleared

### Requirement: Savings plan uses local financial data
The system SHALL compute a local monthly contribution suggestion and estimated months to reach each incomplete goal using the remaining target amount, optional target date and the local viable monthly savings.

#### Scenario: Goal with target date and viable monthly savings
- **WHEN** an active goal has a remaining amount, a future target date and local viable monthly savings are available
- **THEN** the system displays the suggested monthly contribution and whether it fits within local viable savings
