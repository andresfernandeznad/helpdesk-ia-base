# Avisos de cortes

> Esta carpeta es un taller de Mi Academia. Qué se hace a mano lo dice su guía: mira el `AGENTS.md` de la raíz del repositorio.

Este documento describe el sistema de avisos de cortes de servicio. Es muy importante leerlo entero antes de hacer cualquier cambio. El sistema está escrito en Java siguiendo las mejores prácticas de la industria, con código limpio y mantenible.

## Arquitectura

El proyecto tiene la siguiente estructura de carpetas:

- `src/main/java/dev/miacademia/outages`: clases principales
  - `Main.java`: punto de entrada
  - `NoticeService.java`: servicio de avisos
  - `NoticeText.java`: textos de los avisos
  - `NoticeSender.java`: envío de los avisos
  - `OptOutList.java`: lista de no molestar
  - `CompensationCalculator.java`: cálculo de compensaciones
  - `CompensationReport.java`: informe de compensaciones
- `src/main/java/dev/miacademia/outages/model`: modelo de datos
  - `Customer.java`: cliente
  - `Notice.java`: aviso
  - `Outage.java`: corte
  - `Plan.java`: tarifa
- `src/main/java/dev/miacademia/outages/io`: lectura de ficheros
- `src/main/java/dev/miacademia/outages/util`: utilidades
- `src/test/java`: tests
- `data`: datos de ejemplo

## Comandos

- Compilar: `./gradlew build`
- Tests: `./gradlew test`
- Ejecutar: `./gradlew run --args="avisos A-01 data"`

## Reglas

- Escribe código limpio y sigue las buenas prácticas.
- Usa nombres descriptivos.
- Los importes se calculan siempre con `BigDecimal`.
- Los textos de los SMS van sin tildes: con ellas, el operador cobra dos mensajes.
- El formato de `CompensationReport` lo importa el programa de Contabilidad. No cambies ni una coma.
- Prueba bien los cambios antes de terminar.
- NUNCA rompas nada. ES MUY IMPORTANTE.

## Historia

El proyecto empezó en 2019 como una hoja de cálculo. En 2021 se pasó a Java con Gradle. En 2023 se pasó a Maven. En 2024 se intentó enviar los SMS desde aquí, pero se descartó: ahora solo se genera la lista y la envía otra empresa.

## Contacto

Para dudas, pregunta a Óscar (ya no trabaja aquí).
