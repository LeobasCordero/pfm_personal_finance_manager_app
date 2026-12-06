# debt-and-savings-strategies Specification

## Purpose

Calcula y presenta recomendaciones locales de pago de deuda (Avalancha y Bola de nieve) y sugerencias de ahorro mensual con enfoque educativo a partir de cuentas, movimientos y preferencias.

## Requirements

### Requirement: Debt recommendations order active liabilities by Avalanche or Snowball
The system SHALL evaluate only active liability accounts with positive debt and order them either by Avalanche (highest annual interest rate first, falling back to highest minimum monthly payment when rate is absent) or by Snowball (lowest current debt in MXN first).

#### Scenario: Avalanche prioritizes highest interest rate
- **WHEN** active liabilities include a card at 48% annual rate, a loan at 18% annual rate, and a card without rate
- **THEN** Avalanche places the 48% card first, the 18% loan second, and the unrated card last

#### Scenario: Snowball prioritizes lowest debt balance
- **WHEN** active liabilities include debts of 12,000 MXN and 3,500 MXN
- **THEN** Snowball places the 3,500 MXN debt first and the 12,000 MXN debt second

#### Scenario: No active debts
- **WHEN** no active liability account has positive debt
- **THEN** the strategies screen displays an empty-debt state message

### Requirement: Savings suggestions compute viable savings and top spending categories
The system SHALL compute viable monthly savings from persisted monthly income minus current-month operating expenses (excluding transfers) and active debt minimum payments, and SHALL rank spending categories by total expense.

#### Scenario: Income covers expenses and minimum payments
- **WHEN** monthly income is 20,000 MXN, monthly operating expenses are 8,000 MXN, transfers are 3,000 MXN, and minimum debt payments are 2,000 MXN
- **THEN** viable monthly savings equals 10,000 MXN and transfers are excluded from operating expenses

#### Scenario: Monthly income not configured
- **WHEN** monthly income is zero
- **THEN** the system reports that monthly income should be configured in options to estimate viable savings

### Requirement: Strategies screen states that content is educational material
The system SHALL display a visible notice in the strategies screen and in its online educational reader clarifying that the debt strategies, savings suggestions and linked articles are educational material rather than personalized financial advice.

#### Scenario: Opening the strategies screen
- **WHEN** the person opens the strategies section
- **THEN** the educational disclaimer notice is visible on screen along with the closed list of educational readings

#### Scenario: Opening an educational reading in-app
- **WHEN** the person opens a reading from the closed list
- **THEN** the reader view displays the educational disclaimer notice alongside the article content
