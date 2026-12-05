# Personal Financial Manager

Aplicación Android nativa para registrar movimientos, cuentas y deudas. El nombre visible no se traduce. El identificador de la aplicación es `app.pfm.finance`.

En esta etapa la app se instala en un teléfono o emulador de prueba desde Android Studio o con `adb`. No hay ficha de tienda, firma de publicación ni canal de release.

![Marca](docs/images/mark.svg)

## Requisitos

- Eclipse Temurin **17.0.21.1** (Adoptium). `java -version` tiene que contener `17.0.21.1`.
- Android SDK con la plataforma 37.2 y build-tools. La app compila contra esa plataforma y declara `targetSdk` 36.
- Un teléfono o emulador con Android 7.0 (API 24) o posterior.

## Instalar el entorno

1. Instala Temurin 17.0.21.1 desde [Adoptium](https://adoptium.net/temurin/releases/?version=17).
2. Instala el Android SDK y define `ANDROID_HOME`, o crea `local.properties` en la raíz con `sdk.dir`. Ese archivo no se versiona.
3. Clona este repositorio.

## Compilar e instalar

Desde la raíz, con el JDK 17.0.21.1 al frente del `PATH`:

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android Studio abre el mismo proyecto y ejecuta la variante debug. El keystore de depuración queda en la máquina de quien prueba, fuera del repositorio.

Al abrir la app, la pantalla es el alta de movimiento. El índice lleva al panel, las cuentas, los gráficos, el resumen, las estrategias, las metas y las opciones. Al volver a entrar, la app regresa al alta.

## MCP

El servidor MCP del teléfono llega en un cambio posterior. Cuando exista, escuchará solo en `127.0.0.1`, solo en compilaciones de depuración, y permanecerá apagado hasta que la persona lo encienda en el mismo teléfono. La pantalla mostrará el puerto, un token generado en el dispositivo y un bloque para pegar en el cliente de IA instalado en ese teléfono. Las herramientas serán `add_transaction`, `get_account_balances`, `get_debt_recommendations` y `list_categories`. El token no se escribe en este archivo ni en el repositorio.

La guía en inglés está en [README.en.md](README.en.md).
