# Personal Financial Manager

Aplicación Android nativa para registrar movimientos, cuentas y deudas. El nombre visible no se traduce. El identificador de la aplicación es `app.pfm.finance`.

En esta etapa la app se instala en un teléfono o emulador de prueba desde Android Studio o con `adb`. No hay ficha de tienda, firma de publicación ni canal de release.

![Marca](docs/images/mark.png)

## Requisitos

- Eclipse Temurin **17.0.21.1** (Adoptium). `java -version` tiene que contener `17.0.21.1`.
- Android SDK con la plataforma 37.2 y build-tools. La app compila contra esa plataforma y declara `targetSdk` 36.
- Un teléfono o emulador con Android 7.0 (API 24) o posterior.

## Instalar el entorno

1. Instala Temurin 17.0.21.1 desde [Adoptium](https://adoptium.net/temurin/releases/?version=17).
2. Instala el Android SDK y define `ANDROID_HOME`, o crea `local.properties` en la raíz con `sdk.dir`. Ese archivo no se versiona.
3. Clona este repositorio.

## Skills y librerías locales

El repositorio versiona las reglas y los agentes de este proyecto, en `.cursor/` y `.agents/`. No versiona skills de terceros ni librerías que cada máquina puede volver a generar. Eso incluye GSD, las skills de OpenSpec, Compose, Android y `frontend-design`.

Desde la raíz, con Node.js:

```bash
npx @opengsd/gsd-core@latest --cursor --local
npx @opengsd/gsd-core@latest --antigravity --local
npx @fission-ai/openspec@2.1.1 init --tools cursor,antigravity --scope project
```

Esas carpetas quedan ignoradas. Si una skill contradice una regla del repositorio o un spec de OpenSpec, manda el repositorio.

## Compilar e instalar

Desde la raíz, con el JDK 17.0.21.1 al frente del `PATH`:

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/pfm_ver<version>_<yyyyMMdd>.apk
```

El APK generado se nombra `pfm_ver<version>.apk` cuando `versionName` cambia respecto a `main`, o `pfm_ver<version>_<yyyyMMdd>.apk` cuando la versión no ha cambiado.

Android Studio abre el mismo proyecto y ejecuta la variante debug. El keystore de depuración queda en la máquina de quien prueba, fuera del repositorio.

Al abrir la app, la pantalla es **Movimiento** (con pestañas para capturar movimientos —incluido el tipo `Ahorro`— y gestionar plantillas). El menú lateral lleva al panel, las cuentas, los gráficos (con filtro mensual de detalle diario y proyección a 3 meses), el resumen (con tips de salud financiera en el resumen mensual), las estrategias, las metas y ahorros (ahorros sin caducidad e historial en pestaña separada), el glosario financiero y las opciones. Al volver a entrar, la app regresa a Movimiento.

## Opciones

Desde **Opciones** se configuran las preferencias locales de la app:

- **Moneda preferida**: configura la moneda base de la app (`MXN` por defecto) y permite convertir automáticamente abonos multimoneda con las tasas guardadas localmente.
- **Recordatorios locales**: programados con WorkManager y entregados con `NotificationManager` del dispositivo, sin servicios push externos. Permite definir los días de anticipación para pagos próximos, la hora diaria de aviso, recordatorios de metas sin abono en el periodo y el aviso de conciliación mensual.
- **Tipo de cambio**: consulta las tasas de `USD`, `JPY`, `CAD`, `HKD` y `SGD` frente a `MXN` desde Frankfurter de forma diaria mediante WorkManager o bajo demanda desde Opciones. `USD` tiene prioridad; si alguna moneda secundaria falla en el primer intento del día, se reintenta hasta el día siguiente conservando el último snapshot disponible.
- **Respaldo, restauración en Google Drive y reinicio local**: guarda un único archivo `.pfmbackup` en `/backup-mpf/` reemplazando el anterior, permite restaurar los datos locales y ofrece una opción con confirmación para restaurar la base de datos local a su estado inicial durante pruebas. Se ejecuta de forma manual o programada diariamente con WorkManager a la hora configurada. La sesión de Google Drive se guarda cifrada en el dispositivo mediante `AndroidKeyStore`, y el respaldo nunca incluye secretos ni la clave de Gemini.
- **Escáner de tickets y clave opcional de Gemini**: desde el alta de movimiento se puede capturar un ticket con la cámara o elegirlo de la galería; la imagen se procesa solo en memoria y nunca se guarda en el dispositivo. Por defecto usa extracción local de texto (monto, fecha y concepto) para prellenar el formulario. De forma opcional, en Opciones se puede guardar una clave propia de Gemini API cifrada en el teléfono mediante `AndroidKeyStore` (sin valor por defecto, excluida de git y de los respaldos `.pfmbackup`) para habilitar el análisis con IA.
- **Bloqueo al volver**: requiere la credencial del dispositivo al regresar a la app desde segundo plano.
- **About y tutorial**: información de Personal Financial Manager, licencias libres de sus dependencias y un tutorial paso a paso dentro de Opciones.

## Estrategias

La sección **Estrategias** incluye estrategias financieras locales y un lector en línea de fuentes educativas de lista cerrada para consulta dentro de la app, con aviso de que se trata de material educativo.

## MCP

El servidor MCP local está disponible únicamente en compilaciones `debug` desde **Opciones**. Escucha solo en `http://127.0.0.1:8765/mcp` y permanece apagado por defecto hasta que la persona lo encienda en el mismo teléfono. Al activarlo, genera en memoria un token Bearer efímero —que nunca se escribe en este archivo, en el repositorio ni en los respaldos— y ofrece un bloque JSON listo para copiar en el cliente de IA local instalado en ese teléfono. Expone las herramientas `add_transaction`, `get_account_balances`, `get_debt_recommendations` y `list_categories`.

La guía en inglés está en [README.en.md](README.en.md).
