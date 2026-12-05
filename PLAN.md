# Plan inicial — PFM (Personal Finance Manager)

Borrador de arquitectura para refinar. Este commit no incluye código de la aplicación: solo el alcance, el modelo y la estructura con la que se implementará la primera iteración.

## Objetivo

Aplicación Android nativa de finanzas personales que migra la lógica de una hoja de cálculo de control de cuentas, deudas y movimientos diarios.

Diseño: Clean Architecture (capas `domain`, `data`, `presentation`) y MVVM con `StateFlow` y corrutinas. Kotlin, Jetpack Compose (Material 3) y Navigation Compose.

## Restricciones

- Solo librerías y herramientas de licencia libre (Apache 2.0, MIT, BSD).
- PDF con la API nativa `android.graphics.pdf.PdfDocument`.
- Hojas de cálculo (`.xlsx` / `.csv`) con Apache POI o generación nativa CSV/OpenXML.
- Interfaz, alertas, notificaciones y reportes preparados para i18n desde el inicio: `values/strings.xml` (español) y `values-en/strings.xml` (inglés). Sin textos hardcodeados en código.

## Stack

| Área | Tecnología |
| --- | --- |
| UI | Kotlin, Jetpack Compose Material 3, Navigation Compose |
| Arquitectura | Clean Architecture, MVVM, `StateFlow`, corrutinas |
| Persistencia | Room (SQLite), migraciones, `@RawQuery` para filtros combinados |
| Preferencias | DataStore; clave OCR opcional en `EncryptedSharedPreferences` / Android Keystore |
| Inyección | Hilt |
| Nube | Android Credential Manager (Google Sign-In) y Google Drive REST API v3 (`appDataFolder` o carpeta dedicada) |
| Segundo plano | WorkManager (tipo de cambio, cierre de mes, notificaciones locales) |
| Notificaciones | `NotificationManager` local. Sin push externo |
| Red | Retrofit, OkHttp, Kotlinx Serialization. Tipo de cambio USD/MXN vía API abierta (Frankfurter o Banxico) |
| Tickets | CameraX + reconocimiento de texto offline; análisis con LLM solo si el usuario configuró su propia API key |
| MCP | Servidor Ktor (CIO o Netty) embebido, activable a mano, en la red local |

## Estructura de paquetes prevista

```
app/src/main/java/<applicationId>/
  di/
  domain/
    model/
    repository/
    usecase/
  data/
    local/
      entity/
      dao/
      converter/
      database/
    remote/
    repository/
    preferences/
  presentation/
    navigation/
    dashboard/
    transactions/
    accounts/
    recommendations/
    settings/
    scanner/
  mcp/
  worker/
  notification/
app/src/main/res/
  values/strings.xml
  values-en/strings.xml
```

`applicationId` queda por definir en el refinamiento.

Gradle: `gradle/libs.versions.toml` y `build.gradle.kts`, con la licencia de cada dependencia comprobada antes de fijarla.

## Modelo de datos

Montos en dominio como `BigDecimal`. En Room, la persistencia exacta queda por cerrar entre `Long` en centavos y `String`. Fechas con `TypeConverter` para `LocalDate` e `Instant`.

### Account

Cuentas y créditos.

| Campo | Notas |
| --- | --- |
| `id` | |
| `name` | Ej. BBVA Débito, Scotiabank TDC Platinum, BBVA Hipotecario, Efectivo, Dólares |
| `type` | `DEBIT`, `CREDIT_CARD`, `LOAN`, `MORTGAGE`, `INVESTMENT`, `CASH` |
| `currency` | `MXN`, `USD` |
| `initialBalance`, `currentBalance` | |
| `initialDebt`, `currentDebt` | |
| `minimumMonthlyPayment` | Opcional |
| `cutoffDay` | Día de corte, opcional |
| `paymentDueDay` | Día límite de pago, opcional |
| `annualInterestRate` | CAT / tasa anual, opcional y editable en cualquier momento |
| `isActive` | Alta y baja sin borrar historial |

### Transaction

| Campo | Notas |
| --- | --- |
| `id` | |
| `date` | Modificable con DatePicker. Valor inicial: hoy. Permite registros atrasados |
| `accountId` | FK |
| `targetAccountId` | FK opcional. Traspasos y pagos de TDC |
| `categoryId` | FK |
| `concept` | |
| `amount` | |
| `type` | `EXPENSE`, `INCOME`, `TRANSFER` |

Regla de traspaso y pago de TDC: un `TRANSFER` actualiza saldo o deuda de ambas cuentas y no se contabiliza dos veces como gasto operativo.

### Category

`id`, `name`, `iconName`, `type` (`EXPENSE`, `INCOME`), `isActive`. El usuario puede agregar, editar y desactivar categorías.

### AppSettings (DataStore)

- `monthlyIncome` — sueldo mensual editable.
- `usdExchangeRate` y `lastExchangeRateUpdate` — actualización en línea y edición manual.
- `optionalOcrApiKey` — solo en almacenamiento cifrado (Keystore). No entra al repositorio ni a respaldos en claro.
- `lastReconciledMonth` — mes y año de la última conciliación de saldos reales.

## Casos de uso de la primera iteración

- `AddTransactionUseCase` — cargos, abonos y traspasos, con actualización de saldos y deudas.
- `GetDebtPaymentRecommendationsUseCase` — Avalancha (mayor tasa; si falta la tasa, mayor pago mínimo) y Bola de nieve (menor saldo de deuda).
- `GenerateSavingsSuggestionsUseCase` — ingreso mensual frente a gastos por categoría y pagos mínimos; señala fugas y sugiere ahorro viable después de cubrir obligaciones.
- `CheckMonthRolloverUseCase` — detecta un mes calendario nuevo y pide confirmar o ajustar saldos y deudas reales.

## Funcionalidades

1. **Dashboard.** Liquidez (débito + efectivo + inversión + dólares al tipo de cambio vigente) frente a deuda total. Exportación del balance y de los movimientos a PDF nativo y a `.xlsx` / `.csv`.
2. **Movimientos.** Filtros combinables por periodo, cuenta, categoría, tipo, rango de montos y texto en el concepto. Consulta dinámica con `@RawQuery`.
3. **Recomendaciones.** Alternar Avalancha y Bola de nieve. Sugerencias de ahorro a partir del ingreso, las categorías y los pagos mínimos.
4. **Alertas y cambio de mes.** Notificación local días antes de cada `paymentDueDay`. Al abrir la app o mediante Worker, banner o diálogo al iniciar un mes nuevo para conciliar saldos y deudas reales y reiniciar el ciclo mensual.
5. **Tickets.** Siempre: CameraX y extracción local de texto, con regex de monto y fecha para prellenar el formulario. Si hay API key propia: botón «Analizar con IA» que envía el texto extraído o una imagen comprimida.
6. **MCP.** Módulo `mcp` con servidor Ktor embebido, activado a mano, mostrando IP local y puerto. Herramientas: `add_transaction` (fecha opcional, cuenta, monto, concepto, categoría), `get_account_balances`, `get_debt_recommendations`, `list_categories`.

## UI de la primera iteración

Esqueleto Compose con navegación inferior y recursos `values/strings.xml` y `values-en/strings.xml`. Las pantallas de esta pasada son estructura y navegación; la lógica de negocio vive en los casos de uso y en Room.

## Entregables de código (siguiente iteración)

1. Carpetas y paquetes de Clean Architecture.
2. `libs.versions.toml` y `build.gradle.kts`, con licencias libres verificadas.
3. Capa `data/local`: entidades Room, relaciones, DAOs con filtros dinámicos y `TypeConverter`s.
4. Casos de uso listados arriba.
5. Esqueleto de UI con navegación inferior e i18n.

## Puntos para refinar

- `applicationId` y nombre visible de la app.
- Persistencia de dinero: `Long` en centavos o `String`.
- Fuente de tipo de cambio por defecto (Frankfurter o Banxico) y comportamiento sin red.
- Drive: `appDataFolder` o carpeta dedicada visible para el usuario.
- Motor de texto en el escáner: confirmar que la librería elegida tenga licencia Apache 2.0, MIT o BSD antes de incorporarla.
- Puerto del servidor MCP, interfaz de red y si solo se ofrece en compilaciones de depuración.
- Días de anticipación de las alertas de pago y hora de la notificación.
- Esquema inicial de categorías y cuentas de ejemplo.
- Política de migraciones Room a partir de la versión 1.
