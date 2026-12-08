## ADDED Requirements

### Requirement: Monthly financial health tips
The system SHALL compute deterministic local financial health tips for monthly reports based on monthly income, expenses, category concentration, debt vs liquidity, and active goals/savings, and display them in the Monthly Summary tab.

#### Scenario: Monthly summary displays actionable health tips
- **WHEN** the person views the Summary tab of a Monthly report
- **THEN** the system displays financial health tips tailored to the month's recorded data (or an onboarding tip if no movements exist)
