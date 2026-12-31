package tz.co.vodacom.mpesa.b2c.lib.core.file.dto;

import tz.co.vodacom.mpesa.b2c.lib.core.exception.UnprocessableEntityException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What an extractor read: the valid rows, and what is wrong with the others.
 *
 * <pre>{@code
 * List<BankFileRow> banks = bankFileExtractor.extract(file).orThrow(); // 422 listing the bad rows, if any
 *
 * FileExtractionResult<BankFileRow> result = bankFileExtractor.extract(file);
 * result.rows();            // keep the valid rows and report result.errors() yourself
 * }</pre>
 *
 * @param rows        the rows without errors, in file order
 * @param errors      the errors found, at most {@code b2c.file.max-errors} of them
 * @param invalidRows how many rows had errors; can be more than {@code errors} lists
 * @param <T>         the row DTO
 * @author godfrey.steven
 * @since 0.4.0
 */
public record FileExtractionResult<T extends BaseFileRow>(List<T> rows, List<FileRowError> errors, int invalidRows) {

    public FileExtractionResult {
        rows = List.copyOf(rows);
        errors = List.copyOf(errors);
    }

    public boolean hasErrors() {
        return invalidRows > 0;
    }

    /** Every data row the file had, valid or not. */
    public int totalRows() {
        return rows.size() + invalidRows;
    }

    /**
     * The rows, or a {@code 422} whose {@code errors} map each bad value ({@code row 3, bank_code}) to what
     * is wrong with it, when any row is invalid: all or nothing.
     */
    public List<T> orThrow() {
        if (!hasErrors()) {
            return rows;
        }
        Map<String, String> byLocation = new LinkedHashMap<>();
        errors.forEach(error -> byLocation.merge(error.location(), error.message(), (a, b) -> a + "; " + b));
        throw new UnprocessableEntityException(
                "%d of %d rows are invalid".formatted(invalidRows, totalRows()), byLocation);
    }
}
