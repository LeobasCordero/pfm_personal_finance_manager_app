# Spec Delta

## MODIFIED Requirements

### Requirement: An index reaches the other sections
The system SHALL offer an index to the dashboard, accounts, charts, report, strategies, goals and options. Sections that are not yet implemented (charts and goals) SHALL say that they are completed later, while entry, dashboard, accounts, report, strategies and options SHALL display their connected screens.

#### Scenario: Open options from the index
- **WHEN** the person chooses options in the index
- **THEN** the options screen is shown with persisted preferences

#### Scenario: Open dashboard from the index
- **WHEN** the person chooses dashboard in the index
- **THEN** the financial dashboard screen is shown with current liquidity and debt totals

#### Scenario: Open strategies from the index
- **WHEN** the person chooses strategies in the index
- **THEN** the debt and savings strategies screen is shown

#### Scenario: Open report from the index
- **WHEN** the person chooses report in the index
- **THEN** the monthly and annual financial report screen with export actions is shown
