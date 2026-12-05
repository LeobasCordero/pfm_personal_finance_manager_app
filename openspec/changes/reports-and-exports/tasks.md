# Tasks

## 1. Dominio del resumen mensual y anual (`pfm-domain`)

- [x] 1.1 Crear modelos de reporte (`ReportPeriod`, `ReportMovementRow`, `FinancialReport`) y el caso de uso `ObserveFinancialReportUseCase` en `app/src/main/java/app/pfm/finance/domain/` calculando totales en MXN (excluyendo `TRANSFER` de ingresos y gastos), desglose por categoría y filas de movimientos para periodos mensuales y anuales; agregar pruebas unitarias en `ObserveFinancialReportUseCaseTest.kt` y verificar con `./gradlew detekt :app:testDebugUnitTest`

## 2. Exportadores PDF, CSV y XLSX (`pfm-reports`)

- [x] 2.1 Implementar `ReportExportFormat`, `ReportExportLabels`, `CsvReportExporter`, `XlsxReportExporter` (OpenXML nativo con `ZipOutputStream`) y `PdfReportExporter` (`android.graphics.pdf.PdfDocument`) en `app/src/main/java/app/pfm/finance/presentation/reports/export/`; agregar pruebas unitarias en JVM para `CsvReportExporterTest.kt` y `XlsxReportExporterTest.kt` verificando escapado CSV y estructura ZIP/XML del `.xlsx`

## 3. Pantalla de Resumen y navegación (`pfm-reports`)

- [x] 3.1 Crear `ReportsViewModel` y `ReportsScreen` en `app/src/main/java/app/pfm/finance/presentation/reports/` con selector Mensual / Anual, navegación periodo anterior/siguiente, resumen de totales, desglose por categoría, listado de movimientos del periodo y exportación SAF (`CreateDocument`) a PDF, CSV y XLSX; conectar `ReportsRoute` en `PfmApp.kt`, agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y pruebas unitarias en `ReportsViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `reports-and-exports` hacia `main` sin fusionarlo.
- Archivar el cambio `reports-and-exports` una vez revisado y fusionado el PR.
