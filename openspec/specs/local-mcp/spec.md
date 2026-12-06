# local-mcp Specification

## Purpose

Provee un servidor MCP local embebido con Ktor CIO en `127.0.0.1:8765`, exclusivo de compilaciones `debug`, apagado por defecto y protegido por un token generado en el dispositivo.

## Requirements

### Requirement: Local MCP server is debug-only, loopback-only and off by default
The system SHALL include the embedded Ktor CIO MCP server only in debug builds, SHALL bind exclusively to `127.0.0.1` (default port `8765`), and SHALL keep the server stopped until the person explicitly turns it on in Options on the same device.

#### Scenario: Initial state in debug build
- **WHEN** the debug app starts
- **THEN** the local MCP server is stopped (`isRunning = false`) and does not listen on any port

#### Scenario: Turn on local MCP server in Options
- **WHEN** the person enables the local MCP switch in Options on a debug build
- **THEN** the server starts listening on `127.0.0.1:8765`, generates a random device token in memory, and displays the endpoint, token and copyable client configuration snippet

### Requirement: MCP endpoint requires matching device bearer token and exposes the four ledger tools
The system SHALL reject any request to `POST /mcp` without a matching `Authorization: Bearer <token>` header with HTTP `401`, and SHALL execute `add_transaction`, `get_account_balances`, `get_debt_recommendations` and `list_categories` against domain use cases and repositories when authorized.

#### Scenario: Unauthorized MCP call
- **WHEN** a client sends `POST /mcp` without a bearer token or with a wrong token
- **THEN** the server responds with HTTP `401` and does not execute any tool

#### Scenario: Authorized tool calls
- **WHEN** an authorized client calls `list_categories`, `get_account_balances`, `get_debt_recommendations` or `add_transaction` on `POST /mcp`
- **THEN** the server responds with HTTP `200` and the JSON result produced by the local domain layer, enforcing all capture limits on `add_transaction`
