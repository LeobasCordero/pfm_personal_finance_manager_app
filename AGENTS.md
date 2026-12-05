# Personal Financial Manager

Antigravity lee este archivo. Las mismas convenciones están en `.agents/rules/pfm-conventions.md` y en `.cursor/rules/pfm-conventions.mdc`.

El nombre visible es Personal Financial Manager y no se traduce. `applicationId`: `app.pfm.finance`. OpenSpec describe el comportamiento. Si una skill contradice el repositorio o un spec, manda el repositorio.

El coordinador no edita código de módulo. Los demás agentes editan solo su área:

- `pfm-domain` — modelo y casos de uso
- `pfm-data` — Room, DataStore, Drive `/backup-mpf/` y red
- `pfm-dashboard` — panel
- `pfm-charts` — gráficos Vico
- `pfm-transactions` — alta, venta, bono, préstamo, traspaso y plantillas
- `pfm-accounts` — alias en todas; últimos 4 dígitos solo en débito y crédito
- `pfm-reports` — resumen mensual y anual, y su exportación
- `pfm-recommendations` — estrategias incluidas y lector en línea
- `pfm-goals` — metas de ahorro
- `pfm-settings` — opciones, temas, recordatorios, horario de respaldo, bloqueo, About y tutorial
- `pfm-scanner` — cámara o galería, sin guardar la imagen
- `pfm-mcp` — localhost en el mismo teléfono, solo debug
- `pfm-platform` — Gradle, JDK, CI, workers, icono y README

JDK fijado: Temurin 17.0.21.1. Texto visible solo en `values/strings.xml` y `values-en/strings.xml`. Si un cambio altera instalación, arranque, opciones o MCP, actualiza `README.md` y `README.en.md` juntos.
