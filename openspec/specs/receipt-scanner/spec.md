# receipt-scanner Specification

## Purpose

Permite capturar o elegir un ticket manteniendo la imagen solo en memoria, extraer sugerencias locales de monto, fecha y concepto para prellenar el alta de movimiento, y analizar con Gemini únicamente si la persona configuró su propia clave en el teléfono.

## Requirements

### Requirement: Receipt images stay strictly in memory and prefill movement entry
The system SHALL allow capturing a receipt from camera or picking one from gallery without writing any image file to device storage, and SHALL extract suggested positive amount, date and concept (within the 120-character limit) to prefill the movement entry form before discarding the in-memory image bytes.

#### Scenario: Local receipt text parsing prefills movement entry
- **WHEN** receipt text containing a merchant header, a date and a total amount is parsed locally
- **THEN** the extracted amount, date and concept (truncated to at most 120 characters) prefill the movement entry form without auto-saving

#### Scenario: In-memory image bytes are cleared when scanner closes or applies draft
- **WHEN** the person applies a scanned draft or closes the receipt scanner
- **THEN** the in-memory image buffer is cleared and no image file is saved on disk

### Requirement: Gemini analysis runs only when a user-supplied key exists on the phone
The system SHALL store the optional Gemini API key only in encrypted device storage with no default value, SHALL exclude it from plain preferences, backups and git, and SHALL invoke the Gemini API only when a non-empty key is configured on the device.

#### Scenario: Analyze receipt with configured Gemini key
- **WHEN** a Gemini API key is configured on the device and the person triggers AI analysis on an in-memory receipt image
- **THEN** the system calls the Gemini generateContent endpoint with the in-memory JPEG bytes and returns suggested amount, date and concept

#### Scenario: Reject AI analysis without a configured key
- **WHEN** AI analysis is attempted without a Gemini API key saved on the device
- **THEN** the system returns `NO_API_KEY` without performing any network request

#### Scenario: Gemini key never enters backups
- **WHEN** a `.pfmbackup` snapshot is generated while a Gemini API key is stored on the device
- **THEN** the backup payload does not contain the Gemini API key
