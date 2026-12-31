package tz.co.vodacom.mpesa.b2c.lib.core.file.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Base of every row DTO an extractor fills: one object per data row of the file.
 *
 * <pre>{@code
 * @Getter @Setter
 * public class BankFileRow extends BaseFileRow {
 *     @FileColumn("bank_name") @NotBlank
 *     private String bankName;
 * }
 * }</pre>
 *
 * <p>The row DTO needs a constructor without arguments. Supported field types: {@code String},
 * {@code Integer}, {@code Long}, {@code BigDecimal}, {@code Double}, {@code Boolean}, {@code LocalDate},
 * {@code LocalDateTime} and enums (matched by name, ignoring case).
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
@Getter
@Setter
public abstract class BaseFileRow {

    /** The row's number as Excel shows it: the header is row 1, the first data row is row 2. */
    private int rowNumber;
}
