package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import org.springframework.http.HttpStatus;

/**
 * {@code 500}: a database operation failed. Wrap low-level errors in it with a message that is
 * safe to show the client; the cause is logged, not returned.
 *
 * <pre>{@code
 * catch (DataAccessException e) {
 *     throw new DatabaseException("Could not save the order", e);
 * }
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class DatabaseException extends ApiException {

    public DatabaseException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }

    public DatabaseException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}
