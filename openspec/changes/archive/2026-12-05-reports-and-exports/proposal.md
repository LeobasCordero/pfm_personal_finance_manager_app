# Proposal

## Why

La sección `Resumen` (`ReportsRoute`) todavía muestra un placeholder pendiente y no existe aún una forma de consultar el resumen financiero por periodo mensual o anual ni de exportar el balance y los movimientos a formatos portables (`PDF`, `CSV`, `.xlsx`) como define `PLAN.md` y la responsabilidad de `pfm-reports`.

## What Changes

- **Resumen financiero por periodo (`pfm-domain`)**: Nuevo modelo `FinancialReport` y caso de uso `ObserveFinancialReportUseCase` que calcula totales en MXN (ingresos, gastos, neto, liquidez y deuda actual, desglose por categoría y listado de movimientos) para un periodo **mensual** (`YYYY-MM`) o **anual** (`YYYY`), excluyendo `TRANSFER` de ingresos y gastos operativos.
- **Exportadores nativos sin nuevas dependencias (`pfm-reports`)**:
  - `CsvReportExporter`: genera CSV compatible con RFC 4180 (escapado de comillas, comas y saltos de línea) con resumen del periodo, cuentas y movimientos.
  - `XlsxReportExporter`: genera un archivo `.xlsx` válido (OpenXML con `java.util.zip.ZipOutputStream`, hojas de Resumen y Movimientos, sin dependencias pesadas de terceros).
  - `PdfReportExporter`: genera un documento PDF usando la API nativa `android.graphics.pdf.PdfDocument` con resumen del periodo, categorías y tabla de movimientos paginada.
  - Contrato `ReportExportFormat` (`PDF`, `CSV`, `XLSX`) y servicio de escritura hacia `OutputStream` / almacenamiento elegido por la persona mediante Storage Access Framework (`ActivityResultContracts.CreateDocument`).
- **Pantalla de Resumen (`pfm-reports`)**: Nuevos `ReportsViewModel` y `ReportsScreen` reemplazando `PendingSection` en `ReportsRoute`, con selector de periodo Mensual / Anual, navegación al periodo anterior/siguiente, tarjetas de ingresos/gastos/neto, desglose por categoría, botones de exportación a PDF, CSV y XLSX, y estado vacío cuando el periodo no tiene movimientos.
- **i18n y pruebas**: Cadenas nuevas en `values/strings.xml` y `values-en/strings.xml`, y pruebas unitarias para `ObserveFinancialReportUseCase`, `CsvReportExporter`, `XlsxReportExporter` y `ReportsViewModel`.

## Capabilities

### New Capabilities

- `financial-reports`: generación de resúmenes financieros mensuales y anuales (excluyendo traspasos de ingresos y gastos operativos) y exportación local a PDF, CSV y XLSX.

### Modified Capabilities

- `ledger-shell`: la sección Resumen del índice muestra la pantalla conectada de reportes mensuales/anuales y exportación en lugar del mensaje pendiente.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/usecase`, `presentation/reports`, `presentation/PfmApp.kt`, `res/values*/strings.xml` y pruebas unitarias en `app/src/test`).
- Sin nuevas dependencias externas ni cambios de esquema en Room (`version = 1` intacta).
- Sin cambios en instalación, arranque, CI ni MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
