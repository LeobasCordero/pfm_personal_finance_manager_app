# Proposal

## Why

La sección `Gráficos` (`ChartsRoute`) es la última pantalla del índice que todavía muestra un placeholder (`PendingSection`). Según `AGENTS.md`, `pfm-charts` debe presentar gráficos con Vico sobre el estado financiero local y mostrar un estado vacío cuando no haya datos registrados.

## What Changes

- **Dependencia de gráficos (`pfm-platform`)**:
  - Agregar Vico para Jetpack Compose Material 3 (`com.patrykandpatrick.vico:compose-m3`, licencia Apache-2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts`.
- **Dominio de gráficos (`pfm-domain`)**:
  - Nuevos modelos `ChartRange`, `MonthlyCashFlowPoint`, `CategoryExpensePoint`, `BalanceVsDebtPoint` y `FinancialChartsData`.
  - Nuevo caso de uso `ObserveFinancialChartsUseCase` que combina cuentas activas, movimientos, categorías y tipo de cambio local para producir:
    - Evolución mensual de ingresos vs. gastos operativos (rango de 6 o 12 meses), excluyendo traspasos (`TRANSFER`).
    - Top categorías de gasto operativo del periodo con monto y porcentaje.
    - Comparativo de liquidez total frente a deuda total en MXN.
    - Bandera `hasData` para activar el estado vacío cuando no hay saldos, deudas ni movimientos operativos.
- **Pantalla de Gráficos con Vico (`pfm-charts`)**:
  - Nuevos `ChartsViewModel`, `ChartsScreen` y componentes Vico en `app/src/main/java/app/pfm/finance/presentation/charts/`.
  - Conectar `ChartsRoute` en `PfmApp.kt` en lugar de `PendingSection`.
  - Selector de periodo (`6 meses` / `12 meses`), estado vacío cuando no hay datos, y tarjetas con gráficos Vico (ingresos vs. gastos mensuales, liquidez vs. deuda y gastos por categoría) respetando los temas Papel, Tinta y Carbón.
- **i18n y pruebas**:
  - Cadenas en `values/strings.xml` y `values-en/strings.xml`.
  - Pruebas unitarias para `ObserveFinancialChartsUseCase` y `ChartsViewModel`.

## Capabilities

### New Capabilities

- `financial-charts`: visualización con Vico de flujo mensual (ingresos vs. gastos), liquidez vs. deuda y distribución de gastos por categoría a partir de los datos locales, con estado vacío cuando no existen datos.

### Modified Capabilities

- `ledger-shell`: la sección Gráficos del índice muestra la pantalla conectada de gráficos financieros con Vico, completando todas las secciones del índice principal.

## Impact

- Módulos afectados: `gradle/libs.versions.toml`, `:app` (`build.gradle.kts`, `domain/model`, `domain/usecase`, `presentation/charts`, `presentation/PfmApp.kt`, `res/values*/strings.xml` y pruebas en `app/src/test`).
- Nueva dependencia: `com.patrykandpatrick.vico:compose-m3` (Apache-2.0), registrada en el catálogo de versiones.
- Sin cambios de esquema Room ni de instalación, arranque, CI o MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
