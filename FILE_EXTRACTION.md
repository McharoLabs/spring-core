# How a file upload is read, step by step

This guide follows one upload from the moment the user sends it to the moment the rows are saved. It
names every class and annotation involved, and says what each one does. The example throughout is
app-service's **bank payment batch** (`POST /bank/payments/batches/multi-item-batch`). Banks
(`POST /banks/bulk`) work the same way, only without the background part.

The classes:

| Where | Class | Role |
|---|---|---|
| spring-core | `FileValidator` | Interface: "can this file be read?" |
| spring-core | `FileExtractor<T>` | Interface: "read the rows into `T` objects". Extends `FileValidator`. |
| spring-core | `impl/ExcelFileExtractor<T>` | The code that does both. Every extractor extends it. |
| spring-core | `impl/Column` | One `@FileColumn` field: its header, whether it's required, the Java field. |
| spring-core | `impl/CellValues` | Reads a cell as clean text and converts text to a field's type. |
| spring-core | `dto/BaseFileRow` | Parent of every row DTO: holds `rowNumber`. |
| spring-core | `annotation/@FileColumn` | Ties a field to a column header. |
| spring-core | `dto/RowErrors`, `dto/FileRowError`, `dto/FileExtractionResult<T>` | What was wrong, and what was read. |
| spring-core | `config/FileProperties`, `config/FileAutoConfiguration` | The limits, and the background thread pool. |
| app-service | `BankPaymentFileRow` | The `T`: one row of the bank payment file. |
| app-service | `BankPaymentFileExtractor` | `ExcelFileExtractor<BankPaymentFileRow>`, plus phone number tidying. |
| app-service | `BankPaymentFileServiceImpl` | Calls the extractor, then saves the batch. |

---

## Part 0: what happens once, when the service starts

Before any upload, Spring builds the beans, and the extractor is prepared.

### 0.1 `FileAutoConfiguration` is switched on

spring-core lists `FileAutoConfiguration` in
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, so Spring Boot
loads it in every service that uses spring-core. But it is marked
`@ConditionalOnClass(name = "org.apache.poi.xssf.usermodel.XSSFWorkbook")`. That means it only turns on
when Apache POI is on the classpath. app-service has POI; the gateway doesn't, so there it does
nothing.

When it does turn on, it:

1. **Reads the limits:** `@EnableConfigurationProperties(FileProperties.class)` fills a
   `FileProperties` bean from the `b2c.file.*` settings. Those come from `b2c-config/file/file.yml`,
   which app-service imports in its `application.yml`:
   - `max-size: 4MB`
   - `max-rows: 50000`
   - `max-errors: 100`
   - `background.threads: 4`
   - `background.queue-capacity: 50`
2. **Creates the background pool:** a `ThreadPoolTaskExecutor` bean named `fileExtractionExecutor`.
   - 4 threads, named `file-extract-1`, `file-extract-2`, …
   - A queue of 50 waiting files.
   - At shutdown, it waits up to 30 seconds for running files to finish.
   - A task decorator (`withLogContext`) copies the request's log context (MDC: trace id and so on)
     onto the pool's thread, so background log lines can still be matched to the request.

### 0.2 `BankPaymentFileExtractor` is built

```java
@Component
public class BankPaymentFileExtractor extends ExcelFileExtractor<BankPaymentFileRow> {
    public BankPaymentFileExtractor() {
        super(BankPaymentFileRow.class);
    }
}
```

- **`@Component`:** Spring creates one instance at startup and can inject it anywhere.
- **`extends ExcelFileExtractor<BankPaymentFileRow>`:** all the reading code is inherited. The type
  argument (`T = BankPaymentFileRow`) says what each row becomes.
- **`super(BankPaymentFileRow.class)`:** Java erases generics at runtime, so the parent can't learn
  `T` on its own. The class object is passed so it can inspect the DTO.

The `ExcelFileExtractor` constructor then:

1. **Finds the no-argument constructor** of `BankPaymentFileRow`, which `@NoArgsConstructor`
   generates. It's kept so the extractor can do `new BankPaymentFileRow()` for every row. Without one,
   startup fails with "BankPaymentFileRow needs a constructor without arguments".
2. **Lists the columns** with `Column.of(BankPaymentFileRow.class)`:
   - It walks the class and its parents (`BaseFileRow`), and collects every field that carries
     `@FileColumn`.
   - It refuses `static` or `final` fields, and unsupported types such as `long` or `List`
     (`CellValues.checkSupported`). It also refuses two fields with the same header.
   - For each field it keeps the header as written (`first_name`), a **key** used for matching
     (`Column.key`: lower case, with spaces, `-` and `_` all made into one `_`), the `required` flag,
     and the field itself, made accessible so it can be set even though it's `private`.
   - Any mistake here **stops the service at startup**, not in the middle of a user's upload.
3. **Remembers field name → header** (`bankName` → `bank`), to name the column in Bean Validation
   errors later.

Then Spring calls three `@Autowired` setters on the extractor:

| Setter | Gets | Used for |
|---|---|---|
| `setProperties(FileProperties)` | the limits from `file.yml` | size, row and error limits |
| `setExecutor(@Qualifier("fileExtractionExecutor") Executor)` | the pool from 0.1 | background reads |
| `setValidator(ObjectProvider<Validator>)` | Spring Boot's Bean Validation validator (Hibernate Validator) | checking `@NotBlank`, `@Pattern`, … |

---

## Part 1: the row DTO and what each annotation means

`T` is the DTO. Every row of the file becomes one `T` object.

```java
@Getter                                           // (1)
@Setter                                           // (2)
@NoArgsConstructor                                // (3)
public class BankPaymentFileRow extends BaseFileRow {   // (4)

    @FileColumn("first_name")                     // (5)
    @NotBlank(message = "first name can not be blank")      // (6)
    private String firstName;

    @FileColumn("phone_number")
    @NotBlank(message = "phone number can not be blank")
    @Pattern(regexp = "^255\\d{9}$", message = "invalid phone number")   // (7)
    private String phoneNumber;

    @FileColumn("amount")
    @NotNull(message = "amount can not be blank")                       // (8)
    @DecimalMin(value = "100", message = "amount should be at least 100")   // (9)
    private BigDecimal amount;

    @FileColumn("payment_details")                // (10)
    private String paymentDetails;

    @FileColumn(value = "tawi", required = false) // (11)
    private String tawi;

    @FileColumn(value = "kgs", required = false)
    private BigDecimal kgs;
    // ...
}
```

And `BankFileRow` (banks) adds one more annotation:

```java
    @Size(min = 2, max = 50, message = "bank name must be between 2 and 50 characters")   // (12)
    private String bankName;
```

| # | Annotation | Who reads it | What it does |
|---|---|---|---|
| 1 | `@Getter` | Lombok, at compile time | Writes `getFirstName()` and the others. Your service and the mapper read values through them. |
| 2 | `@Setter` | Lombok, at compile time | Writes `setFirstName(...)` and the others. `normalizeRow` uses `setPhoneNumber`. (The extractor itself sets fields directly by reflection.) |
| 3 | `@NoArgsConstructor` | Lombok, at compile time | Writes `public BankPaymentFileRow() {}`. The extractor calls it once per row. |
| 4 | `extends BaseFileRow` | Java | Inherits `rowNumber` with its getter and setter. The extractor requires it (`T extends BaseFileRow`) so it can always call `setRowNumber`. |
| 5 | `@FileColumn("first_name")` | the extractor, at startup and on every file | "This field gets the value of the column headed `first_name`." Required by default: a file without that header is refused. |
| 6 | `@NotBlank` | Bean Validation | The value must not be `null`, `""` or only spaces. Since the extractor turns blank cells into `null`, an empty cell breaks this rule. `message` is the text the user sees. |
| 7 | `@Pattern(regexp = ...)` | Bean Validation | The text must match the regular expression in full. `^255\d{9}$` means: starts with `255`, then exactly 9 digits, then nothing else. **A `null` value passes `@Pattern`.** That's why it's paired with `@NotBlank`: one checks "present", the other "well formed". |
| 8 | `@NotNull` | Bean Validation | The value must not be `null`. Used on non-text fields (`BigDecimal`), where "blank" means `null`. |
| 9 | `@DecimalMin("100")` | Bean Validation | The number must be at least 100. 100 itself is allowed; use `inclusive = false` for "more than". **`null` passes**, hence `@NotNull` too. |
| 10 | `@FileColumn` with no rules | | The header must exist, but the cell may be empty: the field is then `null`. |
| 11 | `@FileColumn(required = false)` | the extractor | The **header** may be missing from the file, as in the non-Mkulima template. The field then stays `null` for every row. If the header is present, the column is read normally. |
| 12 | `@Size(min = 2, max = 50)` | Bean Validation | A text's length must be between 2 and 50 characters, inclusive. On lists it counts items. **`null` passes**, so pair it with `@NotBlank` when the value is required. |

Other annotations you can use the same way:

| Annotation | Rule |
|---|---|
| `@Min`, `@Max` | whole numbers |
| `@DecimalMax` | decimal numbers |
| `@Positive`, `@PositiveOrZero` | numbers |
| `@Email` | an e-mail address |
| `@Past`, `@Future` | dates |
| `@Digits(integer = 12, fraction = 2)` | a number's digits |

All of them, except `@NotNull` and `@NotBlank`, let `null` through.

**`required` versus `@NotBlank`:**
- **`required`** concerns the **header**: is the column in the file at all? It's checked once per
  file, before any row is read.
- **`@NotBlank` / `@NotNull`** concern the **value**: is this row's cell filled? They're checked on
  every row.

**Supported field types:** `String`, `Integer`, `Long`, `BigDecimal`, `Double`, `Boolean`, `LocalDate`,
`LocalDateTime` and enums. Use wrappers (`Long`), not primitives (`long`), so an empty cell can be
`null`.

---

## Part 2: the user uploads, and the request is answered

The user sends the `.xlsx` as `multipart/form-data`, field `file`.

### 2.1 Spring receives the file

Spring MVC stores the upload as a `MultipartFile`. If it's bigger than
`spring.servlet.multipart.max-file-size` (4 MB in app-service), Spring refuses it before any of our
code runs. `GlobalExceptionHandler` answers 413.

### 2.2 The controller

```java
@PostMapping("/batches/multi-item-batch")
@PreAuthorize("hasAuthority('bank_create_multi_item_batch')")      // the user must have this permission
Map<String, String> createMultiItemBatch(@CurrentUser PublicUser publicUser,   // the logged-in operator
                                         @RequestPart("file") MultipartFile uploadedFile,
                                         @RequestParam(value = "custom_batch_number", required = false)
                                         @Size(max = 30, ...) String customBatchNumber) {
    var conversationId = bankPaymentFileService.uploadMultiItemBatch(publicUser, uploadedFile, customBatchNumber);
    return Map.of("conversationId", conversationId);
}
```

The controller only passes the request on to the service.

### 2.3 The service: the quick part

```java
public String uploadMultiItemBatch(PublicUser publicUser, MultipartFile file, String customBatchNumber) {
    bankPaymentService.verifyUniqueCustomBatchNumber(publicUser, customBatchNumber);   // (a)
    var reading = bankPaymentFileExtractor.extractInBackground(file);                  // (b)
    var conversationId = conversationService.createConversation();                     // (c)
    reading.thenAccept(result -> createBatch(...)).exceptionally(...);                 // (d)
    return conversationId;                                                             // (e)
}
```

**(a) The batch number:** if it's already used, an exception is thrown and the user gets an error at
once.

**(b) `extractInBackground(file)`:** this does three things.

1. **`validate(file)`, right now, on the request's thread.** These are the checks of Part 3,
   steps 3.1 to 3.5: file, size, real Excel, headers, row count. It doesn't convert values yet. Any
   failure is thrown here, so the user gets a 400, 413 or 415 straight away, and step (c) never
   happens.
2. **`copyToTemp(file)`:** Spring deletes the upload when the request ends, but the background read
   happens later. So the file is copied:
   - to the system temp folder, named `b2c-upload-<random>.xlsx`;
   - with permissions `rw-------`, so only the service's own user can read it.
3. **`submit(copy, true)`:** hands the job to the `fileExtractionExecutor` pool, and returns at once
   with a `CompletableFuture`: a promise of the result. `true` means "delete the copy when done".
   If the pool and its queue are full (4 running and 50 waiting), it deletes the copy and throws
   `ServiceUnavailableException`: 503 "Too many files are being processed; try again in a moment".

**(c) The conversation:** a row in the `conversations` table with a new id. The portal will follow it
over SSE.

**(d) What to do when the reading ends:** this only **registers** the next step and doesn't wait.
`thenAccept` runs `createBatch` when the result is ready; `exceptionally` runs if anything failed.

**(e) The answer:** `{"conversationId": "..."}` goes back to the user. **The user is released here.**

---

## Part 3: reading the file, on a `file-extract-*` thread

The pool runs `extract(copy)`. It runs these steps in order, and stops at the first error.

### 3.1 Is there a file?

`checkPath`: the copy must exist and be a regular file.
- For a direct upload (`extract(MultipartFile)`, as banks use), `checkUpload` checks it's not `null`
  or empty instead. Failure: 400 "Upload a file".

### 3.2 Size and name

`checkSizeAndName`:
- **Size:** at most `b2c.file.max-size`. Failure: 413 "The file is bigger than 4 MB".
- **Name:** must end in `.xlsx`, in any case. Failure: 415 "Only Excel (.xlsx) files are accepted".

### 3.3 Is it really Excel?

`open(...)`:
1. **The first bytes** of the file are read (`FileMagic.valueOf`). An `.xlsx` is a ZIP of XML files
   with a recognisable signature, `OOXML`. A text file renamed to `.xlsx`, an old `.xls` or a PDF
   fails here: 415 "The file is not a valid Excel (.xlsx) file".
2. **POI opens the workbook** (`new XSSFWorkbook(in)`). A damaged file, or a "zip bomb" (a tiny
   file that unzips into gigabytes, which POI detects by its compression ratio), throws inside POI.
   It's caught and answered with the same 415.
3. **Macros:** `isMacroEnabled()` means the file contains VBA code. It's refused: 415 "Files with
   macros are not accepted".
4. **No sheet:** 400 "The file has no sheet".

The workbook is opened in a `try (...)` block, so it's always closed, even on error.

### 3.4 The headers

`read` takes the **first sheet**, and the first row of that sheet is the header row.

`positions(headerRow)`:
1. **Every header cell** is read as text and turned into a key: `Phone Number` and `PHONE-NUMBER`
   both become `phone_number`.
2. **A header that appears twice** is refused: 400 "Column 'amount' appears twice".
3. **Each `@FileColumn`** from step 0.2 is looked up by its key, and its column number is noted, for
   example `phone_number` → column 4. **Column order in the file doesn't matter.**
4. **Every required column that wasn't found** is collected. If there are any: 400 "The file is
   missing columns: bank, amount", with `errors` listing each one.
5. **Missing optional columns** (`tawi`, `kgs`…) are simply not read.
6. **Extra columns** the DTO doesn't know are ignored.

### 3.5 Counting the rows

The extractor goes through every row after the header:
- **A blank row** is skipped and not counted. A row is blank when every cell is empty or only spaces.
- **More than `b2c.file.max-rows` (50 000)** data rows: 400 "The file has more than 50000 rows".
- **No data row at all:** 400 "The file has no rows".

`validate()` (step 2.3 b) stops here. `extract()` goes on, and does the following for **each** data
row.

### 3.6 Each row, step A: create the object

```java
T item = newRow();                  // new BankPaymentFileRow()
item.setRowNumber(errors.row());    // the Excel row number: header = 1, first data row = 2
```

A `RowErrors` for this row number starts empty.

### 3.7 Each row, step B: read and convert each cell

For each column found in 3.4:

1. **The cell becomes text:** `CellValues.text(cell)`.

   | Cell holds | Text |
   |---|---|
   | text | the text |
   | a number | every digit, no exponent: `255712345678`, not `2.55712E+11`; `1500`, not `1500.0` |
   | a date | ISO form: `2026-12-31T00:00` |
   | a formula | the last value Excel calculated (the formula itself is never run) |
   | `TRUE`/`FALSE` | `true`/`false` |
   | empty or an error (`#N/A`) | `null` |

2. **The text is cleaned:** `CellValues.clean`.
   - If it contains `<` or `&`, jsoup reads it as HTML and keeps only the text:
     `Asha <b>Juma</b>` → `Asha Juma`, `<script>…</script>` → nothing, and `A&B` stays `A&B`.
   - Control characters (tabs, line breaks, invisible characters) become spaces.
   - Spaces at both ends are removed.
   - An empty result becomes `null`.

3. **The text is converted to the field's type:** `CellValues.convert(text, fieldType)`.

   | Field type | Accepts | Error message |
   |---|---|---|
   | `String` | anything | |
   | `Long`, `Integer` | whole numbers; `,` and spaces are removed first (`1,500` → 1500) | `must be a whole number` |
   | `BigDecimal`, `Double` | numbers with decimals | `must be a number` |
   | `Boolean` | true/false, yes/no, y/n, 1/0 | `must be yes or no` |
   | `LocalDate`, `LocalDateTime` | an Excel date cell, or `2026-12-31` | `must be a date (yyyy-mm-dd)` |
   | an enum | its name, ignoring case and `_`/space (`bank account` → `BANK_ACCOUNT`) | `must be one of MOBILE, BANK_ACCOUNT` |

   `null` stays `null`, whatever the type.

4. **The value is set** on the field directly (`field.set(item, value)`). If conversion failed,
   the error is added instead (`errors.reject("amount", "must be a number")`), and the next column is
   read. So one row can report several bad cells.

### 3.8 Each row, step C: `normalizeRow` (your tidying)

Only if every cell converted. `BankPaymentFileExtractor` overrides it:

```java
@Override
protected void normalizeRow(BankPaymentFileRow row) {
    if (row.getPhoneNumber() != null) {
        row.setPhoneNumber(BatchValidationService.processPhoneNumber(row.getPhoneNumber()));
    }
}
```

So `0712345678` or `712345678` becomes `255712345678` **before** the rules run. Without this,
`@Pattern("^255\\d{9}$")` would reject numbers that are fine. The default `normalizeRow` does nothing.

### 3.9 Each row, step D: Bean Validation (the annotations of Part 1)

Only if there were no conversion errors:

```java
for (ConstraintViolation<T> violation : validator.validate(item)) { ... }
```

1. **`validator.validate(item)`** is Hibernate Validator's work:
   - It looks at the class of `item` (`BankPaymentFileRow`). The first time, it reads every field's
     constraint annotations by reflection and caches them for that class.
   - It checks **every** rule on **every** field, so all broken rules of the row are found, not just
     the first.
   - For each broken rule it returns a `ConstraintViolation` with:
     - the **property path**: the field name, for example `phoneNumber`;
     - the **message** from the annotation, for example `invalid phone number`.
2. **For each violation** the extractor turns the field name back into the column header, using the
   map from step 0.2 (`phoneNumber` → `phone_number`), and adds
   `errors.reject("phone_number", "invalid phone number")`.

Example, for a row with an empty first name and amount `50`:
- `@NotBlank` on `firstName` → `row 3, first_name: first name can not be blank`
- `@DecimalMin("100")` on `amount` → `row 3, amount: amount should be at least 100`

### 3.10 Each row, step E: `validateRow` (your own rules)

Only if the row has no error yet. This is for rules annotations can't express, such as "the bank
must exist" or "kgs × price must equal the total":

```java
@Override
protected void validateRow(BankPaymentFileRow row, RowErrors errors) {
    if (row.getKgs() != null && row.getKgs().signum() <= 0) {
        errors.reject("kgs", "must be more than 0");
    }
}
```

The default does nothing. `BankPaymentFileExtractor` doesn't override it, because annotations cover
its rules.

### 3.11 Each row, step F: sorted into valid or invalid

- **No errors:** the object goes into `rows`.
- **Any error:** `invalidRows` goes up by one, and the row's errors are added to `errors`, but only
  until `errors` holds `b2c.file.max-errors` (100). After that, bad rows are still counted but not
  described, so a 50 000-row file of mistakes can't fill the memory.

### 3.12 The result

```java
new FileExtractionResult<>(rows, errors, invalidRows)
```

| Part | What it holds |
|---|---|
| `rows()` | the valid `BankPaymentFileRow`s, in file order, each with its `rowNumber` |
| `errors()` | `FileRowError(row, column, message)` items; `location()` gives `row 3, amount` |
| `invalidRows()` | how many rows had errors |
| `totalRows()` | valid plus invalid |
| `hasErrors()` | `invalidRows > 0` |
| `orThrow()` | the rows, or a 422 `UnprocessableEntityException` "N of M rows are invalid", with `errors` as `{"row 3, amount": "amount should be at least 100", ...}` |

Then the workbook is closed, and `whenComplete` deletes the temporary copy, whether reading worked
or not. If reading itself failed, the error is logged with the file name.

---

## Part 4: after the reading, still in the background

The `CompletableFuture` from 2.3 (b) completes, and the step registered in 2.3 (d) runs:

```java
private void createBatch(PublicUser publicUser, String customBatchNumber, String conversationId,
                         FileExtractionResult<BankPaymentFileRow> result) {
    if (result.hasErrors()) {                                                          // (1)
        report(conversationId, Map.of("valid", false, "data", result.errors()));
        return;
    }
    var entries = result.rows().stream().map(bankPaymentMapper::toBatchEntry).toList(); // (2)
    bankPaymentService.createMultiItemBatch(publicUser, entries, customBatchNumber);    // (3)
    report(conversationId, Map.of("valid", true));                                      // (4)
}
```

1. **Any bad row:** nothing is saved. The conversation gets, for example,
   `{"valid":false,"data":[{"row":3,"column":"amount","message":"amount should be at least 100"}]}`.
2. **The mapper:** MapStruct's `toBatchEntry` turns each `BankPaymentFileRow` into the `BatchEntryDTO`
   the existing batch code expects. Fields with the same name are copied, and `rowNumber` goes to
   `rowNum`.
3. **The batch is saved** through `bankPaymentService`. Because it's another bean, the call goes
   through Spring's proxy, so `createMultiItemBatch`'s `@Transactional` applies. It creates the
   batch, its items and the name-check job.
4. **The conversation gets `{"valid":true}`.**

`report(...)` writes the JSON on the conversation row. If the conversation is already gone (they're
deleted after 5 minutes), it logs a warning.

If anything above throws, for example the database is down, `exceptionally` logs it and writes
`{"valid":false,"message":"the batch could not be created"}`, so the portal isn't left waiting.

## Part 5: the portal gets the answer

app-service's SSE stream (`SseConfig`) sends conversations that have `data` to the portal, which
shows either "batch created" or the list of bad rows.

---

## The same thing without the background: banks

`BankServiceImpl.createBanksInBulk`:

```java
bankFileExtractor.extract(uploadedFile).orThrow().forEach(this::createOrUpdate);
```

- `extract(MultipartFile)` runs Part 3 straight away, on the request's thread, with no copy.
- `orThrow()` returns the rows, or throws the 422.
- `createOrUpdate` saves each bank.

The request waits for all of it, which is fine for a small file.

## Who answers which error

Every exception above is a spring-core `ApiException`. `AppServiceExceptionHandler`, which extends
`GlobalExceptionHandler`, turns it into an `AppResponse`:

```json
{ "status": 422, "success": false, "message": "1 of 2 rows are invalid",
  "errors": { "row 3, bank_code": "bank code must be numeric" }, "path": "/banks/bulk" }
```

| Step | Problem | Status | Message |
|---|---|---|---|
| 2.1 | over the multipart limit | 413 | Maximum upload size exceeded |
| 3.1 | no file or empty | 400 | Upload a file |
| 3.2 | too big | 413 | The file is bigger than 4 MB |
| 3.2 | not `.xlsx` | 415 | Only Excel (.xlsx) files are accepted |
| 3.3 | renamed or damaged | 415 | The file is not a valid Excel (.xlsx) file |
| 3.3 | has macros | 415 | Files with macros are not accepted |
| 3.4 | header twice | 400 | Column '…' appears twice |
| 3.4 | headers missing | 400 | The file is missing columns: … |
| 3.5 | no rows, or too many | 400 | The file has no rows / The file has more than … rows |
| 2.3 | pool full | 503 | Too many files are being processed; try again in a moment |
| 3.12 | bad values, `orThrow()` | 422 | N of M rows are invalid |

In the background flow, problems from steps 3.1 to 3.5 are found during the request (step 2.3 b).
Bad values (3.7 to 3.10) are only known later, and go on the conversation instead.

## Adding a new kind of file

1. **The row DTO:** a class `extends BaseFileRow`, with `@Getter @Setter @NoArgsConstructor`. Give it
   one field per column, each with `@FileColumn("header")` (add `required = false` if the column may
   be missing) and the Bean Validation rules for its value.
2. **The extractor:** `@Component class XFileExtractor extends ExcelFileExtractor<XFileRow>`, with
   `super(XFileRow.class)`. Override `normalizeRow` to tidy values and `validateRow` for rules
   annotations can't express, if you need them.
3. **The service:** inject the extractor.
   - Small file, user waits: `extract(file).orThrow()`.
   - Big file: `extractInBackground(file).thenAccept(...).exceptionally(...)`, and return at once.
4. **A test:** build an `.xlsx` in memory with `XSSFWorkbook`, wrap it in a `MockMultipartFile`, and
   call the service. `BankPaymentFileServiceImplTests` shows how.
