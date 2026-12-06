# Proposal

## Why

La pantalla de alta de movimientos (`TransactionEntryScreen`) actualmente solo registra gasto, ingreso o traspaso genéricos sin distinguir ventas, bonos ni préstamos, ni ofrece plantillas reutilizables. Según `AGENTS.md`, `pfm-transactions` debe ofrecer alta de movimiento, venta, bono, préstamo, traspaso y plantillas (de una vez, frecuente o recurrente), y `pfm-dashboard` no debe mezclar traspasos ni préstamos con el ingreso operativo.

## What Changes

- **Dominio de modalidades y plantillas (`pfm-domain`)**:
  - Nuevo enum `TransactionKind` (`STANDARD`, `SALE`, `BONUS`, `LOAN`) en `Transaction` (por defecto `STANDARD`).
  - Exclusión estricta de `TransactionKind.LOAN` (además de `TransactionType.TRANSFER`) del cálculo de ingresos operativos en reportes, gráficos y sugerencias de ahorro.
  - Nuevos modelos `TemplateFrequency` (`ONE_TIME`, `FREQUENT`, `RECURRING`) y `TransactionTemplate`, repositorio `TransactionTemplateRepository` y casos de uso: `SaveTransactionTemplateUseCase`, `DeactivateTransactionTemplateUseCase`, `ObserveTransactionTemplatesUseCase` y `ApplyTransactionTemplateUseCase` (que desactiva automáticamente las plantillas `ONE_TIME` al aplicarlas).
- **Persistencia local Room v2 → v3 (`pfm-data`)**:
  - Columna `kind` en `TransactionEntity` (`DEFAULT 'STANDARD'`).
  - Nueva tabla `transaction_templates` (`TransactionTemplateEntity`, `TransactionTemplateDao`, `TransactionTemplateMapper`, `RoomTransactionTemplateRepository`).
  - Migración explícita `MIGRATION_2_3` en `PfmDatabaseMigrations`, `PfmDatabase` en `version = 3`, enlaces en `DataModule` y `RepositoryModule`, y esquema exportado `app/schemas/.../3.json`.
- **Pantalla de Alta y Plantillas (`pfm-transactions`)**:
  - Selector de modalidad (`Estándar`, `Venta`, `Bono`, `Préstamo`) en `TransactionFormSection` con aviso explícito de que un préstamo no se mezcla con el ingreso operativo, y etiqueta visible en el historial cuando `kind != STANDARD`.
  - Nueva sección modular `TransactionTemplatesSection` para guardar el formulario actual como plantilla (`Una vez`, `Frecuente` o `Recurrente` con día del mes opcional), prellenar el formulario, aplicar una plantilla en un toque o desactivarla sin borrar historial.
- **i18n y pruebas**:
  - Cadenas nuevas en `values/strings.xml` y `values-en/strings.xml`.
  - Pruebas unitarias de dominio (exclusión de préstamos y casos de uso de plantillas), mappers Room y `TransactionEntryViewModel`.

## Capabilities

### New Capabilities

- `transaction-templates`: gestión y aplicación de plantillas de movimientos (una vez, frecuente o recurrente) con respeto a los límites de captura y baja automática al aplicar plantillas de una sola vez.

### Modified Capabilities

- `transaction-ledger`: soporta modalidades explícitas de movimiento (`STANDARD`, `SALE`, `BONUS`, `LOAN`) y excluye préstamos del ingreso operativo.

## Impact

- Módulos afectados: `:app` (`domain/model`, `domain/repository`, `domain/usecase`, `data/local`, `data/mapper`, `data/repository`, `di`, `presentation/transactions`, `res/values*/strings.xml`, `app/schemas/.../3.json` y pruebas en `app/src/test`).
- Evolución de esquema Room: `version = 2` → `version = 3` mediante `MIGRATION_2_3` explícita.
- Sin nuevas dependencias externas ni cambios en instalación, arranque, opciones o MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
