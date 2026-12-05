# capture-limits Specification

## Purpose

Los campos de captura y la conversión de dinero rechazan valores que el resto de la app no debe guardar.

## Requirements

### Requirement: Movement amount is positive
The system SHALL reject a movement amount that is negative, zero, or not a number. MXN, USD and CAD SHALL accept at most two decimal places. JPY SHALL accept no decimal places.

#### Scenario: Negative paste
- **WHEN** the person pastes a minus sign into an amount field
- **THEN** the field keeps its previous value

#### Scenario: Yen decimals
- **WHEN** the currency is JPY and the text contains a decimal separator
- **THEN** the field rejects that edit

#### Scenario: Zero amount
- **WHEN** the person checks the format of an amount equal to zero
- **THEN** the system reports that the amount must be greater than zero

### Requirement: Text stops at its maximum
The system SHALL cut a text field when it reaches its maximum. Name and alias maximum is 60. Category maximum is 60. Concept and goal purpose maximum is 120.

#### Scenario: Long alias paste
- **WHEN** the person pastes an alias longer than 60 characters
- **THEN** the field keeps only the first 60 characters

### Requirement: Integers stay inside their range
The system SHALL accept only integers inside the configured range for cutoff day, payment day, reminder lead days, hour and minute. A minus sign SHALL NOT enter the field.

#### Scenario: Lead days above the range
- **WHEN** the person checks a lead-day value of 29
- **THEN** the system reports that the value is outside the range

### Requirement: Last four digits are four numbers
The system SHALL accept an empty last-four field or exactly four digits. Letters, signs and a fifth digit SHALL NOT enter the field.

#### Scenario: Fifth digit
- **WHEN** the person types a fifth digit into the last-four field
- **THEN** the field stays at four digits

### Requirement: Money converts to minor units
The system SHALL represent domain amounts as BigDecimal and persistable amounts as a non-negative Long in minor units. MXN, USD and CAD use two minor units. JPY uses zero. A foreign amount SHALL convert to MXN minor units with the supplied rate.

#### Scenario: MXN minor units
- **WHEN** the amount is 10.50 MXN
- **THEN** the minor-unit value is 1050

#### Scenario: Extra yen scale
- **WHEN** the amount is 100.5 JPY
- **THEN** the conversion fails because the yen does not accept decimals
