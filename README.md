# spring-core

Common building blocks for Spring Boot 4 REST APIs, so every service answers the same way:

- **`ApiResponse<T>`**: one JSON envelope for success and error responses, documented for Swagger.
  `data` is one object, or an array for lists; paginated lists also carry `pagination` beside `data`.
- **Cursor pagination**: `SearchParams`, `QueryableApiResponse` and jOOQ helpers for fast
  "next / previous page" lists.
- **Exceptions**: `ApiException` and ready-made subclasses, plus a `GlobalExceptionHandler` you
  extend once per service.

```json
{
  "timestamp": "2026-06-16T19:30:00Z",
  "status": 404,
  "success": false,
  "message": "Operator not found",
  "error": "NOT_FOUND",
  "errors": {},
  "data": null,
  "path": "/api/v1/operators/42"
}
```

## Requirements

| | Version |
|---|---|
| Java | 26 |
| Spring Boot | 4.2.x, Spring MVC (servlet) |
| Optional | springdoc-openapi 3 (Swagger), jOOQ (cursor helpers), spring-id-mask (masked cursors) |

## Installation

Published to GitHub Packages, like the other McharoLabs libraries (see `spring-id-mask` for the
`~/.m2/settings.xml` token setup).

```xml
<repositories>
    <repository>
        <id>github</id>
        <url>https://maven.pkg.github.com/mcharolabs/spring-core</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.mcharolabs</groupId>
    <artifactId>spring-core</artifactId>
    <version>0.1.0</version>
</dependency>
```

## Packages

| Package | What is in it |
|---|---|
| `com.mcharolabs.core.response` | `ApiResponse` |
| `com.mcharolabs.core.pagination` | `SearchParams`, `Direction`, `Pagination`, `GetMultipleDto`, `QueryableApiResponse`, `QueryableApiResponseFactory` |
| `com.mcharolabs.core.pagination.jooq` | `CursorQueries` (`buildFilterCondition`, `buildCursorOrder`) |
| `com.mcharolabs.core.exception` | `ApiException` and its subclasses |
| `com.mcharolabs.core.web` | `GlobalExceptionHandler` |
| `com.mcharolabs.core.openapi` | `@ResponseWrapper` for Swagger |

## 1. Error handling

Extend the handler once in each service:

```java
@RestControllerAdvice
public class ServiceSpecificExceptionHandler extends GlobalExceptionHandler {
    // add more @ExceptionHandler methods if needed, and build responses with respond(...)
}
```

Then throw from anywhere:

```java
throw new ResourceNotFoundException("Operator not found");
throw new ConflictException("Username taken", Map.of("username", "already exists"));
throw new ExternalServiceException("payment-gateway", "Payment could not be processed", e);
```

| Exception | Status |
|---|---|
| `BadRequestException`, `BadCredentialsException` | 400 |
| `UnauthorizedException`, `AuthenticationException` | 401 |
| `ForbiddenException`, `ResourceAccessDeniedException`, `AccountExpiredException`, `CredentialsExpiredException`, `DisabledException` | 403 |
| `ResourceNotFoundException` | 404 |
| `NotAcceptableException` | 406 |
| `RequestTimeoutException` | 408 |
| `ConflictException`, `IllegalFlowStateException` | 409 |
| `GoneException` | 410 |
| `PreconditionFailedException` | 412 |
| `PayloadTooLargeException` | 413 |
| `UnsupportedMediaTypeException` | 415 |
| `UnprocessableEntityException` | 422 |
| `TooManyRequestsException`, `LockedException` | 429 |
| `InternalServerErrorException`, `DatabaseException` | 500 |
| `UnsupportedFlowOperationException` | 501 |
| `ExternalServiceException` | 502 |
| `ServiceUnavailableException`, `RemoteServiceUnavailableException` | 503 |
| `GatewayTimeoutException`, `ExternalServiceTimeoutException` | 504 |

Every one takes `(message)`, `(message, errors)` and `(message, cause)`. `errors` is a
`Map<String, ?>`, so `Map<String, Object>` from older code works; values are sent as text.

For anything else, extend `ApiException` with your own status.

The handler also answers, without any code from you:

| Thrown | Answer |
|---|---|
| `@Valid` body, `@Min`/`@Max` on parameters, `ConstraintViolationException` | 400, `errors` per field |
| Spring MVC errors: bad JSON, missing or wrong parameters, unknown URL, wrong method, media type | their usual status |
| `DataIntegrityViolationException`, jOOQ `IntegrityConstraintViolationException` | 409 |
| `OptimisticLockingFailureException` | 409 |
| Database down or timed out (`DataAccessResourceFailureException`, `TransientDataAccessException`) | 503 |
| Any other `DataAccessException`, jOOQ `DataAccessException` | 500 |
| `RestClient` / `RestTemplate` error response (`RestClientResponseException`) | 502, with `errors.upstreamStatus` |
| `RestClient` I/O failure (`ResourceAccessException`) | 504 on timeout, 503 otherwise |
| `TimeoutException` | 504 |
| `InterruptedException` | 500, and the thread's interrupt flag is restored |
| `ExecutionException`, `CompletionException` | answered as their cause |
| Spring Security `AuthenticationException` / `AccessDeniedException` | 401 / 403 |
| spring-id-mask `InvalidMaskedIdException` | 400 with the `@UnMask` message |
| Exceptions with `@ResponseStatus` | that status |
| Anything else | 500 "An unexpected error occurred" |

Database and unexpected errors are logged in full but their messages are never sent to the client,
so SQL and table names do not leak.

## 2. Responses and Swagger

```java
@GetMapping("/clients/{id}")
@ResponseWrapper(model = ClientResponse.class)
public ResponseEntity<ApiResponse<ClientResponse>> get(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.ok(clientService.get(id), "Client retrieved successfully"));
}
```

`ApiResponse.ok(data, message)` and `ApiResponse.created(data, message)` take the path from the
current request; `ApiResponse.ok(data, message, request.getRequestURI())` works too.

With springdoc on the classpath, `@ResponseWrapper` documents the `200` response as the envelope
with `data` of the model: `isArray = true` for a list, and `paginated = true` for a list with
`pagination` beside `data`.

## 3. Cursor pagination

The DTO returns its id as the cursor:

```java
public record OperatorDto(@Mask Long operatorId, String username, Status status) implements GetMultipleDto {
    @Override
    public Long getItemId() {
        return operatorId;
    }
}
```

The repository uses the jOOQ helpers and fetches one extra row:

```java
import static com.mcharolabs.core.pagination.jooq.CursorQueries.*;

public List<OperatorProjection> selectOperators(SearchParams params) {
    List<Field<String>> searchFields = List.of(OPERATORS.USERNAME, OPERATORS.MSISDN, OPERATORS.EMAIL);

    return dsl.select(OPERATORS.OPERATOR_ID, OPERATORS.USERNAME, OPERATORS.STATUS)
            .from(OPERATORS)
            .where(buildFilterCondition(params, OPERATORS.OPERATOR_ID, searchFields, OPERATORS.STATUS))
            .orderBy(buildCursorOrder(params, OPERATORS.OPERATOR_ID))
            .limit(params.fetchSize())                       // limit + 1
            .fetchInto(OperatorProjection.class);
}
```

The service turns the rows into a page (a `QueryableApiResponse`: items and pagination):

```java
return QueryableApiResponseFactory.createApiResponse(mapper.toDtos(rows), params);
```

And the controller:

```java
@GetMapping
@ResponseWrapper(model = OperatorDto.class, paginated = true)
public ResponseEntity<ApiResponse<List<OperatorDto>>> list(
        @RequestParam(defaultValue = "") String query,
        @RequestParam(defaultValue = "20") @Min(1) @Max(500) Long limit,
        @RequestParam(required = false) @UnMask(message = "Invalid cursor") Long cursor,
        @RequestParam(defaultValue = "NEXT") Direction direction,
        @RequestParam(defaultValue = "ACTIVE") Status status) {

    SearchParams params = SearchParams.builder()
            .query(query).limit(limit).cursor(cursor).direction(direction).status(status)
            .build();
    return ResponseEntity.ok(ApiResponse.paged(operatorService.list(params), "Operators retrieved successfully"));
}
```

`ApiResponse.paged(...)` puts the items in `data` and the pagination beside it:

```json
{
  "timestamp": "2026-06-16T19:30:00Z",
  "status": 200,
  "success": true,
  "message": "Operators retrieved successfully",
  "error": null,
  "errors": {},
  "data": [ { "operatorId": "MA1OJXj2...", "username": "ada" } ],
  "pagination": { "hasNext": true, "hasPrevious": true, "nextCursor": "Xk9v...", "previousCursor": "Q2mz..." },
  "path": "/api/v1/operators"
}
```

`pagination` is left out of every response that is not a paginated list.

The client passes `nextCursor` with `direction=NEXT`, or `previousCursor` with `direction=PREVIOUS`.
When the application uses spring-id-mask the cursors are masked like the ids; without it they are
plain numbers.

## Build

```bash
./mvnw clean verify
```

Releasing works the same as the other McharoLabs libraries: see [DEPLOY.md](DEPLOY.md) and
[PUBLISH_MAVEN_CENTRAL.md](PUBLISH_MAVEN_CENTRAL.md).
