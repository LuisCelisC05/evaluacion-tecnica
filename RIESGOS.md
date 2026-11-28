# Riesgos técnicos del corte

Riesgos del corte de registro y consulta de la cadena de custodia, con la forma de reducirlos. Probabilidad e impacto en tres niveles (Baja, Media, Alta). Los riesgos marcados **Pendiente de validar** dependen de información que el enunciado no da.

## Registro

| # | Riesgo | Prob. | Impacto | Mitigación | Estado en el corte |
|---|---|---|---|---|---|
| R-01 | **Contención por bloqueo de precinto en el pico de las 18:00.** El bloqueo `PESSIMISTIC_WRITE` serializa los envíos de un mismo precinto. Si muchas tabletas envían eventos del mismo precinto a la vez, esperan en cola y pueden agotar el pool. | Media | Alto | La transacción es corta (una consulta de cadena de 2 a 8 filas y una inserción). Con 1 precinto por solicitud, como en el medido, no hay contención. Alternativas: control optimista con versión y reintento, o `SERIALIZABLE`. Vigilar la espera de bloqueos. | Medido solo con precintos distintos. Falta una prueba con muchos eventos del mismo precinto. |
| R-02 | **H2 en memoria.** Se pierde todo al reiniciar, no es representativo de PostgreSQL (planes, bloqueos, tamaño de página) y limita el volumen (1,25 millones de filas con 2 GB). | Alta | Alto | Es el motor provisto en el esqueleto. Para producción, usar PostgreSQL con el mismo esquema (los nombres y el modo de compatibilidad ya lo permiten) y repetir la medición con 9,2 millones de filas. | No mitigado en la prueba; documentado. |
| R-03 | **Medición menos exigente que el enunciado.** 60 s en lugar de 10 min, 1,25 millones de filas en lugar de 9,2 millones más el crecimiento. Puede ocultar degradación por memoria, recolección de basura o crecimiento del índice. | Alta | Medio | El script acepta `--duration=600`. Repetir con el volumen completo en PostgreSQL antes de producción. | Parcial. Resultado de 60 s: p95 de 9,2 ms. |
| R-04 | **Tormenta de reintentos de las tabletas** (fuera del corte). Con 4 a 5 solicitudes por evento y 120 tabletas, el servidor recibe una carga varias veces mayor que la real. | Alta | Alto | El servidor responde los reenvíos con una consulta indexada (200 con `duplicado: true`). La corrección real es espera exponencial con jitter y tope de intentos en la aplicación de campo; limitar la tasa en el gateway mientras tanto. | Mitigado solo en el servidor. |
| R-05 | **Mismo `id_evento` con contenido distinto.** El corte devuelve el evento original sin comparar el contenido; un error de la tableta que reutilice el identificador perdería el segundo evento sin aviso. | Baja | Alto | Supuesto del corte (ver `DECISIONES.md`). Comparar los campos al detectar un duplicado y responder 409 si difieren. | No implementado. |
| R-06 | **Duplicados reales con `id_evento` distinto** (caso del 13 de noviembre en garita). | Media | Alto | En garita, el formulario reutiliza el identificador. Para otros orígenes, una regla de negocio adicional (mismo precinto, tipo, hora y placa dentro de una ventana) o revisión del supervisor. | Mitigado solo en la pantalla de garita. |
| R-07 | **Tabla en crecimiento.** Unos 25.000 eventos diarios son 9 millones más en un año. | Alta | Medio | Los índices por `id_evento` y por cadena mantienen el costo logarítmico. Evaluar partición por fecha de evento y archivado de cadenas cerradas. | Índices sí; partición no. |

## Reglas de negocio

| # | Riesgo | Prob. | Impacto | Mitigación | Estado en el corte |
|---|---|---|---|---|---|
| R-08 | **Relojes desajustados en tabletas.** La cadena se ordena por la hora que registra la tableta; un reloj atrasado o adelantado altera el orden y puede producir un 409 incorrecto o una cadena engañosa ante la aseguradora. | Media | Alto | Se conserva `llega_en` para auditoría y se rechazan horas futuras (regla 4). Pendiente: sincronizar relojes (NTP), reportar diferencias grandes entre `fecha_hora_evento` y `llega_en`. | Parcial. |
| R-09 | **La regla de eventos futuros rechaza eventos legítimos** (reloj de la tableta adelantado más de 5 minutos). **Pendiente de validar:** regla propia, no está en el enunciado. | Media | Medio | Tolerancia configurable. Un evento rechazado se queda en la tableta y falla de nuevo; considerar aceptarlo marcado para revisión. | Tolerancia fija de 5 minutos. |
| R-10 | **Verificaciones previas a la instalación aceptadas.** Permiten la sincronización desordenada, pero también registrar verificaciones de un precinto que nunca se instala. **Pendiente de validar.** | Media | Medio | Se revalidan al llegar la instalación (si no encajan, la instalación recibe 409). Alerta para precintos con verificaciones y sin instalación después de un plazo. | Aceptado como supuesto. |
| R-11 | **Una instalación tardía deja la cadena en conflicto.** Si la instalación llega después de verificaciones anteriores a ella, el corte responde 409 a la instalación y los eventos quedan sin su instalación. | Baja | Medio | Revisión manual del supervisor; la corrección es un evento nuevo (fuera del corte). | Fuera del alcance. |
| R-12 | **Placa distinta entre eventos de un mismo precinto** se acepta sin avisar. **Pendiente de validar.** | Media | Medio | Mostrar la diferencia en la cadena para el supervisor. | Aceptado como supuesto. |

## Seguridad y datos personales

| # | Riesgo | Prob. | Impacto | Mitigación | Estado en el corte |
|---|---|---|---|---|---|
| R-13 | **Autenticación simulada.** El servicio confía en `X-Usuario` y `X-Rol`; cualquier cliente que llegue directo al servicio puede suplantar a un usuario o a un supervisor. | Alta si el servicio es alcanzable sin el gateway | Alto | El servicio solo debe aceptar tráfico del gateway (red privada o mTLS) y el gateway debe eliminar esos encabezados que lleguen del cliente. En la prueba se simula, como pide el enunciado. | Aceptado por alcance. |
| R-14 | **Cédula en texto plano en la base de datos.** Un volcado o acceso a la base expone un dato personal. | Media | Alto | Cifrado en reposo del disco o de la columna, acceso mínimo y auditoría de consultas. | No implementado. |
| R-15 | **La cédula en otros canales.** Registros del servidor, trazas de error, URLs, respaldos y navegador. | Media | Alto | La cédula no viaja en la URL; el `toString()` de los objetos con cédula no la imprime; el handler de errores no registra mensajes ni valores rechazados en 4xx; prueba que lo verifica. En el navegador se borra al terminar el registro y al cerrar la sesión. Riesgo restante: la traza de un 500 inesperado, que se debe revisar al cambiar de motor de base de datos. | Mitigado con pruebas. |
| R-16 | **Cédula visible mientras se escribe** en un computador compartido de garita. | Media | Medio | El formulario se borra al terminar y al cerrar la sesión. Solo si la política lo exige, ocultar los caracteres al escribir. | Aceptado. |
| R-17 | **Sin límites de tasa ni protección de abuso.** Un cliente puede enviar muchas solicitudes. | Media | Medio | Límite de tasa en el gateway. | Fuera del alcance. |
| R-18 | **Consola H2 habilitada** (`/h2-console`) en la configuración base. | Media | Alto si llega a producción | Está en el esqueleto para desarrollo. Desactivarla fuera de desarrollo (el perfil `perf` ya la apaga). | Documentado. |

## Cliente

| # | Riesgo | Prob. | Impacto | Mitigación | Estado en el corte |
|---|---|---|---|---|---|
| R-19 | **Accesibilidad solo verificada con herramienta automática.** `axe-core` detecta una parte de los problemas; no sustituye una prueba con lector de pantalla ni la revisión del orden de foco. | Media | Medio | Lista de prueba manual con NVDA o Narrador, teclado, zoom al 200 % y 320 px (ver `DECISIONES.md`). | Prueba manual a cargo de la persona que entrega. |
| R-20 | **Navegadores.** Se probó con Chrome headless. Edge y Firefox no tienen pruebas automáticas. `datetime-local` se comporta distinto entre navegadores. | Media | Medio | Prueba manual en Edge y Firefox. | Pendiente. |
| R-21 | **Falla de red persistente en garita.** El formulario conserva los datos en memoria; si se cierra la pestaña se pierden (decisión deliberada para no dejar la cédula en el navegador). | Media | Medio | Registrar en papel y reenviar. Una cola en el navegador exigiría cifrado y quedaría fuera del alcance. | Aceptado. |
