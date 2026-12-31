package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 401}: authentication failed, for example a missing or invalid token.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class AuthenticationException extends ApiException {

    public AuthenticationException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }

    public AuthenticationException(String message, Map<String, ?> errors) {
        super(HttpStatus.UNAUTHORIZED, message, errors);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(HttpStatus.UNAUTHORIZED, message, cause);
    }
}
