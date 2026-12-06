# Spec Delta

## MODIFIED Requirements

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
