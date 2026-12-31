package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 403}: the account is disabled.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class DisabledException extends ApiException {

    public DisabledException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    public DisabledException(String message, Map<String, ?> errors) {
        super(HttpStatus.FORBIDDEN, message, errors);
    }

    public DisabledException(String message, Throwable cause) {
        super(HttpStatus.FORBIDDEN, message, cause);
    }
}
