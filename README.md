# HelpDesk IA: punto de partida

Aplicación para gestionar averías y reclamaciones de un operador local de internet. Es el proyecto práctico de [Mi Academia](https://andresfernandeznad.github.io/mi-academia/): cada módulo le añade una pieza.

Este repositorio es el **punto de partida**, no una solución. El operador es un supuesto y todos los datos son inventados.

## Empezar

1. Pulsa **Use this template** → **Create a new repository**. Llámalo `helpdesk-ia` y déjalo público.
2. Abre la guía del ejercicio que te toque y trabaja en su rama:

| Ejercicio | Rama |
| --- | --- |
| [Curso 0: importador de tickets](https://andresfernandeznad.github.io/mi-academia/m/curso-0-java/proyecto) | `curso-0` |
| [Taller de Java: la factura que no cuadra](https://andresfernandeznad.github.io/mi-academia/m/curso-0-java/taller) | `taller-java` |
| [Desarrollar con agentes: tickets estancados](https://andresfernandeznad.github.io/mi-academia/m/desarrollar-con-agentes/proyecto) | `tickets-estancados` |
| [Taller de agentes: el programa que dejó otro](https://andresfernandeznad.github.io/mi-academia/m/desarrollar-con-agentes/taller) | `taller-agentes` |
| [Módulo 1.1: API de avisos](https://andresfernandeznad.github.io/mi-academia/m/http-apis/proyecto) | `modulo-1-1` |
| [Taller de HTTP: las recogidas que nadie encuentra](https://andresfernandeznad.github.io/mi-academia/m/http-apis/taller) | `taller-http` |
| [Módulo 1.2: la base de datos](https://andresfernandeznad.github.io/mi-academia/m/bases-de-datos/proyecto) | `modulo-1-2` |
| [Taller de datos: la base que dejó otro equipo](https://andresfernandeznad.github.io/mi-academia/m/bases-de-datos/taller) | `taller-datos` |
| [Taller de Spring: el almacén que nadie mantiene](https://andresfernandeznad.github.io/mi-academia/m/spring-boot-persistencia/taller) | `taller-spring` |
| [Módulo 1.3: la API con PostgreSQL](https://andresfernandeznad.github.io/mi-academia/m/spring-boot-persistencia/proyecto) | `modulo-1-3` |
| [Módulo 1.4: el reparto de una avería](https://andresfernandeznad.github.io/mi-academia/m/concurrencia-jvm/proyecto) | `modulo-1-4` |
| [Módulo 1.5: la API sale a internet](https://andresfernandeznad.github.io/mi-academia/m/seguridad-web/proyecto) | `modulo-1-5` |
| [Módulo 2.1: la pantalla de los avisos](https://andresfernandeznad.github.io/mi-academia/m/angular-moderno/proyecto) | `modulo-2-1` |
| [Módulo 2.2: los abonos que nadie comprobó](https://andresfernandeznad.github.io/mi-academia/m/tests/proyecto) | `modulo-2-2` |
| [Módulo 2.3: la guardia del lunes](https://andresfernandeznad.github.io/mi-academia/m/observabilidad-despliegue/proyecto) | `modulo-2-3` |

La guía de cada ejercicio explica qué contar y en qué README: el del Curso 0 va en `tickets-cli`, y el del módulo 1.1 sustituye a este.

## Tu tutor

`AGENTS.md` convierte a tu agente de código en un tutor: en las partes a mano pregunta y da pistas, sin escribir la solución; en las partes con agente, trabaja para ti. Ábrelo en la raíz de este repositorio. Son instrucciones, no un candado: un agente puede saltárselas, y entonces te toca a ti pararlo.

## Qué hay aquí

| Carpeta | Contenido |
| --- | --- |
| `tickets-cli/` | CLI del Curso 0, empezada, y sus tests |
| `contract/` | El contrato OpenAPI del módulo 1.1. Lo amplías en la parte 2 |
| `backend/` | Aplicación Spring Boot vacía y los tests de la parte 1 del módulo 1.1 |
| `database/` | Consultas del módulo 1.2, datos de ejemplo y los tests de la parte 1 |
| `assignment/` | Reparto de avisos del módulo 1.4, sin empezar, sus tests y dos programas para diagnosticar |
| `frontend/` | Aplicación de Angular del módulo 2.1, sin empezar, sus tests en un navegador y una API de mentira |
| `compensations/` | Programa heredado del módulo 2.2, con tres fallos y casi sin tests. Aquí los tests los escribes tú |
| `oncall/` | Programa heredado del módulo 2.3, con cuatro averías, y otro del que depende. Aquí los pones en contenedores y averiguas qué les pasa |
| `modulos/` | Tests de los módulos siguientes. La guía de cada uno dice cuándo copiarlos a su sitio |
| `compose.yaml` | PostgreSQL para tu ordenador, desde el módulo 1.2 |
| `AGENTS.md` | Instrucciones para tu agente de código |
| `.github/workflows/` | Pide la corrección en cada push a la rama del módulo |

La corrección usa los tests de la rama [`grader`](https://github.com/andresfernandeznad/helpdesk-ia-base/tree/grader) de este repositorio, no los de tu copia.
