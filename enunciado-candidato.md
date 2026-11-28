# Prueba técnica — Desarrollador de Software (full-stack) — DS-FS-20261119-67g1

## 1. Antes de empezar

- Tienes 120 minutos desde que abres este documento. Registra en DECISIONES.md la hora de inicio, la hora en que terminaste la Parte 1 y la hora de fin.
- Lee todo el enunciado antes de empezar. Las tres partes son obligatorias.
- Tiempo sugerido: Parte 1 30 min · Parte 2 25 min · Parte 3 20 min · DECISIONES.md 12 min.
- Si el tiempo no alcanza, trabaja en este orden: Parte 1, Parte 2, Parte 3. Entrega lo que tengas y explica en DECISIONES.md qué faltó y cómo lo resolverías.
- No se espera: más de un corte vertical; diseño visual propio de alta fidelidad; despliegue en la nube; integración con proveedores reales de autenticación; más endpoints, pantallas o entidades de los indicados.
- Si algo es ambiguo, no preguntes: decide, documenta el supuesto en DECISIONES.md y sigue.
- Se valora la solución más adecuada para el contexto descrito: rendimiento, seguridad, mantenibilidad y buenas prácticas. Que funcione no basta.

## 2. Contexto de negocio

Custodia Andina S.A.S. presta el servicio de precintos de seguridad a navieras, agencias de carga y transportadoras. Vende precintos numerados de un solo uso y, con sus inspectores, los instala en contenedores, los verifica y los retira. Cada acción queda en la cadena de custodia del precinto, que los clientes presentan ante aseguradoras cuando falta mercancía. Una cadena con eventos perdidos, repetidos o fuera de orden hace que la aseguradora devuelva la reclamación.

Los inspectores trabajan en patios portuarios con conectividad intermitente. En campo registran los eventos en una aplicación de tableta que los guarda y los envía cuando recupera señal, muchas veces al terminar el turno. En las garitas usan computadores compartidos por todo el turno para consultar precintos y registrar eventos cuando no hay tableta; la red de las garitas también se cae.

El servicio actual de registro, en producción en Buenaventura, tiene el incidente abierto descrito en 4.1; tu corte lo reemplazará.

## 3. Objetivo

Construir el corte de registro y consulta de la cadena de custodia: el servicio que recibe los eventos de tabletas y garita, y la pantalla de garita. El corte conserva la cadena completa y en orden, protege los datos personales de los conductores y sostiene la carga del cambio de turno. Además, analizar el incidente del servicio actual y dejar el corte listo para que otra persona lo extienda.

## 4. Datos iniciales y glosario

Estos son los únicos insumos de la prueba. No necesitas buscar información externa.

### 4.1 Datos de ejemplo

Volúmenes

- Precintos asignados a clientes y aún no retirados: 1,4 millones.
- Eventos de custodia registrados: 9,2 millones, incluidos los históricos migrados desde la aplicación heredada. Se registran cerca de 25.000 nuevos por día. El piloto del servicio actual se probó con 40.000 eventos.
- Buenaventura opera 120 tabletas por turno. En el cambio de turno de las 18:00 casi todas sincronizan a la vez, cada una con hasta 150 eventos pendientes.
- Un precinto tiene entre 2 y 8 eventos en toda su vida.

Precintos de ejemplo (carga inicial; todos en estado ASIGNADO)

```csv
serial,cliente,fecha_asignacion
PR204811376,Naviera Pacífico Sur,2026-11-02
PR204811523,Naviera Pacífico Sur,2026-11-02
PR204811680,Transportes Cordillera,2026-11-03
PR204811747,Agencia de Carga Bahía,2026-11-05
PR204811893,Agencia de Carga Bahía,2026-11-05
PR204811950,Transportes Cordillera,2026-11-06
```

Eventos de ejemplo, en el orden en que llegan al servidor. La columna llega_en es la hora de llegada; todas las horas están en hora de Colombia (UTC-5).

```csv
n,id_evento,serial,tipo,fecha_hora_evento,llega_en,origen,inspector,placa,contenedor,cedula_conductor,resultado,observacion
1,a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01,PR204811376,INSTALACION,2026-11-09T16:20:00-05:00,2026-11-09T16:21:12,TAB-031,INS-114,TKL482,MSKU4821736,1094482317,,
2,a1f0c3d2-0002-4c1a-9e11-5f2b8d7c6a02,PR204811376,VERIFICACION,2026-11-10T07:40:00-05:00,2026-11-10T07:41:05,TAB-052,INS-131,TKL482,MSKU4821736,1094482317,VIOLENTADO,Marcas de corte en el cuerpo del precinto
3,a1f0c3d2-0003-4c1a-9e11-5f2b8d7c6a03,PR204811376,VERIFICACION,2026-11-10T05:15:00-05:00,2026-11-10T18:22:03,TAB-017,INS-102,TKL482,MSKU4821736,1094482317,INTEGRO,
4,a1f0c3d2-0003-4c1a-9e11-5f2b8d7c6a03,PR204811376,VERIFICACION,2026-11-10T05:15:00-05:00,2026-11-10T18:22:09,TAB-017,INS-102,TKL482,MSKU4821736,1094482317,INTEGRO,
5,a1f0c3d2-0005-4c1a-9e11-5f2b8d7c6a05,PR204811376,RETIRO,2026-11-10T08:05:00-05:00,2026-11-10T08:06:40,TAB-052,INS-131,TKL482,MSKU4821736,1094482317,VIOLENTADO,Retiro para inspección de la aseguradora
6,b2e1d4c3-0006-4d2b-8f22-6a3c9e8d7b06,PR204811523,VERIFICACION,2026-11-12T09:10:00-05:00,2026-11-12T09:12:30,TAB-044,INS-120,WFR615,TGHU7730215,79831140,INTEGRO,
7,b2e1d4c3-0007-4d2b-8f22-6a3c9e8d7b07,PR204811523,INSTALACION,2026-11-11T22:40:00-05:00,2026-11-12T18:05:51,TAB-088,INS-118,WFR615,TGHU7730215,79831140,,
8,c3f2e5d4-0008-4e3c-9a33-7b4d0f9e8c08,PR204811680,INSTALACION,2026-11-07T14:00:00-05:00,2026-11-07T14:02:10,garita-web,INS-207,SNP731,CMAU5512087,1018445902,,
9,c3f2e5d4-0009-4e3c-9a33-7b4d0f9e8c09,PR204811680,RETIRO,2026-11-08T10:00:00-05:00,2026-11-08T10:01:22,garita-web,INS-207,SNP731,CMAU5512087,1018445902,INTEGRO,
10,c3f2e5d4-0010-4e3c-9a33-7b4d0f9e8c10,PR204811680,VERIFICACION,2026-11-08T11:30:00-05:00,2026-11-08T18:14:45,TAB-102,INS-125,SNP731,CMAU5512087,1018445902,INTEGRO,
11,d4a3f6e5-0011-4f4d-8b44-8c5e1a0f9d11,PR204811747,INSTALACION,2026-11-12T11:00:00-05:00,2026-11-12T11:00:58,garita-web,INS-207,GXT204,HLXU6603914,52771083,,
12,d4a3f6e5-0012-4f4d-8b44-8c5e1a0f9d12,PR204811747,VERIFICACION,2026-11-13T06:50:00-05:00,2026-11-13T06:51:37,TAB-031,INS-114,GXT284,HLXU6603914,52771083,INTEGRO,
13,e5b4a7f6-0013-405e-9c55-9d6f2b1a0e13,PR204811893,INSTALACION,2026-11-13T15:40:00-05:00,2026-11-13T14:58:02,TAB-063,INS-140,KMR908,SEGU2207641,1143882057,,
14,f6c5b8a7-0014-416f-8d66-0e7a3c2b1f14,PR310077424,INSTALACION,2026-11-13T09:00:00-05:00,2026-11-13T09:01:10,TAB-017,INS-102,UVD322,MSCU9910448,80442915,,
15,f6c5b8a7-0015-416f-8d66-0e7a3c2b1f15,PR204811529,INSTALACION,2026-11-13T09:05:00-05:00,2026-11-13T09:06:02,garita-web,INS-207,UVD322,MSCU9910448,80442915,,
```

Incidente INC-2611-044 del servicio actual

Reporte de la supervisora de operaciones de Buenaventura: desde el 7 de noviembre, entre las 18:00 y las 18:40, las tabletas tardan hasta 45 minutos en sincronizar y la pantalla de garita muestra errores al registrar. Los supervisores encontraron eventos repetidos en la cadena de custodia de 311 precintos, y una aseguradora devolvió una reclamación porque la cadena tenía dos instalaciones. El 7 de noviembre, antes del turno de la tarde, se cargaron en producción los eventos históricos migrados de la aplicación heredada; la carga no cambió el código del servicio. El 10 de noviembre se aumentó el pool de conexiones de 10 a 20 y la sincronización tardó más. Fuera del cambio de turno el servicio responde sin errores.

Configuración actual: la aplicación de campo espera 5 segundos la respuesta, reintenta cada 500 ms sin límite de intentos y reenvía el mismo id_evento. La pantalla de garita actual muestra el error y el usuario vuelve a pulsar Registrar. El servicio verifica si el id_evento ya existe con una consulta y, si no existe, inserta el evento.

Extracto de registros del 13 de noviembre (30 líneas):

```text
17:52:10.114 custodia-api INFO  POST /api/v1/precintos/PR197330216/eventos 201 dur_ms=1388 dedupe_ms=1291 origen=TAB-017
17:53:44.502 custodia-api INFO  POST /api/v1/precintos/PR197330463/eventos 201 dur_ms=1402 dedupe_ms=1317 origen=garita-web
17:58:02.930 custodia-api INFO  GET /api/v1/precintos/PR197330216 200 dur_ms=41
18:00:03.211 app-campo TAB-031 INFO  sync inicio pendientes=142
18:00:03.877 app-campo TAB-088 INFO  sync inicio pendientes=150
18:00:04.020 app-campo TAB-102 INFO  sync inicio pendientes=137
18:00:41.605 custodia-api INFO  POST /api/v1/precintos/PR197332409/eventos 201 dur_ms=3911 dedupe_ms=3804 pool=18/20 origen=TAB-088
18:01:09.388 db-monitor INFO  cpu=96% sesiones_activas=20 lecturas_disco_mb_s=412
18:01:12.420 custodia-api WARN  pool de conexiones agotado espera_ms=2104 pool=20/20
18:01:13.452 app-campo TAB-031 WARN  POST PR197331183 sin respuesta timeout_ms=5000 reintento=1 espera_ms=500 id_evento=7f3a9c12-5b0e-4d61-9a8e-0c2f6b7d1e44
18:01:15.642 custodia-api ERROR POST /api/v1/precintos/PR197331183/eventos 500 dur_ms=7201 error="canceling statement due to statement timeout" origen=TAB-031
18:01:18.960 app-campo TAB-031 WARN  POST PR197331183 sin respuesta timeout_ms=5000 reintento=2 espera_ms=500 id_evento=7f3a9c12-5b0e-4d61-9a8e-0c2f6b7d1e44
18:01:20.418 custodia-api INFO  POST /api/v1/precintos/PR197331183/eventos 201 dur_ms=6466 dedupe_ms=6301 id_evento=7f3a9c12-5b0e-4d61-9a8e-0c2f6b7d1e44 origen=TAB-031
18:01:21.630 custodia-api INFO  POST /api/v1/precintos/PR197331183/eventos 201 dur_ms=2169 dedupe_ms=2044 id_evento=7f3a9c12-5b0e-4d61-9a8e-0c2f6b7d1e44 origen=TAB-031
18:01:21.702 app-campo TAB-031 INFO  evento confirmado id_evento=7f3a9c12-5b0e-4d61-9a8e-0c2f6b7d1e44 intentos=3
18:02:30.004 custodia-api WARN  pool de conexiones agotado espera_ms=4870 pool=20/20
18:03:02.775 garita-web GARITA-2 WARN  respuesta 504 al registrar serial=PR197333073 id_evento=c41e0a77-2d9f-4b3a-8f10-6e5d2a9b7c03 usuario=INS-207
18:03:09.120 garita-web GARITA-2 INFO  usuario=INS-207 pulsa Registrar de nuevo serial=PR197333073 id_evento=0b9d3f58-71ac-4e2b-b6d4-93fa1c0e8a25
18:03:15.500 custodia-api INFO  POST /api/v1/precintos/PR197333073/eventos 201 dur_ms=5980 dedupe_ms=5871 id_evento=c41e0a77-2d9f-4b3a-8f10-6e5d2a9b7c03 origen=garita-web
18:03:16.233 custodia-api INFO  POST /api/v1/precintos/PR197333073/eventos 201 dur_ms=7104 dedupe_ms=6988 id_evento=0b9d3f58-71ac-4e2b-b6d4-93fa1c0e8a25 origen=garita-web
18:04:40.231 db-monitor WARN  cpu=98% sesiones_activas=20 lecturas_disco_mb_s=455 consultas_lentas_5min=2981
18:06:12.009 app-campo TAB-088 WARN  POST sin respuesta timeout_ms=5000 reintento=7 espera_ms=500
18:08:55.310 custodia-api INFO  POST /api/v1/precintos/PR197330463/eventos 409 dur_ms=4410 dedupe_ms=4302 motivo="estado VIOLENTADO no admite verificacion" origen=TAB-102
18:12:30.877 app-campo TAB-102 INFO  sync fin enviados=137 intentos=611
18:19:02.540 db-monitor INFO  cpu=91% sesiones_activas=20 lecturas_disco_mb_s=398
18:27:44.016 app-campo TAB-088 INFO  sync fin enviados=150 intentos=702
18:38:10.662 db-monitor INFO  cpu=34% sesiones_activas=7 lecturas_disco_mb_s=96
18:41:03.448 custodia-api INFO  POST /api/v1/precintos/PR197332409/eventos 201 dur_ms=1436 dedupe_ms=1342 origen=TAB-017
18:45:20.091 custodia-api INFO  GET /api/v1/precintos/PR197331183 200 dur_ms=38 eventos=4
18:46:11.305 app-campo TAB-031 INFO  sync fin enviados=142 intentos=598
```

### 4.2 Contrato de API o sistema bajo prueba

Base: /api/v1. Formato JSON. La autenticación la resuelve el gateway corporativo, que entrega al servicio los encabezados X-Usuario (código del usuario) y X-Rol (INSPECTOR o SUPERVISOR). En la prueba simulas esos encabezados y la sesión de la pantalla.

POST /api/v1/precintos/{serial}/eventos

Registra un evento en la cadena de custodia del precinto. Lo usan la aplicación de campo de las tabletas (fuera del corte) y la pantalla de garita.

| Campo | Tipo | Regla |
|---|---|---|
| id_evento | UUID | Lo genera quien registra el evento. Un evento enviado más de una vez con el mismo id_evento queda una sola vez en la cadena. |
| tipo | texto | INSTALACION, VERIFICACION o RETIRO. |
| fecha_hora_evento | fecha y hora ISO 8601 con zona | Hora en que ocurrió el evento en sitio. |
| origen | texto | Código de la tableta (TAB-nnn) o garita-web. |
| placa | texto | Placa del vehículo: 3 letras y 3 dígitos. Obligatoria. |
| contenedor | texto | 4 letras y 7 dígitos. Obligatorio. |
| cedula_conductor | texto | Entre 6 y 10 dígitos. Obligatoria. |
| resultado | texto | INTEGRO o VIOLENTADO. Obligatorio en VERIFICACION y RETIRO; no aplica en INSTALACION. |
| observacion | texto | Hasta 500 caracteres. Obligatoria cuando el resultado es VIOLENTADO. |

El inspector del evento es el usuario de X-Usuario. El serial tiene el formato PR, 8 dígitos y un dígito verificador, que es la suma de los 8 dígitos módulo 10 (ejemplo: PR204811376).

Respuestas definidas por el analista: 201 con el evento registrado y 422 con la lista de campos inválidos. El resto de respuestas las defines tú y las documentas.

GET /api/v1/precintos/{serial}

Devuelve el serial, el cliente, el estado y la cadena de custodia del precinto con todos los campos de cada evento y su hora de llegada. Con el rol INSPECTOR, la cédula del conductor se entrega enmascarada (solo los últimos 4 dígitos); con SUPERVISOR, completa.

Reglas de la cadena de custodia

- Un precinto tiene como máximo una instalación y un retiro. Es de un solo uso: después del retiro no hay más eventos.
- Las verificaciones ocurren entre la instalación y el retiro.
- Después de una verificación VIOLENTADO no hay verificaciones INTEGRO.
- El estado del precinto es el que deja el último evento de su cadena: ASIGNADO (sin eventos), INSTALADO, VERIFICADO, VIOLENTADO (verificación o retiro con resultado VIOLENTADO) o RETIRADO.
- La cadena de custodia no se modifica ni se borra; un error se corrige con un evento nuevo (esa corrección está fuera del corte).

### 4.3 Glosario del dominio

- Precinto: sello numerado de un solo uso que se instala en las puertas de un contenedor o furgón. Si se rompe o manipula, queda evidencia.
- Serial: identificador del precinto, impreso en su cuerpo.
- Cadena de custodia: secuencia de eventos de un precinto ordenada por la hora en que ocurrieron en sitio. Es la que el cliente presenta ante la aseguradora.
- Hora del evento (fecha_hora_evento): la que registra la tableta o el computador de garita al momento de la acción. Es la que cuenta en la cadena de custodia. La hora de llegada al servidor se conserva solo para auditoría.
- Sincronización: envío de los eventos guardados en la tableta cuando recupera señal. Puede ocurrir horas después y los eventos de un mismo precinto pueden llegar desde varias tabletas en cualquier orden.
- Instalación: colocación del precinto en el contenedor; registra placa, contenedor y conductor.
- Verificación: revisión del precinto en un punto de control; el resultado es INTEGRO o VIOLENTADO.
- Retiro: corte del precinto en destino. Cierra la cadena.
- Garita: punto de acceso al patio, con computador compartido por los inspectores del turno.
- Inspector: registra eventos. Supervisor: consulta cadenas completas para reclamaciones.
- Aseguradora: recibe la cadena de custodia como soporte de una reclamación por faltante de mercancía. La hora de la última verificación INTEGRO acota el intervalo en que ocurrió la manipulación.


## 5. Lo que debes resolver

### 5.1 Parte 1: Corte vertical: API y persistencia (30 min)

Construir desde cero los 2 endpoints y las 2 entidades descritos, con sus reglas de negocio y pruebas.

Las entidades son el precinto y el evento de custodia; los endpoints, los dos del contrato de 4.2. Incluye un script que cargue los precintos de ejemplo de 4.1 y usa los quince eventos de ejemplo, en el orden en que llegan, como casos de prueba. Elige lenguaje, framework y motor de base de datos entre los que usa IAS.

Entregables de esta parte: código del servidor, pruebas del servidor, README.md.

### 5.2 Parte 2: Corte vertical: interfaz (25 min)

Construir la pantalla y el formulario que consumen tu API, con validación coherente en cliente y servidor, accesibilidad WCAG 2.2 AA y protección de los datos sensibles en ambas capas.

La pantalla de garita busca un precinto por serial, muestra su estado y su cadena de custodia, y tiene el formulario para registrar un evento. Si el envío falla por la red, el formulario conserva lo diligenciado y permite reintentar. Algunos inspectores la usan solo con teclado y otros con lector de pantalla. La sesión y el rol se simulan. Elige el framework de cliente entre los que usa IAS y documenta cómo se conecta con tu API.

Entregables de esta parte: código del cliente, pruebas del cliente.

### 5.3 Parte 3: Incidente, riesgos y extensión (20 min)

Analizar el incidente descrito, que cruza cliente y servidor, registrar los riesgos técnicos y dejar una guía para que un desarrollador junior extienda el corte.

Con el incidente INC-2611-044 (4.1), documenta en INCIDENTE.md las hipótesis descartadas y su evidencia, la causa raíz y su capa, los agravantes, la corrección inmediata en producción y cómo tu corte evita que se repita. En RIESGOS.md, los riesgos técnicos de tu corte con probabilidad, impacto y mitigación. En GUIA-EXTENSION.md, lo que una persona junior necesita para agregar sin ayuda el tipo de evento REEMPLAZO, que retira un precinto e instala otro en el mismo contenedor en una sola acción.

Entregables de esta parte: INCIDENTE.md, RIESGOS.md, GUIA-EXTENSION.md.


## 6. Requisitos no funcionales y restricciones

- Registro de eventos: p95 de 300 ms o menos con 30 solicitudes por segundo sostenidas durante 10 minutos (el cambio de turno de Buenaventura), con el volumen de eventos de 4.1 y su crecimiento a un año.
- Consulta de un precinto: p95 de 200 ms o menos.
- La cédula del conductor es un dato personal: no aparece completa en registros de la aplicación ni en URLs, y no queda en el navegador después de terminar un registro o cerrar la sesión.
- Un mismo evento queda una sola vez en la cadena aunque se envíe varias veces, también si los envíos llegan al mismo tiempo; quien reenvía debe poder saber que ya estaba registrado.
- La pantalla cumple WCAG 2.2 AA y funciona en Chrome, Edge y Firefox.

## 7. Verificación y calidad

Tu entrega debe incluir pruebas automatizadas que se ejecuten con un solo comando documentado en el README, y al menos una verificación no funcional: una medición de rendimiento del endpoint más exigido y una revisión automática de accesibilidad de la pantalla. Indica en DECISIONES.md qué probaste, qué no y por qué.

## 8. Registro de decisiones

DECISIONES.md es obligatorio y se evalúa tanto como la solución. Registra cada decisión que tomes, no solo las grandes: tecnología, arquitectura, patrones, diseño, datos, seguridad, rendimiento, pruebas y lo que decidiste no hacer. Para cada una explica qué alternativas consideraste y por qué elegiste la tuya en este contexto. En la sustentación tendrás que defender cada decisión registrada.

```markdown
# Registro de decisiones — DS-FS-20261119-67g1
Inicio: <hora> · Fin de la Parte 1: <hora> · Fin: <hora>

## Supuestos
| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|

## Decisiones
### D-01 <Título corto>
- **Tema:** stack | arquitectura | patrón | diseño | datos | seguridad | rendimiento | pruebas | operación | proceso | otro
- **Contexto:** qué problema o restricción obliga a decidir.
- **Alternativas consideradas:** al menos dos, con pros y contras en este contexto.
- **Decisión:** qué elegí.
- **Por qué:** la razón determinante, con datos del enunciado si aplica.
- **Consecuencias y trade-offs:** qué gano, qué sacrifico, qué deuda acepto.
- **Dónde se ve:** archivo, componente, commit o artefacto.

(Una entrada por cada decisión: no solo las grandes. Incluye lo que decidiste no hacer.)

## Lo que dejé fuera y por qué

## Si tuviera más tiempo
```

## 9. Uso de IA

Puedes usar asistentes de IA durante la prueba. No necesitas entregar tus conversaciones con la IA.
Ten presente que la evaluación no termina con la entrega. En una sustentación de 30 minutos, sin asistencia de IA, tendrás que:
- explicar tu solución de memoria y recorrerla sin ayuda;
- defender cada decisión de DECISIONES.md y las alternativas que descartaste;
- adaptar tu solución en vivo a un cambio que se te planteará;
- responder por cualquier parte de lo que entregaste.

Lo que no puedas explicar o defender en la sustentación no cuenta como evidencia, aunque esté en la entrega. Usa la IA como apoyo, pero toma tú cada decisión y asegúrate de entender todo lo que entregas.

## 10. Criterio de completitud

Tu prueba está completa cuando se cumple todo lo siguiente:
- Parte 1: Los endpoints responden según las reglas de negocio y sus pruebas pasan con un solo comando.
- Parte 2: La pantalla y el formulario funcionan contra tu API, la validación es coherente en ambas capas y las pruebas pasan.
- Parte 3: INCIDENTE.md ubica la causa raíz en la capa correcta con evidencia y GUIA-EXTENSION.md permite extender el corte sin ayuda.
- DECISIONES.md registra cada decisión con sus alternativas y las tres horas.

Una parte incompleta se evalúa por lo que muestra; lo que no alcanzaste a hacer se explorará en la sustentación.

## 11. Entrega

Entrega un repositorio Git con commits pequeños y descriptivos (la historia de commits se revisa) y un README con los comandos para instalar, ejecutar y probar.

Archivos obligatorios:
- `README.md`
- `DECISIONES.md`
- `INCIDENTE.md`
- `RIESGOS.md`
- `GUIA-EXTENSION.md`
