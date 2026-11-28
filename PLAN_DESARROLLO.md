# Plan de desarrollo: prueba DS-FS-20261119-67g1 (Custodia Andina)

Documento de ejecución paso a paso. Respeta `evalu-backend/ARQUITECTURA_BACKEND.md` y `evalu-frontend/ARQUITECTURA_FRONTEND.md`: no se crea estructura base, solo features dentro de las capas existentes. Todo lo que no se puede confirmar con el enunciado o el código queda marcado **Pendiente de validar** y se registra en `DECISIONES.md` como supuesto.

## 1. Estado actual verificado

| Elemento | Hallazgo |
|---|---|
| Repositorio Git | Existe en la raíz, sin commits. No hay `.gitignore` raíz. |
| Backend | Java 21, Spring Boot 4.2, H2 (modo PostgreSQL), `ddl-auto: create-drop`, CORS con `allowedHeaders("*")` (cubre `X-Usuario` y `X-Rol`). Paquetes de dominio e infraestructura vacíos. |
| `GlobalExceptionHandler` | Mapea validación a **400**; el contrato exige **422**. Además registra `ex` completo con `log.error(..., ex)`, y el mensaje de `MethodArgumentNotValidException` incluye el valor rechazado (podría filtrar la cédula). Ambos puntos requieren cambio (tareas B6 y B7). |
| Frontend | Angular 20, Tailwind v4, interceptor `ApiError`, `API_BASE_URL`, placeholder `modules/home`. Karma requiere Chrome. |
| Seguridad/Auth | No hay Spring Security ni se agrega: el gateway entrega `X-Usuario` y `X-Rol`. |

## 2. Dependencias adicionales

| Proyecto | Dependencia | Motivo | Estado |
|---|---|---|---|
| Backend | Ninguna | Todo se resuelve con Spring MVC, JPA, Validation y Mockito. | Confirmado |
| Frontend | `axe-core` (devDependency) | Revisión automática de accesibilidad dentro de `npm test`. | Confirmado (exigido por 7) |
| Frontend | Ninguna más | Formularios reactivos y Tailwind ya existen. | Confirmado |
| Perf | Ninguna (script Node 18+ con `fetch`, reutiliza el Node del frontend) | Medición p95 sin instalar k6. | Pendiente de validar (versión de Node local) |

## 3. Presupuesto de tiempo (120 min)

| Bloque | Min | Acumulado |
|---|---|---|
| T0 Preparación, hora de inicio, `.gitignore`, commit base | 5 | 5 |
| Parte 1 Backend (B1 a B9) | 40 | 45 |
| Parte 2 Frontend (F1 a F7) | 30 | 75 |
| Verificación no funcional (perf y accesibilidad) | 8 | 83 |
| Parte 3 documentos: INCIDENTE, RIESGOS, GUIA-EXTENSION | 12 | 95 |
| DECISIONES.md (cierre; el registro se hace durante el trabajo) | 5 | 100 |
| README | 3 | 103 |
| **Prueba manual (margen explícito)** | **12** | 115 |
| Colchón para imprevistos | 5 | 120 |

Regla de recorte (enunciado 1): si el tiempo no alcanza, el orden es Parte 1, Parte 2, Parte 3. Lo recortado se explica en `DECISIONES.md` (qué faltó y cómo se resolvería). Las horas de inicio, fin de Parte 1 y fin se anotan en `DECISIONES.md` en T0, al cerrar B9 y al terminar.

## 4. Estrategia de commits

- Un commit por tarea o bloque funcional cerrado, con el build o las pruebas de esa tarea en verde.
- Conventional Commits en español, en imperativo: `feat(backend): ...`, `test(backend): ...`, `feat(frontend): ...`, `fix(...)`, `docs: ...`, `chore: ...`.
- Alcances: `backend`, `frontend`, `perf`, `docs`.
- `.gitignore` raíz (T0) excluye: `build/`, `.gradle/`, `node_modules/`, `dist/`, `.angular/`, `*.log`, `.idea/`, `.vscode/`, `.env*`, `HELP.md`.
- Antes de cada commit: `git status` y revisión de que no hay secretos, datos reales de cédulas ni artefactos generados. Los datos de ejemplo del enunciado son ficticios y pueden versionarse.
- Los commits que ya figuran en cada tarea se hacen en ese punto, no al final.

## 5. Modelo de datos

```text
precinto                              evento_custodia
--------                              ---------------
id            BIGINT PK               id              BIGINT PK
serial        VARCHAR(11) UNIQUE      id_evento       UUID UNIQUE NOT NULL   <- idempotencia
cliente       VARCHAR(100)            precinto_id     BIGINT FK -> precinto  NOT NULL
fecha_asignacion DATE                 tipo            VARCHAR(12)
                                      fecha_hora_evento TIMESTAMP (UTC)      <- orden de la cadena
                                      llega_en        TIMESTAMP (UTC)        <- solo auditoría
                                      origen          VARCHAR(20)
                                      inspector       VARCHAR(30)            <- de X-Usuario
                                      placa           VARCHAR(6)
                                      contenedor      VARCHAR(11)
                                      cedula_conductor VARCHAR(10)           <- dato personal
                                      resultado       VARCHAR(10) NULL
                                      observacion     VARCHAR(500) NULL
INDEX idx_evento_cadena (precinto_id, fecha_hora_evento, llega_en)
```

- El estado del precinto **no se almacena**: se calcula del último evento de la cadena ordenada (2 a 8 eventos por precinto), así no hay estado derivado que se desincronice.
- Orden de la cadena: `fecha_hora_evento`, desempate por `llega_en` y luego `id`. Se guarda en UTC (la zona se normaliza al recibir).
- `UNIQUE(id_evento)` y el índice por `(precinto_id, ...)` son la corrección directa del incidente: el servicio actual deduplica con una consulta sin índice sobre 9,2 millones de filas (`dedupe_ms` de 1,3 s a 7 s bajo carga).
- Se necesita `Pendiente de validar`: tabla propia de `cliente` (se asume columna de texto en `precinto`, porque el enunciado no pide gestionar clientes).

## 6. Contrato de API

Base `/api/v1`. Encabezados simulados: `X-Usuario` (obligatorio), `X-Rol` (`INSPECTOR` o `SUPERVISOR`).

### POST `/precintos/{serial}/eventos`

| Resultado | HTTP | Cuerpo |
|---|---|---|
| Evento nuevo registrado | 201 | Evento (cédula **enmascarada** en la respuesta) + `duplicado: false` |
| Mismo `id_evento` ya registrado (también concurrente) | 200 | Evento original + `duplicado: true` (así quien reenvía sabe que ya estaba) |
| Serial mal formado o dígito verificador inválido; campos inválidos | 422 | `ErrorResponseDTO`, `errors[]` con formato `campo: mensaje` |
| Falta `X-Usuario` o `X-Rol` | 401 | `ErrorResponseDTO` |
| Rol distinto de `INSPECTOR` | 403 | `ErrorResponseDTO`. **Pendiente de validar**: el glosario dice que el inspector registra y el supervisor consulta |
| Precinto inexistente | 404 | `ErrorResponseDTO` |
| Viola reglas de la cadena; `id_evento` ya usado en otro precinto | 409 | `ErrorResponseDTO` |
| Error interno | 500 | Mensaje genérico (ya existe) |

Request: `id_evento, tipo, fecha_hora_evento, origen, placa, contenedor, cedula_conductor, resultado, observacion`. El inspector sale de `X-Usuario`, nunca del cuerpo.

Validaciones (espejadas en cliente): `placa ^[A-Z]{3}[0-9]{3}$`, `contenedor ^[A-Z]{4}[0-9]{7}$`, `cedula ^[0-9]{6,10}$`, `origen ^(TAB-[0-9]{3}|garita-web)$`, `observacion` máx. 500, `resultado` obligatorio en VERIFICACION y RETIRO y prohibido en INSTALACION, `observacion` obligatoria si `resultado = VIOLENTADO`, `fecha_hora_evento` con zona.

### GET `/precintos/{serial}`

200 con `{serial, cliente, estado, eventos[]}`; cada evento incluye todos los campos y `llega_en`. `INSPECTOR` recibe `cedula_conductor` con solo los últimos 4 dígitos; `SUPERVISOR` completa. 404 si no existe, 422 si el serial es inválido, 401 sin encabezados. Eventos en orden de cadena.

### Reglas de la cadena (se evalúan sobre la cadena **reordenada por hora del evento** con el evento nuevo incluido)

1. Máximo una INSTALACION y un RETIRO.
2. Ningún evento con hora posterior al RETIRO; ninguna VERIFICACION ni RETIRO anterior a la INSTALACION si esta existe.
3. Ninguna VERIFICACION INTEGRO posterior en el tiempo a una VERIFICACION VIOLENTADO.
4. `fecha_hora_evento` no puede superar la hora del servidor más 5 minutos de tolerancia. **Pendiente de validar** (regla propia; evita fechas futuras en la cadena).
5. Se aceptan verificaciones que llegan antes de la instalación (sincronización desordenada): se valida contra lo existente y se revalida al llegar la instalación. **Pendiente de validar**.
6. La placa de una verificación que difiere de la instalación se acepta sin bloquear. **Pendiente de validar** (caso 12 de los ejemplos; bloquear perdería eventos reales de campo).

### Resultado esperado de los 15 eventos de ejemplo (casos de prueba, en orden de llegada)

| n | Esperado | Motivo |
|---|---|---|
| 1 | 201 | Instalación válida |
| 2 | 201 | Verificación VIOLENTADO |
| 3 | 201 | INTEGRO anterior en el tiempo al VIOLENTADO, llegó tarde |
| 4 | 200 `duplicado=true` | Mismo `id_evento` que el 3 |
| 5 | 201 | Retiro VIOLENTADO; estado final VIOLENTADO |
| 6 | 201 | Verificación antes de que llegue la instalación (regla 5) |
| 7 | 201 | Instalación anterior a la verificación; estado final VERIFICADO |
| 8 | 201 | Instalación por `garita-web` |
| 9 | 201 | Retiro INTEGRO; estado RETIRADO |
| 10 | 409 | Verificación posterior al retiro |
| 11 | 201 | Instalación |
| 12 | 201 | Placa distinta a la instalación aceptada (regla 6) |
| 13 | 422 | Hora del evento 42 min posterior a la llegada (regla 4) |
| 14 | 404 | Serial válido (dígito 4) pero no cargado |
| 15 | 422 | Dígito verificador inválido (esperado 3, recibido 9) |

El reloj del servidor se inyecta como `Clock` para poder reproducir `llega_en` en las pruebas.

## 7. Estructura nueva por feature

### Backend (`com.evalu.tecnica`, feature `custodia`)

```text
domain/model/custodia/        Precinto, EventoCustodia, CadenaCustodia, TipoEvento, ResultadoEvento,
                              EstadoPrecinto, RegistroEventoResult, vob/{Serial, Placa, Contenedor, CedulaConductor}
domain/gateway/               PrecintoRepositoryGateway, EventoCustodiaRepositoryGateway
domain/usecase/custodia/      RegisterEventoCustodiaUseCase, GetPrecintoUseCase
domain/usecase/custodia/exceptions/  PrecintoNotFoundException, CadenaCustodiaInvalidException (409),
                                     DatoInvalidoException (422), EventoIdConflictException (409)
infrastructure/adapter/postgres/entity/      PrecintoJpa, EventoCustodiaJpa
infrastructure/adapter/postgres/repository/  PrecintoRepository, EventoCustodiaRepository
infrastructure/adapter/postgres/mapper/      PrecintoMapper, EventoCustodiaMapper
infrastructure/adapter/postgres/custodia/    PrecintoPostgreSQLRepository, EventoCustodiaPostgreSQLRepository
                                             + exceptions/{PrecintoRepositoryException, EventoCustodiaRepositoryException}
infrastructure/entrypoints/rest/custodia/    PrecintoController, request/RegisterEventoRqDTO,
                                             response/{PrecintoRsDTO, EventoRsDTO, RegistroEventoRsDTO},
                                             mapper/PrecintoRestMapper
```

Decisión de diseño a registrar: la validación de reglas, el bloqueo y la inserción deben ocurrir en **una transacción**. El caso de uso (sin anotaciones Spring) llama a `EventoCustodiaRepositoryGateway.registrar(serial, evento, validadorDeCadena)`. El adaptador abre `@Transactional`, bloquea la fila del precinto (`PESSIMISTIC_WRITE`), busca `id_evento`, carga la cadena, invoca el validador del dominio e inserta. El bloqueo por precinto serializa envíos concurrentes de la misma cadena; `UNIQUE(id_evento)` es la red de seguridad. Alternativas a documentar: control optimista con versión (reintentos bajo contención), transaccionar el caso de uso con `TransactionTemplate` en `ApplicationConfig`, o `SERIALIZABLE` (más costoso).

### Frontend (`src/app/modules/garita/`, reemplaza `modules/home`)

```text
core/services/session.service.ts           Sesión simulada: usuario y rol (signals), cierre de sesión
core/interceptors/session.interceptor.ts   Añade X-Usuario y X-Rol
modules/garita/garita.routes.ts            GARITA_ROUTES
modules/garita/models/precinto.model.ts    Precinto, EventoCustodia, RegistrarEventoRequest, RegistroEventoResponse
modules/garita/services/precinto.service.ts   buscar(serial), registrarEvento(serial, body)
modules/garita/pages/garita-page/          Contenedor: búsqueda + estado + cadena + formulario
modules/garita/components/precinto-search/ Búsqueda por serial
modules/garita/components/cadena-custodia/ Tabla accesible de eventos
modules/garita/components/evento-form/     Formulario reactivo de registro
modules/garita/components/session-bar/     Selector simulado de usuario/rol y botón cerrar sesión
shared/components/error-summary/           Resumen de errores genérico (sin negocio)
```

Rutas: `''` y `'garita'` cargan `GARITA_ROUTES` (lazy); `'**'` redirige. Se elimina `modules/home` y su ruta.

## 8. Tareas

Prioridad: P1 obligatoria, P2 importante, P3 solo si sobra tiempo.

### T0. Preparación (5 min, P1)

1. Anotar hora de inicio y crear `DECISIONES.md` en la raíz con la estructura del enunciado (supuestos, decisiones, fuera de alcance, más tiempo) y estilo de los documentos de arquitectura (título, párrafo de contexto, tablas, bloques de código).
2. Crear `.gitignore` raíz (sección 4).
3. Comprobar `gradlew.bat build` y `npm run build` en verde.
4. **Commit:** `chore: agrega .gitignore y esqueleto base de backend y frontend` (incluye los dos proyectos base, `enunciado-candidato.md`, `PROMPT_PLAN_PRUEBA.md`, `PLAN_DESARROLLO.md`, `DECISIONES.md` inicial).

### Parte 1: Backend (40 min)

**B1. Modelo y value objects del dominio (6 min, P1).** `Serial` (formato `PR` + 8 dígitos + dígito = suma módulo 10), `Placa`, `Contenedor`, `CedulaConductor` (con `masked()` y `toString()` sin el número), enums, `EventoCustodia`, `CadenaCustodia` (reordena y valida las reglas 1 a 3), `Precinto`. Prueba unitaria de `Serial` y de `CadenaCustodia` con los casos 3, 7, 9 y 10.
- Registrar en DECISIONES: cálculo del estado, orden de la cadena, value objects.
- **Commit:** `feat(backend): agrega modelo de custodia y reglas de cadena`.

**B2. Gateways y casos de uso (8 min, P1).** `RegisterEventoCustodiaUseCase.execute(...)`: valida valores, aplica la regla 4 con `Clock`, delega en el gateway y devuelve `RegistroEventoResult(evento, duplicado)`. `GetPrecintoUseCase`. Excepciones del dominio. Pruebas Mockito: camino feliz, duplicado, serial inválido, precinto inexistente, regla de cadena violada.
- **Commit:** `feat(backend): agrega casos de uso de registro y consulta de eventos`.

**B3. Persistencia (8 min, P1).** Entidades JPA con índice `(precinto_id, fecha_hora_evento, llega_en)` y `UNIQUE(id_evento)`; `@Lock(PESSIMISTIC_WRITE)` en la búsqueda del precinto para escritura; consulta de cadena con `@Query` parametrizado; mappers; adaptadores que capturan `RuntimeException` y lanzan `*RepositoryException`. `@ToString.Exclude` en la cédula de `EventoCustodiaJpa`. En la inserción, capturar `DataIntegrityViolationException` por `id_evento` y devolver el existente. Prueba `@DataJpaTest` mínima del adaptador (índice/unicidad). Esta prueba usa `spring-boot-starter-data-jpa-test`, ya incluido.
- **Commit:** `feat(backend): agrega adaptador de persistencia con idempotencia por id_evento`.

**B4. Carga inicial (3 min, P1).** Script `src/main/resources/data.sql` con los 6 precintos de ejemplo (`ASIGNADO`) y `spring.jpa.defer-datasource-initialization: true` en `application.yaml`. **Pendiente de validar** si el script debe ser ejecutable aparte del arranque; se asume que la carga al arrancar cumple.
- **Commit:** `feat(backend): carga los precintos de ejemplo al iniciar`.

**B5. Controller, DTOs y mapper REST (7 min, P1).** `PrecintoController` en `/api/v1/precintos`, `@RequestHeader` para `X-Usuario` y `X-Rol` (401 si faltan, 403 en POST si no es INSPECTOR), DTOs con validaciones Jakarta en español y el mismo mensaje `campo: mensaje`, máscara de cédula según rol en el mapper de respuesta (también en la respuesta del POST), bean de `Clock` y de casos de uso en `ApplicationConfig`.
- **Commit:** `feat(backend): expone endpoints de registro y consulta de precintos`.

**B6. Manejo de errores (3 min, P1).** En `GlobalExceptionHandler`: `MethodArgumentNotValidException` y `ConstraintViolationException` pasan a **422** (actualizar `GlobalExceptionHandlerTest`); handlers 404, 409, 401 y 403 por excepción concreta; `ErrorResponseDTO.errors` con formato `campo: mensaje`.
- **Commit:** `feat(backend): mapea validacion a 422 y agrega errores 401, 403, 404 y 409`.

**B7. Protección de la cédula en registros (2 min, P1).** El handler deja de registrar `ex` completo en validaciones (solo código y nombre de campos, sin valores rechazados). Prueba que dispara un 422 con cédula y comprueba que el log capturado no la contiene (`OutputCaptureExtension`). Sin `logging.level` que imprima el cuerpo ni SQL con parámetros (`format_sql` no imprime valores; no activar `show-sql`).
- **Commit:** `fix(backend): evita que la cedula aparezca en los registros de error`.

**B8. Pruebas de integración con los 15 eventos (6 min, P1).** `@SpringBootTest` + MockMvc, un solo test ordenado que envía los 15 eventos con los resultados de la sección 6 y comprueba estado final por serial. Más: prueba de **concurrencia** (misma `id_evento` desde 20 hilos: una fila, un 201 y el resto 200) y prueba de máscara por rol en GET.
- Comando único en README: `gradlew.bat test`.
- **Commit:** `test(backend): verifica los 15 eventos de ejemplo y la concurrencia`.

**B9. Cierre de Parte 1 (1 min, P1).** Anotar en `DECISIONES.md` la hora de fin de Parte 1. Verificar `gradlew.bat build` en verde.
- **Commit:** `docs: registra decisiones y fin de la parte 1`.

### Parte 2: Frontend (30 min)

**F1. Modelos, sesión simulada e interceptor (5 min, P1).** `precinto.model.ts` espejando los DTO; `SessionService` (usuario y rol en `signal`, solo en memoria; nunca `localStorage`); `session.interceptor.ts` registrado en `app.config.ts` junto al de errores; `PrecintoService` con `API_BASE_URL`. Prueba del servicio con `provideHttpClientTesting` (URL, encabezados, serial codificado).
- **Commit:** `feat(frontend): agrega sesion simulada y servicio de precintos`.

**F2. Búsqueda y cadena de custodia (7 min, P1).** `PrecintoSearch`, `CadenaCustodia`, `GaritaPage`, `GARITA_ROUTES`, ruta lazy en `app.routes.ts`, eliminación de `modules/home`. Estados de carga, vacío, 404 y error en región `aria-live`. Tabla con `<caption>`, `scope`, fechas en hora de Colombia con la zona explícita. Validación del serial en cliente con el mismo dígito verificador.
- **Commit:** `feat(frontend): agrega busqueda de precinto y cadena de custodia`.

**F3. Formulario de registro (8 min, P1).** `EventoForm` reactivo con validadores espejo del servidor (sección 6) y reglas condicionales por tipo (resultado, observación). Comportamiento clave:
- `id_evento` se genera con `crypto.randomUUID()` **una vez por registro** y se reutiliza en cada reintento; se regenera solo tras éxito o formulario nuevo (corrige el patrón de duplicados del incidente).
- Si falla por red o 5xx, conserva lo diligenciado, muestra el error y habilita "Reintentar" con el mismo `id_evento`; botón deshabilitado mientras hay un envío en curso (evita doble clic).
- Respuesta 200 con `duplicado: true`: mensaje "ya estaba registrado", sin tratarlo como error.
- Errores 422 del servidor se asignan a los campos.
- Tras éxito: se limpia el formulario y la cédula no queda en memoria visible ni en el DOM. `autocomplete="off"`, `inputmode="numeric"`, sin la cédula en URL, `console` ni `localStorage`/`sessionStorage`. Al cerrar sesión se vacía el formulario (`SessionService` emite y el formulario se resetea).
- **Commit:** `feat(frontend): agrega formulario de registro con reintento idempotente`.

**F4. Sesión, rol y enmascarado (3 min, P1).** `SessionBar` para elegir usuario y rol y cerrar sesión; el formulario solo se muestra al rol INSPECTOR; la cédula se muestra tal como la entrega el servidor (el servidor decide la máscara, el cliente no la calcula).
- **Commit:** `feat(frontend): agrega barra de sesion simulada y control por rol`.

**F5. Accesibilidad WCAG 2.2 AA (5 min, P1).** Enlace "Saltar al contenido", `lang="es"`, `<main>`, jerarquía de títulos, `<label for>` en todos los campos, instrucciones con `aria-describedby`, `aria-invalid`, resumen de errores con `role="alert"` y foco al resumen al fallar el envío, mensajes de estado en `aria-live="polite"`, foco visible con contraste mínimo 3:1, objetivos táctiles de al menos 24x24 px, sin información solo por color (el estado lleva texto), uso completo con teclado y orden de foco lógico. `ErrorSummary` va en `shared/components/`.
- **Commit:** `feat(frontend): aplica accesibilidad WCAG 2.2 AA a la pantalla de garita`.

**F6. Pruebas del cliente (5 min, P1).** Karma/Jasmine con `TestBed`: validadores (placa, contenedor, cédula, reglas condicionales), reintento con el mismo `id_evento`, limpieza de cédula tras éxito y al cerrar sesión, `duplicado: true`, visibilidad por rol. Prueba de accesibilidad con `axe-core` (sin violaciones en la página con datos y con errores). Instalar `axe-core` con `npm i -D axe-core`.
- **Commit:** `test(frontend): agrega pruebas del formulario, servicio y accesibilidad con axe`.

**F7. Cierre de frontend (2 min, P1).** `npm run build` y `npm test` en verde. Documentar en README cómo se conecta con la API (`API_BASE_URL`, CORS, encabezados simulados).
- **Commit:** `docs: documenta conexion del frontend con la API`.

### Verificación no funcional (8 min)

**N1. Medición de rendimiento (5 min, P1).** `perf/registro-load.mjs` (Node): genera eventos válidos nuevos para precintos distintos con `id_evento` únicos, a 30 solicitudes por segundo, y reporta p50/p95/p99 y errores. Perfil `perf` del backend (`application-perf.yaml` + `PerfDataLoader` solo bajo ese perfil, en `application/config`) que precarga un volumen alto con inserción por lotes. Se espera que H2 en memoria limite el volumen: se mide con el máximo viable (por ejemplo 200.000 precintos y 1 millón de eventos, con `-Xmx2g`) y se documenta el volumen real frente a los 9,2 millones del enunciado. Duración de la corrida: 60 s (el enunciado pide 10 min; se justifica en `DECISIONES.md` y la corrida completa se deja como comando). **Pendiente de validar:** capacidad de memoria del equipo.
- **Commit:** `test(perf): agrega medicion de p95 del registro de eventos`.

**N2. Medición de consulta (1 min, P2).** Mismo script con modo `--get` para p95 de GET.

**N3. Accesibilidad (2 min, P1).** Ya cubierta por la prueba con `axe-core` (F6); anotar en `DECISIONES.md` que no sustituye la prueba manual con lector de pantalla.

### Parte 3: Documentos (12 min)

**D1. `INCIDENTE.md` (6 min, P1).** Estructura: hipótesis descartadas con evidencia; causa raíz y capa; agravantes; corrección inmediata; cómo el corte evita la repetición. Contenido esperado según los datos del enunciado:
- *Descartadas:* fallo de red de patio (el servicio responde sin errores fuera del turno y responde 201 en pocos segundos); tamaño del pool (al subirlo de 10 a 20 empeoró, no mejoró; CPU de BD 96 a 98% con 20 sesiones); lógica de negocio (el 409 de 18:08 es una regla, no un fallo); cambio de código el 7 de noviembre (la carga histórica no cambió el código).
- *Causa raíz (capa de datos/servidor):* la verificación `id_evento` se hace con una consulta sin índice (`dedupe_ms` es 90% o más de `dur_ms`), con costo proporcional al número de filas. La carga de históricos del 7 de noviembre llevó la tabla de 40.000 (piloto) a millones de filas, por eso empezó ese día. Con 120 tabletas sincronizando a la vez la BD se satura (CPU 96%, disco 412 MB/s, 2.981 consultas lentas).
- *Duplicados:* consulta y luego inserción sin restricción única; dos solicitudes con el mismo `id_evento` pasan la consulta antes de que alguna inserte (ver 18:01:20 y 18:01:21, ambas 201 con el mismo `id_evento`). La restricción única falta en el servidor.
- *Agravantes:* cliente con timeout de 5 s y reintento cada 500 ms sin límite y sin espera creciente (598 a 702 intentos por 137 a 150 eventos), que multiplica la carga (tormenta de reintentos); garita que genera un `id_evento` nuevo en cada clic (caso 18:03:09), lo que produce duplicados reales; pool de 20 que se agota; `statement timeout` que devuelve 500 después de que el trabajo siguió ejecutándose; aumento del pool que añade más consultas concurrentes sobre la misma BD saturada.
- *Corrección inmediata en producción:* crear el índice único sobre `id_evento` (`CREATE UNIQUE INDEX CONCURRENTLY`, antes limpiar los duplicados de los 311 precintos sin borrar la cadena: marcar el repetido para revisión); volver el pool a 10 hasta tener el índice; pedir a las tabletas backoff exponencial con jitter y tope de intentos; en garita reutilizar el `id_evento` en el reenvío. **Pendiente de validar:** que se pueda desplegar el cambio de cliente de inmediato; si no, limitar la tasa en el gateway.
- *Cómo lo evita el corte:* `UNIQUE(id_evento)` + inserción idempotente (200 con `duplicado: true`), índice por cadena, bloqueo por precinto, `id_evento` estable en reintentos del formulario, botón bloqueado durante el envío, y la medición p95 de N1.
- **Commit:** `docs: agrega analisis del incidente INC-2611-044`.

**D2. `RIESGOS.md` (3 min, P1).** Tabla con riesgo, probabilidad, impacto y mitigación. Candidatos: contención por bloqueo de precinto en el pico de las 18:00; H2 en memoria sin persistencia ni representatividad del volumen real; cédula en texto plano en BD (cifrado en reposo no implementado); autenticación simulada (confianza en encabezados); relojes de tabletas desajustados que alteran el orden de la cadena; regla de eventos futuros que rechaza eventos legítimos; verificaciones previas a la instalación aceptadas; mismo `id_evento` con contenido distinto; tormenta de reintentos de las tabletas (fuera del corte); crecimiento de tabla a un año (25.000 por día, unos 9 millones más) y particionamiento; tiempo de ejecución de la prueba de carga menor al pedido.
- **Commit:** `docs: agrega registro de riesgos tecnicos`.

**D3. `GUIA-EXTENSION.md` (3 min, P1).** Guía para un desarrollador junior que agrega el tipo `REEMPLAZO` (retira un precinto e instala otro en el mismo contenedor en una sola acción): pasos por archivo en el orden de la receta (enum, reglas de `CadenaCustodia`, DTO y validación del serial del precinto nuevo, caso de uso que afecta **dos** cadenas con bloqueo en orden de serial para evitar interbloqueos, persistencia, cliente con el campo extra), qué pruebas escribir y cómo ejecutarlas. **Pendiente de validar:** cómo se representa el REEMPLAZO en cada cadena (un evento en cada precinto con referencia cruzada) y el contrato exacto; la guía propone un diseño y lo marca como supuesto.
- **Commit:** `docs: agrega guia de extension para el tipo REEMPLAZO`.

### Cierre (8 min)

**C1. `DECISIONES.md` (5 min, P1).** Completar la tabla de supuestos, una entrada `D-nn` por decisión con alternativas y consecuencias, las tres horas, qué se probó y qué no, lo dejado fuera y qué se haría con más tiempo. Decisiones mínimas a cubrir (se registran al tomarlas, esta lista es un recordatorio):

| # | Tema | Decisión |
|---|---|---|
| D-01 | stack | Spring Boot + H2 + Angular, ya provistos; la prueba pide elegir entre los de IAS (**Pendiente de validar** cuáles son). |
| D-02 | datos | Estado calculado, no almacenado. |
| D-03 | datos | Hora en UTC, orden por hora del evento. |
| D-04 | datos | `UNIQUE(id_evento)` + índice por cadena. |
| D-05 | patrón | Registro con bloqueo por precinto y validador de dominio dentro de la transacción del gateway. |
| D-06 | API | Duplicado devuelve 200 con `duplicado: true`. |
| D-07 | API | Validación a 422 (cambia el handler global). |
| D-08 | seguridad | Cédula enmascarada también en la respuesta del POST; no se registra en logs. |
| D-09 | seguridad | Rol INSPECTOR registra; SUPERVISOR solo consulta. |
| D-10 | diseño | Reglas 4, 5 y 6 de la cadena. |
| D-11 | cliente | `id_evento` estable entre reintentos. |
| D-12 | cliente | Sesión solo en memoria; limpieza al terminar y al cerrar sesión. |
| D-13 | pruebas | Corrida de 60 s y volumen reducido; `axe-core` en Karma. |
| D-14 | proceso | `DECISIONES.md` combina la plantilla del enunciado con el estilo de los documentos de arquitectura. |
| D-15 | dependencias | Solo `axe-core` como dependencia nueva. |

- **Commit:** `docs: completa el registro de decisiones`.

**C2. README (3 min, P1).** Requisitos, instalación, ejecución del backend y del frontend, comando único de pruebas de cada proyecto (`gradlew.bat test`, `npm test`), medición de rendimiento, conexión cliente-API, usuarios simulados y mapa de documentos.
- **Commit:** `docs: agrega README con instalacion, ejecucion y pruebas`.

### Prueba manual (12 min, margen explícito, P1)

**M1. Lista de verificación.** Marcar cada punto; los fallos se corrigen con un commit `fix(...)`.

Backend (con `curl` o el cliente HTTP del IDE):
- [ ] Arranca sin errores y carga los 6 precintos (`GET /api/v1/precintos/PR204811376` → 200, `ASIGNADO`).
- [ ] Los 15 eventos de ejemplo devuelven los códigos de la sección 6.
- [ ] Reenviar el evento 1 devuelve 200 con `duplicado: true` y la cadena no crece.
- [ ] GET como `INSPECTOR` muestra la cédula `******2317`; como `SUPERVISOR`, completa.
- [ ] Sin `X-Usuario` responde 401; con serial de dígito inválido responde 422.
- [ ] Cadena ordenada por hora del evento, no por llegada (precinto `PR204811376`).
- [ ] El log de la aplicación no contiene ninguna cédula tras los casos anteriores.

Frontend (Chrome, Edge y Firefox si están instalados):
- [ ] Buscar un serial existente, inexistente y mal formado muestra el mensaje correcto.
- [ ] Registrar una instalación y una verificación VIOLENTADO sin observación muestra el error junto al campo y en el resumen.
- [ ] Con el backend detenido, el envío falla, el formulario conserva los datos y "Reintentar" funciona al volver a levantarlo, sin duplicar el evento.
- [ ] Tras un registro exitoso el formulario queda vacío; la cédula no está en `localStorage`, `sessionStorage` ni en la URL.
- [ ] Cerrar sesión vacía el formulario y la cadena.
- [ ] Recorrido solo con teclado: saltar al contenido, buscar, completar y enviar; foco visible en todo momento.
- [ ] Lector de pantalla (NVDA o Narrador): se anuncian etiquetas, errores y el resultado del registro.
- [ ] Zoom al 200% y ancho de 320 px sin pérdida de contenido.
- [ ] Con rol SUPERVISOR no aparece el formulario y la cédula se ve completa.

Entrega:
- [ ] `gradlew.bat test` y `npm test` en verde desde un clon limpio; `git status` limpio; historia de commits pequeños.
- [ ] Las tres horas están en `DECISIONES.md`; los cinco documentos obligatorios existen.

## 9. Resumen de pendientes de validar

| # | Pendiente | Supuesto con el que se avanza |
|---|---|---|
| 1 | Stack permitido por IAS | Se usa el de los proyectos base. |
| 2 | ¿Puede el SUPERVISOR registrar eventos? | No; 403. |
| 3 | Código HTTP para el duplicado | 200 con `duplicado: true`. |
| 4 | Verificación antes de la instalación | Se acepta y se revalida después. |
| 5 | Placa distinta entre eventos de un mismo precinto | Se acepta. |
| 6 | Eventos con hora futura | Se rechazan por encima de 5 min de tolerancia. |
| 7 | Retiro con resultado INTEGRO después de un VIOLENTADO | Se acepta; la regla del enunciado solo restringe verificaciones. |
| 8 | Mismo `id_evento` con contenido distinto | Se devuelve el original, no se compara. |
| 9 | Cliente como texto en `precinto` | Sí. |
| 10 | Script de carga como `data.sql` al arrancar | Sí. |
| 11 | Capacidad de memoria para la prueba de carga | Volumen reducido y documentado. |
| 12 | Representación del REEMPLAZO | Se propone un diseño en la guía. |
