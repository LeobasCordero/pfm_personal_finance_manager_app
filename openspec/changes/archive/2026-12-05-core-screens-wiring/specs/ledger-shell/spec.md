# Spec Delta

## MODIFIED Requirements

### Requirement: An index reaches the other sections
The system SHALL offer an index to the dashboard, accounts, charts, report, strategies, goals and options. Sections that are not yet implemented (charts, report, strategies and goals) SHALL say that they are completed later, while entry, dashboard, accounts and options SHALL display their connected screens.

#### Scenario: Open options from the index
- **WHEN** the person chooses options in the index
- **THEN** the options screen is shown with persisted preferences

#### Scenario: Open dashboard from the index
- **WHEN** the person chooses dashboard in the index
- **THEN** the financial dashboard screen is shown with current liquidity and debt totals

### Requirement: Three ledger themes share one accent
The system SHALL offer paper, ink and carbon themes. Each theme SHALL use neutral surfaces and one accent. The selected theme SHALL persist across app restarts in local preferences.

#### Scenario: Switch to ink
- **WHEN** the person selects the ink theme
- **THEN** the surrounding screens use the ink palette and the selection is persisted for subsequent launches
