# Arquitectura del backend (hexagonal)

Documento de contexto para quien implemente el código. El esqueleto ya está creado y compila: **no crear ni reorganizar capas, solo agregar features dentro de ellas.**

## Stack ya configurado

- Java 21, Spring Boot 4.2, Gradle (`gradlew.bat build` / `./gradlew build`).
- Spring MVC síncrono (no WebFlux), Spring Data JPA, Jakarta Validation, Lombok, JUnit 5.
- H2 en memoria con modo PostgreSQL (`application.yaml`), esquema generado por Hibernate (`ddl-auto: create-drop`). Consola en `/h2-console`, JDBC URL `jdbc:h2:mem:evalu`, usuario `sa`, sin contraseña.
- CORS habilitado para `http://localhost:4200` en `/api/**` (propiedad `app.cors.allowed-origins`).
- Paquete raíz: `com.evalu.tecnica`. Prefijo de la API: `/api/v1`.
- Dependencias ya incluidas: no agregar más salvo necesidad real del requerimiento.

## Estructura

```text
src/main/java/com/evalu/tecnica/
├── TecnicaApplication.java
├── application/config/                    # Raíz de composición (ApplicationConfig, WebConfig)
├── domain/
│   ├── model/<feature>/                   # Entidades, value objects (vob/), criterios, resultados
│   ├── gateway/                           # Interfaces de salida (puertos) + GatewayException
│   └── usecase/
│       ├── DomainException.java           # Base de excepciones de negocio
│       └── <feature>/                     # *UseCase y <feature>/exceptions/
└── infrastructure/
    ├── adapter/postgres/
    │   ├── entity/                        # Entidades JPA (*Jpa)
    │   ├── repository/                    # Interfaces Spring Data
    │   ├── mapper/                        # Mappers Jpa <-> dominio
    │   └── <feature>/                     # *PostgreSQLRepository (+ exceptions/)
    └── entrypoints/rest/
        ├── handler/                       # GlobalExceptionHandler + response/ErrorResponseDTO
        └── <feature>/                     # *Controller, request/, response/, mapper/
src/test/java/com/evalu/tecnica/           # Misma estructura de paquetes que main
```

Los paquetes vacíos tienen `package-info.java`. Los subpaquetes `<feature>` se crean al implementar.

## Regla de dependencias

```text
entrypoints (controller) -> usecase -> gateway (interfaz) <- adapter (implementa)
                              ^
                 application/config crea los beans
```

1. El dominio no importa nada de `infrastructure`, ni Spring, ni JPA, ni DTOs.
2. Los controllers invocan casos de uso, nunca repositorios Spring Data.
3. Los adaptadores implementan los gateways del dominio y devuelven tipos de dominio (nunca entidades JPA).
4. `application/config` solo arma beans. Sin reglas de negocio.

## Reglas por capa

### Dominio

- **Modelo**: clases inmutables en `domain/model/<feature>/`. Lombok permitido: `@Getter`, `@Builder`, `@Value`. **Nunca `@Data`.** Records permitidos.
- **Sufijos de nombres**: `{Nombre}Detail`, `{Nombre}Summary`, `{Nombre}Item` para modelos compuestos o proyecciones; `{Nombre}Criteria` para entradas de búsqueda; `{Nombre}Result` para salidas de búsqueda. No inventar otros (por ejemplo `*Entry`).
- **Gateway**: interfaz `{Nombre}RepositoryGateway` en `domain/gateway/`. Usa `Optional<T>` cuando la ausencia es parte del contrato; no devuelve `null`.
- **Caso de uso**: clase concreta `{Accion}{Nombre}UseCase` en `domain/usecase/<feature>/`, **sin anotaciones de Spring**, dependencias `private final` por constructor (`@RequiredArgsConstructor`), un método público `execute(...)`.
- **Excepciones de negocio**: extienden `DomainException`, viven en `domain/usecase/<feature>/exceptions/`, nombre `{Nombre}NotFoundException`, `{Nombre}ExistException`, etc.

### Adaptador de persistencia (`infrastructure/adapter/postgres`)

- Entidad JPA: `{Nombre}Jpa` en `entity/` (`@Entity`, `@Table`, `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder`).
- Repositorio Spring Data: `{Nombre}Repository extends JpaRepository<{Nombre}Jpa, Long>` en `repository/`.
- Mapper: `{Nombre}Mapper` en `mapper/`, `@Component`, clase manual con `toDomain(...)` y `toJpa(...)` (sin MapStruct).
- Implementación del gateway: `{Nombre}PostgreSQLRepository` en `postgres/<feature>/`, `@Component`, `@RequiredArgsConstructor`. Captura `RuntimeException` y lanza una excepción propia que extiende `GatewayException` (`{Nombre}RepositoryException`, en `postgres/<feature>/exceptions/`). `@Transactional` solo en escrituras.
- Consultas con métodos derivados de Spring Data o `@Query` parametrizado. Nunca concatenar valores en SQL.

### Entrypoints REST (`infrastructure/entrypoints/rest/<feature>`)

- Controller: `{Nombre}Controller`, `@RestController`, `@RequestMapping("/api/v1/<recurso>")`, `@RequiredArgsConstructor`, `@Validated`. Inyecta casos de uso y mapper por constructor (no `@Autowired` en campos).
- El controller solo: parsea la entrada, llama al caso de uso, delega el mapeo al mapper y devuelve el `ResponseEntity`. Sin lógica de negocio.
- Antes de crear un controller nuevo, verificar que no exista uno con el mismo `@RequestMapping` base.
- DTOs en `request/` y `response/`: `{Accion}{Nombre}RqDTO` y `{Nombre}RsDTO`, con `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder`. Validaciones Jakarta con `message` en español (`@NotBlank`, `@Size`, `@Min`...) y `@Valid` en el `@RequestBody`.
- Mapper REST: `{Nombre}RestMapper`, `@Component`, en `<feature>/mapper/`, con `toXxxResponse(...)` y `toDomain(...)`.
- No exponer entidades JPA en contratos.
- Códigos HTTP: `200` consulta/actualización, `201` creación, `204` eliminación sin cuerpo, `400` validación/negocio, `404` no encontrado, `409` conflicto.

### Manejo de errores

`GlobalExceptionHandler` (`@RestControllerAdvice`) ya existe y devuelve `ErrorResponseDTO {timestamp, status, error, errors[]}`:

| Excepción | HTTP |
|---|---|
| `DomainException` y subclases sin handler propio | 400 |
| `MethodArgumentNotValidException`, `ConstraintViolationException`, JSON ilegible, tipo de parámetro inválido | 400 |
| `GatewayException` | 500 con mensaje genérico |
| `Exception` | 500 con mensaje genérico |

Para 404 o 409, agregar un `@ExceptionHandler` por excepción concreta (por ejemplo `ItemNotFoundException` → `404`) en `GlobalExceptionHandler`. No agregar handlers que no se necesiten (Spring ya responde 405 por defecto). No filtrar stack traces ni SQL en respuestas.

### Composición (`application/config`)

Cada caso de uso se declara como bean en `ApplicationConfig`:

```java
@Bean
public CreateItemUseCase createItemUseCase(ItemRepositoryGateway gateway) {
    return new CreateItemUseCase(gateway);
}
```

Los `@Component` de infraestructura (adaptadores, mappers, controllers) se detectan solos por component scan.

## Receta para agregar una feature (orden recomendado)

Ejemplo ilustrativo con una entidad `Item`; sustituir por la entidad real del requerimiento.

1. `domain/model/item/Item.java` (+ `vob/` si hay validaciones de valor).
2. `domain/gateway/ItemRepositoryGateway.java`.
3. `domain/usecase/item/{Create,Get,List,Update,Delete}ItemUseCase.java` y `exceptions/ItemNotFoundException.java`.
4. `postgres/entity/ItemJpa.java`, `postgres/repository/ItemRepository.java`, `postgres/mapper/ItemMapper.java`.
5. `postgres/item/ItemPostgreSQLRepository.java` + `postgres/item/exceptions/ItemRepositoryException.java`.
6. `rest/item/ItemController.java`, `request/CreateItemRqDTO.java`, `response/ItemRsDTO.java`, `mapper/ItemRestMapper.java`.
7. Beans en `ApplicationConfig` y handler 404 en `GlobalExceptionHandler`.
8. Pruebas (ver abajo).

## Pruebas (JUnit 5 + Mockito)

- Se ejecutan con `gradlew.bat test` (Windows) o `./gradlew test`.
- **Caso de uso**: prueba unitaria con Mockito, sin contexto Spring. Cubrir camino feliz, entrada inválida y error.
- **Controller**: `@WebMvcTest(XController.class)` + `@AutoConfigureMockMvc(addFilters = false)`, colaboradores con `@MockitoBean`, importando `GlobalExceptionHandler` con `@Import`. Cubrir camino feliz y validación (400). Plantilla ya disponible en `src/test/.../rest/GlobalExceptionHandlerTest.java` (MockMvc standalone).
- **Mapper**: prueba directa, sin Spring.
- Sin pruebas basadas en propiedades (jqwik). No agregar librerías de prueba nuevas.

## Prohibiciones

- Lombok `@Data`.
- WebFlux, `Mono`, `Flux`.
- Inyección por campo con `@Autowired`.
- Anotaciones Spring o JPA en el dominio.
- Controllers que acceden a repositorios.
- Entidades JPA en request/response.
- Reorganizar o renombrar los paquetes del esqueleto.
