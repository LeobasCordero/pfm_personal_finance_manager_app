## ADDED Requirements

### Requirement: Savings without expiration and dedicated history tab
The system SHALL support open-ended savings (`GoalKind.SAVINGS`) with no expiration date (`targetDate = null`) and optional target amount, separate from deadline-based goals (`GoalKind.GOAL`), and display all contribution history in a dedicated History tab.

#### Scenario: Create an open-ended saving without expiration date
- **WHEN** the person creates an item of kind `SAVINGS` without a target date
- **THEN** the saving is persisted with `targetDate = null` and shown in the active savings tab

#### Scenario: View contribution history in a separate tab
- **WHEN** the person opens the History tab in Goals and Savings
- **THEN** the system displays recorded contributions filterable by goal or saving, including source account and converted preferred-currency amount

### Requirement: Multi-currency goal contributions linked to a source account
The system SHALL allow selecting the contribution currency and source account when recording a contribution to a goal or saving, converting the amount using stored exchange rates into the goal and preferred currencies, and reflecting the movement in the transaction ledger.

#### Scenario: Record a multi-currency contribution from an active account
- **WHEN** the person records a contribution in a currency different from the preferred currency and selects an active source account
- **THEN** the system converts the contribution using stored exchange rates, updates the source account balance, and records a linked `SAVINGS` transaction visible in the movements list
