# financial-reports Specification

## Purpose

Genera resúmenes financieros mensuales y anuales a partir de cuentas y movimientos locales y permite exportarlos a PDF, CSV y XLSX.

## Requirements

### Requirement: Financial report aggregates monthly and annual periods excluding transfers
The system SHALL compute a financial report for a selected monthly or annual period containing total income, total operating expenses, net period balance, current liquidity, current debt, expense breakdown by category and the period's movements, excluding transfers from income and operating expenses.

#### Scenario: Monthly report with income, expense and transfer
- **WHEN** a monthly report is generated for a month containing an income, an expense and a transfer
- **THEN** total income includes only the income, total operating expenses include only the expense, and the movement list includes the period's recorded movements

#### Scenario: Annual report spans all twelve months
- **WHEN** the person switches the report period to annual for a given year
- **THEN** the report aggregates movements from January 1 through December 31 of that year

#### Scenario: Period with no movements
- **WHEN** a selected period has no recorded movements
- **THEN** the report displays zero income and expense totals along with an empty-period state message

### Requirement: Financial report exports to PDF, CSV and XLSX
The system SHALL export the active financial report (summary, accounts and movements) to PDF using the native Android PDF API, to RFC-4180 CSV, and to OpenXML XLSX without external proprietary libraries.

#### Scenario: Export report to CSV
- **WHEN** the report is exported in CSV format
- **THEN** the generated output contains properly escaped summary and movement rows with localized headers

#### Scenario: Export report to XLSX
- **WHEN** the report is exported in XLSX format
- **THEN** the generated output is a valid OpenXML workbook archive containing summary and movements worksheets
