# spring-core

Common building blocks for Spring Boot 4 REST APIs, so every service answers the same way:

- **`AppResponse<T>`**: one JSON envelope for success and error responses, documented for Swagger.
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
| Java | 25 or later |
| Spring Boot | 4.2.x, Spring MVC (servlet) |
| Optional | springdoc-openapi 3 (Swagger), jOOQ (cursor helpers), spring-id-mask (masked cursors), Apache POI `poi-ooxml` + jsoup (Excel uploads) |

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
    <version>0.3.0</version>
</dependency>
```

## Packages

| Package | What is in it |
|---|---|
| `tz.co.vodacom.mpesa.b2c.lib.core.response` | `AppResponse`, `BaseResponse` |
| `tz.co.vodacom.mpesa.b2c.lib.core.pagination` | `SearchParams`, `Direction`, `Pagination`, `QueryableApiResponse`, `QueryableApiResponseFactory` |
| `tz.co.vodacom.mpesa.b2c.lib.core.pagination.jooq` | `FilterConditionRepository` (`buildFilterCondition`, `buildCursorOrder`...) |
| `tz.co.vodacom.mpesa.b2c.lib.core.exception` | `ApiException` and its subclasses |
| `tz.co.vodacom.mpesa.b2c.lib.core.web` | `GlobalExceptionHandler` |
| `tz.co.vodacom.mpesa.b2c.lib.core.openapi` | `@ResponseWrapper` for Swagger |
| `tz.co.vodacom.mpesa.b2c.lib.core.file` | `FileValidator`, `FileExtractor`, `impl.ExcelFileExtractor`, `@FileColumn`, `BaseFileRow`, `FileExtractionResult` |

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
| Spring MVC errors: bad JSON, missing or wrong parameters, missing file part, upload too big, unknown URL, wrong method, media type | their usual status |
| `DateTimeParseException` | 400 "Invalid date or time: ..." |
| `NumberFormatException` | 400 "Invalid number" |
| `FileNotFoundException`, `NoSuchFileException` | 404 "File not found" |
| `DataIntegrityViolationException`, `SQLIntegrityConstraintViolationException`, jOOQ `IntegrityConstraintViolationException` | 409 |
| A `DataAccessException` that wraps one of those (Spring Data JDBC's `DbActionExecutionException`) | 409 |
| `OptimisticLockingFailureException` | 409 |
| Database down or timed out (`DataAccessResourceFailureException`, `TransientDataAccessException`) | 503 |
| Any other `DataAccessException`, jOOQ `DataAccessException` | 500 |
| `RestClient` / `RestTemplate` error response (`RestClientResponseException`) | 502, with `errors.upstreamStatus` |
| `RestClient` I/O failure (`ResourceAccessException`) | 504 on timeout, 503 otherwise |
| `TimeoutException`, Java `HttpClient`'s `HttpTimeoutException` | 504 |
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
public ResponseEntity<AppResponse<ClientResponse>> get(@PathVariable Long id) {
    return ResponseEntity.ok(AppResponse.ok(clientService.get(id), "Client retrieved successfully"));
}

// 2. A plain list, such as options for a select: "data": [{"id": "...", "name": "..."}]
@GetMapping("/clients/minimal")
@ResponseWrapper(model = ClientResponse.class, isArray = true)
public ResponseEntity<AppResponse<List<ClientResponse>>> minimal() {
    return ResponseEntity.ok(AppResponse.ok(clientService.minimal(), "Clients retrieved successfully"));
}

// 3. A cursor page: "data": [...] and "pagination": {...} beside it (see section 3)
@GetMapping("/clients")
@ResponseWrapper(model = ClientResponse.class, paginated = true)
public ResponseEntity<AppResponse<List<ClientResponse>>> list(SearchParams params) {
    return ResponseEntity.ok(AppResponse.paged(clientService.list(params), "Clients retrieved successfully"));
}
```

Only the paginated shape has a `pagination` field.

`AppResponse.ok(data, message)` and `AppResponse.created(data, message)` take the path from the
current request; `AppResponse.ok(data, message, request.getRequestURI())` works too.

With springdoc on the classpath, `@ResponseWrapper` documents the `200` response as the envelope
with `data` of the model: an object by default, an array with `isArray = true`, and an array
with `pagination` beside it with `paginated = true`.

**No API documentation in prod.** When the `prod` profile is active, spring-core switches off springdoc's
document (`springdoc.api-docs.enabled`), Swagger UI (`springdoc.swagger-ui.enabled`) and Scalar
(`scalar.enabled`), so a service never has to remember it. It runs before the application starts and wins
over YAML, environment variables and command-line flags, so prod can't turn them back on by mistake.
Other profiles are left alone. The code is `openapi/ProdApiDocsGuard`, registered in
`META-INF/spring.factories`.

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
public ResponseEntity<AppResponse<List<OperatorResponse>>> list(
        @RequestParam(defaultValue = "") String query,
        @RequestParam(defaultValue = "20") @Min(1) @Max(500) Long limit,
        @RequestParam(required = false) @UnMask(message = "Invalid cursor") Long cursor,
        @RequestParam(defaultValue = "NEXT") Direction direction,
        @RequestParam(defaultValue = "ACTIVE") Status status) {

    SearchParams params = SearchParams.builder()
            .query(query).limit(limit).cursor(cursor).direction(direction).status(status)
            .build();
    return ResponseEntity.ok(AppResponse.paged(operatorService.list(params), "Operators retrieved successfully"));
}
```

`AppResponse.paged(...)` puts the items in `data` and the pagination beside it:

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

## 4. Excel uploads

Validate an uploaded `.xlsx` and read its rows into DTOs. You write two small classes per kind of file:
the row DTO and its extractor.

**Step by step:** [FILE_EXTRACTION.md](FILE_EXTRACTION.md) follows one upload from the controller to
the saved rows: every class, every annotation (`@FileColumn`, `@NotBlank`, `@Size`, `@Pattern`, ...)
and every check, in the order they run.

### The parts

| Type | What it is |
|---|---|
| `FileValidator` | Interface: `validate(file)` checks the file only (size, real `.xlsx`, headers, row count). |
| `FileExtractor<T>` | Interface, extends `FileValidator`: `extract(file)` now, `extractInBackground(file)` on another thread, `headers()`. |
| `impl.ExcelFileExtractor<T>` | The implementation. Extend it once per file type. |
| `BaseFileRow` | Base of every row DTO; gives each row its `rowNumber`, as Excel numbers it. |
| `@FileColumn("header")` | Binds a field to a column by its header. `required = false` makes the column optional. |
| `FileExtractionResult<T>` | `rows()` (the valid ones), `errors()`, `invalidRows()`, `orThrow()`. |
| `RowErrors` | Passed to `validateRow` so you can add your own rules. |

### 1. The row DTO: columns and their rules

```java
@Getter @Setter @NoArgsConstructor
public class BankFileRow extends BaseFileRow {

    @FileColumn("bank_name")                         // header must be in the file
    @NotBlank(message = "bank name can not be blank")
    private String bankName;

    @FileColumn("bank_code")
    @Pattern(regexp = "^\\d+$", message = "bank code must be numeric")
    private String bankCode;

    @FileColumn(value = "branch", required = false)  // optional column: the field stays null if it is left out
    private String branch;
}
```

- **Headers** match ignoring case, spaces, and `-`/`_` differences: `Bank Name` = `bank_name`. Column order doesn't matter, and unknown extra columns are ignored.
- **`required`** concerns the header only. Rules on the value are Bean Validation annotations (`@NotBlank`, `@Size`, `@Pattern`, `@Min`, ...), as on a request DTO.
- **Field types:** `String`, `Integer`, `Long`, `BigDecimal`, `Double`, `Boolean` (yes/no, true/false, 1/0), `LocalDate`, `LocalDateTime` and enums (matched by name, ignoring case). Use wrappers (`Long`), not primitives.
- **Text is cleaned:** numbers keep every digit (`255712345678`, not `2.55E+11`); formulas give their value; HTML tags and control characters are removed; blank becomes `null`.

### 2. The extractor

```java
@Component
public class BankFileExtractor extends ExcelFileExtractor<BankFileRow> {

    public BankFileExtractor() {
        super(BankFileRow.class);
    }

    @Override                                        // optional: tidy values before they are validated
    protected void normalizeRow(BankFileRow row) {
        row.setBankName(row.getBankName().toUpperCase());
    }

    @Override                                        // optional: rules Bean Validation can't express
    protected void validateRow(BankFileRow row, RowErrors errors) {
        if (row.getBankCode().startsWith("0")) {
            errors.reject("bank_code", "must not start with 0");
        }
    }
}
```

The limits, the background pool and the validator are injected by Spring; there is nothing else to wire.

Each data row goes through these steps, and stops at the first one that finds an error:

1. **Blank row?** Skipped, not counted.
2. **Read and convert** every `@FileColumn` cell to its field's type (`"ten"` in a `BigDecimal` → `must be a number`).
3. **`normalizeRow(row)`**: your tidying, e.g. `0712345678` → `255712345678`, so the rules see the final value.
4. **Bean Validation** (`@NotBlank`, `@Pattern`, ...): every broken rule of the row is listed, not just the first.
5. **`validateRow(row, errors)`**: your own rules; `errors.reject("amount", "must be at least 100")`.

A row with errors goes to `errors()`; the others to `rows()`.

### 3. Use it

**On demand** (small files, the request waits):

```java
public void createBanksInBulk(MultipartFile file) {
    bankFileExtractor.extract(file).orThrow()       // all or nothing: 422 listing every bad row
            .forEach(this::createOrUpdate);
}
```

If you'd rather keep the good rows and report the bad ones yourself, use `result.rows()` and
`result.errors()` instead of `orThrow()`.

**In the background** (big files: check quickly, answer the user, do the work after). A payment batch:

```java
@PostMapping("/batches/multi-item-batch")
Map<String, String> createMultiItemBatch(@CurrentUser PublicUser user, @RequestPart("file") MultipartFile file,
                                         @RequestParam(value = "custom_batch_number", required = false) String number) {
    bankPaymentService.verifyUniqueCustomBatchNumber(user, number);
    String conversationId = conversationService.createConversation();

    bankPaymentFileExtractor.extractInBackground(file)        // 1. checked now: wrong file = 400/413/415 here
            .thenAccept(result -> {                           // 3. later, on the file pool
                if (result.hasErrors()) {
                    conversationService.fail(conversationId, result.errors());    // the portal shows each bad row
                } else {
                    bankPaymentService.createMultiItemBatch(user, result.rows(), number);
                    conversationService.succeed(conversationId);
                }
            })
            .exceptionally(error -> {                         // anything that went wrong after the answer
                conversationService.fail(conversationId, error);
                return null;
            });

    return Map.of("conversationId", conversationId);          // 2. the user gets this straight away
}
```

(`fail` and `succeed` stand for however the service records the outcome; app-service writes it on the
conversation the portal follows over SSE.)

- **The upload is copied first,** to a temp file readable only by the service's user, because Spring deletes it when the request ends. The copy is deleted when reading finishes.
- **No request or user on that thread:** take what you need (the user, the organization) before the call, as `user` above. The log context (MDC: trace id...) is carried over, so its log lines still match the request.
- **`thenAccept` runs on the file pool.** If the work after reading is long (thousands of rows saved, calls to IPG), hand it to your own pool with `thenAcceptAsync(work, yourExecutor)`.
- **Not durable:** if the service stops while a file is being read, that file is lost and the user must upload again, as before. For a guarantee, put the job on RabbitMQ instead.
- **`extract(Path)` and `extractInBackground(Path)`** read a file already on disk; that file is yours to delete.

**Just checking** a file without reading the rows: `bankFileExtractor.validate(file)`.

**The template's headers,** in field order: `bankFileExtractor.headers()`.

### What the client gets

| Problem | Status | Message |
|---|---|---|
| no file, or empty | 400 | `Upload a file` |
| bigger than `b2c.file.max-size` | 413 | `The file is bigger than 4 MB` |
| name not `.xlsx` | 415 | `Only Excel (.xlsx) files are accepted` |
| renamed or damaged file | 415 | `The file is not a valid Excel (.xlsx) file` |
| macro-enabled workbook | 415 | `Files with macros are not accepted` |
| required headers missing | 400 | `The file is missing columns: bank_name, bank_code`; `errors` lists each one |
| no data rows, or more than `b2c.file.max-rows` | 400 | `The file has no rows` / `The file has more than 50000 rows` |
| bad values (`orThrow()`) | 422 | `2 of 40 rows are invalid`; `errors`: `{"row 3, bank_code": "bank code must be numeric"}` |
| background queue full | 503 | `Too many files are being processed; try again in a moment` |

### Settings

`b2c.file.*`, shared in `libs/b2c-config` (`classpath:b2c-config/file/file.yml`):

| Property | Default | |
|---|---|---|
| `max-size` | `10MB` (`4MB` in b2c-config) | Keep `spring.servlet.multipart.max-file-size` at least this big. |
| `max-rows` | `50000` | Data rows, the header not counted. |
| `max-errors` | `100` | Errors kept in a result; later bad rows are only counted. |
| `background.threads` | `4` | Files read at the same time. |
| `background.queue-capacity` | `50` | Files waiting; past this, 503. |

To use your own pool, declare an `Executor` bean named `fileExtractionExecutor`.

### Dependencies

The upload classes need Apache POI and jsoup, which spring-core does not bring along, so a service
without uploads (the gateway) doesn't carry them. A service that reads files adds:

```xml
<dependency>
    <groupId>org.apache.poi</groupId>
    <artifactId>poi-ooxml</artifactId>
</dependency>
<dependency>
    <groupId>org.jsoup</groupId>
    <artifactId>jsoup</artifactId>
</dependency>
```

The versions come from the parent pom.

## Build

```bash
./mvnw clean verify
```

Releasing works the same as the other McharoLabs libraries: see [DEPLOY.md](DEPLOY.md) and
[PUBLISH_MAVEN_CENTRAL.md](PUBLISH_MAVEN_CENTRAL.md).
