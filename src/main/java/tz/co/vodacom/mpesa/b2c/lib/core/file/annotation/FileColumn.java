package tz.co.vodacom.mpesa.b2c.lib.core.file.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds a field of a row DTO to a column of the uploaded file, by the column's header.
 *
 * <pre>{@code
 * @FileColumn("bank_name")                   // the header must be in the file
 * @FileColumn(value = "tawi", required = false) // the column may be left out; the field stays null
 * }</pre>
 *
 * <p>Headers match ignoring case, surrounding spaces, and the difference between space, {@code -} and
 * {@code _}: {@code Bank Name}, {@code bank-name} and {@code BANK_NAME} are all {@code bank_name}.
 * Column order does not matter. {@code required} is about the header only; rules on the value go on the
 * field as Bean Validation annotations ({@code @NotBlank}, {@code @Pattern}, ...).
 *
 * @author godfrey.steven
 * @since 0.4.0
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FileColumn {

    /** The header, as it is written in the template. */
    String value();

    /** {@code false}: a file without this column is still accepted. */
    boolean required() default true;
}
