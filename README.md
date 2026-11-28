# Custodia Andina: corte de registro y consulta de la cadena de custodia

Prueba técnica DS-FS-20261119-67g1. El repositorio contiene el servicio (`evalu-backend`, Spring Boot + H2), la pantalla de garita (`evalu-frontend`, Angular + Tailwind), una medición de rendimiento (`perf`) y los documentos de análisis.

## Requisitos

| Herramienta | Versión | Para qué |
|---|---|---|
| JDK | 21 | Backend (el wrapper de Gradle descarga Gradle) |
| Node.js | 18 o superior (probado con 22) | Frontend y medición de rendimiento |
| Google Chrome | Reciente | `npm test` usa Karma con ChromeHeadless |

## Instalación y ejecución

Backend (puerto 8080, base H2 en memoria con los 6 precintos de ejemplo cargados al arrancar):

```bash
cd evalu-backend
gradlew.bat bootRun          # Windows
./gradlew bootRun            # Linux o macOS
```

Frontend (http://localhost:4200):

```bash
cd evalu-frontend
npm install
npm start
```

## Pruebas (un comando por proyecto)

```bash
cd evalu-backend  && gradlew.bat test    # unitarias, adaptador, controller, 15 eventos de ejemplo, concurrencia
cd evalu-frontend && npm test            # Karma + Jasmine en ChromeHeadless, incluye axe-core
```

El backend incluye `EventosDeEjemploIntegrationTest` (los 15 eventos del enunciado en orden de llegada, con el reloj del servidor controlado) y `ConcurrenciaIntegrationTest` (20 hilos con el mismo `id_evento`). El frontend incluye la revisión automática de accesibilidad con `axe-core` sobre la página con datos y con errores de validación.

## Medición de rendimiento

Arranque el backend con el perfil `perf`, que precarga 250.000 precintos y 1 millón de eventos con inserción por lotes (unos 30 s):

```bash
cd evalu-backend
set JAVA_TOOL_OPTIONS=-Xmx2g
gradlew.bat bootRun --args=--spring.profiles.active=perf
```

En otra terminal, desde la raíz del repositorio:

```bash
node perf/registro-load.mjs --mode=post --duration=60     # registro: 30 solicitudes/s, meta p95 <= 300 ms
node perf/registro-load.mjs --mode=get  --duration=30     # consulta: meta p95 <= 200 ms
node perf/registro-load.mjs --mode=post --duration=600    # corrida completa de 10 minutos del enunciado
```

El script espera a que termine la carga, reporta p50, p95 y p99, y sale con código distinto de cero si no cumple la meta. Resultados y límites de la medición: ver `DECISIONES.md` (D-11).

## Conexión del frontend con la API

- **URL base:** el token `API_BASE_URL` (`evalu-frontend/src/app/core/config/api.config.ts`) apunta a `http://localhost:8080/api/v1`. Los servicios lo inyectan; no hay URLs escritas en el código.
- **CORS:** el backend permite el origen `http://localhost:4200` en `/api/**` (propiedad `app.cors.allowed-origins`, variable `APP_CORS_ALLOWED_ORIGINS`) y acepta cualquier encabezado, incluidos `X-Usuario` y `X-Rol`.
- **Encabezados simulados:** el interceptor `session.interceptor.ts` añade `X-Usuario` y `X-Rol` a cada llamada con los datos de la sesión simulada. En producción los entregaría el gateway corporativo.
- **Errores:** el interceptor `http-error.interceptor.ts` convierte las respuestas de error al formato `ApiError` (`timestamp, status, error, errors[]`); los errores 422 llegan como `campo: mensaje`.

### Usuarios simulados

| Usuario | Rol | Puede |
|---|---|---|
| `INS-114`, `INS-207` | `INSPECTOR` | Consultar y registrar eventos. La cédula se ve con solo los últimos 4 dígitos. |
| `SUP-001` | `SUPERVISOR` | Solo consultar. La cédula se ve completa. No ve el formulario y el servidor responde 403 al POST. |

Para probar la API directamente: `curl -H "X-Usuario: INS-114" -H "X-Rol: INSPECTOR" http://localhost:8080/api/v1/precintos/PR204811376`.

## Contrato de la API

Base `/api/v1`. Encabezados obligatorios `X-Usuario` y `X-Rol`. Todos los campos del JSON usan `snake_case`.

| Operación | Resultado | HTTP |
|---|---|---|
| `POST /precintos/{serial}/eventos` | Evento nuevo (cédula enmascarada) con `duplicado: false` | 201 |
| | Mismo `id_evento` ya registrado, con `duplicado: true` | 200 |
| | Campos inválidos o serial mal formado, con `errors[]` en formato `campo: mensaje` | 422 |
| | Falta `X-Usuario` o `X-Rol` | 401 |
| | Rol distinto de `INSPECTOR` | 403 |
| | Precinto inexistente | 404 |
| | Viola las reglas de la cadena o `id_evento` ya usado en otro precinto | 409 |
| `GET /precintos/{serial}` | `{serial, cliente, estado, eventos[]}` en orden de la hora del evento | 200, 401, 404, 422 |

## Mapa de documentos

| Documento | Contenido |
|---|---|
| `DECISIONES.md` | Supuestos, decisiones con alternativas, lo probado, lo que quedó fuera |
| `INCIDENTE.md` | Análisis del incidente INC-2611-044: causa raíz, agravantes, corrección |
| `RIESGOS.md` | Riesgos técnicos del corte con probabilidad, impacto y mitigación |
| `GUIA-EXTENSION.md` | Guía para agregar el tipo de evento `REEMPLAZO` |
| `evalu-backend/ARQUITECTURA_BACKEND.md` | Reglas de la arquitectura hexagonal del backend |
| `evalu-frontend/ARQUITECTURA_FRONTEND.md` | Reglas de la arquitectura del frontend |
| `enunciado-candidato.md`, `PLAN_DESARROLLO.md`, `PROMPT_PLAN_PRUEBA.md` | Enunciado y plan de ejecución |
