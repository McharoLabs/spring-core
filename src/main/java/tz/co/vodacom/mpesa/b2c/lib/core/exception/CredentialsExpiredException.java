package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 403}: the password has expired and must be changed.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class CredentialsExpiredException extends ApiException {

    public CredentialsExpiredException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    public CredentialsExpiredException(String message, Map<String, ?> errors) {
        super(HttpStatus.FORBIDDEN, message, errors);
    }

    public CredentialsExpiredException(String message, Throwable cause) {
        super(HttpStatus.FORBIDDEN, message, cause);
    }
}
