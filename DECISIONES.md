# Registro de decisiones — DS-FS-20261119-67g1

Este documento recoge las decisiones que tomé al resolver la prueba de Custodia Andina (corte de registro y consulta de la cadena de custodia). Cada decisión dice qué alternativas consideré, por qué elegí la que elegí y dónde se ve en el repositorio.

Inicio: 17:23 · Fin de la Parte 1: 17:36 · Fin: 17:58

Las horas son las del reloj de mi equipo el 28 de noviembre de 2026.

## Supuestos

Cuando el enunciado no decía algo, decidí y lo anoté aquí para poder cambiarlo rápido si resulta falso.

| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|
| S-01 | El SUPERVISOR no registra eventos: el POST responde 403. | El glosario dice que el inspector registra y el supervisor consulta. | Quitaría la comprobación de rol en `PrecintoController`. |
| S-02 | Un reenvío del mismo `id_evento` responde 200 con `duplicado: true`. | El enunciado pide que quien reenvía sepa que ya estaba, pero no define el código. Con 200 el cliente no lo trata como un alta nueva. | Cambiaría el estado en `PrecintoController` y las dos pruebas que lo verifican. |
| S-03 | Una verificación que llega antes que su instalación se acepta y se revalida cuando llega la instalación. | La sincronización llega desordenada (casos 6 y 7). | Rechazaría con 409 en `CadenaCustodia.validar()`. |
| S-04 | Una placa distinta entre eventos del mismo precinto se acepta (caso 12). | Bloquearla perdería eventos reales de campo. | Agregaría la comparación en el validador de la cadena. |
| S-05 | La hora del evento no puede superar la hora del servidor más 5 minutos. | El caso 13 (42 minutos en el futuro) exige alguna regla, y 5 minutos cubre desajustes pequeños de reloj. | Cambiaría `TOLERANCIA_FUTURO` en el caso de uso y su espejo en el cliente. |
| S-06 | Un retiro INTEGRO después de una verificación VIOLENTADO se acepta. | La regla del enunciado solo restringe verificaciones. | Extendería la regla 3 de `CadenaCustodia` a los retiros. |
| S-07 | Mismo `id_evento` con contenido distinto: devuelvo el original sin compararlo. | El enunciado no define el caso y comparar agrega reglas que no pidieron. | Compararía los campos al detectar un duplicado y respondería 409 si difieren. |
| S-08 | El cliente es un texto en `precinto`, no una entidad. | El enunciado no pide gestionar clientes. | Agregaría la tabla `cliente` y una clave foránea. |
| S-09 | El script de carga es el `data.sql` que se ejecuta al arrancar. | El enunciado pide "un script que cargue los precintos de ejemplo". | Separaría el script y su ejecución manual. |
| S-10 | Con la memoria de mi equipo, la prueba de carga usa 1,25 millones de filas y 60 segundos. | H2 en memoria no soporta 9,2 millones de filas con `-Xmx2g`. | Repetiría la prueba con PostgreSQL y el volumen completo. |
| S-11 | El diseño de REEMPLAZO de `GUIA-EXTENSION.md` es una propuesta mía. | El enunciado no define cómo se representa ni el contrato. | Rehacería los pasos 1, 4 y 5 de la guía. |
| S-12 | Un `X-Rol` desconocido recibe 403, y la ausencia de `X-Usuario` o `X-Rol` recibe 401. | El gateway solo entrega `INSPECTOR` o `SUPERVISOR`. | Trataría el valor desconocido como 401. |
| S-13 | La pantalla de garita registra siempre con `origen = garita-web`. | El enunciado define ese origen para la garita y pedírselo al usuario solo agrega errores. | Agregaría el campo al formulario con la validación `TAB-nnn` o `garita-web`. |

## Decisiones

### D-01 Stack y arquitectura de los proyectos base
- **Tema:** stack, arquitectura
- **Contexto:** el enunciado pide elegir lenguaje, framework, motor y cliente "entre los que usa IAS" y no los lista. Antes de empezar los 120 minutos preparé los dos proyectos vacíos para no gastar el tiempo de la prueba en configuración.
- **Alternativas consideradas:** armar el stack con el que tengo menos práctica, o uno con el que ya trabajo. Descarté usar un framework distinto porque me quitaba tiempo de las reglas de negocio.
- **Decisión:** backend en Java 21 con Spring Boot, JPA y H2, con arquitectura hexagonal (dominio, casos de uso, gateways y adaptadores), y frontend en Angular 20 con Tailwind organizado por funcionalidad. Dejé la estructura y las reglas escritas en `ARQUITECTURA_BACKEND.md` y `ARQUITECTURA_FRONTEND.md`, y durante la prueba solo agregué features dentro de esas capas.
- **Por qué:** conozco la arquitectura hexagonal y me permite aislar las reglas de la cadena de custodia de la base de datos y del framework web. Así el cambio de motor o de capa REST no toca el dominio, y puedo probar los casos de uso sin levantar Spring.
- **Consecuencias y trade-offs:** H2 en memoria no representa a PostgreSQL ni soporta el volumen real (R-02 en `RIESGOS.md`). Los gateways dejan el cambio de motor limitado a la capa de adaptadores.
- **Dónde se ve:** `evalu-backend/`, `evalu-frontend/` y sus documentos de arquitectura.

### D-02 El estado se calcula y la cadena se ordena por la hora del evento
- **Tema:** datos
- **Contexto:** el glosario define la cadena como la secuencia ordenada por la hora en que ocurrieron los eventos, y el estado es el que deja el último. Los eventos tardíos reordenan la cadena (caso 3).
- **Alternativas consideradas:** guardar una columna `estado` y actualizarla en cada registro, u ordenar por hora de llegada. La columna se desincroniza cuando llega un evento anterior en el tiempo, y ordenar por llegada rompe la cadena que se entrega a la aseguradora.
- **Decisión:** no guardo el estado: lo calculo del último evento de la cadena ordenada (hora del evento, desempate por llegada y luego por id). Guardo las horas en UTC y la pantalla las muestra en hora de Colombia (UTC-5) con la zona explícita.
- **Por qué:** cada precinto tiene entre 2 y 8 eventos, así que calcularlo cuesta casi nada y no queda un dato derivado que corregir.
- **Consecuencias y trade-offs:** no puedo filtrar por estado en SQL (nadie lo pidió). Un reloj de tableta mal puesto altera el orden (R-08).
- **Dónde se ve:** `CadenaCustodia`, `findCadenaBySerial`, `cadena-custodia.ts`.

### D-03 Restricción única en `id_evento` e índice por cadena
- **Tema:** datos, rendimiento
- **Contexto:** al analizar el incidente concluí que la causa es una consulta de duplicados sin índice sobre 9,2 millones de filas (ver `INCIDENTE.md`).
- **Alternativas consideradas:** consultar sin restricción como hace el servicio actual; un índice no único, que acelera la consulta pero no impide el duplicado concurrente; o una restricción única más un índice compuesto `(precinto_id, fecha_hora_evento, llega_en)`.
- **Decisión:** la tercera.
- **Por qué:** quiero que la base de datos garantice la unicidad y no el código, y el índice compuesto cubre la lectura de la cadena y su orden.
- **Consecuencias y trade-offs:** un índice más por cada escritura, con un costo pequeño. Medí un p95 de 9,2 ms al registrar con 1 millón de eventos cargados.
- **Dónde se ve:** `EventoCustodiaJpa` (`uk_evento_id_evento`, `idx_evento_cadena`).

### D-04 Registro atómico con bloqueo por precinto
- **Tema:** patrón, arquitectura
- **Contexto:** dos solicitudes simultáneas del mismo precinto no deben dejar dos instalaciones ni dos copias del mismo evento, y las reglas deben validarse sobre la misma cadena que se escribe.
- **Alternativas consideradas:** control optimista con versión (sin bloqueos, pero con reintentos bajo contención), `SERIALIZABLE` (correcto pero más costoso y con abortos), transaccionar el caso de uso con `TransactionTemplate` desde `ApplicationConfig`, o bloquear la fila del precinto.
- **Decisión:** bloqueo pesimista de la fila del precinto. El caso de uso, sin anotaciones de Spring, llama a `gateway.registrar(serial, evento, validador)`; el adaptador abre la transacción, bloquea el precinto, busca el `id_evento`, carga la cadena, ejecuta el validador del dominio e inserta. `UNIQUE(id_evento)` queda como red de seguridad.
- **Por qué:** las cadenas son cortas y el bloqueo dura una consulta indexada y una inserción. Con precintos distintos no hay contención, y las reglas siguen en el dominio sin que éste conozca la transacción.
- **Consecuencias y trade-offs:** los envíos simultáneos al mismo precinto esperan en fila (R-01). En el adaptador usé `TransactionTemplate` en lugar de `@Transactional`, porque la violación de `UNIQUE(id_evento)` ocurre al confirmar y deja inservible la sesión de esa transacción. Capturo la violación fuera de ella y abro una transacción nueva que devuelve el evento existente (o 409 si pertenece a otro precinto).
- **Dónde se ve:** `EventoCustodiaPostgreSQLRepository`, `RegisterEventoCustodiaUseCase`, `ConcurrenciaIntegrationTest` (20 hilos, una fila).

### D-05 El reenvío responde 200 con `duplicado: true`
- **Tema:** API
- **Contexto:** quien reenvía debe poder saber que el evento ya estaba registrado.
- **Alternativas consideradas:** 201 siempre (el cliente no distingue), 409 (la tableta lo trataría como error y podría reintentar sin fin) o 200 con un indicador y el evento original.
- **Decisión:** 200 con `{duplicado, evento}`.
- **Por qué:** para la tableta el reenvío es un éxito, porque el evento ya está. Para la garita se traduce en un mensaje "ya estaba registrado", sin error.
- **Consecuencias y trade-offs:** la respuesta es anidada y el cliente lee `respuesta.evento`.
- **Dónde se ve:** `PrecintoController`, `RegistroEventoRsDTO`, caso 4 de `EventosDeEjemploIntegrationTest`.

### D-06 Validación con 422 y errores por excepción concreta
- **Tema:** API
- **Contexto:** el contrato pide 422 con la lista de campos inválidos y el `GlobalExceptionHandler` que dejé en el esqueleto devolvía 400.
- **Alternativas consideradas:** dejar 400 en el handler global y devolver 422 solo en este endpoint, o cambiar el handler global.
- **Decisión:** cambié el handler global. Validación y `DatoInvalidoException` dan 422 con `errors[]` en formato `campo: mensaje` y nombres en `snake_case`; agregué handlers 401, 403, 404 y 409 por excepción concreta. El JSON mal formado sigue en 400. Para que el 422 sea siempre el mismo, el DTO recibe `tipo` y la fecha como texto y el caso de uso los valida con value objects, acumulando todos los errores.
- **Por qué:** quiero una sola convención en todo el servicio y que la lista de errores esté completa.
- **Consecuencias y trade-offs:** modifico una regla de `ARQUITECTURA_BACKEND.md` (400 para validación) y dejo las reglas básicas duplicadas en el DTO y en los value objects, con mensajes idénticos. Actualicé `GlobalExceptionHandlerTest`.
- **Dónde se ve:** `GlobalExceptionHandler`, `RegisterEventoRqDTO`, `RegisterEventoCustodiaUseCase`, `PrecintoControllerTest`.

### D-07 La cédula se enmascara en las respuestas y no se registra
- **Tema:** seguridad
- **Contexto:** la cédula es un dato personal y el enunciado prohíbe que aparezca completa en registros y URLs.
- **Alternativas consideradas:** enmascarar solo en el GET, enmascarar también en la respuesta del POST, o calcular la máscara en el cliente.
- **Decisión:** el servidor enmascara según el rol, también en la respuesta del POST. La cédula viaja solo en el cuerpo. `CedulaConductor` y `NuevoEventoDetail` no la imprimen en `toString()`, y `EventoCustodiaJpa` la excluye. En errores 4xx el handler registra solo el estado y los nombres de campo: el mensaje de `MethodArgumentNotValidException` incluye el valor rechazado, que podía ser la cédula.
- **Por qué:** el log es la fuga más probable y el cliente no debe conocer la cédula completa si no le corresponde.
- **Consecuencias y trade-offs:** un 4xx deja menos detalle para depurar. Queda el riesgo de la traza de un 500 inesperado (R-15).
- **Dónde se ve:** `PrecintoRestMapper`, `GlobalExceptionHandler`, pruebas `laCedulaNoApareceEnLosRegistrosAlFallarLaValidacion` y `validationFailureDoesNotLogRejectedValue`.

### D-08 Roles: el INSPECTOR registra y el SUPERVISOR consulta
- **Tema:** seguridad
- **Contexto:** `X-Rol` solo tiene dos valores y el glosario separa las funciones.
- **Alternativas consideradas:** que cualquier rol registre, o solo el INSPECTOR.
- **Decisión:** solo el INSPECTOR registra. El inspector del evento sale de `X-Usuario`, nunca del cuerpo. No agregué Spring Security: el gateway ya autentica y el enunciado pide simular los encabezados.
- **Por qué:** mínimo privilegio y trazabilidad de quién registró.
- **Consecuencias y trade-offs:** dependo de la confianza en los encabezados (R-13). El 401 se evalúa antes que la validación del cuerpo y el 403 después.
- **Dónde se ve:** `PrecintoController`, `PrecintoRestMapper.toRol`.

### D-09 Reglas propias de la cadena (hora futura, verificaciones tempranas, placa distinta)
- **Tema:** diseño
- **Contexto:** los casos 6, 12 y 13 piden decidir fuera de lo que dice el enunciado.
- **Alternativas consideradas:** rechazar o aceptar verificaciones anteriores a la instalación; bloquear o aceptar una placa distinta; rechazar toda hora futura o dar una tolerancia.
- **Decisión:** acepto verificaciones anteriores a la instalación y las revalido cuando llega la instalación; acepto la placa distinta; rechazo con 422 las horas futuras con más de 5 minutos de tolerancia.
- **Por qué:** las tabletas sincronizan desordenadas y bloquear eventos reales rompería la cadena. Una hora futura, en cambio, no puede ser verdad.
- **Consecuencias y trade-offs:** ver R-09, R-10 y R-12.
- **Dónde se ve:** `RegisterEventoCustodiaUseCase`, `CadenaCustodia`, casos 6, 12 y 13.

### D-10 En el formulario, `id_evento` estable y nada de cédula guardada
- **Tema:** cliente, seguridad
- **Contexto:** en el incidente la garita genera un `id_evento` nuevo en cada clic (18:03:02 y 18:03:09), lo que produce un duplicado real. Además los computadores de garita se comparten por turno y la cédula no puede quedar en el navegador.
- **Alternativas consideradas:** generar el identificador al enviar o al crear el formulario; guardar un borrador en `localStorage` para sobrevivir a una recarga o dejar todo en memoria.
- **Decisión:** genero el `id_evento` al crear el formulario y lo reutilizo en cada reintento; lo regenero solo tras un éxito o al limpiar. El botón queda deshabilitado durante el envío. Con la red caída el formulario conserva lo diligenciado y el botón pasa a "Reintentar envío". La sesión y el formulario viven solo en memoria: tras un éxito o al cerrar sesión el formulario se vacía, también en el DOM, y la cédula nunca va en la URL, `console` ni almacenamiento.
- **Por qué:** con el mismo identificador, el servidor convierte el reenvío en una respuesta 200 idempotente, y la memoria cumple la restricción sin cifrado en el cliente.
- **Consecuencias y trade-offs:** si se cierra la pestaña con un envío pendiente, se pierde (R-21). Reutilizo el identificador aunque el servidor responda 409; "Limpiar formulario" genera uno nuevo.
- **Dónde se ve:** `evento-form.ts`, `session.service.ts`, `garita-page.ts`.

### D-11 Medición de rendimiento acotada a lo que cabe en mi equipo
- **Tema:** pruebas, rendimiento
- **Contexto:** el enunciado pide p95 de 300 ms con 30 solicitudes por segundo durante 10 minutos y con el volumen real.
- **Alternativas consideradas:** k6 u otra herramienta externa, que añade una dependencia, o un script de Node con `fetch`; correr 10 minutos o 60 segundos.
- **Decisión:** `perf/registro-load.mjs` sin dependencias, y un perfil `perf` del backend que precarga 250.000 precintos y 1 millón de eventos por lotes. Corrida de 60 segundos para registro y de 30 para consulta.
- **Por qué:** con H2 en memoria y `-Xmx2g` no caben 9,2 millones de filas, así que medí con el máximo viable y lo dejo dicho.
- **Resultados (H2 en memoria, 250.000 precintos y 1 millón de eventos):**

| Medición | Solicitudes | p50 | p95 | p99 | Errores |
|---|---|---|---|---|---|
| Registro a 30/s durante 60 s (meta p95 300 ms) | 1.800 | 4,6 ms | 9,2 ms | 17,4 ms | 0 (todas 201) |
| Consulta a 30/s durante 30 s (meta p95 200 ms) | 900 | 3,2 ms | 5,1 ms | 6,1 ms | 0 (todas 200) |

- **Consecuencias y trade-offs:** el resultado muestra el efecto del índice, no la capacidad con PostgreSQL ni a 10 minutos (R-03). Cada solicitud va a un precinto distinto, así que no mide contención por precinto (R-01). La corrida completa queda como comando (`--duration=600`).
- **Dónde se ve:** `perf/registro-load.mjs`, `application-perf.yaml`, `PerfDataLoader`.

### D-12 Accesibilidad con HTML nativo y validación espejo en el cliente
- **Tema:** cliente
- **Contexto:** WCAG 2.2 AA, uso con teclado y lector de pantalla, y validación coherente entre cliente y servidor.
- **Alternativas consideradas:** una biblioteca de componentes accesibles (dependencia nueva) o HTML nativo con Tailwind; validar solo en el servidor o replicar las reglas en el cliente.
- **Decisión:** HTML nativo con enlace "Saltar al contenido", `<main>`, jerarquía de títulos, `label for`, ayudas con `aria-describedby`, `aria-invalid`, resumen de errores con `role="alert"` y foco, regiones `aria-live="polite"`, tabla con `<caption>` y `scope`, estado con texto además del color, foco visible y objetivos de al menos 40 px. Repliqué en `evento.validators.ts` las reglas del servidor (placa, contenedor, cédula, serial con dígito verificador, hora no futura, resultado y observación condicionales) y asigno los errores 422 a los campos.
- **Por qué:** el HTML semántico es lo más compatible con lectores de pantalla, y los mismos mensajes en las dos capas evitan sorpresas.
- **Consecuencias y trade-offs:** mantener las reglas en dos lugares. La tabla tiene 10 columnas y se desplaza horizontalmente en una región con foco por teclado, que es una excepción permitida para tablas de datos. El resumen de errores es genérico y vive en `shared/`.
- **Dónde se ve:** `app.html`, `styles.scss`, `error-summary.ts`, `cadena-custodia.ts`, `evento-form.ts`.

### D-13 Una sola dependencia nueva
- **Tema:** dependencias
- **Contexto:** `ARQUITECTURA_BACKEND.md` pide no agregar librerías salvo necesidad real.
- **Alternativas consideradas:** k6, Playwright, Testcontainers y Spring Security, que descarté; `axe-core`, que necesitaba para cumplir la revisión automática de accesibilidad que pide el punto 7 del enunciado.
- **Decisión:** solo `axe-core` como `devDependency` del frontend. El backend no agrega ninguna.
- **Por qué:** todo lo demás se resuelve con Spring MVC, JPA, Validation, Mockito y Karma.
- **Consecuencias y trade-offs:** no hay pruebas con un navegador real contra la API. `axe-core` no sustituye una prueba con lector de pantalla.
- **Dónde se ve:** `evalu-frontend/package.json`, `garita-page.spec.ts`.

## Cambios respecto a mi plan inicial

| Plan | Lo que hice | Motivo |
|---|---|---|
| Commits separados para el 422 y para la cédula en los registros | Un solo commit | El handler y su prueba de log los escribí juntos y separarlos dejaba un commit sin prueba. |
| Rutas `''` y `garita` cargan `GARITA_ROUTES` | `''` redirige a `garita` | Una sola URL para la funcionalidad. |
| `ngSubmit` en la búsqueda | `(submit)` con `preventDefault` | `ngSubmit` solo existe con `FormGroupDirective` o `NgForm`; sin ellos no se disparaba y lo detectaron las pruebas de la página. |

## Qué probé y qué no

### Pruebas automatizadas

Las pruebas unitarias y de integración las generé con ayuda de la IA. Las leí, las ejecuté con `gradlew.bat test` y `npm test`, y revisé que cada una verificara el requerimiento que decía verificar y no solo que pasara.

| Cubren | Con qué |
|---|---|
| Reglas de la cadena, estados, serial con dígito verificador y máscara de cédula | Pruebas unitarias (`CadenaCustodiaTest`, `SerialTest`) |
| Casos de uso: camino feliz, duplicado, serial inválido, inexistente, hora futura, varios campos inválidos | Mockito |
| Idempotencia, conflicto de `id_evento` en otro precinto, atomicidad, orden de la cadena | `@DataJpaTest` del adaptador |
| 201, 200, 401, 403, 404, 409, 422, máscara por rol y cédula ausente del log | `@WebMvcTest` y `GlobalExceptionHandlerTest` |
| Los 15 eventos de ejemplo en orden de llegada y el estado final por serial | `EventosDeEjemploIntegrationTest` |
| El mismo `id_evento` desde 20 hilos: una fila, un 201 y 19 respuestas 200 | `ConcurrenciaIntegrationTest` |
| Servicio del cliente, validadores, reintento con el mismo `id_evento`, doble clic, limpieza de la cédula, `duplicado: true`, errores 422, visibilidad por rol | Karma y Jasmine |
| Accesibilidad automática con datos y con errores | `axe-core` |
| p95 de registro y de consulta | `perf/registro-load.mjs` (D-11) |

### Pruebas manuales

Además hice pruebas manuales del funcionamiento para comprobar los requerimientos del enunciado, siguiendo la lista de verificación de mi plan:

- **API:** arranqué el backend y consulté y registré eventos con `curl`. Comprobé la carga inicial de los precintos, los códigos de respuesta, la máscara de la cédula según el rol, el 401 sin encabezados, el 422 con un serial de dígito inválido, que la cédula no apareciera en el log y el preflight de CORS con `X-Usuario` y `X-Rol`.
- **Pantalla de garita:** probé en el navegador la búsqueda de un serial existente, inexistente y mal formado, el registro de eventos, los errores junto al campo y en el resumen, el reintento sin duplicar, que el formulario quedara vacío tras registrar y al cerrar sesión, y la diferencia entre los roles INSPECTOR y SUPERVISOR.
- **Accesibilidad:** revisé a mano el uso con teclado, el foco visible y el comportamiento con zoom, porque `axe-core` no detecta todos los problemas.

### Lo que no probé

| No probé | Por qué |
|---|---|
| 10 minutos de carga y 9,2 millones de filas | No caben en H2 en memoria ni en el presupuesto de tiempo (S-10, R-03). |
| Contención de varios eventos sobre el mismo precinto bajo carga sostenida | La medición usa precintos distintos (R-01). |

## Lo que dejé fuera y por qué

- Corrección de eventos con un evento nuevo: el enunciado la declara fuera del corte.
- Pantalla de administración de precintos y clientes: no se pidió.
- Autenticación real, cifrado en reposo y límite de tasa: ver R-13, R-14 y R-17.
- Aplicación de campo (reintento con espera creciente): está fuera del corte y la explico en `INCIDENTE.md`.
- Migraciones de base de datos: el esquema lo genera Hibernate sobre H2 en memoria.

## Si tuviera más tiempo

- **Seguridad:** implementaría autenticación real con Spring Security en lugar de confiar en los encabezados `X-Usuario` y `X-Rol`. Validaría el token que entrega el gateway y aplicaría los roles con anotaciones en el servicio.
- **Base de datos:** reemplazaría H2 en memoria por una base de datos en un contenedor (PostgreSQL), con migraciones versionadas. Con ella repetiría la medición de rendimiento con el volumen completo y los 10 minutos que pide el enunciado.
- **DevOps:** dockerizaría el backend y el frontend, usaría un `docker-compose` para levantar todo con un solo comando y montaría un pipeline de integración continua que ejecute las pruebas, el análisis de accesibilidad y la medición de carga en cada cambio.
- **Experiencia visual y diseño:** dedicaría tiempo a un diseño con pantallas definidas (búsqueda, detalle de la cadena, registro) y un estilo visual consistente, y lo revisaría con inspectores reales de garita.
- **Flujo de negocio:** ampliaría el alcance más allá del corte: corrección de eventos con un evento nuevo, gestión de precintos y clientes, el tipo `REEMPLAZO` y la consulta de cadenas por cliente para las reclamaciones.
