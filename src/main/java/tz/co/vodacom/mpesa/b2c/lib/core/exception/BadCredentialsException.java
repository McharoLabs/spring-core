package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 400}: the username or password is wrong.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class BadCredentialsException extends ApiException {

    public BadCredentialsException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }

    public BadCredentialsException(String message, Map<String, ?> errors) {
        super(HttpStatus.BAD_REQUEST, message, errors);
    }

    public BadCredentialsException(String message, Throwable cause) {
        super(HttpStatus.BAD_REQUEST, message, cause);
    }
}
