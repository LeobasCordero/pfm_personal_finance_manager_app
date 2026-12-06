# Design

## Context

`PfmDatabase` está en `version = 1` con `exportSchema = true` y sin `fallbackToDestructiveMigration`. Para incorporar metas de ahorro e historial de abonos se necesita evolucionar Room a `version = 2` con una migración explícita `MIGRATION_1_2`, respetar los topes de captura de `:core:util` (`NAME_MAX = 60`, `PURPOSE_MAX = 120`, montos positivos) tanto en UI como en casos de uso, y calcular un plan local realista cruzando el ahorro mensual viable (`GenerateSavingsSuggestionsUseCase`) con la fecha límite opcional.

## Goals / Non-Goals

**Goals:**
- Persistir `savings_goals` y `goal_contributions` en Room v2 con `MIGRATION_1_2` explícita y esquema exportado `2.json`.
- Validar nombre (≤ 60, obligatorio), propósito (≤ 120), monto objetivo (> 0, escala de moneda válida), monto de abono (> 0) y nota (≤ 120) con `CaptureValidator`.
- Calcular para cada meta activa: `savedAmount`, `remainingAmount`, `progressPercent` (0..100), `suggestedMonthlyContribution`, `estimatedMonthsToGoal`, `needsContributionThisMonth` (cuando `!isCompleted` y no existe abono en el `YearMonthKey` actual) e historial ordenado por fecha descendente.
- Mostrar en `GoalsScreen` el recordatorio visible para metas sin abono en el periodo actual, el plan basado en datos locales, el registro de abonos y la baja lógica de metas.

**Non-Goals:**
- Notificaciones push o WorkManager para recordatorios de metas en segundo plano (el recordatorio en pantalla cubre esta fase; workers llegan en la fase de segundo plano).
- Vincular automáticamente un abono de meta con un traspaso entre cuentas (los abonos se registran en el historial de la meta de forma independiente).
- Gráficos Vico (`ChartsRoute`).

## Decisions

- **Migración Room `MIGRATION_1_2`**:
  - Crea `savings_goals` (`id`, `name`, `purpose`, `target_amount_minor`, `currency`, `target_date_epoch_day`, `is_active`, `created_at_epoch_millis`) y `goal_contributions` (`id`, `goal_id` FK `ON DELETE RESTRICT`, `date_epoch_day`, `amount_minor`, `note`, con índice en `goal_id` y `date_epoch_day`).
  - Se registra en `DataModule.kt` mediante `.addMigrations(PfmDatabaseMigrations.MIGRATION_1_2)`.
- **Cálculo del plan según datos locales (`ObserveSavingsGoalsUseCase`)**:
  - Si `remainingAmount == 0`, la meta está completada (`isCompleted = true`, `suggestedMonthlyContribution = 0`, `needsContributionThisMonth = false`).
  - Si la meta tiene `targetDate` y faltan `monthsRemaining >= 1`, `requiredByDeadline = remainingAmount / monthsRemaining` (redondeo `CEILING`, escala de moneda).
  - Si hay ahorro mensual viable (`viableSavingsMxn > 0` de `GenerateSavingsSuggestionsUseCase`), se reparte proporcionalmente o se compara contra `requiredByDeadline` para indicar si el plan cabe en el ahorro viable actual (`fitsViableSavings`) y calcular `estimatedMonthsToGoal`.
- **Recordatorio del periodo**:
  - `needsContributionThisMonth = !isCompleted && contributions.none { it.date.year == today.year && it.date.monthNumber == today.monthNumber }`.
- **Baja lógica**:
  - `DeactivateSavingsGoalUseCase` marca `isActive = false` sin borrar la meta ni sus abonos históricos.

## Risks / Trade-offs

- **Esquema Room exportado en KSP** → Ejecutar `./gradlew :app:kspDebugKotlin` tras actualizar `PfmDatabase` a versión 2 para generar `app/schemas/app.pfm.finance.data.local.database.PfmDatabase/2.json` y verificar que coincide exactamente con el DDL de `MIGRATION_1_2`.
- **Límite de 500 líneas por archivo/clase** → Separar `GoalsScreen.kt`, `GoalFormSection.kt` y `GoalCardSection.kt` en `presentation/goals/`.
