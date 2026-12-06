# Design

## Context

Las secciones de alta de movimiento, panel, cuentas, resumen, estrategias, metas y opciones ya están conectadas a Room y DataStore. Solo `ChartsRoute` permanece con `PendingSection`. El repositorio usa Kotlin 2.4.21, Compose BOM 2026.11.01, Hilt, Room v2, TestNG y Detekt (límite de 500 líneas por clase).

## Goals / Non-Goals

- **Goals**:
  - Incorporar Vico (`com.patrykandpatrick.vico:compose-m3`, Apache-2.0) en `gradle/libs.versions.toml` y `app/build.gradle.kts`.
  - Agregar `ObserveFinancialChartsUseCase` para transformar cuentas, movimientos, categorías y tipo de cambio en series listas para graficar sin mezclar traspasos (`TRANSFER`) con ingresos o gastos.
  - Implementar `ChartsViewModel` y `ChartsScreen` con estado vacío explícito cuando no hay datos financieros y tres gráficos Vico: flujo mensual (ingresos vs. gastos), liquidez vs. deuda y gastos por categoría.
  - Conectar `ChartsRoute` en `PfmApp.kt` y cubrir la lógica con pruebas unitarias.
- **Non-Goals**:
  - No agregar consultas externas de red, exportación de imágenes de gráficos ni cambios en el esquema de Room.

## Decisions

1. **Librería Vico 3.x (`compose-m3`)**:
   - Se utiliza `com.patrykandpatrick.vico:compose-m3` versión `3.4.0` (licencia Apache-2.0), integrada directamente con los colores del tema Material 3 para mantener coherencia en Papel, Tinta y Carbón.
2. **Agregación determinista en dominio**:
   - `ObserveFinancialChartsUseCase` calcula los montos en MXN reutilizando el tipo de cambio de `AppPreferences` para cuentas USD.
   - Los movimientos `TRANSFER` nunca se suman a ingresos ni a gastos.
   - El rango selectable es `SIX_MONTHS` (6 meses terminando en el mes de referencia) o `TWELVE_MONTHS` (12 meses).
   - `hasData` es `false` cuando no hay liquidez ni deuda distinta de cero y no existen ingresos ni gastos operativos en el rango; en ese caso la UI muestra el estado vacío y no renderiza hosts de gráficos sin series.
3. **Descomposición modular de UI**:
   - Separar `ChartsViewModel.kt`, `ChartsScreen.kt` y `VicoChartCards.kt` para mantener cada archivo y clase muy por debajo del umbral de 500 líneas de Detekt.

## Risks / Trade-offs

- **Series con todos los valores en cero**: si hay cuentas con saldo pero ningún movimiento en el rango, el gráfico de liquidez vs. deuda se muestra y las secciones sin movimientos muestran su aviso vacío específico para evitar renderizar capas vacías en Vico.
- **Compatibilidad de API Vico 3.4.0**: el agente `pfm-charts` compilará con `:app:compileDebugKotlin` para confirmar firmas exactas de `CartesianChartHost` y `CartesianChartModelProducer`.
