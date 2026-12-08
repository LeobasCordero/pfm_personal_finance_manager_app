## ADDED Requirements

### Requirement: Single-month daily breakdown and 3-month financial projection
The system SHALL provide a single-month filter in Financial Charts showing day-by-day income and expense bars for the selected month, and compute a 3- and 6-month financial projection once at least 3 distinct months of operating activity exist.

#### Scenario: Filter charts by a single month
- **WHEN** the person selects the `1 month` range in Financial Charts
- **THEN** the cash flow chart displays daily income and expense values for every day of the selected month

#### Scenario: Unlock projection with three or more months of data
- **WHEN** at least 3 distinct months have recorded operating movements
- **THEN** the Financial Charts screen displays average monthly figures and projected 3- and 6-month net balance trends
