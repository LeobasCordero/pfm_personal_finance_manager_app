# ledger-shell Specification

## Purpose

La app abre como un libro de cuentas: el alta es la primera página, el índice lleva al resto y el tema se mantiene en un solo acento.

## Requirements

### Requirement: The app opens on the movement entry
The system SHALL show the movement entry as the start destination. Reopening the app or recreating the activity SHALL return to that destination instead of restoring the last section.

#### Scenario: Fresh launch
- **WHEN** the person opens the app
- **THEN** the visible screen is the movement entry

#### Scenario: Return from another section after recreation
- **WHEN** the activity is recreated after the person had opened another section
- **THEN** the visible screen is the movement entry

### Requirement: An index reaches the other sections
The system SHALL offer an index to the dashboard, accounts, charts, report, strategies, goals and options. All index sections (entry, dashboard, accounts, charts, report, strategies, goals and options) SHALL display their connected screens.

#### Scenario: Open options from the index
- **WHEN** the person chooses options in the index
- **THEN** the options screen is shown with persisted preferences

#### Scenario: Open dashboard from the index
- **WHEN** the person chooses dashboard in the index
- **THEN** the financial dashboard screen is shown with current liquidity and debt totals

#### Scenario: Open charts from the index
- **WHEN** the person chooses charts in the index
- **THEN** the financial charts screen is shown with Vico charts or an empty state when there is no data

#### Scenario: Open strategies from the index
- **WHEN** the person chooses strategies in the index
- **THEN** the debt and savings strategies screen is shown

#### Scenario: Open report from the index
- **WHEN** the person chooses report in the index
- **THEN** the monthly and annual financial report screen with export actions is shown

#### Scenario: Open goals from the index
- **WHEN** the person chooses goals in the index
- **THEN** the savings goals screen with local plans, contribution history and period reminders is shown

### Requirement: Three ledger themes share one accent
The system SHALL offer paper, ink and carbon themes. Each theme SHALL use neutral surfaces and one accent. The selected theme SHALL persist across app restarts in local preferences.

#### Scenario: Switch to ink
- **WHEN** the person selects the ink theme
- **THEN** the surrounding screens use the ink palette and the selection is persisted for subsequent launches

### Requirement: The visible name is not translated
The system SHALL show the name Personal Financial Manager in the launcher and in both Spanish and English resources.

#### Scenario: English resources
- **WHEN** the device language is English
- **THEN** the application name remains Personal Financial Manager
