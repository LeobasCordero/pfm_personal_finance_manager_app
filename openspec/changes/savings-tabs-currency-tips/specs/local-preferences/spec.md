## ADDED Requirements

### Requirement: Preferred currency preference and uniform two-decimal currency formatting
The system SHALL persist a user-selectable preferred currency in local preferences (defaulting to `MXN`), display all monetary amounts across inputs and labels formatted with thousands grouping and two decimal places, and render the currency label smaller than the numeric amount.

#### Scenario: Change preferred currency in Options
- **WHEN** the person selects a new preferred currency in Options
- **THEN** the preference is saved locally and goal/savings equivalents update to display in that currency
