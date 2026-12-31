package tz.co.vodacom.mpesa.b2c.lib.core.file.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * The errors of one row, handed to {@code ExcelFileExtractor.validateRow} for rules Bean Validation cannot
 * express (a phone number's prefix, a value that depends on another column, ...).
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
public final class RowErrors {

    private final int row;
    private final List<FileRowError> errors = new ArrayList<>();

    public RowErrors(int row) {
        this.row = row;
    }

    /** Marks the value of {@code column} (its header) as wrong; the row is then not extracted. */
    public void reject(String column, String message) {
        errors.add(new FileRowError(row, column, message));
    }

    /** Marks the whole row as wrong. */
    public void reject(String message) {
        reject(null, message);
    }

    public int row() {
        return row;
    }

    public boolean isEmpty() {
        return errors.isEmpty();
    }

    public List<FileRowError> list() {
        return List.copyOf(errors);
    }
}
