# Propuesta: Ahorros sin caducidad, UX por tabs, moneda preferida, gráficos diarios/proyección, tips mensuales y APK versionado

## Motivación
Tras el último merge en `main`, se incorporan mejoras funcionales y de experiencia de usuario solicitadas sobre metas/ahorros, captura de movimientos, panel, cuentas, gráficos, reportes mensuales, formato monetario uniforme y empaquetado de APK.

## Alcance
1. Ahorros sin fecha de caducidad separados de metas, con historial de movimientos en pestaña dedicada.
2. Separación del listado de movimientos en una pestaña independiente del formulario de alta.
3. Selectores (`LedgerSelectField`) para modalidad, plantilla y categoría en alta de movimiento.
4. Mostrar siempre la cuenta (alias o nombre) en cada movimiento listado.
5. Eliminar el título repetitivo en Cuentas.
6. Separar en pestañas las secciones del menú Panel.
7. Filtro de un solo mes en Gráficos con detalle diario y proyección financiera al contar con ≥ 3 meses de datos.
8. Mejor espaciado y legibilidad en tarjetas de metas activas.
9. Abonos a metas/ahorros con selección de moneda y conversión a moneda preferida mediante tipo de cambio guardado.
10. Selección de cuenta origen al abonar a una meta/ahorro, reflejando el movimiento en la lista de movimientos.
11. Formato de moneda con 2 decimales fijos en todos los inputs y labels, con la moneda en fuente más pequeña que el monto.
12. Nuevo tipo de movimiento `Ahorro` en alta de movimiento con cuenta destino y selección de ahorro/meta disponible.
13. Tips y sugerencias de salud financiera en el resumen mensual.
14. Nombre automático del APK `pfm_ver<versionName>.apk` (o `pfm_ver<versionName>_<yyyyMMdd>.apk` si la versión no cambió).

## Fuera de alcance
- Cambios en el servidor MCP o escáner de recibos fuera de compatibilidad de enum `TransactionType.SAVINGS`.
- Fusión del PR en `main`.
