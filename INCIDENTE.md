# Análisis del incidente INC-2611-044

Desde el 7 de noviembre, entre las 18:00 y las 18:40, las tabletas de Buenaventura tardan hasta 45 minutos en sincronizar y la pantalla de garita muestra errores al registrar. Hay eventos repetidos en la cadena de 311 precintos y una aseguradora devolvió una reclamación porque la cadena tenía dos instalaciones. Este documento usa solo los datos del enunciado (descripción y extracto de registros del 13 de noviembre). Lo que no se puede confirmar con esos datos queda marcado **Pendiente de validar**.

## Resumen

| Aspecto | Conclusión |
|---|---|
| Causa raíz | La verificación de `id_evento` es una consulta sin índice sobre una tabla de 9,2 millones de filas. Su costo crece con el tamaño de la tabla. |
| Capa | Datos y servidor (acceso a la base de datos del servicio de registro). No es la red, ni el pool, ni la lógica de negocio. |
| Por qué desde el 7 de noviembre | Ese día se cargaron los históricos y la tabla pasó de 40.000 filas (piloto) a 9,2 millones. El código no cambió. |
| Por qué hay duplicados | Consultar y luego insertar, sin restricción única, deja pasar dos solicitudes simultáneas con el mismo `id_evento`. |
| Agravantes | Reintentos sin límite ni espera creciente en la tableta, `id_evento` nuevo en cada clic en garita, pool agotado, `statement timeout` que responde 500 sin cancelar el trabajo. |

## 1. Hipótesis descartadas y evidencia

| Hipótesis | Por qué se descarta | Evidencia del extracto |
|---|---|---|
| Falla de la red del patio | El servidor mide la lentitud por su cuenta: la duración está dentro del servicio y fuera del turno no hay errores. | `dur_ms` de 3.911 a 7.201 medidos por `custodia-api`; el `db-monitor` muestra CPU de 96 a 98 % con `sesiones_activas=20`. A las 18:38 baja a CPU 34 % y 7 sesiones, y a las 18:41 el servicio responde 201 en 1.436 ms. |
| Pool de conexiones pequeño | Duplicarlo de 10 a 20 empeoró la sincronización. Con más sesiones sobre una base ya saturada, cada consulta compite con más consultas. | Enunciado: tras el cambio del 10 de noviembre "la sincronización tardó más". 18:01:09 `cpu=96% sesiones_activas=20`; 18:01:12 `pool=20/20` agotado de todos modos. |
| Lógica de negocio o regla de cadena | El 409 de las 18:08:55 es una regla aplicada correctamente ("estado VIOLENTADO no admite verificacion"), no un fallo. Además, el 98 % de su tiempo es la consulta de duplicados. | `dur_ms=4410 dedupe_ms=4302`. |
| Cambio de código del 7 de noviembre | El enunciado dice que la carga no cambió el código; lo que cambió fue el volumen. | El incidente aparece el día de la carga de históricos, no el de un despliegue. |
| Lentitud general de la base de datos | La lectura por serial sigue rápida; solo la escritura (que incluye la consulta de duplicados) es lenta. | `GET` a las 17:58:02 en 41 ms y a las 18:45:20 en 38 ms, con la misma tabla. |
| Falla del disco | La lectura alta es consecuencia de recorrer la tabla completa, no una falla. | `lecturas_disco_mb_s=412` a 455 durante el pico y 96 al terminar; el disco responde al ritmo que se le pide. |

## 2. Causa raíz y capa

**Causa raíz.** El servicio decide si un evento ya existe con una consulta por `id_evento` que no usa índice. En todos los registros de escritura `dedupe_ms` es de 90 % o más de `dur_ms`:

| Hora | `dur_ms` | `dedupe_ms` | Proporción |
|---|---|---|---|
| 17:52:10 (antes del turno) | 1.388 | 1.291 | 93 % |
| 17:53:44 (antes del turno) | 1.402 | 1.317 | 94 % |
| 18:00:41 (pico) | 3.911 | 3.804 | 97 % |
| 18:03:15 (pico) | 5.980 | 5.871 | 98 % |
| 18:41:03 (después del pico) | 1.436 | 1.342 | 93 % |

Tres hechos confirman la causa:

1. **Costo fijo alto incluso sin carga.** Una consulta aislada tarda cerca de 1,3 s. Con índice sería de milisegundos. El costo es proporcional al número de filas: de 40.000 a 9,2 millones son unas 230 veces más.
2. **Saturación por consultas concurrentes.** Con 20 sesiones de 1,3 s cada una, la capacidad máxima es de unas 15 solicitudes por segundo, menos que lo que producen 120 tabletas sincronizando a las 18:00. La cola crece, la base llega a CPU 96 % y disco de 412 MB/s (lecturas de tabla completa) y se acumulan 2.981 consultas lentas en 5 minutos.
3. **Coincidencia temporal.** Solo la carga de históricos del 7 de noviembre cambió entre el piloto y el incidente.

**Capa.** Datos y servidor. La corrección va en la base de datos del servicio y en su lógica de inserción, no en la red ni en la configuración del pool.

**Pendiente de validar:** confirmar con `EXPLAIN (ANALYZE)` en producción que la consulta hace un recorrido secuencial. Es la explicación que mejor encaja con los datos, pero el extracto no muestra el plan de ejecución.

### Origen de los duplicados

El servicio hace dos pasos separados: consulta si existe el `id_evento` y, si no existe, inserta. No hay restricción única que obligue a la base a rechazar el segundo. Con consultas de 6 s, dos solicitudes con el mismo `id_evento` consultan antes de que alguna inserte y ambas insertan:

- 18:01:20.418 y 18:01:21.630: dos respuestas 201 con el mismo `id_evento` `7f3a9c12-…`, de la tableta TAB-031. La tableta cuenta 3 intentos y confirma una sola vez.
- Esto explica también las dos instalaciones de la reclamación: la regla "una sola instalación" se evalúa antes de insertar, con la misma carrera.

## 3. Agravantes

| Agravante | Evidencia | Efecto |
|---|---|---|
| Reintento sin límite ni espera creciente (cada 500 ms, timeout de 5 s) | TAB-102: 137 eventos con 611 intentos; TAB-088: 150 con 702; TAB-031: 142 con 598 (entre 4,2 y 4,7 solicitudes por evento) | Multiplica la carga sobre el servicio que ya está saturado: una tormenta de reintentos. Por cada solicitud que el servidor aún procesa llega otra. |
| El timeout del cliente (5 s) es menor que el tiempo de servicio (hasta 7 s) | 18:01:13 la tableta da por perdida la solicitud; 18:01:15 el servidor responde 500 tras 7.201 ms | El cliente reenvía mientras el servidor sigue trabajando en la solicitud anterior. |
| `statement timeout` devuelve 500 sin garantizar que el trabajo se detuvo | 18:01:15 `canceling statement due to statement timeout` y luego dos 201 para el mismo evento | El error no es una respuesta fiable de "no se guardó". |
| Garita genera un `id_evento` nuevo en cada clic | 18:03:02 y 18:03:09: `c41e0a77-…` y `0b9d3f58-…` para el mismo registro; 18:03:15 y 18:03:16 devuelven 201 a ambos | Un duplicado real que ninguna deduplicación por `id_evento` puede detectar. |
| Pool de 20 conexiones agotado | 18:01:12 `espera_ms=2104`; 18:02:30 `espera_ms=4870` | Las solicitudes esperan antes de llegar a la base y suman latencia. |
| Aumento del pool el 10 de noviembre | Enunciado: la sincronización tardó más | Más consultas simultáneas sobre la misma base saturada. |
| Todas las tabletas sincronizan a las 18:00 | `sync inicio` de TAB-031, TAB-088 y TAB-102 en el mismo segundo, con hasta 150 eventos cada una | Hasta 120 tabletas por 150 eventos son 18.000 eventos en una ventana corta, más los reintentos. |

## 4. Corrección inmediata en producción

En este orden, sin esperar al corte nuevo:

1. **Confirmar y aliviar.** Ejecutar `EXPLAIN (ANALYZE)` de la consulta de duplicados. Crear el índice sin bloquear la escritura: `CREATE INDEX CONCURRENTLY idx_evento_id_evento ON evento (id_evento)`. Con el índice, `dedupe_ms` baja de segundos a milisegundos y el pico deja de saturar la base.
2. **Volver el pool a 10.** Mientras no exista el índice, 20 conexiones solo agravan la saturación.
3. **Limpiar los duplicados de los 311 precintos sin borrar la cadena.** La cadena de custodia no se modifica ni se borra: marcar el evento repetido para revisión (columna de estado o tabla de revisión) y no eliminarlo. Para los repetidos con el mismo `id_evento`, la clave es el propio identificador. Para los de garita con `id_evento` distinto, buscar por precinto, tipo, hora del evento, placa y contenedor. Después crear el índice único: `CREATE UNIQUE INDEX CONCURRENTLY ... ON evento (id_evento) WHERE <no marcado como repetido>` (índice parcial, para que los marcados no impidan crearlo). **Pendiente de validar:** esta forma de marcar y el motor exacto, porque el enunciado no describe el esquema actual.
4. **Contactar a la aseguradora y corregir la cadena con un evento nuevo.** La corrección de la cadena con dos instalaciones queda fuera del corte (lo dice el enunciado), pero el caso debe tener responsable.
5. **Reducir la tormenta de reintentos en las tabletas.** Pedir una versión de la aplicación de campo con espera exponencial con jitter y un tope de intentos, que siga reutilizando el mismo `id_evento`. **Pendiente de validar:** si se puede desplegar de inmediato. Si no, limitar la tasa de solicitudes por tableta en el gateway.
6. **Garita.** Reutilizar el `id_evento` en el reenvío y deshabilitar el botón mientras haya un envío en curso (lo hace el corte).
7. **Vigilancia.** Alertar cuando `dedupe_ms` supere 200 ms o el pool pase del 80 %.

## 5. Cómo el corte evita que se repita

| Causa o agravante | Control en el corte | Dónde | Cómo se comprueba |
|---|---|---|---|
| Consulta de duplicados sin índice | `UNIQUE(id_evento)` e índice `(precinto_id, fecha_hora_evento, llega_en)`; la búsqueda del duplicado y la cadena usan índice | `EventoCustodiaJpa` | Medición con 250.000 precintos y 1 millón de eventos: p95 de 9,2 ms en registro y 5,1 ms en consulta |
| Consultar y luego insertar sin restricción | Una transacción por registro: bloqueo `PESSIMISTIC_WRITE` del precinto, búsqueda del `id_evento`, validación de la cadena e inserción. `UNIQUE(id_evento)` es la red de seguridad | `EventoCustodiaPostgreSQLRepository` | `ConcurrenciaIntegrationTest`: 20 hilos con el mismo `id_evento` dejan 1 fila, un 201 y 19 respuestas 200 |
| Dos instalaciones por carrera | Las reglas de la cadena se evalúan dentro de la misma transacción que el bloqueo del precinto | `CadenaCustodia.validar()` | Pruebas de cadena y de los 15 eventos (caso 10 devuelve 409) |
| Reintentos de la tableta sin saber si ya se guardó | El reenvío devuelve 200 con `duplicado: true` y el evento original; es una consulta con índice, barata | `RegisterEventoCustodiaUseCase` | Caso 4 de los 15 eventos |
| Garita con `id_evento` nuevo en cada clic | El formulario genera el `id_evento` una vez por registro y lo reutiliza en cada reintento; botón deshabilitado durante el envío | `EventoForm` | Pruebas del cliente: mismo `id_evento` al reintentar y un solo envío ante doble clic |
| Error 500 ambiguo | El servidor devuelve 422, 409 o 404 con causa clara; en una falla de red el cliente conserva lo diligenciado y reintenta con el mismo identificador | `GlobalExceptionHandler`, `EventoForm` | Pruebas del controller y del formulario |
| Falta de medición antes del cambio de turno | Script de carga a 30 solicitudes por segundo contra volumen alto, con meta de p95 | `perf/registro-load.mjs` | README y `DECISIONES.md` |

### Lo que el corte no resuelve

- **La tormenta de reintentos de la aplicación de campo** (espera, tope de intentos) queda fuera del corte. El servidor la tolera mejor, pero la corrección está en la tableta.
- **Alcance de la medición.** El corte se midió con 1,25 millones de filas en H2 en memoria y 60 segundos, no con los 9,2 millones y 10 minutos del enunciado. Un motor como PostgreSQL con el volumen completo es la comprobación pendiente (ver `RIESGOS.md`).
- **Duplicados con `id_evento` distinto** (como el de garita del 13 de noviembre) solo se evitan en el origen. El servidor no puede detectarlos sin una regla de negocio adicional.
