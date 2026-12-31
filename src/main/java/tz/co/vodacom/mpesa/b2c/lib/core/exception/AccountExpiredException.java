package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 403}: the account has expired.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class AccountExpiredException extends ApiException {

    public AccountExpiredException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    public AccountExpiredException(String message, Map<String, ?> errors) {
        super(HttpStatus.FORBIDDEN, message, errors);
    }

    public AccountExpiredException(String message, Throwable cause) {
        super(HttpStatus.FORBIDDEN, message, cause);
    }
}
