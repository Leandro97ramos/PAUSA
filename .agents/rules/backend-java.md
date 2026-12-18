\---

trigger: glob

globs: \["backend/\*\*"]

description: Convenciones técnicas de Java 21, Spring Boot 3, Arquitectura Hexagonal, JPA, Flyway y PostgreSQL para el backend de PAUSA.

\---



\# Reglas de Desarrollo Backend — Java 21 \& Spring Boot 3



\### 2.1. Estructura de Paquetes por Módulo (Hexagonal)

Cada módulo (`configuracion`, `inventario`, `ventas`, `tesoreria`, `turnos`, `contactos`, `reportes`, `seguridad`) sigue esta jerarquía bajo `com.pausa.api.<modulo>`:

\* `domain/model`: Entidades puras de negocio y Value Objects (Java puro, sin anotaciones de Spring ni JPA).

\* `domain/exception`: Excepciones de dominio (ej. `InsufficientFundsException`).

\* `domain/port/in`: Interfaces de casos de uso (`\*UseCase`) y comandos/queries.

\* `domain/port/out`: Puertos de salida (`\*RepositoryPort`, `TreasuryPort`, `ShiftPort`, `ConfigPort`).

\* `application/service`: Implementación de `\*UseCase` (anotadas con `@Service` y `@Transactional`).

\* `infrastructure/adapter/in/web`: `@RestController`, Request/Response DTOs (`public record`) y Mappers.

\* `infrastructure/adapter/out/persistence`: `@Entity` JPA, `JpaRepository`, `\*PersistenceAdapter` y EntityMappers.

\* `infrastructure/adapter/out/external`: Adaptadores externos (ej. `GoogleSheetsSyncAdapter`).



\### 2.2. Reglas de Capas, DTOs y Precisión

\* `domain` no puede importar `org.springframework.\*` ni `jakarta.persistence.\*`.

\* La comunicación entre módulos se hace siempre mediante puertos de salida (`ShiftPort`, `TreasuryPort`, `ConfigPort`), nunca inyectando un `JpaRepository` de otro módulo.

\* Usar `public record` de Java 21 para todos los DTOs con Jakarta Validation (`@NotNull`, `@Positive`, `@NotBlank`). Nunca exponer `@Entity` ni entidades de dominio en la respuesta HTTP.

\* Usar `BigDecimal` para precios, costos, porcentajes, descuentos y stock; aplicar `RoundingMode` explícito en reglas de redondeo (decena, cincuentena, centena).



\### 2.3. Persistencia, Seguridad y Testing

\* Entidades JPA con `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)` mapeado a `Long`, y `@Version private Long version` en `ProductEntity`.

\* Descuento de stock en POS mediante `@Modifying @Query` atómica.

\* `SaleDetailEntity` guarda `costoUnitarioHistorico` al confirmar venta; los reportes en `AnalyticsRepositoryAdapter` usan `@Query(nativeQuery = true)` de solo lectura.

\* Flyway con `spring.jpa.hibernate.ddl-auto=validate` y migraciones inmutables `V{N}\_\_{nombre\_corto}.sql`.

\* Resolver `user\_id` y `company\_id` (default `1L`) desde el JWT en `SecurityContextHolder`. `AuthInterceptor` rechaza con `HTTP 403` operaciones de POS y movimientos rápidos si no hay turno `'ABIERTO'`.

\* `@RestControllerAdvice` global devolviendo `ApiError(timestamp, status, code, message, details)` con códigos `400/422`, `403` y `409`.

\* Unit tests obligatorios (JUnit 5 + Mockito) en `domain` y `application` para cálculo de listas/redondeo, pagos combinados, crédito disponible en fiados, contra-asientos y conciliación `F10`. Verificar con `./mvnw test` o `./gradlew test` antes de cerrar cada historia.



