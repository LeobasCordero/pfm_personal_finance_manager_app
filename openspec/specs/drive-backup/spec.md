# drive-backup Specification

## Purpose

Respalda y restaura los datos financieros locales en `/backup-mpf/` de Google Drive manteniendo un único archivo `.pfmbackup`, sin incluir secretos ni claves de API.

## Requirements

### Requirement: Drive backup stores a single .pfmbackup file in /backup-mpf/ without secrets
The system SHALL serialize local accounts, categories, movements, savings goals, goal contributions, transaction templates and non-sensitive preferences into a `.pfmbackup` snapshot named `<YYYY-MM-DD>.pfmbackup`, upload it to `/backup-mpf/` in Google Drive, and delete previous `.pfmbackup` files in that folder only after the new upload succeeds. The backup payload SHALL NOT contain any API keys, OAuth tokens, passwords or Gemini keys.

#### Scenario: Successful Drive backup replaces previous file
- **WHEN** a valid Drive session exists and a backup is triggered manually or by the scheduled worker
- **THEN** the new `<YYYY-MM-DD>.pfmbackup` file is uploaded to `/backup-mpf/` without any secrets and any previous `.pfmbackup` file in `/backup-mpf/` is deleted

#### Scenario: Missing or expired Drive session aborts cleanly
- **WHEN** a Drive backup is attempted without a session or Google Drive returns HTTP 401
- **THEN** the system reports a missing or unauthorized Drive session and leaves local data unchanged

#### Scenario: Upload failure preserves previous remote backup
- **WHEN** uploading the new `.pfmbackup` file fails due to network or server error
- **THEN** the system does not delete the previous remote backup file and reports the failure

### Requirement: Drive restore validates and applies the latest backup atomically
The system SHALL download the latest `.pfmbackup` file from `/backup-mpf/`, validate its schema version and structure, and atomically replace local Room entities and non-sensitive preferences inside a database transaction.

#### Scenario: Successful atomic restore
- **WHEN** a valid `.pfmbackup` file is downloaded from `/backup-mpf/`
- **THEN** local accounts, categories, movements, goals, contributions, templates and non-sensitive preferences are restored atomically

#### Scenario: Malformed backup does not corrupt local data
- **WHEN** the downloaded `.pfmbackup` payload is malformed or has an unsupported schema version
- **THEN** the system rejects the restore and keeps existing local data intact

### Requirement: Scheduled Drive backup follows the configured local schedule
The system SHALL schedule or cancel the periodic `DriveBackupWorker` with network connectivity constraints whenever the user enables, updates or disables the backup schedule in Options.

#### Scenario: Enable scheduled backup at 22:00
- **WHEN** the person enables scheduled backups at 22:00 in Options
- **THEN** the system schedules the daily Drive backup work for 22:00 with a connected-network constraint
