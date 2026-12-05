# Tasks

## 1. Casos de uso de estrategias y cierre de mes (`pfm-domain`)

- [x] 1.1 Crear modelos de dominio (`DebtStrategy`, `DebtRecommendationItem`, `CategorySpending`, `SavingsSuggestionSummary`, `MonthRolloverStatus`) y los casos de uso `GetDebtPaymentRecommendationsUseCase`, `GenerateSavingsSuggestionsUseCase` y `CheckMonthRolloverUseCase` en `app/src/main/java/app/pfm/finance/domain/`; agregar pruebas unitarias en `app/src/test/java/app/pfm/finance/domain/` y verificar con `./gradlew :app:testDebugUnitTest detekt`

## 2. Pantalla de estrategias (`pfm-recommendations`)

- [x] 2.1 Crear `StrategiesViewModel` y `StrategiesScreen` en `app/src/main/java/app/pfm/finance/presentation/recommendations/` con selector Avalancha / Bola de nieve, lista de deudas priorizadas, sugerencias de ahorro con top categorías y aviso educativo visible; conectar `StrategiesRoute` en `PfmApp.kt`, agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y pruebas unitarias en `StrategiesViewModelTest.kt`

## 3. Conciliación de cambio de mes en el Panel (`pfm-dashboard`)

- [x] 3.1 Integrar `CheckMonthRolloverUseCase` en `DashboardViewModel` y `DashboardScreen` mostrando un banner de conciliación cuando haya cambio de mes pendiente con acción para confirmar saldos y deudas actuales; agregar cadenas en `values/strings.xml` y `values-en/strings.xml` y ampliar `DashboardViewModelTest.kt`

## 4. Verificación integral

- [x] 4.1 Ejecutar `npx openspec validate --all --strict`, `./gradlew detekt`, `./gradlew :core:util:test :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` y comprobar que todas las verificaciones pasan sin errores

## Workflow follow-up

- Abrir el pull request de la rama `strategies-and-rollover` hacia `main` sin fusionarlo.
- Archivar el cambio `strategies-and-rollover` una vez revisado y fusionado el PR.
