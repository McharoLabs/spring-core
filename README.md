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
    <version>0.2.0</version>
</dependency>
```

## Packages

| Package | What is in it |
|---|---|
| `com.mcharolabs.core.response` | `ApiResponse`, `BaseResponse` |
| `com.mcharolabs.core.pagination` | `SearchParams`, `Direction`, `Pagination`, `QueryableApiResponse`, `QueryableApiResponseFactory` |
| `com.mcharolabs.core.pagination.jooq` | `FilterConditionRepository` (`buildFilterCondition`, `buildCursorOrder`...) |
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

`data` comes in three shapes, all with the same DTO:

```java
// 1. One object: "data": {"id": "...", "name": "..."}
@GetMapping("/clients/{id}")
@ResponseWrapper(model = ClientResponse.class)
public ResponseEntity<ApiResponse<ClientResponse>> get(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.ok(clientService.get(id), "Client retrieved successfully"));
}

// 2. A plain list, such as options for a select: "data": [{"id": "...", "name": "..."}]
@GetMapping("/clients/minimal")
@ResponseWrapper(model = ClientResponse.class, isArray = true)
public ResponseEntity<ApiResponse<List<ClientResponse>>> minimal() {
    return ResponseEntity.ok(ApiResponse.ok(clientService.minimal(), "Clients retrieved successfully"));
}

// 3. A cursor page: "data": [...] and "pagination": {...} beside it (see section 3)
@GetMapping("/clients")
@ResponseWrapper(model = ClientResponse.class, paginated = true)
public ResponseEntity<ApiResponse<List<ClientResponse>>> list(SearchParams params) {
    return ResponseEntity.ok(ApiResponse.paged(clientService.list(params), "Clients retrieved successfully"));
}
```

Only the paginated shape has a `pagination` field.

`ApiResponse.ok(data, message)` and `ApiResponse.created(data, message)` take the path from the
current request; `ApiResponse.ok(data, message, request.getRequestURI())` works too.

With springdoc on the classpath, `@ResponseWrapper` documents the `200` response as the envelope
with `data` of the model: an object by default, an array with `isArray = true`, and an array
with `pagination` beside it with `paginated = true`.

## 3. Cursor pagination

One DTO per entity serves both a single object and lists. Extend `BaseResponse`, which holds
`id` and the optional `createdAt`, `updatedAt` and `createdBy` (left out of the JSON when null):

```java
@Getter @Setter @NoArgsConstructor @SuperBuilder
public class OperatorResponse extends BaseResponse {
    private String username;
    private String msisdn;
    private Status status;
}
```

Whatever the id column is called (`operator_id`, `user_id`...), it goes into `id`, which is also
the cursor. The id is masked when the application uses spring-id-mask.

The repository implements `FilterConditionRepository`, aliases its id column to `id` and fetches
one extra row:

```java
@Repository
class OperatorRepositoryImpl implements OperatorRepository, FilterConditionRepository {

    public List<OperatorResponse> selectOperators(SearchParams params) {
        var searchFields = List.of(OPERATORS.USERNAME, OPERATORS.FIRSTNAME, OPERATORS.LASTNAME, OPERATORS.EMAIL);

        return dsl.select(OPERATORS.OPERATOR_ID.as("id"), OPERATORS.USERNAME, OPERATORS.MSISDN,
                        OPERATORS.STATUS, OPERATORS.CREATED_AT)
                .from(OPERATORS)
                .where(buildFilterConditionWithMsisdn(params, OPERATORS.OPERATOR_ID, searchFields,
                        OPERATORS.STATUS, OPERATORS.MSISDN))
                .orderBy(buildCursorOrder(params, OPERATORS.OPERATOR_ID))
                .limit(params.fetchSize())                       // limit + 1
                .fetchInto(OperatorResponse.class);
    }
}
```

| Method | What it adds |
|---|---|
| `buildFilterCondition(params, idField, queryFields, statusField)` | text query, cursor and status, combined with AND (`statusField` may be null, or use the 3-argument version) |
| `buildFilterConditionWithMsisdn(..., msisdnField)` | the same, and a phone number query also matches the msisdn on its last 6 digits, so `0754123456` and `255754123456` both find it |
| `buildQueryCondition` | case-insensitive "contains" on any of the fields |
| `buildCursorCondition` | `id > cursor` for `NEXT`, `id < cursor` for `PREVIOUS` |
| `buildCursorOrder` | `id asc` for `NEXT`, `id desc` for `PREVIOUS` |
| `buildStatusCondition` | `status = ?`, converted to the column's type, so any status enum works |

The service turns the rows into a page (a `QueryableApiResponse`: items and pagination):

```java
return QueryableApiResponseFactory.createApiResponse(operatorRepository.selectOperators(params), params);
```

And the controller:

```java
@GetMapping
@ResponseWrapper(model = OperatorResponse.class, paginated = true)
public ResponseEntity<ApiResponse<List<OperatorResponse>>> list(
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
  "data": [ { "id": "MA1OJXj2...", "createdAt": "2026-06-16T19:30:00Z", "username": "ada", "msisdn": "255754123456", "status": "ACTIVE" } ],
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
