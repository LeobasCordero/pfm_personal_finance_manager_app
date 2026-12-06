# Design

## Context

`strategies-and-rollover` completó las estrategias de deuda, sugerencias de ahorro y conciliación mensual. Ahora `ReportsRoute` debe mostrar el resumen mensual y anual del estado financiero y permitir exportar el balance y los movimientos a `PDF`, `CSV` y `.xlsx` usando exclusivamente APIs nativas de Android/JDK para respetar las restricciones de licencias y tamaño del APK.

## Goals / Non-Goals

**Goals:**
- Calcular un `FinancialReport` reactivo mediante `ObserveFinancialReportUseCase` para `ReportPeriod.Monthly(year, month)` o `ReportPeriod.Annual(year)`, reutilizando los mismos criterios de conversión USD→MXN y exclusión de `TRANSFER` del resto de la app.
- Implementar `CsvReportExporter`, `XlsxReportExporter` y `PdfReportExporter` detrás de una interfaz limpia que escribe a `OutputStream`, permitiendo pruebas unitarias directas en JVM para CSV y XLSX (verificando el contenido CSV y la estructura ZIP/XML del `.xlsx`).
- Usar `ActivityResultContracts.CreateDocument` en `ReportsScreen` para que la persona elija dónde guardar el archivo exportado sin pedir permisos legacy de almacenamiento externo.
- Mantener todas las clases por debajo de 500 líneas y pasar Detekt sin advertencias.

**Non-Goals:**
- Gráficos visuales Vico (corresponden a `ChartsRoute`).
- Envío automático por correo o subida a Google Drive (fases posteriores).
- Dependencia de Apache POI (pesada en Android y exige multidex/desugaring extra; la generación OpenXML mínima con `ZipOutputStream` es ligera, determinista y sin licencias adicionales).

## Decisions

- **Periodo mensual y anual en `ReportPeriod`**:
  - `sealed interface ReportPeriod`: `data class Monthly(val year: Int, val month: Int)` y `data class Annual(val year: Int)`, con métodos `startDate()`, `endDate()`, `previous()`, `next()` y `fileSlug()` (`2026-12` o `2026`).
- **Generación nativa de `.xlsx` (OpenXML)**:
  - `XlsxReportExporter` escribe un paquete ZIP estándar con `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels`, `xl/styles.xml`, `xl/worksheets/sheet1.xml` (Resumen y cuentas) y `xl/worksheets/sheet2.xml` (Movimientos), escapando correctamente caracteres XML (`&`, `<`, `>`, `"`, `'`) y usando celdas `inlineStr` y numéricas `n` para máxima compatibilidad con Excel, LibreOffice y Google Sheets.
- **Generación nativa de `PDF` (`android.graphics.pdf.PdfDocument`)**:
  - `PdfReportExporter` dibuja encabezado, periodo, totales en MXN, desglose por categoría y tabla de movimientos en páginas tamaño carta (`595 x 842` pt) con salto automático de página cuando se agota el alto útil.
- **Etiquetas localizadas en exportación**:
  - `ReportExportLabels` pasa las etiquetas traducidas desde los recursos `strings.xml` / `values-en/strings.xml` hacia los exportadores para que el archivo generado respete el idioma activo de la app sin textos hardcodeados.

## Risks / Trade-offs

- **Pruebas JVM de `PdfDocument`** → `android.graphics.pdf.PdfDocument` es una API del framework Android (no disponible sin mock en unit tests JVM puros), por lo que `PdfReportExporter` separa el armado de líneas/filas de texto (testeable en JVM) del trazado en `Canvas`/`PdfDocument`, mientras `CsvReportExporter` y `XlsxReportExporter` se prueban de punta a punta en JVM.
- **Nombres de archivo y MIME types en SAF** → Usar `application/pdf`, `text/csv` y `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` con nombres sugeridos `pfm-report-<slug>.<ext>`.
