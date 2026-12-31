package tz.co.vodacom.mpesa.b2c.lib.core.file.dto;

/**
 * What is wrong with one value of the file.
 *
 * @param row     the row number as Excel shows it
 * @param column  the column's header, or {@code null} for the whole row
 * @param message what is wrong, e.g. {@code must be a number}
 * @author godfrey.steven
 * @since 0.4.0
 */
public record FileRowError(int row, String column, String message) {

    /** {@code row 3, bank_code}: the key used in an error response. */
    public String location() {
        return column == null ? "row " + row : "row " + row + ", " + column;
    }
}
