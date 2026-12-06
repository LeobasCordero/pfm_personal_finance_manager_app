# educational-reader Specification

## Purpose

Provee un lector en línea dentro de Estrategias restringido a una lista cerrada de fuentes educativas de finanzas personales.

## Requirements

### Requirement: Online educational reader only fetches from a closed allowlist
The system SHALL present a predefined closed list of financial education sources in the Strategies section and SHALL reject any read request whose source or host is not in the closed allowlist.

#### Scenario: Read an allowlisted educational source
- **WHEN** the person selects an entry from the closed educational list and the request succeeds
- **THEN** the system displays the extracted readable text in-app along with source attribution and the educational disclaimer

#### Scenario: Reject non-allowlisted URL
- **WHEN** a read request is attempted for a source or host outside the closed allowlist
- **THEN** the system rejects the request without performing any network call

#### Scenario: Offline or failed article fetch
- **WHEN** fetching an allowlisted educational source fails due to lack of connectivity or server error
- **THEN** the reader displays an error state with a retry action while keeping local debt and savings strategies usable
