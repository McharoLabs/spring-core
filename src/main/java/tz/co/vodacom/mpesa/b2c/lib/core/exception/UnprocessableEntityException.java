package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 422}: the request is well-formed but cannot be processed.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class UnprocessableEntityException extends ApiException {

    public UnprocessableEntityException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    public UnprocessableEntityException(String message, Map<String, ?> errors) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message, errors);
    }

    public UnprocessableEntityException(String message, Throwable cause) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message, cause);
    }
}
