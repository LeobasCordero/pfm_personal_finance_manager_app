# Tasks

## 1. Dominio del escáner, parser local y clave Gemini (`pfm-domain`)

- [x] 1.1 Crear `ReceiptScannerModels.kt`, `ReceiptTextParser.kt`, `GeminiKeyRepository`, `ReceiptAnalysisRepository`, `ManageGeminiKeyUseCase`, `ParseReceiptTextUseCase` y `AnalyzeReceiptWithGeminiUseCase`; actualizar `FakeRepositories.kt` y agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/ReceiptScannerUseCasesTest.kt`

## 2. Almacenamiento cifrado de clave Gemini y cliente Gemini API (`pfm-data`)

- [x] 2.1 Crear `KeystoreGeminiKeyRepository` sobre `AndroidKeystoreSecretStore` y `GeminiReceiptClient` (contra `POST /v1beta/models/{model}:generateContent?key={key}` en memoria), enlazarlos en `RepositoryModule` y agregar pruebas con `MockWebServer` en `app/src/test/java/app/pfm/finance/data/GeminiReceiptClientTest.kt`

## 3. UI del escáner, prellenado en Alta, clave Gemini en Opciones y READMEs (`pfm-scanner`, `pfm-transactions`, `pfm-settings`, `pfm-platform`)

- [x] 3.1 Crear `InMemoryImageLoader.kt`, `ReceiptScannerViewModel.kt` y `ReceiptScannerSheet.kt` en `presentation/scanner/`, conectar botón «Escanear ticket» y `applyScannedDraft` en `TransactionEntryViewModel` / `TransactionEntryScreen` / `TransactionFormSection`, y agregar pruebas en `app/src/test/java/app/pfm/finance/presentation/ReceiptScannerViewModelTest.kt`
- [x] 3.2 Crear `GeminiKeyViewModel.kt` y `OptionsGeminiKeyCard.kt` en `presentation/options/`, integrarlo en Opciones, agregar cadenas en `values/strings.xml` y `values-en/strings.xml`, actualizar `README.md` y `README.en.md`, y agregar pruebas en `app/src/test/java/app/pfm/finance/presentation/GeminiKeyViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug`

## Workflow follow-up

- Abrir el pull request de la rama `receipt-scanner` hacia `main` sin fusionarlo.
- Archivar el cambio `receipt-scanner` una vez revisado y fusionado el PR.
