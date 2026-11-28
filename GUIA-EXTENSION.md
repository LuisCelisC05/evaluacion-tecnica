# Guía de extensión: agregar el tipo de evento `REEMPLAZO`

Guía para una persona junior que agrega, sin ayuda, el tipo de evento `REEMPLAZO`: retira un precinto e instala otro en el mismo contenedor en una sola acción. Sigue el orden de la receta de `evalu-backend/ARQUITECTURA_BACKEND.md` y `evalu-frontend/ARQUITECTURA_FRONTEND.md`. Lea esos dos documentos antes de empezar.

## 0. Diseño propuesto (supuesto: **Pendiente de validar**)

El enunciado no define cómo se representa el reemplazo en cada cadena ni el contrato exacto. Esta guía propone lo siguiente; si el analista decide otra cosa, cambian los pasos 1, 4 y 5, pero no el orden de trabajo.

| Tema | Propuesta |
|---|---|
| Contrato | El mismo `POST /api/v1/precintos/{serial}/eventos`, con `tipo = REEMPLAZO` y un campo nuevo `serial_nuevo`. `{serial}` es el precinto que se retira. No se agregan endpoints. |
| Resultado | En la cadena del precinto que sale queda un evento `REEMPLAZO` con sentido `SALIDA` (cuenta como retiro). En la cadena del precinto nuevo queda un evento `REEMPLAZO` con sentido `ENTRADA` (cuenta como instalación). Ambos guardan el serial del otro en `serial_relacionado`. |
| `id_evento` | El `id_evento` de la solicitud identifica el evento de `SALIDA`. El de `ENTRADA` se deriva de forma estable (`UUID.nameUUIDFromBytes((idEvento + ":entrada").getBytes(UTF_8))`), porque `id_evento` es único en toda la tabla y el reenvío debe seguir siendo idempotente. |
| Datos | Mismos `placa`, `contenedor` y `cedula_conductor` para los dos eventos. `resultado` obligatorio (estado del precinto que sale). `observacion` obligatoria si es `VIOLENTADO`. |
| Atomicidad | Los dos eventos se guardan en una sola transacción: o quedan ambos o ninguno. |
| Respuestas | Las mismas: 201, 200 con `duplicado: true`, 401, 403, 404 (cualquiera de los dos precintos no existe), 409 (reglas de cualquiera de las dos cadenas), 422. |

## 1. Dominio: modelo y reglas

Archivos en `src/main/java/com/evalu/tecnica/domain/model/custodia/`.

1. `TipoEvento.java`: agregue `REEMPLAZO`.
2. Cree `SentidoReemplazo.java` (enum `SALIDA`, `ENTRADA`).
3. `EventoCustodia.java`: agregue los campos `SentidoReemplazo sentido` y `Serial serialRelacionado` (ambos pueden ser `null` en los otros tipos). Es una clase inmutable con `@Builder`; no use `@Data`.
4. `CadenaCustodia.java`: hoy cuenta instalaciones y retiros por `getTipo()`. Cree dos métodos privados `esInstalacion(e)` (tipo `INSTALACION`, o `REEMPLAZO` con sentido `ENTRADA`) y `esRetiro(e)` (tipo `RETIRO`, o `REEMPLAZO` con sentido `SALIDA`), y úselos en `validar()` y en `estado()`. Para `estado()`:
   - `REEMPLAZO` con `ENTRADA` queda `INSTALADO`.
   - `REEMPLAZO` con `SALIDA` queda `RETIRADO`, o `VIOLENTADO` si el resultado es `VIOLENTADO` (igual que el retiro).
   El `switch` de `estado()` es una expresión: el compilador le avisará dónde falta el caso nuevo.
5. Pruebas en `src/test/.../domain/model/custodia/CadenaCustodiaTest.java`: copie el patrón de los casos existentes y agregue:
   - `SALIDA` después de una instalación deja `RETIRADO`.
   - `ENTRADA` en un precinto sin eventos deja `INSTALADO`.
   - Un evento posterior a una `SALIDA` da 409.
   - Una `ENTRADA` en un precinto que ya tiene instalación da 409.

## 2. Dominio: gateway y caso de uso

1. `domain/gateway/EventoCustodiaRepositoryGateway.java`: agregue
   ```java
   Optional<RegistroEventoResult> registrarReemplazo(Serial salida, Serial entrada,
           EventoCustodia eventoSalida, EventoCustodia eventoEntrada, Consumer<CadenaCustodia> validador);
   ```
   Devuelve vacío si alguno de los dos precintos no existe.
2. `domain/model/custodia/NuevoEventoDetail.java`: agregue `String serialNuevo` al final del record.
3. Cree `domain/usecase/custodia/RegisterReemplazoUseCase.java` (clase concreta, sin anotaciones de Spring, `@RequiredArgsConstructor`, un método `execute(serial, inspector, detalle)`). Copie la validación de valores de `RegisterEventoCustodiaUseCase`, con estas diferencias:
   - Valide `serial_nuevo` con `Serial.of(...)`. Si es igual a `serial`, lance `DatoInvalidoException("serial_nuevo", "debe ser distinto del precinto que se retira")`.
   - `resultado` es obligatorio (como en un retiro).
   - Construya los dos eventos con el mismo `placa`, `contenedor`, `cedula_conductor`, `fechaHoraEvento` y `llegaEn` (del `Clock`).
   - Aplique la regla 4 (hora futura) igual que el caso de uso existente.
   Extraiga a una clase del paquete los métodos privados que se repitan, en vez de duplicarlos.
4. `application/config/ApplicationConfig.java`: agregue el `@Bean` del caso de uso nuevo.
5. Pruebas Mockito en `src/test/.../domain/usecase/custodia/`: camino feliz (se llama una vez al gateway con dos eventos de distinto sentido), `serial_nuevo` igual al anterior (422), serial nuevo inválido (422), precinto inexistente (404) y violación de cadena (409). Copie `RegisterEventoCustodiaUseCaseTest`.

## 3. Persistencia

Archivos en `infrastructure/adapter/postgres/`.

1. `entity/EventoCustodiaJpa.java`: agregue las columnas `sentido` (`VARCHAR(7)`, nulable) y `serial_relacionado` (`VARCHAR(11)`, nulable). El esquema lo genera Hibernate; no hay migraciones en este proyecto.
2. `mapper/EventoCustodiaMapper.java`: mapee los dos campos nuevos en `toDomain` y `toJpa`. Si el valor es `null`, déjelo `null`.
3. `custodia/EventoCustodiaPostgreSQLRepository.java`: implemente `registrarReemplazo` con el mismo patrón de `registrar` (`TransactionTemplate`, captura de `DataIntegrityViolationException` fuera de la transacción, `DomainException` se relanza, `RuntimeException` se envuelve en `EventoCustodiaRepositoryException`). Reglas que no puede saltarse:
   - **Bloquee los dos precintos en orden de serial** (primero el menor, después el mayor), llamando a `findBySerialForUpdate` dos veces. Si dos reemplazos cruzados (A por B y B por A) bloquearan en orden distinto, cada uno esperaría al otro y se produciría un interbloqueo.
   - Busque primero el `id_evento` del evento de salida. Si ya existe, devuelva el original con `duplicado = true`, sin insertar nada.
   - Cargue la cadena de cada precinto, agregue el evento correspondiente, y llame al `validador` con cada cadena. Inserte los dos eventos solo si ambas son válidas.
4. Prueba del adaptador (copie `EventoCustodiaPostgreSQLRepositoryTest`, con `NOT_SUPPORTED`): los dos eventos quedan en sus cadenas; el reenvío devuelve duplicado y no inserta; si la validación de la entrada falla, tampoco queda el evento de salida (transacción atómica).

## 4. API REST

Archivos en `infrastructure/entrypoints/rest/custodia/`.

1. `request/RegisterEventoRqDTO.java`: agregue `@JsonProperty("serial_nuevo") private String serialNuevo;` con `@Pattern(regexp = "PR[0-9]{9}", message = "debe tener el formato PR + 9 digitos")` (sin `@NotBlank`: solo aplica a `REEMPLAZO`; el caso de uso exige que venga). Agregue `REEMPLAZO` al `@Pattern` de `tipo`.
2. `mapper/PrecintoRestMapper.java`: pase `serialNuevo` en `toDomain`; en `toEventoResponse` agregue `sentido` y `serial_relacionado` a `response/EventoRsDTO.java`.
3. `PrecintoController.java`: el controller solo elige el caso de uso. Inyecte `RegisterReemplazoUseCase` y use `"REEMPLAZO".equals(body.getTipo())` para decidir cuál llamar. No ponga reglas de negocio aquí. Se mantiene la comprobación de rol `INSPECTOR` (403) y el `duplicado` (200).
4. `GlobalExceptionHandler`: no necesita cambios; las excepciones nuevas reutilizan las existentes (`DatoInvalidoException` da 422, `PrecintoNotFoundException` da 404, `CadenaCustodiaInvalidException` da 409).
5. Prueba del controller (copie `PrecintoControllerTest`): 201 con un reemplazo, 422 si falta `serial_nuevo`, y que la cédula de ambos eventos siga enmascarada para el `INSPECTOR`.
6. Prueba de integración: en `src/test/.../integration/` agregue una clase nueva con dos precintos de `data.sql` que no use el test de los 15 eventos. Si necesita precintos nuevos, agréguelos al final de `data.sql`. Compruebe: 201, estado `RETIRADO` del viejo, `INSTALADO` del nuevo, reenvío con 200 y `duplicado: true`, y un reemplazo cruzado concurrente (A por B y B por A en dos hilos) que termine sin interbloqueo.

## 5. Cliente

Archivos en `evalu-frontend/src/app/modules/garita/`.

1. `models/precinto.model.ts`: agregue `'REEMPLAZO'` a `TipoEvento`; `serial_nuevo?: string | null` en `RegistrarEventoRequest`; `sentido` y `serial_relacionado` en `EventoCustodia` (como `string | null`).
2. `components/evento-form/evento-form.ts`:
   - Agregue la opción `REEMPLAZO` al `<select>` de tipo.
   - Cree el control `serial_nuevo` con `serialValidator` (ya existe en `models/evento.validators.ts` y valida el dígito verificador). Siga el patrón del control `resultado`: se deshabilita y se limpia cuando el tipo no es `REEMPLAZO` (en la suscripción a `tipo.valueChanges`).
   - Agregue el campo al HTML con su `label for`, su ayuda (`aria-describedby`) y su mensaje de error, igual que los demás. El `id` del campo debe ser `serial_nuevo`, igual que el control, para que el resumen de errores pueda enlazarlo.
   - En `ETIQUETAS`, agregue `serial_nuevo: 'Serial del precinto nuevo'`.
   - En `construirRequest`, envíe `serial_nuevo` solo si el tipo es `REEMPLAZO`.
   - En `reiniciar`, incluya `serial_nuevo: ''`.
   - El `id_evento` se sigue generando una vez por registro: no cambie esa lógica.
3. `components/cadena-custodia/cadena-custodia.ts`: muestre `serial_relacionado` en la tabla (por ejemplo en una columna "Precinto relacionado"). Mantenga `<caption>` y `scope`.
4. Pruebas (`evento-form.spec.ts`): el campo `serial_nuevo` es obligatorio y valida el dígito verificador con `REEMPLAZO`; está deshabilitado con otros tipos; el reintento conserva el mismo `id_evento`. La prueba de `axe` de `garita-page.spec.ts` debe seguir sin violaciones.

## 6. Cómo ejecutar las pruebas

```bash
cd evalu-backend  && gradlew.bat test        # todo el backend; para una clase: gradlew.bat test --tests "*CadenaCustodiaTest"
cd evalu-frontend && npm test                # Karma en ChromeHeadless, con axe-core
```

Trabaje en este orden y ejecute las pruebas después de cada paso: 1 (dominio), 2 (caso de uso), 3 (persistencia), 4 (API), 5 (cliente). No avance si hay una prueba en rojo.

## 7. Lista de verificación y errores frecuentes

- [ ] Las pruebas existentes siguen pasando, en especial `EventosDeEjemploIntegrationTest` (los 15 eventos). No las cambie para que pasen.
- [ ] El dominio no importa nada de Spring, JPA ni de `infrastructure`.
- [ ] La cédula no aparece en ningún mensaje de error, `toString()` ni registro nuevo. Mantenga `@ToString(exclude = ...)` si agrega campos a `EventoCustodiaJpa`.
- [ ] La respuesta enmascara la cédula para `INSPECTOR` en los dos eventos.
- [ ] Los dos precintos se bloquean en orden de serial.
- [ ] Un reenvío del mismo reemplazo no crea eventos nuevos y responde 200 con `duplicado: true`.
- [ ] El formulario conserva `serial_nuevo` ante una falla de red y lo borra tras un éxito, igual que la cédula.
- [ ] Anotó en `DECISIONES.md` cualquier cambio respecto del diseño propuesto en la sección 0.

Errores frecuentes: usar el mismo `id_evento` para los dos eventos (viola `UNIQUE(id_evento)`); bloquear en el orden recibido en lugar del orden de serial (interbloqueo); validar solo la cadena del precinto que sale; olvidar actualizar `estado()` y mostrar `RETIRADO` en el precinto nuevo; calcular la máscara de la cédula en el cliente (la decide el servidor).
