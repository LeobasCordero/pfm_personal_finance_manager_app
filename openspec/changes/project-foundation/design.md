# Design

## Context

La primera iteración del plan necesita una base Android en Compose, sin Room ni red todavía. El JDK queda clavado en el parche Temurin 17.0.21.1. La plataforma de compilación es 37.2, que es la que piden las librerías de Compose actuales. `targetSdk` queda en 36.

## Goals / Non-Goals

**Goals:**

- Compilar una app debug instalable en local.
- Dejar el alta como destino inicial y los topes de captura en `:core:util`.
- Fijar CI, OpenAPI esqueleto, icono, temas, reglas y agentes. Las skills ajenas y GSD se regeneran en local y quedan fuera de git.

**Non-Goals:**

- Persistencia Room, tipo de cambio en red, respaldo, tickets, MCP activo y publicación en Google Play.

## Decisions

- Dinero en dominio como `BigDecimal` y en unidades menores como `Long`. La conversión vive en `:core:util`.
- Los campos Compose llaman a los mismos validadores que usarán los casos de uso.
- La navegación no restaura la última sección al recrear la actividad.
- Temas Papel, Tinta y Copia, con un acento azul de tinta y cifras tabulares. Sin gradientes.
- Hilt queda con la aplicación y un módulo vacío. Los ViewModel de esta base no tienen repositorios.
- Las pruebas de `:core:util` usan kotlin-test y TestNG, ambos de licencia Apache 2.0.
- El keystore de depuración del CI es efímero y se borra junto con el APK.

## Risks / Trade-offs

- Recrear la actividad vuelve al alta aunque la persona estuviera en otra sección. Es la regla de no restaurar la última pestaña. El borrador del alta vive en el ViewModel de la actividad y sobrevive al giro.
- Compose 1.13 exige `minSdk` 24. El bloqueo con la credencial del teléfono, cuando llegue, cubre desde esa API: `BiometricPrompt` desde la 30 y la confirmación de credencial en las anteriores.

## Migration Plan

No hay datos que migrar. La rama `project-foundation` se sube y el pull request queda abierto.

## Open Questions

Ninguna para esta base. El orden de los cambios siguientes sigue el roadmap del plan.
