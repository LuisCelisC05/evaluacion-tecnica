# Registro de decisiones — DS-FS-20261119-67g1

Prueba técnica de Custodia Andina S.A.S.: corte de registro y consulta de la cadena de custodia. Este documento combina la plantilla del enunciado con el estilo de los documentos de arquitectura. Cada decisión indica dónde se ve en el repositorio.

Inicio: 17:23 · Fin de la Parte 1: 17:36 · Fin: 17:58

Las horas son las del reloj del equipo de desarrollo el 28 de noviembre de 2026. El trabajo automatizado quedó dentro del presupuesto de 120 minutos; la prueba manual con lector de pantalla, zoom y otros navegadores queda a cargo de quien entrega (ver "Qué probé y qué no").

## Supuestos

| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|
| S-01 | Se usa el stack de los proyectos base (Spring Boot, H2, Angular). | El enunciado dice "los que usa IAS" y no los lista; los proyectos base ya venían configurados. | Cambiar adaptador de persistencia (los gateways aíslan al dominio) o cliente. |
| S-02 | El SUPERVISOR no registra eventos: el POST responde 403. | El glosario dice que el inspector registra y el supervisor consulta. | Quitar la comprobación de rol en `PrecintoController`. |
| S-03 | Un reenvío del mismo `id_evento` responde 200 con `duplicado: true`. | El enunciado pide que quien reenvía sepa que ya estaba, y no define el código. 200 evita que el cliente lo trate como un alta nueva. | Cambiar el estado en `PrecintoController` y los dos tests que lo verifican. |
| S-04 | Una verificación que llega antes que su instalación se acepta y se revalida cuando llega la instalación. | La sincronización llega desordenada (casos 6 y 7). | Rechazar con 409 en `CadenaCustodia.validar()`. |
| S-05 | Una placa distinta entre eventos del mismo precinto se acepta (caso 12). | Bloquearla perdería eventos reales de campo. | Agregar la comparación en el validador de cadena. |
| S-06 | La hora del evento no puede superar la hora del servidor más 5 minutos (regla 4). | El caso 13 (42 min en el futuro) exige alguna regla; 5 minutos cubre desajustes pequeños de reloj. | Cambiar `TOLERANCIA_FUTURO` en el caso de uso y su espejo en el cliente. |
| S-07 | Un retiro INTEGRO después de una verificación VIOLENTADO se acepta. | La regla del enunciado solo restringe verificaciones. | Extender la regla 3 de `CadenaCustodia` a los retiros. |
| S-08 | Mismo `id_evento` con contenido distinto: se devuelve el original sin compararlo. | El enunciado no define el caso; comparar agrega reglas no pedidas. | Comparar campos al detectar un duplicado y responder 409 si difieren. |
| S-09 | El cliente es un texto en `precinto`, no una entidad. | El enunciado no pide gestionar clientes. | Agregar la tabla `cliente` y una clave foránea. |
| S-10 | El script de carga es el `data.sql` que se ejecuta al arrancar. | "Incluye un script que cargue los precintos de ejemplo." | Separar el script y su ejecución manual. |
| S-11 | Con la memoria del equipo, la prueba de carga usa 1,25 millones de filas y 60 s. | H2 en memoria no soporta 9,2 millones con `-Xmx2g`. | Repetir con PostgreSQL y el volumen completo. |
| S-12 | El diseño de REEMPLAZO de `GUIA-EXTENSION.md` es una propuesta. | El enunciado no define la representación ni el contrato. | Rehacer los pasos 1, 4 y 5 de la guía. |
| S-13 | Un `X-Rol` con un valor desconocido recibe 403, y la ausencia de `X-Usuario` o `X-Rol` recibe 401. | El gateway entrega solo `INSPECTOR` o `SUPERVISOR`. | Tratar el valor desconocido como 401. |
| S-14 | La pantalla de garita registra siempre con `origen = garita-web`. | El enunciado define ese origen para la garita; pedirlo al usuario añade errores. | Agregar el campo al formulario con la validación `TAB-nnn` o `garita-web`. |

## Decisiones

### D-01 Stack provisto
- **Tema:** stack
- **Contexto:** hay que elegir lenguaje, framework, motor y cliente "entre los que usa IAS", que el enunciado no lista.
- **Alternativas consideradas:** (a) usar los proyectos base (Java 21, Spring Boot, H2, Angular 20 con Tailwind); (b) reemplazarlos por un stack más conocido. (b) costaría tiempo de arranque y descartaría la arquitectura ya definida.
- **Decisión:** usar los proyectos base sin crear estructura nueva.
- **Por qué:** la arquitectura hexagonal y modular ya estaba descrita y compila; el tiempo es de 120 minutos.
- **Consecuencias y trade-offs:** H2 en memoria no representa a PostgreSQL ni soporta el volumen real (R-02 en `RIESGOS.md`). Los gateways dejan el cambio de motor en la capa de adaptadores.
- **Dónde se ve:** `evalu-backend/build.gradle`, `evalu-frontend/package.json`. Un solo cambio en `build.gradle`: `options.encoding = 'UTF-8'` para compilar tildes.

### D-02 El estado del precinto se calcula, no se almacena
- **Tema:** datos
- **Contexto:** el estado es el que deja el último evento de la cadena, y la cadena se reordena cuando llegan eventos tardíos.
- **Alternativas consideradas:** (a) columna `estado` actualizada en cada registro: lectura barata, pero se desincroniza si llega un evento anterior en el tiempo; (b) calcularlo al consultar.
- **Decisión:** (b). `CadenaCustodia.estado()` lo calcula del último evento de la cadena ordenada.
- **Por qué:** cada precinto tiene entre 2 y 8 eventos, así que calcularlo es barato, y no hay estado derivado que corregir.
- **Consecuencias y trade-offs:** no se puede filtrar por estado en SQL (no se pidió).
- **Dónde se ve:** `domain/model/custodia/CadenaCustodia.java`, `GetPrecintoUseCase`.

### D-03 Hora en UTC y orden por hora del evento
- **Tema:** datos
- **Contexto:** la cadena que se entrega a la aseguradora se ordena por la hora en que ocurrió el evento; la hora de llegada solo es auditoría.
- **Alternativas consideradas:** (a) ordenar por llegada: más simple, pero rompe la cadena con eventos tardíos (caso 3); (b) ordenar por la hora del evento, con desempate por llegada y luego por id.
- **Decisión:** (b), con las horas normalizadas a UTC (`Instant`) al recibir. El cliente muestra la hora de Colombia (UTC-5) con la zona explícita.
- **Por qué:** es la definición del glosario. El desempate por `llega_en` e `id` hace el orden determinista.
- **Consecuencias y trade-offs:** la hora de una tableta con el reloj mal puesto altera el orden (R-08).
- **Dónde se ve:** `CadenaCustodia.ORDEN`, la consulta `findCadenaBySerial` y `cadena-custodia.ts`.

### D-04 `UNIQUE(id_evento)` e índice por cadena
- **Tema:** datos, rendimiento
- **Contexto:** el incidente se origina en una consulta de duplicados sin índice sobre 9,2 millones de filas (ver `INCIDENTE.md`).
- **Alternativas consideradas:** (a) consulta sin restricción (el servicio actual); (b) índice no único: rápido, pero no impide el duplicado concurrente; (c) restricción única más índice compuesto `(precinto_id, fecha_hora_evento, llega_en)` para la cadena.
- **Decisión:** (c).
- **Por qué:** la unicidad la garantiza la base de datos, no el código; el índice compuesto cubre la lectura de la cadena y su orden.
- **Consecuencias y trade-offs:** un índice más por escritura (costo pequeño). Resultado medido: p95 de 9,2 ms al registrar con 1 millón de eventos.
- **Dónde se ve:** `EventoCustodiaJpa` (`uk_evento_id_evento`, `idx_evento_cadena`).

### D-05 Registro atómico con bloqueo por precinto
- **Tema:** patrón, arquitectura
- **Contexto:** dos solicitudes concurrentes del mismo precinto no deben dejar dos instalaciones ni dos copias del mismo evento, y la validación de las reglas debe ocurrir sobre la misma cadena que se escribe.
- **Alternativas consideradas:** (a) control optimista con columna de versión: sin bloqueos, pero reintentos bajo contención; (b) `SERIALIZABLE`: correcto pero más costoso y con abortos; (c) bloqueo pesimista de la fila del precinto: serializa una cadena a la vez; (d) transaccionar el caso de uso con `TransactionTemplate` en `ApplicationConfig`.
- **Decisión:** (c). El caso de uso no usa anotaciones de Spring y llama a `gateway.registrar(serial, evento, validador)`. El adaptador abre la transacción, bloquea el precinto, busca el `id_evento`, carga la cadena, ejecuta el validador del dominio e inserta. `UNIQUE(id_evento)` es la red de seguridad.
- **Por qué:** las cadenas son cortas (2 a 8 eventos) y el bloqueo dura una consulta indexada y una inserción; la contención entre precintos distintos es nula. Mantiene las reglas en el dominio sin que el dominio conozca la transacción.
- **Consecuencias y trade-offs:** envíos simultáneos al mismo precinto esperan en fila (R-01). Probado con 20 hilos.
- **Dónde se ve:** `EventoCustodiaPostgreSQLRepository`, `RegisterEventoCustodiaUseCase`, `ConcurrenciaIntegrationTest`.

### D-06 Duplicado responde 200 con `duplicado: true`
- **Tema:** API
- **Contexto:** quien reenvía debe saber que el evento ya estaba registrado.
- **Alternativas consideradas:** (a) 201 siempre: el cliente no distingue; (b) 409: lo trata como error y la tableta puede reintentar sin fin; (c) 200 con un indicador y el evento original.
- **Decisión:** (c). El cuerpo es `{duplicado, evento}`.
- **Por qué:** el reenvío es un éxito para la tableta (el evento está) y el cliente de garita muestra "ya estaba registrado" sin error.
- **Consecuencias y trade-offs:** la respuesta es anidada (`evento`) y no plana; el cliente lee `respuesta.evento`.
- **Dónde se ve:** `PrecintoController`, `RegistroEventoRsDTO`, caso 4 de `EventosDeEjemploIntegrationTest`.

### D-07 La validación responde 422
- **Tema:** API
- **Contexto:** el contrato dice 422 con la lista de campos inválidos, y el `GlobalExceptionHandler` del esqueleto devolvía 400.
- **Alternativas consideradas:** (a) dejar 400 para la validación genérica y 422 solo en este endpoint; (b) cambiar el handler global.
- **Decisión:** (b). `MethodArgumentNotValidException`, `ConstraintViolationException` y `DatoInvalidoException` dan 422 con `errors[]` en formato `campo: mensaje` y nombres de campo en `snake_case`. JSON mal formado sigue en 400. Se agregaron handlers 401, 403, 404 y 409 por excepción concreta.
- **Por qué:** una sola convención para todo el servicio. `GlobalExceptionHandlerTest` se actualizó.
- **Consecuencias y trade-offs:** se modifica una regla de `ARQUITECTURA_BACKEND.md` (400 para validación); se documenta aquí y en el README.
- **Dónde se ve:** `GlobalExceptionHandler`, `PrecintoControllerTest`.

### D-08 La cédula se enmascara en las respuestas y no se registra
- **Tema:** seguridad
- **Contexto:** la cédula es un dato personal; no puede salir completa a un inspector, a la URL ni a los registros.
- **Alternativas consideradas:** (a) enmascarar solo en el GET; (b) enmascarar también en la respuesta del POST; (c) calcular la máscara en el cliente.
- **Decisión:** (b), y la máscara la decide siempre el servidor según el rol. La cédula viaja solo en el cuerpo. `CedulaConductor.toString()` y `NuevoEventoDetail.toString()` no la imprimen; `EventoCustodiaJpa` la excluye de `toString()`. El handler de errores en 4xx solo registra el estado y los nombres de campo, nunca mensajes ni valores rechazados (el mensaje de `MethodArgumentNotValidException` incluye el valor). Solo los 5xx registran la traza.
- **Por qué:** el cliente no debe conocer la cédula completa si no le corresponde; y el log es la fuga más probable.
- **Consecuencias y trade-offs:** un 4xx registra menos detalle para depurar (se mantienen estado y excepción). Queda el riesgo de la traza de un 500 inesperado (R-15).
- **Dónde se ve:** `PrecintoRestMapper.toEventoResponse`, `GlobalExceptionHandler`, pruebas `laCedulaNoApareceEnLosRegistrosAlFallarLaValidacion` y `validationFailureDoesNotLogRejectedValue`.

### D-09 Roles: INSPECTOR registra, SUPERVISOR consulta
- **Tema:** seguridad
- **Contexto:** `X-Rol` solo tiene dos valores y el glosario separa las funciones.
- **Alternativas consideradas:** (a) cualquier rol registra; (b) solo el INSPECTOR registra.
- **Decisión:** (b). El inspector del evento sale de `X-Usuario`, nunca del cuerpo. No se agrega Spring Security: el gateway ya autentica.
- **Por qué:** mínimo privilegio y trazabilidad del inspector.
- **Consecuencias y trade-offs:** hay que confiar en los encabezados (R-13). La comprobación de 401 ocurre antes de la validación del cuerpo porque los encabezados se declaran primero en el controller; la de 403, después.
- **Dónde se ve:** `PrecintoController`, `PrecintoRestMapper.toRol`.

### D-10 Reglas 4, 5 y 6 de la cadena
- **Tema:** diseño
- **Contexto:** los casos 6, 12 y 13 exigen decidir fuera de lo explícito del enunciado.
- **Alternativas consideradas:** regla 4: rechazar toda hora futura (frágil ante relojes) o 5 minutos de tolerancia; regla 5: rechazar o aceptar verificaciones anteriores a la instalación; regla 6: bloquear o aceptar una placa distinta.
- **Decisión:** rechazar con 422 las horas futuras con más de 5 minutos de tolerancia; aceptar verificaciones antes de la instalación y revalidar al llegar la instalación; aceptar la placa distinta.
- **Por qué:** las tabletas sincronizan desordenadas y bloquear eventos reales rompería la cadena; la hora futura, en cambio, no puede ser verdad.
- **Consecuencias y trade-offs:** ver R-09, R-10, R-12.
- **Dónde se ve:** `RegisterEventoCustodiaUseCase`, `CadenaCustodia`, casos 6, 12 y 13.

### D-11 `id_evento` estable entre reintentos en el formulario
- **Tema:** cliente
- **Contexto:** el incidente muestra a garita generando un `id_evento` nuevo en cada clic (18:03:02 y 18:03:09), lo que produce un duplicado real.
- **Alternativas consideradas:** (a) generar el identificador al enviar; (b) generarlo al crear el formulario y reutilizarlo hasta el éxito.
- **Decisión:** (b). Se regenera tras un éxito o al limpiar. El botón se deshabilita mientras hay un envío en curso. Con red caída el formulario conserva lo diligenciado y el botón cambia a "Reintentar envío". Los errores 422 se asignan a los campos.
- **Por qué:** con el mismo identificador, el servidor convierte el reenvío en una respuesta 200 idempotente.
- **Consecuencias y trade-offs:** tras un 409 por cadena, si se corrigen datos y se reenvía, se usa el mismo identificador (no se guardó nada antes). "Limpiar formulario" genera uno nuevo.
- **Dónde se ve:** `evento-form.ts`, pruebas `reutiliza el mismo id_evento...` y `bloquea el envío...`.

### D-12 Sesión solo en memoria y limpieza de la cédula
- **Tema:** seguridad, cliente
- **Contexto:** los computadores de garita se comparten por turno; la cédula no puede quedar en el navegador.
- **Alternativas consideradas:** (a) guardar el borrador en `localStorage` para sobrevivir a una recarga; (b) solo memoria (señales).
- **Decisión:** (b). `SessionService` usa señales; cerrar sesión incrementa un contador que el formulario y la página observan para vaciarse. Tras un registro exitoso el formulario se reinicia (el valor y el DOM quedan vacíos). La cédula va en el cuerpo del POST, nunca en la URL, `console` ni almacenamiento. El campo usa `autocomplete="off"` e `inputmode="numeric"`.
- **Por qué:** cumple la restricción del enunciado sin cifrado en el cliente.
- **Consecuencias y trade-offs:** si se cierra la pestaña con un envío pendiente, se pierde (R-21).
- **Dónde se ve:** `session.service.ts`, `evento-form.ts`, `garita-page.ts`.

### D-13 Verificación no funcional: corrida de 60 s y `axe-core`
- **Tema:** pruebas, rendimiento
- **Contexto:** el enunciado pide p95 de 300 ms con 30 solicitudes/s durante 10 minutos con el volumen real, y revisión automática de accesibilidad.
- **Alternativas consideradas:** k6 u otra herramienta externa (dependencia nueva) frente a un script de Node con `fetch`; correr 10 minutos frente a 60 s.
- **Decisión:** `perf/registro-load.mjs` (sin dependencias) con perfil `perf` del backend que precarga 250.000 precintos y 1 millón de eventos en lotes. Corrida de 60 s. `axe-core` como `devDependency` dentro de `npm test`.
- **Por qué:** con H2 en memoria y `-Xmx2g` no caben 9,2 millones de filas; se prefirió medir con el máximo viable y decirlo.
- **Resultados (equipo de desarrollo, H2 en memoria, 250.000 precintos y 1 millón de eventos):**

| Medición | Solicitudes | p50 | p95 | p99 | Errores |
|---|---|---|---|---|---|
| Registro a 30/s durante 60 s (meta p95 300 ms) | 1.800 | 4,6 ms | 9,2 ms | 17,4 ms | 0 (todas 201) |
| Consulta a 30/s durante 30 s (meta p95 200 ms) | 900 | 3,2 ms | 5,1 ms | 6,1 ms | 0 (todas 200) |

- **Consecuencias y trade-offs:** el resultado demuestra el efecto del índice, no la capacidad con PostgreSQL ni con 10 minutos (R-03). Los precintos son distintos en cada solicitud, así que no mide contención por precinto (R-01). La corrida completa queda como comando (`--duration=600`). `axe-core` no sustituye la prueba manual con lector de pantalla.
- **Dónde se ve:** `perf/registro-load.mjs`, `application-perf.yaml`, `PerfDataLoader`, `garita-page.spec.ts`.

### D-14 `DECISIONES.md` combina la plantilla con el estilo de la arquitectura
- **Tema:** proceso
- **Contexto:** el enunciado fija la plantilla; los documentos del repositorio usan título, contexto y tablas.
- **Alternativas consideradas:** seguir solo la plantilla frente a combinar las dos.
- **Decisión:** la plantilla del enunciado, con una introducción y tablas para supuestos y resultados.
- **Por qué:** la plantilla es obligatoria y se evalúa.
- **Consecuencias y trade-offs:** ninguna relevante.
- **Dónde se ve:** este documento.

### D-15 Una sola dependencia nueva
- **Tema:** dependencias
- **Contexto:** `ARQUITECTURA_BACKEND.md` dice no agregar librerías salvo necesidad.
- **Alternativas consideradas:** k6, Playwright, Testcontainers, Spring Security (descartados); `axe-core` (necesario para la verificación del punto 7 del enunciado).
- **Decisión:** solo `axe-core` como `devDependency` del frontend. El backend no agrega ninguna.
- **Por qué:** todo lo demás se resuelve con Spring MVC, JPA, Validation, Mockito y Karma. La identidad (401 y 403) se resuelve con los encabezados del gateway, sin Spring Security.
- **Consecuencias y trade-offs:** sin pruebas con navegador real contra la API.
- **Dónde se ve:** `evalu-frontend/package.json`.

### D-16 Transacción con `TransactionTemplate` en el adaptador
- **Tema:** patrón
- **Contexto:** la arquitectura indica `@Transactional` en escrituras, pero la violación de `UNIQUE(id_evento)` ocurre al confirmar y deja inutilizable la sesión de Hibernate de esa transacción.
- **Alternativas consideradas:** (a) `@Transactional` y capturar dentro: la sesión queda inválida; (b) `@Transactional` en un método interno de otro bean; (c) `TransactionTemplate` y capturar `DataIntegrityViolationException` fuera de la transacción fallida.
- **Decisión:** (c). Al capturar la violación se abre una transacción nueva que busca el evento existente: si es del mismo precinto devuelve el original (`duplicado`), si es de otro lanza 409.
- **Por qué:** es la única forma simple de resolver la carrera sin devolver 500.
- **Consecuencias y trade-offs:** se desvía del `@Transactional` de la guía y se documenta aquí.
- **Dónde se ve:** `EventoCustodiaPostgreSQLRepository`.

### D-17 Campos de texto crudos en el DTO y validación en el dominio
- **Tema:** diseño
- **Contexto:** un `tipo` o una fecha inválidos en un tipo enum o `OffsetDateTime` causarían un 400 del deserializador, no el 422 que pide el contrato.
- **Alternativas consideradas:** (a) tipos fuertes en el DTO; (b) `String` en el DTO con `@Pattern` y conversión en el caso de uso.
- **Decisión:** (b). El caso de uso valida todo con value objects y acumula los errores en una sola `DatoInvalidoException`. El DTO conserva las validaciones Jakarta como primera línea.
- **Por qué:** el servidor responde siempre con 422 y la lista completa de campos, y las reglas viven en el dominio y no en la capa web.
- **Consecuencias y trade-offs:** las reglas básicas están duplicadas en el DTO y en los value objects (con mensajes idénticos).
- **Dónde se ve:** `RegisterEventoRqDTO`, `NuevoEventoDetail`, `RegisterEventoCustodiaUseCase`.

### D-18 Cliente: validación espejo y formulario reactivo
- **Tema:** cliente
- **Contexto:** la validación debe ser coherente en las dos capas.
- **Alternativas consideradas:** validar solo en el servidor (más simple, peor experiencia) o espejar las reglas.
- **Decisión:** `evento.validators.ts` replica las expresiones (placa, contenedor, cédula, serial con dígito verificador, hora no futura, resultado y observación condicionales). Los errores 422 del servidor se asignan a los controles.
- **Por qué:** retroalimentación inmediata y una sola fuente de mensajes para el servidor.
- **Consecuencias y trade-offs:** hay que mantener las dos en sincronía; la prueba de la hora futura depende del reloj.
- **Dónde se ve:** `evento.validators.ts`, `precinto-search.ts`, `evento-form.ts`.

### D-19 Accesibilidad
- **Tema:** cliente
- **Contexto:** WCAG 2.2 AA, uso con teclado y lector de pantalla.
- **Alternativas consideradas:** biblioteca de componentes accesibles (dependencia) frente a HTML nativo con Tailwind.
- **Decisión:** HTML nativo: enlace "Saltar al contenido", `<main>`, jerarquía de títulos, `label for`, ayudas con `aria-describedby`, `aria-invalid`, resumen de errores con `role="alert"` y foco, regiones `aria-live="polite"`, tabla con `<caption>` y `scope`, estado con texto además del color, foco visible de 3 px azul, objetivos de al menos 40 px. El resumen de errores es genérico y vive en `shared/`.
- **Por qué:** HTML semántico da la mejor compatibilidad con lectores de pantalla.
- **Consecuencias y trade-offs:** la tabla tiene 10 columnas y se desplaza horizontalmente (región con foco por teclado); es una excepción permitida para tablas de datos.
- **Dónde se ve:** `app.html`, `styles.scss`, `error-summary.ts`, `cadena-custodia.ts`.

### D-20 Lo que decidí no hacer
- **Tema:** otro
- **Contexto:** el enunciado limita el alcance a un corte vertical.
- **Decisión:** no se implementan: autenticación real, cifrado de la cédula en reposo, paginación, corrección de eventos, gestión de clientes, partición de tablas, diseño visual elaborado, ni cola local de la tableta. Se documentan en `RIESGOS.md`.
- **Dónde se ve:** `RIESGOS.md`.

## Desviaciones del plan y su motivo

| Plan | Realizado | Motivo |
|---|---|---|
| Commits B6 (422) y B7 (cédula en logs) separados | Un solo commit | El handler y su prueba de log se escribieron juntos; separarlos habría dejado un commit sin prueba. |
| Rutas `''` y `garita` cargan `GARITA_ROUTES` | `''` redirige a `garita` | Una sola URL para la funcionalidad. |
| Campo `origen` en el formulario | Constante `garita-web` | S-14. |
| `ngSubmit` en la búsqueda | `(submit)` con `preventDefault` | `ngSubmit` solo existe con `FormGroupDirective` o `NgForm`; sin ellos el evento no se disparaba y lo detectaron las pruebas de la página. |
| `@Transactional` en el adaptador | `TransactionTemplate` | D-16. |

## Qué probé y qué no

| Probado | Cómo |
|---|---|
| Reglas de la cadena y estados, serial con dígito verificador, máscara de cédula | Pruebas unitarias (`CadenaCustodiaTest`, `SerialTest`) |
| Casos de uso (camino feliz, duplicado, serial inválido, inexistente, hora futura, campos múltiples) | Mockito |
| Idempotencia, conflicto de `id_evento` en otro precinto, atomicidad, orden de la cadena | `@DataJpaTest` del adaptador |
| 201, 200, 401, 403, 404, 409, 422, máscara por rol y cédula ausente del log | `@WebMvcTest` y `GlobalExceptionHandlerTest` con `OutputCaptureExtension` |
| Los 15 eventos de ejemplo en orden de llegada, con el reloj controlado, y el estado final por serial | `EventosDeEjemploIntegrationTest` |
| El mismo `id_evento` desde 20 hilos: una fila, un 201 y 19 respuestas 200 | `ConcurrenciaIntegrationTest` |
| Servicio y encabezados simulados, serial codificado, cédula fuera de la URL | `precinto.service.spec.ts` |
| Validadores, reglas condicionales, reintento con el mismo `id_evento`, doble clic, limpieza de la cédula (éxito y cierre de sesión), `duplicado: true`, errores 422, visibilidad por rol, mensajes de búsqueda | Karma y Jasmine |
| Accesibilidad automática con datos y con errores | `axe-core` (etiquetas wcag2a, wcag2aa, wcag21aa, wcag22aa y buenas prácticas) |
| p95 de registro y de consulta | `perf/registro-load.mjs` (D-13) |
| Preflight CORS con `X-Usuario` y `X-Rol`, arranque, carga inicial de los precintos y 422 sin cédula en el log | Revisión manual con `curl` |

| No probado | Por qué |
|---|---|
| Lector de pantalla (NVDA o Narrador), zoom 200 % y 320 px, Edge y Firefox | Requiere una persona y el navegador; `axe-core` no los sustituye (R-19, R-20). Quedan en la lista de prueba manual del plan (M1). |
| Recorrido completo del frontend contra el backend en un navegador, incluido el reintento con el backend detenido | Las pruebas del cliente usan un servidor HTTP simulado; el reintento se cubre con ellas, pero no con un corte de red real. |
| 10 minutos de carga y 9,2 millones de filas | No caben en H2 en memoria ni en el presupuesto de tiempo (S-11, R-03). |
| PostgreSQL | No forma parte de los proyectos base. |
| Contención de varios eventos sobre el mismo precinto bajo carga sostenida | La medición usa precintos distintos (R-01). |

## Lo que dejé fuera y por qué

- Corrección de eventos con un evento nuevo: el enunciado la declara fuera del corte.
- Pantalla de administración de precintos y clientes: no se pidió.
- Autenticación real, cifrado en reposo y límite de tasa: ver R-13, R-14 y R-17.
- Aplicación de campo (reintento con espera creciente): fuera del corte; se explica en `INCIDENTE.md`.
- Migraciones de base de datos: el esquema lo genera Hibernate en H2 en memoria.

## Si tuviera más tiempo

1. Repetir la medición con PostgreSQL, 9,2 millones de filas y 10 minutos, incluyendo una variante con eventos del mismo precinto, y comparar el bloqueo pesimista con el control optimista.
2. Comparar el contenido al detectar un duplicado y responder 409 si difiere (S-08), y detectar duplicados con `id_evento` distinto.
3. Pruebas end to end con un navegador real (Playwright), con corte de red, y la lista de accesibilidad manual con NVDA.
4. Cifrado de la cédula en reposo y paginación de la cadena.
5. Un esquema con migraciones versionadas (Flyway) y el índice parcial descrito en `INCIDENTE.md`.
