# Design

## Context

`project-foundation` dejó `:app`, `:core:util`, Hilt vacío y la UI sin persistencia (ver `proposal.md`). Este diseño establece las capas `domain` y `data` dentro de `:app` siguiendo Clean Architecture, manteniendo los montos en `BigDecimal` en dominio y en `Long` (unidades menores) en Room vía `MoneyConverter`, y respetando el límite de 500 líneas por clase de Detekt.

## Goals / Non-Goals

**Goals:**
- Definir el modelo de dominio (`Account`, `Transaction`, `Category`, `AppPreferences`, `TransactionFilter`) y sus casos de uso con pruebas unitarias rápidas en JVM.
- Incorporar Room (SQLite) con llaves foráneas, transacciones atómicas, consultas dinámicas `@RawQuery` y exportación de esquema para futuras migraciones desde v1.
- Incorporar Preferences DataStore para configuración general no sensible.
- Conectar repositorios, DAOs, base de datos y DataStore en módulos Hilt.

**Non-Goals:**
- Conectar o rediseñar pantallas de Compose (se hará en el siguiente cambio).
- Llamadas de red (tipo de cambio en línea), respaldo en Google Drive, `EncryptedSharedPreferences`/Keystore para clave de Gemini, WorkManager ni servidor MCP.
- Casos de uso de recomendaciones de deuda, sugerencias de ahorro o conciliación de cierre de mes (próximas iteraciones).

## Decisions

- **Montos en Room como `Long` en unidades menores**: Evita pérdida de precisión de punto flotante y ordena/filtra por rango numérico directamente en SQLite sin `CAST` de texto. La conversión usa `MoneyConverter` en `:core:util`. Alternativa descartada: guardar `String`, que dificulta rangos de monto en `@RawQuery`.
- **Fechas con `TypeConverter` sobre `Long` (epoch day / epoch millis)**: `LocalDate` se guarda como `Long` (`toEpochDay()`) e `Instant` como `Long` (`toEpochMilli()`), permitiendo índices y ordenación cronológica exacta en SQLite y compatibilidad con `minSdk 24` (usando desugaring o `java.time` si corresponde; se verificará `coreLibraryDesugaring` para API 24-25). Alternativa descartada: ISO-8601 en texto.
- **Actualización atómica de saldos/deudas con `withTransaction`**: `AddTransactionUseCase` valida reglas de negocio con `CaptureValidator` y delega en `TransactionRepository.recordTransaction(...)`, que ejecuta la inserción del movimiento y el ajuste de cuentas dentro de una sola transacción Room (`db.withTransaction`). Para cuentas de pasivo (`CREDIT_CARD`, `LOAN`, `MORTGAGE`), un `EXPENSE` incrementa `currentDebt`, un `INCOME` o `TRANSFER` entrante reduce `currentDebt` (con piso en cero) y en cuentas de activo (`DEBIT`, `CASH`, `INVESTMENT`) ajusta `currentBalance`.
- **Filtros combinados con `@RawQuery` y `SimpleSQLiteQuery` parametrizado**: Construye cláusulas `WHERE` dinámicas usando únicamente placeholders `?` y argumentos vinculados para evitar inyección SQL. Alternativa descartada: múltiples queries estáticas combinatorias en el DAO.
- **Semilla inicial de categorías en `RoomDatabase.Callback.onCreate`**: Inserta categorías base de gasto e ingreso usando claves/nombres estándar en la creación inicial de la base. Las categorías tienen `isActive` para desactivación sin romper llaves foráneas.
- **Política de migraciones Room desde v1**: `exportSchema = true` hacia `app/schemas` y prohibición de `fallbackToDestructiveMigration()` en producción; toda evolución futura agregará `Migration(v, v+1)` probada.
- **DataStore separado de secretos**: `AppPreferencesDataStore` almacena solo tema, ingreso mensual (en unidades menores `Long` + moneda o `BigDecimal` serializado en string controlado), tipo de cambio USD/MXN, timestamp de actualización y último mes conciliado (`YYYY-MM`). Ninguna clave o token entra aquí.
- **Módulos dentro de `:app` por ahora**: Mantener `domain/` y `data/` como paquetes de `:app` (como describe `PLAN.md`) evita multiplicar `build.gradle.kts` mientras el grafo de dependencias aún es pequeño; cada clase queda por debajo de 500 líneas.

## Risks / Trade-offs

- **`java.time` en API 24-25** → Habilitar `isCoreLibraryDesugaringEnabled = true` con `desugar_jdk_libs` (licencia GPL+Classpath Exception — verificar licencia; si no cumple Apache 2.0 / MIT / BSD, usar `kotlinx-datetime` bajo Apache 2.0 o epoch `Long` puro en dominio/util). **Decisión preventiva**: para cumplir estrictamente la regla de solo licencias Apache 2.0, MIT o BSD, usar `kotlinx-datetime` (Apache 2.0) o tipos de fecha propios / `Long` epoch en `:core:util` en lugar de `desugar_jdk_libs`. Se adopta `kotlinx-datetime` (Apache 2.0) o `LocalDate` solo si se verifica la compatibilidad; concretamente `kotlinx-datetime` (Apache 2.0) funciona nativamente desde API 24 sin desugaring.
- **Saldo negativo por gasto mayor al saldo disponible** → En cuentas de activo, si un gasto supera `currentBalance`, el saldo resultante se acota a `0` o se rechaza según política; para no bloquear registros reales atrasados en cuentas de débito/efectivo sin saldo inicial capturado, en esta fase se permite que el caso de uso valide el monto positivo y que `currentBalance` quede acotado a `0` si baja de cero (o se documenta claramente en las pruebas).
- **Sobrepasar 500 líneas en repositorios o DAOs** → Separar un archivo por entidad, DAO, mapper, repositorio y caso de uso.

## Migration Plan

Primera versión de esquema Room (`version = 1`). No hay datos previos que migrar. Al fusionar esta rama vía PR, futuras versiones incrementarán `version` con migraciones explícitas.
