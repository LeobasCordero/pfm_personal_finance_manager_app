# Tasks

## 1. Dependencia Vico (`pfm-platform`)

- [x] 1.1 Agregar `com.patrykandpatrick.vico:compose-m3` (`3.4.0`, `# Apache-2.0`) en `gradle/libs.versions.toml` y `app/build.gradle.kts` y verificar resolución de dependencias con Gradle

## 2. Dominio de gráficos (`pfm-domain`)

- [x] 2.1 Crear modelos (`ChartRange`, `MonthlyCashFlowPoint`, `CategoryExpensePoint`, `BalanceVsDebtPoint`, `FinancialChartsData`) y `ObserveFinancialChartsUseCase` en `app/src/main/java/app/pfm/finance/domain/`; agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/ObserveFinancialChartsUseCaseTest.kt`

## 3. Pantalla de Gráficos Vico y navegación (`pfm-charts`)

- [x] 3.1 Crear `ChartsViewModel`, `ChartsScreen` y `VicoChartCards` en `app/src/main/java/app/pfm/finance/presentation/charts/` con selector de rango (6/12 meses), estado vacío sin datos y gráficos Vico (flujo mensual, liquidez vs. deuda y gastos por categoría); conectar `ChartsRoute` en `PfmApp.kt`, agregar cadenas en `values/strings.xml` y `values-en/strings.xml`, y pruebas unitarias en `ChartsViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `financial-charts` hacia `main` sin fusionarlo.
- Archivar el cambio `financial-charts` una vez revisado y fusionado el PR.
