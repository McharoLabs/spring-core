package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 403}: the caller may not access this particular resource, such as another tenant's record.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class ResourceAccessDeniedException extends ApiException {

    public ResourceAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    public ResourceAccessDeniedException(String message, Map<String, ?> errors) {
        super(HttpStatus.FORBIDDEN, message, errors);
    }

    public ResourceAccessDeniedException(String message, Throwable cause) {
        super(HttpStatus.FORBIDDEN, message, cause);
    }
}
