---
trigger: always_on
description: Convenciones de Personal Financial Manager que mandan sobre las skills
---

# Personal Financial Manager

El nombre visible es Personal Financial Manager y no se traduce. `applicationId`: `app.pfm.finance`.

Si una skill contradice una regla de este repositorio o un spec de OpenSpec, manda el repositorio.

- Ninguna clase pasa de 500 líneas. Detekt `LargeClass` lo falla.
- El texto visible vive en `values/strings.xml` y `values-en/strings.xml`. El resto de mensajes vive en constantes de `:core:util`.
- El código compartido de dinero, fechas y errores vive en `:core:util`.
- Solo dependencias Apache 2.0, MIT o BSD, anotadas en `gradle/libs.versions.toml`.
- Sin claves, contraseñas ni tokens en git. `secrets.properties` sigue ignorado. La clave de Gemini no tiene valor por defecto.
- Los límites de captura viven en `:core:util` y la interfaz los aplica. El caso de uso rechaza lo mismo.
- Un campo numérico no acepta el signo menos ni un valor menor que cero. El monto de un movimiento es mayor que cero.
- Nombre y alias: 60. Categoría: 60. Concepto y propósito de una meta: 120. Últimos 4 dígitos: exactamente 4 números.
- JDK fijado: Temurin 17.0.21.1. No uses el flotante `17`.
- Nada se commitea en `main`. Cada cambio de OpenSpec sale de una rama y termina en un pull request abierto, sin fusionarlo.
- Si el cambio altera instalación, arranque, opciones o MCP, actualiza `README.md` y `README.en.md` en el mismo cambio. No cierres la feature si quedaron desfasados.
- El coordinador no edita código de módulo.
- `android-context-builder` no está instalada y no se usa.
