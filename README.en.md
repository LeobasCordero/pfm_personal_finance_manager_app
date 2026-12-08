# Personal Financial Manager

Native Android app for recording movements, accounts, and debts. The visible name is not translated. The application id is `app.pfm.finance`.

At this stage the app is installed on a test phone or emulator from Android Studio or with `adb`. There is no store listing, publishing signature, or release channel.

![Mark](docs/images/mark.png)

## Requirements

- Eclipse Temurin **17.0.21.1** (Adoptium). `java -version` must contain `17.0.21.1`.
- Android SDK with platform 37.2 and build-tools. The app compiles against that platform and declares `targetSdk` 36.
- A test phone or emulator on Android 7.0 (API 24) or newer.

## Set up the environment

1. Install Temurin 17.0.21.1 from [Adoptium](https://adoptium.net/temurin/releases/?version=17).
2. Install the Android SDK and set `ANDROID_HOME`, or create `local.properties` at the root with `sdk.dir`. That file is not versioned.
3. Clone this repository.

## Local skills and libraries

The repository versions this project's rules and agents, under `.cursor/` and `.agents/`. It does not version third-party skills or libraries each machine can regenerate. That includes GSD, the OpenSpec skills, and the Compose, Android, and `frontend-design` skills.

From the root, with Node.js:

```bash
npx @opengsd/gsd-core@latest --cursor --local
npx @opengsd/gsd-core@latest --antigravity --local
npx @fission-ai/openspec@2.1.1 init --tools cursor,antigravity --scope project
```

Those directories stay ignored. If a skill contradicts a repository rule or an OpenSpec spec, the repository wins.

## Build and install

From the root, with JDK 17.0.21.1 first on `PATH`:

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/pfm_ver<version>_<yyyyMMdd>.apk
```

The generated APK is named `pfm_ver<version>.apk` when `versionName` changes compared to `main`, or `pfm_ver<version>_<yyyyMMdd>.apk` when the version has not changed.

Android Studio opens the same project and runs the debug variant. The debug keystore stays on the machine of the person testing, outside the repository.

When the app opens, the screen is **Movement** (with tabs for recording movements —including the `Savings` type— and managing templates). The navigation menu reaches the dashboard, accounts, charts (with a monthly daily-detail filter and 3-month projection), report (with financial health tips in the monthly summary), strategies, goals and savings (open-ended savings with no expiration date and history in a separate tab), financial glossary, and options. Opening the app again returns to Movement.

## Options

From **Options**, you configure the app's local preferences:

- **Preferred currency**: sets the app's base currency (`MXN` by default) and automatically converts multi-currency contributions using the locally saved rates.
- **Local reminders**: scheduled with WorkManager and delivered through the device's `NotificationManager`, with no external push services. You can configure advance days for upcoming payments, the daily reminder time, alerts for goals without a deposit in the current period, and the monthly reconciliation reminder.
- **Exchange rates**: fetches `USD`, `JPY`, `CAD`, `HKD`, and `SGD` rates against `MXN` from Frankfurter daily via WorkManager or on demand from Options. `USD` has priority; if a secondary currency fails on the first attempt of the day, it retries on the next day while preserving the last saved snapshot.
- **Google Drive backup, restore, and local database reset**: stores a single `.pfmbackup` file in `/backup-mpf/`, replacing the previous one, lets you restore local data, and includes a confirmed action to reset the local database to defaults during testing. It runs manually or on a daily WorkManager schedule at the configured time. The Google Drive session is stored encrypted on the device with `AndroidKeyStore`, and backups never include secrets or the Gemini API key.
- **Receipt scanner and optional Gemini key**: from movement entry, you can capture a receipt with the camera or pick one from the gallery; the image is processed in memory only and never saved on the device. By default it uses local text extraction (amount, date, and concept) to prefill the form. Optionally, in Options you can store your own Gemini API key encrypted on the phone with `AndroidKeyStore` (no default value, excluded from git and `.pfmbackup` backups) to enable AI-assisted analysis.
- **Lock on return**: requires the device credential when returning to the app from the background.
- **About and tutorial**: Personal Financial Manager information, open-source licenses for its dependencies, and a step-by-step tutorial inside Options.

## Strategies

The **Strategies** section includes built-in financial strategies and an online reader backed by a closed allowlist of educational sources for in-app reading, clearly marked as educational material.

## MCP

The local MCP server is available only in `debug` builds from **Options**. It listens exclusively on `http://127.0.0.1:8765/mcp` and stays off by default until the user turns it on from that same phone. When enabled, it generates an ephemeral in-memory Bearer token —never written to this file, the repository, or backups— and provides a ready-to-copy JSON block for the local AI client installed on that phone. It exposes the `add_transaction`, `get_account_balances`, `get_debt_recommendations`, and `list_categories` tools.

The Spanish guide is in [README.md](README.md).
