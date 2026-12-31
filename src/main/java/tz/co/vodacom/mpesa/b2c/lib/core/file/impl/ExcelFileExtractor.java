package tz.co.vodacom.mpesa.b2c.lib.core.file.impl;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.multipart.MultipartFile;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.ApiException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.BadRequestException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.InternalServerErrorException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.PayloadTooLargeException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.ServiceUnavailableException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.UnsupportedMediaTypeException;
import tz.co.vodacom.mpesa.b2c.lib.core.file.FileExtractor;
import tz.co.vodacom.mpesa.b2c.lib.core.file.config.FileAutoConfiguration;
import tz.co.vodacom.mpesa.b2c.lib.core.file.config.FileProperties;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.BaseFileRow;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.FileExtractionResult;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.FileRowError;
import tz.co.vodacom.mpesa.b2c.lib.core.file.dto.RowErrors;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Reads the first sheet of an Excel {@code .xlsx} into row DTOs. Extend it once per kind of file:
 *
 * <pre>{@code
 * @Component
 * public class BankFileExtractor extends ExcelFileExtractor<BankFileRow> {
 *     public BankFileExtractor() {
 *         super(BankFileRow.class);
 *     }
 * }
 * }</pre>
 *
 * <p>For every data row it:
 * <ol>
 *   <li>skips the row if every cell is blank;</li>
 *   <li>reads each {@code @FileColumn} cell as clean text and converts it to the field's type;</li>
 *   <li>calls {@link #normalizeRow} so you can tidy values (a phone number to {@code 255...});</li>
 *   <li>runs the field's Bean Validation annotations ({@code @NotBlank}, {@code @Pattern}, ...);</li>
 *   <li>calls {@link #validateRow} for your own rules, if the row is still valid.</li>
 * </ol>
 * A row with any error is left out of {@link FileExtractionResult#rows()} and described in
 * {@link FileExtractionResult#errors()}.
 *
 * <p>The limits come from {@code b2c.file.*} ({@link FileProperties}); background reads run on the
 * {@code fileExtractionExecutor} pool.
 *
 * @param <T> the row DTO
 * @author godfrey.steven
 * @since 0.4.0
 */
@Slf4j
public abstract class ExcelFileExtractor<T extends BaseFileRow> implements FileExtractor<T> {

    private static final String EXTENSION = ".xlsx";

    private final Constructor<T> newRow;
    private final List<Column> columns;
    private final Map<String, String> headerByField = new HashMap<>();

    private FileProperties properties = new FileProperties();
    private Executor executor;
    private Validator validator;

    protected ExcelFileExtractor(Class<T> rowType) {
        try {
            this.newRow = rowType.getDeclaredConstructor();
            this.newRow.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(rowType.getSimpleName() + " needs a constructor without arguments", e);
        }
        this.columns = Column.of(rowType);
        columns.forEach(column -> headerByField.put(column.field().getName(), column.header()));
    }

    /**
     * Tidies a row before it is validated, e.g. {@code 0712345678} to {@code 255712345678}, so the Bean
     * Validation rules see the final value. Only called when every value converted. Does nothing by default.
     */
    protected void normalizeRow(T row) {
    }

    /**
     * Your own checks on a row that passed conversion and Bean Validation. Call
     * {@code errors.reject(column, message)} for each problem; the row is then left out. Does nothing by default.
     */
    protected void validateRow(T row, RowErrors errors) {
    }

    // ---------------------------------------------------------------------------------------- validate

    @Override
    public void validate(MultipartFile file) {
        checkUpload(file);
        try (XSSFWorkbook workbook = open(file::getInputStream)) {
            read(workbook, false);
        } catch (IOException e) {
            throw unreadable(e);
        }
    }

    @Override
    public void validate(Path file) {
        checkPath(file);
        try (XSSFWorkbook workbook = open(() -> Files.newInputStream(file))) {
            read(workbook, false);
        } catch (IOException e) {
            throw unreadable(e);
        }
    }

    // ----------------------------------------------------------------------------------------- extract

    @Override
    public FileExtractionResult<T> extract(MultipartFile file) {
        checkUpload(file);
        try (XSSFWorkbook workbook = open(file::getInputStream)) {
            return read(workbook, true);
        } catch (IOException e) {
            throw unreadable(e);
        }
    }

    @Override
    public FileExtractionResult<T> extract(Path file) {
        checkPath(file);
        try (XSSFWorkbook workbook = open(() -> Files.newInputStream(file))) {
            return read(workbook, true);
        } catch (IOException e) {
            throw unreadable(e);
        }
    }

    /**
     * The upload lives only as long as the request, so it is copied first. The copy is readable by this
     * process's user only and deleted when the reading ends, whether it worked or not.
     */
    @Override
    public CompletableFuture<FileExtractionResult<T>> extractInBackground(MultipartFile file) {
        validate(file);
        Path copy = copyToTemp(file);
        return submit(copy, true);
    }

    @Override
    public CompletableFuture<FileExtractionResult<T>> extractInBackground(Path file) {
        validate(file);
        return submit(file, false);
    }

    @Override
    public List<String> headers() {
        return columns.stream().map(Column::header).toList();
    }

    // ------------------------------------------------------------------------------- the file itself

    private void checkUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Upload a file");
        }
        checkSizeAndName(file.getSize(), file.getOriginalFilename());
    }

    private void checkPath(Path file) {
        if (file == null || !Files.isRegularFile(file)) {
            throw new BadRequestException("File not found");
        }
        try {
            checkSizeAndName(Files.size(file), file.getFileName().toString());
        } catch (IOException e) {
            throw unreadable(e);
        }
    }

    private void checkSizeAndName(long size, String name) {
        if (size > properties.getMaxSize().toBytes()) {
            throw new PayloadTooLargeException("The file is bigger than " + properties.getMaxSize().toMegabytes() + " MB");
        }
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            throw new UnsupportedMediaTypeException("Only Excel (.xlsx) files are accepted");
        }
    }

    /** Opens the bytes only if they really are an Office XML file, and refuses macro-enabled workbooks. */
    private static XSSFWorkbook open(InputSource source) {
        XSSFWorkbook workbook;
        try (InputStream in = FileMagic.prepareToCheckMagic(new BufferedInputStream(source.open()))) {
            if (FileMagic.valueOf(in) != FileMagic.OOXML) {
                throw notExcel();
            }
            workbook = new XSSFWorkbook(in);
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {   // POI reports damaged files and zip bombs this way
            log.warn("Rejected an unreadable file: {}", e.getMessage());
            throw notExcel();
        }
        if (workbook.isMacroEnabled()) {
            closeQuietly(workbook);
            throw new UnsupportedMediaTypeException("Files with macros are not accepted");
        }
        if (workbook.getNumberOfSheets() == 0) {
            closeQuietly(workbook);
            throw new BadRequestException("The file has no sheet");
        }
        return workbook;
    }

    // ------------------------------------------------------------------------------------- the rows

    private FileExtractionResult<T> read(XSSFWorkbook workbook, boolean convert) {
        Sheet sheet = workbook.getSheetAt(0);
        int headerRow = Math.max(sheet.getFirstRowNum(), 0);
        Map<Column, Integer> positions = positions(sheet.getRow(headerRow));

        List<T> rows = new ArrayList<>();
        List<FileRowError> errors = new ArrayList<>();
        int dataRows = 0;
        int invalidRows = 0;
        for (int index = headerRow + 1; index <= sheet.getLastRowNum(); index++) {
            Row row = sheet.getRow(index);
            if (isBlank(row)) {
                continue;
            }
            if (++dataRows > properties.getMaxRows()) {
                throw new BadRequestException("The file has more than %d rows".formatted(properties.getMaxRows()));
            }
            if (!convert) {
                continue;
            }
            RowErrors rowErrors = new RowErrors(index + 1);
            T item = toRow(row, positions, rowErrors);
            if (rowErrors.isEmpty()) {
                validateRow(item, rowErrors);
            }
            if (rowErrors.isEmpty()) {
                rows.add(item);
            } else {
                invalidRows++;
                rowErrors.list().stream().limit(Math.max(0, properties.getMaxErrors() - errors.size())).forEach(errors::add);
            }
        }
        if (dataRows == 0) {
            throw new BadRequestException("The file has no rows");
        }
        return new FileExtractionResult<>(rows, errors, invalidRows);
    }

    /** Where each column is, by its header; a missing required header is a {@code 400} naming them all. */
    private Map<Column, Integer> positions(Row header) {
        Map<String, Integer> found = new HashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                String text = CellValues.text(cell);
                if (text != null && found.putIfAbsent(Column.key(text), cell.getColumnIndex()) != null) {
                    throw new BadRequestException("Column '%s' appears twice".formatted(text));
                }
            }
        }
        Map<Column, Integer> positions = new LinkedHashMap<>();
        Map<String, String> missing = new LinkedHashMap<>();
        for (Column column : columns) {
            Integer position = found.get(column.key());
            if (position != null) {
                positions.put(column, position);
            } else if (column.required()) {
                missing.put(column.header(), "missing column");
            }
        }
        if (!missing.isEmpty()) {
            throw new BadRequestException("The file is missing columns: " + String.join(", ", missing.keySet()), missing);
        }
        return positions;
    }

    private T toRow(Row row, Map<Column, Integer> positions, RowErrors errors) {
        T item = newRow();
        item.setRowNumber(errors.row());
        positions.forEach((column, position) -> {
            try {
                column.field().set(item, CellValues.convert(CellValues.text(row.getCell(position)), column.field().getType()));
            } catch (IllegalArgumentException e) {
                errors.reject(column.header(), e.getMessage());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        });
        if (errors.isEmpty()) {
            normalizeRow(item);
        }
        if (errors.isEmpty() && validator != null) {
            for (ConstraintViolation<T> violation : validator.validate(item)) {
                String field = violation.getPropertyPath().toString();
                errors.reject(headerByField.getOrDefault(field, field.isEmpty() ? null : field), violation.getMessage());
            }
        }
        return item;
    }

    private T newRow() {
        try {
            return newRow.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not create " + newRow.getDeclaringClass().getSimpleName(), e);
        }
    }

    private static boolean isBlank(Row row) {
        if (row == null) {
            return true;
        }
        for (Cell cell : row) {
            if (CellValues.text(cell) != null) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------- background

    private CompletableFuture<FileExtractionResult<T>> submit(Path file, boolean deleteWhenDone) {
        try {
            return CompletableFuture.supplyAsync(() -> extract(file), executor())
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.error("Background extraction of {} failed", file.getFileName(), error);
                        }
                        if (deleteWhenDone) {
                            deleteQuietly(file);
                        }
                    });
        } catch (RejectedExecutionException e) {
            if (deleteWhenDone) {
                deleteQuietly(file);
            }
            throw new ServiceUnavailableException("Too many files are being processed; try again in a moment");
        }
    }

    private static Path copyToTemp(MultipartFile file) {
        try {
            Path copy = FileSystems.getDefault().supportedFileAttributeViews().contains("posix")
                    ? Files.createTempFile("b2c-upload-", EXTENSION,
                            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
                    : Files.createTempFile("b2c-upload-", EXTENSION);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return copy;
        } catch (IOException e) {
            throw new InternalServerErrorException("Could not keep the file for processing", e);
        }
    }

    private Executor executor() {
        if (executor == null) {
            executor = Executors.newVirtualThreadPerTaskExecutor();   // outside Spring, e.g. in a plain unit test
        }
        return executor;
    }

    // -------------------------------------------------------------------------------- wiring

    @Autowired
    public void setProperties(FileProperties properties) {
        this.properties = properties;
    }

    @Autowired
    public void setExecutor(@Qualifier(FileAutoConfiguration.EXECUTOR) Executor executor) {
        this.executor = executor;
    }

    /** Spring Boot's Bean Validation validator, if the app has one (spring-boot-starter-validation). */
    @Autowired
    public void setValidator(ObjectProvider<Validator> validators) {
        this.validator = validators.getIfUnique();
    }

    /** Without Spring: hand the validator straight in. */
    public void setValidator(Validator validator) {
        this.validator = validator;
    }

    // -------------------------------------------------------------------------------- helpers

    @FunctionalInterface
    private interface InputSource {
        InputStream open() throws IOException;
    }

    private static UnsupportedMediaTypeException notExcel() {
        return new UnsupportedMediaTypeException("The file is not a valid Excel (.xlsx) file");
    }

    private static BadRequestException unreadable(IOException e) {
        log.warn("Could not read a file: {}", e.getMessage());
        return new BadRequestException("The file could not be read");
    }

    private static void closeQuietly(XSSFWorkbook workbook) {
        try {
            workbook.close();
        } catch (IOException ignored) {
            // nothing to do: it was only being read
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", file, e.getMessage());
        }
    }
}
