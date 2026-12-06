# Spec Delta

## Purpose

Integra el acceso al lector en línea de fuentes educativas dentro de la pantalla de estrategias manteniendo el aviso educativo visible.

## MODIFIED Requirements

### Requirement: Strategies screen states that content is educational material
The system SHALL display a visible notice in the strategies screen and in its online educational reader clarifying that the debt strategies, savings suggestions and linked articles are educational material rather than personalized financial advice.

#### Scenario: Opening the strategies screen
- **WHEN** the person opens the strategies section
- **THEN** the educational disclaimer notice is visible on screen along with the closed list of educational readings

#### Scenario: Opening an educational reading in-app
- **WHEN** the person opens a reading from the closed list
- **THEN** the reader view displays the educational disclaimer notice alongside the article content
