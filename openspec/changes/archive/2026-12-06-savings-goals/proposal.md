# Proposal

## Why

La sección `Metas` (`GoalsRoute`) sigue mostrando un placeholder pendiente y la app aún no cuenta con persistencia ni lógica para metas de ahorro. Según `AGENTS.md`, `pfm-goals` debe ofrecer metas de ahorro con plan basado en los datos locales, historial de abonos y recordatorio visible cuando el periodo actual no tiene abono registrado.

## What Changes

- **Dominio de metas (`pfm-domain`)**:
  - Nuevos modelos: `SavingsGoal` (nombre ≤ 60, propósito ≤ 120, monto objetivo > 0, moneda, fecha límite opcional, estado activo), `GoalContribution` (meta, fecha, monto > 0, nota opcional ≤ 120) y `GoalProgress` (total ahorrado, restante, porcentaje, plan mensual sugerido según ahorro viable local y fecha límite, historial de abonos y bandera `needsContributionThisMonth`).
  - Nuevo repositorio `SavingsGoalRepository` y casos de uso: `SaveSavingsGoalUseCase`, `DeactivateSavingsGoalUseCase`, `RecordGoalContributionUseCase` y `ObserveSavingsGoalsUseCase` (combinando metas activas, historial de abonos y `GenerateSavingsSuggestionsUseCase` para calcular el plan local y los recordatorios del periodo).
- **Persistencia local Room v1 → v2 (`pfm-data`)**:
  - Nuevas entidades `SavingsGoalEntity` y `GoalContributionEntity` (con llave foránea a `savings_goals`), `SavingsGoalDao`, mappers y `RoomSavingsGoalRepository`.
  - Actualización de `PfmDatabase` de `version = 1` a `version = 2` con migración explícita `MIGRATION_1_2` (sin `fallbackToDestructiveMigration`), esquema exportado `app/schemas/.../2.json` y enlace en `DataModule` / `RepositoryModule`.
- **Pantalla de Metas (`pfm-goals`)**:
  - Nuevos `GoalsViewModel` y `GoalsScreen` reemplazando `PendingSection` en `GoalsRoute`: formulario para crear/editar meta (respetando topes de `:core:util`), lista de metas activas con barra/porcentaje de avance, plan mensual basado en datos locales, aviso/recordatorio si el mes actual aún no tiene abono, registro de abono con fecha editable e historial desplegable de abonos, y baja lógica sin borrar historial.
- **i18n y pruebas**: Cadenas nuevas en `values/strings.xml` y `values-en/strings.xml`, y pruebas unitarias de dominio, mappers y `GoalsViewModel`.

## Capabilities

### New Capabilities

- `savings-goals`: gestión local de metas de ahorro, cálculo de plan mensual basado en datos locales, historial de abonos y recordatorio cuando el periodo mensual actual no tiene abono.

### Modified Capabilities

- `ledger-shell`: la sección Metas del índice muestra la pantalla conectada de metas de ahorro en lugar del mensaje pendiente.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/repository`, `domain/usecase`, `data/local`, `data/mapper`, `data/repository`, `di`, `presentation/goals`, `presentation/PfmApp.kt`, `res/values*/strings.xml`, `app/schemas/.../2.json` y pruebas en `app/src/test`).
- Evolución de esquema Room: `version = 1` → `version = 2` mediante `MIGRATION_1_2` explícita.
- Sin nuevas dependencias externas ni cambios en instalación, arranque, CI o MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
