# Proposal

## Why

La base compilable de `project-foundation` solo contiene la estructura visual y las validaciones de `:core:util`, sin modelos de dominio ni persistencia local. Hace falta construir la capa de dominio y el almacenamiento en Room y DataStore para que cuentas, categorías, movimientos y preferencias se guarden de forma consistente antes de conectar las pantallas.

## What Changes

- Modelos de dominio (`Account`, `Transaction`, `Category`, `AppPreferences`), contratos de repositorios y casos de uso base (`SaveAccountUseCase`, `DeactivateAccountUseCase`, `AddTransactionUseCase`, `QueryTransactionsUseCase`, `SaveCategoryUseCase`).
- Validación en casos de uso reutilizando los topes y reglas de `:core:util` (montos positivos, longitudes máximas, rangos de días y últimos 4 dígitos solo en débito y crédito).
- Persistencia local en Room (SQLite) con montos en `Long` (unidades menores vía `MoneyConverter`), `TypeConverter` para `LocalDate` e `Instant`, entidades con llaves foráneas, DAOs con consulta dinámica `@RawQuery` para filtros combinados y semilla inicial de categorías.
- Preferencias locales en DataStore para tema, ingreso mensual, tipo de cambio USD/MXN, fecha de última actualización y último mes conciliado, sin almacenar secretos ni claves de API en claro.
- Inyección de dependencias con Hilt conectando base de datos, DAOs, DataStore, repositorios y casos de uso.
- Pruebas unitarias de casos de uso y validaciones de dominio, además de dependencias verificadas con licencias Apache 2.0 / MIT / BSD en `gradle/libs.versions.toml`.

## Capabilities

### New Capabilities

- `account-ledger`: modelo, reglas de validación, persistencia y ciclo de vida de cuentas y créditos (alias obligatorio, últimos 4 dígitos restringidos a débito y crédito, baja lógica sin borrar historial).
- `transaction-ledger`: registro atómico de ingresos, gastos y traspasos con actualización de saldos y deudas, catálogo editable de categorías y filtros combinables.
- `local-preferences`: almacenamiento local de preferencias de la aplicación en DataStore (tema, ingreso mensual, tipo de cambio y conciliación mensual) sin secretos en claro.

### Modified Capabilities

- Ninguna. Las pantallas del shell se conectarán en el siguiente cambio.

## Impact

- Módulos afectados: `:app` (capas `domain`, `data`, `di`), `:core:util` (solo si requiere helpers de fechas o errores compartidos).
- Dependencias nuevas en `gradle/libs.versions.toml`: Room (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing`) y DataStore (`datastore-preferences`), todas bajo licencia Apache 2.0.
- Sin cambios en instalación, arranque, opciones visibles ni MCP; `README.md` y `README.en.md` no requieren cambios en esta fase.
