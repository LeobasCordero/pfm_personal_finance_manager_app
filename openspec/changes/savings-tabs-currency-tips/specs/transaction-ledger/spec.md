## ADDED Requirements

### Requirement: Savings transaction type with destination account and goal link
The system SHALL support `TransactionType.SAVINGS` in transaction entry, displaying destination account and available goal/saving selectors, transferring funds from source to destination account without counting as operating income or expense, and recording a linked contribution.

#### Scenario: Record a savings movement from transaction entry
- **WHEN** the person selects type `SAVINGS`, picks distinct source and destination accounts and an active goal or saving, and saves
- **THEN** both account balances update via paired legs, a contribution is recorded on the selected goal or saving, and the movement is excluded from operating income and expense totals

### Requirement: Dedicated movements tab, select inputs, and account display
The system SHALL separate the movements list into its own tab apart from transaction entry, render kind, template, and category fields as dropdown selects, and always display the source/destination account alias or name on every movement row.

#### Scenario: Inspect movements in dedicated tab with account info
- **WHEN** the person switches to the Movements tab
- **THEN** each movement displays its account alias or name (including previously deactivated accounts) and amounts formatted to two decimal places with smaller currency labels
